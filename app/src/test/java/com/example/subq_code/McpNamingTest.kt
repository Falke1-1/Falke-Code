package com.example.subq_code

import com.example.subq_code.mcp.McpNaming
import com.example.subq_code.mcp.McpSecrets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class McpNamingTest {

    @Test
    fun namespaceUsesDoubleUnderscores() {
        assertEquals("mcp__github__search_repos", McpNaming.toolName("github", "search_repos"))
    }

    @Test
    fun invalidCharactersAreReplaced() {
        assertEquals("mcp__my_server__get_weather", McpNaming.toolName("my server", "get/weather"))
        assertEquals("mcp__a-b_c__tool_1", McpNaming.toolName("a-b.c", "tool 1"))
    }

    @Test
    fun emptySegmentsFallBackToServer() {
        assertEquals("mcp__server__tool", McpNaming.toolName("...", "tool"))
    }

    @Test
    fun nameNeverExceedsSixtyFourChars() {
        val name = McpNaming.toolName("s".repeat(80), "t".repeat(80))
        assertTrue(name.length <= McpNaming.MAX_TOOL_NAME)
        assertTrue(name.startsWith("mcp__"))
        assertTrue(name.contains("__"))
    }

    @Test
    fun toolNameIsPreservedWhenItFits() {
        val server = "server"
        val tool = "x".repeat(20)
        assertEquals("mcp__${server}__$tool", McpNaming.toolName(server, tool))
    }

    @Test
    fun sortingIsDeterministicAndCaseInsensitive() {
        assertEquals(
            listOf("mcp__a__1", "mcp__B__2", "mcp__c__3"),
            McpNaming.sorted(listOf("mcp__c__3", "mcp__a__1", "mcp__B__2"))
        )
    }

    @Test
    fun permissionPolicyConfirmsUnknownOrMutatingTools() {
        assertTrue(McpNaming.requiresConfirmation(isKnown = false, isMutating = false))
        assertTrue(McpNaming.requiresConfirmation(isKnown = true, isMutating = true))
        assertFalse(McpNaming.requiresConfirmation(isKnown = true, isMutating = false))
    }

    @Test
    fun timeoutIsHardThirtySeconds() {
        assertEquals(30_000L, McpNaming.TIMEOUT_MS)
    }

    @Test
    fun secretKeyIsPerServerName() {
        assertEquals("mcp_token_github", McpNaming.secretKey(" GitHub "))
        assertNotEquals(McpNaming.secretKey("github"), McpNaming.secretKey("gitlab"))
    }

    private fun key(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun secretsRoundTripThroughAesGcm() {
        val key = key()
        val token = "ghp_secret_token_value"
        val encrypted = McpSecrets.encrypt(token, key)
        assertNotEquals(token, encrypted)
        assertFalse(encrypted.contains(token))
        assertEquals(token, McpSecrets.decrypt(encrypted, key))
    }

    @Test
    fun encryptionUsesFreshIvEachTime() {
        val key = key()
        assertNotEquals(McpSecrets.encrypt("same", key), McpSecrets.encrypt("same", key))
    }

    @Test
    fun decryptFailsClosedWithWrongKeyOrGarbage() {
        val encrypted = McpSecrets.encrypt("token", key())
        assertNull(McpSecrets.decrypt(encrypted, key()))
        assertNull(McpSecrets.decrypt("not-hex", key()))
        assertNull(McpSecrets.decrypt("00", key()))
    }
}
