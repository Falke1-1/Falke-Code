package com.example.subq_code.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlueLogo
import com.example.subq_code.ui.theme.SubQGreen
import com.example.subq_code.ui.theme.SubQOrange
import com.example.subq_code.ui.theme.SubQWarning
import com.example.subq_code.ui.theme.SubQYellow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private const val GRID_W = 24f
private const val GRID_H = 18f

/** Фирменный мятный огонёк клавиш жучка: часть его исходной палитры, не бренда приложения. */
private val BugKeyGlow = Color(0xFF2BE6B0)

enum class BugMood { IDLE, CODING, THINKING }

/** Мимика жучка в голосовом чате: обычная, милая (мягкий голос) или строгие очки. */
enum class BugLook { DEFAULT, CUTE, SMART }

data class SubQBugPalette(
    val body: Color,
    val bodyLight: Color,
    val bodyDark: Color,
    val eye: Color,
    val laptop: Color,
    val laptopShade: Color,
    val screenGlow: Color
) {
    companion object {
        val Indigo = SubQBugPalette(
            body = Color(0xFF2B3572),
            bodyLight = Color(0xFF4351A0),
            bodyDark = Color(0xFF191F4C),
            eye = Color(0xFF070910),
            laptop = Color(0xFFE9EDF5),
            laptopShade = Color(0xFFB7C0D1),
            screenGlow = Color(0xFF9CC4FF)
        )
    }
}

/**
 * Фирменный воксельный маскот Falke Bug, нарисованный целиком на Canvas.
 *
 * Все анимации читаются в draw-фазе (State.value внутри Canvas), поэтому
 * каждый кадр перерисовывается без рекомпозиции — ровные 60 FPS.
 *
 * @param mood IDLE (покачивается, моргает, корчит `> <`), CODING (ноутбук,
 * стучащие лапки, летящие пиксели кода) или THINKING (пиксельные очки).
 * @param compact упрощённый вариант для строки статуса.
 * @param interactive тап по жуку: подпрыгивает и меняет эмоцию.
 * @param look мимика: CUTE (большие глазки и румянец), SMART (строгие очки).
 * @param patrol горизонтальное смещение в клетках сетки (прогулка по сцене), читается в draw-фазе.
 * @param facing масштаб по X от 1 до -1: плавный разворот жучка, читается в draw-фазе.
 * @param rhythmHop дополнительный ритмичный подскок (0..~0.6) поверх тапа.
 * @param onTap вызывается после принятого тапа (с учётом внутреннего кулдауна).
 */
@Composable
fun SubQBug(
    modifier: Modifier = Modifier,
    mood: BugMood = BugMood.IDLE,
    compact: Boolean = false,
    interactive: Boolean = false,
    palette: SubQBugPalette = SubQBugPalette.Indigo,
    look: BugLook = BugLook.DEFAULT,
    patrol: () -> Float = { 0f },
    facing: () -> Float = { 1f },
    /** Наклон корпуса в градусах, читается в draw-фазе (живая реакция на голос). */
    lean: () -> Float = { 0f },
    rhythmHop: Float = 0f,
    onTap: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "subqBug")
    val bob = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val blink = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "blink"
    )
    val sillyCycle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "silly"
    )
    val typing = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(130, easing = LinearEasing)),
        label = "typing"
    )
    val pixelRise = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "pixels"
    )
    val glow = transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )

    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    var tappedSilly by remember { mutableStateOf(false) }
    val hop = remember { Animatable(0f) }

    LaunchedEffect(tapCount) {
        if (tapCount == 0) return@LaunchedEffect
        tappedSilly = true
        hop.snapTo(0f)
        hop.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
        hop.animateTo(0f, tween(300, easing = FastOutLinearInEasing))
        kotlinx.coroutines.delay(900)
        tappedSilly = false
    }

    Canvas(
        modifier = modifier.then(
            if (interactive) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    // Кулдаун 700 мс: частые тапы не сбивают spring-прыжок и смену эмоций.
                    val now = System.currentTimeMillis()
                    if (now - lastTapAt >= 700L) {
                        lastTapAt = now
                        tapCount++
                        onTap?.invoke()
                    }
                }
            } else {
                Modifier
            }
        )
    ) {
        val u = min(size.width / GRID_W, size.height / GRID_H)
        val ox = (size.width - GRID_W * u) / 2f
        val oy = (size.height - GRID_H * u) / 2f
        translate(ox + patrol() * u, oy) {
            rotate(degrees = lean(), pivot = Offset(12f * u, 9f * u)) {
            scale(scaleX = facing(), scaleY = 1f, pivot = Offset(12f * u, 9f * u)) {
                drawSubQBug(
                    u = u,
                    mood = mood,
                    compact = compact,
                    palette = palette,
                    look = look,
                    bob = bob.value,
                    blink = blinkWindow(blink.value),
                    silly = tappedSilly ||
                        (mood == BugMood.IDLE && !compact && sillyCycle.value in 0.62f..0.78f),
                    typing = typing.value,
                    pixelRise = pixelRise.value,
                    glow = glow.value,
                    hop = (hop.value + rhythmHop).coerceAtMost(1.3f)
                )
            }
            }
        }
    }
}

private fun blinkWindow(cycle: Float): Float = when {
    cycle in 0.88f..0.94f -> 1f - abs((cycle - 0.91f) / 0.03f)
    else -> 0f
}

// ---------------- Мини-жучки для панели субагентов (26×26 dp) ----------------

/** Три роли-жучка в компактной панели субагентов. */
enum class SubagentBugVariant(val label: String) {
    EXPLORE("Explore"),
    CODER("Coder"),
    REVIEWER("Reviewer")
}

/**
 * Мини-вариация фирменного пиксельного Falke Bug для панели субагентов:
 * - [SubagentBugVariant.EXPLORE] — жучок с лупой (покачивает лупой, пока ищет);
 * - [SubagentBugVariant.CODER] — жучок за ноутбуком (мерцает экран, пока пишет код);
 * - [SubagentBugVariant.REVIEWER] — жучок с гаечным ключом (подсвечивает Fixing,
 *   пока субагент исправляет синтаксическую ошибку).
 *
 * `rememberInfiniteTransition` создаётся ТОЛЬКО при `animating = true`
 * (активная панель, статус RUNNING и заряд выше 20%), поэтому при
 * DONE/ERROR/WAITING или низком заряде анимация полностью отключена
 * и кадр рисуется статично.
 */
@Composable
fun SubagentBugIcon(
    variant: SubagentBugVariant,
    animating: Boolean,
    fixing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val phase = if (animating) {
        val transition = rememberInfiniteTransition(label = "subagentBug_${variant.name}")
        val durationMs = when (variant) {
            SubagentBugVariant.EXPLORE -> 900
            SubagentBugVariant.CODER -> 260
            SubagentBugVariant.REVIEWER -> 1100
        }
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing)),
            label = "subagentPhase"
        )
        value
    } else {
        0f
    }
    Canvas(modifier) {
        val u = min(size.width, size.height) / 26f
        val ox = (size.width - 26f * u) / 2f
        val oy = (size.height - 26f * u) / 2f
        translate(ox, oy) {
            drawOval(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(6.5f * u, 17.0f * u),
                size = Size(12f * u, 1.4f * u)
            )
            translate(left = 0f, top = 1.6f * u) {
                drawBug(
                    u = u,
                    mood = if (variant == SubagentBugVariant.CODER) BugMood.CODING else BugMood.IDLE,
                    compact = true,
                    palette = SubQBugPalette.Indigo,
                    look = BugLook.DEFAULT,
                    blink = 0f,
                    silly = false,
                    typing = phase,
                    pixelRise = phase,
                    glow = 1f
                )
            }
            when (variant) {
                SubagentBugVariant.EXPLORE -> drawSubagentMagnifier(u, phase, animating)
                SubagentBugVariant.CODER -> Unit
                SubagentBugVariant.REVIEWER -> drawSubagentWrench(u, phase, fixing, animating)
            }
        }
    }
}

private fun DrawScope.drawSubagentMagnifier(u: Float, phase: Float, animating: Boolean) {
    val angle = if (animating) sin(phase * 2f * PI.toFloat()) * 18f else 0f
    rotate(degrees = angle, pivot = Offset(19.0f * u, 7.2f * u)) {
        // Ручка лупы
        drawLine(
            color = SubQAccent,
            start = Offset(21.0f * u, 8.8f * u),
            end = Offset(23.8f * u, 11.7f * u),
            strokeWidth = 1.5f * u,
            cap = StrokeCap.Round
        )
        // Стекло и блик
        drawCircle(
            color = Color(0xFFBFE3FF),
            radius = 3.1f * u,
            center = Offset(19.1f * u, 6.6f * u),
            style = Stroke(width = 1.15f * u)
        )
        drawCircle(
            color = Color(0xFF0B1220).copy(alpha = 0.45f),
            radius = 2.25f * u,
            center = Offset(19.1f * u, 6.6f * u)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 0.55f * u,
            center = Offset(18.2f * u, 5.8f * u)
        )
    }
}

private fun DrawScope.drawSubagentWrench(u: Float, phase: Float, fixing: Boolean, animating: Boolean) {
    val angle = if (animating) sin(phase * 2f * PI.toFloat()) * 12f else 0f
    val color = if (fixing) SubQWarning else Color(0xFFC7D2E5)
    rotate(degrees = angle, pivot = Offset(21.0f * u, 12.0f * u)) {
        if (fixing) {
            drawCircle(
                color = SubQWarning.copy(alpha = 0.28f),
                radius = 3.6f * u,
                center = Offset(20.4f * u, 11.0f * u)
            )
        }
        // Ручка ключа
        drawLine(
            color = color,
            start = Offset(20.8f * u, 12.6f * u),
            end = Offset(23.2f * u, 21.4f * u),
            strokeWidth = 1.8f * u,
            cap = StrokeCap.Round
        )
        // Головка ключа с вырезом
        drawCircle(
            color = color,
            radius = 2.5f * u,
            center = Offset(20.4f * u, 11.0f * u),
            style = Stroke(width = 1.7f * u)
        )
        drawLine(
            color = Color(0xFF0A0E18),
            start = Offset(18.9f * u, 9.0f * u),
            end = Offset(22.3f * u, 11.7f * u),
            strokeWidth = 1.5f * u
        )
    }
}

private fun DrawScope.drawSubQBug(
    u: Float,
    mood: BugMood,
    compact: Boolean,
    palette: SubQBugPalette,
    look: BugLook,
    bob: Float,
    blink: Float,
    silly: Boolean,
    typing: Float,
    pixelRise: Float,
    glow: Float,
    hop: Float
) {
    val shadowScale = 1f - hop * 0.22f
    drawOval(
        color = Color.Black.copy(alpha = 0.42f - hop * 0.16f),
        topLeft = Offset((12f - 4.6f * shadowScale) * u, 14.9f * u),
        size = Size(9.2f * shadowScale * u, 1.15f * u)
    )
    translate(top = (-bob * 0.5f - hop * 2.4f) * u) {
        drawBug(u, mood, compact, palette, look, blink, silly, typing, pixelRise, glow)
    }
}

private fun DrawScope.drawBug(
    u: Float,
    mood: BugMood,
    compact: Boolean,
    palette: SubQBugPalette,
    look: BugLook,
    blink: Float,
    silly: Boolean,
    typing: Float,
    pixelRise: Float,
    glow: Float
) {
    val coding = mood == BugMood.CODING
    val pi = PI.toFloat()
    val sillyFace = silly && mood != BugMood.THINKING

    // Ножки: четыре пиксельные стойки с лёгким «шагом» в покое.
    val legXs = listOf(7.5f, 10.1f, 13.3f, 15.9f)
    legXs.forEachIndexed { index, x ->
        val lift = if (coding) 0f else if (index % 2 == 0) 0.35f else 0f
        val h = if (coding) 1.6f else 2.7f
        vx(u, x, 11.8f - lift, 1.5f, h, palette.bodyDark, 0.15f)
        vx(u, x, 11.8f - lift, 1.1f, h, palette.body, 0.15f)
        vx(u, x - 0.15f, 11.8f - lift + h - 0.5f, 1.7f, 0.6f, palette.bodyDark, 0.2f)
    }

    // Корпус ритмично покачивается в такт печати, ножки при этом стоят на месте.
    val rock = if (coding) sin(typing * 2f * pi) else 0f
    translate(left = rock * 0.14f * u, top = -abs(rock) * 0.10f * u) {
        // Боковые ручки-ушки с 3D-тенью и цветными пиксельными акцентами Falke.
        vx(u, 4.9f, 5.9f, 2.0f, 3.2f, palette.bodyDark, 0.25f)
        vx(u, 4.7f, 5.6f, 1.6f, 3.0f, palette.body, 0.25f)
        vx(u, 5.1f, 6.2f, 0.8f, 0.8f, SubQYellow)
        vx(u, 17.5f, 5.9f, 2.0f, 3.2f, palette.bodyDark, 0.25f)
        vx(u, 17.7f, 5.6f, 1.6f, 3.0f, palette.body, 0.25f)
        vx(u, 18.1f, 6.2f, 0.8f, 0.8f, SubQBlueLogo)

        // Корпус: ступенчатый воксельный силуэт с фронтальной и боковой гранями.
        vx(u, 6.9f, 4.6f, 11.0f, 7.3f, palette.bodyDark, 0.5f)
        vx(u, 7.3f, 3.5f, 9.4f, 0.8f, palette.body, 0.3f)
        vx(u, 6.5f, 4.0f, 11.0f, 7.4f, palette.body, 0.5f)
        vx(u, 7.3f, 11.2f, 9.4f, 0.6f, palette.bodyDark, 0.3f)
        vx(u, 6.9f, 4.0f, 10.2f, 1.1f, palette.bodyLight.copy(alpha = 0.85f), 0.4f)
        vx(u, 16.7f, 4.4f, 0.8f, 6.8f, palette.bodyDark.copy(alpha = 0.9f), 0.3f)
        vx(u, 6.9f, 10.6f, 10.2f, 0.8f, palette.bodyDark.copy(alpha = 0.55f), 0.3f)

        // Грудной мини-знак Falke F_ (только в крупной версии).
        if (!compact && !coding) {
            falkeMark(u, x = 10.8f, y = 8.1f, cell = 0.34f, bright = true)
        }

        // Глаза: квадратные, моргают, иногда превращаются в весёлые `> <`.
        val eyeY = 5.9f
        if (sillyFace) {
            chevron(u, 8.9f, 6.2f, 0.75f, pointingRight = true, palette.eye)
            chevron(u, 13.1f, 6.2f, 0.75f, pointingRight = false, palette.eye)
        } else if (look == BugLook.CUTE) {
            // Милые большие глазки с бликом и мягким румянцем на щёчках.
            val eyeH = (2.6f - 2.0f * blink).coerceAtLeast(0.45f)
            vx(u, 8.55f, 5.6f, 2.6f, eyeH, palette.eye, 0.62f)
            vx(u, 12.85f, 5.6f, 2.6f, eyeH, palette.eye, 0.62f)
            if (blink < 0.5f) {
                vx(u, 9.15f, 6.05f, 1.0f, 0.95f, Color.White.copy(alpha = 0.92f), 0.5f)
                vx(u, 13.45f, 6.05f, 1.0f, 0.95f, Color.White.copy(alpha = 0.92f), 0.5f)
                vx(u, 9.85f, 6.75f, 0.45f, 0.4f, Color.White.copy(alpha = 0.6f), 0.25f)
                vx(u, 14.15f, 6.75f, 0.45f, 0.4f, Color.White.copy(alpha = 0.6f), 0.25f)
            }
            drawOval(
                color = Color(0xFFFF7AA8).copy(alpha = 0.30f),
                topLeft = Offset(7.15f * u, 8.2f * u),
                size = Size(1.9f * u, 1.0f * u)
            )
            drawOval(
                color = Color(0xFFFF7AA8).copy(alpha = 0.30f),
                topLeft = Offset(14.95f * u, 8.2f * u),
                size = Size(1.9f * u, 1.0f * u)
            )
        } else {
            val eyeH = 2.0f - 1.55f * blink
            vx(u, 8.9f, eyeY, 2.0f, eyeH, palette.eye, 0.25f)
            vx(u, 13.1f, eyeY, 2.0f, eyeH, palette.eye, 0.25f)
            if (blink < 0.5f && !compact) {
                vx(u, 9.2f, eyeY + 0.3f, 0.55f, 0.55f, Color.White.copy(alpha = 0.85f))
                vx(u, 13.4f, eyeY + 0.3f, 0.55f, 0.55f, Color.White.copy(alpha = 0.85f))
            }
        }

        // Умные строгие очки: для фазы «Думаю…» и сложных технических вопросов.
        // Отцентрованы по мордочке (центр 12u) и полностью перекрывают глаза.
        if (look == BugLook.SMART || mood == BugMood.THINKING) {
            vx(u, 7.9f, 5.4f, 3.9f, 2.7f, Color(0xFF05070C), 0.5f)
            vx(u, 12.2f, 5.4f, 3.9f, 2.7f, Color(0xFF05070C), 0.5f)
            vx(u, 11.55f, 6.2f, 0.9f, 0.55f, Color(0xFF05070C))
            vx(u, 7.5f, 6.3f, 0.55f, 0.45f, Color(0xFF05070C))
            vx(u, 16.0f, 6.3f, 0.55f, 0.45f, Color(0xFF05070C))
            vx(u, 8.5f, 5.8f, 0.8f, 0.7f, Color.White.copy(alpha = 0.9f))
            vx(u, 12.8f, 5.8f, 0.8f, 0.7f, Color.White.copy(alpha = 0.9f))
            vx(u, 9.4f, 7.3f, 0.5f, 0.35f, Color.White.copy(alpha = 0.45f))
            vx(u, 13.7f, 7.3f, 0.5f, 0.35f, Color.White.copy(alpha = 0.45f))
        }
    }

    if (coding) {
        drawLaptop(u, compact, palette, typing, glow)
        drawCodePixels(u, compact, pixelRise)
    }
    if (mood == BugMood.THINKING && !compact) {
        drawThinkingSparks(u, pixelRise)
    }
}

/** Пиксельные блики над головой в фазе размышления: живое «переливание» идей. */
private fun DrawScope.drawThinkingSparks(u: Float, rise: Float) {
    val colors = listOf(SubQAccent, SubQYellow, SubQBlueLogo, SubQGreen, SubQOrange)
    for (i in 0 until 6) {
        val phase = (rise + i * 0.17f) % 1f
        val x = 7.8f + (i * 1.75f) % 8.4f + sin((phase + i) * 2f * PI).toFloat() * 0.35f
        val y = 4.2f - phase * 2.4f
        val side = 0.26f + (i % 2) * 0.10f
        vx(u, x, y, side, side, colors[i % colors.size].copy(alpha = (1f - phase) * 0.85f), 0.05f)
    }
}

private fun DrawScope.drawLaptop(
    u: Float,
    compact: Boolean,
    palette: SubQBugPalette,
    typing: Float,
    glow: Float
) {
    val pi = PI.toFloat()
    // Подсветка экрана мягко мерцает в такт набору.
    val flicker = 0.72f + 0.28f * abs(sin(typing * pi))

    // Свет экрана мягко падает на мордочку снизу.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, palette.screenGlow.copy(alpha = 0.30f * glow * flicker)),
            startY = 5.2f * u,
            endY = 8.8f * u
        ),
        topLeft = Offset(7.6f * u, 5.2f * u),
        size = Size(8.8f * u, 3.6f * u)
    )

    // Крышка ноутбука с фирменной наклейкой Falke F_.
    vx(u, 7.1f, 9.0f, 10.4f, 4.4f, Color.Black.copy(alpha = 0.25f), 0.5f)
    vx(u, 6.8f, 8.7f, 10.4f, 4.4f, palette.laptop, 0.5f)
    vx(u, 7.2f, 8.9f, 9.6f, 0.7f, Color.White.copy(alpha = 0.85f), 0.3f)
    vx(u, 7.2f, 12.4f, 9.6f, 0.6f, palette.laptopShade.copy(alpha = 0.8f), 0.3f)
    if (compact) {
        vx(u, 7.6f, 9.8f, 8.8f, 2.2f, palette.screenGlow.copy(alpha = 0.55f * glow * flicker), 0.25f)
    } else {
        // Тёмная наклейка на светлой крышке, чтобы знак и подчёркивание читались.
        vx(u, 10.55f, 9.45f, 3.0f, 3.1f, Color(0xFF0B1220).copy(alpha = 0.96f), 0.3f)
        vx(u, 10.62f, 9.52f, 2.86f, 2.96f, Color(0xFF101B33), 0.26f)
        falkeMark(u, x = 10.85f, y = 9.66f, cell = 0.34f)
    }

    // Клавиатурная база с пиксельными клавишами; часть клавиш вспыхивает.
    val base = Path().apply {
        moveTo(6.0f * u, 13.1f * u)
        lineTo(18.0f * u, 13.1f * u)
        lineTo(19.0f * u, 14.7f * u)
        lineTo(5.0f * u, 14.7f * u)
        close()
    }
    drawPath(base, palette.laptopShade)
    val activeKey = (typing * 10f).toInt()
    for (row in 0 until 2) {
        for (col in 0 until 8) {
            val lit = (col + row * 4 + activeKey) % 9 == 0
            vx(
                u,
                6.4f + col * 1.35f + row * 0.2f,
                13.35f + row * 0.6f,
                1.0f,
                0.35f,
                if (lit) BugKeyGlow.copy(alpha = 0.95f) else Color(0xFF39415A).copy(alpha = 0.9f),
                0.1f
            )
        }
    }

    // Лапки быстро перебирают по клавиатуре в противофазе.
    val tap = (sin(typing * 2f * pi) + 1f) / 2f
    val pawA = tap * 0.45f
    val pawB = (1f - tap) * 0.45f
    vx(u, 8.9f + (1f - tap) * 0.2f, 12.55f - pawA, 1.2f, 1.0f, palette.body, 0.25f)
    vx(u, 13.3f + tap * 0.2f, 12.55f - pawB, 1.2f, 1.0f, palette.body, 0.25f)
}

private fun DrawScope.drawCodePixels(u: Float, compact: Boolean, pixelRise: Float) {
    val colors = listOf(SubQYellow, SubQBlueLogo, SubQOrange, SubQGreen, SubQAccent)
    val count = if (compact) 4 else 12
    for (i in 0 until count) {
        val speed = 1f + (i % 3) * 0.4f
        val phase = (pixelRise * speed + i * 0.083f) % 1f
        val x = 7.2f + (i * 2.13f) % 9.6f + sin(phase * PI.toFloat()) * 0.3f
        val y = 8.3f - phase * 6.0f
        val side = 0.45f + (i % 2) * 0.15f
        vx(u, x, y, side, side, colors[i % colors.size].copy(alpha = (1f - phase) * 0.9f))
    }
}

private fun DrawScope.chevron(
    u: Float,
    x: Float,
    y: Float,
    cell: Float,
    pointingRight: Boolean,
    color: Color
) {
    val pattern = if (pointingRight) {
        listOf(0 to 0, 1 to 1, 0 to 2)
    } else {
        listOf(1 to 0, 0 to 1, 1 to 2)
    }
    pattern.forEach { (cx, cy) ->
        vx(u, x + cx * cell, y + cy * cell, cell, cell, color)
    }
}

/**
 * Мини-знак Falke F_ из вокселей: стебель, верхняя и средняя перекладины
 * и светлое подчёркивание. [bright] включает более светлую гамму для тёмного
 * корпуса жучка, обычная гамма рассчитана на тёмную наклейку ноутбука.
 */
private fun DrawScope.falkeMark(
    u: Float,
    x: Float,
    y: Float,
    cell: Float,
    bright: Boolean = false
) {
    val light = if (bright) Color(0xFF93C5FD) else Color(0xFF60A5FA)
    val mid = if (bright) Color(0xFF60A5FA) else Color(0xFF3B82F6)
    val dark = if (bright) Color(0xFF3B82F6) else Color(0xFF2563EB)
    // Стебель: верхняя половина светлее, нижняя — насыщеннее.
    vx(u, x, y, cell * 2f, cell * 4f, light, 0.05f)
    vx(u, x, y + cell * 4f, cell * 2f, cell * 3f, dark, 0.05f)
    // Верхняя перекладина с фирменным скосом.
    vx(u, x, y, cell * 6.2f, cell * 1.7f, light, 0.05f)
    vx(u, x + cell * 6.2f, y + cell * 0.35f, cell * 0.8f, cell * 1.35f, mid, 0.05f)
    // Средняя перекладина.
    vx(u, x, y + cell * 3f, cell * 4.6f, cell * 1.5f, mid, 0.05f)
    // Подчёркивание под правой частью знака.
    // Ровный белый штрих без сглаженной серой кромки под F_ (чистый пиксель-арт).
    vx(u, x + cell * 4.2f, y + cell * 6.8f, cell * 2.8f, cell * 0.7f, Color(0xFFE0F2FE), 0f)
}

private fun DrawScope.vx(
    u: Float,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    color: Color,
    corner: Float = 0f
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x * u, y * u),
        size = Size(w * u, h * u),
        cornerRadius = CornerRadius(corner * u)
    )
}
