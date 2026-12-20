package com.example.subq_code.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupPositionProvider
import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentDim
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQText
import java.util.Locale

const val CONTEXT_WINDOW_TOKENS = 200_000

/** Короткий счётчик для строки композера: 480, 1.2K, 200K, 1.2M. */
fun formatTokenShort(value: Int): String {
    val v = value.coerceAtLeast(0)
    val raw = when {
        v < 1_000 -> return v.toString()
        v < 1_000_000 -> String.format(Locale.US, "%.1fK", v / 1_000f)
        else -> String.format(Locale.US, "%.1fM", v / 1_000_000f)
    }
    return raw.replace(Regex("\\.0([KM])$"), "$1")
}

/** Позиционирует поповер над элементом-якорем, по центру по горизонтали. */
class AboveAnchorPopupPositionProvider(private val marginPx: Int = 8) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = (anchorBounds.left + anchorBounds.width / 2 - popupContentSize.width / 2)
            .coerceIn(
                marginPx,
                (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
            )
        val y = (anchorBounds.top - popupContentSize.height - marginPx)
            .coerceIn(
                marginPx,
                (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
            )
        return IntOffset(x, y)
    }
}

fun formatTokenCount(value: Int): String =
    value.toString().reversed().chunked(3).joinToString(" ").reversed()

fun formatContextPercent(fraction: Float): String =
    String.format(Locale.US, "%.1f%%", fraction.coerceIn(0f, 1f) * 100f)

/** Стеклянная карточка «Использование контекста» над капсулой ввода. */
@Composable
fun ContextUsagePopover(
    usedTokens: Int,
    percent: Float,
    windowTokens: Int,
    isCompressing: Boolean,
    onCompress: () -> Unit,
    onDismiss: () -> Unit,
    layers: List<ContextLayer> = emptyList(),
    costUsd: Double = 0.0,
    savedUsd: Double = 0.0,
    usdRubRate: Double = 90.0
) {
    val hasWindow = windowTokens > 0
    val remaining = if (hasWindow) (windowTokens - usedTokens).coerceAtLeast(0) else 0
    val fraction = percent.coerceIn(0f, 1f)

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 18.dp,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(SubQGlassDense)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            SubQBorder.copy(alpha = 0.85f)
                        )
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Использование контекста",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SubQText,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatContextPercent(fraction),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SubQText
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(SubQBorder)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(SubQAccentDim, SubQAccent)))
                )
            }
            Spacer(Modifier.height(14.dp))
            ContextStatRow("Использовано", "${formatTokenCount(usedTokens)} токенов")
            Spacer(Modifier.height(8.dp))
            ContextStatRow(
                "Окно контекста",
                if (hasWindow) "${formatTokenCount(windowTokens)} токенов"
                else "авто · узнаётся у провайдера"
            )
            if (hasWindow) {
                Spacer(Modifier.height(8.dp))
                ContextStatRow("Осталось", "${formatTokenCount(remaining)} токенов")
            }
            Spacer(Modifier.height(8.dp))
            ContextStatRow(
                "Потрачено",
                "${PricingCatalog.formatUsd(costUsd)} · ${PricingCatalog.formatRub(costUsd, usdRubRate)}"
            )
            if (savedUsd > 0.0) {
                Spacer(Modifier.height(8.dp))
                ContextStatRow("Экономия кэша", PricingCatalog.formatUsd(savedUsd))
            }
            if (layers.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Слои контекста",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatTokenShort(layers.sumOf { it.tokens }) + " tok",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                val total = layers.sumOf { it.tokens }
                layers.forEach { layer ->
                    Spacer(Modifier.height(6.dp))
                    ContextStatRow(
                        layer.labelRu,
                        when {
                            total <= 0 -> "0"
                            // Без точного usage проценты от оценки вводили бы в заблуждение.
                            usedTokens <= 0 -> formatTokenShort(layer.tokens) + " tok"
                            else -> "${formatTokenShort(layer.tokens)} · ${
                                String.format(Locale.US, "%.0f%%", layer.tokens * 100f / total)
                            }"
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SubQBorder)
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onCompress,
                    enabled = !isCompressing,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (isCompressing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = SubQAccent
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = "Сжать контекст",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQAccent
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Закрыть",
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextStatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = SubQText
        )
    }
}
