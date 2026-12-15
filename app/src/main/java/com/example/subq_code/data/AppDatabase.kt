package com.example.subq_code.data

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ChatEntity::class, MessageEntity::class, CachedModelEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun modelCacheDao(): ModelCacheDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** v3.5.1 добавила реальный лимит контекста к кэшу моделей: сохраняем данные, не стирая базу. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_models ADD COLUMN contextLength INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

        /** Если файловая база не открылась (повреждение/права), работаем на in-memory базе. */
        private fun build(context: Context): AppDatabase = runCatching {
            Room.databaseBuilder(context, AppDatabase::class.java, "subq_code.db")
                .addMigrations(MIGRATION_1_2)
                .build()
        }.getOrElse { error ->
            Log.e("SubQDatabase", "Не удалось открыть базу, использую in-memory", error)
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        }
    }
}
