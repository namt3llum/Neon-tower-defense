package com.example

import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.engine.MatchCommand
import com.example.game.engine.MatchSimulation
import com.example.game.engine.TacticalAiCommander
import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.EffectKind
import com.example.game.model.GameCatalog
import com.example.game.model.MatchOutcome
import com.example.game.model.ProjectileEntity
import com.example.game.model.Side
import com.example.game.model.TargetingMode
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopEntity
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
        assertEquals(TroopType.GOBLIN_RAIDER.incomeBonus, after.player.summonedIncomeBonus)
        assertEquals(initial.player.incomePerTick + TroopType.GOBLIN_RAIDER.incomeBonus, after.player.incomePerTick)
        assertEquals(1, after.player.totalTroopsSent)
        assertEquals(1, after.rival.troops.size)
        assertEquals(1, after.rival.activeSummonedCount)
        assertEquals(0, after.rival.activeStandardWaveCount)
        assertEquals(TroopType.GOBLIN_RAIDER, after.rival.troops.first().type)
        assertFalse(after.rival.troops.first().isNeutralWave)
        assertTrue(after.player.troops.isEmpty())
        assertTrue(after.player.effects.any { it.kind == EffectKind.ECO_GAIN })
    }

    @Test
    fun rapidSummons_queueCleanlyInPendingSpawns_withSpacing() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)

        // First summon spawns immediately at gate; second rapid summon queues in pendingSpawns
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, TroopType.GOBLIN_RAIDER))
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, TroopType.IRON_FOOTMAN))

        assertEquals(1, state.rival.activeSummonedCount)
        assertEquals(1, state.rival.queuedSummonedCount)
        assertEquals(
            ArenaMapLayout.SUMMON_MIN_SPAWN_SPACING_SECONDS,
            state.rival.pendingSpawns.first().delayRemaining,
            0.001f
        )

        // Step 0.40s -> queued Footman emerges cleanly at non-negative progress
        repeat(8) {
            state = sim.step(state, 0.05f, opponentController = null)
        }
        assertEquals(0, state.rival.queuedSummonedCount)
        assertEquals(2, state.rival.activeSummonedCount)
        assertTrue(state.rival.troops.all { it.progress >= 0f })
    }

    @Test
    fun roundGating_blocksLockedTroops_andUnlocksByRound_withHpScaling() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)
        val richState = base.copy(player = base.player.copy(gold = 1000))

        // During Prep / Round 1, Wolf Rider (R2), Golem (R3), Siege Ram (R4) are locked
        val blockedWolf = sim.applyCommand(richState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.WOLF_RIDER))
        val blockedGolem = sim.applyCommand(richState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.RUNE_GOLEM))
        val blockedRam = sim.applyCommand(richState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.SIEGE_RAM))
        assertEquals(0, blockedWolf.player.totalTroopsSent)
        assertEquals(0, blockedGolem.player.totalTroopsSent)
        assertEquals(0, blockedRam.player.totalTroopsSent)

        // At Round 4, Siege Ram is unlocked and receives modest round HP scaling
        val round4State = richState.copy(currentRound = 4)
        val sentRam = sim.applyCommand(round4State, MatchCommand.SummonTroop(Side.PLAYER, TroopType.SIEGE_RAM))
        assertEquals(1, sentRam.player.totalTroopsSent)
        assertEquals(1, sentRam.rival.troops.size)
        val expectedHp = TroopType.SIEGE_RAM.maxHp * GameCatalog.summonedHpMultiplier(4)
        assertEquals(expectedHp, sentRam.rival.troops.first().maxHp, 0.01f)
    }

    @Test
    fun standardRoundWaves_launchAfterPrep_andOvertimeEscalatesPastRound10() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)

        assertEquals(0, state.currentRound)
        assertEquals(1, state.waveNumber)
        assertEquals("Prep Phase", state.activeRoundTitle)
        assertEquals(1, state.nextWaveSpec.roundNumber)

        // Step past 8.0s prep delay (162 * 0.05 = 8.1s)
        repeat(162) {
            state = sim.step(state, 0.05f, opponentController = null)
        }

        val r1Spec = GameCatalog.roundWaveSpec(1)
        assertEquals(1, state.currentRound)
        assertEquals(1, state.waveNumber)
        assertEquals(r1Spec.title, state.activeRoundTitle)
        assertEquals(2, state.nextWaveSpec.roundNumber)
        assertTrue(state.waveAlertTimer > 0f)
        // Vanguard on lane + rest queued symmetrically on both lanes
        assertEquals(r1Spec.troops.size, state.player.activeStandardWaveCount + state.player.queuedStandardWaveCount)
        assertEquals(r1Spec.troops.size, state.rival.activeStandardWaveCount + state.rival.queuedStandardWaveCount)

        // Verify round catalog escalation across rounds 1..12 including overtime
        val r6 = GameCatalog.roundWaveSpec(6)
        val r10 = GameCatalog.roundWaveSpec(10)
        val r11 = GameCatalog.roundWaveSpec(11)
        val r12 = GameCatalog.roundWaveSpec(12)
        assertFalse(r10.isOvertime)
        assertTrue(r11.isOvertime)
        assertTrue(r12.isOvertime)
        assertTrue(r10.troops.size > r6.troops.size)
        assertTrue(r11.troops.size >= r10.troops.size)
        assertTrue(r12.hpMultiplier > r11.hpMultiplier)
    }

    @Test
    fun incomeTick_paysOutUpdatedPassiveIncome_andTracksTelemetryAndEffect() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, TroopType.IRON_FOOTMAN))
        val goldBeforeTick = state.player.gold
        val expectedIncome = state.player.incomePerTick

        // Advance just past the passive drop interval (8.0s)
        val stepsPastDrop = (ArenaMapLayout.INCOME_TICK_SECONDS / 0.05f).toInt() + 2
        repeat(stepsPastDrop) {
            state = sim.step(state, 0.05f, opponentController = null)
        }

        assertEquals(goldBeforeTick + expectedIncome, state.player.gold)
        assertEquals(expectedIncome, state.player.totalPassiveGoldEarned)
        assertTrue(state.player.effects.any { it.kind == EffectKind.INCOME_PAYOUT })
    }

    @Test
    fun towerBuildUpgradeSell_killBounty_andTotalKillsTracked() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)
        state = state.copy(player = state.player.copy(gold = 250))

        // Build Archer on center choke point plot 2
        state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.ARCHER))
        assertEquals(1, state.player.towers.size)
        assertEquals(1, state.player.towers[2]?.level)
        assertEquals(0, state.player.towers[2]?.totalKills)

        // Upgrade Archer to Level 2
        state = sim.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, 2))
        assertEquals(2, state.player.towers[2]?.level)

        // Rival sends a Goblin Raider onto Player's lane
        state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.RIVAL, TroopType.GOBLIN_RAIDER))
        assertEquals(1, state.player.troops.size)
        val goldBeforeKill = state.player.gold

        // Step 5 seconds (before 8s income tick) so Archer eliminates the Goblin Raider and earns bounty
        var sawKillBountyEffect = false
        repeat(100) {
            state = sim.step(state, 0.05f, opponentController = null)
            if (state.player.effects.any { it.kind == EffectKind.KILL_BOUNTY }) {
                sawKillBountyEffect = true
            }
        }

        assertTrue(state.player.troops.isEmpty())
        assertEquals(goldBeforeKill + TroopType.GOBLIN_RAIDER.killBounty, state.player.gold)
        assertEquals(TroopType.GOBLIN_RAIDER.killBounty, state.player.totalBountyGoldEarned)
        assertEquals(1, state.player.totalTroopsKilled)
        assertEquals(1, state.player.towers[2]?.totalKills)
        assertTrue(sawKillBountyEffect)
        assertEquals(ArenaMapLayout.STARTING_CASTLE_HP, state.player.castleHp)

        // Sell tower and confirm 65% refund + SELL_REFUND effect
        val expectedRefund = TowerType.ARCHER.sellRefundAt(2)
        val goldBeforeSell = state.player.gold
        state = sim.applyCommand(state, MatchCommand.SellTower(Side.PLAYER, 2))
        assertTrue(state.player.towers.isEmpty())
        assertEquals(goldBeforeSell + expectedRefund, state.player.gold)
        assertTrue(state.player.effects.any { it.kind == EffectKind.SELL_REFUND })
    }

    @Test
    fun frostTower_fullRangeAoE_ignoresCycleTargeting_andChillSynergyBoostsArcherAndBombard() {
        val sim = MatchSimulation()
        assertEquals(0f, TowerType.FROST.splashRadius, 0.0001f)
        assertFalse(TowerType.FROST.supportsTargeting)

        var state = sim.createInitialState(AiDifficulty.EASY)
        state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.FROST))

        // CycleTargeting on Frost must be a no-op
        val afterCycle = sim.applyCommand(state, MatchCommand.CycleTargeting(Side.PLAYER, 2))
        assertEquals(TargetingMode.FIRST, afterCycle.player.towers[2]?.targetingMode)

        // Place two troops within Frost's full range (0.24f) of plot 2 (0.485, 0.54)
        val t1 = TroopEntity(id = 100L, type = TroopType.GOBLIN_RAIDER, progress = 0.25f, hp = 10f, maxHp = 48f)
        val t2 = TroopEntity(id = 101L, type = TroopType.IRON_FOOTMAN, progress = 0.72f, hp = 105f, maxHp = 105f)
        state = state.copy(player = state.player.copy(troops = listOf(t1, t2)))

        // Single step fires Frost nova, killing t1 (10hp <= 12dmg) and slowing t2
        state = sim.step(state, 0.05f, opponentController = null)
        assertEquals(1, state.player.towers[2]?.totalKills)
        assertEquals(1, state.player.troops.size)
        val chilledFootman = state.player.troops.first()
        assertTrue(chilledFootman.isSlowed)
        assertEquals(TowerType.FROST.slowFactorAt(1), chilledFootman.slowFactor, 0.001f)

        // Verify Chill Synergy (+20% damage) for Archer and Bombard vs unchilled target
        fun resolveDirectHitDamage(towerType: TowerType, chilled: Boolean): Float {
            val base = sim.createInitialState(AiDifficulty.EASY)
            val target = TroopEntity(
                id = 500L,
                type = TroopType.GOBLIN_RAIDER,
                progress = 0.30f,
                hp = 200f,
                maxHp = 200f,
                slowFactor = if (chilled) 0.62f else 1f,
                slowTimer = if (chilled) 2.0f else 0f
            )
            val pos = target.position
            val proj = ProjectileEntity(
                id = 501L,
                sourceTowerType = towerType,
                sourceSlotIndex = 2,
                from = pos,
                current = pos,
                targetTroopId = target.id,
                lastKnownTargetPos = pos,
                damage = towerType.damageAt(1),
                speed = 1f,
                splashRadius = towerType.splashRadius,
                slowFactor = 1f,
                slowDuration = 0f,
                chainCount = 0,
                armorPiercing = towerType.armorPiercing
            )
            val stepped = sim.step(
                base.copy(player = base.player.copy(troops = listOf(target), projectiles = listOf(proj))),
                0.05f,
                opponentController = null
            )
            return 200f - stepped.player.troops.first().hp
        }

        val archerBase = resolveDirectHitDamage(TowerType.ARCHER, chilled = false)
        val archerChilled = resolveDirectHitDamage(TowerType.ARCHER, chilled = true)
        assertEquals(archerBase * ArenaMapLayout.CHILL_SYNERGY_MULTIPLIER, archerChilled, 0.05f)

        val bombardBase = resolveDirectHitDamage(TowerType.BOMBARD, chilled = false)
        val bombardChilled = resolveDirectHitDamage(TowerType.BOMBARD, chilled = true)
        assertEquals(bombardBase * ArenaMapLayout.CHILL_SYNERGY_MULTIPLIER, bombardChilled, 0.05f)
    }

    @Test
    fun frostSlowPriority_weakerSlowDoesNotExtendStrongerSlow() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)
        val lv3Slow = TowerType.FROST.slowFactorAt(3) // 0.47f

        // Troop currently has 0.50s left on a strong Lv3 slow, and is hit by a Lv1 Frost (0.62f, 2.4s)
        val troop = TroopEntity(
            id = 200L,
            type = TroopType.RUNE_GOLEM,
            progress = 0.25f,
            hp = 290f,
            maxHp = 290f,
            slowFactor = lv3Slow,
            slowTimer = 0.50f
        )
        val lv1Frost = TowerEntity(slotIndex = 2, type = TowerType.FROST, level = 1)
        val state = base.copy(
            player = base.player.copy(
                towers = mapOf(2 to lv1Frost),
                troops = listOf(troop)
            )
        )

        val after = sim.step(state, 0.05f, opponentController = null)
        val updated = after.player.troops.first()
        assertEquals(lv3Slow, updated.slowFactor, 0.001f)
        // Timer must NOT be extended to 2.4s by weaker Lv1 slow
        assertEquals(0.45f, updated.slowTimer, 0.02f)
    }

    @Test
    fun arcaneTower_piercesArmor_chainsToNearbyEnemies_andFizzlesOnDeadTarget() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        // 1. Armor pierce + chain bounce
        val golem1 = TroopEntity(id = 300L, type = TroopType.RUNE_GOLEM, progress = 0.28f, hp = 290f, maxHp = 290f)
        val golem2 = TroopEntity(id = 301L, type = TroopType.RUNE_GOLEM, progress = 0.30f, hp = 290f, maxHp = 290f)
        val bolt = ProjectileEntity(
            id = 302L,
            sourceTowerType = TowerType.ARCANE,
            sourceSlotIndex = 2,
            from = golem1.position,
            current = golem1.position,
            targetTroopId = golem1.id,
            lastKnownTargetPos = golem1.position,
            damage = TowerType.ARCANE.damageAt(1),
            speed = 1.05f,
            splashRadius = 0f,
            slowFactor = 1f,
            slowDuration = 0f,
            chainCount = 1,
            armorPiercing = true
        )
        val afterHit = sim.step(
            base.copy(player = base.player.copy(troops = listOf(golem1, golem2), projectiles = listOf(bolt))),
            0.05f,
            opponentController = null
        )
        val g1After = afterHit.player.troops.first { it.id == 300L }
        val g2After = afterHit.player.troops.first { it.id == 301L }
        assertEquals(290f - 26f, g1After.hp, 0.05f) // Full AP damage ignoring 10 armor
        assertEquals(290f - 26f * 0.65f, g2After.hp, 0.05f) // Chain bounce damage
        assertTrue(afterHit.player.effects.any { it.kind == EffectKind.ARCANE_CHAIN })

        // 2. Dead primary target -> bolt fizzles cleanly without phantom chain bounces
        val bystander = TroopEntity(id = 310L, type = TroopType.RUNE_GOLEM, progress = 0.30f, hp = 290f, maxHp = 290f)
        val orphanBolt = bolt.copy(id = 311L, targetTroopId = 9999L, lastKnownTargetPos = bystander.position)
        val afterFizzle = sim.step(
            base.copy(player = base.player.copy(troops = listOf(bystander), projectiles = listOf(orphanBolt))),
            0.05f,
            opponentController = null
        )
        assertEquals(290f, afterFizzle.player.troops.first().hp, 0.01f)
        assertFalse(afterFizzle.player.effects.any { it.kind == EffectKind.ARCANE_CHAIN })
    }

    @Test
    fun bombardTower_dealsSplashDamage_toClusteredTroops() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        val t1 = TroopEntity(id = 400L, type = TroopType.GOBLIN_RAIDER, progress = 0.30f, hp = 40f, maxHp = 48f)
        val t2 = TroopEntity(id = 401L, type = TroopType.GOBLIN_RAIDER, progress = 0.31f, hp = 40f, maxHp = 48f)
        val bombard = TowerEntity(slotIndex = 2, type = TowerType.BOMBARD, level = 1, cooldownRemaining = 5f)
        val shell = ProjectileEntity(
            id = 402L,
            sourceTowerType = TowerType.BOMBARD,
            sourceSlotIndex = 2,
            from = t1.position,
            current = t1.position,
            targetTroopId = t1.id,
            lastKnownTargetPos = t1.position,
            damage = TowerType.BOMBARD.damageAt(1),
            speed = 0.62f,
            splashRadius = TowerType.BOMBARD.splashRadius,
            slowFactor = 1f,
            slowDuration = 0f,
            chainCount = 0,
            armorPiercing = false
        )

        val after = sim.step(
            base.copy(
                player = base.player.copy(
                    towers = mapOf(2 to bombard),
                    troops = listOf(t1, t2),
                    projectiles = listOf(shell)
                )
            ),
            0.05f,
            opponentController = null
        )
        assertTrue(after.player.troops.isEmpty())
        assertEquals(2, after.player.towers[2]?.totalKills)
        assertEquals(TroopType.GOBLIN_RAIDER.killBounty * 2, after.player.totalBountyGoldEarned)
        assertTrue(after.player.effects.any { it.kind == EffectKind.BOMBARD_BLAST })
    }

    @Test
    fun targetingModes_selectFirstStrongestAndFastest() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        val frontGoblin = TroopEntity(id = 601L, type = TroopType.GOBLIN_RAIDER, progress = 0.34f, hp = 48f, maxHp = 48f)
        val tankFootman = TroopEntity(id = 602L, type = TroopType.IRON_FOOTMAN, progress = 0.26f, hp = 105f, maxHp = 105f)
        val fastWolf = TroopEntity(id = 603L, type = TroopType.WOLF_RIDER, progress = 0.24f, hp = 80f, maxHp = 120f)
        val troops = listOf(frontGoblin, tankFootman, fastWolf)

        fun firedTargetId(mode: TargetingMode): Long {
            val state = base.copy(
                player = base.player.copy(
                    towers = mapOf(2 to TowerEntity(slotIndex = 2, type = TowerType.ARCHER, targetingMode = mode)),
                    troops = troops
                )
            )
            return sim.step(state, 0.05f, opponentController = null).player.projectiles.first().targetTroopId
        }

        assertEquals(frontGoblin.id, firedTargetId(TargetingMode.FIRST))
        assertEquals(tankFootman.id, firedTargetId(TargetingMode.STRONGEST))
        assertEquals(fastWolf.id, firedTargetId(TargetingMode.FASTEST))
    }

    @Test
    fun speedMultiplier_producesIdenticalSimulationTo1x() {
        val sim = MatchSimulation()
        var s1 = sim.createInitialState(AiDifficulty.MEDIUM)
        s1 = sim.applyCommand(s1, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.ARCHER))
        s1 = sim.applyCommand(s1, MatchCommand.BuildTower(Side.PLAYER, 1, TowerType.FROST))
        s1 = sim.applyCommand(s1, MatchCommand.SummonTroop(Side.PLAYER, TroopType.GOBLIN_RAIDER))

        var s2 = s1.copy(speedMultiplier = 2)

        val ai1 = TacticalAiCommander(AiDifficulty.MEDIUM, random = Random(99))
        val ai2 = TacticalAiCommander(AiDifficulty.MEDIUM, random = Random(99))

        // 12 seconds of combat: 240 steps @ 1x vs 120 steps @ 2x
        repeat(240) { s1 = sim.step(s1, 0.05f, opponentController = ai1) }
        repeat(120) { s2 = sim.step(s2, 0.05f, opponentController = ai2) }

        assertEquals(s1.elapsedSeconds, s2.elapsedSeconds, 0.001f)
        assertEquals(s1.currentRound, s2.currentRound)
        assertEquals(s1.player.gold, s2.player.gold)
        assertEquals(s1.rival.gold, s2.rival.gold)
        assertEquals(s1.player.castleHp, s2.player.castleHp)
        assertEquals(s1.rival.castleHp, s2.rival.castleHp)
        assertEquals(s1.player.totalTroopsKilled, s2.player.totalTroopsKilled)
        assertEquals(s1.player.towers[2]?.totalKills, s2.player.towers[2]?.totalKills)
    }

    @Test
    fun matchOutcome_handlesVictoryDefeatOverkillTiebreakAndDraw() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        // 1. Rival breaches to 0 while Player survives -> VICTORY
        val breachingGoblin = TroopEntity(id = 700L, type = TroopType.GOBLIN_RAIDER, progress = 0.999f)
        val victoryState = sim.step(
            base.copy(rival = base.rival.copy(castleHp = 1, troops = listOf(breachingGoblin))),
            0.05f,
            opponentController = null
        )
        val victorySummary = victoryState.matchSummary
        assertNotNull(victorySummary)
        assertEquals(MatchOutcome.VICTORY, victorySummary?.outcome)
        assertTrue(victorySummary!!.isVictory)
        assertTrue(victorySummary.playerWon)

        // 2. Simultaneous lethal breach: Rival takes 4 overkill (unclamped -3), Player takes 1 (unclamped 0) -> VICTORY
        val breachingRam = TroopEntity(id = 701L, type = TroopType.SIEGE_RAM, progress = 0.999f)
        val tiebreakWin = sim.step(
            base.copy(
                player = base.player.copy(castleHp = 1, troops = listOf(breachingGoblin)),
                rival = base.rival.copy(castleHp = 1, troops = listOf(breachingRam))
            ),
            0.05f,
            opponentController = null
        )
        assertEquals(MatchOutcome.VICTORY, tiebreakWin.matchSummary?.outcome)

        // 3. Simultaneous lethal breach with equal unclamped HP (0 vs 0) -> DRAW
        val drawState = sim.step(
            base.copy(
                player = base.player.copy(castleHp = 1, troops = listOf(breachingGoblin)),
                rival = base.rival.copy(castleHp = 1, troops = listOf(breachingGoblin.copy(id = 702L)))
            ),
            0.05f,
            opponentController = null
        )
        val drawSummary = drawState.matchSummary
        assertEquals(MatchOutcome.DRAW, drawSummary?.outcome)
        assertFalse(drawSummary!!.isVictory)
        assertFalse(drawSummary.playerWon)
    }

    @Test
    fun aiCommanders_allDifficulties_buildDefendRespectUnlocksAndGrowEco() {
        val sim = MatchSimulation()
        assertEquals(ArenaMapLayout.MAX_TOWER_PLOTS, ArenaMapLayout.buildPlots.size)

        for (difficulty in AiDifficulty.entries) {
            val ai = TacticalAiCommander(difficulty, random = Random(42))
            var state = sim.createInitialState(difficulty)

            // Give Player a basic defense so match lasts through multiple rounds
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.ARCHER))
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 1, TowerType.FROST))

            // Simulate 40 seconds of real combat
            repeat(800) {
                if (!state.isFinished) {
                    state = sim.step(state, 0.05f, opponentController = ai)
                }
            }

            assertTrue("$difficulty AI should construct defensive towers", state.rival.towers.isNotEmpty())
            assertTrue("$difficulty AI should summon offensive troops", state.rival.totalTroopsSent > 0)
            assertTrue(
                "$difficulty AI summoned eco bonus should grow",
                state.rival.summonedIncomeBonus > 0
            )
            assertTrue(
                "$difficulty AI should earn passive income",
                state.rival.totalPassiveGoldEarned > 0
            )
        }
    }

    @Test
    fun aiCommander_savesForArcaneAgainstArmoredThreat_andUsesTargetingTweak() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.HARD)

        // Rival has 1 Archer and 85g while a Rune Golem marches -> should save for Arcane (105g) instead of buying another Archer (60g)
        val golem = TroopEntity(id = 800L, type = TroopType.RUNE_GOLEM, progress = 0.25f)
        val saveState = base.copy(
            elapsedSeconds = 40f,
            currentRound = 3,
            rival = base.rival.copy(
                gold = 85,
                towers = mapOf(2 to TowerEntity(slotIndex = 2, type = TowerType.ARCHER)),
                troops = listOf(golem)
            )
        )
        val ai = TacticalAiCommander(AiDifficulty.HARD, random = Random(7))
        val saveCommands = ai.decideCommands(saveState, 1.0f)
        assertFalse(
            "HARD AI should not panic-buy Archer when saving for Arcane vs Rune Golem",
            saveCommands.any { it is MatchCommand.BuildTower && it.towerType == TowerType.ARCHER }
        )

        // When Rival has an Arcane tower on FIRST facing a Rune Golem, AI tweaks targeting to STRONGEST
        val tweakState = saveState.copy(
            rival = saveState.rival.copy(
                gold = 10,
                towers = mapOf(
                    2 to TowerEntity(slotIndex = 2, type = TowerType.ARCANE, targetingMode = TargetingMode.FIRST)
                )
            )
        )
        ai.reset()
        val tweakCommands = ai.decideCommands(tweakState, 1.0f)
        assertTrue(
            "HARD AI should cycle Arcane targeting when facing heavy armored Golem",
            tweakCommands.any { it is MatchCommand.CycleTargeting && it.slotIndex == 2 }
        )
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

    @Test
    fun towerUpgrades_reachMaxTier4_emitVisualEffect_andCapCleanly() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)
        state = state.copy(player = state.player.copy(gold = 2000))

        state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.ARCHER))
        assertEquals(1, state.player.towers[2]?.level)

        // Upgrade Lv.1 -> Lv.2 -> Lv.3 -> Lv.4
        for (expectedLevel in 2..TowerType.MAX_LEVEL) {
            state = sim.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, 2))
            val tower = state.player.towers[2]
            assertNotNull(tower)
            assertEquals(expectedLevel, tower!!.level)
            assertEquals(1f, tower.upgradeFlash, 0.001f)
            val upgradeEffects = state.player.effects.filter { it.kind == EffectKind.TOWER_UPGRADE }
            assertEquals(expectedLevel - 1, upgradeEffects.size)
            val expectedTitle = TowerType.ARCHER.tierSpec(expectedLevel).tierTitle
            assertTrue(
                "Upgrade effect label should contain evolved tier name '$expectedTitle'",
                upgradeEffects.last().label?.contains(expectedTitle) == true
            )
        }

        // Attempting to upgrade past Lv.4 is a clean no-op
        val goldAtMax = state.player.gold
        state = sim.applyCommand(state, MatchCommand.UpgradeTower(Side.PLAYER, 2))
        assertEquals(TowerType.MAX_LEVEL, state.player.towers[2]?.level)
        assertEquals(goldAtMax, state.player.gold)
        assertEquals(null, TowerType.ARCHER.upgradeCostFrom(TowerType.MAX_LEVEL))

        // Step simulation briefly and confirm upgradeFlash decays smoothly
        val afterStep = sim.step(state, 0.1f, opponentController = null)
        assertTrue(afterStep.player.towers[2]!!.upgradeFlash < 1f)
    }

    @Test
    fun archerTier3And4_fireTwinVolleyProjectilesWithTowerLevel() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        val t1 = TroopEntity(id = 901L, type = TroopType.IRON_FOOTMAN, progress = 0.25f)
        val t2 = TroopEntity(id = 902L, type = TroopType.IRON_FOOTMAN, progress = 0.29f)
        val lv3Archer = TowerEntity(slotIndex = 2, type = TowerType.ARCHER, level = 3, cooldownRemaining = 0f)
        val state = base.copy(
            player = base.player.copy(
                towers = mapOf(2 to lv3Archer),
                troops = listOf(t1, t2)
            )
        )

        val afterFire = sim.step(state, 0.02f, opponentController = null)
        assertEquals("Lv.3 Twin-Bolt Keep should fire 2 arrows in a volley", 2, afterFire.player.projectiles.size)
        assertTrue(afterFire.player.projectiles.all { it.towerLevel == 3 })
        assertEquals(setOf(901L, 902L), afterFire.player.projectiles.map { it.targetTroopId }.toSet())
    }

    @Test
    fun tier4Upgrades_scaleSplashSlowDurationAndChillSynergy() {
        // Verify every tower has 4 unique visual & named tiers
        for (tower in TowerType.entries) {
            val titles = (1..TowerType.MAX_LEVEL).map { tower.tierSpec(it).tierTitle }.toSet()
            assertEquals("Tower $tower should have 4 unique tier names", TowerType.MAX_LEVEL, titles.size)
            assertTrue(tower.damageAt(4) > tower.damageAt(3))
            assertTrue(tower.rangeAt(4) > tower.rangeAt(3))
            assertTrue(tower.fireIntervalAt(4) < tower.fireIntervalAt(3))
        }

        // Verify Bombard splash, Frost slow/duration, Arcane chain, and Lv.4 Chill bonus scale up
        assertTrue(TowerType.BOMBARD.splashRadiusAt(4) > TowerType.BOMBARD.splashRadiusAt(1))
        assertTrue(TowerType.FROST.slowFactorAt(4) < TowerType.FROST.slowFactorAt(3))
        assertTrue(TowerType.FROST.slowDurationAt(4) > TowerType.FROST.slowDurationAt(1))
        assertEquals(4, TowerType.ARCANE.chainTargetsAt(4))
        assertEquals(1.35f, TowerType.ARCHER.chillBonusMultiplierAt(4), 0.001f)
        assertEquals(1.35f, TowerType.BOMBARD.chillBonusMultiplierAt(4), 0.001f)
    }

    @Test
    fun economyPacing_preventsUnlimitedGoldAndEnforcesIncomeCap() {
        val sim = MatchSimulation()

        // 1. Verify realistic eco payback times (>= 95s even for best eco unit) and diminishing ROI for heavy units
        val goblinPaybackSec = (TroopType.GOBLIN_RAIDER.cost.toFloat() / TroopType.GOBLIN_RAIDER.incomeBonus) *
            ArenaMapLayout.INCOME_TICK_SECONDS
        val ramPaybackSec = (TroopType.SIEGE_RAM.cost.toFloat() / TroopType.SIEGE_RAM.incomeBonus) *
            ArenaMapLayout.INCOME_TICK_SECONDS
        assertTrue("Goblin eco payback should be >= 95s to prevent runaway compounding", goblinPaybackSec >= 95f)
        assertTrue("Siege Ram payback should be significantly worse than Goblin eco ROI", ramPaybackSec > goblinPaybackSec * 2f)

        // 2. Simulate 2 minutes (120s) of pure Goblin eco greed (reinvesting all gold into Goblins)
        // Even without spending on defense, income must stay bounded and nowhere near "unlimited gold"
        var state = sim.createInitialState(AiDifficulty.MEDIUM)
        // Give huge castle HP so wave leaks don't terminate the eco-ceiling measurement
        state = state.copy(
            player = state.player.copy(castleHp = 999, maxCastleHp = 999),
            rival = state.rival.copy(castleHp = 999, maxCastleHp = 999)
        )
        repeat(2400) { // 120 seconds at 0.05s/step
            if (state.player.gold >= TroopType.GOBLIN_RAIDER.cost &&
                (state.player.troopCooldowns[TroopType.GOBLIN_RAIDER] ?: 0f) <= 0f
            ) {
                state = sim.applyCommand(state, MatchCommand.SummonTroop(Side.PLAYER, TroopType.GOBLIN_RAIDER))
            }
            state = sim.step(state, 0.05f, opponentController = null)
        }
        assertTrue(
            "After 2 min of pure Goblin greed, passive drop (${state.player.incomePerTick}g) must stay well under 90g/8s",
            state.player.incomePerTick in 35..85
        )
        assertTrue(
            "After 2 min, cumulative passive gold (${state.player.totalPassiveGoldEarned}g) cannot instantly max a Lv.4 Bombard (${TowerType.BOMBARD.totalInvestedAt(4)}g)",
            state.player.totalPassiveGoldEarned < TowerType.BOMBARD.totalInvestedAt(4)
        )

        // 3. Verify MAX_PASSIVE_INCOME hard cap stops income growth while still allowing offensive summons
        var cappedState = sim.createInitialState(AiDifficulty.EASY).copy(
            currentRound = 4,
            player = sim.createInitialState(AiDifficulty.EASY).player.copy(
                gold = 5000,
                summonedIncomeBonus = ArenaMapLayout.MAX_PASSIVE_INCOME - ArenaMapLayout.STARTING_INCOME - 2
            )
        )
        cappedState = sim.applyCommand(cappedState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.SIEGE_RAM))
        assertEquals(ArenaMapLayout.MAX_PASSIVE_INCOME, cappedState.player.incomePerTick)
        assertTrue(cappedState.player.isAtMaxIncome)

        // Subsequent summon still deploys an attacker on rival's lane without exceeding MAX_PASSIVE_INCOME
        val rivalPressureBefore = cappedState.rival.troops.size + cappedState.rival.pendingSpawns.size
        cappedState = sim.applyCommand(cappedState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.GOBLIN_RAIDER))
        assertEquals(ArenaMapLayout.MAX_PASSIVE_INCOME, cappedState.player.incomePerTick)
        assertEquals(rivalPressureBefore + 1, cappedState.rival.troops.size + cappedState.rival.pendingSpawns.size)
    }
}
