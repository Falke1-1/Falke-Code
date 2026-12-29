package com.example.subq_code.mcp

import android.util.Log
import com.example.subq_code.data.McpServerEntity
import com.example.subq_code.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Удалённый MCP-инструмент, уже привязанный к своему серверу. */
data class McpRemoteTool(
    val server: McpServerEntity,
    val toolName: String,
    val namespacedName: String,
    val description: String,
    val inputSchema: JSONObject?,
    val mutating: Boolean
)

/** Снимок MCP на старт хода: список инструментов и id сессий по серверам. */
data class McpSession(
    val tools: List<McpRemoteTool> = emptyList(),
    val sessionIds: Map<Long, String> = emptyMap(),
    val errors: List<String> = emptyList()
) {
    val byName: Map<String, McpRemoteTool> = tools.associateBy { it.namespacedName }

    /** JSONArray описаний для запроса модели; порядок детерминированный. */
    fun toolDefinitions(): JSONArray = JSONArray().apply {
        tools.sortedBy { it.namespacedName }.forEach { tool ->
            put(
                JSONObject().apply {
                    put("type", "function")
                    put(
                        "function",
                        JSONObject().apply {
                            put("name", tool.namespacedName)
                            put("description", tool.description.take(600))
                            put(
                                "parameters",
                                tool.inputSchema ?: JSONObject().apply {
                                    put("type", "object")
                                    put("properties", JSONObject())
                                }
                            )
                        }
                    )
                }
            )
        }
    }
}

/**
 * Клиент удалённых MCP-серверов (Streamable HTTP / SSE поверх HTTPS).
 * Токены берутся из Keystore-хранилища и никогда не логируются; каждый
 * запрос ограничен жёстким таймаутом 30 секунд.
 */
class McpClient(private val settings: SettingsStore) {

    private val client = com.example.subq_code.network.HttpConnectionPool.shared.newBuilder()
        .connectTimeout(McpNaming.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(McpNaming.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .writeTimeout(McpNaming.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(McpNaming.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /** Открывает сессии всех включённых серверов и собирает их инструменты. */
    suspend fun openSession(servers: List<McpServerEntity>): McpSession =
        withContext(Dispatchers.IO) {
            val tools = mutableListOf<McpRemoteTool>()
            val sessionIds = mutableMapOf<Long, String>()
            val errors = mutableListOf<String>()
            servers.forEach { server ->
                runCatching {
                    val sessionId = initialize(server)
                    if (sessionId != null) sessionIds[server.id] = sessionId
                    notifyInitialized(server, sessionId)
                    listTools(server, sessionId).forEach { tool ->
                        tools += tool
                    }
                }.onFailure { error ->
                    Log.w(TAG, "MCP ${server.name}: ${error.message ?: "ошибка"}")
                    errors += "${server.name}: ${error.message ?: "ошибка подключения"}"
                }
            }
            // Одинаковые имена (например, два сервера с tool "search") детерминированно разводим.
            val seen = mutableSetOf<String>()
            val unique = tools.sortedBy { it.namespacedName }.filter { tool ->
                if (seen.add(tool.namespacedName)) true
                else {
                    errors += "${tool.server.name}: имя ${tool.namespacedName} уже занято"
                    false
                }
            }
            McpSession(tools = unique, sessionIds = sessionIds, errors = errors)
        }

    /** Вызов MCP-инструмента; текст результата уходит модели как tool_result. */
    suspend fun callTool(
        server: McpServerEntity,
        sessionId: String?,
        toolName: String,
        argumentsJson: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val arguments = runCatching { JSONObject(argumentsJson) }.getOrDefault(JSONObject())
            val body = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", nextId())
                put("method", "tools/call")
                put("params", JSONObject().apply {
                    put("name", toolName)
                    put("arguments", arguments)
                })
            }
            val response = post(server, body, sessionId)
            val json = extractJsonRpc(response)
            val error = json?.optJSONObject("error")
            if (error != null) {
                return@withContext "Ошибка MCP ${server.name}: ${error.optString("message").take(500)}"
            }
            val result = json?.optJSONObject("result")
                ?: return@withContext "Ошибка MCP ${server.name}: пустой ответ"
            val isError = result.optBoolean("isError", false)
            val text = result.optJSONArray("content")?.let { content ->
                (0 until content.length()).mapNotNull { index ->
                    val item = content.optJSONObject(index) ?: return@mapNotNull null
                    when (item.optString("type")) {
                        "text" -> item.optString("text")
                        "image" -> "[изображение]"
                        else -> item.optString("text").takeIf { it.isNotBlank() }
                    }
                }.joinToString("\n")
            }.orEmpty()
            val fallback = if (text.isBlank()) result.toString().take(4000) else text.take(20000)
            if (isError) "Ошибка MCP ${server.name}: $fallback" else fallback
        } catch (e: IOException) {
            "Ошибка MCP ${server.name}: сеть или таймаут (${e.message ?: "нет соединения"})"
        } catch (e: Exception) {
            "Ошибка MCP ${server.name}: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun initialize(server: McpServerEntity): String? {
        val body = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", nextId())
            put("method", "initialize")
            put("params", JSONObject().apply {
                put("protocolVersion", PROTOCOL_VERSION)
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().apply {
                    put("name", "Falke Code")
                    put("version", "3.9.0")
                })
            })
        }
        val (sessionId, text) = postWithSession(server, body, null)
        val json = extractJsonRpc(text)
            ?: throw IOException("некорректный ответ initialize")
        if (json.has("error")) throw IOException(json.optJSONObject("error")?.optString("message"))
        return sessionId
    }

    private fun notifyInitialized(server: McpServerEntity, sessionId: String?) {
        val body = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("method", "notifications/initialized")
        }
        runCatching { post(server, body, sessionId) }
    }

    private fun listTools(server: McpServerEntity, sessionId: String?): List<McpRemoteTool> {
        val body = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", nextId())
            put("method", "tools/list")
            put("params", JSONObject())
        }
        val json = extractJsonRpc(post(server, body, sessionId))
            ?: throw IOException("некорректный ответ tools/list")
        json.optJSONObject("error")?.let {
            throw IOException(it.optString("message").take(300))
        }
        val array = json.optJSONObject("result")?.optJSONArray("tools") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").trim()
            if (name.isEmpty()) return@mapNotNull null
            val annotations = item.optJSONObject("annotations")
            McpRemoteTool(
                server = server,
                toolName = name,
                namespacedName = McpNaming.toolName(server.name, name),
                description = item.optString("description").ifBlank { "MCP-инструмент $name" },
                inputSchema = item.optJSONObject("inputSchema"),
                mutating = isMutating(name, annotations)
            )
        }
    }

    private fun isMutating(name: String, annotations: JSONObject?): Boolean {
        if (annotations != null) {
            if (annotations.has("readOnlyHint") && annotations.optBoolean("readOnlyHint")) return false
            if (annotations.has("destructiveHint") && annotations.optBoolean("destructiveHint")) return true
        }
        val id = name.lowercase()
        return MUTATING_PREFIXES.any { id.startsWith(it) } || MUTATING_WORDS.any { it in id }
    }

    private fun post(server: McpServerEntity, body: JSONObject, sessionId: String?): String =
        postWithSession(server, body, sessionId).second

    private fun postWithSession(
        server: McpServerEntity,
        body: JSONObject,
        sessionId: String?
    ): Pair<String?, String> {
        val url = server.url.trim()
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "URL MCP должен начинаться с https://"
        }
        val builder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .header("User-Agent", "FalkeCode/4.0 (Android; MCP client)")
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
        if (sessionId != null) builder.header("Mcp-Session-Id", sessionId)
        // Токен читается из Keystore-хранилища и уходит только в заголовок запроса.
        settings.mcpToken(server.name).takeIf { it.isNotEmpty() }?.let { token ->
            builder.header(server.authHeader.ifBlank { "Authorization" }, token)
        }
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            return response.header("Mcp-Session-Id") to text
        }
    }

    /** Streamable HTTP отвечает либо JSON, либо SSE-потоком data: строк. */
    private fun extractJsonRpc(text: String): JSONObject? {
        if (text.isBlank()) return null
        runCatching { return JSONObject(text) }
        val dataLines = text.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.isNotEmpty() && it != "[DONE]" }
            .toList()
        for (line in dataLines.asReversed()) {
            runCatching { return JSONObject(line) }
        }
        return null
    }

    private var requestId = 0L
    private fun nextId(): Long = ++requestId

    companion object {
        private const val TAG = "FalkeMCP"
        private const val PROTOCOL_VERSION = "2025-03-26"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val MUTATING_PREFIXES = listOf(
            "create", "update", "delete", "remove", "write", "edit", "send", "post",
            "put", "patch", "execute", "run", "insert", "upload", "merge", "close"
        )
        private val MUTATING_WORDS = listOf("create", "update", "delete", "write")
    }
}
