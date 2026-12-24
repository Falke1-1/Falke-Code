package com.example.subq_code

import com.example.subq_code.network.SseChunkBatcher
import com.example.subq_code.network.StreamChunk
import com.example.subq_code.network.ToolCallDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Батчинг SSE-токенов: текстовые чанки копятся в окно 32 мс (≈30 обновлений
 * StateFlow в секунду), а служебные (tool call, usage, done) проходят сразу,
 * но только после сброса накопленного текста, чтобы порядок не терялся.
 */
class SseChunkBatcherTest {

    private var now = 0L
    private val emitted = mutableListOf<StreamChunk>()
    private val batcher = SseChunkBatcher(intervalMs = 32, clockMs = { now }, sink = { emitted += it })

    @Test
    fun tokensWithinWindowAreCombinedIntoOneUpdate() {
        batcher.accept(StreamChunk(content = "При"))
        now = 10
        batcher.accept(StreamChunk(content = "вет"))
        now = 31
        batcher.accept(StreamChunk(content = "!"))
        assertTrue("до истечения 32 мс ничего не отдаём", emitted.isEmpty())

        now = 32
        batcher.accept(StreamChunk(content = "?"))
        assertEquals(1, emitted.size)
        assertEquals("Привет!?", emitted[0].content)
    }

    @Test
    fun reasoningAndContentAreKeptSeparate() {
        batcher.accept(StreamChunk(reasoning = "думаю"))
        now = 5
        batcher.accept(StreamChunk(content = "ответ"))
        now = 40
        batcher.accept(StreamChunk(content = "!"))
        assertEquals(1, emitted.size)
        assertEquals("думаю", emitted[0].reasoning)
        assertEquals("ответ!", emitted[0].content)
    }

    @Test
    fun serviceChunkFlushesPendingTextFirst() {
        batcher.accept(StreamChunk(content = "готово"))
        now = 3
        val toolCall = ToolCallDelta(index = 0, id = "call_1", name = "read_file", arguments = "{}")
        batcher.accept(StreamChunk(toolCall = toolCall))

        assertEquals(2, emitted.size)
        assertEquals("готово", emitted[0].content)
        assertEquals(toolCall, emitted[1].toolCall)
    }

    @Test
    fun doneAndUsageAreNotDelayed() {
        batcher.accept(StreamChunk(content = "x"))
        now = 1
        batcher.accept(StreamChunk(promptTokens = 10, totalTokens = 12))
        now = 2
        batcher.accept(StreamChunk(done = true))

        assertEquals(3, emitted.size)
        assertEquals("x", emitted[0].content)
        assertEquals(10, emitted[1].promptTokens)
        assertTrue(emitted[2].done)
    }

    @Test
    fun flushEmitsRemainderOnStop() {
        batcher.accept(StreamChunk(content = "хвост"))
        batcher.flush()
        assertEquals(1, emitted.size)
        assertEquals("хвост", emitted[0].content)
        // Повторный flush ничего не дублирует.
        batcher.flush()
        assertEquals(1, emitted.size)
    }

    @Test
    fun defaultIntervalStaysInSixtyFpsBudget() {
        assertTrue(
            "UI batching must be 32-40 ms, was ${SseChunkBatcher.DEFAULT_INTERVAL_MS}",
            SseChunkBatcher.DEFAULT_INTERVAL_MS in 32L..40L
        )
    }
}
