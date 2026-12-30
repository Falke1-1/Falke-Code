package com.example.subq_code

import com.example.subq_code.data.CurrentDateContext
import com.example.subq_code.data.SubagentPrompts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Проверки обязательной сверки актуальной даты и года для агента, субагентов и веб-поиска. */
class CurrentDateContextTest {

    private val gmt: TimeZone = TimeZone.getTimeZone("GMT")

    @After
    fun tearDown() {
        CurrentDateContext.reset()
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(gmt).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis

    @Test
    fun parseHttpDateReadsRfc1123Header() {
        val parsed = CurrentDateContext.parseHttpDate("Wed, 30 Dec 2026 14:50:27 GMT")
        assertNotNull(parsed)
        val cal = Calendar.getInstance(gmt).apply { timeInMillis = parsed!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(30, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, cal.get(Calendar.MINUTE))
        assertEquals(null, CurrentDateContext.parseHttpDate("not a date"))
        assertEquals(null, CurrentDateContext.parseHttpDate(null))
    }

    @Test
    fun systemDateBuildsIsoHumanAndYear() {
        val stamp = CurrentDateContext.current(epoch(2026, Calendar.DECEMBER, 30), gmt)
        assertEquals("2026-12-30", stamp.iso)
        assertEquals("30 декабря 2026 года", stamp.human)
        assertEquals(2026, stamp.year)
        assertEquals(CurrentDateContext.SOURCE_SYSTEM, stamp.source)
    }

    @Test
    fun httpDateOverridesSkewedSystemClock() {
        CurrentDateContext.reset()
        val skewedNow = epoch(2027, Calendar.JANUARY, 5)
        val stamp = CurrentDateContext.observeHttpDate(
            "Wed, 30 Dec 2026 14:50:27 GMT",
            nowMs = skewedNow,
            timeZone = gmt
        )
        assertEquals(2026, stamp.year)
        assertEquals(CurrentDateContext.SOURCE_HTTP, stamp.source)
        assertTrue(CurrentDateContext.isNetworkVerified())
        assertEquals(2026, CurrentDateContext.current(skewedNow, gmt).year)
    }

    @Test
    fun accurateSystemClockIsKept() {
        CurrentDateContext.reset()
        val now = epoch(2026, Calendar.DECEMBER, 30, 14, 49)
        val stamp = CurrentDateContext.observeHttpDate(
            "Wed, 30 Dec 2026 14:50:27 GMT",
            nowMs = now,
            timeZone = gmt
        )
        assertEquals(CurrentDateContext.SOURCE_SYSTEM, stamp.source)
        assertEquals("2026-12-30", stamp.iso)
    }

    @Test
    fun applyToQueryAddsYearToFreshnessQueries() {
        val stamp = CurrentDateContext.current(epoch(2026, Calendar.DECEMBER, 30), gmt)
        assertEquals(
            "последняя версия Android SDK 2026",
            CurrentDateContext.applyToQuery("последняя версия Android SDK", stamp)
        )
        assertEquals(
            "latest OpenAI model 2026",
            CurrentDateContext.applyToQuery("latest OpenAI model", stamp)
        )
        assertEquals(
            "документация Kotlin latest 2026",
            CurrentDateContext.applyToQuery("документация Kotlin latest", stamp)
        )
        assertEquals(
            "новости SubQ модели 2026",
            CurrentDateContext.applyToQuery("новости SubQ модели", stamp)
        )
    }

    @Test
    fun applyToQueryReplacesStaleYearOnFreshnessQueries() {
        val stamp = CurrentDateContext.current(epoch(2026, Calendar.DECEMBER, 30), gmt)
        assertEquals(
            "новости Kotlin 2026",
            CurrentDateContext.applyToQuery("новости Kotlin 2023", stamp)
        )
        assertEquals(
            "SDK 2026 latest",
            CurrentDateContext.applyToQuery("SDK 2024 latest", stamp)
        )
        // Год уже актуальный — не дублируется.
        assertEquals(
            "версия SDK 2026",
            CurrentDateContext.applyToQuery("версия SDK 2026", stamp)
        )
    }

    @Test
    fun applyToQueryLeavesOrdinaryQueriesUntouched() {
        val stamp = CurrentDateContext.current(epoch(2026, Calendar.DECEMBER, 30), gmt)
        val query = "как приготовить борщ"
        assertFalse(CurrentDateContext.isFreshnessQuery(query))
        assertEquals(query, CurrentDateContext.applyToQuery(query, stamp))
        assertEquals("столица Франции", CurrentDateContext.applyToQuery("столица Франции", stamp))
    }

    @Test
    fun promptBlockContainsDateYearAndHardRule() {
        val stamp = CurrentDateContext.current(epoch(2026, Calendar.DECEMBER, 30), gmt)
        val block = CurrentDateContext.promptBlock(stamp)
        assertTrue(block.contains("30 декабря 2026 года"))
        assertTrue(block.contains("2026-12-30"))
        assertTrue(block.contains("текущий год 2026"))
        assertTrue(block.contains("web_search"))
        assertTrue(block.contains("HTTP-заголовку Date"))
        assertTrue(block.contains("SDK"))
        assertTrue(block.contains("моделей"))
    }

    @Test
    fun allSubagentPromptsGetDateContextAndWebAppRule() {
        val prompts = listOf(
            SubagentPrompts.EXPLORE_PROMPT,
            SubagentPrompts.CODER_PROMPT,
            SubagentPrompts.REVIEWER_PROMPT,
            SubagentPrompts.REVIEWER_FIX_PROMPT
        )
        val year = CurrentDateContext.current().year.toString()
        prompts.forEach { prompt ->
            val withDate = SubagentPrompts.withCurrentDateContext(prompt)
            assertTrue("Дата не добавлена в промпт", withDate.contains("АКТУАЛЬНАЯ ДАТА И ГОД"))
            assertTrue("Нет текущего года $year", withDate.contains("текущий год $year"))
            assertTrue("Нет правила структуры веб-приложения", withDate.contains("index.html"))
            assertTrue(withDate.contains("server.py"))
        }
    }
}
