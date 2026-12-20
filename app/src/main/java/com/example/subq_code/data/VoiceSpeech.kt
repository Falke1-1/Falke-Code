package com.example.subq_code.data

/**
 * События потоковой озвучки: фразы по мере генерации, конец хода и перебивание.
 * [roundId] монотонно растёт на каждый голосовой раунд: слушатель отбрасывает
 * запоздавшие токены и аудиоблоки от старого раунда.
 */
sealed interface VoiceReplyEvent {
    val roundId: Long

    data class Say(val text: String, override val roundId: Long = 0) : VoiceReplyEvent
    data class Done(override val roundId: Long = 0) : VoiceReplyEvent
    data class Cancelled(override val roundId: Long = 0) : VoiceReplyEvent
}

/**
 * Режет потоковый ответ модели на блоки для TTS.
 *
 * Первое предложение отдаётся сразу (ассистент начинает говорить мгновенно),
 * а дальше предложения склеиваются в крупные связные блоки 300–450 символов
 * или целые абзацы: между фразами нет 1-секундных обрывов озвучки.
 *
 * Работает инкрементально: держит хвост из двух символов (``` не теряется на
 * границе чанков), вырезает блоки кода с короткой живой фразой вместо них.
 */
class VoiceSpeechStreamer(
    private val firstChunkMax: Int = 120,
    private val blockMin: Int = 300,
    private val blockMax: Int = 450
) {

    private val raw = StringBuilder()
    private val pending = StringBuilder()
    /** Накопленные предложения следующего крупного блока. */
    private val block = StringBuilder()
    private var inCode = false
    private var firstEmitted = false

    fun reset() {
        raw.clear()
        pending.clear()
        block.clear()
        inCode = false
        firstEmitted = false
    }

    fun append(text: String, emit: (String) -> Unit) {
        if (text.isEmpty()) return
        raw.append(text)
        process(final = false, emit = emit)
    }

    fun flush(emit: (String) -> Unit) {
        process(final = true, emit = emit)
        drain(emit, force = true)
        // Хвост без точки (обычный текст в конце ответа) тоже должен прозвучать.
        if (pending.isNotBlank()) {
            val rest = pending.toString()
            pending.clear()
            accept(rest, emit, paragraphEnd = true)
        }
        emitBlock(emit, force = true)
    }

    private fun process(final: Boolean, emit: (String) -> Unit) {
        // Держим только неполный ``` (1–2 обратные кавычки в конце), а не два
        // любых символа: иначе первый короткий предложение ждало бы хвоста.
        val trailingTicks = raw.takeLastWhile { it == '`' }.length
        val hold = if (trailingTicks >= 3) 0 else trailingTicks
        val limit = if (final) raw.length else (raw.length - hold).coerceAtLeast(0)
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
                    drain(emit, force = true)
                    emitBlock(emit, force = true)
                    inCode = true
                    i += 3
                } else {
                    pending.append(raw[i])
                    i++
                    drain(emit, force = false)
                }
            }
        }
        raw.delete(0, i)
    }

    /** Разбирает pending на предложения и раскладывает их по блокам. */
    private fun drain(emit: (String) -> Unit, force: Boolean) {
        while (true) {
            val boundary = sentenceBoundary(pending, final = force)
            if (boundary < 0) break
            val paragraphEnd = pending[boundary] == '\n' && pending.getOrNull(boundary + 1) == '\n'
            val sentence = pending.substring(0, boundary + 1)
            pending.delete(0, boundary + 1)
            accept(sentence, emit, paragraphEnd = paragraphEnd)
        }
        // Быстрый старт: пока ничего не сказано, длинная первая фраза режется
        // на ~120 символов, чтобы голос зазвучал без ожидания точки.
        if (!firstEmitted && pending.length >= firstChunkMax) {
            val cut = cutPoint(pending, firstChunkMax - 5, 40)
            val chunk = pending.substring(0, cut + 1)
            pending.delete(0, cut + 1)
            val clean = cleanForSpeech(chunk)
            if (clean.isNotBlank()) {
                emit(clean)
                firstEmitted = true
            }
        }
        // Страховка от бесконечного абзаца без точек: блок не длиннее blockMax.
        while (pending.length >= blockMax) {
            val cut = cutPoint(pending, blockMax - 20, 60)
            val chunk = pending.substring(0, cut + 1)
            pending.delete(0, cut + 1)
            accept(chunk, emit, paragraphEnd = false)
            if (block.length >= blockMin) emitBlock(emit, force = true)
        }
    }

    private fun accept(sentence: String, emit: (String) -> Unit, paragraphEnd: Boolean) {
        val clean = cleanForSpeech(sentence)
        if (clean.isBlank()) return
        if (!firstEmitted) {
            firstEmitted = true
            if (clean.length <= firstChunkMax) {
                // Короткое первое предложение звучит сразу: мгновенный старт ответа.
                emit(clean)
            } else {
                // Длинное первое предложение режем: голос стартует на ~120 символах,
                // остаток продолжает копиться в обычный блок.
                val cut = clean.lastIndexOf(' ', firstChunkMax).let { if (it > 40) it else firstChunkMax }
                emit(clean.substring(0, cut).trim())
                block.append(clean.substring(cut).trim())
            }
            return
        }
        if (block.isNotEmpty()) block.append(' ')
        block.append(clean)
        if (block.length >= blockMin || paragraphEnd) emitBlock(emit, force = true)
    }

    private fun emitBlock(emit: (String) -> Unit, force: Boolean) {
        if (block.isBlank()) {
            block.clear()
            return
        }
        if (!force && block.length < blockMin) return
        val text = block.toString().trim()
        block.clear()
        if (text.isNotBlank()) emit(text)
    }

    private fun cutPoint(text: CharSequence, preferred: Int, minimum: Int): Int {
        val index = text.lastIndexOfAny(charArrayOf(',', ';', ':', ' '), preferred)
        return if (index > minimum) index else preferred.coerceAtMost(text.lastIndex)
    }

    private fun sentenceBoundary(text: CharSequence, final: Boolean): Int {
        for (index in text.indices) {
            val ch = text[index]
            val next = text.getOrNull(index + 1)
            val endOfText = index == text.lastIndex
            if (endOfText && !final) return -1
            when {
                ch in ".!?…" && (next == null || next.isWhitespace()) -> return index
                ch == '\n' -> return index
            }
        }
        return -1
    }

    companion object {
        /**
         * Человеческий текст для TTS: убирает markdown-разметку, ссылки, пути и
         * эмодзи, но сохраняет полезное содержимое — списки, числа, имена и
         * названия вроде «C#», «#1», «2026», «Falke Code».
         */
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
            // Только парные маркеры выделения и похожие на теги куски:
            // одиночные # и _ (C#, #1, file_name) остаются.
            s = Regex("`([^`]*)`").replace(s, "$1")
            s = Regex("</?[a-zA-Z][a-zA-Z0-9-]*(\\s[^>]*)?>").replace(s, " ")
            s = s.replace(Regex("[*~^]+"), " ")
            s = Regex("[\\p{So}]+").replace(s, " ")
            s = s.replace("\u200D", " ").replace("\uFE0F", " ")
            // Нормальные паузы: тире и многоточия не должны склеивать слова.
            s = s.replace(Regex("\\s*[—–]\\s*"), " — ")
            s = s.replace(Regex("\\s+"), " ").trim()
            s = s.trimStart(',', '.', ';', ':', ' ')
            return s.take(600)
        }
    }
}
