package com.example.data

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class CampaignMedal(
    val id: String,
    val title: String,
    val requirement: String,
    val unlocked: Boolean
)

data class CareerStats(
    val totalMatches: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRatePercent: Int = 0,
    val bestWinStreak: Int = 0,
    val currentWinStreak: Int = 0,
    val highestEco: Int = 0,
    val winsByDifficulty: Map<AiDifficulty, Int> = emptyMap(),
    val draws: Int = 0,
    val medals: List<CampaignMedal> = emptyList()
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
                bountyGoldEarned = summary.playerBountyGold,
                mapName = summary.map.name
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }

    companion object {
        const val MEDAL_FIRST_VICTORY = "first_victory"
        const val MEDAL_FLAWLESS_BASTION = "flawless_bastion"
        const val MEDAL_ECO_BARON = "eco_baron"
        const val MEDAL_OVERTIME_VICTOR = "overtime_victor"
        const val MEDAL_WARLORD_SLAYER = "warlord_slayer"
        const val MEDAL_SOVEREIGN_BANE = "sovereign_bane"
        const val MEDAL_MASTER_CARTOGRAPHER = "master_cartographer"

        fun computeMedals(records: List<MatchRecordEntity>): List<CampaignMedal> {
            val victories = records.filter { it.outcome == MatchOutcome.VICTORY }
            val wonMaps = victories.map { it.map }.toSet()
            return listOf(
                CampaignMedal(
                    id = MEDAL_FIRST_VICTORY,
                    title = "First Victory",
                    requirement = "Win 1+ match",
                    unlocked = victories.isNotEmpty()
                ),
                CampaignMedal(
                    id = MEDAL_FLAWLESS_BASTION,
                    title = "Flawless Bastion",
                    requirement = "Win with ${ArenaMapLayout.STARTING_CASTLE_HP}/${ArenaMapLayout.STARTING_CASTLE_HP} HP",
                    unlocked = victories.any { it.playerRemainingHp >= ArenaMapLayout.STARTING_CASTLE_HP }
                ),
                CampaignMedal(
                    id = MEDAL_ECO_BARON,
                    title = "Eco Baron",
                    requirement = "Reach 100+ Drop Eco",
                    unlocked = records.any { it.peakIncome >= 100 }
                ),
                CampaignMedal(
                    id = MEDAL_OVERTIME_VICTOR,
                    title = "Overtime Victor",
                    requirement = "Win in Round 11+",
                    unlocked = victories.any { it.roundsReached >= 11 }
                ),
                CampaignMedal(
                    id = MEDAL_WARLORD_SLAYER,
                    title = "Warlord Slayer",
                    requirement = "Defeat Malakor (Hard+)",
                    unlocked = victories.any { it.difficulty == AiDifficulty.HARD || it.difficulty == AiDifficulty.SOVEREIGN }
                ),
                CampaignMedal(
                    id = MEDAL_SOVEREIGN_BANE,
                    title = "Sovereign's Bane",
                    requirement = "Defeat Vaelen (Sovereign)",
                    unlocked = victories.any { it.difficulty == AiDifficulty.SOVEREIGN }
                ),
                CampaignMedal(
                    id = MEDAL_MASTER_CARTOGRAPHER,
                    title = "Master Cartographer",
                    requirement = "Win on all 3 Maps",
                    unlocked = BattleMap.entries.all { it in wonMaps }
                )
            )
        }

        fun computeStats(records: List<MatchRecordEntity>): CareerStats {
            val medals = computeMedals(records)
            if (records.isEmpty()) return CareerStats(medals = medals)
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
                draws = draws,
                medals = medals
            )
        }
    }
}
