package com.example.subq_code

import com.example.subq_code.data.BargeInGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BargeInGateTest {

    /** Кормит кадры по 20 мс начиная с [fromMs]; возвращает момент срабатывания или null. */
    private fun run(
        gate: BargeInGate,
        micDb: Double,
        ttsDb: Double,
        noiseFloorDb: Double,
        fromMs: Long = 0,
        frames: Int = 100
    ): Long? {
        var elapsed = fromMs
        repeat(frames) {
            elapsed += gate.frameMs
            if (gate.onFrame(micDb, ttsDb, noiseFloorDb, elapsed)) return elapsed
        }
        return null
    }

    @Test
    fun gracePeriodIgnoresEvenLoudSpeech() {
        val gate = BargeInGate()
        assertNull(run(gate, micDb = -5.0, ttsDb = -40.0, noiseFloorDb = -55.0, frames = 24)) // до 500 мс
    }

    @Test
    fun echoAtTtsLevelDoesNotTrigger() {
        val gate = BargeInGate()
        // Эхо динамика на 5 дБ громче самого TTS, но это не в 2.5–3 раза.
        assertNull(run(gate, micDb = -20.0, ttsDb = -25.0, noiseFloorDb = -55.0, frames = 200))
    }

    @Test
    fun realVoiceTriggersAfterTwoHundredMilliseconds() {
        val gate = BargeInGate()
        val at = run(gate, micDb = -10.0, ttsDb = -25.0, noiseFloorDb = -55.0)
        assertTrue("речь должна перебивать", at != null)
        // Окно grace 500 мс + не меньше 200 мс устойчивой речи (10 кадров по 20 мс).
        assertTrue("не раньше 200 мс речи, было $at", (at ?: 0) in 680L..720L)
    }

    @Test
    fun shortBlipIsNotEnough() {
        val gate = BargeInGate()
        var elapsed = 0L
        repeat(25) { // grace
            elapsed += 20
            gate.onFrame(-60.0, -60.0, -55.0, elapsed)
        }
        repeat(5) { // 100 мс громкого блипа
            elapsed += 20
            assertFalse(gate.onFrame(-10.0, -60.0, -55.0, elapsed))
        }
    }

    @Test
    fun withoutAecThresholdIsStricterAndLonger() {
        val normal = BargeInGate.forDevice(aecAvailable = true)
        val strict = BargeInGate.forDevice(aecAvailable = false)
        assertTrue(strict.ratioDb > normal.ratioDb)
        assertTrue(strict.requiredMs > normal.requiredMs)

        // Одинаково громкая речь: обычный режим срабатывает раньше строгого.
        val normalAt = run(normal, micDb = -30.0, ttsDb = -60.0, noiseFloorDb = -55.0)
        val strictAt = run(strict, micDb = -30.0, ttsDb = -60.0, noiseFloorDb = -55.0)
        assertTrue(normalAt != null && strictAt != null)
        assertTrue("строгий режим позже: $strictAt vs $normalAt", strictAt!! > normalAt!!)
    }

    @Test
    fun quietSignalBelowHardMinimumNeverTriggers() {
        val gate = BargeInGate()
        assertNull(run(gate, micDb = -45.0, ttsDb = -60.0, noiseFloorDb = -55.0, frames = 200))
    }

    @Test
    fun gateResetsSustainedCounter() {
        val gate = BargeInGate()
        var elapsed = 500L
        repeat(8) {
            elapsed += 20
            gate.onFrame(-10.0, -60.0, -55.0, elapsed) // 160 мс речи
        }
        repeat(6) {
            elapsed += 20
            gate.onFrame(-60.0, -60.0, -55.0, elapsed) // 120 мс тишины гасят накопленное
        }
        var triggered = false
        repeat(8) {
            elapsed += 20
            triggered = triggered || gate.onFrame(-10.0, -60.0, -55.0, elapsed)
        }
        assertFalse("после паузы нужно снова 200 мс подряд", triggered)
        assertEquals(9.0, BargeInGate().ratioDb, 0.0001)
    }
}
