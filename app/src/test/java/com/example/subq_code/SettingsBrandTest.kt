package com.example.subq_code

import androidx.compose.ui.graphics.Color
import com.example.subq_code.data.AppTheme
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.ui.OpenRouterLime
import com.example.subq_code.ui.PolzaLime
import com.example.subq_code.ui.PolzaSymbolVector
import com.example.subq_code.ui.SubQSymbolVector
import com.example.subq_code.ui.SubQYellow
import com.example.subq_code.ui.brand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBrandTest {

    @Test
    fun themeDefaultsToLiquidGlassAndParsesTerminal() {
        assertEquals(AppTheme.LIQUID_GLASS, AppTheme.fromId(null))
        assertEquals(AppTheme.LIQUID_GLASS, AppTheme.fromId("unknown"))
        assertEquals(AppTheme.LIQUID_GLASS, AppTheme.fromId("glass"))
        assertEquals(AppTheme.PRO_TERMINAL, AppTheme.fromId(" TERMINAL "))
        assertEquals("Liquid Glass", AppTheme.LIQUID_GLASS.label)
        assertEquals("Pro Terminal", AppTheme.PRO_TERMINAL.label)
    }

    @Test
    fun providerBrandsKeepOpenRouterFirstWithExactTaglines() {
        assertEquals(ProviderProfile.OPENROUTER, ProviderProfile.entries.first())
        assertEquals(
            "Бесплатные :free модели и 400+ нейросетей в одном ключе",
            ProviderProfile.OPENROUTER.brand().tagline
        )
        assertEquals(
            "4M контекст · Savant 1.5 / 1.4",
            ProviderProfile.SUBQ.brand().tagline
        )
        assertEquals(
            "Оплата в рублях · единый шлюз",
            ProviderProfile.POLZA.brand().tagline
        )
        assertEquals(
            "Любой OpenAI-совместимый URL / локальный сервер",
            ProviderProfile.CUSTOM.brand().tagline
        )
        ProviderProfile.entries.forEach { provider ->
            val brand = provider.brand()
            assertTrue(brand.tagline.isNotBlank())
            assertTrue(brand.endpoint.isNotBlank())
        }
    }

    @Test
    fun brandColorsAndOfficialVectorsMatchProviderSites() {
        assertEquals(Color(0xFFC8FF00), OpenRouterLime)
        assertEquals(Color(0xFFB2F72A), PolzaLime)
        assertEquals(OpenRouterLime, ProviderProfile.OPENROUTER.brand().accent)
        assertEquals(SubQYellow, ProviderProfile.SUBQ.brand().accent)
        assertEquals(PolzaLime, ProviderProfile.POLZA.brand().accent)
        // Официальные SVG-знаки сохранены в исходной системе координат.
        assertEquals(600f, SubQSymbolVector.viewportWidth, 0.001f)
        assertEquals(600f, SubQSymbolVector.viewportHeight, 0.001f)
        assertEquals(120f, PolzaSymbolVector.viewportWidth, 0.001f)
        assertEquals(120f, PolzaSymbolVector.viewportHeight, 0.001f)
    }

    @Test
    fun staleFreeIdsAreNotInCatalog() {
        val ids = ModelCatalog.forProvider(ProviderProfile.OPENROUTER).map { it.id }
        assertTrue(ids.first() == "openrouter/free")
        assertFalse(ids.any { it in ModelCatalog.LEGACY_OPENROUTER_FREE_IDS })
        assertFalse(ids.any { it.endsWith(":free") })
    }
}
