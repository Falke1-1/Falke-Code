package com.example.subq_code

import androidx.compose.ui.graphics.Color
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.network.LlmClient
import com.example.subq_code.ui.RouterAiBlue
import com.example.subq_code.ui.brand
import com.example.subq_code.ui.providerLogoSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterAiTest {

    @Test
    fun routerAiProfileUsesOfficialSiteAndSbpHint() {
        val provider = ProviderProfile.entries.first { it.id == "routerai" }
        assertEquals(ProviderProfile.ROUTERAI, provider)
        assertEquals("RouterAI", provider.label)
        assertEquals("https://routerai.ru", provider.defaultBaseUrl)
        assertEquals("deepseek/deepseek-v4.1-flash-1214", provider.defaultModel)
        val brand = ProviderProfile.ROUTERAI.brand()
        assertEquals(RouterAiBlue, brand.accent)
        assertEquals(Color(0xFF2D67F6), brand.accent)
        assertTrue(brand.tagline.contains("СБП"))
        assertTrue(brand.tagline.contains("routerai.ru"))
        assertEquals("routerai.ru/api/v1", brand.endpoint)
    }

    @Test
    fun routerAiOfficialLogoIsEmbeddedFromSiteSvg() {
        val spec = providerLogoSpec(ProviderProfile.ROUTERAI)
        assertEquals(28f, spec.viewportWidth, 0.001f)
        assertEquals(28f, spec.viewportHeight, 0.001f)
        assertEquals(1, spec.paths.size)
        assertEquals(RouterAiBlue, spec.paths.first().color)
        assertTrue(spec.paths.first().pathData.startsWith("M27 13.777"))
        assertTrue(spec.paths.first().pathData.length > 3000)
    }

    @Test
    fun routerAiBaseUrlIsNormalizedToOfficialApiV1() {
        val client = LlmClient()
        assertEquals("https://routerai.ru/api/v1", client.normalizeBaseUrl("https://routerai.ru"))
        assertEquals("https://routerai.ru/api/v1", client.normalizeBaseUrl("https://routerai.ru/"))
        assertEquals(
            "https://routerai.ru/api/v1",
            client.normalizeBaseUrl("https://routerai.ru/api/v1")
        )
        assertEquals(
            "https://openrouter.ai/api/v1",
            client.normalizeBaseUrl("https://openrouter.ai/api/v1")
        )
    }

    @Test
    fun routerAiHasFallbackCatalogAndAppearsBesideOtherProviders() {
        val ids = ModelCatalog.forProvider(ProviderProfile.ROUTERAI).map { it.id }
        assertTrue(ids.contains("deepseek/deepseek-v4.1-flash-1214"))
        assertTrue(ids.contains("openai/gpt-4o-mini"))
        assertTrue(ids.contains("anthropic/claude-sonnet-4.5"))
        val providers = ProviderProfile.entries.map { it.id }
        assertEquals(
            listOf("openrouter", "subq", "polza", "routerai", "kosareva", "custom"),
            providers
        )
        assertFalse(ProviderProfile.ROUTERAI.defaultBaseUrl.isBlank())
    }

    @Test
    fun routerAiDefaultModelIsInCatalog() {
        val option = ModelCatalog.find(ProviderProfile.ROUTERAI, ProviderProfile.ROUTERAI.defaultModel)
        assertNotNull(option)
        assertEquals("DeepSeek V4.1 Flash", option!!.label)
    }
}
