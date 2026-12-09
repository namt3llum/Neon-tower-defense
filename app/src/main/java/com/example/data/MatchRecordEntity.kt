package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.game.model.AiDifficulty

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val difficultyName: String,
    val isVictory: Boolean,
    val durationSeconds: Int,
    val playerRemainingHp: Int,
    val peakIncome: Int,
    val troopsSummoned: Int,
    val towersBuilt: Int,
    val playedAtMillis: Long = System.currentTimeMillis()
) {
    val difficulty: AiDifficulty
        get() = AiDifficulty.entries.firstOrNull { it.name == difficultyName } ?: AiDifficulty.EASY
}
