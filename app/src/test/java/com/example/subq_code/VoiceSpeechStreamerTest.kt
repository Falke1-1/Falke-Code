package com.example.subq_code

import com.example.subq_code.data.VoiceSpeechStreamer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSpeechStreamerTest {

    private fun collect(chunks: List<String>): List<String> {
        val streamer = VoiceSpeechStreamer()
        val spoken = mutableListOf<String>()
        chunks.forEach { streamer.append(it) { sentence -> spoken += sentence } }
        streamer.flush { sentence -> spoken += sentence }
        return spoken
    }

    @Test
    fun speaksFirstSentenceBeforeTheRestArrives() {
        val streamer = VoiceSpeechStreamer()
        val spoken = mutableListOf<String>()
        streamer.append("Первое предложение готово. Второе ещё пиш") { spoken += it }
        assertTrue(spoken.any { it.contains("Первое предложение") })
        assertFalse(spoken.any { it.contains("Второе") })
        streamer.append("ется.") { spoken += it }
        streamer.flush { spoken += it }
        assertTrue(spoken.any { it.contains("Второе ещё пиш") })
    }

    @Test
    fun codeBlocksBecomeAShortHumanPhrase() {
        val spoken = collect(
            listOf(
                "Сейчас поправлю парсер. ```kotlin\nval x = 1\n``` ",
                "Готово, проверь результат."
            )
        )
        val text = spoken.joinToString(" ").lowercase()
        assertTrue(text.contains("код уже вывел в чат"))
        assertFalse(text.contains("val x"))
        assertTrue(text.contains("готово"))
    }

    @Test
    fun markdownIsCleanedForSpeech() {
        val clean = VoiceSpeechStreamer.cleanForSpeech(
            "**Важно:** `fun main()` → см. https://example.com/a и /data/app/file.kt\n- пункт один"
        )
        assertFalse(clean.contains("**"))
        assertFalse(clean.contains("https://"))
        assertFalse(clean.contains("/data/app"))
        assertTrue(clean.contains("Важно"))
    }

    @Test
    fun newlineAndLongFragmentsFlushEarly() {
        val streamer = VoiceSpeechStreamer()
        val spoken = mutableListOf<String>()
        streamer.append("Первая строка списка\nвторая строка ещё пиш") { spoken += it }
        assertTrue(spoken.any { it.contains("Первая строка") })
        assertFalse(spoken.any { it.contains("вторая") })

        val long = VoiceSpeechStreamer()
        val longSpoken = mutableListOf<String>()
        long.append("слово ".repeat(40)) { longSpoken += it }
        assertTrue("длинный фрагмент должен озвучиться без точки", longSpoken.isNotEmpty())
        assertTrue(longSpoken.first().length <= 160)
    }

    @Test
    fun splitFenceAcrossChunksIsStillDetected() {
        val spoken = collect(listOf("Текст до кода. ``", "`python\nprint(1)\n``", "` После кода."))
        val text = spoken.joinToString(" ")
        assertTrue(text.contains("Текст до кода"))
        assertTrue(text.contains("Код уже вывел"))
        assertTrue(text.contains("После кода"))
        assertFalse(text.contains("print"))
    }
}
