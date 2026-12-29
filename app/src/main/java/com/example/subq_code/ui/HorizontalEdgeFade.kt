package com.example.subq_code.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Симметричное прозрачное альфа-растворение контента у левого и правого краёв
 * горизонтально прокручиваемого контейнера: Offscreen-слой + маска DstIn.
 * Слева: 0.0f -> 0.045f, справа: 0.955f -> 1.0f.
 * Не рисует чёрные полосы и не меняет размеры элементов.
 */
fun Modifier.horizontalEdgeFade(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.045f to Color.Black,
                0.955f to Color.Black,
                1.0f to Color.Transparent
            ),
            blendMode = BlendMode.DstIn
        )
    }
