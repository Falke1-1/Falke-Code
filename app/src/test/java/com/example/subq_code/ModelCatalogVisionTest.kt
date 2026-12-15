package com.example.subq_code

import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ProviderProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.7.6: выбор vision-модели для разбора фото, когда выбрана текстовая модель. */
class ModelCatalogVisionTest {

    @Test
    fun knownVisionIdsAreDetected() {
        assertTrue(ModelCatalog.isVisionModelId("qwen/qwen2.5-vl-72b-instruct"))
        assertTrue(ModelCatalog.isVisionModelId("google/gemini-2.0-flash"))
        assertTrue(ModelCatalog.isVisionModelId("openai/gpt-4o"))
        assertTrue(ModelCatalog.isVisionModelId("meta-llama/llama-4-maverick"))
    }

    @Test
    fun textModelsAreNotTreatedAsVision() {
        assertFalse(ModelCatalog.isVisionModelId("subq-savant-1.4"))
        assertFalse(ModelCatalog.isVisionModelId("deepseek/deepseek-chat"))
        assertFalse(ModelCatalog.supportsVision(ProviderProfile.SUBQ, "subq-savant-1.4"))
    }

    @Test
    fun firstVisionModelSkipsTextModels() {
        val picked = ModelCatalog.firstVisionModel(
            ProviderProfile.POLZA,
            listOf("qwen/qwen-turbo", "qwen/qwen2.5-vl-72b-instruct", "deepseek/deepseek-chat")
        )
        assertEquals("qwen/qwen2.5-vl-72b-instruct", picked)
    }

    @Test
    fun visionModelsKeepsOrderAndExcludesCurrentModel() {
        val ids = listOf(
            "qwen/qwen2.5-vl-72b-instruct",
            "subq-savant-1.4",
            "google/gemini-2.0-flash",
            "qwen/qwen2.5-vl-72b-instruct"
        )
        assertEquals(
            listOf("qwen/qwen2.5-vl-72b-instruct", "google/gemini-2.0-flash"),
            ModelCatalog.visionModels(ProviderProfile.POLZA, ids)
        )
        assertEquals(
            listOf("google/gemini-2.0-flash"),
            ModelCatalog.visionModels(
                ProviderProfile.POLZA,
                ids,
                exclude = "qwen/qwen2.5-vl-72b-instruct"
            )
        )
    }

    @Test
    fun noVisionModelWhenListHasOnlyTextModels() {
        val picked = ModelCatalog.firstVisionModel(
            ProviderProfile.SUBQ,
            listOf("subq-savant-1.4", "subq-chat")
        )
        assertEquals(null, picked)
    }
}
