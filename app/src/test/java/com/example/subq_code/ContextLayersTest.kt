package com.example.subq_code

import com.example.subq_code.ui.ContextLayerId
import com.example.subq_code.ui.ContextLayerInput
import com.example.subq_code.ui.ContextLayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextLayersTest {

    @Test
    fun estimatesFourCharsPerTokenAndFixedImageCost() {
        assertEquals(25, ContextLayers.estimateTokens(100))
        assertEquals(0, ContextLayers.estimateTokens(3))
        assertEquals(1200, ContextLayers.estimateTokens(0, images = 1))
        assertEquals(1225, ContextLayers.estimateTokens(100, images = 1))
        assertEquals(0, ContextLayers.estimateTokens(-10, images = -1))
    }

    @Test
    fun breakdownHasAllEightLayersInPopupOrder() {
        val breakdown = ContextLayers.breakdown(ContextLayerInput())
        assertEquals(
            listOf(
                ContextLayerId.MESSAGES,
                ContextLayerId.BUILTIN_TOOLS,
                ContextLayerId.AUTO_MEMORY,
                ContextLayerId.SYSTEM_PROMPT,
                ContextLayerId.SKILLS_MODES,
                ContextLayerId.STARTUP_CONTEXT,
                ContextLayerId.MCP_TOOLS,
                ContextLayerId.INSTRUCTION_FILES
            ),
            breakdown.layers.map { it.id }
        )
        assertEquals(8, breakdown.layers.size)
        assertEquals(0, breakdown.usedTokens)
    }

    @Test
    fun breakdownSumsEachSource() {
        val breakdown = ContextLayers.breakdown(
            ContextLayerInput(
                messagesChars = 4000,
                messageImages = 1,
                builtinToolsChars = 800,
                autoMemoryChars = 200,
                systemPromptChars = 1200,
                skillsModesChars = 400,
                startupContextChars = 100,
                mcpToolsChars = 300,
                instructionFilesChars = 160
            )
        )
        assertEquals(1000 + 1200, breakdown.tokensOf(ContextLayerId.MESSAGES))
        assertEquals(200, breakdown.tokensOf(ContextLayerId.BUILTIN_TOOLS))
        assertEquals(50, breakdown.tokensOf(ContextLayerId.AUTO_MEMORY))
        assertEquals(300, breakdown.tokensOf(ContextLayerId.SYSTEM_PROMPT))
        assertEquals(100, breakdown.tokensOf(ContextLayerId.SKILLS_MODES))
        assertEquals(25, breakdown.tokensOf(ContextLayerId.STARTUP_CONTEXT))
        assertEquals(75, breakdown.tokensOf(ContextLayerId.MCP_TOOLS))
        assertEquals(40, breakdown.tokensOf(ContextLayerId.INSTRUCTION_FILES))
        assertEquals(2990, breakdown.usedTokens)
    }

    @Test
    fun shareIsZeroWhenEmpty() {
        val breakdown = ContextLayers.breakdown(ContextLayerInput())
        assertEquals(0f, breakdown.shareOf(ContextLayerId.MESSAGES), 0.0001f)
    }

    @Test
    fun exactApiTokensRescaleLayersProportionally() {
        val breakdown = ContextLayers.breakdown(
            ContextLayerInput(messagesChars = 400, systemPromptChars = 400)
        )
        val scaled = ContextLayers.scaledTo(breakdown, exactTokens = 400)
        assertEquals(200, scaled.tokensOf(ContextLayerId.MESSAGES))
        assertEquals(200, scaled.tokensOf(ContextLayerId.SYSTEM_PROMPT))
        assertTrue(scaled.usedTokens >= 400)
    }

    @Test
    fun rescaleIsNoopForEmptyOrZero() {
        val breakdown = ContextLayers.breakdown(ContextLayerInput(messagesChars = 40))
        assertEquals(breakdown, ContextLayers.scaledTo(breakdown, 0))
        val empty = ContextLayers.breakdown(ContextLayerInput())
        assertEquals(empty, ContextLayers.scaledTo(empty, 100))
    }
}
