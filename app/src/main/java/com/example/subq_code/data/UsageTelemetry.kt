package com.example.subq_code.data

import kotlin.math.ceil

/** Период панели «Расход и время». ALL не отбрасывает ни одного запроса. */
enum class UsagePeriod(
    val id: String,
    val labelRu: String,
    val labelEn: String,
    val durationMs: Long?
) {
    M5("5m", "5 мин", "5m", 5 * 60_000L),
    M15("15m", "15 мин", "15m", 15 * 60_000L),
    H1("1h", "1 час", "1h", 60 * 60_000L),
    ALL("all", "Все", "All", null);

    companion object {
        fun fromId(id: String?): UsagePeriod = entries.firstOrNull { it.id == id } ?: M5
    }
}

/** Чистая копия строки телеметрии: логика и тесты не зависят от Room и Android. */
data class TelemetrySample(
    val createdAt: Long,
    val model: String,
    val inputTokens: Int = 0,
    val cachedTokens: Int = 0,
    val outputTokens: Int = 0,
    val outputTps: Double = 0.0,
    val effectiveTps: Double = 0.0,
    val ttftMs: Long = 0,
    val generationMs: Long = 0,
    val apiMs: Long = 0,
    val toolMs: Long = 0,
    val toolCalls: Int = 0,
    val toolFailures: Int = 0,
    val status: String = "ok"
) {
    val isError: Boolean get() = status != "ok"
    val totalTokens: Int get() = inputTokens.coerceAtLeast(0) + outputTokens.coerceAtLeast(0)
}

fun RequestTelemetryEntity.toSample(): TelemetrySample = TelemetrySample(
    createdAt = createdAt,
    model = model,
    inputTokens = inputTokens,
    cachedTokens = cachedTokens,
    outputTokens = outputTokens,
    outputTps = outputTps,
    effectiveTps = effectiveTps,
    ttftMs = ttftMs,
    generationMs = generationMs,
    apiMs = apiMs,
    toolMs = toolMs,
    toolCalls = toolCalls,
    toolFailures = toolFailures,
    status = status
)

/** n, P50 и P95 одной метрики (метод ближайшего ранга, без интерполяции). */
data class MetricStats(val n: Int, val p50: Double, val p95: Double) {
    companion object {
        val EMPTY = MetricStats(0, 0.0, 0.0)
    }
}

/** Одна точка графика динамики; error рисует маркер ошибки на оси. */
data class TelemetryPoint(
    val index: Int,
    val at: Long,
    val effectiveTps: Double,
    val outputTps: Double,
    val ttftMs: Long,
    val error: Boolean
)

/** Статистика по одной модели за период. */
data class ModelUsage(
    val model: String,
    val requests: Int,
    val inputTokens: Int,
    val outputTokens: Int,
    val avgOutputTps: Double,
    val errors: Int
)

data class TelemetrySummary(
    val requests: Int = 0,
    val totalTokens: Int = 0,
    val cacheHitPercent: Double = 0.0,
    val totalTimeMs: Long = 0,
    val avgOutputTps: Double = 0.0,
    val avgTtftMs: Double = 0.0,
    val effectiveSpeed: MetricStats = MetricStats.EMPTY,
    val generationSpeed: MetricStats = MetricStats.EMPTY,
    val ttft: MetricStats = MetricStats.EMPTY,
    val apiMs: Long = 0,
    val toolMs: Long = 0,
    val toolCalls: Int = 0,
    val toolFailures: Int = 0,
    val cachedTokens: Int = 0,
    val uncachedInputTokens: Int = 0,
    val outputTokens: Int = 0,
    val errorCount: Int = 0,
    val points: List<TelemetryPoint> = emptyList(),
    val models: List<ModelUsage> = emptyList()
) {
    val apiShare: Float
        get() {
            val total = (apiMs + toolMs).toFloat()
            return if (total <= 0f) 0f else apiMs / total
        }

    val toolShare: Float
        get() {
            val total = (apiMs + toolMs).toFloat()
            return if (total <= 0f) 0f else toolMs / total
        }
}

/**
 * Сводка по запросам для панели «Расход и время»: KPI, перцентили и ряды
 * графиков. Чистая функция от списка записей и текущего времени.
 */
object UsageTelemetry {

    /** Ближайший ранг: P50 при чётном n даёт нижнюю медиану, P95 упирается в максимум. */
    fun percentile(values: List<Double>, p: Double): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val fraction = (p.coerceIn(0.0, 100.0) / 100.0)
        val rank = ceil(fraction * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    fun stats(values: List<Double>): MetricStats =
        if (values.isEmpty()) MetricStats.EMPTY
        else MetricStats(values.size, percentile(values, 50.0), percentile(values, 95.0))

    fun summarize(
        samples: List<TelemetrySample>,
        period: UsagePeriod,
        now: Long
    ): TelemetrySummary {
        val since = period.durationMs?.let { now - it }
        val filtered = samples
            .filter { since == null || it.createdAt >= since }
            .sortedBy { it.createdAt }
        if (filtered.isEmpty()) return TelemetrySummary()

        val input = filtered.sumOf { it.inputTokens.coerceAtLeast(0) }
        val cached = filtered.sumOf { it.cachedTokens.coerceIn(0, it.inputTokens.coerceAtLeast(0)) }
        val output = filtered.sumOf { it.outputTokens.coerceAtLeast(0) }
        val apiMs = filtered.sumOf { it.apiMs.coerceAtLeast(0) }
        val toolMs = filtered.sumOf { it.toolMs.coerceAtLeast(0) }
        val speeds = filtered.map { it.outputTps }.filter { it > 0.0 }
        val ttfts = filtered.map { it.ttftMs.toDouble() }.filter { it > 0.0 }

        val points = filtered.mapIndexed { index, sample ->
            TelemetryPoint(
                index = index,
                at = sample.createdAt,
                effectiveTps = sample.effectiveTps.coerceAtLeast(0.0),
                outputTps = sample.outputTps.coerceAtLeast(0.0),
                ttftMs = sample.ttftMs.coerceAtLeast(0),
                error = sample.isError
            )
        }

        val models = filtered.groupBy { it.model.ifBlank { "unknown" } }
            .map { (model, rows) ->
                val modelSpeeds = rows.map { it.outputTps }.filter { it > 0.0 }
                ModelUsage(
                    model = model,
                    requests = rows.size,
                    inputTokens = rows.sumOf { it.inputTokens.coerceAtLeast(0) },
                    outputTokens = rows.sumOf { it.outputTokens.coerceAtLeast(0) },
                    avgOutputTps = if (modelSpeeds.isEmpty()) 0.0 else modelSpeeds.average(),
                    errors = rows.count { it.isError }
                )
            }
            .sortedByDescending { it.requests }

        return TelemetrySummary(
            requests = filtered.size,
            totalTokens = input + output,
            cacheHitPercent = if (input <= 0) 0.0 else cached.toDouble() / input * 100.0,
            totalTimeMs = apiMs + toolMs,
            avgOutputTps = if (speeds.isEmpty()) 0.0 else speeds.average(),
            avgTtftMs = if (ttfts.isEmpty()) 0.0 else ttfts.average(),
            effectiveSpeed = stats(filtered.map { it.effectiveTps }.filter { it > 0.0 }),
            generationSpeed = stats(speeds),
            ttft = stats(ttfts),
            apiMs = apiMs,
            toolMs = toolMs,
            toolCalls = filtered.sumOf { it.toolCalls.coerceAtLeast(0) },
            toolFailures = filtered.sumOf { it.toolFailures.coerceAtLeast(0) },
            cachedTokens = cached,
            uncachedInputTokens = (input - cached).coerceAtLeast(0),
            outputTokens = output,
            errorCount = filtered.count { it.isError },
            points = points,
            models = models
        )
    }
}
