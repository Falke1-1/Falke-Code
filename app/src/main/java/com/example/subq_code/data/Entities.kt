package com.example.subq_code.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val projectName: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Закреплённый чат всегда показывается вверху списка истории. */
    val pinned: Boolean = false
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("chatId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: Long,
    val role: String,
    val content: String,
    val reasoning: String = "",
    val toolName: String? = null,
    val toolArgs: String? = null,
    val toolResult: String? = null,
    val toolCallsJson: String? = null,
    val toolCallId: String? = null,
    val createdAt: Long
)

@Entity(tableName = "cached_models")
data class CachedModelEntity(
    @PrimaryKey val modelId: String,
    val providerId: String,
    val label: String,
    val cachedAt: Long,
    val contextLength: Int = 0,
    /** Цены из /v1/models провайдера, USD за 1M токенов (0 — провайдер не прислал). */
    val promptPerM: Double = 0.0,
    val completionPerM: Double = 0.0,
    val cacheReadPerM: Double = 0.0,
    val cacheWritePerM: Double = 0.0
) {
    fun pricing(): ModelPricing = ModelPricing(
        inputPerMillion = promptPerM,
        outputPerMillion = completionPerM,
        cacheReadPerMillion = cacheReadPerM,
        cacheWritePerMillion = cacheWritePerM
    )
}

/**
 * Детальная телеметрия одного запроса к модели: токены (включая попадание в
 * Prefix Cache), скорости, TTFT и время API против времени инструментов.
 * Таблица не связана внешним ключом с чатами: удаление чата не должно стирать
 * статистику расхода и времени.
 */
@Entity(tableName = "request_telemetry")
data class RequestTelemetryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: Long? = null,
    val createdAt: Long,
    val providerId: String,
    val model: String,
    val inputTokens: Int = 0,
    val cachedTokens: Int = 0,
    /** Токены, записанные в Prefix Cache (billed отдельно у части провайдеров). */
    val cacheWriteTokens: Int = 0,
    val outputTokens: Int = 0,
    /** Скорость вывода: выходные токены / время генерации после первого токена. */
    val outputTps: Double = 0.0,
    /** Эффективная скорость: выходные токены / (TTFT + генерация). */
    val effectiveTps: Double = 0.0,
    val ttftMs: Long = 0,
    val generationMs: Long = 0,
    val apiMs: Long = 0,
    val toolMs: Long = 0,
    val toolCalls: Int = 0,
    val toolFailures: Int = 0,
    val status: String = "ok",
    /** Слои контекста на момент запроса: "MESSAGES=123;SYSTEM_PROMPT=456;…". */
    val contextLayers: String = "",
    /** Точная стоимость от провайдера (usage.cost), USD; 0 означает «не пришла». */
    val apiCostUsd: Double = 0.0
)

/**
 * Удалённый MCP-сервер. Токен и заголовки авторизации здесь НЕ хранятся:
 * они лежат в EncryptedSharedPreferences под ключом имени сервера.
 */
@Entity(
    tableName = "mcp_servers",
    indices = [Index(value = ["name"], unique = true)]
)
data class McpServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    /** "http" (Streamable HTTP) или "sse" (legacy SSE). */
    val transport: String = "http",
    /** Имя заголовка авторизации, например Authorization или X-Api-Key. */
    val authHeader: String = "Authorization",
    val enabled: Boolean = true,
    val createdAt: Long
)
