package com.example.subq_code.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.subq_code.data.ProviderProfile

// Фирменные цвета провайдеров.
val OpenRouterLime = Color(0xFFC4F82A)
val OpenRouterLimeDeep = Color(0xFFB4F000)
val SubQBrick = Color(0xFFEB5757)
val PolzaIndigo = Color(0xFF4F46E5)
val PolzaViolet = Color(0xFF8B5CF6)
val CustomSteel = Color(0xFF5B8DEF)
val CustomIce = Color(0xFF93C5FD)

/** Брендовая палитра и подпись провайдера для карточки в настройках. */
data class ProviderBrand(
    val accent: Color,
    val secondary: Color,
    val tagline: String,
    val endpoint: String,
    val secondaryName: String? = null
)

fun ProviderProfile.brand(): ProviderBrand = when (this) {
    ProviderProfile.OPENROUTER -> ProviderBrand(
        accent = OpenRouterLime,
        secondary = OpenRouterLimeDeep,
        tagline = "Бесплатные :free модели и 400+ нейросетей в одном ключе",
        endpoint = "openrouter.ai/api/v1"
    )

    ProviderProfile.SUBQ -> ProviderBrand(
        accent = Color(0xFF2F80ED),
        secondary = Color(0xFFF2C94C),
        tagline = "4M контекст · Savant 1.5 / 1.4",
        endpoint = "api.subq.ai/v1",
        secondaryName = "Subquadratic"
    )

    ProviderProfile.POLZA -> ProviderBrand(
        accent = PolzaViolet,
        secondary = PolzaIndigo,
        tagline = "Оплата в рублях · единый шлюз",
        endpoint = "api.polza.ai/api/v1"
    )

    ProviderProfile.CUSTOM -> ProviderBrand(
        accent = CustomSteel,
        secondary = CustomIce,
        tagline = "Любой OpenAI-совместимый URL / локальный сервер",
        endpoint = "свой endpoint",
        secondaryName = "Свой API"
    )
}

/**
 * Векторная иконка бренда провайдера, нарисованная на Canvas:
 * OpenRouter — лаймовая буква-петля OR, SubQ — 5-пиксельный мозаичный крестик,
 * Polza.ai — сине-фиолетовая монограмма P, Custom — терминал «>_».
 */
@Composable
fun ProviderBrandIcon(
    provider: ProviderProfile,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp
) {
    Canvas(modifier.size(size)) {
        when (provider) {
            ProviderProfile.OPENROUTER -> drawOpenRouterMark()
            ProviderProfile.SUBQ -> drawSubQMark()
            ProviderProfile.POLZA -> drawPolzaMark()
            ProviderProfile.CUSTOM -> drawCustomMark()
        }
    }
}

private fun DrawScope.drawOpenRouterMark() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF0F150B),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(w * 0.26f, w * 0.26f)
    )
    drawRoundRect(
        color = OpenRouterLime.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.035f, h * 0.035f),
        size = Size(w * 0.93f, h * 0.93f),
        cornerRadius = CornerRadius(w * 0.235f, w * 0.235f),
        style = Stroke(width = w * 0.035f)
    )
    val stroke = w * 0.068f
    // «O» — геометрическое кольцо.
    drawCircle(
        color = OpenRouterLime,
        radius = w * 0.15f,
        center = Offset(w * 0.34f, h * 0.5f),
        style = Stroke(width = stroke)
    )
    // «R» — стойка, верхняя петля и диагональная ножка.
    val stemX = w * 0.55f
    drawLine(
        color = OpenRouterLimeDeep,
        start = Offset(stemX, h * 0.29f),
        end = Offset(stemX, h * 0.71f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    val bowl = Path().apply {
        moveTo(stemX, h * 0.29f)
        lineTo(w * 0.65f, h * 0.29f)
        cubicTo(
            w * 0.80f, h * 0.29f,
            w * 0.80f, h * 0.51f,
            w * 0.65f, h * 0.51f
        )
        lineTo(stemX, h * 0.51f)
    }
    drawPath(
        path = bowl,
        color = OpenRouterLimeDeep,
        style = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawLine(
        color = OpenRouterLimeDeep,
        start = Offset(w * 0.66f, h * 0.51f),
        end = Offset(w * 0.79f, h * 0.71f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSubQMark() {
    val w = size.width
    val gap = w * 0.085f
    val cell = (w - gap * 2f) / 3f
    val radius = cell * 0.22f
    fun block(col: Int, row: Int, color: Color) {
        drawRoundRect(
            color = color,
            topLeft = Offset(col * (cell + gap), row * (cell + gap)),
            size = Size(cell, cell),
            cornerRadius = CornerRadius(radius, radius)
        )
    }
    // Верх — жёлтый, лево — синий, центр — серый, право — красный, низ — зелёный.
    block(1, 0, Color(0xFFF2C94C))
    block(0, 1, Color(0xFF2F80ED))
    block(2, 1, SubQBrick)
    block(1, 1, Color(0xFF9AA3B2))
    block(1, 2, Color(0xFF27AE60))
}

private fun DrawScope.drawPolzaMark() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(PolzaIndigo, PolzaViolet),
            start = Offset.Zero,
            end = Offset(w, h)
        ),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(w * 0.27f, w * 0.27f)
    )
    // Тонкий блик сверху, как у стеклянной кнопки.
    drawRoundRect(
        color = Color.White.copy(alpha = 0.18f),
        topLeft = Offset(w * 0.12f, h * 0.08f),
        size = Size(w * 0.76f, h * 0.16f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    val stroke = w * 0.09f
    val stemX = w * 0.37f
    // Монограмма «P».
    drawLine(
        color = Color.White,
        start = Offset(stemX, h * 0.27f),
        end = Offset(stemX, h * 0.74f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    val bowl = Path().apply {
        moveTo(stemX, h * 0.29f)
        lineTo(w * 0.52f, h * 0.29f)
        cubicTo(
            w * 0.74f, h * 0.29f,
            w * 0.74f, h * 0.57f,
            w * 0.52f, h * 0.57f
        )
        lineTo(stemX, h * 0.57f)
    }
    drawPath(
        path = bowl,
        color = Color.White,
        style = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawCircle(
        color = Color(0xFFC4B5FD),
        radius = w * 0.055f,
        center = Offset(w * 0.68f, h * 0.70f)
    )
}

private fun DrawScope.drawCustomMark() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF0C1320),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
    )
    drawRoundRect(
        color = CustomSteel.copy(alpha = 0.65f),
        topLeft = Offset(w * 0.035f, h * 0.035f),
        size = Size(w * 0.93f, h * 0.93f),
        cornerRadius = CornerRadius(w * 0.215f, w * 0.215f),
        style = Stroke(width = w * 0.035f)
    )
    val stroke = w * 0.075f
    val chevron = Path().apply {
        moveTo(w * 0.24f, h * 0.30f)
        lineTo(w * 0.44f, h * 0.50f)
        lineTo(w * 0.24f, h * 0.70f)
    }
    drawPath(
        path = chevron,
        color = CustomIce,
        style = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawLine(
        color = CustomSteel,
        start = Offset(w * 0.52f, h * 0.70f),
        end = Offset(w * 0.76f, h * 0.70f),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
}
