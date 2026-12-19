package com.example.subq_code

import com.example.subq_code.ui.LoopGuardDecision
import com.example.subq_code.ui.LoopGuardReason
import com.example.subq_code.ui.ToolLoopGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolLoopGuardTest {

    private val url = "https://example.invalid/task"

    @Test
    fun blocksAfterTwoConsecutiveFailures() {
        val guard = ToolLoopGuard()
        assertFalse(guard.record("fetch_url", "{\"url\":\"$url\"}", "Ошибка: HTTP 404"))
        assertFalse(guard.isBlocked("fetch_url", "{\"url\":\"$url\"}"))
        assertTrue(guard.record("fetch_url", "{\"url\":\"$url\"}", "ОШИБКА: нет соединения"))
        assertTrue(guard.isBlocked("fetch_url", "{\"url\":\"$url\"}"))
        assertEquals(2, guard.failureCount("fetch_url", "{\"url\":\"$url\"}"))
    }

    @Test
    fun argumentOrderAndWhitespaceAreNormalized() {
        val guard = ToolLoopGuard()
        guard.record("read_file", "{\"path\":\"a.txt\",\"limit\":10}", "Ошибка: нет файла")
        guard.record("read_file", "{ \"limit\" : 10, \"path\" : \"a.txt\" }", "Ошибка: нет файла")
        assertEquals(
            ToolLoopGuard.normalizeArguments("{\"path\":\"a.txt\",\"limit\":10}"),
            ToolLoopGuard.normalizeArguments("{ \"limit\" : 10, \"path\" : \"a.txt\" }")
        )
        assertTrue(guard.isBlocked("read_file", "{\"limit\":10,\"path\":\"a.txt\"}"))
    }

    @Test
    fun differentArgumentsAreTrackedSeparately() {
        val guard = ToolLoopGuard()
        guard.record("fetch_url", "{\"url\":\"https://a.invalid\"}", "Ошибка")
        guard.record("fetch_url", "{\"url\":\"https://a.invalid\"}", "Ошибка")
        assertTrue(guard.isBlocked("fetch_url", "{\"url\":\"https://a.invalid\"}"))
        assertFalse(guard.isBlocked("fetch_url", "{\"url\":\"https://b.invalid\"}"))
    }

    @Test
    fun successResetsTheFailureStreak() {
        val guard = ToolLoopGuard()
        guard.record("fetch_url", "{\"url\":\"$url\"}", "Ошибка: таймаут")
        guard.record("fetch_url", "{\"url\":\"$url\"}", "Страница прочитана")
        assertFalse(guard.isBlocked("fetch_url", "{\"url\":\"$url\"}"))
        guard.record("fetch_url", "{\"url\":\"$url\"}", "Ошибка: таймаут")
        assertFalse(guard.isBlocked("fetch_url", "{\"url\":\"$url\"}"))
    }

    @Test
    fun nonErrorResultDoesNotCountAsFailure() {
        val guard = ToolLoopGuard()
        guard.record("list_files", "{}", "Файлов: 3")
        guard.record("list_files", "{}", "Файлов: 3")
        assertFalse(guard.isBlocked("list_files", "{}"))
    }

    @Test
    fun blockedMessageExplainsHowToProceed() {
        assertTrue(ToolLoopGuard.BLOCKED_MESSAGE.startsWith("ОШИБКА: Повторный вызов заблокирован"))
        assertTrue(ToolLoopGuard.BLOCKED_MESSAGE.contains("внешняя ссылка не открылась"))
    }

    @Test
    fun windowPausesAfterThreeIdenticalCalls() {
        val guard = ToolLoopGuard()
        val args = "{\"url\":\"https://a.invalid\"}"
        assertEquals(LoopGuardDecision.Continue, guard.observe("fetch_url", args, "ok"))
        assertEquals(LoopGuardDecision.Continue, guard.observe("fetch_url", args, "ok"))
        val decision = guard.observe("fetch_url", args, "ok")
        assertTrue(decision is LoopGuardDecision.Pause)
        assertEquals(LoopGuardReason.REPEATED_ARGS, (decision as LoopGuardDecision.Pause).reason)
    }

    @Test
    fun identicalArgumentsInDifferentOrderStillPause() {
        val guard = ToolLoopGuard()
        guard.observe("read_file", "{\"path\":\"a.txt\",\"limit\":10}", "ok")
        guard.observe("read_file", "{\"limit\":10,\"path\":\"a.txt\"}", "ok")
        val decision = guard.observe("read_file", "{ \"limit\" : 10, \"path\" : \"a.txt\" }", "ok")
        assertTrue(decision is LoopGuardDecision.Pause)
    }

    @Test
    fun differentArgumentsDoNotPause() {
        val guard = ToolLoopGuard()
        guard.observe("read_file", "{\"path\":\"a.txt\"}", "ok")
        guard.observe("read_file", "{\"path\":\"b.txt\"}", "ok")
        assertEquals(LoopGuardDecision.Continue, guard.observe("read_file", "{\"path\":\"c.txt\"}", "ok"))
    }

    @Test
    fun sameErrorThreeTimesPausesEvenWithDifferentArgs() {
        val guard = ToolLoopGuard()
        guard.observe("fetch_url", "{\"url\":\"https://a.invalid\"}", "Ошибка: нет соединения")
        guard.observe("fetch_url", "{\"url\":\"https://b.invalid\"}", "ОШИБКА: нет соединения")
        val decision = guard.observe("fetch_url", "{\"url\":\"https://c.invalid\"}", "Ошибка: нет соединения")
        assertTrue(decision is LoopGuardDecision.Pause)
        assertEquals(LoopGuardReason.REPEATED_ERROR, (decision as LoopGuardDecision.Pause).reason)
        assertTrue(decision.errorText.contains("нет соединения"))
    }

    @Test
    fun differentErrorsDoNotPause() {
        val guard = ToolLoopGuard()
        guard.observe("fetch_url", "{\"url\":\"a\"}", "Ошибка: 404")
        guard.observe("fetch_url", "{\"url\":\"b\"}", "Ошибка: 500")
        assertEquals(LoopGuardDecision.Continue, guard.observe("fetch_url", "{\"url\":\"c\"}", "Ошибка: таймаут"))
    }

    @Test
    fun windowKeepsOnlyLastFiveCalls() {
        val guard = ToolLoopGuard()
        repeat(8) { index -> guard.observe("tool", "{\"i\":$index}", "ok") }
        assertEquals(ToolLoopGuard.WINDOW_SIZE, guard.window().size)
    }

    @Test
    fun resetClearsTheWindow() {
        val guard = ToolLoopGuard()
        guard.observe("tool", "{}", "ok")
        guard.reset()
        assertTrue(guard.window().isEmpty())
    }

    @Test
    fun sha256IsStableAndDistinct() {
        assertEquals(ToolLoopGuard.sha256("abc"), ToolLoopGuard.sha256("abc"))
        assertNotEquals(ToolLoopGuard.sha256("abc"), ToolLoopGuard.sha256("abd"))
        assertEquals(64, ToolLoopGuard.sha256("abc").length)
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ToolLoopGuard.sha256("abc")
        )
    }
}
