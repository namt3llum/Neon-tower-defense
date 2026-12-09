package com.example

import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.engine.MatchCommand
import com.example.game.engine.MatchSimulation
import com.example.game.engine.TacticalAiCommander
import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.Side
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MatchSimulationTest {

    @Test
    fun summonTroop_spendsGold_raisesPassiveIncome_andSpawnsOnRivalLane() {
        val sim = MatchSimulation()
        val initial = sim.createInitialState(AiDifficulty.EASY)

        val after = sim.applyCommand(initial, MatchCommand.SummonTroop(Side.PLAYER, TroopType.GOBLIN_RAIDER))

        assertEquals(initial.player.gold - TroopType.GOBLIN_RAIDER.cost, after.player.gold)
        assertEquals(initial.player.incomePerTick + TroopType.GOBLIN_RAIDER.incomeBonus, after.player.incomePerTick)
        assertEquals(1, after.player.totalTroopsSent)
        assertEquals(1, after.rival.troops.size)
        assertEquals(TroopType.GOBLIN_RAIDER, after.rival.troops.first().type)
        assertTrue(after.player.troops.isEmpty())
    }

    @Test
    fun incomeTick_paysOutUpdatedPassiveIncome() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, TroopType.IRON_FOOTMAN))
        val goldBeforeTick = state.player.gold
        val expectedIncome = state.player.incomePerTick

        // Advance past the 6-second income tick
        repeat(130) {
            state = sim.step(state, 0.05f, opponentController = null)
        }

        assertEquals(goldBeforeTick + expectedIncome, state.player.gold)
    }

    @Test
    fun towerBuildUpgradeSell_andKillBountyFlowWorks() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)

        // Build Archer on center choke point plot 2
        state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.ARCHER))
        assertEquals(1, state.player.towers.size)
        assertEquals(1, state.player.towers[2]?.level)

        // Upgrade Archer to Level 2
        state = sim.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, 2))
        assertEquals(2, state.player.towers[2]?.level)

        // Rival sends a Goblin Raider onto Player's lane
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.RIVAL, TroopType.GOBLIN_RAIDER))
        assertEquals(1, state.player.troops.size)
        val goldBeforeKill = state.player.gold

        // Step 5 seconds (before 6s income tick) so Archer eliminates the Goblin Raider and earns bounty
        repeat(100) {
            state = sim.step(state, 0.05f, opponentController = null)
        }

        assertTrue(state.player.troops.isEmpty())
        assertEquals(goldBeforeKill + TroopType.GOBLIN_RAIDER.killBounty, state.player.gold)
        assertEquals(ArenaMapLayout.STARTING_CASTLE_HP, state.player.castleHp)

        // Sell tower and confirm 70% refund
        val expectedRefund = TowerType.ARCHER.sellRefundAt(2)
        val goldBeforeSell = state.player.gold
        state = sim.applyCommand(state, MatchCommand.SellTower(Side.PLAYER, 2))
        assertTrue(state.player.towers.isEmpty())
        assertEquals(goldBeforeSell + expectedRefund, state.player.gold)
    }

    @Test
    fun aiCommander_buildsDefensesAndSummonsTroopsOverMatch() {
        val sim = MatchSimulation()
        val ai = TacticalAiCommander(AiDifficulty.MEDIUM, random = Random(42))
        var state = sim.createInitialState(AiDifficulty.MEDIUM)

        // Simulate 30 seconds of real combat
        repeat(600) {
            state = sim.step(state, 0.05f, opponentController = ai)
        }

        assertTrue("AI should construct defensive towers", state.rival.towers.isNotEmpty())
        assertTrue("AI should summon offensive troops to grow eco", state.rival.totalTroopsSent > 0)
        assertTrue("AI income should grow above starting income", state.rival.incomePerTick > AiDifficulty.MEDIUM.startingIncome)
    }

    @Test
    fun careerStatsComputation_tracksWinsRateAndStreaks() {
        val records = listOf(
            // Newest first (as returned by Room DESC query)
            MatchRecordEntity(id = 4, difficultyName = "HARD", isVictory = true, durationSeconds = 180, playerRemainingHp = 12, peakIncome = 95, troopsSummoned = 14, towersBuilt = 5),
            MatchRecordEntity(id = 3, difficultyName = "MEDIUM", isVictory = true, durationSeconds = 150, playerRemainingHp = 18, peakIncome = 78, troopsSummoned = 10, towersBuilt = 4),
            MatchRecordEntity(id = 2, difficultyName = "MEDIUM", isVictory = false, durationSeconds = 210, playerRemainingHp = 0, peakIncome = 62, troopsSummoned = 8, towersBuilt = 4),
            MatchRecordEntity(id = 1, difficultyName = "EASY", isVictory = true, durationSeconds = 120, playerRemainingHp = 20, peakIncome = 55, troopsSummoned = 7, towersBuilt = 3)
        )

        val stats = MatchRepository.computeStats(records)
        assertEquals(4, stats.totalMatches)
        assertEquals(3, stats.wins)
        assertEquals(1, stats.losses)
        assertEquals(75, stats.winRatePercent)
        assertEquals(2, stats.bestWinStreak)
        assertEquals(2, stats.currentWinStreak)
        assertEquals(95, stats.highestEco)
        assertEquals(1, stats.winsByDifficulty[AiDifficulty.HARD])
        assertFalse(records.isEmpty())
        assertNotNull(stats.winsByDifficulty[AiDifficulty.EASY])
    }
}
