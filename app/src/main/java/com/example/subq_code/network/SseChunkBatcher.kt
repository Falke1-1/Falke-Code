package com.example.subq_code.network

/**
 * Склеивает текстовые SSE-чанки в окно 32 мс, чтобы StateFlow в UI обновлялся
 * максимум ~30 раз в секунду. Служебные чанки (tool call, usage, done) проходят
 * без задержки, но только после сброса накопленного текста — порядок сохраняется.
 */
class SseChunkBatcher(
    private val intervalMs: Long = DEFAULT_INTERVAL_MS,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
    private val sink: (StreamChunk) -> Unit
) {
    private val content = StringBuilder()
    private val reasoning = StringBuilder()
    private var windowStart = 0L
    private var hasWindow = false

    fun accept(chunk: StreamChunk) {
        if (!hasWindow) {
            windowStart = clockMs()
            hasWindow = true
        }
        chunk.content?.let(content::append)
        chunk.reasoning?.let(reasoning::append)

        val serviceChunk = chunk.toolCall != null || chunk.done ||
            chunk.promptTokens != null || chunk.totalTokens != null
        if (serviceChunk) {
            flush()
            sink(chunk)
            return
        }
        if (clockMs() - windowStart >= intervalMs) flush()
    }

    fun flush() {
        if (content.isEmpty() && reasoning.isEmpty()) return
        sink(
            StreamChunk(
                content = content.toString().takeIf { it.isNotEmpty() },
                reasoning = reasoning.toString().takeIf { it.isNotEmpty() }
            )
        )
        content.clear()
        reasoning.clear()
        windowStart = clockMs()
        hasWindow = false
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 32L
    }
}
