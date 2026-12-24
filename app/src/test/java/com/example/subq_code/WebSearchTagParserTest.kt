package com.example.subq_code

import com.example.subq_code.data.WebSearchTagParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Сырой XML вызова поиска от нестандартных моделей: запрос извлекается для
 * настоящего вызова web_search, а теги не попадают в текст ответа.
 */
class WebSearchTagParserTest {

    @Test
    fun plainTextIsUntouched() {
        val parsed = WebSearchTagParser.parse("Привет! Вот результат поиска.")
        assertEquals("Привет! Вот результат поиска.", parsed.text)
        assertTrue(parsed.queries.isEmpty())
    }

    @Test
    fun extractsQueryFromLineForm() {
        val parsed = WebSearchTagParser.parse(
            "<web_search>\nquery: DeepSeek V4.1 Flash\n</web_search>"
        )
        assertEquals("", parsed.text.trim())
        assertEquals(listOf("DeepSeek V4.1 Flash"), parsed.queries)
    }

    @Test
    fun extractsQueryFromNestedTagForm() {
        val parsed = WebSearchTagParser.parse(
            "Сейчас посмотрю.\n<web_search><query>DeepSeek V4 Huawei Ascend chips Nvidia</query></web_search>\nГотово."
        )
        assertEquals("Сейчас посмотрю.\n\nГотово.", parsed.text)
        assertEquals(listOf("DeepSeek V4 Huawei Ascend chips Nvidia"), parsed.queries)
    }

    @Test
    fun handlesMalformedOpeningTagSeenInRealChat() {
        val parsed = WebSearchTagParser.parse(
            "<web_search\">\n<query>\"DeepSeek V4.1 Flash 1214\"</query>\n</web_search>"
        )
        assertEquals(listOf("\"DeepSeek V4.1 Flash 1214\""), parsed.queries)
        assertFalse(parsed.text.contains("web_search", ignoreCase = true))
    }

    @Test
    fun severalBlocksAreDeduplicated() {
        val parsed = WebSearchTagParser.parse(
            "<web_search>query: DeepSeek</web_search>" +
                "<web_search>query: deepseek</web_search>" +
                "<web_search>query: Nvidia</web_search>"
        )
        assertEquals(listOf("DeepSeek", "Nvidia"), parsed.queries)
    }

    @Test
    fun unclosedTrailingBlockStillYieldsQuery() {
        val parsed = WebSearchTagParser.parse("Ищу.\n<web_search>\nquery: Poco M5")
        assertEquals("Ищу.\n", parsed.text)
        assertEquals(listOf("Poco M5"), parsed.queries)
    }

    @Test
    fun displayHidesPartialTagWhileStreaming() {
        assertEquals("Смотри ", WebSearchTagParser.stripForDisplay("Смотри <web_se"))
        assertEquals("Смотри ", WebSearchTagParser.stripForDisplay("Смотри <web_search>query: X"))
        assertEquals(
            "Смотри ",
            WebSearchTagParser.stripForDisplay("Смотри <web_search>query: X</web_search>")
        )
        assertEquals("Смотри <b>код</b>", WebSearchTagParser.stripForDisplay("Смотри <b>код</b>"))
    }

    @Test
    fun stripOnlyRemovesToolCallWrappers() {
        val cleaned = WebSearchTagParser.stripOnly("Текст <tool_call>{}</tool_call> дальше")
        assertFalse(cleaned.contains("tool_call"))
        assertTrue(cleaned.contains("Текст"))
        assertTrue(cleaned.contains("дальше"))
    }

    @Test
    fun plainStreamingTextFastPathIsIdentical() {
        val raw = "Обычный длинный ответ модели без XML-тегов и угловых скобок " + "x".repeat(2000)
        assertEquals(raw, WebSearchTagParser.stripForDisplay(raw))
        val parsed = WebSearchTagParser.parse(raw)
        assertEquals(raw, parsed.text)
        assertTrue(parsed.queries.isEmpty())
    }
}
