package com.example.subq_code.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.subq_code.data.VoiceCatalog
import com.example.subq_code.data.VoiceEngineKind
import com.example.subq_code.data.VoiceProfile
import com.example.subq_code.data.VoiceSpeaker
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlass
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import kotlinx.coroutines.CoroutineScope
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val VOICE_TAG = "FalkeVoice"

private const val VOICE_ENGINE_ERROR_RU =
    "Не удалось запустить голосовой движок (код 5). Проверьте разрешение на микрофон и выберите " +
        "«Распознавание и синтез речи от Google» в настройках голосового ввода Android " +
        "(на Huawei/EMUI и китайских прошивках нужно установить приложение Google)."

private const val VOICE_ENGINE_ERROR_EN =
    "Could not start the speech engine (code 5). Check the microphone permission and choose " +
        "\"Google Speech Services\" in Android voice input settings (on Huawei/EMUI and Chinese " +
        "ROMs you may need to install the Google app)."

private fun voiceEngineErrorMessage(): String =
    if (Locale.getDefault().language == "ru") VOICE_ENGINE_ERROR_RU else VOICE_ENGINE_ERROR_EN

private fun inputSettingsLabel(): String =
    if (Locale.getDefault().language == "ru") "Открыть настройки ввода" else "Open input settings"

/**
 * Системный экран голосового ввода. Если прошивка (vivo/iQOO, EMUI, HyperOS)
 * его скрыла, безопасно уходим на общие настройки ввода, затем в настройки
 * приложения и общие настройки Android. false означает, что не открылось ничего.
 */
private fun openVoiceInputSettings(context: Context): Boolean {
    val candidates = listOf(
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(Settings.ACTION_INPUT_METHOD_SETTINGS),
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
    }
    Log.w(VOICE_TAG, "Не удалось открыть настройки голосового ввода")
    return false
}

private val TICKLE_PHRASES = listOf(
    "Ой, щекотно!",
    "Ха-ха, не щекочи!",
    "Эй, поймал за усики!",
    "Хе-хе, щекотно же!"
)

private val VOICE_STOP_EXACT = setOf(
    "стоп", "хватит", "замолчи", "отбой", "пока", "до свидания"
)

/** Прощальное слово в конце естественной фразы: «всё давай пока», «ну всё хватит». */
private val VOICE_STOP_SUFFIXES = listOf(
    "пока", "до свидания", "до связи", "стоп", "хватит", "отбой", "замолчи"
)

private val VOICE_STOP_PHRASES = listOf(
    "всё давай", "все давай",
    "выключи голосовой", "закрой голосовой", "выйди из голосового",
    "выключи голос", "останови голосовой", "закончили разговор"
)

/** Нормализует распознанную фразу и проверяет, просит ли пользователь закрыть голосовой чат. */
internal fun isVoiceStopCommand(text: String): Boolean {
    val normalized = text.lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (normalized.isEmpty()) return false
    if (normalized in VOICE_STOP_EXACT) return true
    if (VOICE_STOP_SUFFIXES.any { normalized.endsWith(it) }) return true
    return VOICE_STOP_PHRASES.any { normalized.contains(it) }
}

enum class VoicePhase { IDLE, LISTENING, THINKING, SPEAKING }

/** Состояние голосового цикла, которое читает Compose-экран. */
data class VoiceChatUi(
    val phase: VoicePhase = VoicePhase.IDLE,
    val heard: String = "",
    val partial: String = "",
    val reply: String = "",
    val rms: Float = 0f,
    val error: String? = null,
    /** Ошибка движка распознавания: рядом показываем кнопку системных настроек ввода. */
    val inputSettingsHint: Boolean = false
)

/**
 * Состояние озвучки ответа ассистента. Лежит в ChatViewModel, поэтому переживает
 * пересоздание Activity при повороте экрана: новый TextToSpeech после инициализации
 * продолжает чтение с [currentChunkIndex], а не начинает реплику заново.
 */
class VoicePlaybackState {
    var isSpeaking: Boolean = false
        private set
    var currentSpokenText: String = ""
        private set
    var chunks: List<String> = emptyList()
        private set
    var currentChunkIndex: Int = 0
        private set

    val hasUnreadChunks: Boolean
        get() = isSpeaking && currentChunkIndex < chunks.size

    fun currentChunk(): String = chunks.getOrElse(currentChunkIndex) { "" }

    /** Новая реплика: режем текст на чанки и начинаем с первого. */
    fun begin(text: String) {
        currentSpokenText = text
        chunks = splitSpeechChunks(stripCodeBlocksForSpeech(text))
        currentChunkIndex = 0
        isSpeaking = chunks.isNotEmpty()
    }

    /** Текущий чанк дочитан; false означает, что реплика закончилась. */
    fun advance(): Boolean {
        if (currentChunkIndex + 1 >= chunks.size) {
            reset()
            return false
        }
        currentChunkIndex++
        return true
    }

    fun reset() {
        isSpeaking = false
        currentSpokenText = ""
        chunks = emptyList()
        currentChunkIndex = 0
    }
}

private fun stripCodeBlocksForSpeech(text: String): String {
    var s = text.replace(Regex("```[\\s\\S]*?```"), " Код уже в чате ")
        .replace(Regex("~~~[\\s\\S]*?~~~"), " Код уже в чате ")
    // Незакрытый блок кода: дальше идёт код, вслух его не читаем.
    val stray = s.indexOf("```")
    if (stray >= 0) s = s.take(stray)
    return s
}

private fun splitSentences(text: String): List<String> {
    val sentences = mutableListOf<String>()
    val buffer = StringBuilder()
    for ((index, ch) in text.withIndex()) {
        buffer.append(ch)
        val next = text.getOrNull(index + 1)
        val boundary = when (ch) {
            '\n' -> true
            '.', '!', '?', '…', ';', ':' -> next == null || next.isWhitespace()
            else -> false
        }
        if (boundary) {
            sentences += buffer.toString()
            buffer.clear()
        }
    }
    if (buffer.isNotEmpty()) sentences += buffer.toString()
    return sentences
}

/**
 * Разбивает ответ на чанки для поштучной озвучки: границы по предложениям,
 * чанк не длиннее [chunkChars], вслух не более [maxChars] суммарно (как раньше).
 */
internal fun splitSpeechChunks(
    text: String,
    chunkChars: Int = 200,
    maxChars: Int = 600
): List<String> {
    val limited = StringBuilder()
    for (sentence in splitSentences(text)) {
        if (limited.length >= maxChars) break
        val room = maxChars - limited.length
        limited.append(sentence.trim().take(room)).append(' ')
    }

    val chunks = mutableListOf<String>()
    val buffer = StringBuilder()
    for (word in limited.toString().trim().split(' ')) {
        if (word.isEmpty()) continue
        if (buffer.isNotEmpty() && buffer.length + 1 + word.length > chunkChars) {
            chunks += buffer.toString()
            buffer.clear()
        }
        if (buffer.isNotEmpty()) buffer.append(' ')
        buffer.append(word)
    }
    if (buffer.isNotEmpty()) chunks += buffer.toString()
    return chunks
}

/**
 * Непрерывный разговорный цикл: слушаю → отправляю реплику → озвучиваю ответ → снова слушаю.
 * Ресурсы (SpeechRecognizer, MediaPlayer, TextToSpeech, AudioFocus) живут до release().
 */
class VoiceChatController(
    context: Context,
    private val playback: VoicePlaybackState,
    openAiSpeech: (suspend (String, VoiceProfile) -> ByteArray?)?,
    private val onUi: (VoiceChatUi) -> Unit,
    private val onUserUtterance: (String) -> Unit,
    private val onInterrupt: () -> Unit,
    private val onExit: () -> Unit
) {
    private val appContext = context.applicationContext
    private val speaker = VoiceSpeaker(appContext, openAiSpeech, onReady = { onSpeechEngineReady() })
    /** Чтение прервано поворотом экрана и ждёт инициализации нового TextToSpeech. */
    private var resumePending = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recognizer: SpeechRecognizer? = null
    private var voice: VoiceProfile = VoiceCatalog.freeVoices.first()
    private var ui = VoiceChatUi()
    private var listening = false
    private var released = false
    private var errorStreak = 0
    private var tickleBlockedUntil = 0L
    private var lastRmsAt = 0L

    fun start(initialVoice: VoiceProfile) {
        voice = initialVoice
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            update { it.copy(error = "На телефоне нет сервиса распознавания речи") }
        } else {
            recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
            if (recognizer == null) update { it.copy(error = "Не удалось создать SpeechRecognizer") }
        }
        // После поворота экрана реплика ассистента была прервана: продолжаем её,
        // а не начинаем слушать заново.
        if (playback.hasUnreadChunks) {
            update {
                it.copy(phase = VoicePhase.SPEAKING, reply = playback.currentSpokenText.take(1200))
            }
            if (speaker.isTtsReady) {
                speakCurrentChunk()
            } else {
                awaitSpeechEngine()
            }
        } else {
            startListening()
        }
    }

    /** Ждём инициализации нового TextToSpeech; страховка от вечного «Говорю…». */
    private fun awaitSpeechEngine() {
        resumePending = true
        scope.launch {
            delay(4000)
            if (!released && resumePending) {
                Log.w(VOICE_TAG, "TTS не инициализировался за 4 с, возвращаюсь к прослушиванию")
                resumePending = false
                playback.reset()
                startListening()
            }
        }
    }

    private fun onSpeechEngineReady() {
        if (released || !resumePending) return
        resumePending = false
        speakCurrentChunk()
    }

    /** Озвучивает текущий чанк; после последнего чанка возвращает штатный цикл. */
    private fun speakCurrentChunk() {
        if (released) return
        val chunk = playback.currentChunk()
        if (chunk.isBlank()) {
            playback.reset()
            startListening()
            return
        }
        update {
            it.copy(phase = VoicePhase.SPEAKING, reply = playback.currentSpokenText.take(1200))
        }
        speaker.speak(chunk, voice) {
            if (!released) scope.launch { onChunkFinished() }
        }
    }

    private fun onChunkFinished() {
        if (released) return
        if (playback.advance()) speakCurrentChunk() else startListening()
    }

    /** Русские системные голоса Google для шторки выбора движка. */
    fun systemVoices(): List<Pair<String, Boolean>> = speaker.russianSystemVoices()

    fun changeVoice(newVoice: VoiceProfile, preview: Boolean = true) {
        voice = newVoice
        if (!preview || released) return
        if (ui.phase == VoicePhase.THINKING) return
        playback.reset()
        speaker.stop()
        recognizer?.cancel()
        listening = false
        val line = VoiceCatalog.sampleLine(newVoice)
        update { it.copy(phase = VoicePhase.SPEAKING, reply = line) }
        speaker.speak(line, newVoice) {
            if (!released) startListening()
        }
    }

    /** Финальный ответ ассистента из ViewModel: озвучиваем по чанкам и снова слушаем. */
    fun onAssistantReply(reply: String) {
        if (released) return
        val clean = reply.trim()
        if (clean.isEmpty()) {
            startListening()
            return
        }
        playback.begin(clean)
        speakCurrentChunk()
    }

    /** Кнопка микрофона: слушать / остановить / перебить / отменить ожидание. */
    fun micTap() {
        if (released) return
        when (ui.phase) {
            VoicePhase.SPEAKING -> {
                playback.reset()
                speaker.stop()
                startListening()
            }
            VoicePhase.LISTENING -> stopListening()
            VoicePhase.THINKING -> {
                onInterrupt()
                startListening()
            }
            VoicePhase.IDLE -> startListening()
        }
    }

    /** Тап по фону во время речи агента: мгновенно замолкает и слушаем. */
    fun bargeIn() {
        if (released) return
        if (ui.phase != VoicePhase.SPEAKING) return
        playback.reset()
        speaker.stop()
        startListening()
    }

    /** Пауза цикла на время полноэкранного просмотра артефакта или ухода в фон. */
    fun pause(preservePlayback: Boolean = false) {
        if (released) return
        if (!preservePlayback) playback.reset()
        speaker.stop()
        recognizer?.cancel()
        listening = false
        update { it.copy(phase = VoicePhase.IDLE, partial = "", rms = 0f) }
    }

    /**
     * Щекотка: жучок вздрагивает и произносит короткую фразу выбранным голосом.
     * Повторные тапы блокируются на всё время фразы + 1.5 с после её окончания.
     */
    fun tickle() {
        if (released) return
        val now = SystemClock.uptimeMillis()
        if (now < tickleBlockedUntil || speaker.isSpeaking) {
            Log.d(VOICE_TAG, "Щекотка заблокирована кулдауном (осталось ${tickleBlockedUntil - now} мс)")
            return
        }
        if (ui.phase == VoicePhase.THINKING) return
        val phrase = TICKLE_PHRASES.random()
        tickleBlockedUntil = now + 4000
        Log.d(VOICE_TAG, "Щекотка: «$phrase» голосом ${voice.name}")
        playback.reset()
        recognizer?.cancel()
        listening = false
        update { it.copy(phase = VoicePhase.SPEAKING, reply = phrase) }
        speaker.speak(phrase, voice) {
            tickleBlockedUntil = SystemClock.uptimeMillis() + 1500
            if (!released) startListening()
        }
    }

    fun startListening() {
        if (released || listening) return
        val speech = recognizer ?: return
        speech.setRecognitionListener(listener)
        listening = true
        update { it.copy(phase = VoicePhase.LISTENING, partial = "", rms = 0f) }
        runCatching { speech.startListening(recognizerIntent()) }.onFailure { error ->
            listening = false
            update { it.copy(error = "Микрофон недоступен: ${error.message}") }
        }
    }

    fun stopListening() {
        listening = false
        recognizer?.cancel()
        update { it.copy(phase = VoicePhase.IDLE, partial = "", rms = 0f) }
    }

    fun release(preservePlayback: Boolean = false) {
        if (released) return
        released = true
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        speaker.release()
        // При повороте экрана состояние озвучки остаётся в ViewModel:
        // новый TextToSpeech продолжит чтение с текущего чанка.
        if (!preservePlayback) playback.reset()
        scope.cancel()
    }

    /** Стоп-команда: гасим речь и распознавание и сразу возвращаемся в текстовый чат. */
    private fun exitByVoiceCommand() {
        if (released) return
        listening = false
        runCatching { recognizer?.cancel() }
        playback.reset()
        speaker.stop()
        update { it.copy(phase = VoicePhase.IDLE, partial = "", rms = 0f) }
        release()
        onExit()
    }

    private fun scheduleListen(delayMs: Long) {
        if (released) return
        scope.launch {
            delay(delayMs)
            startListening()
        }
    }

    private fun recognizerIntent(): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
        }

    private fun update(transform: (VoiceChatUi) -> VoiceChatUi) {
        // После освобождения движка (в том числе при повороте экрана) колбэки
        // SpeechRecognizer/TTS не должны трогать уже уничтоженное состояние Compose.
        if (released) return
        ui = transform(ui)
        onUi(ui)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            errorStreak = 0
            update { it.copy(phase = VoicePhase.LISTENING, error = null, inputSettingsHint = false) }
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val now = SystemClock.uptimeMillis()
            if (now - lastRmsAt < 90L) return
            lastRmsAt = now
            val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            update { it.copy(rms = level) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            listening = false
            if (released) return
            Log.w(VOICE_TAG, "SpeechRecognizer error=$error")
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleListen(150)

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleListen(500)

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> update {
                    it.copy(error = "Нет разрешения на микрофон", inputSettingsHint = true)
                }

                // ERROR_CLIENT (5): движок распознавания не запустился или был убит системой.
                // Частый случай на OriginOS, HyperOS, EMUI и прошивках без Google Speech.
                SpeechRecognizer.ERROR_CLIENT -> {
                    errorStreak++
                    Log.w(
                        VOICE_TAG,
                        "ERROR_CLIENT: движок распознавания недоступен (streak=$errorStreak)"
                    )
                    update {
                        it.copy(error = voiceEngineErrorMessage(), inputSettingsHint = true)
                    }
                    if (errorStreak <= 2) scheduleListen(1200)
                }

                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    errorStreak++
                    update { it.copy(error = "Распознавание: проблема с сетью") }
                    if (errorStreak <= 3) scheduleListen(900)
                }

                else -> {
                    errorStreak++
                    update { it.copy(error = "Распознавание: ошибка $error") }
                    if (errorStreak <= 3) scheduleListen(800)
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val spoken = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) update { it.copy(partial = spoken) }
        }

        override fun onResults(results: Bundle?) {
            listening = false
            errorStreak = 0
            val spoken = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
            if (spoken.isNullOrBlank()) {
                scheduleListen(200)
                return
            }
            Log.d(VOICE_TAG, "Распознано: $spoken")
            if (isVoiceStopCommand(spoken)) {
                Log.d(VOICE_TAG, "Стоп-команда, закрываю голосовой чат")
                update { it.copy(heard = spoken, partial = "", rms = 0f) }
                exitByVoiceCommand()
                return
            }
            update { it.copy(phase = VoicePhase.THINKING, heard = spoken, partial = "", rms = 0f) }
            onUserUtterance(spoken)        }
    }
}

/**
 * Полноэкранный «Голосовой чат»: живая сцена с жучком, панель голоса и
 * непрерывный цикл разговора. Все тяжёлые ресурсы освобождаются при закрытии.
 */
@Composable
fun VoiceChatScreen(
    state: ChatUiState,
    playback: VoicePlaybackState,
    replies: Flow<String>,
    onClose: () -> Unit,
    onSelectVoice: (VoiceProfile) -> Unit,
    onUserUtterance: (String) -> Unit,
    onStopAgent: () -> Unit,
    onApproval: (ApprovalDecision) -> Unit = {},
    onSynthesize: suspend (String, VoiceProfile) -> ByteArray?
) {
    val context = LocalContext.current
    var ui by remember { mutableStateOf(VoiceChatUi()) }
    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val voice = VoiceCatalog.byId(state.voiceId)

    val controller = remember {
        VoiceChatController(
            context = context,
            playback = playback,
            openAiSpeech = { text, profile -> onSynthesize(text, profile) },
            onUi = { ui = it },
            onUserUtterance = { onUserUtterance(it) },
            onInterrupt = { onStopAgent() },
            onExit = onClose
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMic = granted
        if (granted) controller.start(VoiceCatalog.byId(state.voiceId))
        else ui = ui.copy(error = "Без микрофона голосовой чат недоступен")
    }

    // Поворот экрана: Activity пересоздаётся, но озвучка не должна пропадать.
    // Движок TTS освобождаем, а состояние чтения (isSpeaking, текст, индекс чанка)
    // остаётся в ViewModel и подхватывается новым TextToSpeech.
    DisposableEffect(Unit) {
        onDispose {
            controller.release(
                preservePlayback = (context as? Activity)?.isChangingConfigurations == true
            )
        }
    }

    // Сворачивание приложения: отпускаем микрофон, озвучку и AudioFocus, чтобы не жечь батарею в фоне.
    // При повороте экрана это не сворачивание: состояние озвучки сохраняем.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        controller.pause(
            preservePlayback = (context as? Activity)?.isChangingConfigurations == true
        )
    }

    LaunchedEffect(Unit) {
        if (hasMic) {
            controller.start(VoiceCatalog.byId(state.voiceId))
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        replies.collect { reply -> controller.onAssistantReply(reply) }
    }

    val activeVoice = VoiceCatalog.byId(state.voiceId)
    LaunchedEffect(activeVoice.id) {
        if (activeVoice.id != voice.id) controller.changeVoice(activeVoice, preview = false)
    }

    var showVoicePicker by remember { mutableStateOf(false) }
    var systemVoices by remember { mutableStateOf(emptyList<Pair<String, Boolean>>()) }
    var preview by remember { mutableStateOf<PreviewContent?>(null) }
    val previewContent = remember(state.messages, ui.reply) {
        findVoicePreview(state.messages, ui.reply)
    }

    VoiceChatContent(
        ui = ui,
        voice = activeVoice,
        elevenError = state.elevenError,
        previewAvailable = previewContent != null,
        approval = state.approval,
        onApproval = onApproval,
        onOpenPreview = {
            previewContent?.let { content ->
                controller.pause()
                preview = content
            }
        },
        onOpenInputSettings = {
            if (!openVoiceInputSettings(context)) {
                ui = ui.copy(
                    error = "Не удалось открыть настройки ввода. Откройте Настройки Android → " +
                        "Язык и ввод → Синтез и распознавание речи."
                )
            }
        },
        onClose = onClose,
        onOpenVoicePicker = {
            systemVoices = controller.systemVoices()
            showVoicePicker = true
        },
        onMicTap = { controller.micTap() },
        onBargeIn = { controller.bargeIn() },
        onTickle = { controller.tickle() }
    )

    preview?.let { content ->
        ArtifactPreviewSheet(
            content = content,
            onClose = {
                preview = null
                controller.startListening()
            }
        )
    }

    if (showVoicePicker) {
        VoicePickerSheet(
            selectedId = activeVoice.id,
            systemVoices = systemVoices,
            onSelect = { picked ->
                showVoicePicker = false
                onSelectVoice(picked)
                controller.changeVoice(picked, preview = true)
            },
            onDismiss = { showVoicePicker = false }
        )
    }
}

@Composable
private fun VoiceChatContent(
    ui: VoiceChatUi,
    voice: VoiceProfile,
    elevenError: String? = null,
    previewAvailable: Boolean = false,
    approval: ApprovalRequest? = null,
    onApproval: (ApprovalDecision) -> Unit = {},
    onOpenPreview: () -> Unit = {},
    onOpenInputSettings: () -> Unit = {},
    onClose: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onMicTap: () -> Unit,
    onBargeIn: () -> Unit,
    onTickle: () -> Unit
) {
    val look = when {
        ui.phase == VoicePhase.THINKING -> BugLook.SMART
        voice.isSoft -> BugLook.CUTE
        else -> BugLook.DEFAULT
    }
    val status = when (ui.phase) {
        VoicePhase.LISTENING -> "Слушаю…"
        VoicePhase.THINKING -> "Думаю…"
        VoicePhase.SPEAKING -> "Говорю…"
        VoicePhase.IDLE -> "Готов слушать"
    }

    // Патрулирование: плавное движение влево-вправо с разворотом.
    val patrolTransition = rememberInfiniteTransition(label = "voicePatrol")
    val patrolPhase = patrolTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6800, easing = LinearEasing), RepeatMode.Restart),
        label = "patrolPhase"
    )
    // Фаза читается в draw-фазе Canvas: сцена не рекомпозируется на каждый кадр.
    val facingTarget by remember {
        derivedStateOf { if (cos(patrolPhase.value * 2f * PI) >= 0f) 1f else -1f }
    }
    val facing by animateFloatAsState(
        targetValue = facingTarget,
        animationSpec = tween(300),
        label = "patrolFacing"
    )

    // Ритмичный подскок в такт фазе общения (всё читается в draw-фазе Canvas).
    val hopDuration = when (ui.phase) {
        VoicePhase.SPEAKING -> 480
        VoicePhase.THINKING -> 640
        VoicePhase.LISTENING -> 1000
        else -> 1600
    }
    val hopTransition = rememberInfiniteTransition(label = "voiceHop")
    val hopPhase by hopTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(hopDuration, easing = LinearEasing), RepeatMode.Restart),
        label = "hopPhase"
    )
    val rhythmHop = abs(sin(hopPhase * PI)).toFloat() * when (ui.phase) {
        VoicePhase.SPEAKING -> 0.36f
        VoicePhase.THINKING -> 0.16f
        VoicePhase.LISTENING -> 0.12f
        else -> 0.08f
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(SubQBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onBargeIn() }
    ) {
        AmbientBackground()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть голосовой чат", tint = SubQText)
                }
                Text(
                    "Голосовой чат",
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = SubQSurfaceHigh.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SubQBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClose)
                ) {
                    Text(
                        "К чату",
                        style = MaterialTheme.typography.labelMedium,
                        color = SubQText,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                VersionBadge(compact = true)
            }

            // Чип-переключатель: один тап — следующий загруженный голос с превью.
            Surface(
                color = SubQSurfaceHigh.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenVoicePicker)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoiceBars(level = 0.45f, active = ui.phase == VoicePhase.SPEAKING)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        voice.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = SubQAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    if (voice.engine == VoiceEngineKind.GOOGLE) {
                        Text(
                            "Google TTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = SubQMuted,
                            maxLines = 1
                        )
                    } else {
                        FreeApiBadge()
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "· выбрать",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Причина отката на системный TTS: точный код и текст ошибки ElevenLabs.
            elevenError?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQError,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
            // Сцена с жучком: патрулирует в центральной зоне и подпрыгивает в такт.
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    SubQBug(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        mood = BugMood.IDLE,
                        interactive = true,
                        look = look,
                        patrol = { sin(patrolPhase.value * 2f * PI).toFloat() * 3.6f },
                        facing = { facing },
                        rhythmHop = rhythmHop,
                        onTap = onTickle
                    )
                    if (previewAvailable) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = SubQAccent.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.8f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenPreview)
                        ) {
                            Text(
                                "Посмотреть ▶",
                                style = MaterialTheme.typography.labelLarge,
                                color = SubQAccent,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Статус и последние реплики.
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    status,
                    style = MaterialTheme.typography.titleLarge,
                    color = SubQAccent
                )
                val heard = ui.partial.ifBlank { ui.heard }
                if (heard.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Вы: $heard",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubQMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ui.reply.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        ui.reply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubQText,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ui.error?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQError,
                        textAlign = TextAlign.Center
                    )
                    if (ui.inputSettingsHint) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenInputSettings,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                inputSettingsLabel(),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Микрофон-орб: слушать / перебить / остановить.
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = if (ui.phase == VoicePhase.LISTENING) {
                        SubQAccent.copy(alpha = 0.20f)
                    } else {
                        SubQSurfaceHigh.copy(alpha = 0.85f)
                    },
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (ui.phase == VoicePhase.LISTENING) SubQAccent else SubQBorder
                    ),
                    modifier = Modifier
                        .size(76.dp)
                        .clickable(onClick = onMicTap)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (ui.phase) {
                            VoicePhase.LISTENING -> VoiceBars(level = ui.rms, active = true)
                            VoicePhase.SPEAKING -> StopGlyph()
                            VoicePhase.THINKING -> Text("…", color = SubQAccent, style = MaterialTheme.typography.headlineSmall)
                            VoicePhase.IDLE -> VoiceMicIcon(tint = SubQAccent)
                        }
                    }
                }
            }
            Text(
                when (ui.phase) {
                    VoicePhase.SPEAKING -> "Коснитесь экрана или орба, чтобы перебить"
                    VoicePhase.LISTENING -> "Говорите — или коснитесь орба, чтобы остановить"
                    else -> "Непрерывный разговор: ответ зачитывается и микрофон включается снова"
                },
                style = MaterialTheme.typography.labelSmall,
                color = SubQMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(10.dp))
        }

        // Подтверждение опасного действия поверх голосового чата: один тап, без выхода из разговора.
        approval?.let { request ->
            VoiceApprovalCard(
                request = request,
                onDecision = onApproval,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 110.dp)
            )
        }
    }
}

/** Стеклянная карточка подтверждения инструмента поверх голосового чата. */
@Composable
private fun VoiceApprovalCard(
    request: ApprovalRequest,
    onDecision: (ApprovalDecision) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SubQGlass,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.6f)),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = SubQAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Нужно подтверждение",
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                request.reason,
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Text(
                "${request.toolName}  ${request.arguments.take(300)}",
                fontFamily = CodeFontFamily,
                fontSize = 10.sp,
                color = SubQText,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onDecision(ApprovalDecision.ONCE) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubQAccent,
                        contentColor = SubQBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Разрешить")
                }
                OutlinedButton(
                    onClick = { onDecision(ApprovalDecision.DENY) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Отклонить", color = SubQError)
                }
            }
        }
    }
}

/** Ищет визуальный артефакт (html/svg) в ответе текущего хода или созданных файлах. */
private fun findVoicePreview(messages: List<UiMessage>, reply: String): PreviewContent? {
    val lastUser = messages.indexOfLast { it.role == MessageRole.USER }
    val turn = if (lastUser >= 0) messages.drop(lastUser + 1) else messages
    turn.asReversed().forEach { message ->
        when (message.role) {
            MessageRole.TOOL -> {
                if (message.toolName == "write_file" || message.toolName == "edit_file") {
                    val args = runCatching { JSONObject(message.toolArgs.orEmpty()) }.getOrNull()
                    val path = args?.optString("path").orEmpty()
                    val language = when {
                        path.endsWith(".svg", ignoreCase = true) -> "svg"
                        path.endsWith(".html", ignoreCase = true) ||
                            path.endsWith(".htm", ignoreCase = true) -> "html"
                        else -> null
                    }
                    val content = args?.optString("content").orEmpty()
                        .ifBlank { args?.optString("new_string").orEmpty() }
                    if (language != null && content.isNotBlank()) {
                        return PreviewContent(content, language)
                    }
                }
            }
            MessageRole.ASSISTANT -> previewFromText(message.content)?.let { return it }
            else -> Unit
        }
    }
    return previewFromText(reply)
}

/** Первый визуальный блок ```html / ```svg в тексте ответа. */
private fun previewFromText(text: String): PreviewContent? {
    if (text.isBlank()) return null
    Regex("```([\\w+-]*)\\n([\\s\\S]*?)```").findAll(text).forEach { match ->
        val code = match.groupValues[2].trimEnd()
        previewLanguageFor(code, match.groupValues[1])?.let { return PreviewContent(code, it) }
    }
    previewLanguageFor(text, "")?.let { return PreviewContent(text.trim(), it) }
    return null
}

/** Компактная лента встроенных голосов для шторки настроек: тап = выбор + превью. */
@Composable
fun VoiceChipStrip(
    selectedId: String,
    onSelect: (VoiceProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VoiceCatalog.freeVoices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { voice ->
                    val selected = voice.id == selectedId
                    Surface(
                        color = if (selected) SubQAccent.copy(alpha = 0.16f) else SubQSurfaceHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) SubQAccent.copy(alpha = 0.7f) else SubQBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { onSelect(voice) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                voice.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SubQAccent else SubQText
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                voice.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Стеклянная шторка выбора движка и голоса прямо из голосового чата. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoicePickerSheet(
    selectedId: String,
    systemVoices: List<Pair<String, Boolean>>,
    onSelect: (VoiceProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var engine by remember { mutableStateOf(VoiceCatalog.byId(selectedId).engine) }
    val googleVoices = remember(systemVoices) {
        systemVoices.map { (name, female) -> VoiceCatalog.googleSystemVoice(name, female) } +
            VoiceCatalog.googlePresets
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SubQGlass,
        contentColor = SubQText,
        dragHandle = {
            Surface(
                color = SubQBorder,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 38.dp, height = 4.dp)
            ) {}
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FalkeLogo(size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Голос", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (engine == VoiceEngineKind.ELEVENLABS) {
                            "ElevenLabs HD · нейросетевые голоса"
                        } else {
                            "Google · бесплатно, 0 кредитов"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VersionBadge(compact = true)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(SubQSurfaceHigh.copy(alpha = 0.7f), RoundedCornerShape(50))
                    .padding(3.dp)
            ) {
                EngineTab(
                    label = "ElevenLabs HD",
                    selected = engine == VoiceEngineKind.ELEVENLABS,
                    modifier = Modifier.weight(1f)
                ) { engine = VoiceEngineKind.ELEVENLABS }
                EngineTab(
                    label = "Google",
                    selected = engine == VoiceEngineKind.GOOGLE,
                    modifier = Modifier.weight(1f)
                ) { engine = VoiceEngineKind.GOOGLE }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val list = if (engine == VoiceEngineKind.ELEVENLABS) {
                    VoiceCatalog.freeVoices
                } else {
                    googleVoices
                }
                list.forEach { profile ->
                    VoiceOptionRow(profile, profile.id == selectedId) { onSelect(profile) }
                }
            }
            if (engine == VoiceEngineKind.GOOGLE && systemVoices.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Системные голоса Google появятся, когда TTS на телефоне будет готов",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
        }
    }
}

@Composable
private fun EngineTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) SubQAccent.copy(alpha = 0.18f) else Color.Transparent,
        shape = RoundedCornerShape(50),
        border = if (selected) BorderStroke(1.dp, SubQAccent.copy(alpha = 0.55f)) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) SubQAccent else SubQMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun VoiceOptionRow(
    voice: VoiceProfile,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        color = if (selected) SubQAccent.copy(alpha = 0.14f) else SubQSurfaceHigh.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) SubQAccent.copy(alpha = 0.7f) else SubQBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onSelect)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceBars(level = 0.45f, active = selected)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    voice.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) SubQAccent else SubQText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    voice.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    maxLines = 1
                )
            }
            if (selected) {
                Text("выбран", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
            }
        }
    }
}

/** Превью голоса из настроек: ElevenLabs/Edge с фолбэком на системный TTS. */
@Composable
fun rememberVoicePreview(
    networkSpeech: (suspend (String, VoiceProfile) -> ByteArray?)? = null
): (VoiceProfile) -> Unit {
    val context = LocalContext.current
    val speaker = remember { VoiceSpeaker(context.applicationContext, networkSpeech) }
    DisposableEffect(Unit) {
        onDispose { speaker.release() }
    }
    return remember(speaker) {
        { voice -> speaker.speak(VoiceCatalog.sampleLine(voice), voice) }
    }
}

/** Мини-эквалайзер: прыгающие полоски, читаемые в draw-фазе. */
@Composable
private fun VoiceBars(level: Float, active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "voiceBars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "voiceBarsPhase"
    )
    Canvas(modifier.size(width = 22.dp, height = 16.dp)) {
        val bars = 4
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val wave = abs(sin((phase + i * 0.18f) * 2f * PI.toFloat()))
            val norm = if (active) 0.35f + 0.65f * level.coerceIn(0f, 1f) else 0.35f
            val barHeight = size.height * (0.2f + 0.8f * wave * norm)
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
fun VoiceMicIcon(tint: Color, modifier: Modifier = Modifier, iconSize: Dp = 26.dp) {
    Canvas(modifier.size(iconSize)) {
        val w = size.width
        val stroke = w * 0.10f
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

@Composable
private fun StopGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier.size(26.dp)) {
        drawRoundRect(
            color = SubQAccent,
            topLeft = Offset(size.width * 0.25f, size.height * 0.25f),
            size = Size(size.width * 0.5f, size.height * 0.5f),
            cornerRadius = CornerRadius(size.width * 0.1f)
        )
    }
}
