package com.example.subq_code.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQMuted
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Кнопка нативного голосового ввода (Android SpeechRecognizer).
 *
 * Распознанная речь подставляется в поле ввода, но не отправляется:
 * пользователь сначала проверяет текст глазами. Во время прослушивания
 * микрофон подсвечивается и вокруг него пульсирует кольцо.
 */
@Composable
fun VoiceInputButton(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentText = rememberUpdatedState(text)
    val currentOnTextChange = rememberUpdatedState(onTextChange)

    var listening by remember { mutableStateOf(false) }
    var baseText by remember { mutableStateOf("") }
    var rmsLevel by remember { mutableStateOf(0f) }

    val recognizer = remember {
        runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
    }
    DisposableEffect(recognizer) {
        onDispose {
            runCatching { recognizer?.cancel() }
            recognizer?.destroy()
        }
    }

    val intent = remember {
        val language = Locale.getDefault().toLanguageTag()
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    val listener = remember {
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                // onRmsChanged отдаёт уровень в дБ примерно от -2 до 10.
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                rmsLevel += (normalized - rmsLevel) * 0.45f
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                listening = false
                rmsLevel = 0f
            }
            override fun onError(error: Int) {
                listening = false
                rmsLevel = 0f
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val spoken = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    currentOnTextChange.value(joinSpeech(baseText, spoken))
                }
            }

            override fun onResults(results: Bundle?) {
                listening = false
                rmsLevel = 0f
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    currentOnTextChange.value(normalizeSpeech(baseText, spoken))
                }
            }
        }
    }

    fun startListening() {
        val speech = recognizer ?: return
        speech.setRecognitionListener(listener)
        baseText = currentText.value
        listening = true
        runCatching { speech.startListening(intent) }.onFailure { listening = false }
    }

    // После выдачи разрешения RECORD_AUDIO стартуем ровно один раз.
    var startAfterGrant by remember { mutableIntStateOf(0) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startAfterGrant++ }
    LaunchedEffect(startAfterGrant) {
        if (startAfterGrant > 0) startListening()
    }

    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(1.dp, if (listening) SubQAccent.copy(alpha = 0.75f) else SubQBorder, CircleShape)
            .clickable(
                onClickLabel = if (listening) "Остановить голосовой ввод" else "Голосовой ввод"
            ) {
                when {
                    listening -> {
                        recognizer?.stopListening()
                        listening = false
                        rmsLevel = 0f
                    }
                    hasPermission -> startListening()
                    else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (listening) {
            VoiceEqualizer(level = rmsLevel)
        } else {
            MicGlyph(tint = SubQMuted)
        }
    }
}

/**
 * Мини-эквалайзер голоса: 7 неоново-изумрудных полосок, которые прыгают
 * в такт речи. Уровень приходит из onRmsChanged, фаза читается в draw-фазе.
 */
@Composable
private fun VoiceEqualizer(
    level: Float,
    modifier: Modifier = Modifier,
    bars: Int = 7
) {
    val transition = rememberInfiniteTransition(label = "voiceEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, easing = LinearEasing), RepeatMode.Restart),
        label = "voiceEqPhase"
    )
    Canvas(modifier.size(width = 20.dp, height = 14.dp)) {
        val gap = size.width * 0.09f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        val levelNorm = 0.25f + 0.75f * level.coerceIn(0f, 1f)
        for (i in 0 until bars) {
            val wave = abs(sin((phase + i * 0.11f) * 2f * PI.toFloat()))
            val barHeight = size.height * (0.14f + 0.86f * wave * levelNorm)
            drawRoundRect(
                color = SubQAccent,
                topLeft = Offset(i * (barWidth + gap), (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        }
    }
}

@Composable
private fun MicGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val stroke = w * 0.11f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.35f, w * 0.06f),
            size = Size(w * 0.30f, w * 0.48f),
            cornerRadius = CornerRadius(w * 0.15f)
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.21f, w * 0.18f),
            size = Size(w * 0.58f, w * 0.58f),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(tint, Offset(w * 0.5f, w * 0.76f), Offset(w * 0.5f, w * 0.92f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, w * 0.93f), Offset(w * 0.68f, w * 0.93f), stroke, StrokeCap.Round)
    }
}

private fun joinSpeech(base: String, spoken: String): String {
    val prefix = base.trimEnd()
    val phrase = spoken.trim()
    return if (prefix.isEmpty()) phrase else "$prefix $phrase"
}

private fun normalizeSpeech(base: String, spoken: String): String {
    var sentence = spoken.trim()
    if (sentence.isEmpty()) return base
    if (base.isBlank()) {
        sentence = sentence.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    if (sentence.last() !in ".!?…") sentence += "."
    return joinSpeech(base, sentence)
}
