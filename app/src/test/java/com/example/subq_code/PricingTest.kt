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
    fun subqSavantIsFreeButDeepSeekIsPaid() {
        assertTrue(PricingCatalog.pricingFor("subq", "subq-savant-1.4").free)
        assertTrue(PricingCatalog.pricingFor("subq", "subq-chat").free)
        assertEquals(
            0.0,
            PricingCatalog.costOf(
                100_000, 50_000, 0, 20_000,
                PricingCatalog.pricingFor("subq", "subq-savant-1.4")
            ).totalUsd,
            0.000001
        )
        assertTrue(PricingCatalog.pricingFor("polza", "deepseek/deepseek-v4.1-flash-1017").inputPerMillion > 0)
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
        assertEquals(0.0, PricingCatalog.costOf(sample, PricingCatalog.pricingFor(sample, PricingSettings())).totalUsd, 0.000001)
    }
}
