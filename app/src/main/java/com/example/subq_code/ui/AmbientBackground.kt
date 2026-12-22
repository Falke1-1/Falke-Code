package com.example.subq_code.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * Живой mesh-gradient в палитре SubQ: медленно дрейфующие радиальные ауры
 * поверх глубокого космического холста. Время читается в draw-фазе Canvas,
 * поэтому кадры рисуются без рекомпозиций.
 *
 * Дрейф аур намеренно обновляется ~10 раз в секунду, а не на каждый кадр:
 * за 21-секундный цикл смещение за 100 мс меньше пикселя, но полноэкранные
 * радиальные градиенты не растеризуются 60 раз в секунду на слабых GPU.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    theme: AppTheme = AppTheme.LIQUID_GLASS
) {
    val terminal = theme == AppTheme.PRO_TERMINAL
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

    Canvas(modifier.fillMaxSize().background(if (terminal) Color(0xFF05070A) else SubQCanvas)) {
        val t = time * 2f * PI.toFloat()
        val w = size.width
        val h = size.height

        // Pro Terminal: ровная сетка и холодный зелёный отсвет вместо аур.
        if (terminal) {
            val step = 28f
            var x = 0f
            while (x <= w) {
                drawLine(
                    color = Color(0xFF4ADE80).copy(alpha = 0.045f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y <= h) {
                drawLine(
                    color = Color(0xFF4ADE80).copy(alpha = 0.045f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
                y += step
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4ADE80).copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.15f, h * 0.12f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.15f, h * 0.12f)
            )
            return@Canvas
        }

        Auras.forEach { aura ->
            val cx = w * (aura.cx + aura.driftX * sin(t * aura.speedX + aura.phase))
            val cy = h * (aura.cy + aura.driftY * cos(t * aura.speedY + aura.phase * 1.7f))
            val radius = w * aura.radius * (1f + 0.10f * sin(t * 0.23f + aura.phase))
            val center = Offset(cx, cy)
            drawCircle(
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
        }

        // Виньетка держит края тёмными и не мешает читать текст.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, SubQCanvas.copy(alpha = 0.35f)),
                center = Offset(w / 2f, h * 0.40f),
                radius = maxOf(w, h) * 0.78f
            )
        )
    }
}
