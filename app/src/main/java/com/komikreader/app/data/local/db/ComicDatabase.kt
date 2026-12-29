package com.komikreader.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ComicEntity::class, ReadHistoryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class ComicDatabase : RoomDatabase() {
    abstract fun comicDao(): ComicDao
    abstract fun readHistoryDao(): ReadHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ComicDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `read_history` (
                        `comicId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `uriString` TEXT NOT NULL,
                        `coverEntryName` TEXT,
                        `pageIndex` INTEGER NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `readAt` INTEGER NOT NULL,
                        PRIMARY KEY(`comicId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE comics ADD COLUMN coverUrl TEXT")
                db.execSQL("ALTER TABLE read_history ADD COLUMN coverUrl TEXT")
            }
        }

        fun getInstance(context: Context): ComicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ComicDatabase::class.java,
                    "komik_reader.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
