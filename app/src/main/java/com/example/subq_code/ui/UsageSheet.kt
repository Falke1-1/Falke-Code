package com.example.subq_code.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.example.subq_code.data.ChatUsage
import com.example.subq_code.data.MetricStats
import com.example.subq_code.data.ModelPricing
import com.example.subq_code.data.ModelUsage
import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.data.PricingSettings
import com.example.subq_code.data.TelemetryPoint
import com.example.subq_code.data.TelemetrySample
import com.example.subq_code.data.TelemetrySummary
import com.example.subq_code.data.UsagePeriod
import com.example.subq_code.data.UsageTelemetry
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentDim
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQNeon
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import com.example.subq_code.ui.theme.SubQWarning
import java.util.Locale

private fun formatSpeed(value: Double): String = when {
    value <= 0.0 -> "0"
    value >= 100 -> String.format(Locale.US, "%.0f", value)
    else -> String.format(Locale.US, "%.1f", value)
}

private fun formatDuration(ms: Long): String = when {
    ms <= 0 -> "0 с"
    ms < 60_000 -> String.format(Locale.US, "%.1f с", ms / 1000.0)
    ms < 3_600_000 -> String.format(Locale.US, "%.0f мин", ms / 60_000.0)
    else -> String.format(Locale.US, "%.1f ч", ms / 3_600_000.0)
}

/**
 * «Расход и время»: KPI, перцентили и графики по сохранённой телеметрии.
 * Стиль наследует ContextUsagePopover: плотное тёмное стекло, тонкая рамка,
 * скругление 18 dp и мятные акценты.
 */
@Immutable
private data class UsageKpi(
    val key: String,
    val label: String,
    val value: String,
    val caption: String
)

private fun buildUsageKpis(summary: TelemetrySummary, pricing: PricingSettings): List<UsageKpi> {
    val totalInput = summary.uncachedInputTokens + summary.cachedTokens
    return listOf(
        UsageKpi(
            key = "tokens",
            label = "Всего токенов",
            value = formatTokenShort(summary.totalTokens),
            caption = "ввод ${formatTokenShort(totalInput)} · вывод ${formatTokenShort(summary.outputTokens)}"
        ),
        UsageKpi(
            key = "cache",
            label = "Попадания в кэш",
            value = String.format(Locale.US, "%.0f%%", summary.cacheHitPercent),
            caption = "из ${formatTokenShort(totalInput)} ввода"
        ),
        UsageKpi(
            key = "time",
            label = "Общее время",
            value = formatDuration(summary.totalTimeMs),
            caption = "API ${formatDuration(summary.apiMs)} · инструменты ${formatDuration(summary.toolMs)}"
        ),
        UsageKpi(
            key = "speed",
            label = "Скорость вывода",
            value = "${formatSpeed(summary.avgOutputTps)} tok/s",
            caption = "P50 ${formatSpeed(summary.generationSpeed.p50)} · P95 ${formatSpeed(summary.generationSpeed.p95)}"
        ),
        UsageKpi(
            key = "ttft",
            label = "Первый токен (TTFT)",
            value = "${formatSpeed(summary.avgTtftMs)} мс",
            caption = "P50 ${formatSpeed(summary.ttft.p50)} · P95 ${formatSpeed(summary.ttft.p95)} мс"
        ),
        UsageKpi(
            key = "tools",
            label = "Вызовы инструментов",
            value = "${summary.toolCalls}",
            caption = "успешно ${summary.toolCalls - summary.toolFailures} · безуспешно ${summary.toolFailures}"
        ),
        UsageKpi(
            key = "cost",
            label = "Стоимость",
            value = PricingCatalog.formatUsd(summary.costUsd),
            caption = "≈ ${PricingCatalog.formatRub(summary.costUsd, pricing.usdRubRate)} · по тарифам моделей"
        ),
        UsageKpi(
            key = "saved",
            label = "Экономия кэша",
            value = PricingCatalog.formatUsd(summary.savedUsd),
            caption = "Prefix Cache · ${formatTokenShort(summary.cachedTokens)} прочитано"
        ),
        UsageKpi(
            key = "avg",
            label = "Средний ответ",
            value = formatDuration(summary.avgResponseMs.toLong()),
            caption = "TTFT ${formatSpeed(summary.avgTtftMs)} мс · генерация"
        ),
        UsageKpi(
            key = "write",
            label = "Запись в кэш",
            value = formatTokenShort(summary.cacheWriteTokens),
            caption = "токенов cache write за период"
        )
    )
}

@Composable
private fun UsageModelRow(model: ModelUsage) {
    val meta = remember(model.requests, model.avgOutputTps, model.errors) {
        "${model.requests} · ${formatSpeed(model.avgOutputTps)} tok/s" +
            if (model.errors > 0) " · ошибок ${model.errors}" else ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = model.model,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = CodeFontFamily,
            color = SubQText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = SubQMuted,
            maxLines = 1
        )
    }
}

@Composable
fun UsagePanel(
    samples: List<TelemetrySample>,
    chatTitles: Map<Long, String> = emptyMap(),
    activeChatId: Long? = null,
    pricing: PricingSettings = PricingSettings(),
    apiPricing: Map<String, ModelPricing> = emptyMap(),
    onSavePricing: (PricingSettings) -> Unit = {}
) {
    var periodId by rememberSaveable { mutableStateOf(UsagePeriod.M5.id) }
    val period = UsagePeriod.fromId(periodId)
    val summary = remember(samples, periodId, chatTitles, pricing, activeChatId, apiPricing) {
        UsageTelemetry.summarize(
            samples = samples,
            period = period,
            now = System.currentTimeMillis(),
            chatTitles = chatTitles,
            pricingSettings = pricing,
            activeChatId = activeChatId,
            apiPricing = apiPricing
        )
    }
    val listState = rememberLazyListState()
    val summaryHeader = remember(summary.requests, summary.errorCount) {
        if (summary.requests == 0) "Пока нет запросов за этот период"
        else "Запросов: ${summary.requests} · ошибок: ${summary.errorCount}"
    }
    // Все отформатированные строки KPI считаются один раз на снимок summary/тарифа.
    val kpiRows = remember(summary, pricing) {
        buildUsageKpis(summary, pricing).chunked(2)
    }

    // Без собственной рамки и фона: углы и заголовок даёт GlassMenu.
    // Единый LazyColumn с ключами и contentType — тяжёлые графики/карточки
    // компонуются только когда попадают в видимую область.
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .verticalEdgeFade(),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        flingBehavior = ScrollableDefaults.flingBehavior()
    ) {
        item(key = "usage_summary", contentType = "usage_summary") {
            Text(
                text = summaryHeader,
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
        }
        item(key = "usage_periods", contentType = "usage_periods") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UsagePeriod.entries.forEach { option ->
                    FilterChip(
                        selected = option.id == periodId,
                        onClick = { periodId = option.id },
                        label = { Text(option.labelRu, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SubQAccentSoft,
                            selectedLabelColor = SubQAccent,
                            labelColor = SubQMuted,
                            containerColor = SubQSurfaceHigh
                        )
                    )
                }
            }
        }
        items(
            items = kpiRows,
            key = { row -> "usage_kpi_${row.first().key}" },
            contentType = { "usage_kpi_row" }
        ) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kpi ->
                    KpiCard(
                        label = kpi.label,
                        value = kpi.value,
                        caption = kpi.caption,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (summary.chats.isNotEmpty()) {
            item(key = "usage_chats_header", contentType = "section_label") {
                SectionLabel("ПО ЧАТАМ")
            }
            items(
                items = summary.chats,
                key = { "usage_chat_${it.chatId ?: it.title}" },
                contentType = { "usage_chat" }
            ) { chat ->
                ChatUsageCard(chat, pricing, active = chat.chatId == activeChatId)
            }
        }
        item(key = "usage_dynamics_header", contentType = "section_label") {
            SectionLabel("ДИНАМИКА")
        }
        item(key = "usage_graph_effective", contentType = "metric_graph") {
            MetricGraph(
                title = "Эффективная скорость",
                unit = "tok/s",
                stats = summary.effectiveSpeed,
                points = summary.points,
                value = { it.effectiveTps }
            )
        }
        item(key = "usage_graph_generation", contentType = "metric_graph") {
            MetricGraph(
                title = "Скорость генерации",
                unit = "tok/s",
                stats = summary.generationSpeed,
                points = summary.points,
                value = { it.outputTps }
            )
        }
        item(key = "usage_graph_ttft", contentType = "metric_graph") {
            MetricGraph(
                title = "Первый токен (TTFT)",
                unit = "мс",
                stats = summary.ttft,
                points = summary.points,
                value = { it.ttftMs.toDouble() }
            )
        }
        item(key = "usage_time_header", contentType = "section_label") {
            SectionLabel("ВРЕМЯ")
        }
        item(key = "usage_time_split", contentType = "time_split") {
            TimeSplitBar(summary)
        }
        item(key = "usage_tokens_header", contentType = "section_label") {
            SectionLabel("ТОКЕНЫ")
        }
        item(key = "usage_tokens_split", contentType = "token_split") {
            TokenBreakdown(summary)
        }
        if (summary.models.isNotEmpty()) {
            item(key = "usage_models_header", contentType = "section_label") {
                SectionLabel("МОДЕЛИ")
            }
            items(
                items = summary.models,
                key = { "usage_model_${it.model}" },
                contentType = { "usage_model" }
            ) { model ->
                UsageModelRow(model)
            }
        }
        item(key = "usage_pricing", contentType = "pricing_editor") {
            PricingEditor(pricing = pricing, onSave = onSavePricing)
        }
    }
}

@Composable
private fun ChatUsageCard(chat: ChatUsage, pricing: PricingSettings, active: Boolean) {
    val title = remember(chat.title, active) { (if (active) "● " else "") + chat.title }
    val cost = remember(chat.costUsd) { PricingCatalog.formatUsd(chat.costUsd) }
    val tokensLine = remember(chat.requests, chat.inputTokens, chat.outputTokens, chat.cacheHitPercent) {
        "${chat.requests} запр. · ввод ${formatTokenShort(chat.inputTokens)} · " +
            "вывод ${formatTokenShort(chat.outputTokens)} · кэш " +
            String.format(Locale.US, "%.0f%%", chat.cacheHitPercent)
    }
    val timingLine = remember(
        chat.costUsd,
        chat.savedUsd,
        chat.avgTtftMs,
        chat.avgGenerationMs,
        pricing.usdRubRate
    ) {
        "≈ ${PricingCatalog.formatRub(chat.costUsd, pricing.usdRubRate)} · " +
            "экономия ${PricingCatalog.formatUsd(chat.savedUsd)} · " +
            "ответ ${formatDuration((chat.avgTtftMs + chat.avgGenerationMs).toLong())}"
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (active) SubQAccent.copy(alpha = 0.55f) else SubQBorder.copy(alpha = 0.9f)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) SubQAccent else SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = cost,
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQAccent
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = tokensLine,
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            Text(
                text = timingLine,
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            if (chat.contextLayers.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                ContextLayerBar(chat.contextLayers)
            }
        }
    }
}

/** Нормированная полоска распределения слоёв контекста конкретного чата. */
@Composable
private fun ContextLayerBar(layers: Map<String, Int>) {
    val entries = layers.entries.sortedByDescending { it.value }.take(5)
    val total = entries.sumOf { it.value }.coerceAtLeast(1)
    val colors = listOf(SubQAccent, SubQNeon, SubQWarning, SubQMuted, SubQAccentDim)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        ) {
            entries.forEachIndexed { index, entry ->
                Box(
                    Modifier
                        .weight(entry.value.toFloat() / total)
                        .fillMaxHeight()
                        .background(colors[index % colors.size])
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = entries.joinToString(" · ") { entry ->
                val label = runCatching { ContextLayerId.valueOf(entry.key).labelRu }.getOrDefault(entry.key)
                "$label ${formatTokenShort(entry.value)}"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = SubQMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PricingEditor(pricing: PricingSettings, onSave: (PricingSettings) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var useCustom by remember(pricing) { mutableStateOf(pricing.useCustom) }
    var input by remember(pricing) { mutableStateOf(trimNumber(pricing.inputPerMillion)) }
    var output by remember(pricing) { mutableStateOf(trimNumber(pricing.outputPerMillion)) }
    var cacheRead by remember(pricing) { mutableStateOf(trimNumber(pricing.cacheReadPerMillion)) }
    var cacheWrite by remember(pricing) { mutableStateOf(trimNumber(pricing.cacheWritePerMillion)) }
    var rub by remember(pricing) { mutableStateOf(trimNumber(pricing.usdRubRate)) }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("ТАРИФ")
            Spacer(Modifier.weight(1f))
            Text(
                if (expanded) "Свернуть" else "Изменить",
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        if (!expanded) {
            Text(
                if (pricing.useCustom) "Свой тариф" else "Тарифы моделей по умолчанию",
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            return@Column
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Свой тариф вместо каталога", style = MaterialTheme.typography.bodySmall, color = SubQText)
            Spacer(Modifier.weight(1f))
            Switch(checked = useCustom, onCheckedChange = { useCustom = it })
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PriceField("Ввод $/1M", input, Modifier.weight(1f)) { input = it }
            PriceField("Вывод $/1M", output, Modifier.weight(1f)) { output = it }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PriceField("Кэш-чтение", cacheRead, Modifier.weight(1f)) { cacheRead = it }
            PriceField("Кэш-запись", cacheWrite, Modifier.weight(1f)) { cacheWrite = it }
        }
        Spacer(Modifier.height(6.dp))
        PriceField("Курс, ₽ за \$", rub, Modifier.fillMaxWidth()) { rub = it }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                onSave(
                    PricingSettings(
                        useCustom = useCustom,
                        inputPerMillion = input.toDoubleOrNull() ?: 0.0,
                        outputPerMillion = output.toDoubleOrNull() ?: 0.0,
                        cacheReadPerMillion = cacheRead.toDoubleOrNull() ?: 0.0,
                        cacheWritePerMillion = cacheWrite.toDoubleOrNull() ?: 0.0,
                        usdRubRate = rub.toDoubleOrNull() ?: 90.0
                    )
                )
                expanded = false
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Применить тариф") }
    }
}

@Composable
private fun PriceField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 10.sp) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall,
        modifier = modifier
    )
}

private fun trimNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

@Composable
private fun KpiCard(label: String, value: String, caption: String, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        borderColor = SubQBorder.copy(alpha = 0.9f)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontFamily = SerifFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = SubQAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SubQMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricGraph(
    title: String,
    unit: String,
    stats: MetricStats,
    points: List<TelemetryPoint>,
    value: (TelemetryPoint) -> Double
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, SubQBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        val statsLine = remember(stats.n, stats.p50, stats.p95, unit) {
            "n=${stats.n} · P50 ${formatSpeed(stats.p50)} · P95 ${formatSpeed(stats.p95)} $unit"
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = SubQText
            )
            Text(
                text = statsLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SubQMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        // Тяжёлая геометрия (путь, точки, градиент) пересчитывается только при
        // смене данных или размера: drawWithCache кэширует её между кадрами.
        val values = remember(points, stats) { points.map(value) }
        val max = remember(values, stats) {
            (values.maxOrNull() ?: 0.0).coerceAtLeast(stats.p95).coerceAtLeast(1.0)
        }
        val errorFlags = remember(points) { points.map { it.error } }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val gridYs = listOf(stats.p50, stats.p95)
                        .filter { it > 0 }
                        .map { h - (it / max).toFloat().coerceIn(0f, 1f) * h }
                    val step = if (values.size >= 2) w / (values.size - 1) else 0f
                    val path = Path()
                    val dotCenters = ArrayList<Offset>(values.size)
                    values.forEachIndexed { index, raw ->
                        val x = index * step
                        val y = h - (raw / max).toFloat().coerceIn(0f, 1f) * h
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        dotCenters += Offset(x, y)
                    }
                    val lineBrush = Brush.horizontalGradient(listOf(SubQAccentDim, SubQAccent, SubQNeon))
                    onDrawBehind {
                        gridYs.forEach { y ->
                            drawLine(
                                color = SubQAccentDim.copy(alpha = 0.45f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                        }
                        if (values.size >= 2) {
                            drawPath(path = path, brush = lineBrush, style = Stroke(width = 2.5f))
                            dotCenters.forEachIndexed { index, center ->
                                if (errorFlags.getOrElse(index) { false }) {
                                    drawLine(
                                        color = SubQError,
                                        start = Offset(center.x - 4f, h - 4f),
                                        end = Offset(center.x + 4f, h - 12f),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = SubQError,
                                        start = Offset(center.x + 4f, h - 4f),
                                        end = Offset(center.x - 4f, h - 12f),
                                        strokeWidth = 3f
                                    )
                                } else {
                                    drawCircle(SubQAccent, radius = 2.6f, center = center)
                                }
                            }
                        } else if (values.size == 1) {
                            drawCircle(SubQAccent, radius = 4f, center = Offset(w / 2f, h / 2f))
                        }
                    }
                }
        ) {}
    }
}

@Composable
private fun TimeSplitBar(summary: TelemetrySummary) {
    val api = summary.apiShare.coerceIn(0f, 1f)
    val apiLabel = remember(api, summary.apiMs) {
        "API ${String.format(Locale.US, "%.0f%%", api * 100)} · ${formatDuration(summary.apiMs)}"
    }
    val toolsLabel = remember(api, summary.toolMs) {
        "Инструменты ${String.format(Locale.US, "%.0f%%", (1 - api) * 100)} · ${formatDuration(summary.toolMs)}"
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(SubQBorder)
        ) {
            Row(Modifier.fillMaxWidth()) {
                if (api > 0f) {
                    Box(
                        Modifier
                            .weight(api)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(SubQAccentDim, SubQAccent)))
                    )
                }
                if (api < 1f) {
                    Box(
                        Modifier
                            .weight(1f - api)
                            .fillMaxHeight()
                            .background(SubQWarning.copy(alpha = 0.75f))
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                apiLabel,
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier.weight(1f)
            )
            Text(
                toolsLabel,
                style = MaterialTheme.typography.labelSmall,
                color = SubQWarning
            )
        }
    }
}

@Composable
private fun TokenBreakdown(summary: TelemetrySummary) {
    val cached = summary.cachedTokens.coerceAtLeast(0)
    val uncached = summary.uncachedInputTokens.coerceAtLeast(0)
    val output = summary.outputTokens.coerceAtLeast(0)
    val total = (cached + uncached + output).coerceAtLeast(1)
    val formatted = remember(cached, uncached, output) {
        listOf(
            Triple(cached, SubQAccent, formatTokenShort(cached)),
            Triple(uncached, SubQNeon, formatTokenShort(uncached)),
            Triple(output, SubQWarning, formatTokenShort(output))
        )
    }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(SubQBorder)
        ) {
            Row(Modifier.fillMaxWidth()) {
                listOf(
                    Triple(cached, SubQAccent, "Кэш"),
                    Triple(uncached, SubQNeon, "Ввод"),
                    Triple(output, SubQWarning, "Вывод")
                ).forEach { (value, color, _) ->
                    if (value > 0) {
                        Box(
                            Modifier
                                .weight(value.toFloat() / total)
                                .fillMaxHeight()
                                .background(color)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val labels = listOf("Кэш", "Ввод без кэша", "Вывод")
        formatted.forEachIndexed { index, (_, color, valueText) ->
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = labels[index],
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQText
                )
            }
        }
    }
}
