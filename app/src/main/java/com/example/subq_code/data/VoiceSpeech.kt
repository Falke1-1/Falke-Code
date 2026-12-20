package com.example.subq_code.data

/** События потоковой озвучки: фразы по мере генерации, конец хода и перебивание. */
sealed interface VoiceReplyEvent {
    data class Say(val text: String) : VoiceReplyEvent
    data object Done : VoiceReplyEvent
    data object Cancelled : VoiceReplyEvent
}

/**
 * Режет потоковый ответ модели на готовые фразы для TTS.
 *
 * Работает инкрементально: держит хвост из двух символов (чтобы ``` не терялся
 * на границе чанков), вырезает блоки кода с короткой живой фразой вместо них и
 * отдаёт предложение сразу после знака конца предложения, не дожидаясь всего ответа.
 */
class VoiceSpeechStreamer {

    private val raw = StringBuilder()
    private val pending = StringBuilder()
    private var inCode = false

    fun reset() {
        raw.clear()
        pending.clear()
        inCode = false
    }

    fun append(text: String, emit: (String) -> Unit) {
        if (text.isEmpty()) return
        raw.append(text)
        process(final = false, emit = emit)
    }

    fun flush(emit: (String) -> Unit) {
        process(final = true, emit = emit)
        emitPending(emit, force = true)
    }

    private fun process(final: Boolean, emit: (String) -> Unit) {
        val limit = if (final) raw.length else (raw.length - 2).coerceAtLeast(0)
        var i = 0
        while (i < limit) {
            if (inCode) {
                if (raw.startsWith("```", i)) {
                    inCode = false
                    pending.append(" Код уже вывел в чат, посмотри. ")
                    i += 3
                } else {
                    i++
                }
            } else {
                if (raw.startsWith("```", i)) {
                    emitPending(emit, force = true)
                    inCode = true
                    i += 3
                } else {
                    pending.append(raw[i])
                    i++
                    drainSentences(emit)
                }
            }
        }
        raw.delete(0, i)
    }

    private fun drainSentences(emit: (String) -> Unit) {
        while (true) {
            val boundary = sentenceBoundary(pending, final = false)
            if (boundary < 0) break
            val sentence = pending.substring(0, boundary + 1)
            pending.delete(0, boundary + 1)
            val clean = cleanForSpeech(sentence)
            if (clean.isNotBlank()) emit(clean)
        }
        // Длинная фраза без точки: отдаём ~120 символов по запятой/пробелу,
        // чтобы озвучка стартовала мгновенно, а не ждала конца абзаца.
        if (pending.length >= 120) {
            val cut = pending.lastIndexOfAny(charArrayOf(',', ';', ':', ' '), 110)
                .let { if (it > 40) it else 110 }
            val chunk = pending.substring(0, cut + 1)
            pending.delete(0, cut + 1)
            val clean = cleanForSpeech(chunk)
            if (clean.isNotBlank()) emit(clean)
        }
    }

    private fun emitPending(emit: (String) -> Unit, force: Boolean) {
        if (pending.isBlank()) return
        if (!force) return
        val clean = cleanForSpeech(pending.toString())
        pending.clear()
        if (clean.isNotBlank()) emit(clean)
    }

    private fun sentenceBoundary(text: CharSequence, final: Boolean): Int {
        for (index in text.indices) {
            val ch = text[index]
            val next = text.getOrNull(index + 1)
            val endOfText = index == text.lastIndex
            if (endOfText && !final) return -1
            when {
                ch in ".!?…" && (next == null || next.isWhitespace()) -> return index
                // Перенос строки тоже граница: списки и абзацы озвучиваются сразу.
                ch == '\n' -> return index
            }
        }
        return -1
    }

    companion object {
        /** Человеческий текст для TTS: без markdown, ссылок, путей, эмодзи и мусора. */
        fun cleanForSpeech(text: String): String {
            var s = text
            s = Regex("\\[([^\\]]*)]\\([^)]*\\)").replace(s, "$1")
            s = Regex("https?://\\S+|www\\.\\S+").replace(s, " ")
            s = Regex("(?:[A-Za-z]:\\\\|/)?(?:[\\w.-]+[\\\\/]){2,}[\\w.-]+").replace(s, " ")
            s = s.replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
            s = s.replace(Regex("(?m)^\\s*[-*•>]\\s+"), "")
            s = s.replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
            s = s.replace("**", "").replace("__", "").replace("~~", "")
            s = s.replace('|', ',')
            s = Regex("[*#_~^<>]+").replace(s, " ")
            s = Regex("[\\p{So}\\p{Sk}]+").replace(s, " ")
            s = s.replace("\u200D", " ").replace("\uFE0F", " ")
            // Нормальные паузы: тире и многоточия не должны склеивать слова.
            s = s.replace(Regex("\\s*[—–]\\s*"), " — ")
            s = s.replace(Regex("\\s+"), " ").trim()
            s = s.trimStart(',', '.', ';', ':', ' ')
            return s.take(600)
        }
    }
}
