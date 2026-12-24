package com.example.subq_code.data

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        CachedModelEntity::class,
        RequestTelemetryEntity::class,
        McpServerEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun modelCacheDao(): ModelCacheDao
    abstract fun telemetryDao(): TelemetryDao
    abstract fun mcpServerDao(): McpServerDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** v3.5.1 добавила реальный лимит контекста к кэшу моделей: сохраняем данные, не стирая базу. */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_models ADD COLUMN contextLength INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v3.9.0: телеметрия запросов и удалённые MCP-серверы. Только CREATE TABLE
         * и CREATE INDEX — существующие чаты, сообщения и кэш моделей не трогаются.
         */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `request_telemetry` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`chatId` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`providerId` TEXT NOT NULL, " +
                        "`model` TEXT NOT NULL, " +
                        "`inputTokens` INTEGER NOT NULL, " +
                        "`cachedTokens` INTEGER NOT NULL, " +
                        "`outputTokens` INTEGER NOT NULL, " +
                        "`outputTps` REAL NOT NULL, " +
                        "`effectiveTps` REAL NOT NULL, " +
                        "`ttftMs` INTEGER NOT NULL, " +
                        "`generationMs` INTEGER NOT NULL, " +
                        "`apiMs` INTEGER NOT NULL, " +
                        "`toolMs` INTEGER NOT NULL, " +
                        "`toolCalls` INTEGER NOT NULL, " +
                        "`toolFailures` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mcp_servers` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "`transport` TEXT NOT NULL, " +
                        "`authHeader` TEXT NOT NULL, " +
                        "`enabled` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_mcp_servers_name` ON `mcp_servers` (`name`)"
                )
            }
        }

        /**
         * v4.0: детализация стоимости и слоёв контекста в телеметрии. Только
         * ADD COLUMN с дефолтами — история запросов, чаты и сообщения сохраняются.
         */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `request_telemetry` ADD COLUMN `cacheWriteTokens` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `request_telemetry` ADD COLUMN `contextLayers` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        /**
         * v4.0: точная стоимость из usage.cost и цены моделей из /v1/models.
         * Только ADD COLUMN с дефолтами — чаты, история и ключи не трогаются.
         */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `request_telemetry` ADD COLUMN `apiCostUsd` REAL NOT NULL DEFAULT 0"
                )
                listOf("promptPerM", "completionPerM", "cacheReadPerM", "cacheWritePerM")
                    .forEach { column ->
                        db.execSQL(
                            "ALTER TABLE `cached_models` ADD COLUMN `$column` REAL NOT NULL DEFAULT 0"
                        )
                    }
            }
        }

        /**
         * v4.2: закрепление чатов. Только ADD COLUMN с дефолтом 0 —
         * все существующие чаты, сообщения и настройки сохраняются.
         */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `chats` ADD COLUMN `pinned` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

        /** Если файловая база не открылась (повреждение/права), работаем на in-memory базе. */
        private fun build(context: Context): AppDatabase = runCatching {
            Room.databaseBuilder(context, AppDatabase::class.java, "subq_code.db")
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6
                )
                .build()
        }.getOrElse { error ->
            Log.e("FalkeDatabase", "Не удалось открыть базу, использую in-memory", error)
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        }
    }
}
