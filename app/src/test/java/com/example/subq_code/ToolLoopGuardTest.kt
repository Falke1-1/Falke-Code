package com.example.subq_code

import com.example.subq_code.ui.ToolLoopGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
