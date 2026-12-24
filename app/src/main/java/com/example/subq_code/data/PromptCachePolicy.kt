package com.example.subq_code.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** Готовый запрос с расставленными ephemeral-точками кэширования. */
data class DecoratedPromptRequest(
    val messages: JSONArray,
    val tools: JSONArray?,
    val breakpoints: Int
)

/** Нормализованные поля usage от OpenAI/Anthropic/OpenRouter-совместимых провайдеров. */
data class NormalizedUsage(
    val promptTokens: Int,
    val cachedTokens: Int,
    val cacheWriteTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
    val costUsd: Double
)

/**
 * Механика prompt cache в духе OpenCode:
 * - стабильный идентификатор сессии для `prompt_cache_key`;
 * - ephemeral-точки `cache_control` на системном блоке, последнем инструменте
 *   и последних сообщениях истории (не более [MAX_BREAKPOINTS]);
 * - единая нормализация `cached_tokens` / `cache_read_input_tokens` / cache write;
 * - компактный индикатор `Cache N% · Saved $X`, скрываемый при 0%.
 */
object PromptCachePolicy {
    const val MAX_BREAKPOINTS = 4
    const val TAIL_MESSAGES = 2
    const val CACHE_KEY_MAX_LENGTH = 64
    const val EPHEMERAL_TYPE = "ephemeral"

    /** Стабильный ID сессии/чата для prompt_cache_key (не меняется между ходами). */
    fun sessionCacheKey(chatId: Long?): String =
        "falke-chat-${chatId ?: "session"}".take(CACHE_KEY_MAX_LENGTH)

    fun ephemeral(): JSONObject = JSONObject().apply { put("type", EPHEMERAL_TYPE) }

    /**
     * Расставляет до [maxBreakpoints] точек `cache_control: {"type":"ephemeral"}`:
     * 1) системный блок; 2) последний инструмент; 3–4) последние два сообщения
     * истории (кроме system). Исходные JSONObject не мутируются.
     */
    fun decorateRequest(
        messages: JSONArray,
        tools: JSONArray?,
        maxBreakpoints: Int = MAX_BREAKPOINTS
    ): DecoratedPromptRequest {
        var remaining = maxBreakpoints.coerceAtLeast(0)
        val decoratedMessages = HashMap<Int, JSONObject>()
        val systemIndex = firstSystemIndex(messages)

        // 1. Системный блок.
        if (systemIndex >= 0 && remaining > 0) {
            addCacheControlToMessage(messages.optJSONObject(systemIndex))?.let {
                decoratedMessages[systemIndex] = it
                remaining--
            }
        }

        // 2. Последний инструмент.
        var decoratedTools: JSONArray? = tools
        if (tools != null && tools.length() > 0 && remaining > 0) {
            val lastTool = tools.optJSONObject(tools.length() - 1)
            if (lastTool != null) {
                val copy = shallowCopy(lastTool)
                copy.put("cache_control", ephemeral())
                decoratedTools = JSONArray()
                for (i in 0 until tools.length() - 1) decoratedTools.put(tools.get(i))
                decoratedTools.put(copy)
                remaining--
            }
        }

        // 3. Последние два сообщения истории (пропускаем system).
        var appliedTail = 0
        for (index in messages.length() - 1 downTo 0) {
            if (remaining <= 0 || appliedTail >= TAIL_MESSAGES) break
            if (index == systemIndex) continue
            val obj = messages.optJSONObject(index) ?: continue
            if (obj.optString("role") == "system") continue
            if (decoratedMessages.containsKey(index)) continue
            val decorated = addCacheControlToMessage(obj) ?: continue
            decoratedMessages[index] = decorated
            remaining--
            appliedTail++
        }

        val newMessages = JSONArray()
        for (i in 0 until messages.length()) {
            newMessages.put(decoratedMessages[i] ?: messages.get(i))
        }
        return DecoratedPromptRequest(
            messages = newMessages,
            tools = decoratedTools,
            breakpoints = maxBreakpoints.coerceAtLeast(0) - remaining
        )
    }

    private fun firstSystemIndex(messages: JSONArray): Int {
        for (i in 0 until messages.length()) {
            if (messages.optJSONObject(i)?.optString("role") == "system") return i
        }
        return -1
    }

    private fun addCacheControlToMessage(obj: JSONObject?): JSONObject? {
        if (obj == null) return null
        val content = obj.opt("content")
        val copy = shallowCopy(obj)
        when (content) {
            is String -> {
                if (content.isBlank()) return null
                copy.put(
                    "content",
                    JSONArray().put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", content)
                            put("cache_control", ephemeral())
                        }
                    )
                )
            }

            is JSONArray -> {
                val newContent = JSONArray()
                var targetIndex = -1
                for (i in 0 until content.length()) {
                    val part = content.optJSONObject(i)
                    newContent.put(part ?: content.get(i))
                    if (part != null && isCacheablePart(part)) targetIndex = i
                }
                if (targetIndex < 0) return null
                val part = newContent.optJSONObject(targetIndex) ?: return null
                val partCopy = shallowCopy(part)
                partCopy.put("cache_control", ephemeral())
                newContent.put(targetIndex, partCopy)
                copy.put("content", newContent)
            }

            else -> return null
        }
        return copy
    }

    private fun isCacheablePart(part: JSONObject): Boolean {
        val type = part.optString("type")
        return type == "text" || type == "tool_result" || type.isEmpty()
    }

    private fun shallowCopy(obj: JSONObject): JSONObject {
        val copy = JSONObject()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            copy.put(key, obj.get(key))
        }
        return copy
    }

    /**
     * Приводит usage разных провайдеров к единому виду:
     * - prompt: prompt_tokens / input_tokens;
     * - cached: prompt_tokens_details.cached_tokens / input_tokens_details.cached_tokens /
     *   cached_tokens / cache_read_input_tokens / prompt_cache_hit_tokens;
     * - cache write: prompt_tokens_details.cache_creation_tokens /
     *   cache_creation_input_tokens / cache_write_tokens / cache_write_input_tokens;
     * - completion: completion_tokens / output_tokens;
     * - cost: cost / total_cost.
     */
    fun normalizeUsage(usage: JSONObject): NormalizedUsage? {
        val prompt = firstPositiveOrZero(
            usage, "prompt_tokens", "input_tokens", "prompt_token_count"
        )
        val completion = firstPositiveOrZero(
            usage, "completion_tokens", "output_tokens", "completion_token_count"
        )
        val total = firstPositiveOrZero(usage, "total_tokens")

        val promptDetails = usage.optJSONObject("prompt_tokens_details")
            ?: usage.optJSONObject("input_tokens_details")
        val cached = firstPositiveOrZero(
            promptDetails, "cached_tokens", "cache_read_tokens", "cache_read_input_tokens"
        ).takeIf { it > 0 } ?: firstPositiveOrZero(
            usage, "cached_tokens", "cache_read_input_tokens", "prompt_cache_hit_tokens"
        )

        val cacheWrite = firstPositiveOrZero(
            promptDetails, "cache_creation_tokens", "cache_write_tokens", "cache_write_input_tokens"
        ).takeIf { it > 0 } ?: firstPositiveOrZero(
            usage, "cache_creation_input_tokens", "cache_write_tokens", "cache_write_input_tokens"
        )

        val cost = when {
            usage.has("cost") && !usage.isNull("cost") -> usage.optDouble("cost", 0.0)
            usage.has("total_cost") && !usage.isNull("total_cost") -> usage.optDouble("total_cost", 0.0)
            else -> 0.0
        }
        if (prompt <= 0 && total <= 0) return null
        return NormalizedUsage(
            promptTokens = prompt,
            cachedTokens = cached,
            cacheWriteTokens = cacheWrite,
            completionTokens = completion,
            totalTokens = total,
            costUsd = if (cost > 0.0) cost else 0.0
        )
    }

    private fun firstPositiveOrZero(obj: JSONObject?, vararg keys: String): Int {
        if (obj == null) return 0
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val value = obj.optInt(key, 0)
                if (value > 0) return value
            }
        }
        return 0
    }

    fun cacheHitPercent(promptTokens: Int, cachedTokens: Int): Float {
        if (promptTokens <= 0 || cachedTokens <= 0) return 0f
        return (cachedTokens.toFloat() / promptTokens.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Компактная подпись индикатора кэша для строки статистики чата.
     * Возвращает null при 0% попаданий, чтобы строка оставалась чистой.
     */
    fun cacheIndicatorLabel(
        promptTokens: Int,
        cachedTokens: Int,
        savedUsd: Double
    ): String? {
        val ratio = cacheHitPercent(promptTokens, cachedTokens)
        if (ratio <= 0f) return null
        val percent = (ratio * 100f).roundToInt().coerceIn(1, 100)
        return "Cache $percent% · Saved ${PricingCatalog.formatUsd(savedUsd.coerceAtLeast(0.0))}"
    }
}
