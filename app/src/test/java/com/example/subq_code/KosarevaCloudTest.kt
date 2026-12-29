package com.example.subq_code

import com.example.subq_code.data.KosarevaCloud
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.network.LlmClient
import com.example.subq_code.ui.KosarevaTeal
import com.example.subq_code.ui.brand
import com.example.subq_code.ui.buildProviderModelOptions
import com.example.subq_code.ui.providerLogoSpec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KosarevaCloudTest {

    @Test
    fun profileHasRequiredPreset() {
        val provider = ProviderProfile.entries.first { it.id == "kosareva" }
        assertEquals(ProviderProfile.KOSAREVA, provider)
        assertEquals("Kosareva Cloud", provider.label)
        assertEquals("https://kosareva.cloud", provider.defaultBaseUrl)
        assertEquals("openai/gpt-4o", provider.defaultModel)
        assertEquals(
            listOf(
                "openai/gpt-4o",
                "anthropic/claude-sonnet-4-5",
                "google/gemini-2.5-pro",
                "deepseek/deepseek-chat"
            ),
            provider.quickModels
        )
        val brand = ProviderProfile.KOSAREVA.brand()
        assertEquals(KosarevaTeal, brand.accent)
        assertEquals(
            "Оплата в рублях · GPT, Claude, Gemini и другие модели",
            brand.tagline
        )
        assertEquals("kosareva.cloud", brand.endpoint)
    }

    @Test
    fun logoUsesOfficialKosarevaSvg() {
        val spec = providerLogoSpec(ProviderProfile.KOSAREVA)
        assertEquals(342f, spec.viewportWidth, 0.001f)
        assertEquals(212f, spec.viewportHeight, 0.001f)
        assertEquals(-86f, spec.translateX, 0.001f)
        assertEquals(-155f, spec.translateY, 0.001f)
        assertEquals(3, spec.paths.size)
        assertTrue(spec.paths.all { it.color == KosarevaTeal })
        assertTrue(spec.paths[0].pathData.startsWith("M207.003 191.39"))
        assertTrue(spec.paths[1].pathData.startsWith("M207.003 284.322"))
        assertTrue(spec.paths[2].pathData.startsWith("M184.234 161.267"))
    }

    @Test
    fun starterCatalogIsUsedWithoutKey() {
        assertEquals(
            KosarevaCloud.STARTER_MODEL_IDS,
            ModelCatalog.forProvider(ProviderProfile.KOSAREVA).map { it.id }
        )
        val options = buildProviderModelOptions(
            provider = ProviderProfile.KOSAREVA,
            catalog = ModelCatalog.forProvider(ProviderProfile.KOSAREVA),
            remoteIds = emptyList(),
            contextByModel = emptyMap()
        )
        assertEquals(KosarevaCloud.STARTER_MODEL_IDS, options.map { it.id })
        assertFalse(KosarevaCloud.shouldRequestModels(""))
        assertFalse(KosarevaCloud.shouldRequestModels("   "))
        assertTrue(KosarevaCloud.shouldRequestModels("sk-test"))
    }

    @Test
    fun modelsRequestWithoutKeyDoesNotHitNetwork() = runBlocking {
        val client = LlmClient()
        val result = client.listModels(ProviderProfile.KOSAREVA, "https://kosareva.cloud", "")
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
    }

    @Test
    fun modelsUrlIsNormalizedToV1() {
        val client = LlmClient()
        assertEquals(
            "https://kosareva.cloud/v1",
            client.normalizeBaseUrl("https://kosareva.cloud")
        )
        assertEquals(
            "https://kosareva.cloud/v1",
            client.normalizeBaseUrl("https://kosareva.cloud/")
        )
        assertEquals(
            "https://kosareva.cloud/v1",
            client.normalizeBaseUrl("https://kosareva.cloud/v1")
        )
        assertEquals("https://kosareva.cloud/v1/models", KosarevaCloud.MODELS_URL)
    }

    @Test
    fun parsesModelsListWithKeyResponse() {
        val body =
            """{"object":"list","data":[{"id":"openai/gpt-4o","object":"model"},{"id":"anthropic/claude-sonnet-4-5"},{"id":" "},{"id":"openai/gpt-4o"}]}"""
        assertEquals(
            listOf("openai/gpt-4o", "anthropic/claude-sonnet-4-5"),
            KosarevaCloud.parseModelIds(body)
        )
        assertEquals(emptyList<String>(), KosarevaCloud.parseModelIds(""))
        assertEquals(emptyList<String>(), KosarevaCloud.parseModelIds("{"))
        assertEquals(
            listOf("google/gemini-2.5-pro"),
            KosarevaCloud.parseModelIds("""[{"id":"google/gemini-2.5-pro"}]""")
        )
    }
}
