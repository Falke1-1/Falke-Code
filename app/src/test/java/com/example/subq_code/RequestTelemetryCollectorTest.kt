package com.example.subq_code

import com.example.subq_code.data.RequestTelemetryCollector
import com.example.subq_code.network.StreamChunk
import com.example.subq_code.network.ToolCallDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestTelemetryCollectorTest {

    @Test
    fun measuresTtftAndGenerationFromChunks() {
        val collector = RequestTelemetryCollector(
            chatId = 1, providerId = "subq", model = "deepseek-v4.1-flash", startedAt = 1000
        )
        collector.onChunk(StreamChunk(reasoning = "думаю"), now = 1300)
        collector.onChunk(StreamChunk(content = "ответ"), now = 1500)
        collector.onChunk(StreamChunk(done = true), now = 1800)

        assertEquals(300, collector.ttftMs)
        val sample = collector.finish(
            now = 1800, apiMs = 800, toolMs = 200, toolCalls = 2, toolFailures = 1
        )
        assertEquals(300, sample.ttftMs)
        assertEquals(500, sample.generationMs)
        assertEquals(1, sample.outputTokens) // 5 символов / 4 при отсутствии usage
        assertEquals(2.0, sample.outputTps, 0.0001)
        assertEquals(1 * 1000.0 / 800, sample.effectiveTps, 0.0001)
        assertEquals(800, sample.apiMs)
        assertEquals(200, sample.toolMs)
        assertEquals(2, sample.toolCalls)
        assertEquals(1, sample.toolFailures)
        assertEquals("ok", sample.status)
    }

    @Test
    fun prefersExactUsageTokensAndCachedCount() {
        val collector = RequestTelemetryCollector(
            chatId = null, providerId = "subq", model = "m", startedAt = 0
        )
        collector.onChunk(
            StreamChunk(promptTokens = 2000, cachedTokens = 1500, completionTokens = 300, totalTokens = 2300),
            now = 500
        )
        val sample = collector.finish(now = 2500, apiMs = 2500, toolMs = 0, toolCalls = 0, toolFailures = 0)
        assertEquals(2000, sample.inputTokens)
        assertEquals(1500, sample.cachedTokens)
        assertEquals(300, sample.outputTokens)
        // Чанк с одним usage не фиксирует первый токен, поэтому скорости остаются нулевыми.
        assertEquals(0.0, sample.outputTps, 0.0001)
        assertEquals(0.0, sample.effectiveTps, 0.0001)
    }

    @Test
    fun cachedTokensNeverExceedInput() {
        val collector = RequestTelemetryCollector(
            chatId = null, providerId = "subq", model = "m", startedAt = 0
        )
        collector.onChunk(StreamChunk(promptTokens = 100, cachedTokens = 500), now = 10)
        val sample = collector.finish(now = 20, apiMs = 20, toolMs = 0, toolCalls = 0, toolFailures = 0)
        assertEquals(100, sample.cachedTokens)
    }

    @Test
    fun noChunksMeansZeroSpeeds() {
        val collector = RequestTelemetryCollector(
            chatId = null, providerId = "subq", model = "m", startedAt = 0
        )
        val sample = collector.finish(now = 1000, apiMs = 1000, toolMs = 0, toolCalls = 0, toolFailures = 0)
        assertEquals(0, sample.ttftMs)
        assertEquals(0, sample.generationMs)
        assertEquals(0.0, sample.outputTps, 0.0001)
        assertEquals(0.0, sample.effectiveTps, 0.0001)
        assertTrue(sample.inputTokens == 0)
    }

    @Test
    fun toolCallChunkCountsAsFirstToken() {
        val collector = RequestTelemetryCollector(
            chatId = null, providerId = "subq", model = "m", startedAt = 0
        )
        collector.onChunk(
            StreamChunk(toolCall = ToolCallDelta(index = 0, id = "c1", name = "read_file", arguments = "{}")),
            now = 700
        )
        assertEquals(700, collector.ttftMs)
    }
}
