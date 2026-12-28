package com.komikreader.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ComicEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ComicDatabase : RoomDatabase() {
    abstract fun comicDao(): ComicDao

    companion object {
        @Volatile
        private var INSTANCE: ComicDatabase? = null

        fun getInstance(context: Context): ComicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ComicDatabase::class.java,
                    "komik_reader.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
