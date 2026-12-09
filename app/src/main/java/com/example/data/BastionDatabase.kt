package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MatchRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BastionDatabase : RoomDatabase() {
    abstract fun matchRecordDao(): MatchRecordDao

    companion object {
        @Volatile
        private var instance: BastionDatabase? = null

        fun getInstance(context: Context): BastionDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BastionDatabase::class.java,
                    "bastion_duel.db"
                ).build().also { instance = it }
            }
        }
    }
}
