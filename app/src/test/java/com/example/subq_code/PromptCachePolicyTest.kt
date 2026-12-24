package com.example.subq_code

import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.data.PromptCachePolicy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptCachePolicyTest {

    private fun messages(vararg roles: String): JSONArray = JSONArray().apply {
        roles.forEachIndexed { index, role ->
            put(
                JSONObject().apply {
                    put("role", role)
                    put("content", "message $index ($role)")
                }
            )
        }
    }

    private fun tools(count: Int): JSONArray = JSONArray().apply {
        for (i in 0 until count) {
            put(
                JSONObject().apply {
                    put("type", "function")
                    put(
                        "function",
                        JSONObject().apply {
                            put("name", "tool_$i")
                            put("description", "description $i")
                        }
                    )
                }
            )
        }
    }

    @Test
    fun breakpointsLandOnSystemLastToolAndLastTwoMessages() {
        val inputMessages = messages("system", "user", "assistant", "tool", "user")
        val inputTools = tools(3)
        val result = PromptCachePolicy.decorateRequest(inputMessages, inputTools)

        assertEquals(4, result.breakpoints)
        // 1. system block
        val system = result.messages.getJSONObject(0)
        assertEquals(
            "ephemeral",
            system.getJSONArray("content").getJSONObject(0)
                .getJSONObject("cache_control").getString("type")
        )
        // 2. last tool only
        val resultTools = result.tools!!
        assertFalse(resultTools.getJSONObject(0).has("cache_control"))
        assertFalse(resultTools.getJSONObject(1).has("cache_control"))
        assertEquals("ephemeral", resultTools.getJSONObject(2).optJSONObject("cache_control")?.optString("type"))
        // 3-4. last two history messages (tool + user), earlier user untouched
        assertFalse(result.messages.getJSONObject(1).get("content") is JSONArray)
        val toolMsg = result.messages.getJSONObject(3)
        assertEquals(
            "ephemeral",
            toolMsg.getJSONArray("content").getJSONObject(0)
                .getJSONObject("cache_control").getString("type")
        )
        val lastUser = result.messages.getJSONObject(4)
        assertEquals(
            "ephemeral",
            lastUser.getJSONArray("content").getJSONObject(0)
                .getJSONObject("cache_control").getString("type")
        )
    }

    @Test
    fun originalMessagesAndToolsAreNotMutated() {
        val inputMessages = messages("system", "user")
        val inputTools = tools(1)
        PromptCachePolicy.decorateRequest(inputMessages, inputTools)
        assertTrue(inputMessages.getJSONObject(0).get("content") is String)
        assertFalse(inputTools.getJSONObject(0).has("cache_control"))
    }

    @Test
    fun existingMultimodalArrayGetsCacheControlOnLastTextPart() {
        val array = JSONArray().apply {
            put(JSONObject().apply { put("type", "text"); put("text", "look") })
            put(
                JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply { put("url", "data:image/png;base64,AA==") })
                }
            )
        }
        val inputMessages = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", array)
                }
            )
        }
        val result = PromptCachePolicy.decorateRequest(inputMessages, null)
        val content = result.messages.getJSONObject(0).getJSONArray("content")
        assertEquals("text", content.getJSONObject(0).getString("type"))
        assertEquals(
            "ephemeral",
            content.getJSONObject(0).getJSONObject("cache_control").getString("type")
        )
        assertEquals("image_url", content.getJSONObject(1).getString("type"))
    }

    @Test
    fun sessionCacheKeyIsStableAndBounded() {
        assertEquals("falke-chat-42", PromptCachePolicy.sessionCacheKey(42L))
        assertEquals("falke-chat-session", PromptCachePolicy.sessionCacheKey(null))
        assertTrue(PromptCachePolicy.sessionCacheKey(Long.MAX_VALUE).length <= PromptCachePolicy.CACHE_KEY_MAX_LENGTH)
    }

    @Test
    fun cacheIndicatorHiddenAtZeroAndFormattedOtherwise() {
        assertNull(PromptCachePolicy.cacheIndicatorLabel(0, 0, 0.0))
        assertNull(PromptCachePolicy.cacheIndicatorLabel(1000, 0, 0.5))
        assertEquals(
            "Cache 98% · Saved ${PricingCatalog.formatUsd(0.18)}",
            PromptCachePolicy.cacheIndicatorLabel(1000, 980, 0.18)
        )
        assertEquals(
            "Cache 100% · Saved $0.00",
            PromptCachePolicy.cacheIndicatorLabel(500, 500, 0.0)
        )
        assertEquals(0.98f, PromptCachePolicy.cacheHitPercent(1000, 980), 0.0001f)
        assertEquals(0f, PromptCachePolicy.cacheHitPercent(0, 10), 0.0001f)
    }

    @Test
    fun normalizeUsageUnderstandsAllCacheFieldShapes() {
        val openAi = PromptCachePolicy.normalizeUsage(
            JSONObject(
                """
                {"prompt_tokens":1200,"completion_tokens":80,"total_tokens":1280,
                 "prompt_tokens_details":{"cached_tokens":1100}}
                """.trimIndent()
            )
        )!!
        assertEquals(1200, openAi.promptTokens)
        assertEquals(1100, openAi.cachedTokens)
        assertEquals(80, openAi.completionTokens)
        assertEquals(1280, openAi.totalTokens)

        val flat = PromptCachePolicy.normalizeUsage(
            JSONObject("""{"prompt_tokens":900,"cached_tokens":850,"completion_tokens":10}""")
        )!!
        assertEquals(850, flat.cachedTokens)

        val anthropic = PromptCachePolicy.normalizeUsage(
            JSONObject(
                """
                {"input_tokens":500,"output_tokens":40,"cache_read_input_tokens":1500,
                 "cache_creation_input_tokens":300}
                """.trimIndent()
            )
        )!!
        assertEquals(500, anthropic.promptTokens)
        assertEquals(1500, anthropic.cachedTokens)
        assertEquals(300, anthropic.cacheWriteTokens)
        assertEquals(40, anthropic.completionTokens)

        val deepSeek = PromptCachePolicy.normalizeUsage(
            JSONObject("""{"prompt_tokens":1000,"completion_tokens":5,"prompt_cache_hit_tokens":960,"cost":0.002}""")
        )!!
        assertEquals(960, deepSeek.cachedTokens)
        assertEquals(0.002, deepSeek.costUsd, 0.000001)

        val noUsage = PromptCachePolicy.normalizeUsage(JSONObject("{}"))
        assertNull(noUsage)
    }

    @Test
    fun summaryAndSystemMessagesStayStableWithNoMetadataLeak() {
        val inputMessages = messages("system", "system", "user")
        val result = PromptCachePolicy.decorateRequest(inputMessages, null)
        assertNotNull(result.messages)
        // Первый system получает breakpoint, второй system пропускается, последний user — тоже.
        assertEquals(2, result.breakpoints)
        assertEquals("ephemeral", result.messages.getJSONObject(0).getJSONArray("content").getJSONObject(0).getJSONObject("cache_control").getString("type"))
        assertTrue(result.messages.getJSONObject(1).get("content") is String)
        assertEquals("ephemeral", result.messages.getJSONObject(2).getJSONArray("content").getJSONObject(0).getJSONObject("cache_control").getString("type"))
    }
}
