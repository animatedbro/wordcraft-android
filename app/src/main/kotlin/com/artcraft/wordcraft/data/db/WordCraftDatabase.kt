package com.artcraft.wordcraft.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RecentDocEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WordCraftDatabase : RoomDatabase() {
    abstract fun recentDocDao(): RecentDocDao

    companion object {
        fun build(context: Context): WordCraftDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                WordCraftDatabase::class.java,
                "wordcraft.db"
            ).build()
    }
}
