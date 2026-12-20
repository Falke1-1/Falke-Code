package com.example.subq_code.data

import com.example.subq_code.network.StreamChunk

/**
 * Собирает телеметрию одного запроса к модели прямо из SSE-чанков:
 * точные токены из usage (включая попадание в Prefix Cache), время до первого
 * токена и длительность генерации. Время передаётся снаружи, чтобы логику
 * можно было проверить в JVM-тестах без реального стрима.
 */
class RequestTelemetryCollector(
    private val chatId: Long?,
    private val providerId: String,
    private val model: String,
    private val startedAt: Long
) {
    var promptTokens: Int = 0
        private set
    var cachedTokens: Int = 0
        private set
    var cacheWriteTokens: Int = 0
        private set
    var completionTokens: Int = 0
        private set
    /** Готовая стоимость запроса из usage.cost, если провайдер её прислал. */
    var costUsd: Double = 0.0
        private set

    private var streamedChars: Int = 0
    private var firstTokenAt: Long? = null

    val ttftMs: Long get() = firstTokenAt?.let { it - startedAt } ?: 0

    fun onChunk(chunk: StreamChunk, now: Long) {
        if (firstTokenAt == null &&
            (chunk.content != null || chunk.reasoning != null || chunk.toolCall != null)
        ) {
            firstTokenAt = now
        }
        chunk.promptTokens?.let { promptTokens = it }
        chunk.cachedTokens?.let { cachedTokens = it }
        chunk.cacheWriteTokens?.let { cacheWriteTokens = it }
        chunk.completionTokens?.let { completionTokens = it }
        // usage.cost приходит накопительно в финальном чанке: последнее значение точное.
        chunk.costUsd?.let { costUsd = it }
        chunk.content?.let { streamedChars += it.length }
    }

    fun finish(
        now: Long,
        apiMs: Long,
        toolMs: Long,
        toolCalls: Int,
        toolFailures: Int,
        status: String = "ok",
        contextLayers: String = ""
    ): RequestTelemetryEntity {
        val output = if (completionTokens > 0) completionTokens else streamedChars / 4
        val generationMs = firstTokenAt?.let { (now - it).coerceAtLeast(0) } ?: 0
        val spanMs = (ttftMs + generationMs).coerceAtLeast(0)
        return RequestTelemetryEntity(
            chatId = chatId,
            createdAt = now,
            providerId = providerId,
            model = model,
            inputTokens = promptTokens,
            cachedTokens = cachedTokens.coerceIn(0, promptTokens.coerceAtLeast(0)),
            cacheWriteTokens = cacheWriteTokens.coerceAtLeast(0),
            outputTokens = output,
            outputTps = if (generationMs > 0) output * 1000.0 / generationMs else 0.0,
            effectiveTps = if (spanMs > 0) output * 1000.0 / spanMs else 0.0,
            ttftMs = ttftMs,
            generationMs = generationMs,
            apiMs = apiMs.coerceAtLeast(0),
            toolMs = toolMs.coerceAtLeast(0),
            toolCalls = toolCalls.coerceAtLeast(0),
            toolFailures = toolFailures.coerceAtLeast(0),
            status = status,
            contextLayers = contextLayers,
            apiCostUsd = costUsd.coerceAtLeast(0.0)
        )
    }
}
