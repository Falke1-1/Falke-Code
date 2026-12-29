package com.example.subq_code.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Встроенный пресет Kosareva Cloud (OpenAI-совместимый API).
 * Официальный сайт и API: https://kosareva.cloud
 * Список моделей GET https://kosareva.cloud/v1/models требует
 * Authorization: Bearer <key>, поэтому без ключа используется встроенный
 * стартовый список популярных моделей без запроса и без ошибки 401.
 */
object KosarevaCloud {
    const val PROVIDER_ID = "kosareva"
    const val LABEL = "Kosareva Cloud"
    const val BASE_URL = "https://kosareva.cloud"
    const val API_BASE_URL = "https://kosareva.cloud/v1"
    const val MODELS_URL = "https://kosareva.cloud/v1/models"
    const val TAGLINE = "Оплата в рублях · GPT, Claude, Gemini и другие модели"
    const val API_KEY_URL = "[ВСТАВЬ_СЮДА_СВОЮ_РЕФЕРАЛЬНУЮ_ССЫЛКУ_KOSAREVA]"

    val STARTER_MODEL_IDS: List<String> = listOf(
        "openai/gpt-4o",
        "anthropic/claude-sonnet-4-5",
        "google/gemini-2.5-pro",
        "deepseek/deepseek-chat"
    )

    val STARTER_MODELS: List<ModelOption> = listOf(
        ModelOption(
            id = "openai/gpt-4o",
            label = "GPT-4o",
            description = "Флагман OpenAI · мультимодальная",
            category = ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K,
            vision = true
        ),
        ModelOption(
            id = "anthropic/claude-sonnet-4-5",
            label = "Claude Sonnet 4.5",
            description = "Код и рассуждения",
            category = ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_200K,
            vision = true
        ),
        ModelOption(
            id = "google/gemini-2.5-pro",
            label = "Gemini 2.5 Pro",
            description = "Длинный контекст",
            category = ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_1M,
            vision = true
        ),
        ModelOption(
            id = "deepseek/deepseek-chat",
            label = "DeepSeek Chat",
            description = "Быстрая универсальная",
            category = ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K
        )
    )

    /** Запрос GET /v1/models отправляем только при непустом ключе пользователя. */
    fun shouldRequestModels(apiKey: String): Boolean = apiKey.isNotBlank()

    /**
     * Разбор OpenAI-совместимого ответа GET /v1/models:
     * {"data":[{"id":"openai/gpt-4o"}, ...]} -> ["openai/gpt-4o", ...].
     * Поддерживает и верхнеуровневый массив, убирает дубли и пустые id.
     */
    fun parseModelIds(body: String): List<String> {
        val text = body.trim()
        if (text.isEmpty()) return emptyList()
        val array: JSONArray = runCatching {
            if (text.startsWith("[")) JSONArray(text)
            else JSONObject(text).optJSONArray("data") ?: JSONArray()
        }.getOrDefault(JSONArray())
        val ids = LinkedHashSet<String>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id", "").trim()
            if (id.isNotEmpty()) ids.add(id)
        }
        return ids.toList()
    }
}
