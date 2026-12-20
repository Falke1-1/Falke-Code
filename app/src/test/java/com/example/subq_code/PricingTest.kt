package com.example.subq_code

import com.example.subq_code.data.ModelPricing
import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.data.PricingSettings
import com.example.subq_code.data.TelemetrySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PricingTest {

    @Test
    fun subqRatesFollowCatalog() {
        val savant = PricingCatalog.pricingFor("subq", "subq-savant-1.4")
        assertEquals(0.05, savant.inputPerMillion, 0.000001)
        assertEquals(0.005, savant.cacheReadPerMillion, 0.000001)
        assertEquals(0.25, savant.outputPerMillion, 0.000001)
        val snap = PricingCatalog.pricingFor("subq", "subq-snap")
        assertEquals(0.02, snap.inputPerMillion, 0.000001)
        assertEquals(0.0, snap.outputPerMillion, 0.000001)
        assertTrue(PricingCatalog.pricingFor("subq", "subq-chat").free)
        assertTrue(PricingCatalog.pricingFor("polza", "deepseek/deepseek-v4.1-flash-1017").inputPerMillion > 0)
    }

    @Test
    fun apiPricingBeatsCatalogAndCustomTariff() {
        val api = mapOf("subq|subq-savant-1.4" to ModelPricing(1.0, 2.0, 0.1, 1.2))
        val chosen = PricingCatalog.pricingFor(
            providerId = "subq",
            model = "subq-savant-1.4",
            settings = PricingSettings(useCustom = true),
            apiPricing = api
        )
        assertEquals(1.0, chosen.inputPerMillion, 0.000001)
        // Без цены из API действует свой тариф.
        val custom = PricingCatalog.pricingFor("subq", "subq-savant-1.4", PricingSettings(useCustom = true))
        assertEquals(0.5, custom.inputPerMillion, 0.000001)
    }

    @Test
    fun usageCostFromApiWinsOverRates() {
        val sample = TelemetrySample(
            createdAt = 1,
            model = "subq-savant-1.4",
            inputTokens = 1000,
            cachedTokens = 400,
            outputTokens = 100,
            providerId = "subq",
            apiCostUsd = 0.0042
        )
        val line = PricingCatalog.costOf(sample, PricingCatalog.pricingFor(sample, PricingSettings()))
        assertTrue(line.fromApi)
        assertEquals(0.0042, line.totalUsd, 0.000001)
    }

    @Test
    fun costSplitsInputCacheReadCacheWriteAndOutput() {
        val pricing = ModelPricing(
            inputPerMillion = 0.20,
            outputPerMillion = 0.80,
            cacheReadPerMillion = 0.02,
            cacheWritePerMillion = 0.25
        )
        val line = PricingCatalog.costOf(
            inputTokens = 1_000_000,
            cachedTokens = 500_000,
            cacheWriteTokens = 100_000,
            outputTokens = 200_000,
            pricing = pricing
        )
        assertEquals(0.08, line.inputUsd, 0.000001)      // 400K * 0.20
        assertEquals(0.01, line.cacheReadUsd, 0.000001)  // 500K * 0.02
        assertEquals(0.025, line.cacheWriteUsd, 0.000001) // 100K * 0.25
        assertEquals(0.16, line.outputUsd, 0.000001)     // 200K * 0.80
        assertEquals(0.275, line.totalUsd, 0.000001)
        assertEquals(0.09, line.savedUsd, 0.000001)      // 500K * (0.20 - 0.02)
    }

    @Test
    fun customTariffOverridesCatalog() {
        val settings = PricingSettings(
            useCustom = true,
            inputPerMillion = 10.0,
            outputPerMillion = 20.0,
            cacheReadPerMillion = 1.0,
            cacheWritePerMillion = 12.0,
            usdRubRate = 100.0
        )
        val pricing = PricingCatalog.pricingFor("subq", "subq-savant-1.4", settings)
        assertEquals(10.0, pricing.inputPerMillion, 0.000001)
        assertEquals("1.0 ₽", PricingCatalog.formatRub(0.01, 100.0))
        assertTrue(PricingCatalog.formatUsd(0.0004).startsWith("$"))
    }

    @Test
    fun sampleCostUsesProviderAndModel() {
        val sample = TelemetrySample(
            createdAt = 1,
            model = "subq-savant-1.4",
            inputTokens = 1000,
            cachedTokens = 400,
            outputTokens = 100,
            providerId = "subq"
        )
        assertTrue(PricingCatalog.costOf(sample, PricingCatalog.pricingFor(sample, PricingSettings())).totalUsd > 0)
    }
}
