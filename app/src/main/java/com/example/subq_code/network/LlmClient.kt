package com.example.subq_code.network

import android.util.JsonReader
import android.util.JsonToken
import com.example.subq_code.data.CurrentDateContext
import com.example.subq_code.data.KosarevaCloud
import com.example.subq_code.data.ProviderProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class LlmHttpException(
    val code: Int,
    override val message: String,
    val retryable: Boolean,
    val retryAfterMs: Long? = null
) : Exception(message)

data class ToolCallDelta(
    val index: Int,
    val id: String?,
    val name: String?,
    val arguments: String?
)

data class StreamChunk(
    val content: String? = null,
    val reasoning: String? = null,
    val toolCall: ToolCallDelta? = null,
    val done: Boolean = false,
    val promptTokens: Int? = null,
    val cachedTokens: Int? = null,
    /** Токены, записанные в Prefix Cache (billed отдельно у Anthropic-совместимых шлюзов). */
    val cacheWriteTokens: Int? = null,
    val completionTokens: Int? = null,
    val totalTokens: Int? = null,
    /** Готовая стоимость запроса от провайдера (usage.cost / total_cost), USD. */
    val costUsd: Double? = null
)

/** Модель из GET /models: id, реальная длина контекста и цены провайдера (если пришли). */
data class RemoteModel(
    val id: String,
    val contextLength: Int = 0,
    val pricing: com.example.subq_code.data.ModelPricing? = null,
    /** Бесплатная модель: нулевые цены ввода/вывода или суффикс :free. */
    val free: Boolean = false
)

/**
 * OpenAI-совместимый клиент с SSE-стримингом.
 * Ключ никогда не логируется и не попадает в тексты ошибок.
 */
class LlmClient {

    /** Единый пул соединений OkHttpClient на всё приложение (батарея и память). */
    private val client: OkHttpClient = HttpConnectionPool.shared

    /** Активные вызовы: субагенты могут запускать до трёх запросов одновременно. */
    private val activeCalls: MutableSet<Call> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /** Короткий клиент для синтеза речи: быстрый отказ, чтобы сразу уйти на Edge/системный TTS. */
    private val speechClient = client.newBuilder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .writeTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    /** Каталог моделей не должен держать спиннер 3 минуты при зависшем /models. */
    private val modelsClient = client.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** Прогрев TLS-соединения: короткий таймаут, чтобы не тратить батарею. */
    private val warmUpClient = client.newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .build()

    /**
     * Голосовой режим: первый токен и паузы в стриме не должны держать
     * пользователя дольше 15 с. Тело ответа читается построчно, поэтому
     * таймаут сбрасывается на каждой строке SSE.
     */
    private val voiceClient = client.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Резервная транскрибация: весь запрос WAV → текст ограничен 10 секундами. */
    private val sttClient = client.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    fun cancel() {
        activeCalls.toList().forEach { call -> runCatching { call.cancel() } }
        activeCalls.clear()
    }

    /**
     * Однократный фоновый прогрев соединения с активным API-хостом. Все ошибки
     * глушатся: прогрев не должен влиять ни на чат, ни на UI.
     */
    suspend fun warmUp(baseUrl: String) = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(endpoint(baseUrl))
                .head()
                .header("User-Agent", USER_AGENT)
                .build()
            warmUpClient.newCall(request).execute().use { }
        }
        Unit
    }

    /**
     * Синтез речи OpenAI-совместимым провайдером: POST {base}/audio/speech.
     * Возвращает mp3-байты или failure (провайдер не поддерживает / таймаут) —
     * вызывающий код тогда уходит на Edge Neural TTS или системный TTS.
     */
    suspend fun speech(
        baseUrl: String,
        apiKey: String,
        model: String,
        voice: String,
        input: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val trimmed = baseUrl.trim().trimEnd('/')
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Некорректный Base URL"
            }
            val url = when {
                trimmed.endsWith("/audio/speech") -> trimmed
                trimmed.endsWith("/chat/completions") ->
                    trimmed.removeSuffix("/chat/completions") + "/audio/speech"
                else -> "$trimmed/audio/speech"
            }
            val body = JSONObject().apply {
                put("model", model)
                put("voice", voice)
                put("input", input.take(600))
                put("response_format", "mp3")
            }
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Content-Type", "application/json")
                .header("User-Agent", USER_AGENT)
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            speechClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Result.failure(
                        LlmHttpException(
                            code = response.code,
                            message = "HTTP ${response.code} на /audio/speech",
                            retryable = false
                        )
                    )
                } else {
                    val bytes = response.body?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) Result.success(bytes)
                    else Result.failure(IOException("Пустой аудиоответ"))
                }
            }
        } catch (e: IOException) {
            Result.failure(LlmHttpException(0, "Сеть: ${e.message ?: "ошибка"}", retryable = false))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Резервная транскрибация для китайских прошивок без SpeechRecognizer:
     * POST {base}/audio/transcriptions (Whisper-совместимый multipart).
     */
    suspend fun transcribe(
        baseUrl: String,
        apiKey: String,
        model: String,
        wav: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = baseUrl.trim().trimEnd('/')
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Некорректный Base URL"
            }
            val url = when {
                trimmed.endsWith("/audio/transcriptions") -> trimmed
                trimmed.endsWith("/chat/completions") ->
                    trimmed.removeSuffix("/chat/completions") + "/audio/transcriptions"
                else -> "$trimmed/audio/transcriptions"
            }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "voice.wav",
                    wav.toRequestBody("audio/wav".toMediaType())
                )
                .addFormDataPart("model", model.ifBlank { "whisper-1" })
                .addFormDataPart("language", "ru")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("User-Agent", USER_AGENT)
                .post(body)
                .build()
            sttClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    // 404/405: провайдер просто не умеет /audio/transcriptions.
                    val hint = if (response.code == 404 || response.code == 405) {
                        "провайдер не поддерживает /audio/transcriptions"
                    } else {
                        text.take(160)
                    }
                    return@use Result.failure(
                        LlmHttpException(
                            code = response.code,
                            message = "HTTP ${response.code}: $hint",
                            retryable = response.code == 429 || response.code in 500..599
                        )
                    )
                }
                val transcript = runCatching { JSONObject(text).optString("text") }
                    .getOrDefault("")
                    .trim()
                if (transcript.isBlank()) Result.failure(IOException("Пустая транскрибация"))
                else Result.success(transcript)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Список моделей провайдера: GET {base}/models, с реальной длиной контекста. */
    suspend fun listModels(baseUrl: String, apiKey: String): Result<List<RemoteModel>> =
        withContext(Dispatchers.IO) {
            try {
                val url = modelsEndpoint(baseUrl)
                val builder = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .openRouterHeaders(url)
                // /models у OpenRouter публичный: без ключа каталог тоже открывается.
                if (apiKey.isNotBlank()) builder.header("Authorization", "Bearer ${apiKey.trim()}")
                val request = builder.get().build()
                modelsClient.newCall(request).execute().use { response ->
                    CurrentDateContext.observeHttpDate(response.header("Date"))
                    if (!response.isSuccessful) {
                        // Ошибку читаем ограниченно: прокси и CDN иногда отдают огромный HTML.
                        val errBody = runCatching { response.peekBody(2048).string() }.getOrDefault("")
                        throw LlmHttpException(
                            code = response.code,
                            message = "HTTP ${response.code}: ${errBody.take(200).ifBlank { response.message }}",
                            retryable = response.code == 429 || response.code in 500..599
                        )
                    }
                    val body = response.body ?: throw IOException("Пустой ответ сервера")
                    val models = ArrayList<RemoteModel>()
                    // Потоковый разбор вместо body.string(): каталог моделей бывает очень
                    // большим, и целиком в строку его на слабом устройстве не поместить.
                    runCatching {
                        body.charStream().buffered().use { reader ->
                            val json = JsonReader(reader)
                            json.isLenient = true
                            when (json.peek()) {
                                JsonToken.BEGIN_OBJECT -> readModelsStream(json, models)
                                JsonToken.BEGIN_ARRAY -> {
                                    json.beginArray()
                                    while (json.hasNext()) readModelObject(json)?.let(models::add)
                                    json.endArray()
                                }

                                else -> json.skipValue()
                            }
                        }
                    }
                    Result.success(models)
                }
            } catch (e: LlmHttpException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(
                    LlmHttpException(0, "Сеть: ${e.message ?: "ошибка соединения"}", retryable = true)
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Загрузка каталога с учётом правил провайдера: Kosareva Cloud без ключа
     * не дёргает GET /v1/models (эндпоинт отвечает 401), а сразу возвращает пустой
     * список, чтобы UI показал встроенный стартовый каталог без ошибки.
     */
    suspend fun listModels(
        provider: ProviderProfile,
        baseUrl: String,
        apiKey: String
    ): Result<List<RemoteModel>> {
        if (provider == ProviderProfile.KOSAREVA && !KosarevaCloud.shouldRequestModels(apiKey)) {
            return Result.success(emptyList())
        }
        return listModels(baseUrl, apiKey)
    }

    suspend fun streamChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: JSONArray,
        tools: JSONArray?,
        reasoningEffort: String?,
        /** Голосовой чат: короткие таймауты, чтобы ответ не ждался минуту. */
        fastMode: Boolean = false,
        /** Стабильный идентификатор сессии для OpenAI-совместимого prompt_cache_key. */
        promptCacheKey: String? = null,
        /** Расставлять ephemeral cache_control на system, последний tool и хвост истории. */
        promptCacheBreakpoints: Boolean = false,
        /** Ограничение max_tokens для коротких шагов субагентов (например, Fixing у Reviewer). */
        maxTokens: Int? = null,
        onChunk: (StreamChunk) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val batcher = SseChunkBatcher(sink = onChunk)
        fun emitChunk(chunk: StreamChunk) = batcher.accept(chunk)
        var call: Call? = null
        try {
            val url = endpoint(baseUrl)
            // OpenCode-style ephemeral breakpoints (system → last tool → last 2 messages).
            val decorated = if (promptCacheBreakpoints) {
                com.example.subq_code.data.PromptCachePolicy.decorateRequest(messages, tools)
            } else {
                null
            }
            val requestMessages = decorated?.messages ?: messages
            val requestTools = decorated?.tools ?: tools
            val body = JSONObject().apply {
                put("model", model)
                put("messages", requestMessages)
                put("stream", true)
                put("temperature", temperatureFor(model))
                if (requestTools != null && requestTools.length() > 0) put("tools", requestTools)
                promptCacheKey?.takeIf { it.isNotBlank() }?.let {
                    put(
                        "prompt_cache_key",
                        it.take(com.example.subq_code.data.PromptCachePolicy.CACHE_KEY_MAX_LENGTH)
                    )
                }
                reasoningEffort?.takeIf { it.isNotBlank() }?.let {
                    put("reasoning_effort", it.lowercase())
                }
                maxTokens?.takeIf { it > 0 }?.let { put("max_tokens", it) }
            }
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("User-Agent", USER_AGENT)
                .openRouterHeaders(url)
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val newCall = (if (fastMode) voiceClient else client).newCall(request)
            call = newCall
            activeCalls.add(newCall)
            newCall.execute().use { response ->
                // Первый сетевой ответ уточняет дату по HTTP-заголовку Date, если часы устройства сбиты.
                CurrentDateContext.observeHttpDate(response.header("Date"))
                if (!response.isSuccessful) {
                    val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                    throw LlmHttpException(
                        code = response.code,
                        message = "HTTP ${response.code}: ${errBody.take(300).ifBlank { response.message }}",
                        retryable = response.code == 429 || response.code == 408 || response.code in 500..599,
                        retryAfterMs = parseRetryAfter(response.header("Retry-After"))
                    )
                }
                val contentType = response.header("Content-Type").orEmpty()
                if (!contentType.contains("text/event-stream")) {
                    val text = response.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(text) }.getOrNull()
                    val choice = obj?.optJSONArray("choices")?.optJSONObject(0)
                    val message = choice?.optJSONObject("message")
                    if (message == null) {
                        throw LlmHttpException(
                            code = response.code,
                            message = "Неожиданный ответ провайдера: ${text.take(200)}",
                            retryable = false
                        )
                    }
                    emitMessageContent(message) { emitChunk(it) }
                    obj?.let { parseUsage(it)?.let { usage -> emitChunk(usage) } }
                    emitChunk(StreamChunk(done = true))
                    return@use
                }
                val source = response.body?.source() ?: throw IOException("Пустой ответ сервера")
                while (!source.exhausted()) {
                    if (newCall.isCanceled()) break
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") {
                        emitChunk(StreamChunk(done = true))
                        break
                    }
                    val obj = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    parseChunk(obj)?.let { emitChunk(it) }
                }
            }
            Result.success(Unit)
        } catch (e: LlmHttpException) {
            Result.failure(e)
        } catch (e: IOException) {
            if (e.message?.contains("Canceled", ignoreCase = true) == true ||
                e.message?.contains("closed", ignoreCase = true) == true
            ) {
                Result.failure(LlmHttpException(0, "Запрос остановлен", retryable = false))
            } else {
                Result.failure(
                    LlmHttpException(0, "Сеть: ${e.message ?: "ошибка соединения"}", retryable = true)
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            batcher.flush()
            call?.let { activeCalls.remove(it) }
        }
    }

    /**
     * Android org.json: optString(key) на JSON null возвращает буквально строку "null"
     * (JSONObject.NULL.toString()), а не fallback. Поэтому все строковые поля
     * SSE-чанков читаем только через этот хелпер.
     */
    private fun safeString(obj: JSONObject?, key: String): String {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
        val value = obj.optString(key, "")
        return if (value == "null") "" else value
    }

    private fun emitMessageContent(message: JSONObject, onChunk: (StreamChunk) -> Unit) {
        safeString(message, "content").takeIf { it.isNotEmpty() }
            ?.let { onChunk(StreamChunk(content = it)) }
        safeString(message, "reasoning_content")
            .ifEmpty { safeString(message, "reasoning") }
            .takeIf { it.isNotEmpty() }
            ?.let { onChunk(StreamChunk(reasoning = it)) }
        val tcs = message.optJSONArray("tool_calls")
        for (i in 0 until (tcs?.length() ?: 0)) {
            val tc = tcs?.optJSONObject(i) ?: continue
            val fn = tc.optJSONObject("function")
            onChunk(
                StreamChunk(
                    toolCall = ToolCallDelta(
                        index = i,
                        id = safeString(tc, "id").takeIf { it.isNotBlank() },
                        name = safeString(fn, "name").takeIf { it.isNotBlank() },
                        arguments = safeString(fn, "arguments").takeIf { it.isNotEmpty() }
                    )
                )
            )
        }
    }

    /**
     * Реальные токены из объекта usage финального чанка. Провайдер присылает его
     * с пустым choices, поэтому разбираем usage до проверки choices.
     */
    private fun parseUsage(obj: JSONObject): StreamChunk? {
        val usage = obj.optJSONObject("usage") ?: return null
        // Единая нормализация кэша: prompt_tokens_details.cached_tokens,
        // input_tokens_details.cached_tokens, flat cached_tokens, cache_read_input_tokens,
        // prompt_cache_hit_tokens и cache write/creation поля.
        val normalized = com.example.subq_code.data.PromptCachePolicy.normalizeUsage(usage)
            ?: return null
        return StreamChunk(
            promptTokens = normalized.promptTokens.takeIf { it > 0 },
            cachedTokens = normalized.cachedTokens.takeIf { it > 0 },
            cacheWriteTokens = normalized.cacheWriteTokens.takeIf { it > 0 },
            completionTokens = normalized.completionTokens.takeIf { it > 0 },
            totalTokens = normalized.totalTokens.takeIf { it > 0 },
            costUsd = normalized.costUsd.takeIf { it > 0.0 }
        )
    }

    private fun parseChunk(obj: JSONObject): StreamChunk? {
        val usageChunk = parseUsage(obj)
        val choice = obj.optJSONArray("choices")?.optJSONObject(0) ?: return usageChunk
        val delta = choice.optJSONObject("delta") ?: JSONObject()
        val content = safeString(delta, "content").takeIf { it.isNotEmpty() }
        val reasoning = safeString(delta, "reasoning_content")
            .ifEmpty { safeString(delta, "reasoning") }
            .takeIf { it.isNotEmpty() }
        val tcArr = delta.optJSONArray("tool_calls")
        var toolDelta: ToolCallDelta? = null
        if (tcArr != null && tcArr.length() > 0) {
            val tc = tcArr.optJSONObject(0)
            if (tc != null) {
                val fn = tc.optJSONObject("function")
                toolDelta = ToolCallDelta(
                    index = tc.optInt("index", 0),
                    id = safeString(tc, "id").takeIf { it.isNotBlank() },
                    name = safeString(fn, "name").takeIf { it.isNotBlank() },
                    arguments = safeString(fn, "arguments").takeIf { it.isNotEmpty() }
                )
            }
        }
        return if (content == null && reasoning == null && toolDelta == null) {
            usageChunk
        } else {
            StreamChunk(
                content = content,
                reasoning = reasoning,
                toolCall = toolDelta,
                promptTokens = usageChunk?.promptTokens,
                cachedTokens = usageChunk?.cachedTokens,
                cacheWriteTokens = usageChunk?.cacheWriteTokens,
                completionTokens = usageChunk?.completionTokens,
                totalTokens = usageChunk?.totalTokens,
                costUsd = usageChunk?.costUsd
            )
        }
    }

    /**
     * Reasoning-модели (семейство subq-*, *reasoner*) принимают только
     * temperature = 1.0, иначе API отвечает HTTP 400 unsupported_value.
     */
    private fun temperatureFor(model: String): Double {
        val id = model.lowercase()
        val reasoning = id.startsWith("subq-") || "reasoner" in id || "reasoning" in id
        return if (reasoning) 1.0 else 0.3
    }

    /**
     * Рекомендуемые заголовки OpenRouter для статистики и маршрутизации:
     * HTTP-Referer и X-Title. Другим провайдерам они не отправляются.
     */
    private fun Request.Builder.openRouterHeaders(url: String): Request.Builder {
        if (!url.contains("openrouter.ai", ignoreCase = true)) return this
        return header("HTTP-Referer", "https://github.com")
            .header("X-Title", "Falke Code")
    }

    private fun endpoint(baseUrl: String): String {
        val trimmed = normalizeBaseUrl(baseUrl)
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Некорректный Base URL: укажите адрес вида https://api.example.com/v1"
        }
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    /**
     * RouterAI в настройках указывается как https://routerai.ru, а его официальный
     * API (routerai.ru/docs) живёт под /api/v1: добавляем префикс автоматически.
     * Kosareva Cloud указывается как https://kosareva.cloud, а API живёт под /v1
     * (GET https://kosareva.cloud/v1/models).
     */
    internal fun normalizeBaseUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return when {
            trimmed.equals("https://routerai.ru", ignoreCase = true) ||
                trimmed.equals("http://routerai.ru", ignoreCase = true) ->
                "$trimmed/api/v1"

            trimmed.equals("https://kosareva.cloud", ignoreCase = true) ||
                trimmed.equals("http://kosareva.cloud", ignoreCase = true) ->
                "$trimmed/v1"

            else -> trimmed
        }
    }

    /**
     * Потоковый разбор ответа /models: целиком JSON в строку не читаем, чтобы
     * на устройстве с малым объёмом ОЗУ не поймать OutOfMemoryError.
     */
    private fun readModelsStream(reader: JsonReader, into: MutableList<RemoteModel>) {
        reader.beginObject()
        while (reader.hasNext()) {
            if (reader.nextName() == "data" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                reader.beginArray()
                while (reader.hasNext()) readModelObject(reader)?.let(into::add)
                reader.endArray()
            } else {
                reader.skipValue()
            }
        }
        reader.endObject()
    }

    /** Одна модель каталога: id и реальная длина контекста, остальные поля пропускаем. */
    private fun readModelObject(reader: JsonReader): RemoteModel? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        reader.beginObject()
        var id = ""
        var context = 0
        var pricing: com.example.subq_code.data.ModelPricing? = null
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "id" -> id = readScalar(reader)
                "context_length", "max_context_length", "input_token_limit",
                "max_input_tokens", "max_tokens" ->
                    context = maxOf(context, readScalar(reader).toLongOrNull()
                        ?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt() ?: 0)

                "top_provider" -> context = maxOf(context, readTopProviderContext(reader))
                // Приоритет 2: цены провайдера прямо из каталога /v1/models.
                "pricing" -> pricing = readPricing(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return if (id.isBlank()) {
            null
        } else {
            RemoteModel(
                id = id,
                contextLength = context,
                pricing = pricing,
                free = com.example.subq_code.data.isFreeModel(id, pricing)
            )
        }
    }

    /**
     * Блок pricing модели: prompt, completion, input_cache_read, input_cache_write.
     * OpenRouter и большинство шлюзов отдают цену за один токен, некоторые
     * провайдеры уже за 1M: маленькие значения пересчитываем на 1M токенов.
     */
    private fun readPricing(reader: JsonReader): com.example.subq_code.data.ModelPricing? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var prompt = 0.0
        var completion = 0.0
        var cacheRead = 0.0
        var cacheWrite = 0.0
        var seen = 0
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "prompt" -> {
                    prompt = readScalar(reader).toDoubleOrNull() ?: 0.0
                    seen++
                }

                "completion" -> {
                    completion = readScalar(reader).toDoubleOrNull() ?: 0.0
                    seen++
                }

                "input_cache_read", "cache_read" -> {
                    cacheRead = readScalar(reader).toDoubleOrNull() ?: 0.0
                    seen++
                }

                "input_cache_write", "cache_write" -> {
                    cacheWrite = readScalar(reader).toDoubleOrNull() ?: 0.0
                    seen++
                }

                else -> reader.skipValue()
            }
        }
        reader.endObject()
        // Нули сохраняем осознанно: именно так бесплатные модели и распознаются.
        if (seen == 0) return null
        return com.example.subq_code.data.ModelPricing(
            inputPerMillion = perMillion(prompt),
            outputPerMillion = perMillion(completion),
            cacheReadPerMillion = perMillion(cacheRead),
            cacheWritePerMillion = perMillion(cacheWrite)
        )
    }

    private fun perMillion(value: Double): Double = when {
        value <= 0.0 -> 0.0
        // Цена за токен (например 5e-7) → за 1M; цена за 1M остаётся как есть.
        value < 0.01 -> value * 1_000_000.0
        else -> value
    }

    private fun readTopProviderContext(reader: JsonReader): Int {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return 0
        }
        reader.beginObject()
        var context = 0
        while (reader.hasNext()) {
            if (reader.nextName() == "context_length") {
                context = readScalar(reader).toLongOrNull()
                    ?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt() ?: 0
            } else {
                reader.skipValue()
            }
        }
        reader.endObject()
        return context
    }

    /** Скалярное значение как строка: строка, число или bool; null и объекты пропускаем. */
    private fun readScalar(reader: JsonReader): String = when (reader.peek()) {
        JsonToken.STRING, JsonToken.NUMBER -> reader.nextString()
        JsonToken.BOOLEAN -> reader.nextBoolean().toString()
        else -> {
            reader.skipValue()
            ""
        }
    }

    private fun modelsEndpoint(baseUrl: String): String {
        val trimmed = normalizeBaseUrl(baseUrl)
        require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            "Некорректный Base URL: укажите адрес вида https://api.example.com/v1"
        }
        return when {
            trimmed.endsWith("/models") -> trimmed
            trimmed.endsWith("/chat/completions") -> trimmed.removeSuffix("/chat/completions") + "/models"
            else -> "$trimmed/models"
        }
    }

    private fun parseRetryAfter(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        value.trim().toLongOrNull()?.let { return (it * 1000L).coerceIn(1000L, 60_000L) }
        return runCatching {
            val date = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(value)
            ((date?.time ?: 0L) - System.currentTimeMillis()).coerceIn(1000L, 60_000L)
        }.getOrNull()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val USER_AGENT = "FalkeCode/4.0 (Android; personal AI agent) OkHttp/4.12.1"
    }
}
