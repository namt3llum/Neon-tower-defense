package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.game.model.AiDifficulty
import com.example.game.model.BattleMap
import com.example.game.model.MatchOutcome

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
    val playedAtMillis: Long = System.currentTimeMillis(),
    val outcomeName: String = if (isVictory) MatchOutcome.VICTORY.name else MatchOutcome.DEFEAT.name,
    val roundsReached: Int = 1,
    val passiveGoldEarned: Int = 0,
    val bountyGoldEarned: Int = 0,
    val mapName: String = BattleMap.KINGSROAD_CROSSING.name
) {
    val difficulty: AiDifficulty
        get() = AiDifficulty.entries.firstOrNull { it.name == difficultyName } ?: AiDifficulty.EASY

    val outcome: MatchOutcome
        get() = MatchOutcome.entries.firstOrNull { it.name == outcomeName }
            ?: if (isVictory) MatchOutcome.VICTORY else MatchOutcome.DEFEAT

    val map: BattleMap
        get() = BattleMap.entries.firstOrNull { it.name == mapName } ?: BattleMap.KINGSROAD_CROSSING
}
