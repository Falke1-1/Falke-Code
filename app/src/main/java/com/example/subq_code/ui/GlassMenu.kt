package com.example.subq_code.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQText

/** Глубокий синий тинт стеклянных меню (#CC0B1324 поверх размытия). */
val GlassMenuTint = Color(0xCC0B1324)

/** Ледяная обводка верхней и боковых кромок панели в тон логотипа F_. */
fun iceEdgeBrush(): Brush = Brush.verticalGradient(
    0f to FalkeIceBorder.copy(alpha = 0.65f),
    0.10f to FalkeIceBorder.copy(alpha = 0.30f),
    0.55f to FalkeIceBorder.copy(alpha = 0.10f),
    1f to Color.Transparent
)

/**
 * Стеклянное меню в стиле Apple Liquid Glass вместо глухой ModalBottomSheet:
 * реальное размытие контента под панелью, глубокий синий тинт, ледяная обводка
 * 0.8 dp по верхнему и боковым краям и пружинное появление снизу.
 *
 * Панель остаётся в композиции до конца анимации закрытия, контент скрытых
 * меню не составляется.
 */
@Composable
fun GlassMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // Только translationY + alpha: дешёвая GPU-анимация без рескейла текста.
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "glassMenuProgress"
    )
    // Системный «Назад» закрывает меню, а не приложение.
    androidx.activity.compose.BackHandler(enabled = visible) { onDismiss() }
    if (!visible && progress <= 0.01f) return

    val density = LocalDensity.current
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    val alpha = progress.coerceIn(0f, 1f)

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * alpha))
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (1f - alpha) * with(density) { 180.dp.toPx() }
                    this.alpha = alpha
                }
                .clip(shape)
                // Никакого живого блюра на всё окно: Haze остаётся только на
                // компактной шапке и приборке. Здесь лёгкий многослойный
                // градиент Liquid Glass, который Helio G99 рисует в 60 FPS.
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xEB0B1324),
                        0.55f to Color(0xF00A111F),
                        1f to Color(0xF2080E1B)
                    )
                )
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.07f),
                        0.22f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.12f)
                    )
                )
                .border(width = 0.8.dp, brush = iceEdgeBrush(), shape = shape)
                // Тап по самой панели не закрывает меню.
                .clickable(interactionSource = panelInteraction, indication = null) {}
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.invoke()
                if (icon != null) Spacer(Modifier.size(8.dp))
                Text(
                    text = title,
                    fontFamily = SerifFontFamily,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.titleLarge,
                    color = SubQText,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(interactionSource = closeInteraction, indication = null, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Закрыть",
                        tint = SubQMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** Стеклянная секция меню: заголовок антиквой и содержимое. */
@Composable
fun GlassSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = title,
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.titleMedium,
            color = SubQText
        )
        Spacer(Modifier.height(6.dp))
        content()
    }
}

/** Ряд «подпись — значение» для метрик меню: число набрано антиквой. */
@Composable
fun GlassMetricRow(label: String, value: String, accent: Color = SubQAccent) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted
        )
        Text(
            text = value,
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}
