package com.example.subq_code

import com.example.subq_code.data.AdaptiveReasoningRouter
import com.example.subq_code.data.QueryComplexity
import com.example.subq_code.data.RequestProfile
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.ThinkingModePrompt
import com.example.subq_code.data.ToolScope
import com.example.subq_code.data.TurnPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v4.3: адаптивный роутер сложности запроса перед вызовом LLM.
 * Простой вопрос → reasoning_effort = none, средняя задача → medium,
 * крупная задача → high с тезисным планом без повторов и воды.
 */
class AdaptiveReasoningTest {

    @Test
    fun simpleChatDisablesHeavyThinking() {
        listOf(
            "Привет! Как дела?",
            "Что такое корутина?",
            "Переведи: good morning",
            "Спасибо"
        ).forEach { text ->
            assertEquals("SIMPLE: $text", QueryComplexity.SIMPLE, AdaptiveReasoningRouter.classify(text))
            val plan = TurnPlanner.plan(ThinkingMode.AUTO, text)
            assertEquals("none", plan.reasoningEffort)
            assertEquals(RequestProfile.FAST, plan.profile)
            assertEquals(ToolScope.LIGHT, plan.toolScope)
        }
    }

    @Test
    fun mediumTaskUsesModerateReasoningAndAntiWaterPrompt() {
        listOf(
            "Исправь ошибку в MainActivity.kt",
            "Разбери код функции calculate",
            "Добавь тест на парсер",
            "Напиши функцию reverse"
        ).forEach { text ->
            assertEquals("MEDIUM: $text", QueryComplexity.MEDIUM, AdaptiveReasoningRouter.classify(text))
            val plan = TurnPlanner.plan(ThinkingMode.AUTO, text)
            assertEquals("medium", plan.reasoningEffort)
            assertEquals(RequestProfile.DEEP, plan.profile)
            assertEquals(ToolScope.FULL, plan.toolScope)
        }
        val note = ThinkingModePrompt.instruction(
            ToolScope.FULL,
            QueryComplexity.MEDIUM
        )
        assertTrue(note.contains("самоповторы"))
        assertTrue(note.contains("вода"))
    }

    @Test
    fun heavyTaskUsesDeepStructuredPlanning() {
        listOf(
            "Собери приложение для заметок",
            "Сделай сайт портфолио",
            "Создай проект на Kotlin",
            "Разработай полноценный сервис"
        ).forEach { text ->
            assertEquals("HEAVY: $text", QueryComplexity.HEAVY, AdaptiveReasoningRouter.classify(text))
            val plan = TurnPlanner.plan(ThinkingMode.AUTO, text)
            assertEquals("high", plan.reasoningEffort)
            assertEquals(RequestProfile.DEEP, plan.profile)
            assertEquals(ToolScope.FULL, plan.toolScope)
            assertTrue(AdaptiveReasoningRouter.isBigTask(text))
        }
        val note = ThinkingModePrompt.instruction(ToolScope.FULL, QueryComplexity.HEAVY)
        assertTrue(note.contains("тезисно"))
        assertTrue(note.contains("цикличных повторов"))
        assertTrue(note.contains("без воды"))
    }

    @Test
    fun explicitModesKeepContract() {
        assertEquals("low", TurnPlanner.plan(ThinkingMode.FAST, "Собери приложение").reasoningEffort)
        assertEquals("high", TurnPlanner.plan(ThinkingMode.DEEP, "Привет").reasoningEffort)
    }

    @Test
    fun attachmentRaisesSimpleRequestToMedium() {
        assertEquals(QueryComplexity.MEDIUM, AdaptiveReasoningRouter.classify("Что тут?", attachmentCount = 1))
        assertEquals(QueryComplexity.SIMPLE, AdaptiveReasoningRouter.classify("", attachmentCount = 0))
    }
}
