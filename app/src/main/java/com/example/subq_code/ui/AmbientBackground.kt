package com.example.subq_code.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.subq_code.data.AppTheme
import com.example.subq_code.ui.theme.SubQCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Aura(
    val color: Color,
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val driftX: Float,
    val driftY: Float,
    val speedX: Float,
    val speedY: Float,
    val phase: Float,
    val alpha: Float
)

private val Auras = listOf(
    Aura(Color(0xFF1E1B4B), 0.12f, 0.18f, 1.00f, 0.08f, 0.06f, 0.13f, 0.09f, 0.0f, 0.18f),
    Aura(Color(0xFF3B82F6), 0.85f, 0.32f, 0.85f, 0.07f, 0.09f, 0.17f, 0.11f, 1.7f, 0.12f),
    Aura(Color(0xFF10B981), 0.22f, 0.78f, 0.90f, 0.09f, 0.05f, 0.10f, 0.16f, 3.1f, 0.12f),
    Aura(Color(0xFFFACC15), 0.78f, 0.12f, 0.38f, 0.05f, 0.04f, 0.21f, 0.14f, 4.4f, 0.09f),
    Aura(Color(0xFFF97316), 0.62f, 0.88f, 0.52f, 0.06f, 0.05f, 0.12f, 0.19f, 2.2f, 0.09f)
)

private val TerminalCanvasColor = Color(0xFF05070A)
private val TerminalGridColor = Color(0xFF4ADE80).copy(alpha = 0.045f)
private val TerminalGlowColor = Color(0xFF4ADE80).copy(alpha = 0.07f)

private class AuraDraw(
    val brush: Brush,
    val radius: Float,
    val center: Offset
)

/**
 * Живой mesh-gradient в палитре SubQ: медленно дрейфующие радиальные ауры
 * поверх глубокого космического холста. Время читается в draw-фазе Canvas,
 * поэтому кадры рисуются без рекомпозиций.
 *
 * Тяжёлые Brush создаются в drawWithCache (обновляются ~10 раз в секунду вместе
 * с временем, а не на каждом кадре), а в лямбде отрисовки остаются только draw-вызовы.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    theme: AppTheme = AppTheme.LIQUID_GLASS
) {
    if (theme == AppTheme.PRO_TERMINAL) {
        TerminalAmbientBackground(modifier)
    } else {
        LiquidGlassAmbientBackground(modifier)
    }
}

@Composable
private fun LiquidGlassAmbientBackground(modifier: Modifier) {
    val time by produceState(0f) {
        val start = withFrameMillis { it }
        var lastStep = -1L
        while (true) {
            withFrameMillis { now ->
                val step = ((now - start) / 100L) % 210L
                if (step != lastStep) {
                    lastStep = step
                    value = step / 210f
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(SubQCanvas)
            .drawWithCache {
                // Кэш пересчитывается только при смене размера или тика времени (10 Гц).
                val t = time * 2f * PI.toFloat()
                val w = size.width
                val h = size.height
                val auraDraws = ArrayList<AuraDraw>(Auras.size)
                for (i in Auras.indices) {
                    val aura = Auras[i]
                    val cx = w * (aura.cx + aura.driftX * sin(t * aura.speedX + aura.phase))
                    val cy = h * (aura.cy + aura.driftY * cos(t * aura.speedY + aura.phase * 1.7f))
                    val radius = w * aura.radius * (1f + 0.10f * sin(t * 0.23f + aura.phase))
                    val center = Offset(cx, cy)
                    auraDraws.add(
                        AuraDraw(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    aura.color.copy(alpha = aura.alpha),
                                    aura.color.copy(alpha = aura.alpha * 0.45f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    )
                }
                val vignette = Brush.radialGradient(
                    colors = listOf(Color.Transparent, SubQCanvas.copy(alpha = 0.35f)),
                    center = Offset(w / 2f, h * 0.40f),
                    radius = maxOf(w, h) * 0.78f
                )
                onDrawBehind {
                    for (i in auraDraws.indices) {
                        val aura = auraDraws[i]
                        drawCircle(brush = aura.brush, radius = aura.radius, center = aura.center)
                    }
                    // Виньетка держит края тёмными и не мешает читать текст.
                    drawRect(brush = vignette)
                }
            }
    )
}

@Composable
private fun TerminalAmbientBackground(modifier: Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(TerminalCanvasColor)
            .drawWithCache {
                // Сетка строится один раз на размер экрана и рисуется одним Path:
                // никаких blur-шейдеров и пересоздания линий при скролле/кадрах.
                val gridPath = Path()
                val step = 28.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    gridPath.moveTo(x, 0f)
                    gridPath.lineTo(x, size.height)
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    gridPath.moveTo(0f, y)
                    gridPath.lineTo(size.width, y)
                    y += step
                }
                val gridStroke = Stroke(width = 1f)
                val glowCenter = Offset(size.width * 0.15f, size.height * 0.12f)
                val glowRadius = size.width * 0.85f
                val glow = Brush.radialGradient(
                    colors = listOf(TerminalGlowColor, Color.Transparent),
                    center = glowCenter,
                    radius = glowRadius
                )
                onDrawBehind {
                    drawPath(path = gridPath, color = TerminalGridColor, style = gridStroke)
                    drawCircle(brush = glow, radius = glowRadius, center = glowCenter)
                }
            }
    )
}
