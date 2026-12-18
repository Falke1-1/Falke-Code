package com.example.subq_code.data

/** Текст запроса и готовые data-URI изображений, которые уходят текущей модели. */
data class DirectImagePayload(
    val text: String,
    val imageDataUris: List<String>
) {
    val hasImages: Boolean get() = imageDataUris.isNotEmpty()
}

/**
 * Собирает прямой мультимодальный запрос к выбранной модели: никакого поиска
 * сторонних vision-моделей и подмены провайдера здесь нет по построению.
 */
object DirectImagePayloadBuilder {
    fun build(
        text: String,
        textFiles: List<Pair<String, String>> = emptyList(),
        imageDataUris: List<String> = emptyList()
    ): DirectImagePayload {
        val files = textFiles.map { (name, content) -> "Файл $name:\n```\n$content\n```" }
        val combined = (listOf(text) + files)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        return DirectImagePayload(
            text = combined,
            imageDataUris = imageDataUris.filter { it.startsWith("data:image/") }
        )
    }
}
