package com.example.subq_code.data

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.atan
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Чистое решающее правило перебивания (без Android, проверяется в JVM-тестах).
 *
 * Кадр микрофона считается «речью пользователя», только если он громче сразу
 * трёх порогов:
 *  - жёсткого минимума речи ([hardMinDb]);
 *  - адаптивной эхо-полки ([marginDb] над фоновым шумом);
 *  - текущей громкости TTS минимум в 2.5–3 раза по RMS ([ratioDb] ≈ +9…+11 дБ):
 *    звук собственного динамика не должен обрывать ответ жучка.
 *
 * Первые [graceMs] после старта воспроизведения VAD молчит: динамик и AEC
 * ещё стабилизируются (перебивание тапом при этом работает всегда).
 */
class BargeInGate(
    val ratioDb: Double = 9.0,
    val marginDb: Double = 10.0,
    val hardMinDb: Double = -38.0,
    val requiredMs: Int = 200,
    val frameMs: Int = 20,
    val graceMs: Long = 500
) {
    private var speechMs = 0

    fun reset() {
        speechMs = 0
    }

    /** true означает устойчивую речь пользователя: можно обрывать TTS. */
    fun onFrame(micDb: Double, ttsDb: Double, noiseFloorDb: Double, elapsedMs: Long): Boolean {
        if (elapsedMs < graceMs) {
            speechMs = 0
            return false
        }
        val threshold = maxOf(hardMinDb, noiseFloorDb + marginDb, ttsDb + ratioDb)
        speechMs = if (micDb > threshold) {
            speechMs + frameMs
        } else {
            max(0, speechMs - frameMs * 2)
        }
        return speechMs >= requiredMs
    }

    companion object {
        /**
         * Без AcousticEchoCanceler эхо гасится только самим порогом:
         * требуем ещё более громкую и длинную речь.
         */
        fun forDevice(aecAvailable: Boolean): BargeInGate = if (aecAvailable) {
            BargeInGate()
        } else {
            BargeInGate(
                ratioDb = 11.0,
                marginDb = 13.0,
                hardMinDb = -32.0,
                requiredMs = 300
            )
        }
    }
}

/**
 * Сторож перебивания: пока ассистент говорит, микрофон остаётся открытым в
 * режиме VOICE_COMMUNICATION с AcousticEchoCanceler. Устойчивая энергия выше
 * адаптивной эхо-полки и громкости TTS означает, что заговорил пользователь.
 */
class BargeInMonitor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var record: AudioRecord? = null

    /** Текущая амплитуда выхода TTS (0..1), приходит из VoiceSpeaker. */
    @Volatile
    private var ttsLevel: Float = 0f

    fun onTtsLevel(level: Float) {
        ttsLevel = level.coerceIn(0f, 1f)
    }

    fun start(onSpeech: () -> Unit, onLevel: (Float) -> Unit) {
        if (job?.isActive == true) return
        job = scope.launch {
            val minBuffer = AudioRecord
                .getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
                .coerceAtLeast(BUFFER_BYTES)
            val rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    CHANNEL,
                    ENCODING,
                    minBuffer
                )
            }.getOrNull() ?: return@launch
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return@launch
            }
            record = rec
            val aecAvailable = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
            val aec = runCatching {
                if (aecAvailable) {
                    AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
                } else {
                    null
                }
            }.getOrNull()
            val ns = runCatching {
                NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
            // AGC выключен: на MIUI/HyperOS он «давит» громкость голоса жучка,
            // из-за чего звук плавает во время речи.
            val agc = runCatching {
                AutomaticGainControl.create(rec.audioSessionId)?.apply { enabled = false }
            }.getOrNull()
            val gate = BargeInGate.forDevice(aecAvailable = aec != null)
            val buffer = ShortArray(320) // 20 мс при 16 кГц
            var noiseFloor = -55.0
            var elapsedMs = 0L
            runCatching { rec.startRecording() }
            try {
                while (isActive) {
                    val read = rec.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    elapsedMs += 20
                    val db = dbFs(buffer, read)
                    onLevel(levelOf(db))
                    // В grace-окне эхо-полка быстро подстраивается под динамик,
                    // но перебивание не инициируется.
                    if (elapsedMs < gate.graceMs) {
                        noiseFloor = noiseFloor * 0.9 + db * 0.1
                        continue
                    }
                    if (db < noiseFloor + 4.0) {
                        noiseFloor = noiseFloor * 0.98 + db * 0.02
                    }
                    val ttsDb = levelToDb(ttsLevel)
                    if (gate.onFrame(db, ttsDb, noiseFloor, elapsedMs)) {
                        onSpeech()
                        break
                    }
                }
            } finally {
                runCatching { rec.stop() }
                rec.release()
                aec?.release()
                ns?.release()
                agc?.release()
                record = null
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        ttsLevel = 0f
        runCatching { record?.stop() }
        runCatching { record?.release() }
        record = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun dbFs(buffer: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) {
            val v = buffer[i] / 32768.0
            sum += v * v
        }
        val rms = sqrt(sum / count.coerceAtLeast(1))
        return 20.0 * log10(rms.coerceAtLeast(1e-6))
    }

    /** Нормализованная амплитуда 0..1 ↔ дБ по той же шкале −60…0. */
    private fun levelOf(db: Double): Float =
        ((db + 60.0) / 60.0).coerceIn(0.0, 1.0).toFloat()

    private fun levelToDb(level: Float): Double =
        (level.coerceIn(0f, 1f) * 60.0 - 60.0)

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        const val BUFFER_BYTES = 4096
    }
}

/**
 * Резервный голосовой контур для китайских прошивок, где SpeechRecognizer
 * отсутствует или отдаёт ERROR_CLIENT: пишем микрофон через AudioRecord,
 * сами ловим начало/конец речи по RMS и отдаём WAV на STT-endpoint провайдера.
 */
class VoiceUtteranceRecorder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var record: AudioRecord? = null

    /** Остановка намеренная: не показываем ошибку и не отдаём обрезанное аудио. */
    @Volatile
    private var cancelled = false

    /**
     * Пишет одну реплику. Пороги здесь чувствительные (режим Listening, без TTS):
     * старт речи по тихому сигналу, конец фразы после [END_SILENCE_MS] тишины,
     * жёсткий потолок [MAX_RECORD_MS] и отсечка [NO_SPEECH_LIMIT_MS] без речи.
     * Колбэк onAudio/onError вызывается ровно один раз, поэтому цикл не зависает.
     */
    fun start(
        onLevel: (Float) -> Unit,
        onAudio: (ByteArray) -> Unit,
        onError: (String) -> Unit
    ) {
        if (job?.isActive == true) return
        cancelled = false
        job = scope.launch {
            val pcm = ByteArrayOutputStream()
            val buffer = ShortArray(320)
            val bytes = ByteArray(640)
            var emitted = false
            fun finishAudio() {
                if (emitted) return
                emitted = true
                onAudio(wav(pcm.toByteArray()))
            }
            fun finishError(message: String) {
                if (emitted) return
                emitted = true
                onError(message)
            }
            val minBuffer = AudioRecord
                .getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
                .coerceAtLeast(BUFFER_BYTES)
            val rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    CHANNEL,
                    ENCODING,
                    minBuffer
                )
            }.getOrNull()
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                rec?.release()
                finishError("Микрофон занят или недоступен")
                return@launch
            }
            record = rec
            var noiseFloor = -55.0
            var speechMs = 0
            var silenceMs = 0
            var heardSpeech = false
            var totalMs = 0
            runCatching { rec.startRecording() }
            try {
                while (isActive) {
                    val read = rec.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    totalMs += 20
                    val db = dbFs(buffer, read)
                    onLevel(levelOf(db))
                    if (!heardSpeech) {
                        if (db < noiseFloor + 5.0) noiseFloor = noiseFloor * 0.97 + db * 0.03
                        // Чувствительный старт: тихая речь у микрофона тоже заводит запись.
                        if (db > max(noiseFloor + 6.0, -50.0)) speechMs += 20 else speechMs = 0
                        if (speechMs >= 120) heardSpeech = true
                        // До начала речи храним только 300 мс, чтобы не тащить тишину.
                        bufferToBytes(buffer, read, bytes)
                        pcm.write(bytes, 0, read * 2)
                        if (pcm.size() > PRE_ROLL_BYTES) {
                            val all = pcm.toByteArray()
                            pcm.reset()
                            pcm.write(all, all.size - PRE_ROLL_BYTES, PRE_ROLL_BYTES)
                        }
                        if (!heardSpeech && totalMs >= NO_SPEECH_LIMIT_MS) {
                            finishError("Не услышал речь · попробуйте ещё раз")
                            break
                        }
                    } else {
                        bufferToBytes(buffer, read, bytes)
                        pcm.write(bytes, 0, read * 2)
                        // Без TTS эхо нет: порог тишины ниже, чем у anti-echo gate.
                        silenceMs = if (db < max(noiseFloor + 5.0, -46.0)) silenceMs + 20 else 0
                        if (silenceMs >= END_SILENCE_MS) {
                            if (pcm.size() > MIN_SPEECH_BYTES) {
                                finishAudio()
                            } else {
                                finishError("Слишком короткая фраза · попробуйте ещё раз")
                            }
                            break
                        }
                    }
                    if (totalMs >= MAX_RECORD_MS) {
                        if (heardSpeech && pcm.size() > MIN_SPEECH_BYTES) {
                            finishAudio()
                        } else {
                            finishError("Не услышал речь · попробуйте ещё раз")
                        }
                        break
                    }
                }
            } finally {
                runCatching { rec.stop() }
                rec.release()
                record = null
                if (!emitted && !cancelled) finishError("Запись прервана · попробуйте ещё раз")
            }
        }
    }

    fun stop() {
        cancelled = true
        job?.cancel()
        job = null
        runCatching { record?.stop() }
        runCatching { record?.release() }
        record = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun bufferToBytes(buffer: ShortArray, count: Int, out: ByteArray) {
        for (i in 0 until count) {
            val v = buffer[i].toInt()
            out[i * 2] = (v and 0xFF).toByte()
            out[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
    }

    private fun dbFs(buffer: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) {
            val v = buffer[i] / 32768.0
            sum += v * v
        }
        return 20.0 * log10(sqrt(sum / count.coerceAtLeast(1)).coerceAtLeast(1e-6))
    }

    private fun levelOf(db: Double): Float =
        ((db + 60.0) / 60.0).coerceIn(0.0, 1.0).toFloat()

    /** PCM16 mono 16 кГц → WAV с корректным RIFF-заголовком для Whisper. */
    private fun wav(pcm: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size)
        fun le32(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
        }
        fun le16(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
        }
        out.write("RIFF".toByteArray()); le32(36 + pcm.size); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); le32(16); le16(1); le16(1)
        le32(SAMPLE_RATE); le32(SAMPLE_RATE * 2); le16(2); le16(16)
        out.write("data".toByteArray()); le32(pcm.size); out.write(pcm)
        return out.toByteArray()
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        const val BUFFER_BYTES = 4096
        const val PRE_ROLL_BYTES = 9600 // 300 мс PCM16 mono
        const val MIN_SPEECH_BYTES = 6400
        /** Жёсткий лимит тишины после фразы: запись не висит дольше ~1.2 с. */
        const val END_SILENCE_MS = 1200
        /** Потолок одной реплики: даже непрерывная речь обрывается через 15 с. */
        const val MAX_RECORD_MS = 15_000
        /** Если речи так и не было, сдаёмся через 8 с и возвращаем управление циклу. */
        const val NO_SPEECH_LIMIT_MS = 8_000
    }
}
