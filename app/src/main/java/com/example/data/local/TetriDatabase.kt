package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalScoreEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TetriDatabase : RoomDatabase() {
    abstract fun localScoreDao(): LocalScoreDao

    companion object {
        @Volatile
        private var INSTANCE: TetriDatabase? = null

        fun getInstance(context: Context): TetriDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TetriDatabase::class.java,
                    "tetristack_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
