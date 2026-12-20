package com.example.subq_code.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQMuted
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/** Ледяная рамка приборки в тон логотипа F_. */
val FalkeIceBorder = Color(0xFFBDE0FE)

/**
 * Единый стиль живого стекла Falke: аппаратное размытие 18 dp с минимальной
 * зернистостью. Применяется только к статичным слоям (шапка и приборка).
 */
fun Modifier.falkeGlass(state: HazeState, blurRadius: Dp = 18.dp): Modifier =
    hazeEffect(state) {
        this.blurRadius = blurRadius
        noiseFactor = 0.02f
    }

/** Вкладки плавающей нижней приборки. */
enum class DockTab(val label: String) {
    CHAT("Чат"),
    VOICE("Голос"),
    PROJECT("Проект"),
    USAGE("Расход")
}

/**
 * Плавающая стеклянная приборка в стиле iOS / мобильного X: реальное размытие
 * контента под ней (Haze), тонкая ледяная рамка и электрик-синяя пружинная
 * «капля» подсветки активной вкладки. Капля двигается через graphicsLayer,
 * поэтому анимация не вызывает рекомпозицию кадров.
 */
@Composable
fun FalkeGlassDock(
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(62.dp)
            .clip(shape)
            .falkeGlass(hazeState)
            .background(SubQSurfaceTint)
            .border(
                width = 0.8.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        FalkeIceBorder.copy(alpha = 0.55f),
                        FalkeIceBorder.copy(alpha = 0.12f),
                        FalkeIceBorder.copy(alpha = 0.30f)
                    )
                ),
                shape = shape
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / DockTab.entries.size
            val selectedIndex = DockTab.entries.indexOf(selected)
            val dropOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "dockDrop"
            )
            // Электрик-синяя «капля»: translateX анимируется в graphicsLayer.
            Box(
                Modifier
                    .width(tabWidth)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = dropOffset.toPx() }
                    .padding(horizontal = 3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.radialGradient(
                            listOf(
                                SubQAccent.copy(alpha = 0.42f),
                                SubQAccent.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .border(0.8.dp, SubQAccent.copy(alpha = 0.50f), RoundedCornerShape(50))
            )
            Row(Modifier.fillMaxSize()) {
                DockTab.entries.forEach { tab ->
                    val active = tab == selected
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        DockGlyph(tab = tab, tint = if (active) SubQAccent else SubQMuted)
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontFamily = SerifFontFamily,
                            fontWeight = FontWeight.Medium,
                            color = if (active) SubQAccent else SubQMuted
                        )
                    }
                }
            }
        }
    }
}

/** Полупрозрачная подложка стекла: фон всё равно размывается Haze. */
private val SubQSurfaceTint = Color(0x3312151E)

@Composable
private fun DockGlyph(tab: DockTab, tint: Color) {
    when (tab) {
        DockTab.CHAT -> Canvas(Modifier.width(22.dp).height(20.dp)) {
            val stroke = size.width * 0.08f
            val bubble = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = stroke,
                        top = stroke,
                        right = size.width - stroke,
                        bottom = size.height * 0.72f,
                        cornerRadius = CornerRadius(size.height * 0.22f)
                    )
                )
            }
            drawPath(bubble, tint, style = Stroke(width = stroke))
            drawLine(
                tint,
                Offset(size.width * 0.30f, size.height * 0.72f),
                Offset(size.width * 0.24f, size.height * 0.95f),
                strokeWidth = stroke
            )
            drawLine(
                tint,
                Offset(size.width * 0.24f, size.height * 0.95f),
                Offset(size.width * 0.44f, size.height * 0.72f),
                strokeWidth = stroke
            )
        }

        DockTab.VOICE -> VoiceMicIcon(tint = tint, iconSize = 22.dp)

        DockTab.PROJECT -> Icon(
            imageVector = FolderIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.width(22.dp).height(20.dp)
        )

        DockTab.USAGE -> Canvas(Modifier.width(22.dp).height(20.dp)) {
            val barWidth = size.width * 0.18f
            val gap = (size.width - barWidth * 3) / 2f
            listOf(0.45f, 0.95f, 0.65f).forEachIndexed { index, fraction ->
                val h = size.height * fraction
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(index * (barWidth + gap), size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
            }
        }
    }
}
