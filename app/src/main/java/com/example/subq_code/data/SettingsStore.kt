package com.example.subq_code.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.subq_code.mcp.McpNaming
import com.example.subq_code.mcp.McpSecrets
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

enum class ProviderProfile(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val quickModels: List<String>
) {
    // OpenRouter первым: бесплатные :free модели без привязки карты —
    // самый быстрый старт для нового пользователя.
    OPENROUTER(
        id = "openrouter",
        label = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        // Вечный бесплатный роутер: OpenRouter сам выбирает доступную free-модель,
        // поэтому смена бесплатных слотов никогда не даёт 404.
        defaultModel = "openrouter/free",
        quickModels = listOf("openrouter/free")
    ),
    SUBQ(
        id = "subq",
        label = "SubQ",
        defaultBaseUrl = "https://api.subq.ai/v1",
        // Актуальный флагман SubQ по умолчанию; старые модели остаются в каталоге.
        defaultModel = "subq-savant-1.5",
        quickModels = listOf("subq-savant-1.5", "subq-savant-latest", "subq-savant-1.4")
    ),
    POLZA(
        id = "polza",
        label = "Polza.ai",
        defaultBaseUrl = "https://api.polza.ai/api/v1",
        defaultModel = "deepseek/deepseek-v4.1-flash-1017",
        quickModels = listOf(
            "deepseek/deepseek-v4.1-flash-1017",
            "deepseek/deepseek-chat",
            "deepseek/deepseek-reasoner",
            "qwen/qwen-max",
            "qwen/qwen-plus",
            "qwen/qwen2.5-coder-32b-instruct",
            "qwen/qwen-turbo",
            "moonshotai/kimi-k2",
            "moonshotai/kimi-k2-instruct",
            "moonshotai/moonshot-v1-auto"
        )
    ),
    ROUTERAI(
        id = "routerai",
        label = "RouterAI",
        // Официальный сайт и API: https://routerai.ru (API работает на /api/v1,
        // LlmClient сам добавляет этот префикс для домена routerai.ru).
        defaultBaseUrl = "https://routerai.ru",
        defaultModel = "deepseek/deepseek-v4.1-flash-1214",
        quickModels = listOf(
            "deepseek/deepseek-v4.1-flash-1214",
            "openai/gpt-4o-mini",
            "anthropic/claude-sonnet-4.5"
        )
    ),
    KOSAREVA(
        id = KosarevaCloud.PROVIDER_ID,
        label = KosarevaCloud.LABEL,
        defaultBaseUrl = KosarevaCloud.BASE_URL,
        defaultModel = KosarevaCloud.STARTER_MODEL_IDS.first(),
        quickModels = KosarevaCloud.STARTER_MODEL_IDS
    ),
    CUSTOM(
        id = "custom",
        label = "Custom",
        defaultBaseUrl = "",
        defaultModel = "",
        quickModels = emptyList()
    );

    companion object {
        fun fromId(id: String): ProviderProfile = entries.firstOrNull { it.id == id } ?: SUBQ
    }
}

/**
 * API-ключи хранятся только в EncryptedSharedPreferences (Jetpack Security).
 * Остальные настройки (провайдер, модель, глубина рассуждений, активный проект) — в обычных prefs.
 */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val plain: SharedPreferences =
        appContext.getSharedPreferences("subq_settings", Context.MODE_PRIVATE)

    private val secure: SharedPreferences by lazy { createSecurePrefs() }

    private fun createSecurePrefs(): SharedPreferences =
        runCatching { openSecurePrefs() }
            .recoverCatching {
                // Повреждённый keyset/Keystore на конкретной прошивке: чистим и пробуем ещё раз.
                resetSecurePrefs()
                openSecurePrefs()
            }
            .getOrElse {
                // Keystore недоступен на редких прошивках/эмуляторах — не теряем ввод ключа.
                Log.w(TAG, "EncryptedSharedPreferences недоступен, временно обычные prefs", it)
                plain
            }

    private fun openSecurePrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            "subq_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /** Удаляет повреждённые файлы зашифрованных prefs и мастер-ключ из Keystore. */
    private fun resetSecurePrefs() {
        runCatching {
            File(appContext.dataDir, "shared_prefs").listFiles()
                ?.filter { it.name.startsWith("subq_secure_prefs") }
                ?.forEach { it.delete() }
        }
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                .deleteEntry("_androidx_security_master_key_")
        }
    }

    fun apiKey(provider: ProviderProfile): String =
        secure.getString("api_key_${provider.id}", "").orEmpty().trim()

    fun setApiKey(provider: ProviderProfile, key: String) {
        secure.edit().putString("api_key_${provider.id}", key.trim()).apply()
    }

    fun hasApiKey(provider: ProviderProfile): Boolean = apiKey(provider).isNotEmpty()

    var providerId: String
        get() = plain.getString("provider_id", ProviderProfile.OPENROUTER.id)
            ?: ProviderProfile.OPENROUTER.id
        set(value) {
            plain.edit().putString("provider_id", value).apply()
        }

    val provider: ProviderProfile
        get() = ProviderProfile.fromId(providerId)

    fun modelId(provider: ProviderProfile): String =
        plain.getString("model_id_${provider.id}", "").orEmpty().trim()

    fun selectedModel(provider: ProviderProfile): String =
        modelId(provider).ifBlank { provider.defaultModel }

    fun setModelId(provider: ProviderProfile, model: String) {
        plain.edit().putString("model_id_${provider.id}", model.trim()).apply()
    }

    fun baseUrl(provider: ProviderProfile): String {
        val custom = plain.getString("base_url_${provider.id}", "").orEmpty().trim()
        return custom.ifBlank { provider.defaultBaseUrl }
    }

    fun setBaseUrl(provider: ProviderProfile, url: String) {
        plain.edit().putString("base_url_${provider.id}", url.trim()).apply()
    }

    /** Режим мышления: "auto" (по умолчанию), "fast" или "deep". */
    var thinkingMode: String
        get() = plain.getString("thinking_mode", "auto") ?: "auto"
        set(value) {
            plain.edit().putString("thinking_mode", value).apply()
        }

    var activeProject: String
        get() = plain.getString("active_project", "Falke Code") ?: "Falke Code"
        set(value) {
            plain.edit().putString("active_project", value).apply()
        }

    /** Язык интерфейса: "ru", "en" или "" (ещё не выбран — определяется автоматически). */
    var appLanguage: String
        get() = plain.getString("app_language", "").orEmpty()
        set(value) {
            plain.edit().putString("app_language", value).apply()
        }

    /** Пользователь выбрал язык вручную: автоопределение больше не перезаписывает выбор. */
    var languageChosen: Boolean
        get() = plain.getBoolean("language_chosen", false)
        set(value) {
            plain.edit().putBoolean("language_chosen", value).apply()
        }

    /** Тема интерфейса: "glass" (Liquid Glass) или "terminal" (Pro Terminal). */
    var appTheme: String
        get() = plain.getString("app_theme", AppTheme.LIQUID_GLASS.id)
            ?: AppTheme.LIQUID_GLASS.id
        set(value) {
            plain.edit().putString("app_theme", value).apply()
        }

    /** Режим разрешений агента: "ask" (Спрашивать) или "full" (Полный доступ). */
    var permissionMode: String
        get() = plain.getString("permission_mode", "ask") ?: "ask"
        set(value) {
            plain.edit().putString("permission_mode", value).apply()
        }

    /** Внешняя рабочая папка проекта: USB OTG-флешка, SD-карта или папка из SAF. */
    var externalFolder: String
        get() = plain.getString("external_folder", "").orEmpty().trim()
        set(value) {
            plain.edit().putString("external_folder", value.trim()).apply()
        }

    /** Выбранный голос «Голосового чата» (id из VoiceCatalog). */
    var voiceId: String
        get() = plain.getString("voice_id", "sol").orEmpty().trim()
        set(value) {
            plain.edit().putString("voice_id", value.trim()).apply()
        }

    // ---------------- Субагенты ----------------

    /** Субагенты включены: главный агент получает инструмент spawn_subagent. */
    var subagentsEnabled: Boolean
        get() = plain.getBoolean("subagents_enabled", true)
        set(value) {
            plain.edit().putBoolean("subagents_enabled", value).apply()
        }

    /** Провайдер модели субагентов: пусто — используется активный провайдер. */
    var subagentProviderId: String
        get() = plain.getString("subagent_provider_id", "").orEmpty().trim()
        set(value) {
            plain.edit().putString("subagent_provider_id", value.trim()).apply()
        }

    /** Модель субагентов: пусто — используется модель активного провайдера. */
    var subagentModelId: String
        get() = plain.getString("subagent_model_id", "").orEmpty().trim()
        set(value) {
            plain.edit().putString("subagent_model_id", value.trim()).apply()
        }

    /** Сброс отдельной модели субагентов: снова используется модель главного агента. */
    fun clearSubagentModel() {
        plain.edit()
            .remove("subagent_provider_id")
            .remove("subagent_model_id")
            .apply()
    }

    // ---------------- ElevenLabs ----------------

    /**
     * Ключ хранится без пробелов, переносов строк и невидимых символов:
     * при копировании с сайта они попадают в поле и дают HTTP 401.
     */
    private fun cleanSecret(value: String): String = value.filterNot {
        it.isWhitespace() || it == '\u200B' || it == '\uFEFF' || it.code < 0x20
    }

    /** API-ключ ElevenLabs хранится только в EncryptedSharedPreferences. */
    fun elevenLabsApiKey(): String =
        cleanSecret(secure.getString("eleven_api_key", "").orEmpty())

    fun setElevenLabsApiKey(key: String) {
        secure.edit().putString("eleven_api_key", cleanSecret(key)).apply()
    }

    fun hasElevenLabsApiKey(): Boolean = elevenLabsApiKey().isNotEmpty()

    /** Модель резервной транскрибации (Whisper-совместимый endpoint провайдера). */
    var sttModel: String
        get() = plain.getString("stt_model", "whisper-1").orEmpty().ifBlank { "whisper-1" }
        set(value) {
            plain.edit().putString("stt_model", value.trim()).apply()
        }

    // ---------------- Тариф и валюта ----------------

    private fun doublePref(key: String, fallback: Double): Double =
        plain.getString(key, null)?.toDoubleOrNull() ?: fallback

    fun pricingSettings(): PricingSettings = PricingSettings(
        useCustom = plain.getBoolean("pricing_use_custom", false),
        inputPerMillion = doublePref("pricing_input_per_m", 0.5),
        outputPerMillion = doublePref("pricing_output_per_m", 1.5),
        cacheReadPerMillion = doublePref("pricing_cache_read_per_m", 0.05),
        cacheWritePerMillion = doublePref("pricing_cache_write_per_m", 0.6),
        usdRubRate = doublePref("pricing_usd_rub", 90.0)
    )

    fun savePricingSettings(value: PricingSettings) {
        plain.edit()
            .putBoolean("pricing_use_custom", value.useCustom)
            .putString("pricing_input_per_m", value.inputPerMillion.toString())
            .putString("pricing_output_per_m", value.outputPerMillion.toString())
            .putString("pricing_cache_read_per_m", value.cacheReadPerMillion.toString())
            .putString("pricing_cache_write_per_m", value.cacheWritePerMillion.toString())
            .putString("pricing_usd_rub", value.usdRubRate.toString())
            .apply()
    }

    // ---------------- Git проекта ----------------

    var gitRemoteUrl: String
        get() = plain.getString("git_remote_url", "").orEmpty().trim()
        set(value) {
            plain.edit().putString("git_remote_url", value.trim()).apply()
        }

    var gitAuthorName: String
        get() = plain.getString("git_author_name", "Falke Code").orEmpty().trim()
        set(value) {
            plain.edit().putString("git_author_name", value.trim()).apply()
        }

    var gitAuthorEmail: String
        get() = plain.getString("git_author_email", "falke@code.local").orEmpty().trim()
        set(value) {
            plain.edit().putString("git_author_email", value.trim()).apply()
        }

    /**
     * Мягкая миграция бренда: старые дефолтные подписи SubQ Code / subq@code.local
     * заменяются на Falke Code / falke@code.local. Вручную введённые значения
     * пользователя не трогаются.
     */
    fun migrateBrandDefaults() {
        val edits = plain.edit()
        var changed = false
        if (plain.getString("git_author_name", null) == "SubQ Code") {
            edits.putString("git_author_name", "Falke Code")
            changed = true
        }
        if (plain.getString("git_author_email", null) == "subq@code.local") {
            edits.putString("git_author_email", "falke@code.local")
            changed = true
        }
        if (changed) edits.apply()
    }

    /** PAT хранится только в EncryptedSharedPreferences. */
    fun gitToken(): String = secure.getString("git_token", "").orEmpty().trim()

    fun setGitToken(token: String) {
        secure.edit().putString("git_token", token.trim()).apply()
    }

    fun hasGitToken(): Boolean = gitToken().isNotEmpty()

    // ---------------- GitHub Device Flow ----------------

    /** Токен личного GitHub пользователя: только EncryptedSharedPreferences. */
    fun githubToken(): String = secure.getString("github_token", "").orEmpty().trim()

    fun hasGithubToken(): Boolean = githubToken().isNotEmpty()

    var githubLogin: String
        get() = plain.getString("github_login", "").orEmpty()
        set(value) {
            plain.edit().putString("github_login", value).apply()
        }

    var githubName: String
        get() = plain.getString("github_name", "").orEmpty()
        set(value) {
            plain.edit().putString("github_name", value).apply()
        }

    var githubAvatar: String
        get() = plain.getString("github_avatar", "").orEmpty()
        set(value) {
            plain.edit().putString("github_avatar", value).apply()
        }

    /**
     * После успешного входа токен подставляется сразу везде: в JGit (клон/push)
     * и в профиль GitHub.
     */
    fun setGithubSession(token: String, user: GitHubUser) {
        secure.edit().putString("github_token", token.trim()).apply()
        setGitToken(token)
        githubLogin = user.login
        githubName = user.name
        githubAvatar = user.avatarUrl
    }

    fun clearGithubSession() {
        secure.edit().remove("github_token").apply()
        githubLogin = ""
        githubName = ""
        githubAvatar = ""
    }

    // ---------------- MCP-серверы ----------------

    /**
     * Токен/значение заголовка авторизации MCP-сервера. Шифруется AES256-GCM
     * ключом из Android Keystore; в prefs лежит только шифротекст. Никогда не
     * попадает в Room, логи или промпт.
     */
    fun mcpToken(serverName: String): String = runCatching {
        val stored = plain.getString(McpNaming.secretKey(serverName), "").orEmpty()
        if (stored.isEmpty()) "" else cleanSecret(McpSecrets.decrypt(stored, mcpKey()).orEmpty())
    }.getOrDefault("")

    fun setMcpToken(serverName: String, token: String) {
        val key = McpNaming.secretKey(serverName)
        val cleaned = cleanSecret(token)
        runCatching {
            if (cleaned.isEmpty()) plain.edit().remove(key).apply()
            else plain.edit().putString(key, McpSecrets.encrypt(cleaned, mcpKey())).apply()
        }.onFailure { Log.w(TAG, "Не удалось сохранить MCP-токен в Keystore", it) }
    }

    fun hasMcpToken(serverName: String): Boolean = mcpToken(serverName).isNotEmpty()

    private fun mcpKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(MCP_KEY_ALIAS)) {
            (keyStore.getEntry(MCP_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                MCP_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val TAG = "FalkeSettings"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MCP_KEY_ALIAS = "subq_mcp_token_key"
    }
}
