package com.example.subq_code.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Офлайн OCR через ML Kit. Текст собирается по структуре TextBlock → Line,
 * поэтому числитель и знаменатель многоэтажной дроби остаются разными строками,
 * а не склеиваются в одну кашу.
 */
object OcrReader {

    suspend fun read(bitmap: Bitmap): String = suspendCancellableCoroutine { continuation ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                val builder = StringBuilder()
                text.textBlocks.forEachIndexed { blockIndex, block ->
                    if (blockIndex > 0) builder.append('\n')
                    builder.append("Блок ${blockIndex + 1}:")
                    block.lines.forEach { line ->
                        builder.append('\n').append(line.text)
                    }
                }
                recognizer.close()
                if (continuation.isActive) continuation.resume(builder.toString().trim())
            }
            .addOnFailureListener {
                recognizer.close()
                if (continuation.isActive) continuation.resume("")
            }
    }
}
