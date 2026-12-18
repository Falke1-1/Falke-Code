package com.example.subq_code

import com.example.subq_code.data.DirectImagePayloadBuilder
import com.example.subq_code.data.ImageFallbackPolicy
import com.example.subq_code.data.ImagePayloadCache
import com.example.subq_code.data.ReasoningEffortPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Прямая отправка фото выбранной модели: payload содержит только текст и
 * data-URI изображений (никакого поиска сторонних vision-моделей), готовый
 * base64 кэшируется до отправки, а офлайн OCR включается только по HTTP 400.
 */
class DirectImagePipelineTest {

    private val photo1 = "data:image/jpeg;base64,AAAA"
    private val photo2 = "data:image/jpeg;base64,BBBB"

    @Test
    fun photoGoesDirectlyToSelectedModelWithoutVisionLookup() {
        val payload = DirectImagePayloadBuilder.build("Что на фото?", imageDataUris = listOf(photo1))
        // Текст не подменяется разбором другой модели и не дополняется им.
        assertEquals("Что на фото?", payload.text)
        assertEquals(listOf(photo1), payload.imageDataUris)
        assertTrue(payload.hasImages)
    }

    @Test
    fun keepsAttachmentOrderAndFiltersNonImages() {
        val payload = DirectImagePayloadBuilder.build(
            "Сравни",
            imageDataUris = listOf(photo1, "data:text/plain;base64,CCCC", photo2)
        )
        assertEquals(listOf(photo1, photo2), payload.imageDataUris)
    }

    @Test
    fun textFilesAreAppendedToThePrompt() {
        val payload = DirectImagePayloadBuilder.build(
            "Прочитай",
            textFiles = listOf("notes.txt" to "строка"),
            imageDataUris = listOf(photo1)
        )
        assertTrue(payload.text.contains("notes.txt"))
        assertTrue(payload.text.contains("строка"))
        assertEquals(1, payload.imageDataUris.size)
    }

    @Test
    fun withoutImagesPayloadStaysPlainText() {
        val payload = DirectImagePayloadBuilder.build("Просто вопрос")
        assertFalse(payload.hasImages)
        assertEquals("Просто вопрос", payload.text)
    }

    @Test
    fun preparedBase64IsCachedUntilSend() {
        val cache = ImagePayloadCache()
        cache.put("img_1", photo1)
        cache.put("img_2", photo2)
        assertEquals(photo1, cache.get("img_1"))
        assertEquals(2, cache.size())
        assertEquals((photo1.length + photo2.length).toLong() * 2, cache.estimatedBytes())

        // После отправки кэш очищается, чтобы base64 не вызывал OOM.
        cache.removeAll(listOf("img_1", "img_2"))
        assertEquals(0, cache.size())
        assertNull(cache.get("img_1"))
    }

    @Test
    fun cacheRemoveAndClearReleaseEntries() {
        val cache = ImagePayloadCache()
        cache.put("a", photo1)
        cache.put("b", photo2)
        assertEquals(photo1, cache.remove("a"))
        assertEquals(1, cache.size())
        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    fun ocrFallbackOnlyFor400RejectingImages() {
        assertTrue(
            ImageFallbackPolicy.shouldUseOcr(400, "invalid content type: image_url is not supported")
        )
        assertTrue(
            ImageFallbackPolicy.shouldUseOcr(400, "модель не поддерживает изображения")
        )
        assertFalse("401 не повод подменять фото OCR", ImageFallbackPolicy.shouldUseOcr(401, "image unsupported"))
        assertFalse(ImageFallbackPolicy.shouldUseOcr(500, "image unsupported"))
        assertFalse(ImageFallbackPolicy.shouldUseOcr(400, "invalid temperature"))
        assertFalse(ImageFallbackPolicy.shouldUseOcr(400, null))
    }

    @Test
    fun reasoningEffortIsDroppedOnlyOn400() {
        assertTrue(ReasoningEffortPolicy.isUnsupported(400, "reasoning_effort is not supported"))
        assertFalse(ReasoningEffortPolicy.isUnsupported(400, "invalid model"))
        assertFalse(ReasoningEffortPolicy.isUnsupported(422, "reasoning_effort invalid"))
    }
}
