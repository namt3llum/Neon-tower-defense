package com.example

import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.engine.MatchCommand
import com.example.game.engine.MatchSimulation
import com.example.game.engine.TacticalAiCommander
import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.CommanderPower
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
import com.example.game.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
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

        // At Siege Ram unlock round (R7), Siege Ram is unlocked and receives modest round HP scaling
        val ramUnlockRound = TroopType.SIEGE_RAM.unlockRound
        val roundUnlockState = richState.copy(currentRound = ramUnlockRound)
        val sentRam = sim.applyCommand(roundUnlockState, MatchCommand.SummonTroop(Side.PLAYER, TroopType.SIEGE_RAM))
        assertEquals(1, sentRam.player.totalTroopsSent)
        assertEquals(1, sentRam.rival.troops.size)
        val expectedHp = TroopType.SIEGE_RAM.maxHp * GameCatalog.summonedHpMultiplier(ramUnlockRound)
        assertEquals(expectedHp, sentRam.rival.troops.first().maxHp, 0.01f)
    }

    @Test
    fun standardRoundWaves_launchAfterPrep_andOvertimeEscalatesPastRound15() {
        val sim = MatchSimulation()
        var state = sim.createInitialState(AiDifficulty.EASY)

        assertEquals(0, state.currentRound)
        assertEquals(1, state.waveNumber)
        assertEquals("Prep Phase", state.activeRoundTitle)
        assertEquals(1, state.nextWaveSpec.roundNumber)

        // Step past INITIAL_WAVE_DELAY_SECONDS (10.0s)
        val stepsPastPrep = (ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS / 0.05f).toInt() + 2
        repeat(stepsPastPrep) {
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

        // Verify round catalog escalation across named rounds 1..15 and Overtime (R16+)
        val r6 = GameCatalog.roundWaveSpec(6)
        val r15 = GameCatalog.roundWaveSpec(15)
        val r16 = GameCatalog.roundWaveSpec(16)
        val r17 = GameCatalog.roundWaveSpec(17)
        assertFalse(r15.isOvertime)
        assertTrue(r16.isOvertime)
        assertTrue(r17.isOvertime)
        assertTrue(r15.hpMultiplier > r6.hpMultiplier)
        assertTrue(r16.hpMultiplier > r15.hpMultiplier)
        assertTrue(r17.hpMultiplier > r16.hpMultiplier)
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
        val expectedDmg = TowerType.ARCANE.damageAt(1)
        assertEquals(290f - expectedDmg, g1After.hp, 0.05f) // Full AP damage ignoring 10 armor
        assertEquals(290f - expectedDmg * 0.68f, g2After.hp, 0.05f) // Chain bounce damage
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
        assertEquals(5, TowerType.ARCANE.chainTargetsAt(4))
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
            currentRound = TroopType.SIEGE_RAM.unlockRound,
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

    @Test
    fun battleMaps_allThreeGeometriesHaveDistinctLengthsValidPlotsAndRoadClearance() {
        fun pointToSegmentDistance(p: Vec2, a: Vec2, b: Vec2): Float {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val lenSq = dx * dx + dy * dy
            if (lenSq < 0.00001f) return p.distanceTo(a)
            val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
            return hypot(p.x - (a.x + dx * t), p.y - (a.y + dy * t))
        }

        // Backwards-compatible Kingsroad delegates must match map-parameterized API identically
        assertEquals(ArenaMapLayout.pathPoints, ArenaMapLayout.pathPoints(BattleMap.KINGSROAD_CROSSING))
        assertEquals(ArenaMapLayout.buildPlots, ArenaMapLayout.buildPlots(BattleMap.KINGSROAD_CROSSING))
        assertEquals(ArenaMapLayout.spawnGate, ArenaMapLayout.spawnGate(BattleMap.KINGSROAD_CROSSING))
        assertEquals(ArenaMapLayout.castleGate, ArenaMapLayout.castleGate(BattleMap.KINGSROAD_CROSSING))
        assertEquals(
            ArenaMapLayout.totalPathLength,
            ArenaMapLayout.totalPathLength(BattleMap.KINGSROAD_CROSSING),
            0.0001f
        )

        val kingsroadLen = ArenaMapLayout.totalPathLength(BattleMap.KINGSROAD_CROSSING)
        val twinLen = ArenaMapLayout.totalPathLength(BattleMap.TWIN_SWITCHBACK)
        val gauntletLen = ArenaMapLayout.totalPathLength(BattleMap.CITADEL_GAUNTLET)

        assertTrue("Twin Switchback length ($twinLen) must be >= 2.10", twinLen >= 2.10f)
        assertTrue(
            "Citadel Gauntlet length ($gauntletLen) must be in 1.42..1.55",
            gauntletLen in 1.42f..1.55f
        )
        assertTrue("Twin Switchback must be longer than Kingsroad", twinLen > kingsroadLen)
        assertTrue("Kingsroad must be longer than Citadel Gauntlet", kingsroadLen > gauntletLen)

        for (map in BattleMap.entries) {
            val plots = ArenaMapLayout.buildPlots(map)
            val path = ArenaMapLayout.pathPoints(map)
            val spawn = ArenaMapLayout.spawnGate(map)
            val castle = ArenaMapLayout.castleGate(map)
            assertEquals("$map must have 8 build plots", ArenaMapLayout.MAX_TOWER_PLOTS, plots.size)

            plots.forEachIndexed { idx, plot ->
                assertTrue("$map plot $idx x=${plot.x} out of bounds", plot.x in 0.12f..0.88f)
                assertTrue("$map plot $idx y=${plot.y} out of bounds", plot.y in 0.11f..0.89f)
                assertTrue(
                    "$map plot $idx too close to spawn gate",
                    plot.distanceTo(spawn) >= 0.14f
                )
                assertTrue(
                    "$map plot $idx too close to castle gate",
                    plot.distanceTo(castle) >= 0.14f
                )

                val minRoadDist = (1 until path.size).minOf { i ->
                    pointToSegmentDistance(plot, path[i - 1], path[i])
                }
                assertTrue(
                    "$map plot $idx overlaps road (minRoadDist=$minRoadDist)",
                    minRoadDist >= 0.085f
                )
                val maxAllowedRoadDist = if (map == BattleMap.KINGSROAD_CROSSING) 0.175f else 0.16f
                assertTrue(
                    "$map plot $idx too far from road for Frost (minRoadDist=$minRoadDist)",
                    minRoadDist <= maxAllowedRoadDist
                )
            }

            // Ensure no two build plots overlap each other
            for (i in plots.indices) {
                for (j in i + 1 until plots.size) {
                    assertTrue(
                        "$map plots $i and $j overlap",
                        plots[i].distanceTo(plots[j]) >= 0.18f
                    )
                }
            }

            // Verify samplePosition and sampleDirection across [0..1]
            assertEquals(spawn.x, ArenaMapLayout.samplePosition(0f, map).x, 0.001f)
            assertEquals(castle.x, ArenaMapLayout.samplePosition(1f, map).x, 0.001f)
            val midDir = ArenaMapLayout.sampleDirection(0.5f, map)
            assertEquals(1f, hypot(midDir.x, midDir.y), 0.02f)
        }

        // Verify movement tempo reflects path length: Gauntlet advances progress faster than Twin Switchback
        val sim = MatchSimulation()
        val goblin = TroopEntity(id = 1L, type = TroopType.GOBLIN_RAIDER, progress = 0.05f)
        val afterGauntlet = sim.step(
            sim.createInitialState(AiDifficulty.EASY, BattleMap.CITADEL_GAUNTLET).let { s ->
                s.copy(player = s.player.copy(troops = listOf(goblin)))
            },
            0.05f,
            opponentController = null
        )
        val afterTwin = sim.step(
            sim.createInitialState(AiDifficulty.EASY, BattleMap.TWIN_SWITCHBACK).let { s ->
                s.copy(player = s.player.copy(troops = listOf(goblin)))
            },
            0.05f,
            opponentController = null
        )
        assertTrue(
            "Citadel Gauntlet should be faster tempo than Twin Switchback",
            afterGauntlet.player.troops.first().progress > afterTwin.player.troops.first().progress
        )
    }

    @Test
    fun pyreTower_ignitesCluster_meltsArmorForArcher_creditsBurnKillAndTotalDamageDealt() {
        val sim = MatchSimulation()
        // Verify catalog values
        assertEquals(14f, TowerType.PYRE.burnDpsAt(1), 0.001f)
        assertEquals(24f, TowerType.PYRE.burnDpsAt(2), 0.001f)
        assertEquals(38f, TowerType.PYRE.burnDpsAt(3), 0.001f)
        assertEquals(54f, TowerType.PYRE.burnDpsAt(4), 0.001f)
        assertEquals(3.5f, TowerType.PYRE.burnDurationAt(1), 0.001f)
        assertEquals(5.5f, TowerType.PYRE.burnDurationAt(4), 0.001f)
        assertEquals(4f, TowerType.PYRE.armorShredAt(1), 0.001f)
        assertEquals(14f, TowerType.PYRE.armorShredAt(4), 0.001f)
        assertEquals(0f, TowerType.ARCHER.burnDpsAt(4), 0.001f)
        assertEquals(0f, TowerType.ARCHER.armorShredAt(4), 0.001f)

        // 1. Pyre impact splashes burn & emits PYRE_FLARE, reducing effectiveArmor
        val base = sim.createInitialState(AiDifficulty.EASY)
        val golem1 = TroopEntity(id = 1001L, type = TroopType.RUNE_GOLEM, progress = 0.30f, hp = 290f, maxHp = 290f)
        val golem2 = TroopEntity(id = 1002L, type = TroopType.RUNE_GOLEM, progress = 0.31f, hp = 290f, maxHp = 290f)
        val pyreTower = TowerEntity(slotIndex = 2, type = TowerType.PYRE, level = 1, cooldownRemaining = 5f)
        val fireball = ProjectileEntity(
            id = 1003L,
            sourceTowerType = TowerType.PYRE,
            sourceSlotIndex = 2,
            towerLevel = 1,
            from = golem1.position,
            current = golem1.position,
            targetTroopId = golem1.id,
            lastKnownTargetPos = golem1.position,
            damage = TowerType.PYRE.damageAt(1),
            speed = 0.78f,
            splashRadius = TowerType.PYRE.splashRadiusAt(1),
            slowFactor = 1f,
            slowDuration = 0f,
            chainCount = 0,
            armorPiercing = true,
            burnDps = TowerType.PYRE.burnDpsAt(1),
            burnDuration = TowerType.PYRE.burnDurationAt(1),
            armorShred = TowerType.PYRE.armorShredAt(1)
        )

        val afterImpact = sim.step(
            base.copy(
                player = base.player.copy(
                    towers = mapOf(2 to pyreTower),
                    troops = listOf(golem1, golem2),
                    projectiles = listOf(fireball)
                )
            ),
            0.05f,
            opponentController = null
        )
        assertTrue(afterImpact.player.effects.any { it.kind == EffectKind.PYRE_FLARE })
        assertEquals(2, afterImpact.player.troops.size)
        val pyreLv1Dmg = TowerType.PYRE.damageAt(1)
        val pyreLv1Burn = TowerType.PYRE.burnDpsAt(1)
        for (g in afterImpact.player.troops) {
            assertTrue("Both clustered golems should be burning", g.isBurning)
            assertEquals(pyreLv1Burn, g.burnDps, 0.001f)
            assertEquals(6f, g.effectiveArmor, 0.001f) // 10 base armor - 4 Lv1 shred
            assertEquals(290f - pyreLv1Dmg, g.hp, 0.05f)
        }
        assertEquals(pyreLv1Dmg * 2f, afterImpact.player.towers[2]!!.totalDamageDealt, 0.05f)

        // 2. Armor melt amplifies Archer physical hit on Rune Golem (damage - 6 vs damage - 10)
        fun archerHitDamageOnGolem(burning: Boolean): Float {
            val target = TroopEntity(
                id = 1100L,
                type = TroopType.RUNE_GOLEM,
                progress = 0.30f,
                hp = 290f,
                maxHp = 290f,
                burnDps = if (burning) pyreLv1Burn else 0f,
                burnTimer = if (burning) 3.0f else 0f,
                burnSourceSlot = if (burning) 1 else -1,
                armorShred = if (burning) 4f else 0f
            )
            val pos = target.position
            val arrow = ProjectileEntity(
                id = 1101L,
                sourceTowerType = TowerType.ARCHER,
                sourceSlotIndex = 2,
                from = pos,
                current = pos,
                targetTroopId = target.id,
                lastKnownTargetPos = pos,
                damage = TowerType.ARCHER.damageAt(1),
                speed = 1f,
                splashRadius = 0f,
                slowFactor = 1f,
                slowDuration = 0f,
                chainCount = 0,
                armorPiercing = false
            )
            val archer = TowerEntity(slotIndex = 2, type = TowerType.ARCHER, level = 1, cooldownRemaining = 5f)
            val stepped = sim.step(
                base.copy(
                    player = base.player.copy(
                        towers = mapOf(2 to archer),
                        troops = listOf(target),
                        projectiles = listOf(arrow)
                    )
                ),
                0.05f,
                opponentController = null
            )
            return stepped.player.towers[2]!!.totalDamageDealt
        }

        val archerLv1Dmg = TowerType.ARCHER.damageAt(1)
        val unmeltedArcherDmg = archerHitDamageOnGolem(burning = false)
        val meltedArcherDmg = archerHitDamageOnGolem(burning = true)
        assertEquals(archerLv1Dmg - 10f, unmeltedArcherDmg, 0.05f)
        assertEquals(archerLv1Dmg - 6f, meltedArcherDmg, 0.05f)
        assertTrue("Pyre armor melt must significantly amplify Archer damage", meltedArcherDmg > unmeltedArcherDmg)

        // 3. Weaker Lv1 burn must NOT downgrade stronger Lv4 burn DPS or shred
        val strongBurningGolem = TroopEntity(
            id = 1200L,
            type = TroopType.RUNE_GOLEM,
            progress = 0.30f,
            hp = 290f,
            maxHp = 290f,
            burnDps = TowerType.PYRE.burnDpsAt(4),
            burnTimer = 2.0f,
            burnSourceSlot = 1,
            armorShred = TowerType.PYRE.armorShredAt(4)
        )
        val weakFireball = fireball.copy(
            id = 1201L,
            targetTroopId = strongBurningGolem.id,
            from = strongBurningGolem.position,
            current = strongBurningGolem.position,
            lastKnownTargetPos = strongBurningGolem.position
        )
        val afterWeakHit = sim.step(
            base.copy(
                player = base.player.copy(
                    towers = mapOf(1 to TowerEntity(1, TowerType.PYRE, 4, cooldownRemaining = 5f), 2 to pyreTower),
                    troops = listOf(strongBurningGolem),
                    projectiles = listOf(weakFireball)
                )
            ),
            0.05f,
            opponentController = null
        )
        val survivingGolem = afterWeakHit.player.troops.first()
        assertEquals(TowerType.PYRE.burnDpsAt(4), survivingGolem.burnDps, 0.001f)
        assertEquals(TowerType.PYRE.armorShredAt(4), survivingGolem.armorShred, 0.001f)
        assertEquals(1, survivingGolem.burnSourceSlot)

        // 4. Burn DoT ticks kill enemy cleanly, credit owning Pyre slot kills/damage/bounty, and emit DEATH_BURST
        val doomedGoblin = TroopEntity(
            id = 1300L,
            type = TroopType.GOBLIN_RAIDER,
            progress = 0.30f,
            hp = 10f,
            maxHp = 48f,
            burnDps = 20f,
            burnTimer = 2.0f,
            burnSourceSlot = 2,
            armorShred = 6f
        )
        var burnState = base.copy(
            player = base.player.copy(
                towers = mapOf(2 to pyreTower),
                troops = listOf(doomedGoblin)
            )
        )
        val goldBefore = burnState.player.gold
        var sawDeathBurst = false
        repeat(15) { // 0.75s -> 15 burn damage > 10 hp
            burnState = sim.step(burnState, 0.05f, opponentController = null)
            if (burnState.player.effects.any { it.kind == EffectKind.DEATH_BURST }) {
                sawDeathBurst = true
            }
        }
        assertTrue("Burning goblin should die from DoT", burnState.player.troops.isEmpty())
        assertEquals(1, burnState.player.towers[2]!!.totalKills)
        assertEquals(10f, burnState.player.towers[2]!!.totalDamageDealt, 0.05f)
        assertEquals(goldBefore + TroopType.GOBLIN_RAIDER.killBounty, burnState.player.gold)
        assertEquals(1, burnState.player.totalTroopsKilled)
        assertTrue("Troop death must emit DEATH_BURST effect", sawDeathBurst)
    }

    @Test
    fun commanderPowerOvercharge_boostsTowerFireRateAndEnforcesCooldown() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY)

        // Place an Archer on plot 2 and a durable tank staying in range
        val setup = base.copy(
            waveTimer = 999f,
            incomeTimer = 999f,
            player = base.player.copy(
                towers = mapOf(2 to TowerEntity(slotIndex = 2, type = TowerType.ARCHER, level = 1)),
                troops = listOf(
                    TroopEntity(
                        id = 2001L,
                        type = TroopType.SIEGE_RAM,
                        progress = 0.25f,
                        hp = 5000f,
                        maxHp = 5000f
                    )
                )
            )
        )

        var normalState = setup
        var overchargedState = sim.applyCommand(
            setup,
            MatchCommand.ActivatePower(Side.PLAYER, CommanderPower.OVERCHARGE)
        )

        assertTrue(overchargedState.player.isOvercharged)
        assertEquals(CommanderPower.OVERCHARGE.durationSeconds, overchargedState.player.overchargeTimer, 0.001f)
        assertEquals(CommanderPower.OVERCHARGE.cooldownSeconds, overchargedState.player.overchargeCooldown, 0.001f)
        assertTrue(overchargedState.player.effects.any { it.kind == EffectKind.OVERCHARGE_PULSE })

        // Re-activating immediately while on cooldown must be a no-op
        val effectCountBefore = overchargedState.player.effects.size
        val blockedRepeat = sim.applyCommand(
            overchargedState,
            MatchCommand.ActivatePower(Side.PLAYER, CommanderPower.OVERCHARGE)
        )
        assertEquals(effectCountBefore, blockedRepeat.player.effects.size)

        // Simulate 6.0 seconds (120 * 0.05s) and compare total damage dealt (proportional to shots fired)
        repeat(120) {
            normalState = sim.step(normalState, 0.05f, opponentController = null)
            overchargedState = sim.step(overchargedState, 0.05f, opponentController = null)
        }

        val normalDamage = normalState.player.towers[2]!!.totalDamageDealt
        val overchargedDamage = overchargedState.player.towers[2]!!.totalDamageDealt
        assertTrue(
            "Overcharged Archer ($overchargedDamage dmg) must deal significantly more damage (~+45%) than normal ($normalDamage dmg)",
            overchargedDamage >= normalDamage * 1.35f
        )
        assertFalse("Overcharge buff should expire after 6.0s", overchargedState.player.isOvercharged)
        assertEquals(
            CommanderPower.OVERCHARGE.cooldownSeconds - 6.0f,
            overchargedState.player.overchargeCooldown,
            0.1f
        )
    }

    @Test
    fun commanderPowerWarCry_hastensSummonedTroopsOnlyAndEnforcesCooldown() {
        val sim = MatchSimulation()
        val base = sim.createInitialState(AiDifficulty.EASY, BattleMap.TWIN_SWITCHBACK)

        val summoned = TroopEntity(id = 3001L, type = TroopType.IRON_FOOTMAN, progress = 0.10f, isNeutralWave = false)
        val neutral = TroopEntity(id = 3002L, type = TroopType.IRON_FOOTMAN, progress = 0.10f, isNeutralWave = true)

        val ready = base.copy(
            waveTimer = 999f,
            incomeTimer = 999f,
            rival = base.rival.copy(troops = listOf(summoned, neutral))
        )

        // Player activates WAR_CRY -> Player goes on cooldown, Rival's lane gets frenziedSummonsTimer + WAR_CRY_BURST at spawnGate
        var afterCry = sim.applyCommand(ready, MatchCommand.ActivatePower(Side.PLAYER, CommanderPower.WAR_CRY))
        assertEquals(CommanderPower.WAR_CRY.cooldownSeconds, afterCry.player.warCryCooldown, 0.001f)
        assertTrue(afterCry.rival.isSummonsFrenzied)
        assertEquals(CommanderPower.WAR_CRY.durationSeconds, afterCry.rival.frenziedSummonsTimer, 0.001f)
        val burst = afterCry.rival.effects.firstOrNull { it.kind == EffectKind.WAR_CRY_BURST }
        assertNotNull(burst)
        assertEquals(ArenaMapLayout.spawnGate(BattleMap.TWIN_SWITCHBACK), burst!!.position)

        // Re-activating while on cooldown must be a no-op
        val repeatTry = sim.applyCommand(afterCry, MatchCommand.ActivatePower(Side.PLAYER, CommanderPower.WAR_CRY))
        assertEquals(afterCry.rival.effects.size, repeatTry.rival.effects.size)

        // Step 2.0 seconds (40 * 0.05s) and compare progress delta of summoned vs neutral troop
        repeat(40) {
            afterCry = sim.step(afterCry, 0.05f, opponentController = null)
        }
        val summonedAfter = afterCry.rival.troops.first { it.id == 3001L }
        val neutralAfter = afterCry.rival.troops.first { it.id == 3002L }
        val summonedDelta = summonedAfter.progress - 0.10f
        val neutralDelta = neutralAfter.progress - 0.10f

        assertEquals(
            "Summoned troop must move 1.35x faster than neutral wave troop during War Cry",
            neutralDelta * ArenaMapLayout.WAR_CRY_SPEED_MULTIPLIER,
            summonedDelta,
            0.005f
        )

        // Step another 3.1 seconds (total 5.1s > 5.0s duration) -> frenzy expires
        repeat(62) {
            afterCry = sim.step(afterCry, 0.05f, opponentController = null)
        }
        assertFalse("War Cry frenzy should expire after 5.0s", afterCry.rival.isSummonsFrenzied)
    }

    @Test
    fun bossWaveChampions_spawnStrictlyEveryFiveWavesWithScaledHpDoubleBountyAndExtraBreachDamage() {
        // 1. Verify catalog boss schedule: strictly every 5 waves (R5, R10, R15, R20, R25)
        for (r in 1..25) {
            val expectedBoss = (r % 5 == 0)
            assertEquals(
                "Round $r boss flag mismatch (expected $expectedBoss)",
                expectedBoss,
                GameCatalog.roundWaveSpec(r).hasBoss
            )
        }
        assertFalse("Round 15 is the final named round before overtime", GameCatalog.roundWaveSpec(15).isOvertime)
        assertTrue("Round 16 starts Overtime Surges", GameCatalog.roundWaveSpec(16).isOvertime)

        val sim = MatchSimulation()
        // 2. Trigger Round 5 wave launch directly and verify lead unit is a Boss Champion with BOSS_HP_MULTIPLIER
        val beforeRound5 = sim.createInitialState(AiDifficulty.EASY).copy(
            currentRound = 4,
            waveTimer = 0.02f,
            nextWaveSpec = GameCatalog.roundWaveSpec(5)
        )
        val round5State = sim.step(beforeRound5, 0.05f, opponentController = null)
        val r5Spec = GameCatalog.roundWaveSpec(5)
        val bossVanguard = round5State.player.troops.first()
        assertTrue("Round 5 lead vanguard must be marked isBoss", bossVanguard.isBoss)
        assertEquals(r5Spec.troops.first(), bossVanguard.type)
        val expectedBossHp = r5Spec.troops.first().maxHp * r5Spec.hpMultiplier * ArenaMapLayout.BOSS_HP_MULTIPLIER
        assertEquals(expectedBossHp, bossVanguard.maxHp, 0.05f)
        assertTrue("Queued escort troops must not be bosses", round5State.player.pendingSpawns.none { it.isBoss })
        assertEquals(r5Spec.troops.first().killBounty * 2, bossVanguard.killBounty)
        assertEquals(r5Spec.troops.first().castleDamage + 1, bossVanguard.castleDamage)

        // 3. Verify Round 15 and Round 20 (Overtime Boss) launch Boss Siege Rams while Round 16 does NOT
        val beforeRound15 = sim.createInitialState(AiDifficulty.EASY).copy(
            currentRound = 14,
            waveTimer = 0.02f,
            nextWaveSpec = GameCatalog.roundWaveSpec(15)
        )
        val round15State = sim.step(beforeRound15, 0.05f, opponentController = null)
        val round15Boss = round15State.player.troops.first()
        assertTrue(round15Boss.isBoss)
        assertEquals(TroopType.SIEGE_RAM, round15Boss.type)
        assertEquals(TroopType.SIEGE_RAM.castleDamage + 1, round15Boss.castleDamage)

        val beforeRound20 = sim.createInitialState(AiDifficulty.EASY).copy(
            currentRound = 19,
            waveTimer = 0.02f,
            nextWaveSpec = GameCatalog.roundWaveSpec(20)
        )
        val round20State = sim.step(beforeRound20, 0.05f, opponentController = null)
        val overtimeBoss = round20State.player.troops.first()
        assertTrue("Round 20 Overtime must launch a Boss Champion", overtimeBoss.isBoss)
        assertEquals(TroopType.IRON_BEHEMOTH, overtimeBoss.type)

        // 4. Verify killing a Boss grants 2x killBounty
        val weakBoss = bossVanguard.copy(id = 4001L, progress = 0.25f, hp = 5f)
        val killState = sim.createInitialState(AiDifficulty.EASY).copy(
            player = sim.createInitialState(AiDifficulty.EASY).player.copy(
                towers = mapOf(2 to TowerEntity(slotIndex = 2, type = TowerType.FROST, level = 1)),
                troops = listOf(weakBoss)
            )
        )
        val goldBeforeKill = killState.player.gold
        val afterBossKill = sim.step(killState, 0.05f, opponentController = null)
        assertTrue(afterBossKill.player.troops.isEmpty())
        assertEquals(goldBeforeKill + weakBoss.type.killBounty * 2, afterBossKill.player.gold)
        assertTrue(afterBossKill.player.effects.any { it.kind == EffectKind.DEATH_BURST })

        // 5. Verify Boss breach deals type.castleDamage + 1
        val breachingBoss = bossVanguard.copy(id = 4002L, progress = 0.999f)
        val breachState = sim.createInitialState(AiDifficulty.EASY).copy(
            player = sim.createInitialState(AiDifficulty.EASY).player.copy(troops = listOf(breachingBoss))
        )
        val afterBreach = sim.step(breachState, 0.05f, opponentController = null)
        assertEquals(
            ArenaMapLayout.STARTING_CASTLE_HP - (breachingBoss.type.castleDamage + 1),
            afterBreach.player.castleHp
        )
    }

    @Test
    fun warCleric_healsDamagedNearbyAlliesAndEmitsHealPulse() {
        val sim = MatchSimulation()
        val damagedBehemoth = TroopEntity(
            id = 5001L,
            type = TroopType.IRON_BEHEMOTH,
            progress = 0.35f,
            hp = 900f,
            maxHp = TroopType.IRON_BEHEMOTH.maxHp,
            isNeutralWave = false
        )
        val cleric = TroopEntity(
            id = 5002L,
            type = TroopType.WAR_CLERIC,
            progress = 0.33f,
            hp = TroopType.WAR_CLERIC.maxHp,
            maxHp = TroopType.WAR_CLERIC.maxHp,
            isNeutralWave = false,
            healCooldown = 0.02f
        )
        val base = sim.createInitialState(AiDifficulty.EASY)
        val state = base.copy(
            player = base.player.copy(troops = listOf(damagedBehemoth, cleric))
        )

        val stepped = sim.step(state, 0.05f, opponentController = null)
        val healedBehemoth = stepped.player.troops.first { it.id == 5001L }
        val refreshedCleric = stepped.player.troops.first { it.id == 5002L }

        assertEquals(900f + TroopType.WAR_CLERIC.healAmount, healedBehemoth.hp, 0.05f)
        assertEquals(TroopType.WAR_CLERIC.healIntervalSeconds, refreshedCleric.healCooldown, 0.05f)
        assertTrue(
            "Battle Cleric must emit a HEAL_PULSE visual effect when healing",
            stepped.player.effects.any { it.kind == EffectKind.HEAL_PULSE }
        )
    }

    @Test
    fun lateRounds_accelerateTroopSpawningAndSupportHigherMaxEconomy() {
        assertTrue("Max passive eco should be >= 300g", ArenaMapLayout.MAX_PASSIVE_INCOME >= 300)
        assertTrue(
            "Late-round summon cooldowns must be significantly faster than Round 1",
            TroopType.SIEGE_RAM.sendCooldownForRound(16) < TroopType.SIEGE_RAM.sendCooldownForRound(1) * 0.55f
        )
        assertTrue(
            "Late-round summon spawn spacing must be faster than Round 1",
            ArenaMapLayout.summonSpawnSpacingSeconds(16) < ArenaMapLayout.summonSpawnSpacingSeconds(1) * 0.55f
        )
        assertTrue(
            "Late-round automatic wave spawn spacing must be faster than Round 1",
            GameCatalog.roundWaveSpec(16).spawnIntervalSeconds < GameCatalog.roundWaveSpec(1).spawnIntervalSeconds * 0.5f
        )
    }

    @Test
    fun rebalancedMatch_lastsOverFiveMinutesAndFinishesDecisively() {
        assertTrue("R1 automatic wave should be softer than 1.0x", GameCatalog.roundWaveSpec(1).hpMultiplier < 1.0f)
        assertTrue("R10 automatic wave should remain manageable (<= 1.25x)", GameCatalog.roundWaveSpec(10).hpMultiplier <= 1.25f)

        val sim = MatchSimulation()
        val rivalAi = TacticalAiCommander(AiDifficulty.HARD, random = Random(42))
        val playerMirrorAi = TacticalAiCommander(AiDifficulty.HARD, random = Random(99))
        var state = sim.createInitialState(AiDifficulty.HARD, BattleMap.KINGSROAD_CROSSING)

        val dt = 0.1f
        val maxSimSeconds = 720f
        while (!state.isFinished && state.elapsedSeconds < maxSimSeconds) {
            val swappedForPlayer = state.copy(
                player = state.rival.copy(side = Side.PLAYER),
                rival = state.player.copy(side = Side.RIVAL)
            )
            val playerCmds = playerMirrorAi.decideCommands(swappedForPlayer, dt).map { cmd ->
                when (cmd) {
                    is MatchCommand.BuildTower -> cmd.copy(side = Side.PLAYER)
                    is MatchCommand.UpgradeTower -> cmd.copy(side = Side.PLAYER)
                    is MatchCommand.SellTower -> cmd.copy(side = Side.PLAYER)
                    is MatchCommand.CycleTargeting -> cmd.copy(side = Side.PLAYER)
                    is MatchCommand.SummonTroop -> cmd.copy(side = Side.PLAYER)
                    is MatchCommand.ActivatePower -> cmd.copy(side = Side.PLAYER)
                }
            }
            for (c in playerCmds) {
                state = sim.applyCommand(state, c)
            }
            state = sim.step(state, dt, opponentController = rivalAi)
        }

        assertTrue(
            "Mirrored HARD duel should last over 5 minutes (300s), ended at ${state.elapsedSeconds}s (Round ${state.currentRound})",
            state.elapsedSeconds >= 300f
        )
        assertTrue(
            "Mirrored HARD duel must finish decisively instead of stalling forever (still alive at ${state.elapsedSeconds}s, P=${state.player.castleHp}HP, R=${state.rival.castleHp}HP)",
            state.isFinished
        )
    }

    @Test
    fun aiCommander_usesPyreAndCommanderPowersAcrossAllThreeMaps() {
        val sim = MatchSimulation()

        // 1. HARD AI builds Pyre against armored threats when affordable, and activates OVERCHARGE + WAR_CRY
        val base = sim.createInitialState(AiDifficulty.HARD, BattleMap.TWIN_SWITCHBACK)
        val ai = TacticalAiCommander(AiDifficulty.HARD, random = Random(11))
        val pressuredState = base.copy(
            elapsedSeconds = 45f,
            currentRound = 4,
            rival = base.rival.copy(
                gold = 140,
                towers = mapOf(1 to TowerEntity(slotIndex = 1, type = TowerType.ARCHER, level = 1)),
                troops = listOf(
                    TroopEntity(id = 5001L, type = TroopType.RUNE_GOLEM, progress = 0.35f, hp = 290f, maxHp = 290f)
                )
            ),
            player = base.player.copy(
                troops = listOf(
                    TroopEntity(id = 5002L, type = TroopType.RUNE_GOLEM, progress = 0.20f, isNeutralWave = false)
                )
            )
        )
        val cmds = ai.decideCommands(pressuredState, 1.0f)
        assertTrue(
            "HARD AI should build PYRE against armored threat when pairing with Archer",
            cmds.any { it is MatchCommand.BuildTower && it.towerType == TowerType.PYRE }
        )
        assertTrue(
            "HARD AI should activate OVERCHARGE defensively when threatened",
            cmds.any { it is MatchCommand.ActivatePower && it.power == CommanderPower.OVERCHARGE }
        )
        assertTrue(
            "HARD AI should activate WAR_CRY offensively when a summoned Rune Golem marches on Player's lane",
            cmds.any { it is MatchCommand.ActivatePower && it.power == CommanderPower.WAR_CRY }
        )

        // 2. Also verify WAR_CRY triggers for 3+ summoned Goblins on MEDIUM difficulty
        val mediumAi = TacticalAiCommander(AiDifficulty.MEDIUM, random = Random(17))
        val swarmPushState = base.copy(
            difficulty = AiDifficulty.MEDIUM,
            player = base.player.copy(
                troops = listOf(
                    TroopEntity(id = 5101L, type = TroopType.GOBLIN_RAIDER, progress = 0.15f, isNeutralWave = false),
                    TroopEntity(id = 5102L, type = TroopType.GOBLIN_RAIDER, progress = 0.25f, isNeutralWave = false),
                    TroopEntity(id = 5103L, type = TroopType.GOBLIN_RAIDER, progress = 0.35f, isNeutralWave = false)
                )
            )
        )
        val mediumCmds = mediumAi.decideCommands(swarmPushState, 1.0f)
        assertTrue(
            "MEDIUM AI should activate WAR_CRY when 3+ summoned troops march on Player's lane",
            mediumCmds.any { it is MatchCommand.ActivatePower && it.power == CommanderPower.WAR_CRY }
        )

        // 3. Run full 30-second live simulation across all 3 BattleMaps with HARD AI
        for (map in BattleMap.entries) {
            val mapAi = TacticalAiCommander(AiDifficulty.HARD, random = Random(42))
            var state = sim.createInitialState(AiDifficulty.HARD, map)
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 0, TowerType.ARCHER))
            repeat(600) {
                if (!state.isFinished) {
                    state = sim.step(state, 0.05f, opponentController = mapAi)
                }
            }
            assertEquals(map, state.map)
            assertTrue("AI should build towers cleanly on $map", state.rival.towers.isNotEmpty())
            assertTrue(
                "AI tower slots must be valid on $map",
                state.rival.towers.keys.all { it in ArenaMapLayout.buildPlots(map).indices }
            )
            assertTrue(
                "AI should summon troops cleanly on $map",
                state.rival.totalTroopsSent > 0
            )
        }
    }

    @Test
    fun speedMultiplier_3x_matches1xSubstepSimulation() {
        val sim = MatchSimulation()
        var s1 = sim.createInitialState(AiDifficulty.SOVEREIGN, BattleMap.CITADEL_GAUNTLET)
        var s3 = sim.createInitialState(AiDifficulty.SOVEREIGN, BattleMap.CITADEL_GAUNTLET).copy(speedMultiplier = 3)

        s1 = sim.applyCommand(s1, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.PYRE))
        s3 = sim.applyCommand(s3, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.PYRE))

        val ai1 = TacticalAiCommander(AiDifficulty.SOVEREIGN, random = Random(123))
        val ai3 = TacticalAiCommander(AiDifficulty.SOVEREIGN, random = Random(123))

        // 300 steps at 1x == 100 steps at 3x (15.0 simulated seconds)
        repeat(300) { s1 = sim.step(s1, 0.05f, opponentController = ai1) }
        repeat(100) { s3 = sim.step(s3, 0.05f, opponentController = ai3) }

        assertEquals(s1.elapsedSeconds, s3.elapsedSeconds, 0.001f)
        assertEquals(s1.currentRound, s3.currentRound)
        assertEquals(s1.player.gold, s3.player.gold)
        assertEquals(s1.rival.gold, s3.rival.gold)
        assertEquals(s1.player.castleHp, s3.player.castleHp)
        assertEquals(s1.rival.castleHp, s3.rival.castleHp)
        assertEquals(s1.rival.towers.size, s3.rival.towers.size)
    }

    @Test
    fun longMatchStress_allMapsAndSovereignAi_stayBoundedAndHealthy() {
        val sim = MatchSimulation()
        for (map in BattleMap.entries) {
            val ai = TacticalAiCommander(AiDifficulty.SOVEREIGN, random = Random(77))
            var state = sim.createInitialState(AiDifficulty.SOVEREIGN, map)
            // Build a sturdy Frost + Pyre + Archer player defense so the match runs deep into rounds
            state = state.copy(player = state.player.copy(gold = 400))
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 1, TowerType.FROST))
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 2, TowerType.PYRE))
            state = sim.applyCommand(state, MatchCommand.BuildTower(Side.PLAYER, 0, TowerType.ARCHER))

            // Simulate 150 seconds (3,000 ticks at 0.05s)
            repeat(3000) {
                if (!state.isFinished) {
                    state = sim.step(state, 0.05f, opponentController = ai)
                    // Integrity invariants on every tick
                    assertTrue(state.player.gold >= 0 && state.rival.gold >= 0)
                    assertTrue(state.player.incomePerTick <= ArenaMapLayout.MAX_PASSIVE_INCOME)
                    assertTrue(state.rival.incomePerTick <= ArenaMapLayout.MAX_PASSIVE_INCOME)
                    assertTrue(state.player.effects.size < 250 && state.rival.effects.size < 250)
                    assertTrue(state.player.projectiles.size < 120 && state.rival.projectiles.size < 120)
                }
            }

            assertTrue("Sovereign AI on $map should build multiple towers", state.rival.towers.size >= 3)
            assertTrue("Sovereign AI on $map should summon attackers", state.rival.totalTroopsSent >= 3)
            assertTrue("Sovereign AI income on $map must stay bounded", state.rival.incomePerTick <= ArenaMapLayout.MAX_PASSIVE_INCOME)
        }
    }

    @Test
    fun level4Specializations_archerVolleyVsVenom_andBranchAbilitiesWork() {
        val sim = MatchSimulation()

        // 1. Archer Lv.4A Sovereign Volley fires 3 simultaneous projectiles
        var stateA = sim.createInitialState(AiDifficulty.EASY)
        stateA = stateA.copy(
            player = stateA.player.copy(
                gold = 3000,
                troops = listOf(
                    TroopEntity(1L, TroopType.RUNE_GOLEM, progress = 0.14f, hp = 900f, maxHp = 900f),
                    TroopEntity(2L, TroopType.RUNE_GOLEM, progress = 0.16f, hp = 900f, maxHp = 900f),
                    TroopEntity(3L, TroopType.RUNE_GOLEM, progress = 0.18f, hp = 900f, maxHp = 900f)
                )
            )
        )
        stateA = sim.applyCommand(stateA, MatchCommand.BuildTower(Side.PLAYER, 0, TowerType.ARCHER))
        stateA = sim.applyCommand(stateA, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateA = sim.applyCommand(stateA, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateA = sim.applyCommand(stateA, MatchCommand.UpgradeTower(Side.PLAYER, 0, com.example.game.model.TowerBranch.A))
        assertEquals(com.example.game.model.TowerBranch.A, stateA.player.towers[0]?.branch)
        stateA = sim.step(stateA, 0.05f, opponentController = null)
        assertEquals("Lv.4A Sovereign Volley should fire 3 arrows", 3, stateA.player.projectiles.size)

        // 2. Archer Lv.4B Venomwood Marksman applies armor-ignoring Poison DoT
        var stateB = sim.createInitialState(AiDifficulty.EASY)
        stateB = stateB.copy(
            player = stateB.player.copy(
                gold = 3000,
                troops = listOf(
                    TroopEntity(10L, TroopType.IRON_BEHEMOTH, progress = 0.16f, hp = 1500f, maxHp = 1500f)
                )
            )
        )
        stateB = sim.applyCommand(stateB, MatchCommand.BuildTower(Side.PLAYER, 0, TowerType.ARCHER))
        stateB = sim.applyCommand(stateB, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateB = sim.applyCommand(stateB, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateB = sim.applyCommand(stateB, MatchCommand.UpgradeTower(Side.PLAYER, 0, com.example.game.model.TowerBranch.B))
        assertEquals(com.example.game.model.TowerBranch.B, stateB.player.towers[0]?.branch)
        repeat(10) { stateB = sim.step(stateB, 0.05f, opponentController = null) }
        val poisonedTarget = stateB.player.troops.firstOrNull { it.id == 10L }
        assertTrue("Lv.4B Venomwood Marksman must poison hit target", poisonedTarget?.isPoisoned == true)

        // 3. Frost Lv.4B Brittle Rime applies +28% vulnerability multiplier
        var stateFrost = sim.createInitialState(AiDifficulty.EASY)
        stateFrost = stateFrost.copy(
            player = stateFrost.player.copy(
                gold = 3000,
                troops = listOf(
                    TroopEntity(20L, TroopType.IRON_BEHEMOTH, progress = 0.16f, hp = 1500f, maxHp = 1500f)
                )
            )
        )
        stateFrost = sim.applyCommand(stateFrost, MatchCommand.BuildTower(Side.PLAYER, 0, TowerType.FROST))
        stateFrost = sim.applyCommand(stateFrost, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateFrost = sim.applyCommand(stateFrost, MatchCommand.UpgradeTower(Side.PLAYER, 0))
        stateFrost = sim.applyCommand(stateFrost, MatchCommand.UpgradeTower(Side.PLAYER, 0, com.example.game.model.TowerBranch.B))
        stateFrost = sim.step(stateFrost, 0.05f, opponentController = null)
        val brittleTarget = stateFrost.player.troops.firstOrNull { it.id == 20L }
        assertTrue("Lv.4B Brittle Rime must mark targets Brittle", brittleTarget?.isBrittle == true)
    }
}
