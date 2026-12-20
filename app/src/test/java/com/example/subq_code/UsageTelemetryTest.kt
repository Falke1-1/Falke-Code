package com.example.subq_code

import com.example.subq_code.data.TelemetrySample
import com.example.subq_code.data.UsagePeriod
import com.example.subq_code.data.UsageTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageTelemetryTest {

    private fun sample(
        at: Long,
        model: String = "deepseek-v4.1-flash",
        input: Int = 1000,
        cached: Int = 400,
        output: Int = 100,
        outputTps: Double = 50.0,
        effectiveTps: Double = 40.0,
        ttft: Long = 300,
        api: Long = 2000,
        tool: Long = 500,
        toolCalls: Int = 1,
        toolFailures: Int = 0,
        status: String = "ok"
    ) = TelemetrySample(
        createdAt = at, model = model, inputTokens = input, cachedTokens = cached,
        outputTokens = output, outputTps = outputTps, effectiveTps = effectiveTps,
        ttftMs = ttft, generationMs = 2000, apiMs = api, toolMs = tool,
        toolCalls = toolCalls, toolFailures = toolFailures, status = status
    )

    @Test
    fun percentileUsesNearestRank() {
        val values = listOf(10.0, 20.0, 30.0, 40.0, 50.0)
        assertEquals(30.0, UsageTelemetry.percentile(values, 50.0), 0.0001)
        assertEquals(50.0, UsageTelemetry.percentile(values, 95.0), 0.0001)
        assertEquals(10.0, UsageTelemetry.percentile(values, 1.0), 0.0001)
        assertEquals(0.0, UsageTelemetry.percentile(emptyList(), 50.0), 0.0001)
    }

    @Test
    fun percentileIsStableForUnsortedInput() {
        val values = listOf(50.0, 10.0, 40.0, 20.0, 30.0)
        assertEquals(30.0, UsageTelemetry.percentile(values, 50.0), 0.0001)
    }

    @Test
    fun periodFiltersByTimestamp() {
        val now = 1_000_000_000L
        val samples = listOf(
            sample(now - 10 * 60_000), // старше 5 минут
            sample(now - 60_000),
            sample(now - 30_000)
        )
        assertEquals(2, UsageTelemetry.summarize(samples, UsagePeriod.M5, now).requests)
        assertEquals(3, UsageTelemetry.summarize(samples, UsagePeriod.M15, now).requests)
        assertEquals(3, UsageTelemetry.summarize(samples, UsagePeriod.ALL, now).requests)
    }

    @Test
    fun kpiAggregatesTokensCacheAndTime() {
        val summary = UsageTelemetry.summarize(
            listOf(
                sample(1, input = 1000, cached = 400, output = 100, api = 2000, tool = 500),
                sample(2, input = 500, cached = 100, output = 50, api = 1000, tool = 0)
            ),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals(2, summary.requests)
        assertEquals(1650, summary.totalTokens)
        assertEquals(500, summary.cachedTokens)
        assertEquals(1000, summary.uncachedInputTokens)
        assertEquals(150, summary.outputTokens)
        assertEquals(3500, summary.totalTimeMs)
        assertEquals(500.0 / 1500.0 * 100.0, summary.cacheHitPercent, 0.0001)
        assertEquals(3500, summary.apiMs + summary.toolMs)
        assertEquals(3000f / 3500f, summary.apiShare, 0.0001f)
        assertEquals(500f / 3500f, summary.toolShare, 0.0001f)
    }

    @Test
    fun cachePercentIsZeroWithoutInput() {
        val summary = UsageTelemetry.summarize(
            listOf(sample(1, input = 0, cached = 0)),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals(0.0, summary.cacheHitPercent, 0.0001)
    }

    @Test
    fun speedAndTtftStatsSkipEmptyValues() {
        val summary = UsageTelemetry.summarize(
            listOf(
                sample(1, outputTps = 10.0, ttft = 100),
                sample(2, outputTps = 30.0, ttft = 300),
                sample(3, outputTps = 0.0, ttft = 0)
            ),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals(2, summary.generationSpeed.n)
        // Ближайший ранг: при чётном n P50 — нижняя медиана.
        assertEquals(10.0, summary.generationSpeed.p50, 0.0001)
        assertEquals(30.0, summary.generationSpeed.p95, 0.0001)
        assertEquals(20.0, summary.avgOutputTps, 0.0001)
        assertEquals(200.0, summary.avgTtftMs, 0.0001)
        assertEquals(2, summary.ttft.n)
    }

    @Test
    fun pointsKeepErrorMarkersAndOrder() {
        val summary = UsageTelemetry.summarize(
            listOf(sample(2, status = "error"), sample(1)),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals(listOf(1L, 2L), summary.points.map { it.at })
        assertEquals(listOf(false, true), summary.points.map { it.error })
        assertEquals(1, summary.errorCount)
    }

    @Test
    fun modelStatsGroupAndSortByRequests() {
        val summary = UsageTelemetry.summarize(
            listOf(
                sample(1, model = "a", outputTps = 10.0),
                sample(2, model = "a", outputTps = 30.0),
                sample(3, model = "b", status = "error")
            ),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals("a", summary.models.first().model)
        assertEquals(2, summary.models.first().requests)
        assertEquals(20.0, summary.models.first().avgOutputTps, 0.0001)
        assertEquals(1, summary.models.last().errors)
    }

    @Test
    fun perChatCostAndLayersAreAggregated() {
        val samples = listOf(
            sample(1, model = "deepseek-v4.1-flash", input = 1000, cached = 400, output = 100)
                .copy(chatId = 7, providerId = "polza", contextLayers = mapOf("MESSAGES" to 600, "SYSTEM_PROMPT" to 200)),
            sample(2, model = "deepseek-v4.1-flash", input = 500, cached = 100, output = 50)
                .copy(chatId = 7, providerId = "polza", contextLayers = mapOf("MESSAGES" to 400)),
            sample(3, model = "subq-savant-1.4", input = 1000, cached = 0, output = 100)
                .copy(chatId = 8, providerId = "subq")
        )
        val summary = UsageTelemetry.summarize(
            samples = samples,
            period = UsagePeriod.ALL,
            now = 10,
            chatTitles = mapOf(7L to "Парсер", 8L to "Бесплатный"),
            activeChatId = 8L
        )
        assertEquals(2, summary.chats.size)
        assertEquals(8L, summary.chats.first().chatId) // активный чат первым
        val paid = summary.chats.first { it.chatId == 7L }
        assertEquals("Парсер", paid.title)
        assertEquals(2, paid.requests)
        assertTrue(paid.costUsd > 0.0)
        assertTrue(paid.savedUsd > 0.0)
        assertEquals(500, paid.contextLayers["MESSAGES"]) // среднее (600+400)/2
        assertEquals(0.0, summary.chats.first { it.chatId == 8L }.costUsd, 0.000001)
        assertTrue(summary.costUsd > 0.0)
    }

    @Test
    fun toolCountersSumAcrossRequests() {
        val summary = UsageTelemetry.summarize(
            listOf(sample(1, toolCalls = 3, toolFailures = 1), sample(2, toolCalls = 2)),
            UsagePeriod.ALL,
            now = 10
        )
        assertEquals(5, summary.toolCalls)
        assertEquals(1, summary.toolFailures)
        assertTrue(summary.requests == 2)
    }
}
