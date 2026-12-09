package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MatchRecordEntity::class],
    version = 3,
    exportSchema = false
)
abstract class BastionDatabase : RoomDatabase() {
    abstract fun matchRecordDao(): MatchRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE match_records ADD COLUMN outcomeName TEXT NOT NULL DEFAULT 'DEFEAT'"
                )
                db.execSQL(
                    "UPDATE match_records SET outcomeName = CASE WHEN isVictory != 0 THEN 'VICTORY' ELSE 'DEFEAT' END"
                )
                db.execSQL(
                    "ALTER TABLE match_records ADD COLUMN roundsReached INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE match_records ADD COLUMN passiveGoldEarned INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE match_records ADD COLUMN bountyGoldEarned INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE match_records ADD COLUMN mapName TEXT NOT NULL DEFAULT 'KINGSROAD_CROSSING'"
                )
            }
        }

        @Volatile
        private var instance: BastionDatabase? = null

        fun getInstance(context: Context): BastionDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BastionDatabase::class.java,
                    "bastion_duel.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
