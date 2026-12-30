package com.example.subq_code.data

import android.util.Log
import com.example.subq_code.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Опубликованный релиз с GitHub Releases. */
data class AppUpdate(
    /** Версия без префикса v: "3.8.0". */
    val version: String,
    /** Исходный тег релиза: "v3.8.0". */
    val tagName: String,
    /** Список изменений из поля body релиза. */
    val notes: String,
    /** Прямая ссылка на APK-ассет (или страница релиза, если ассета нет). */
    val downloadUrl: String,
    val releaseUrl: String
)

sealed interface UpdateResult {
    data class Available(val update: AppUpdate) : UpdateResult
    data object UpToDate : UpdateResult
    data class Failed(val message: String) : UpdateResult
}

/**
 * Проверка обновлений через публичный GitHub Releases API.
 * Сеть живёт на Dispatchers.IO, любая ошибка возвращается как [UpdateResult.Failed]
 * и никогда не вылетает исключением в UI.
 */
object UpdateChecker {

    private const val TAG = "FalkeUpdate"
    const val RELEASES_API = "https://api.github.com/repos/Falke1-1/Falke-Code/releases/latest"

    private val client = com.example.subq_code.network.HttpConnectionPool.shared.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    /** Текущая версия установленного приложения из BuildConfig. */
    val currentVersion: String get() = BuildConfig.VERSION_NAME

    suspend fun check(current: String = BuildConfig.VERSION_NAME): UpdateResult =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(RELEASES_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Falke-Code-App")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "GitHub Releases API: HTTP ${response.code}")
                        return@withContext UpdateResult.Failed("GitHub ответил HTTP ${response.code}")
                    }
                    val json = JSONObject(response.body?.string().orEmpty())
                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isEmpty()) {
                        return@withContext UpdateResult.Failed("В ответе GitHub нет tag_name")
                    }
                    val version = normalizeVersion(tagName)
                    val releaseUrl = json.optString("html_url")
                    val assets = json.optJSONArray("assets")
                    val apkUrl = assets?.let { array ->
                        (0 until array.length())
                            .map { array.getJSONObject(it) }
                            .firstOrNull { it.optString("name").endsWith(".apk", true) }
                            ?.optString("browser_download_url")
                            ?.takeIf { it.isNotBlank() }
                    }
                    val update = AppUpdate(
                        version = version,
                        tagName = tagName,
                        notes = json.optString("body").trim(),
                        downloadUrl = apkUrl ?: releaseUrl,
                        releaseUrl = releaseUrl
                    )
                    if (isNewer(version, current)) {
                        Log.i(TAG, "Доступно обновление $tagName (установлено $current)")
                        UpdateResult.Available(update)
                    } else {
                        Log.i(TAG, "Обновлений нет: GitHub $tagName, установлено $current")
                        UpdateResult.UpToDate
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Проверка обновлений не удалась: ${t.message}")
                UpdateResult.Failed(t.message ?: t.javaClass.simpleName)
            }
        }

    /** "v3.8.0" -> "3.8.0". */
    fun normalizeVersion(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    /** Сравнивает версии по числам (3.10 > 3.9), суффиксы вроде -beta игнорируются. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parse(latest)
        val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parse(version: String): List<Int> =
        normalizeVersion(version)
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}
