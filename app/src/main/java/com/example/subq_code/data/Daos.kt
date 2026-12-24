package com.example.subq_code.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY pinned DESC, updatedAt DESC")
    fun observeChats(): Flow<List<ChatEntity>>

    @Query("UPDATE chats SET pinned = :pinned WHERE id = :chatId")
    suspend fun setPinned(chatId: Long, pinned: Boolean)

    @Query("SELECT * FROM chats WHERE id = :chatId")
    suspend fun getChat(chatId: Long): ChatEntity?

    @Insert
    suspend fun insertChat(chat: ChatEntity): Long

    @Query("UPDATE chats SET title = :title, updatedAt = :updatedAt WHERE id = :chatId")
    suspend fun updateChat(chatId: Long, title: String, updatedAt: Long)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: Long)

    /** Миграция бренда: старые дефолтные имена проектов сливаются в единый Falke Code. */
    @Query("UPDATE chats SET projectName = :to WHERE projectName IN (:from)")
    suspend fun renameProjects(from: List<String>, to: String): Int
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(chatId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessages(chatId: Long): List<MessageEntity>

    @Insert
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET content = :content WHERE id = :id")
    suspend fun updateMessageContent(id: Long, content: String)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun deleteMessages(chatId: Long)

    @Query("DELETE FROM messages WHERE id IN (:ids)")
    suspend fun deleteMessagesByIds(ids: List<Long>)
}

@Dao
interface ModelCacheDao {
    @Query("SELECT * FROM cached_models WHERE providerId = :providerId ORDER BY modelId ASC")
    suspend fun getModels(providerId: String): List<CachedModelEntity>

    /** Все кэшированные модели: из них собирается карта цен providerId|modelId. */
    @Query("SELECT * FROM cached_models")
    suspend fun getAll(): List<CachedModelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(models: List<CachedModelEntity>)

    @Query("DELETE FROM cached_models WHERE providerId = :providerId")
    suspend fun clear(providerId: String)
}

@Dao
interface TelemetryDao {
    @Insert
    suspend fun insert(sample: RequestTelemetryEntity): Long

    @Query("SELECT * FROM request_telemetry ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<RequestTelemetryEntity>>

    @Query("SELECT * FROM request_telemetry ORDER BY createdAt ASC")
    suspend fun getAll(): List<RequestTelemetryEntity>

    @Query("DELETE FROM request_telemetry WHERE createdAt < :before")
    suspend fun pruneBefore(before: Long)

    @Query("DELETE FROM request_telemetry")
    suspend fun clear()
}

@Dao
interface McpServerDao {
    @Query("SELECT * FROM mcp_servers ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<McpServerEntity>>

    @Query("SELECT * FROM mcp_servers WHERE enabled = 1 ORDER BY name COLLATE NOCASE ASC")
    suspend fun getEnabled(): List<McpServerEntity>

    @Query("SELECT * FROM mcp_servers WHERE id = :id")
    suspend fun get(id: Long): McpServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(server: McpServerEntity): Long

    @Query("UPDATE mcp_servers SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM mcp_servers WHERE id = :id")
    suspend fun delete(id: Long)
}
