package com.example.subq_code

import com.example.subq_code.data.CONTEXT_WINDOW_4M
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.ui.AppLanguage
import com.example.subq_code.ui.buildProviderModelOptions
import com.example.subq_code.ui.modelsCountText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPickerTest {

    @Test
    fun subqCatalogHasCurrentSavantLineupWithFourMillionContext() {
        val models = ModelCatalog.forProvider(ProviderProfile.SUBQ)
        assertEquals(
            listOf("subq-savant-1.5", "subq-savant-latest", "subq-savant-1.4"),
            models.map { it.id }
        )
        assertEquals(
            listOf("SubQ Savant 1.5", "SubQ Savant Latest", "SubQ Savant 1.4"),
            models.map { it.label }
        )
        assertTrue(models.all { it.contextWindow == CONTEXT_WINDOW_4M })
        assertEquals("subq-savant-1.5", ProviderProfile.SUBQ.defaultModel)
        assertEquals(
            listOf("subq-savant-1.5", "subq-savant-latest", "subq-savant-1.4"),
            ProviderProfile.SUBQ.quickModels
        )
        assertEquals(
            CONTEXT_WINDOW_4M,
            ModelCatalog.contextWindowFor(ProviderProfile.SUBQ, "subq-savant-1.5")
        )
        assertEquals(
            CONTEXT_WINDOW_4M,
            ModelCatalog.contextWindowFor(ProviderProfile.SUBQ, "subq-savant-latest")
        )
        assertEquals(
            CONTEXT_WINDOW_4M,
            ModelCatalog.contextWindowFor(ProviderProfile.SUBQ, "subq-savant-1.4")
        )
        // Старые быстрые модели выведены из линейки и вычищаются из кэша.
        assertTrue(ModelCatalog.LEGACY_SUBQ_MODEL_IDS.contains("subq-savant-1.4-fast"))
        assertTrue(ModelCatalog.LEGACY_SUBQ_MODEL_IDS.contains("subq-chat"))
        assertTrue(models.none { it.id in ModelCatalog.LEGACY_SUBQ_MODEL_IDS })
    }

    @Test
    fun pickerOptionsKeepCatalogAndAppendExtrasPerProvider() {
        val subqCatalog = ModelCatalog.forProvider(ProviderProfile.SUBQ)
        val options = buildProviderModelOptions(
            provider = ProviderProfile.SUBQ,
            catalog = subqCatalog,
            extraIds = listOf("subq-savant-1.5", "subq-live-model", " ", "subq-live-model"),
            contextByModel = mapOf("subq-live-model" to 32_000)
        )
        assertEquals(
            listOf(
                "subq-savant-1.5",
                "subq-savant-latest",
                "subq-savant-1.4",
                "subq-live-model"
            ),
            options.map { it.id }
        )
        assertEquals(32_000, options.last().contextWindow)

        val openRouterCatalog = ModelCatalog.forProvider(ProviderProfile.OPENROUTER)
        val openRouterOptions = buildProviderModelOptions(
            provider = ProviderProfile.OPENROUTER,
            catalog = openRouterCatalog,
            extraIds = listOf("openrouter/free", "acme/live-free:free"),
            contextByModel = emptyMap()
        )
        assertEquals("openrouter/free", openRouterOptions.first().id)
        assertEquals("acme/live-free:free", openRouterOptions.last().id)
        assertTrue(openRouterOptions.none { it.id == "subq-savant-1.5" })
    }

    @Test
    fun modelCounterHandlesRussianPluralsAndEnglish() {
        assertEquals("1 модель", modelsCountText(1, AppLanguage.RU))
        assertEquals("3 модели", modelsCountText(3, AppLanguage.RU))
        assertEquals("5 моделей", modelsCountText(5, AppLanguage.RU))
        assertEquals("11 моделей", modelsCountText(11, AppLanguage.RU))
        assertEquals("21 модель", modelsCountText(21, AppLanguage.RU))
        assertEquals("1 model", modelsCountText(1, AppLanguage.EN))
        assertEquals("458 models", modelsCountText(458, AppLanguage.EN))
    }
}
