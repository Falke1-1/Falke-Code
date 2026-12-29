package com.example.subq_code.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Минимальный клиент ElevenLabs: синтез eleven_flash_v2_5 (mp3_22050_32)
 * встроенными Free API голосами. Ключ никогда не логируется.
 */
object ElevenLabsClient {
    private const val TAG = "FalkeVoice"
    private const val BASE = "https://api.elevenlabs.io/v1"
    private const val MODEL = "eleven_flash_v2_5"
    private const val OUTPUT_FORMAT = "mp3_22050_32"
    // Реалистичный браузерный UA: стандартный UA OkHttp режет Cloudflare.
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 13; 22071219CG) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val BLOCKED_MESSAGE = "ElevenLabs заблокирован сетью/Cloudflare — проверьте VPN"

    private val client = com.example.subq_code.network.HttpConnectionPool.shared.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Короткий клиент синтеза: flash-модель быстрая, дальше сразу системный TTS. */
    private val ttsClient = client.newBuilder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(6000, TimeUnit.MILLISECONDS)
        .writeTimeout(4000, TimeUnit.MILLISECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Ключ из поля ввода может содержать пробелы, переносы строк и невидимые
     * символы после копирования с сайта: для заголовка оставляем только сам ключ.
     */
    fun cleanKey(key: String): String = key.filterNot {
        it.isWhitespace() || it == '\u200B' || it == '\uFEFF' || it.code < 0x20
    }

    /** Понятный текст ошибки: HTTP-код, причина от ElevenLabs и подсказка. */
    private fun errorMessage(response: Response, body: String): String {
        val code = response.code
        val detail = runCatching {
            when (val d = JSONObject(body).opt("detail")) {
                is JSONObject -> listOf(d.optString("status"), d.optString("message"))
                    .filter { it.isNotBlank() && it != "null" }
                    .joinToString(": ")

                is String -> d
                else -> ""
            }
        }.getOrDefault("")
        val missingPermissions = detail.contains("missing_permissions") ||
            detail.contains("missing the permission")
        val libraryVoice = detail.contains("library voices", ignoreCase = true)
        val hint = when {
            missingPermissions ->
                "ключу не хватает прав: включите voices_read и text_to_speech или создайте полный ключ"

            libraryVoice -> "библиотечные голоса требуют платный тариф"
            code == 401 -> "проверьте ключ или право Text to Speech"
            code == 402 -> "закончились кредиты ElevenLabs"
            code == 403 -> "нет доступа к голосу или регион заблокирован"
            code == 404 -> "голос не найден по voice_id"
            code == 422 -> "неверный voice_id или текст"
            code == 429 -> "слишком много запросов, подождите"
            code in 500..599 -> "сервер ElevenLabs временно недоступен"
            else -> ""
        }
        val base = "ElevenLabs $code" + if (detail.isNotBlank()) ": $detail" else ""
        return if (hint.isNotBlank()) "$base ($hint)" else base
    }

    /** POST /v1/text-to-speech/{voice_id}: mp3-байты eleven_flash_v2_5. */
    suspend fun synthesize(apiKey: String, voiceId: String, text: String): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().apply {
                    put("text", text.take(600))
                    put("model_id", MODEL)
                }
                val request = Request.Builder()
                    .url("$BASE/text-to-speech/$voiceId?output_format=$OUTPUT_FORMAT")
                    .header("xi-api-key", cleanKey(apiKey))
                    .header("Content-Type", "application/json")
                    .header("Accept", "audio/mpeg")
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
                ttsClient.newCall(request).execute().use { response ->
                    val bytes = response.body?.bytes()
                    val head = bytes?.let { String(it, 0, minOf(it.size, 64), Charsets.UTF_8) }
                    when {
                        looksLikeHtml(head) -> Result.failure(IOException("$BLOCKED_MESSAGE (HTTP ${response.code})"))
                        response.isSuccessful && bytes != null && bytes.isNotEmpty() ->
                            Result.success(bytes)

                        else -> {
                            val errorBody = bytes?.let { String(it, Charsets.UTF_8) }.orEmpty()
                            Log.w(
                                TAG,
                                "ElevenLabs TTS $voiceId HTTP ${response.code}: ${errorBody.take(300)}"
                            )
                            Result.failure(IOException(errorMessage(response, errorBody)))
                        }
                    }
                }
            } catch (e: Exception) {
                Result.failure(IOException("Сеть: ${e.message ?: "ошибка"}"))
            }
        }

    /** Cloudflare отдаёт HTML-страницу защиты вместо JSON/аудио. */
    private fun looksLikeHtml(body: String?): Boolean {
        val head = body?.trimStart()?.take(64)?.lowercase() ?: return false
        return head.startsWith("<!doctype") || head.startsWith("<html")
    }
}
