package com.example.subq_code.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Код и ссылка для входа через GitHub Device Flow. */
data class GitHubDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int,
    /** Готовая ссылка с уже подставленным кодом (если GitHub её прислал). */
    val verificationUriComplete: String = ""
)

/** Профиль вошедшего пользователя: логин и аватар для карточки аккаунта. */
data class GitHubUser(
    val login: String,
    val name: String = "",
    val avatarUrl: String = ""
)

/** Репозиторий пользователя для клонирования в один тап. */
data class GitHubRepo(
    val fullName: String,
    val name: String,
    val owner: String,
    val private: Boolean,
    val cloneUrl: String,
    val htmlUrl: String,
    val description: String = "",
    val language: String = "",
    val updatedAt: String = ""
)

/** Результат одного шага поллинга токена. */
sealed interface GitHubPollResult {
    data object Pending : GitHubPollResult
    data object SlowDown : GitHubPollResult
    data object Expired : GitHubPollResult
    data object Denied : GitHubPollResult
    data class Success(val token: String) : GitHubPollResult
    data class Error(val message: String) : GitHubPollResult
}

/**
 * Вход через личный GitHub по Device Flow: без серверного бэкенда и без
 * Client Secret. Публичный client_id приложения, код показывается пользователю,
 * токен опрашивается по RFC 8628 (authorization_pending / slow_down / expired_token).
 */
class GitHubDeviceAuthManager(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun requestDeviceCode(scope: String = DEFAULT_SCOPE): Result<GitHubDeviceCode> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = FormBody.Builder()
                    .add("client_id", CLIENT_ID)
                    .add("scope", scope)
                    .build()
                val request = Request.Builder()
                    .url(DEVICE_CODE_URL)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error("GitHub HTTP ${response.code}: ${text.take(160)}")
                    parseDeviceCode(text) ?: error("GitHub не вернул device code")
                }
            }
        }

    /**
     * Опрашивает токен до успеха, истечения кода или отмены.
     * [onTick] получает оставшиеся секунды действия кода для таймера на экране.
     */
    suspend fun pollForToken(
        deviceCode: GitHubDeviceCode,
        onTick: (remainingSeconds: Int) -> Unit = {}
    ): GitHubPollResult = withContext(Dispatchers.IO) {
        var interval = deviceCode.interval.coerceIn(MIN_INTERVAL_SEC, MAX_INTERVAL_SEC)
        val deadline = System.currentTimeMillis() + deviceCode.expiresIn * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            onTick(((deadline - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L).toInt())
            val result = pollOnce(deviceCode.deviceCode)
            when (result) {
                GitHubPollResult.Pending -> Unit
                GitHubPollResult.SlowDown -> interval = (interval + 5).coerceAtMost(MAX_INTERVAL_SEC)
                else -> return@withContext result
            }
        }
        GitHubPollResult.Expired
    }

    private fun pollOnce(deviceCode: String): GitHubPollResult = runCatching {
        val body = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("device_code", deviceCode)
            .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            .build()
        val request = Request.Builder()
            .url(TOKEN_URL)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@use GitHubPollResult.Error("GitHub HTTP ${response.code}: ${text.take(160)}")
            }
            parsePollResult(text)
        }
    }.getOrElse { error ->
        if (error is IOException) GitHubPollResult.Error("Сеть: ${error.message ?: "ошибка"}") else
            GitHubPollResult.Error(error.message ?: error.javaClass.simpleName)
    }

    suspend fun fetchUser(token: String): Result<GitHubUser> = apiGet(USER_URL, token) { json ->
        parseUser(json) ?: error("Пустой профиль GitHub")
    }

    suspend fun fetchRepos(token: String, perPage: Int = 100): Result<List<GitHubRepo>> =
        apiGet("$REPOS_URL?per_page=$perPage&sort=updated", token) { json ->
            parseRepos(json)
        }

    private suspend fun <T> apiGet(url: String, token: String, parse: (String) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer ${token.trim()}")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        error("GitHub HTTP ${response.code}: ${text.take(160)}")
                    }
                    parse(text)
                }
            }
        }

    companion object {
        /** Публичный client_id Falke Code: Client Secret не нужен для Device Flow. */
        const val CLIENT_ID = "Ov23li4BtdE0thD3sc8D"
        const val DEFAULT_SCOPE = "repo read:user"
        const val DEVICE_CODE_URL = "https://github.com/login/device/code"
        const val TOKEN_URL = "https://github.com/login/oauth/access_token"
        const val USER_URL = "https://api.github.com/user"
        const val REPOS_URL = "https://api.github.com/user/repos"
        const val VERIFICATION_URI = "https://github.com/login/device"
        private const val USER_AGENT = "FalkeCode/4.0 (Android; GitHub device login)"
        private const val MIN_INTERVAL_SEC = 5
        private const val MAX_INTERVAL_SEC = 60

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        /** Разбор ответа /login/device/code: user_code, device_code, срок и интервал. */
        fun parseDeviceCode(json: String): GitHubDeviceCode? = runCatching {
            val obj = JSONObject(json)
            val device = obj.optString("device_code")
            val user = obj.optString("user_code")
            if (device.isBlank() || user.isBlank()) return@runCatching null
            GitHubDeviceCode(
                deviceCode = device,
                userCode = user,
                verificationUri = obj.optString("verification_uri", VERIFICATION_URI)
                    .ifBlank { VERIFICATION_URI },
                expiresIn = obj.optInt("expires_in", 900),
                interval = obj.optInt("interval", 5),
                verificationUriComplete = obj.optString("verification_uri_complete")
                    .takeUnless { it == "null" }
                    .orEmpty()
            )
        }.getOrNull()

        /**
         * Разбор ответа /login/oauth/access_token: успех, ожидание,
         * slow_down (+5 с к интервалу), истечение кода или отказ.
         */
        fun parsePollResult(json: String): GitHubPollResult = runCatching {
            val obj = JSONObject(json)
            val token = obj.optString("access_token")
            if (token.isNotBlank() && token != "null") return@runCatching GitHubPollResult.Success(token)
            when (obj.optString("error")) {
                "authorization_pending" -> GitHubPollResult.Pending
                "slow_down" -> GitHubPollResult.SlowDown
                "expired_token" -> GitHubPollResult.Expired
                "access_denied" -> GitHubPollResult.Denied
                "" -> GitHubPollResult.Pending
                else -> GitHubPollResult.Error(
                    obj.optString("error_description").ifBlank { obj.optString("error") }
                )
            }
        }.getOrElse { GitHubPollResult.Error(it.message ?: "Некорректный ответ GitHub") }

        /** Код вида ABCD-1234: GitHub отдаёт 8 символов, показываем с дефисом. */
        fun formatUserCode(raw: String): String {
            val clean = raw.trim().uppercase(java.util.Locale.US)
            if (clean.length == 8 && '-' !in clean) return clean.take(4) + "-" + clean.drop(4)
            return clean
        }

        /**
         * Ровно 8 символов без дефиса для буфера обмена: при вставке в первую
         * ячейку github.com браузер заполняет все 8 полей одним кликом.
         */
        fun clipboardUserCode(raw: String): String =
            raw.trim().uppercase(java.util.Locale.US).replace("-", "").filter { it.isLetterOrDigit() }

        /** Ссылка, которая сразу подставляет код на странице GitHub. */
        fun verificationUrl(code: GitHubDeviceCode): String {
            if (code.verificationUriComplete.isNotBlank()) return code.verificationUriComplete
            val base = code.verificationUri.ifBlank { VERIFICATION_URI }
            return "$base?user_code=${clipboardUserCode(code.userCode)}"
        }

        /** 12:34 из секунд таймера. */
        fun formatCountdown(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
        }

        fun parseUser(json: String): GitHubUser? = runCatching {
            val obj = JSONObject(json)
            val login = obj.optString("login")
            if (login.isBlank()) return@runCatching null
            GitHubUser(
                login = login,
                name = obj.optString("name").takeUnless { it == "null" }.orEmpty(),
                avatarUrl = obj.optString("avatar_url").takeUnless { it == "null" }.orEmpty()
            )
        }.getOrNull()

        fun parseRepos(json: String): List<GitHubRepo> = runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val fullName = obj.optString("full_name")
                    val cloneUrl = obj.optString("clone_url")
                    if (fullName.isBlank() || cloneUrl.isBlank()) continue
                    add(
                        GitHubRepo(
                            fullName = fullName,
                            name = obj.optString("name").ifBlank { fullName.substringAfterLast('/') },
                            owner = obj.optJSONObject("owner")?.optString("login")
                                ?: fullName.substringBefore('/'),
                            private = obj.optBoolean("private", false),
                            cloneUrl = cloneUrl,
                            htmlUrl = obj.optString("html_url"),
                            description = obj.optString("description").takeUnless { it == "null" }.orEmpty(),
                            language = obj.optString("language").takeUnless { it == "null" }.orEmpty(),
                            updatedAt = obj.optString("updated_at")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
