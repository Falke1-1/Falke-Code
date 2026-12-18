package com.example.subq_code

import com.example.subq_code.data.RequestProfile
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.data.ThinkingModeClassifier
import com.example.subq_code.data.TurnPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Режимы ответа: Быстро убирает схемы инструментов и просит low reasoning_effort,
 * Глубокое мышление оставляет полный набор и high, Авто классифицирует запрос.
 * Системный префикс планировщик не трогает по построению (TurnPlan хранит только
 * профиль, флаг инструментов и глубину), поэтому он остаётся прежним для Prefix Cache.
 */
class ThinkingModeClassifierTest {

    @Test
    fun fastModeDropsToolsAndUsesLowEffort() {
        val plan = TurnPlanner.plan(ThinkingMode.FAST, "```kotlin\nfun main() {}\n```", 2)
        assertEquals(RequestProfile.FAST, plan.profile)
        assertFalse("в Быстром режиме схемы инструментов не отправляются", plan.sendTools)
        assertEquals("low", plan.reasoningEffort)
    }

    @Test
    fun deepModeKeepsToolsAndUsesHighEffort() {
        val plan = TurnPlanner.plan(ThinkingMode.DEEP, "Привет")
        assertEquals(RequestProfile.DEEP, plan.profile)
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
    fun modeRoundTripsThroughStoredId() {
        ThinkingMode.entries.forEach { mode ->
            assertEquals(mode, ThinkingMode.fromId(mode.id))
        }
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromId(null))
        assertEquals(ThinkingMode.AUTO, ThinkingMode.fromId("unknown"))
    }
}
