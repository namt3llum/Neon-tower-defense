package com.example.data

import com.example.game.model.AiDifficulty
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class CareerStats(
    val totalMatches: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRatePercent: Int = 0,
    val bestWinStreak: Int = 0,
    val currentWinStreak: Int = 0,
    val highestEco: Int = 0,
    val winsByDifficulty: Map<AiDifficulty, Int> = emptyMap(),
    val draws: Int = 0
)

class MatchRepository(private val dao: MatchRecordDao) {

    val allRecords: Flow<List<MatchRecordEntity>> = dao.observeAllRecords()

    val careerStats: Flow<CareerStats> = allRecords.map { records ->
        computeStats(records)
    }

    suspend fun recordMatch(summary: MatchSummary) {
        dao.insertRecord(
            MatchRecordEntity(
                difficultyName = summary.difficulty.name,
                isVictory = summary.isVictory,
                durationSeconds = summary.durationSeconds,
                playerRemainingHp = summary.playerRemainingHp,
                peakIncome = summary.playerPeakIncome,
                troopsSummoned = summary.playerTroopsSent,
                towersBuilt = summary.playerTowersBuilt,
                outcomeName = summary.outcome.name,
                roundsReached = summary.roundsReached,
                passiveGoldEarned = summary.playerPassiveGold,
                bountyGoldEarned = summary.playerBountyGold
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }

    companion object {
        fun computeStats(records: List<MatchRecordEntity>): CareerStats {
            if (records.isEmpty()) return CareerStats()
            val total = records.size
            val wins = records.count { it.outcome == MatchOutcome.VICTORY }
            val draws = records.count { it.outcome == MatchOutcome.DRAW }
            val losses = records.count { it.outcome == MatchOutcome.DEFEAT }
            val winRate = ((wins * 100f) / total).toInt()

            var bestStreak = 0
            var running = 0
            // Iterate chronologically oldest -> newest for accurate streak calculation
            records.asReversed().forEach { rec ->
                if (rec.outcome == MatchOutcome.VICTORY) {
                    running++
                    if (running > bestStreak) bestStreak = running
                } else {
                    // Both defeats and draws reset the active win streak
                    running = 0
                }
            }
            val currentStreak = running
            val highestEco = records.maxOfOrNull { it.peakIncome } ?: 0
            val byDiff = AiDifficulty.entries.associateWith { diff ->
                records.count { it.outcome == MatchOutcome.VICTORY && it.difficulty == diff }
            }

            return CareerStats(
                totalMatches = total,
                wins = wins,
                losses = losses,
                winRatePercent = winRate,
                bestWinStreak = bestStreak,
                currentWinStreak = currentStreak,
                highestEco = highestEco,
                winsByDifficulty = byDiff,
                draws = draws
            )
        }
    }
}
