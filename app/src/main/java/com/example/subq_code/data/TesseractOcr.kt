package com.example.subq_code.data

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Офлайн-OCR Tesseract (rus+eng) как второй движок запасного пути: ML Kit быстрее
 * для английского, но не знает кириллицу. Модели лежат в assets/tessdata и один
 * раз копируются во внутреннюю папку, потому что TessBaseAPI читает их с диска.
 */
object TesseractOcr {
    private const val LANGUAGES = "rus+eng"

    @Volatile
    private var preparedDir: File? = null

    private fun dataDir(context: Context): File? = preparedDir ?: runCatching {
        val root = File(context.filesDir, "tesseract")
        val tessdata = File(root, "tessdata")
        if (!tessdata.exists()) tessdata.mkdirs()
        listOf("eng.traineddata", "rus.traineddata").forEach { name ->
            val target = File(tessdata, name)
            if (!target.exists() || target.length() == 0L) {
                context.assets.open("tessdata/$name").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        root.also { preparedDir = it }
    }.getOrNull()

    /**
     * Распознаёт текст на изображении в фоновом потоке. Возвращает "" при любой
     * проблеме с моделями или движком: OCR остаётся необязательным запасным путём.
     */
    suspend fun read(context: Context, bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        val root = dataDir(context) ?: return@withContext ""
        val api = TessBaseAPI()
        try {
            if (!api.init(root.absolutePath, LANGUAGES)) return@withContext ""
            api.setImage(bitmap)
            api.getUTF8Text().orEmpty().trim()
        } catch (_: Throwable) {
            ""
        } finally {
            runCatching { api.recycle() }
        }
    }
}
