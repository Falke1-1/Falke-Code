package com.example.subq_code

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.subq_code.data.AppDatabase
import java.lang.reflect.Proxy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Миграция 2 -> 3 выполняется через SupportSQLiteDatabase, поэтому на JVM её
 * можно проверить прокси-объектом, который записывает все execSQL-запросы.
 */
class RoomMigrationTest {

    private class SqlRecorder {
        val statements = mutableListOf<String>()

        fun database(): SupportSQLiteDatabase = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") {
                statements.add(args?.firstOrNull()?.toString().orEmpty())
            }
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase
    }

    @Test
    fun migration2To3CreatesNewTablesWithoutDroppingOldData() {
        val recorder = SqlRecorder()
        AppDatabase.MIGRATION_2_3.migrate(recorder.database())

        val sql = recorder.statements.joinToString("\n").uppercase()
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `REQUEST_TELEMETRY`"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `MCP_SERVERS`"))
        assertTrue(sql.contains("CREATE UNIQUE INDEX"))
        // Старые чаты и сообщения не должны пересоздаваться.
        assertFalse(sql.contains("DROP TABLE"))
        assertFalse(sql.contains("MESSAGES"))
        assertFalse(sql.contains("CHATS"))
    }

    @Test
    fun migration3To4AddsCostColumnsWithoutDroppingData() {
        val recorder = SqlRecorder()
        AppDatabase.MIGRATION_3_4.migrate(recorder.database())

        val sql = recorder.statements.joinToString("\n")
        assertTrue(sql.contains("cacheWriteTokens"))
        assertTrue(sql.contains("contextLayers"))
        assertTrue(recorder.statements.all { it.uppercase().startsWith("ALTER TABLE") })
        assertFalse(sql.uppercase().contains("DROP TABLE"))
    }

    @Test
    fun migration4To5AddsApiCostAndModelPricingWithoutDroppingData() {
        val recorder = SqlRecorder()
        AppDatabase.MIGRATION_4_5.migrate(recorder.database())

        val sql = recorder.statements.joinToString("\n")
        assertTrue(sql.contains("apiCostUsd"))
        listOf("promptPerM", "completionPerM", "cacheReadPerM", "cacheWritePerM").forEach { column ->
            assertTrue("нет колонки $column", sql.contains(column))
        }
        assertTrue(recorder.statements.all { it.uppercase().startsWith("ALTER TABLE") })
        assertFalse(sql.uppercase().contains("DROP TABLE"))
    }

    @Test
    fun migration5To6AddsPinnedToChatsWithoutDroppingData() {
        val recorder = SqlRecorder()
        AppDatabase.MIGRATION_5_6.migrate(recorder.database())

        val sql = recorder.statements.joinToString("\n")
        assertTrue(sql.contains("ALTER TABLE `chats` ADD COLUMN `pinned` INTEGER NOT NULL DEFAULT 0"))
        assertTrue(recorder.statements.all { it.trim().uppercase().startsWith("ALTER TABLE") })
        assertFalse(sql.uppercase().contains("DROP TABLE"))
        assertFalse(sql.uppercase().contains("DELETE"))
    }

    @Test
    fun telemetryTableHasAllReportedColumns() {
        val recorder = SqlRecorder()
        AppDatabase.MIGRATION_2_3.migrate(recorder.database())

        val sql = recorder.statements.joinToString("\n")
        listOf(
            "chatId", "providerId", "model", "createdAt", "inputTokens", "cachedTokens",
            "outputTokens", "outputTps", "effectiveTps", "ttftMs", "generationMs",
            "apiMs", "toolMs", "toolCalls", "toolFailures", "status"
        ).forEach { column ->
            assertTrue("нет колонки $column", sql.contains("`$column`"))
        }
    }
}
