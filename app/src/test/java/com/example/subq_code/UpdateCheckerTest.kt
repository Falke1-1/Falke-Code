package com.example.subq_code

import com.example.subq_code.data.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверки логики автообновления: сравнение версий и адрес GitHub Releases. */
class UpdateCheckerTest {

    @Test
    fun normalizeVersionStripsPrefix() {
        assertEquals("4.4", UpdateChecker.normalizeVersion("v4.4"))
        assertEquals("4.4", UpdateChecker.normalizeVersion(" V4.4 "))
        assertEquals("4.3", UpdateChecker.normalizeVersion("v4.3"))
        assertEquals("3.8.6", UpdateChecker.normalizeVersion("3.8.6"))
    }

    @Test
    fun isNewerComparesNumericParts() {
        assertTrue(UpdateChecker.isNewer("4.4", "4.3"))
        assertTrue(UpdateChecker.isNewer("4.10", "4.9"))
        assertTrue(UpdateChecker.isNewer("v5.0", "4.99"))
        assertTrue(UpdateChecker.isNewer("4.3.1", "4.3"))
        assertFalse(UpdateChecker.isNewer("4.3", "4.3"))
        assertFalse(UpdateChecker.isNewer("4.2", "4.3"))
        assertFalse(UpdateChecker.isNewer("v4.3", "v4.3"))
        assertFalse(UpdateChecker.isNewer("4.4-beta", "4.4"))
    }

    @Test
    fun releasesApiPointsToOfficialFalkeCodeRepository() {
        assertEquals(
            "https://api.github.com/repos/Falke1-1/Falke-Code/releases/latest",
            UpdateChecker.RELEASES_API
        )
        assertFalse(UpdateChecker.RELEASES_API.contains("SubQ-Code"))
    }
}
