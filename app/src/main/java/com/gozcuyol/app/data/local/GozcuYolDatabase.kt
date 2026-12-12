package com.gozcuyol.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DriveSessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GozcuYolDatabase : RoomDatabase() {

    abstract fun driveSessionDao(): DriveSessionDao

    companion object {
        @Volatile
        private var instance: GozcuYolDatabase? = null

        fun getInstance(context: Context): GozcuYolDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GozcuYolDatabase::class.java,
                    "gozcuyol.db"
                ).build().also { instance = it }
            }
        }
    }
}
