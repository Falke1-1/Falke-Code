package com.example.subq_code

import com.example.subq_code.data.RequestProfile
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.ThinkingModeClassifier
import com.example.subq_code.data.ThinkingModePrompt
import com.example.subq_code.data.ToolScope
import com.example.subq_code.data.TurnPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Режимы ответа: Быстро оставляет только веб-инструменты и просит low reasoning_effort,
 * Глубокое мышление даёт полный набор и high, Авто классифицирует запрос.
 * Системный префикс планировщик не трогает по построению: режимная приписка
 * добавляется в конец промпта, поэтому префикс остаётся прежним для Prefix Cache.
 */
class ThinkingModeClassifierTest {

    @Test
    fun fastModeKeepsWebToolsAndUsesLowEffort() {
        val plan = TurnPlanner.plan(ThinkingMode.FAST, "```kotlin\nfun main() {}\n```", 2)
        assertEquals(RequestProfile.FAST, plan.profile)
        assertEquals("в Быстром режиме остаются web_search и fetch_url", ToolScope.LIGHT, plan.toolScope)
        assertTrue("веб-поиск должен быть доступен, иначе модель печатает сырой XML", plan.sendTools)
        assertEquals("low", plan.reasoningEffort)
    }

    @Test
    fun deepModeKeepsAllToolsAndUsesHighEffort() {
        val plan = TurnPlanner.plan(ThinkingMode.DEEP, "Привет")
        assertEquals(RequestProfile.DEEP, plan.profile)
        assertEquals(ToolScope.FULL, plan.toolScope)
        assertTrue(plan.sendTools)
        assertEquals("high", plan.reasoningEffort)
    }

    @Test
    fun autoKeepsSimpleDialogFast() {
        assertEquals(RequestProfile.FAST, ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Привет! Как дела?"))
        assertEquals(RequestProfile.FAST, ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Переведи: good morning"))
        assertEquals(RequestProfile.FAST, ThinkingModeClassifier.resolve(ThinkingMode.AUTO, ""))
    }

    @Test
    fun autoGoesDeepForCodeFilesAndProjects() {
        assertEquals(
            RequestProfile.DEEP,
            ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Исправь ошибку в MainActivity.kt")
        )
        assertEquals(
            RequestProfile.DEEP,
            ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Сделай git commit и push")
        )
        assertEquals(
            RequestProfile.DEEP,
            ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "```\nval x = 1\n```")
        )
    }

    @Test
    fun autoGoesDeepForAppLaunchFilesGitTermuxAndSystem() {
        listOf(
            "Открой приложение Телеграм",
            "Запусти калькулятор",
            "открой файл настроек",
            "Запусти javac в Termux",
            "покажи системные настройки",
            "сделай git status и коммит",
            "open camera app",
            "launch settings",
            "создай папку проекта и файл",
            "запусти Gradle test"
        ).forEach { text ->
            val plan = TurnPlanner.plan(ThinkingMode.AUTO, text)
            assertEquals("Request must be DEEP: $text", RequestProfile.DEEP, plan.profile)
            assertEquals("Full tools required: $text", ToolScope.FULL, plan.toolScope)
        }
        // Обычный диалог и поиск без запуска приложений остаются быстрыми.
        assertEquals(
            RequestProfile.FAST,
            ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Привет! Как дела?")
        )
    }

    @Test
    fun autoGoesDeepWhenFilesOrPhotosAreAttached() {
        assertEquals(RequestProfile.DEEP, ThinkingModeClassifier.resolve(ThinkingMode.AUTO, "Что тут?", 1))
        assertTrue(ThinkingModeClassifier.needsDeep("просто текст", 1))
    }

    @Test
    fun fastModeIgnoresTextClassification() {
        // Явный Быстро не переключается на Глубокое даже для кода.
        assertEquals(RequestProfile.FAST, ThinkingModeClassifier.resolve(ThinkingMode.FAST, "Gradle build error", 3))
    }

    @Test
    fun autoSearchRequestStaysFastWithWebTools() {
        val plan = TurnPlanner.plan(ThinkingMode.AUTO, "Поищи в инете DeepSeek V4")
        assertEquals(RequestProfile.FAST, plan.profile)
        assertEquals(ToolScope.LIGHT, plan.toolScope)
    }

    @Test
    fun lightPromptListsAvailableToolsAndForbidsRawTags() {
        val note = ThinkingModePrompt.instruction(ToolScope.LIGHT)
        assertTrue(note.contains("web_search"))
        assertTrue(note.contains("fetch_url"))
        assertTrue(note.contains("<web_search>"))
        assertTrue(note.contains("НИКОГДА"))
        assertFalse(note.contains("доступен полный набор"))
    }

    @Test
    fun finalAnswerPromptHasNoTools() {
        val note = ThinkingModePrompt.instruction(ToolScope.NONE)
        assertTrue(note.contains("недоступны"))
        assertFalse(ToolScope.NONE.sendsWebSearch)
    }

    @Test
    fun modeRoundTripsThroughStoredId() {
        ThinkingMode.entries.forEach { mode ->
            assertEquals(mode, ThinkingMode.fromId(mode.id))
        }
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromId(null))
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromId("unknown"))
    }
}
