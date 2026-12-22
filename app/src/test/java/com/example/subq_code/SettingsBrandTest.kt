package com.example.subq_code

import androidx.compose.ui.graphics.Color
import com.example.subq_code.data.AppTheme
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.ui.OpenRouterLime
import com.example.subq_code.ui.PolzaLime
import com.example.subq_code.ui.SubQBlue
import com.example.subq_code.ui.SubQGray
import com.example.subq_code.ui.SubQGreenOfficial
import com.example.subq_code.ui.SubQOrange
import com.example.subq_code.ui.SubQYellow
import com.example.subq_code.ui.brand
import com.example.subq_code.ui.providerLogoSpec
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
        val openRouter = providerLogoSpec(ProviderProfile.OPENROUTER)
        assertEquals(361.61688f, openRouter.viewportWidth, 0.01f)
        assertEquals(258.29777f, openRouter.viewportHeight, 0.01f)
        assertEquals(1, openRouter.paths.size)
        assertEquals(OpenRouterLime, openRouter.paths.first().color)

        val subQ = providerLogoSpec(ProviderProfile.SUBQ)
        assertEquals(600f, subQ.viewportWidth, 0.001f)
        assertEquals(600f, subQ.viewportHeight, 0.001f)
        assertEquals(5, subQ.paths.size)
        assertEquals(
            listOf(SubQYellow, SubQGray, SubQBlue, SubQGreenOfficial, SubQOrange),
            subQ.paths.map { it.color }
        )

        val polza = providerLogoSpec(ProviderProfile.POLZA)
        assertEquals(120f, polza.viewportWidth, 0.001f)
        assertEquals(120f, polza.viewportHeight, 0.001f)
        assertEquals(9, polza.paths.size)
        assertTrue(polza.paths.all { it.color == PolzaLime })
    }

    @Test
    fun staleFreeIdsAreNotInCatalog() {
        val ids = ModelCatalog.forProvider(ProviderProfile.OPENROUTER).map { it.id }
        assertTrue(ids.first() == "openrouter/free")
        assertFalse(ids.any { it in ModelCatalog.LEGACY_OPENROUTER_FREE_IDS })
        assertFalse(ids.any { it.endsWith(":free") })
    }
}
