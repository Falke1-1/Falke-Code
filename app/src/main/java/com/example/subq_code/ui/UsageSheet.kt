package com.example.subq_code.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.data.PricingSettings
import com.example.subq_code.data.TelemetryPoint
import com.example.subq_code.data.TelemetrySample
import com.example.subq_code.data.TelemetrySummary
import com.example.subq_code.data.UsagePeriod
import com.example.subq_code.data.UsageTelemetry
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
@Composable
fun UsagePanel(
    samples: List<TelemetrySample>,
    chatTitles: Map<Long, String> = emptyMap(),
    activeChatId: Long? = null,
    pricing: PricingSettings = PricingSettings(),
    apiPricing: Map<String, ModelPricing> = emptyMap(),
    onSavePricing: (PricingSettings) -> Unit = {},
    onDismiss: () -> Unit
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

    Column(
        Modifier
            .fillMaxWidth()
            .background(SubQGlassDense)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.16f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), SubQBorder)),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Расход и время",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SubQText,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Закрыть",
                style = MaterialTheme.typography.labelLarge,
                color = SubQMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (summary.requests == 0) "Пока нет запросов за этот период"
            else "Запросов: ${summary.requests} · ошибок: ${summary.errorCount}",
            style = MaterialTheme.typography.labelSmall,
            color = SubQMuted
        )
        Spacer(Modifier.height(12.dp))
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
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard(
                "Всего токенов",
                formatTokenShort(summary.totalTokens),
                "ввод ${formatTokenShort(summary.uncachedInputTokens + summary.cachedTokens)} · вывод ${formatTokenShort(summary.outputTokens)}",
                Modifier.weight(1f)
            )
            KpiCard(
                "Попадания в кэш",
                String.format(Locale.US, "%.0f%%", summary.cacheHitPercent),
                "из ${formatTokenShort(summary.cachedTokens + summary.uncachedInputTokens)} ввода",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard(
                "Общее время",
                formatDuration(summary.totalTimeMs),
                "API ${formatDuration(summary.apiMs)} · инструменты ${formatDuration(summary.toolMs)}",
                Modifier.weight(1f)
            )
            KpiCard(
                "Скорость вывода",
                "${formatSpeed(summary.avgOutputTps)} tok/s",
                "P50 ${formatSpeed(summary.generationSpeed.p50)} · P95 ${formatSpeed(summary.generationSpeed.p95)}",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard(
                "Первый токен (TTFT)",
                "${formatSpeed(summary.avgTtftMs)} мс",
                "P50 ${formatSpeed(summary.ttft.p50)} · P95 ${formatSpeed(summary.ttft.p95)} мс",
                Modifier.weight(1f)
            )
            KpiCard(
                "Вызовы инструментов",
                "${summary.toolCalls}",
                "успешно ${summary.toolCalls - summary.toolFailures} · безуспешно ${summary.toolFailures}",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard(
                "Стоимость",
                PricingCatalog.formatUsd(summary.costUsd),
                "≈ ${PricingCatalog.formatRub(summary.costUsd, pricing.usdRubRate)} · по тарифам моделей",
                Modifier.weight(1f)
            )
            KpiCard(
                "Экономия кэша",
                PricingCatalog.formatUsd(summary.savedUsd),
                "Prefix Cache · ${formatTokenShort(summary.cachedTokens)} прочитано",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiCard(
                "Средний ответ",
                formatDuration(summary.avgResponseMs.toLong()),
                "TTFT ${formatSpeed(summary.avgTtftMs)} мс · генерация",
                Modifier.weight(1f)
            )
            KpiCard(
                "Запись в кэш",
                formatTokenShort(summary.cacheWriteTokens),
                "токенов cache write за период",
                Modifier.weight(1f)
            )
        }
        if (summary.chats.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("ПО ЧАТАМ")
            Spacer(Modifier.height(8.dp))
            summary.chats.forEach { chat ->
                ChatUsageCard(chat, pricing, active = chat.chatId == activeChatId)
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("ДИНАМИКА")
        Spacer(Modifier.height(8.dp))
        MetricGraph(
            title = "Эффективная скорость",
            unit = "tok/s",
            stats = summary.effectiveSpeed,
            points = summary.points,
            value = { it.effectiveTps }
        )
        Spacer(Modifier.height(8.dp))
        MetricGraph(
            title = "Скорость генерации",
            unit = "tok/s",
            stats = summary.generationSpeed,
            points = summary.points,
            value = { it.outputTps }
        )
        Spacer(Modifier.height(8.dp))
        MetricGraph(
            title = "Первый токен (TTFT)",
            unit = "мс",
            stats = summary.ttft,
            points = summary.points,
            value = { it.ttftMs.toDouble() }
        )
        Spacer(Modifier.height(16.dp))
        SectionLabel("ВРЕМЯ")
        Spacer(Modifier.height(8.dp))
        TimeSplitBar(summary)
        Spacer(Modifier.height(16.dp))
        SectionLabel("ТОКЕНЫ")
        Spacer(Modifier.height(8.dp))
        TokenBreakdown(summary)
        if (summary.models.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionLabel("МОДЕЛИ")
            Spacer(Modifier.height(8.dp))
            summary.models.forEach { model ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = model.model,
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${model.requests} · ${formatSpeed(model.avgOutputTps)} tok/s" +
                            if (model.errors > 0) " · ошибок ${model.errors}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PricingEditor(pricing = pricing, onSave = onSavePricing)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChatUsageCard(chat: ChatUsage, pricing: PricingSettings, active: Boolean) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (active) SubQAccent.copy(alpha = 0.55f) else SubQBorder.copy(alpha = 0.9f)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (active) "● " else "") + chat.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) SubQAccent else SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = PricingCatalog.formatUsd(chat.costUsd),
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQAccent
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${chat.requests} запр. · ввод ${formatTokenShort(chat.inputTokens)} · " +
                    "вывод ${formatTokenShort(chat.outputTokens)} · кэш " +
                    String.format(Locale.US, "%.0f%%", chat.cacheHitPercent),
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted
            )
            Text(
                text = "≈ ${PricingCatalog.formatRub(chat.costUsd, pricing.usdRubRate)} · " +
                    "экономия ${PricingCatalog.formatUsd(chat.savedUsd)} · " +
                    "ответ ${formatDuration((chat.avgTtftMs + chat.avgGenerationMs).toLong())}",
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
                    fontWeight = FontWeight.Bold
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
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = SubQText
            )
            Text(
                text = "n=${stats.n} · P50 ${formatSpeed(stats.p50)} · P95 ${formatSpeed(stats.p95)} $unit",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SubQMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        val values = points.map(value)
        val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(stats.p95).coerceAtLeast(1.0)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val w = size.width
            val h = size.height
            // Сетка P50/P95.
            listOf(stats.p50, stats.p95).forEach { line ->
                if (line > 0) {
                    val y = h - (line / max).toFloat().coerceIn(0f, 1f) * h
                    drawLine(
                        color = SubQAccentDim.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }
            }
            if (values.size >= 2) {
                val step = w / (values.size - 1)
                val path = Path()
                values.forEachIndexed { index, raw ->
                    val x = index * step
                    val y = h - (raw / max).toFloat().coerceIn(0f, 1f) * h
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(listOf(SubQAccentDim, SubQAccent, SubQNeon)),
                    style = Stroke(width = 2.5f)
                )
                points.forEachIndexed { index, point ->
                    val x = index * step
                    val y = h - (value(point) / max).toFloat().coerceIn(0f, 1f) * h
                    if (point.error) {
                        drawLine(
                            color = SubQError,
                            start = Offset(x - 4f, h - 4f),
                            end = Offset(x + 4f, h - 12f),
                            strokeWidth = 3f
                        )
                        drawLine(
                            color = SubQError,
                            start = Offset(x + 4f, h - 4f),
                            end = Offset(x - 4f, h - 12f),
                            strokeWidth = 3f
                        )
                    } else {
                        drawCircle(SubQAccent, radius = 2.6f, center = Offset(x, y))
                    }
                }
            } else if (values.size == 1) {
                drawCircle(
                    SubQAccent,
                    radius = 4f,
                    center = Offset(w / 2f, h - (values[0] / max).toFloat().coerceIn(0f, 1f) * h)
                )
            }
        }
    }
}

@Composable
private fun TimeSplitBar(summary: TelemetrySummary) {
    val api = summary.apiShare.coerceIn(0f, 1f)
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
                "API ${String.format(Locale.US, "%.0f%%", api * 100)} · ${formatDuration(summary.apiMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Инструменты ${String.format(Locale.US, "%.0f%%", (1 - api) * 100)} · ${formatDuration(summary.toolMs)}",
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
        listOf(
            Triple(cached, SubQAccent, "Кэш"),
            Triple(uncached, SubQNeon, "Ввод без кэша"),
            Triple(output, SubQWarning, "Вывод")
        ).forEach { (value, color, label) ->
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatTokenShort(value),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQText
                )
            }
        }
    }
}
