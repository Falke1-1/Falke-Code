package com.example.subq_code.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.sqrt

/**
 * Бесплатный Edge Neural TTS (те же нейросетевые голоса, что в браузере Edge).
 *
 * Протокол Microsoft Read Aloud: WebSocket, два текстовых сообщения
 * (конфиг + SSML) и бинарные аудио-чанки до `Path:turn.end`.
 * Всё в OkHttp, поэтому APK не растёт: ни одного нового веса или библиотеки.
 */
object EdgeTts {

    private const val TAG = "FalkeVoice"
    private const val TRUSTED_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val WSS =
        "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1"
    private const val GEC_VERSION = "1-130.0.2849.68"
    private const val OUTPUT_FORMAT = "audio-24khz-48kbitrate-mono-mp3"
    private const val TIMEOUT_MS = 2500L

    private val client = com.example.subq_code.network.HttpConnectionPool.shared.newBuilder()
        .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .writeTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .build()

    /** Синтез фразы; null означает таймаут/ошибку сети и переход на системный TTS. */
    suspend fun synthesize(text: String, voice: VoiceProfile): ByteArray? =
        withContext(Dispatchers.IO) {
            val queue = LinkedBlockingQueue<ByteArray>(1)
            val audio = ByteArrayOutputStream()
            val request = Request.Builder()
                .url(buildUrl())
                .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
                .header("Pragma", "no-cache")
                .header("Cache-Control", "no-cache")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.2849.68"
                )
                .build()
            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(configMessage())
                    webSocket.send(ssmlMessage(text, voice))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.contains("Path:turn.end")) {
                        queue.offer(audio.toByteArray())
                    }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    val data = bytes.toByteArray()
                    if (data.size <= 2) return
                    val headerLength = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
                    val start = 2 + headerLength
                    if (start < data.size) audio.write(data, start, data.size - start)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "Edge TTS недоступен: ${t.message} (${response?.code})")
                    queue.offer(ByteArray(0))
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    queue.offer(ByteArray(0))
                }
            }
            val socket = client.newWebSocket(request, listener)
            try {
                val result = queue.poll(TIMEOUT_MS, TimeUnit.MILLISECONDS)
                result?.takeIf { it.isNotEmpty() }
            } catch (t: InterruptedException) {
                null
            } finally {
                socket.cancel()
            }
        }

    private fun buildUrl(): String {
        val connectionId = UUID.randomUUID().toString().replace("-", "")
        return "$WSS?TrustedClientToken=$TRUSTED_TOKEN&Sec-MS-GEC=${secMsGec()}" +
            "&Sec-MS-GEC-Version=$GEC_VERSION&ConnectionId=$connectionId"
    }

    /** Подпись запроса: SHA-256 от 100-нс тиков (окно 5 минут) и клиентского токена. */
    private fun secMsGec(): String {
        // Точная Long-арифметика: Double на ~1.36e16 теряет последние цифры тиков.
        val seconds = System.currentTimeMillis() / 1000
        val rounded = seconds - seconds % 300
        val ticks = (rounded + 11_644_473_600L) * 10_000_000L
        val input = "$ticks$TRUSTED_TOKEN"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.US_ASCII))
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun configMessage(): String =
        "X-Timestamp:${timestamp()}\r\n" +
            "Content-Type:application/json; charset=utf-8\r\n" +
            "Path:speech.config\r\n\r\n" +
            "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":" +
            "{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"}," +
            "\"outputFormat\":\"$OUTPUT_FORMAT\"}}}}"

    private fun ssmlMessage(text: String, voice: VoiceProfile): String {
        val requestId = UUID.randomUUID().toString().replace("-", "")
        // Живые паузы на знаках препинания: точка длиннее, запятая короче.
        val withPauses = escapeXml(text)
            .replace(Regex("([.!?…])\\s+"), "$1<break time='260ms'/>")
            .replace(Regex("([,;:])\\s+"), "$1<break time='120ms'/>")
        val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='ru-RU'>" +
            "<voice name='${voice.edgeVoice}'><prosody ${voice.edgeProsody}>" +
            "$withPauses</prosody></voice></speak>"
        return "X-RequestId:$requestId\r\nContent-Type:application/ssml+xml\r\n" +
            "X-Timestamp:${timestamp()}\r\nPath:ssml\r\n\r\n$ssml"
    }

    private fun timestamp(): String {
        val format = SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss", Locale.US)
        format.timeZone = TimeZone.getTimeZone("GMT")
        return format.format(Date()) + " GMT+0000 (Coordinated Universal Time)"
    }

    private fun escapeXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

/**
 * Единая точка озвучки: OpenAI /audio/speech (если провайдер умеет) →
 * Edge Neural TTS → системный Android TextToSpeech, воспроизведение через
 * аппаратный MediaPlayer с корректным AudioFocus. Ресурсы освобождаются release().
 */
class VoiceSpeaker(
    context: Context,
    private val openAiSpeech: (suspend (String, VoiceProfile) -> ByteArray?)? = null,
    onReady: (() -> Unit)? = null,
    private val onAmplitude: ((Float) -> Unit)? = null
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    // Единые атрибуты на всю голосовую сессию: ассистентская речь, а не медиа.
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var visualizer: Visualizer? = null
    private var focusRequest: AudioFocusRequest? = null
    /** AudioFocus удерживается всю голосовую сессию, а не пересоздаётся между фразами. */
    private var sessionActive = false
    /** Возврат маршрута из HFP в A2DP делаем один раз за сессию. */
    private var routeResetDone = false
    private var systemTts: TextToSpeech? = null
    private var systemTtsReady = false
    private var systemTtsFailed = false
    private var listenerInstalled = false
    private var utteranceDone: (() -> Unit)? = null
    private var speakJob: Job? = null
    private val ttsCacheDir = File(appContext.cacheDir, "tts_cache")

    val isSpeaking: Boolean get() = speakJob?.isActive == true

    /** Системный TTS инициализирован: после поворота экрана это сигнал продолжить чтение. */
    val isTtsReady: Boolean get() = systemTtsReady

    /** Русские системные голоса Google: имя из tts.voices и признак женского тембра. */
    fun russianSystemVoices(): List<Pair<String, Boolean>> = runCatching {
        systemTts?.voices.orEmpty()
            .filter { it.locale.language == "ru" }
            .map { it.name to it.features.contains("female") }
            .sortedBy { it.first }
    }.getOrDefault(emptyList())

    init {
        cleanupTempAudio()
        systemTts = runCatching {
            TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    systemTtsReady = true
                    onReady?.invoke()
                } else {
                    systemTtsFailed = true
                    Log.w("FalkeVoice", "Системный TTS недоступен: status=$status")
                }
            }
        }.onFailure {
            systemTtsFailed = true
            Log.w("FalkeVoice", "Не удалось создать TextToSpeech", it)
        }.getOrNull()
    }

    /** После аварийного завершения процесса в cache остаются mp3: удаляем старые при старте. */
    private fun cleanupTempAudio() {
        runCatching {
            val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
            appContext.cacheDir.listFiles()
                ?.filter {
                    it.name.startsWith("falke_voice_") && it.name.endsWith(".mp3") &&
                        it.lastModified() < cutoff
                }
                ?.forEach { it.delete() }
        }
    }

    /**
     * Начало голосовой сессии: один AudioFocus и один набор AudioAttributes
     * до [endSession]. Повторные вызовы безопасны.
     */
    fun beginSession() {
        if (sessionActive) return
        sessionActive = true
        routeResetDone = false
        requestFocus()
    }

    /** Конец голосовой сессии: микрофону и другим приложениям возвращается фокус. */
    fun endSession() {
        if (!sessionActive) return
        sessionActive = false
        abandonFocus()
    }

    /** Озвучивает текст; onDone вызывается только при естественном завершении (не при stop()). */
    fun speak(text: String, voice: VoiceProfile, onDone: (() -> Unit)? = null) {
        // Не stop(): фокус и аудиосессия остаются живыми между фразами,
        // иначе MIUI/HyperOS «давит» громкость на каждом пересоздании.
        stopPlayback()
        beginSession()
        speakJob = scope.launch {
            val clean = prepareForSpeech(text)
            if (clean.isBlank()) {
                onDone?.invoke()
                return@launch
            }
            // Bluetooth-гарнитуре нужно ~350 мс, чтобы вернуться из HFP в A2DP,
            // иначе обрезается начало первой фразы. Только один раз за сессию.
            if (!routeResetDone) {
                routeResetDone = true
                if (resetAudioRoute()) delay(350)
            }
            try {
                val audio = synthesize(clean, voice)
                val played = audio != null && playMp3(audio)
                if (!played) speakSystem(clean, voice)
                Log.d(
                    "FalkeVoice",
                    "Озвучено ${clean.length} симв. голосом ${voice.name} " +
                        "(${if (played) "MediaPlayer" else "TTS"})"
                )
            } catch (t: Throwable) {
                Log.w("FalkeVoice", "Ошибка озвучки: ${t.message}")
            } finally {
                if (isActive) onDone?.invoke()
            }
        }
    }

    /**
     * Предзагрузка следующего блока: синтез идёт параллельно воспроизведению
     * текущего и оседает в MP3-кэш, поэтому следующий speak() стартует мгновенно.
     */
    fun preload(text: String, voice: VoiceProfile) {
        if (text.isBlank()) return
        val key = cacheFile(text, voice).name
        if (preloads[key]?.isActive == true) return
        // Держим карту короткой: завершённые задачи не нужны.
        preloads.entries.removeAll { !it.value.isActive }
        preloads[key] = scope.launch {
            runCatching { synthesize(prepareForSpeech(text), voice) }
        }
    }

    private val preloads = java.util.concurrent.ConcurrentHashMap<String, Job>()

    private suspend fun synthesize(text: String, voice: VoiceProfile): ByteArray? {
        // MP3-кэш на диске: повторная фраза звучит мгновенно и стоит 0 кредитов.
        readCache(text, voice)?.let { return it }
        // Google TTS бесплатный и локальный: сеть для него не нужна.
        if (voice.engine == VoiceEngineKind.GOOGLE) return null
        val audio = openAiSpeech?.let { speech ->
            runCatching { withTimeoutOrNull(2500) { speech(text, voice) } }.getOrNull()
        } ?: runCatching { withTimeoutOrNull(2500) { EdgeTts.synthesize(text, voice) } }.getOrNull()
        if (audio != null) writeCache(text, voice, audio)
        return audio
    }

    private fun cacheFile(text: String, voice: VoiceProfile): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${voice.id}|$text".toByteArray(Charsets.UTF_8))
        return File(ttsCacheDir, digest.joinToString("") { "%02x".format(it) } + ".mp3")
    }

    private fun readCache(text: String, voice: VoiceProfile): ByteArray? = runCatching {
        cacheFile(text, voice).takeIf { it.isFile && it.length() > 0 }?.readBytes()
    }.getOrNull()

    private fun writeCache(text: String, voice: VoiceProfile, bytes: ByteArray) {
        runCatching {
            ttsCacheDir.mkdirs()
            cacheFile(text, voice).writeBytes(bytes)
            // Держим кэш компактным: не больше 200 фраз.
            val files = ttsCacheDir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
            if (files.size > 200) files.take(files.size - 200).forEach { it.delete() }
        }
    }

    private suspend fun speakSystem(text: String, voice: VoiceProfile) {
        val tts = systemTts ?: return
        if (!systemTtsReady) {
            if (systemTtsFailed) return
            // Ждём инициализации максимум 2.5 с, не блокируя главный поток.
            val deadline = SystemClock.uptimeMillis() + 2500
            while (!systemTtsReady && !systemTtsFailed && SystemClock.uptimeMillis() < deadline) {
                delay(50)
            }
            if (!systemTtsReady) return
        }
        if (!listenerInstalled) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    scope.launch { utteranceDone?.invoke() }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    scope.launch { utteranceDone?.invoke() }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    scope.launch { utteranceDone?.invoke() }
                }
            })
            listenerInstalled = true
        }
        runCatching { tts.setAudioAttributes(audioAttributes) }
        tts.language = Locale.forLanguageTag("ru-RU")
        // Конкретный системный голос из списка Google (если выбран).
        voice.ttsVoiceName?.let { name ->
            runCatching {
                tts.voices?.firstOrNull { it.name == name }?.let { tts.voice = it }
            }
        }
        tts.setPitch(voice.ttsPitch)
        tts.setSpeechRate(voice.ttsRate)
        val utteranceId = "falke_${System.currentTimeMillis()}"
        suspendCancellableCoroutine { cont ->
            utteranceDone = { if (cont.isActive) cont.resume(Unit) }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            cont.invokeOnCancellation {
                utteranceDone = null
                tts.stop()
            }
        }
        utteranceDone = null
    }

    private suspend fun playMp3(bytes: ByteArray): Boolean = suspendCancellableCoroutine { cont ->
        val file = File(appContext.cacheDir, "falke_voice_${System.currentTimeMillis()}.mp3")
        val started = runCatching {
            file.writeBytes(bytes)
            val player = MediaPlayer()
            player.setAudioAttributes(audioAttributes)
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener {
                releasePlayer()
                file.delete()
                if (cont.isActive) cont.resume(true)
            }
            player.setOnErrorListener { _, _, _ ->
                releasePlayer()
                file.delete()
                if (cont.isActive) cont.resume(false)
                true
            }
            player.prepare()
            player.start()
            mediaPlayer = player
            attachVisualizer(player)
        }
        if (started.isFailure) {
            file.delete()
            if (cont.isActive) cont.resume(false)
        }
        cont.invokeOnCancellation {
            releasePlayer()
            file.delete()
        }
    }

    /** Обрывает текущую фразу, сохраняя AudioFocus и аудиосессию. */
    private fun stopPlayback() {
        speakJob?.cancel()
        speakJob = null
        releasePlayer()
        systemTts?.stop()
        utteranceDone = null
    }

    fun stop() {
        stopPlayback()
        endSession()
    }

    fun release() {
        stop()
        scope.cancel()
        systemTts?.shutdown()
        systemTts = null
    }

    /**
     * Реальная амплитуда TTS для живой анимации жучка: Visualizer на аудиосессии
     * MediaPlayer. На устройствах без поддержки тихо остаёмся с ритмичной анимацией.
     */
    private fun attachVisualizer(player: MediaPlayer) {
        val callback = onAmplitude ?: return
        runCatching {
            val viz = Visualizer(player.audioSessionId)
            viz.captureSize = Visualizer.getCaptureSizeRange()[0]
            viz.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                        val data = waveform ?: return
                        var sum = 0.0
                        data.forEach { byte ->
                            val value = (byte.toInt() and 0xFF) - 128
                            sum += value.toDouble() * value
                        }
                        val rms = sqrt(sum / data.size.coerceAtLeast(1)) / 128.0
                        callback(rms.toFloat().coerceIn(0f, 1f))
                    }

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {}
                },
                Visualizer.getMaxCaptureRate() / 2,
                true,
                false
            )
            viz.enabled = true
            visualizer = viz
        }
    }

    private fun releasePlayer() {
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        visualizer = null
        mediaPlayer?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = request
            audioManager?.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    /**
     * После SpeechRecognizer гарнитура часто остаётся в режиме HFP/SCO (микрофон),
     * и озвучка не слышна в наушниках. Возвращаем обычный маршрут: стерео A2DP
     * или проводные наушники. true означает, что маршрут действительно менялся.
     */
    @Suppress("DEPRECATION")
    private fun resetAudioRoute(): Boolean {
        val manager = audioManager ?: return false
        var changed = false
        runCatching {
            if (manager.mode != AudioManager.MODE_NORMAL) {
                manager.mode = AudioManager.MODE_NORMAL
                changed = true
            }
        }
        runCatching {
            if (manager.isBluetoothScoOn) {
                manager.stopBluetoothSco()
                manager.isBluetoothScoOn = false
                changed = true
            }
        }
        return changed
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(null)
        }
        focusRequest = null
    }

    /**
     * Чистая человеческая речь перед озвучкой: без эмодзи, блоков кода,
     * markdown, ссылок и длинных путей — кредиты ElevenLabs тратятся только
     * на произносимый текст.
     */
    private fun prepareForSpeech(text: String): String {
        var s = text
        // Код вслух не читаем: одна живая фраза вместо полотна.
        s = Regex("```[\\s\\S]*?```").replace(s, " Код уже вывел в чат, посмотри. ")
        s = Regex("~~~[\\s\\S]*?~~~").replace(s, " Код уже вывел в чат, посмотри. ")
        s = Regex("`([^`]*)`").replace(s, " ")
        s = Regex("\\[([^\\]]*)]\\([^)]*\\)").replace(s, "$1")
        s = Regex("https?://\\S+|www\\.\\S+").replace(s, " ")
        // Длинные пути: /a/b/c, C:\a\b\c, src/main/java/...
        s = Regex("(?:[A-Za-z]:\\\\|/)?(?:[\\w.-]+[\\\\/]){2,}[\\w.-]+").replace(s, " ")
        s = Regex("(?m)^\\s{0,3}#{1,6}\\s*").replace(s, "")
        s = Regex("(?m)^\\s*[-*•>]\\s+").replace(s, "")
        s = Regex("(?m)^\\s*\\d+[.)]\\s+").replace(s, "")
        s = s.replace("**", "").replace("__", "").replace("~~", "")
        s = s.replace('|', ',')
        s = Regex("[*#_~^<>]+").replace(s, " ")
        s = EMOJI_REGEX.replace(s, " ")
        s = s.replace("\u200D", " ").replace("\uFE0F", " ")
        // Чистые паузы и лёгкая человеческая интонация.
        s = s.replace(Regex("\\s*[—–]\\s*"), " — ")
        s = s.replace(Regex("([.!?…])\\1+"), "$1")
        s = s.replace(Regex("\\s+([,.!?…;:])"), "$1")
        s = s.replace(Regex("\\s+"), " ").trim()
        return s.take(600)
    }

    private companion object {
        /** Эмодзи и пиктограммы: Unicode-категории Symbol other / Symbol modifier. */
        val EMOJI_REGEX = Regex("[\\p{So}\\p{Sk}]+")
    }
}
