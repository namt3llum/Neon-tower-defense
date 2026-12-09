package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleState
import com.example.game.model.EffectKind
import com.example.game.model.GameCatalog
import com.example.game.model.KingdomState
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import com.example.game.model.PendingSpawn
import com.example.game.model.ProjectileEntity
import com.example.game.model.Side
import com.example.game.model.TargetingMode
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopEntity
import com.example.game.model.Vec2
import com.example.game.model.VisualEffect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

/**
 * Pure, stateless, deterministic 1v1 tower defense simulation engine.
 * Handles dual-arena combat, passive Eco income drop ticks, standard round waves,
 * additional summoned attackers via clean spawn queues, armor/chain/frost/chill-synergy/splash
 * tower mechanics, and command validation.
 */
class MatchSimulation {

    fun createInitialState(difficulty: AiDifficulty): BattleState {
        return BattleState(
            difficulty = difficulty,
            player = KingdomState(
                side = Side.PLAYER,
                gold = ArenaMapLayout.PLAYER_STARTING_GOLD,
                baseIncomePerTick = ArenaMapLayout.PLAYER_STARTING_INCOME
            ),
            rival = KingdomState(
                side = Side.RIVAL,
                gold = difficulty.startingGold,
                baseIncomePerTick = difficulty.startingIncome
            ),
            elapsedSeconds = 0f,
            incomeTimer = ArenaMapLayout.INCOME_TICK_SECONDS,
            waveTimer = ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS,
            currentRound = 0,
            nextWaveSpec = GameCatalog.roundWaveSpec(1),
            activeRoundTitle = "Prep Phase",
            waveAlertTimer = 0f,
            nextEntityId = 1L
        )
    }

    fun applyCommand(state: BattleState, command: MatchCommand): BattleState {
        if (state.isFinished) return state

        var idCursor = state.nextEntityId
        fun allocId(): Long = idCursor++

        val updatedState = when (command) {
            is MatchCommand.BuildTower -> {
                if (command.slotIndex !in ArenaMapLayout.buildPlots.indices) return state
                val hadTowerBefore = (if (command.side == Side.PLAYER) state.player else state.rival)
                    .towers.containsKey(command.slotIndex)
                updateKingdom(state, command.side) { kingdom ->
                    if (command.slotIndex in kingdom.towers) return@updateKingdom kingdom
                    if (kingdom.gold < command.towerType.buildCost) return@updateKingdom kingdom
                    val newTower = TowerEntity(
                        slotIndex = command.slotIndex,
                        type = command.towerType,
                        level = 1
                    )
                    kingdom.copy(
                        gold = kingdom.gold - command.towerType.buildCost,
                        towers = kingdom.towers + (command.slotIndex to newTower),
                        totalTowersBuilt = kingdom.totalTowersBuilt + 1
                    )
                }.let { updated ->
                    val builtNow = !hadTowerBefore && updated.player.towers.containsKey(command.slotIndex)
                    if (command.side == Side.PLAYER && builtNow) {
                        updated.copy(previewTowerType = null)
                    } else {
                        updated
                    }
                }
            }

            is MatchCommand.UpgradeTower -> {
                updateKingdom(state, command.side) { kingdom ->
                    val existing = kingdom.towers[command.slotIndex] ?: return@updateKingdom kingdom
                    val upgradeCost = existing.type.upgradeCostFrom(existing.level) ?: return@updateKingdom kingdom
                    if (kingdom.gold < upgradeCost) return@updateKingdom kingdom
                    val nextLevel = existing.level + 1
                    val tier = existing.type.tierSpec(nextLevel)
                    val plotPos = ArenaMapLayout.buildPlots[command.slotIndex]
                    val upgraded = existing.copy(
                        level = nextLevel,
                        upgradeFlash = 1f
                    )
                    val upgradeLabel = if (nextLevel >= TowerType.MAX_LEVEL) {
                        "MAX • ${tier.tierTitle}"
                    } else {
                        "Lv.$nextLevel ${tier.tierTitle}"
                    }
                    kingdom.copy(
                        gold = kingdom.gold - upgradeCost,
                        towers = kingdom.towers + (command.slotIndex to upgraded),
                        effects = kingdom.effects + VisualEffect(
                            id = allocId(),
                            kind = EffectKind.TOWER_UPGRADE,
                            position = plotPos,
                            radius = 0.08f + nextLevel * 0.015f,
                            label = upgradeLabel,
                            duration = 0.95f
                        )
                    )
                }
            }

            is MatchCommand.SellTower -> {
                updateKingdom(state, command.side) { kingdom ->
                    val existing = kingdom.towers[command.slotIndex] ?: return@updateKingdom kingdom
                    val refund = existing.type.sellRefundAt(existing.level)
                    val plotPos = ArenaMapLayout.buildPlots[command.slotIndex]
                    kingdom.copy(
                        gold = kingdom.gold + refund,
                        towers = kingdom.towers - command.slotIndex,
                        effects = kingdom.effects + VisualEffect(
                            id = allocId(),
                            kind = EffectKind.SELL_REFUND,
                            position = plotPos,
                            label = "+${refund}g",
                            duration = 0.75f
                        )
                    )
                }.let { updated ->
                    if (command.side == Side.PLAYER && state.selectedPlotIndex == command.slotIndex) {
                        updated.copy(selectedPlotIndex = null, previewTowerType = null)
                    } else {
                        updated
                    }
                }
            }

            is MatchCommand.CycleTargeting -> {
                updateKingdom(state, command.side) { kingdom ->
                    val existing = kingdom.towers[command.slotIndex] ?: return@updateKingdom kingdom
                    if (!existing.type.supportsTargeting) return@updateKingdom kingdom
                    kingdom.copy(
                        towers = kingdom.towers + (
                            command.slotIndex to existing.copy(
                                targetingMode = existing.targetingMode.next()
                            )
                            )
                    )
                }
            }

            is MatchCommand.SummonTroop -> handleSummonTroop(state, command, ::allocId)
        }

        return if (idCursor != updatedState.nextEntityId) {
            updatedState.copy(nextEntityId = idCursor)
        } else {
            updatedState
        }
    }

    private fun handleSummonTroop(
        state: BattleState,
        command: MatchCommand.SummonTroop,
        allocId: () -> Long
    ): BattleState {
        if (!command.troopType.isUnlocked(state.currentRound)) return state

        val sender = if (command.side == Side.PLAYER) state.player else state.rival
        val target = if (command.side == Side.PLAYER) state.rival else state.player
        val cooldown = sender.troopCooldowns[command.troopType] ?: 0f
        if (sender.gold < command.troopType.cost || cooldown > 0f) return state

        val maxBonus = (ArenaMapLayout.MAX_PASSIVE_INCOME - sender.baseIncomePerTick).coerceAtLeast(0)
        val newSummonedBonus = (sender.summonedIncomeBonus + command.troopType.incomeBonus).coerceAtMost(maxBonus)
        val actualEcoGain = newSummonedBonus - sender.summonedIncomeBonus
        val newIncome = (sender.baseIncomePerTick + newSummonedBonus).coerceAtMost(ArenaMapLayout.MAX_PASSIVE_INCOME)
        val ecoEffects = if (actualEcoGain > 0) {
            sender.effects + VisualEffect(
                id = allocId(),
                kind = EffectKind.ECO_GAIN,
                position = Vec2(0.84f, 0.42f),
                label = "+$actualEcoGain Eco",
                duration = 0.85f
            )
        } else {
            sender.effects
        }
        val updatedSender = sender.copy(
            gold = sender.gold - command.troopType.cost,
            summonedIncomeBonus = newSummonedBonus,
            peakIncome = max(sender.peakIncome, newIncome),
            totalTroopsSent = sender.totalTroopsSent + 1,
            troopCooldowns = sender.troopCooldowns + (command.troopType to command.troopType.sendCooldown),
            effects = ecoEffects
        )

        val hpMultiplier = GameCatalog.summonedHpMultiplier(state.currentRound)
        val hasQueuedSummon = target.pendingSpawns.any { !it.isNeutralWave }
        val hasTroopAtGate = target.troops.any { it.progress < 0.03f }

        val updatedTarget = if (!hasQueuedSummon && !hasTroopAtGate) {
            val scaledHp = command.troopType.maxHp * hpMultiplier
            val spawnedTroop = TroopEntity(
                id = allocId(),
                type = command.troopType,
                progress = 0f,
                hp = scaledHp,
                maxHp = scaledHp,
                isNeutralWave = false
            )
            target.copy(troops = target.troops + spawnedTroop)
        } else {
            val lastSummonDelay = target.pendingSpawns
                .filter { !it.isNeutralWave }
                .maxOfOrNull { it.delayRemaining } ?: 0f
            val pending = PendingSpawn(
                troopType = command.troopType,
                delayRemaining = lastSummonDelay + ArenaMapLayout.SUMMON_MIN_SPAWN_SPACING_SECONDS,
                isNeutralWave = false,
                hpMultiplier = hpMultiplier
            )
            target.copy(pendingSpawns = target.pendingSpawns + pending)
        }

        return if (command.side == Side.PLAYER) {
            state.copy(player = updatedSender, rival = updatedTarget)
        } else {
            state.copy(rival = updatedSender, player = updatedTarget)
        }
    }

    fun step(
        state: BattleState,
        rawDtSeconds: Float,
        opponentController: OpponentController?
    ): BattleState {
        if (state.isFinished || state.isPaused) return state

        val subDt = rawDtSeconds.coerceIn(0f, 0.05f)
        if (subDt <= 0f) return state

        val subSteps = state.speedMultiplier.coerceAtLeast(1)
        var current = state
        repeat(subSteps) {
            if (current.isFinished) return current
            current = stepSingle(current, subDt, opponentController)
        }
        return current
    }

    private fun stepSingle(
        state: BattleState,
        dt: Float,
        opponentController: OpponentController?
    ): BattleState {
        var idCursor = state.nextEntityId
        fun allocId(): Long = idCursor++

        var current = state.copy(
            elapsedSeconds = state.elapsedSeconds + dt,
            waveAlertTimer = (state.waveAlertTimer - dt).coerceAtLeast(0f)
        )

        // 1. Passive income drop interval tick (every 6 seconds)
        var nextIncomeTimer = current.incomeTimer - dt
        if (nextIncomeTimer <= 0f) {
            nextIncomeTimer += ArenaMapLayout.INCOME_TICK_SECONDS
            current = current.copy(
                player = applyIncomePayout(current.player, ::allocId),
                rival = applyIncomePayout(current.rival, ::allocId),
                incomeTimer = nextIncomeTimer
            )
        } else {
            current = current.copy(incomeTimer = nextIncomeTimer)
        }

        // 2. Standard mirrored round waves (prep delay 8s, then every 20s)
        var nextWaveTimer = current.waveTimer - dt
        if (nextWaveTimer <= 0f) {
            nextWaveTimer += ArenaMapLayout.WAVE_INTERVAL_SECONDS
            val launchedRound = current.currentRound + 1
            val waveSpec = GameCatalog.roundWaveSpec(launchedRound)
            val upcomingSpec = GameCatalog.roundWaveSpec(launchedRound + 1)

            val nextPlayerWithWave = enqueueRoundWave(current.player, waveSpec, ::allocId)
            val nextRivalWithWave = enqueueRoundWave(current.rival, waveSpec, ::allocId)

            current = current.copy(
                player = nextPlayerWithWave,
                rival = nextRivalWithWave,
                waveTimer = nextWaveTimer,
                currentRound = launchedRound,
                nextWaveSpec = upcomingSpec,
                activeRoundTitle = waveSpec.title,
                waveAlertTimer = 3.0f
            )
        } else {
            current = current.copy(waveTimer = nextWaveTimer)
        }

        // Persist entity IDs allocated before applying AI commands
        current = current.copy(nextEntityId = idCursor)

        // 3. Opponent AI commands
        val opponentCommands = opponentController?.decideCommands(current, dt).orEmpty()
        for (cmd in opponentCommands) {
            current = applyCommand(current, cmd)
        }

        // Resume entity ID cursor after AI commands
        idCursor = current.nextEntityId

        // 4. Advance both arenas independently
        val playerResult = stepKingdom(current.player, dt, ::allocId)
        val rivalResult = stepKingdom(current.rival, dt, ::allocId)
        val nextPlayer = playerResult.kingdom
        val nextRival = rivalResult.kingdom

        current = current.copy(
            player = nextPlayer,
            rival = nextRival,
            nextEntityId = idCursor
        )

        // 5. Check win/loss/draw condition using un-clamped HP overkill tie-break
        if (rivalResult.unclampedCastleHp <= 0 || playerResult.unclampedCastleHp <= 0) {
            val outcome = when {
                rivalResult.unclampedCastleHp <= 0 && playerResult.unclampedCastleHp > 0 ->
                    MatchOutcome.VICTORY
                playerResult.unclampedCastleHp <= 0 && rivalResult.unclampedCastleHp > 0 ->
                    MatchOutcome.DEFEAT
                playerResult.unclampedCastleHp > rivalResult.unclampedCastleHp ->
                    MatchOutcome.VICTORY
                rivalResult.unclampedCastleHp > playerResult.unclampedCastleHp ->
                    MatchOutcome.DEFEAT
                else -> MatchOutcome.DRAW
            }
            current = current.copy(
                matchSummary = MatchSummary(
                    difficulty = current.difficulty,
                    outcome = outcome,
                    durationSeconds = current.elapsedSeconds.toInt(),
                    roundsReached = maxOf(1, current.currentRound),
                    playerRemainingHp = nextPlayer.castleHp.coerceAtLeast(0),
                    rivalRemainingHp = nextRival.castleHp.coerceAtLeast(0),
                    playerPeakIncome = nextPlayer.peakIncome,
                    playerTroopsSent = nextPlayer.totalTroopsSent,
                    playerTowersBuilt = nextPlayer.totalTowersBuilt,
                    playerPassiveGold = nextPlayer.totalPassiveGoldEarned,
                    playerBountyGold = nextPlayer.totalBountyGoldEarned,
                    playerTroopsKilled = nextPlayer.totalTroopsKilled
                )
            )
        }

        return current
    }

    private fun enqueueRoundWave(
        kingdom: KingdomState,
        waveSpec: com.example.game.model.RoundWaveSpec,
        allocId: () -> Long
    ): KingdomState {
        if (waveSpec.troops.isEmpty()) return kingdom

        val firstType = waveSpec.troops.first()
        val firstHp = firstType.maxHp * waveSpec.hpMultiplier
        val vanguard = TroopEntity(
            id = allocId(),
            type = firstType,
            progress = 0f,
            hp = firstHp,
            maxHp = firstHp,
            isNeutralWave = true
        )

        val queuedRest = waveSpec.troops.drop(1).mapIndexed { idx, troopType ->
            PendingSpawn(
                troopType = troopType,
                delayRemaining = (idx + 1) * waveSpec.spawnIntervalSeconds,
                isNeutralWave = true,
                hpMultiplier = waveSpec.hpMultiplier
            )
        }

        return kingdom.copy(
            troops = kingdom.troops + vanguard,
            pendingSpawns = kingdom.pendingSpawns + queuedRest
        )
    }

    private fun applyIncomePayout(
        kingdom: KingdomState,
        allocId: () -> Long
    ): KingdomState {
        val payout = kingdom.incomePerTick
        return kingdom.copy(
            gold = kingdom.gold + payout,
            totalPassiveGoldEarned = kingdom.totalPassiveGoldEarned + payout,
            incomeFlash = 1f,
            effects = kingdom.effects + VisualEffect(
                id = allocId(),
                kind = EffectKind.INCOME_PAYOUT,
                position = Vec2(0.88f, 0.34f),
                label = "+${payout}g",
                duration = 0.95f
            )
        )
    }

    private data class KingdomStepResult(
        val kingdom: KingdomState,
        val unclampedCastleHp: Int
    )

    private fun stepKingdom(
        kingdom: KingdomState,
        dt: Float,
        allocId: () -> Long
    ): KingdomStepResult {
        val effects = kingdom.effects
            .map { it.copy(age = it.age + dt) }
            .filter { it.age < it.duration }
            .toMutableList()

        // Tick troop send cooldowns
        val nextCooldowns = kingdom.troopCooldowns
            .mapValues { (_, cd) -> (cd - dt).coerceAtLeast(0f) }
            .filterValues { it > 0f }

        var unclampedCastleHp = kingdom.castleHp
        var castleHitFlash = (kingdom.castleHitFlash - dt * 2.5f).coerceAtLeast(0f)
        val incomeFlash = (kingdom.incomeFlash - dt * 1.8f).coerceAtLeast(0f)
        var gold = kingdom.gold
        var totalBountyGold = kingdom.totalBountyGoldEarned
        var totalTroopsKilled = kingdom.totalTroopsKilled

        // 0. Process pending spawn queue cleanly into active troops
        val remainingPending = mutableListOf<PendingSpawn>()
        val newlySpawnedTroops = mutableListOf<TroopEntity>()
        for (pending in kingdom.pendingSpawns) {
            val nextDelay = pending.delayRemaining - dt
            if (nextDelay <= 0f) {
                val scaledHp = pending.troopType.maxHp * pending.hpMultiplier
                val initialProgress = (-nextDelay * pending.troopType.speed).coerceIn(0f, 0.04f)
                newlySpawnedTroops.add(
                    TroopEntity(
                        id = allocId(),
                        type = pending.troopType,
                        progress = initialProgress,
                        hp = scaledHp,
                        maxHp = scaledHp,
                        isNeutralWave = pending.isNeutralWave
                    )
                )
            } else {
                remainingPending.add(pending.copy(delayRemaining = nextDelay))
            }
        }

        // 1. Move troops along path & resolve castle breaches
        val activeTroops = mutableListOf<TroopEntity>()
        for (troop in kingdom.troops) {
            val nextSlowTimer = (troop.slowTimer - dt).coerceAtLeast(0f)
            val effectiveSlow = if (nextSlowTimer > 0f) troop.slowFactor else 1f
            val nextProgress = troop.progress + (troop.type.speed * effectiveSlow * dt)
            val nextHitFlash = (troop.hitFlashTimer - dt * 4f).coerceAtLeast(0f)

            if (nextProgress >= 1f) {
                unclampedCastleHp -= troop.type.castleDamage
                castleHitFlash = 1f
                effects.add(
                    VisualEffect(
                        id = allocId(),
                        kind = EffectKind.CASTLE_BREACH,
                        position = ArenaMapLayout.castleGate,
                        radius = 0.08f,
                        label = "-${troop.type.castleDamage} HP",
                        duration = 0.75f
                    )
                )
            } else {
                activeTroops.add(
                    troop.copy(
                        progress = nextProgress,
                        slowTimer = nextSlowTimer,
                        slowFactor = effectiveSlow,
                        hitFlashTimer = nextHitFlash,
                        walkPhase = troop.walkPhase + dt * (8f * effectiveSlow)
                    )
                )
            }
        }
        activeTroops.addAll(newlySpawnedTroops)

        // Mutable map for quick troop damage application
        val troopMap = activeTroops.associateBy { it.id }.toMutableMap()
        val deadTroopIds = mutableSetOf<Long>()
        val towerKillsGained = mutableMapOf<Int, Int>()

        fun applyDamageToTroop(
            troopId: Long,
            rawDamage: Float,
            armorPiercing: Boolean,
            sourceTowerType: TowerType,
            sourceSlotIndex: Int,
            sourceTowerLevel: Int = 1,
            slowFactor: Float = 1f,
            slowDuration: Float = 0f
        ) {
            val t = troopMap[troopId] ?: return
            if (troopId in deadTroopIds) return

            val chillMultiplier = if (t.isSlowed && sourceTowerType.hasChillSynergy) {
                sourceTowerType.chillBonusMultiplierAt(sourceTowerLevel)
            } else {
                1f
            }
            val boostedDamage = rawDamage * chillMultiplier
            val effectiveDamage = if (armorPiercing) {
                boostedDamage
            } else {
                max(boostedDamage - t.type.armor, boostedDamage * 0.25f)
            }

            val nextHp = t.hp - effectiveDamage
            if (nextHp <= 0f) {
                deadTroopIds.add(troopId)
                troopMap.remove(troopId)
                gold += t.type.killBounty
                totalBountyGold += t.type.killBounty
                totalTroopsKilled += 1
                towerKillsGained[sourceSlotIndex] = (towerKillsGained[sourceSlotIndex] ?: 0) + 1
                effects.add(
                    VisualEffect(
                        id = allocId(),
                        kind = EffectKind.KILL_BOUNTY,
                        position = t.position,
                        label = "+${t.type.killBounty}g",
                        duration = 0.7f
                    )
                )
            } else {
                var appliedSlow = t.slowFactor
                var appliedSlowTimer = t.slowTimer
                if (slowDuration > 0f && slowFactor < 0.99f) {
                    when {
                        t.slowTimer <= 0f -> {
                            appliedSlow = slowFactor
                            appliedSlowTimer = slowDuration
                        }
                        slowFactor < t.slowFactor - 0.001f -> {
                            appliedSlow = slowFactor
                            appliedSlowTimer = max(t.slowTimer, slowDuration)
                        }
                        abs(slowFactor - t.slowFactor) <= 0.001f -> {
                            appliedSlowTimer = max(t.slowTimer, slowDuration)
                        }
                        // Weaker slow must not extend a stronger slow's remaining duration
                    }
                }
                troopMap[troopId] = t.copy(
                    hp = nextHp,
                    hitFlashTimer = 1f,
                    slowFactor = appliedSlow,
                    slowTimer = appliedSlowTimer
                )
            }
        }

        // 2. Advance projectiles & resolve impacts
        val survivingProjectiles = mutableListOf<ProjectileEntity>()
        for (proj in kingdom.projectiles) {
            val targetTroop = troopMap[proj.targetTroopId]
            val targetPos = targetTroop?.position ?: proj.lastKnownTargetPos
            val dist = proj.current.distanceTo(targetPos)
            val stepDist = proj.speed * dt

            if (dist <= stepDist + 0.018f) {
                // Impact!
                when (proj.sourceTowerType) {
                    TowerType.BOMBARD -> {
                        val allTargets = troopMap.values.filter {
                            it.progress >= 0f && it.position.distanceTo(targetPos) <= proj.splashRadius
                        }
                        for (t in allTargets) {
                            applyDamageToTroop(
                                troopId = t.id,
                                rawDamage = proj.damage,
                                armorPiercing = proj.armorPiercing,
                                sourceTowerType = proj.sourceTowerType,
                                sourceSlotIndex = proj.sourceSlotIndex,
                                sourceTowerLevel = proj.towerLevel
                            )
                        }
                        effects.add(
                            VisualEffect(
                                id = allocId(),
                                kind = EffectKind.BOMBARD_BLAST,
                                position = targetPos,
                                radius = proj.splashRadius,
                                duration = if (proj.towerLevel >= 4) 0.46f else 0.38f
                            )
                        )
                    }

                    TowerType.ARCANE -> {
                        if (targetTroop != null) {
                            applyDamageToTroop(
                                troopId = targetTroop.id,
                                rawDamage = proj.damage,
                                armorPiercing = true,
                                sourceTowerType = proj.sourceTowerType,
                                sourceSlotIndex = proj.sourceSlotIndex,
                                sourceTowerLevel = proj.towerLevel
                            )
                            effects.add(
                                VisualEffect(
                                    id = allocId(),
                                    kind = EffectKind.ARROW_HIT,
                                    position = targetPos,
                                    radius = 0.030f + proj.towerLevel * 0.004f,
                                    duration = 0.22f
                                )
                            )
                            // Chain lightning bounces only when primary target was alive on impact
                            var lastPos = targetPos
                            val hitIds = mutableSetOf(proj.targetTroopId)
                            repeat(proj.chainCount) {
                                val nextBounce = troopMap.values
                                    .filter {
                                        it.id !in hitIds &&
                                            it.progress >= 0f &&
                                            it.position.distanceTo(lastPos) <= 0.17f
                                    }
                                    .minByOrNull { it.position.distanceTo(lastPos) }
                                if (nextBounce != null) {
                                    hitIds.add(nextBounce.id)
                                    val bouncePos = nextBounce.position
                                    applyDamageToTroop(
                                        troopId = nextBounce.id,
                                        rawDamage = proj.damage * 0.65f,
                                        armorPiercing = true,
                                        sourceTowerType = proj.sourceTowerType,
                                        sourceSlotIndex = proj.sourceSlotIndex,
                                        sourceTowerLevel = proj.towerLevel
                                    )
                                    effects.add(
                                        VisualEffect(
                                            id = allocId(),
                                            kind = EffectKind.ARCANE_CHAIN,
                                            position = lastPos,
                                            secondaryPosition = bouncePos,
                                            duration = 0.24f
                                        )
                                    )
                                    lastPos = bouncePos
                                }
                            }
                        }
                    }

                    else -> {
                        if (targetTroop != null) {
                            applyDamageToTroop(
                                troopId = targetTroop.id,
                                rawDamage = proj.damage,
                                armorPiercing = proj.armorPiercing,
                                sourceTowerType = proj.sourceTowerType,
                                sourceSlotIndex = proj.sourceSlotIndex,
                                sourceTowerLevel = proj.towerLevel,
                                slowFactor = proj.slowFactor,
                                slowDuration = proj.slowDuration
                            )
                            effects.add(
                                VisualEffect(
                                    id = allocId(),
                                    kind = EffectKind.ARROW_HIT,
                                    position = targetPos,
                                    radius = 0.022f + proj.towerLevel * 0.004f,
                                    duration = 0.18f
                                )
                            )
                        }
                    }
                }
            } else {
                val ratio = (stepDist / dist.coerceAtLeast(0.0001f)).coerceAtMost(1f)
                val nextPos = Vec2(
                    x = proj.current.x + (targetPos.x - proj.current.x) * ratio,
                    y = proj.current.y + (targetPos.y - proj.current.y) * ratio
                )
                survivingProjectiles.add(
                    proj.copy(
                        current = nextPos,
                        lastKnownTargetPos = targetPos
                    )
                )
            }
        }

        // 3. Towers acquire targets and fire
        val updatedTowers = mutableMapOf<Int, TowerEntity>()
        for ((slotIdx, tower) in kingdom.towers) {
            val plotPos = ArenaMapLayout.buildPlots[slotIdx]
            val wasCoolingDown = tower.cooldownRemaining > 0f
            val rawNextCd = tower.cooldownRemaining - dt
            val clampedNextCd = rawNextCd.coerceAtLeast(0f)
            val nextPulse = (tower.firePulse - dt * 4.5f).coerceAtLeast(0f)
            val nextUpgradeFlash = (tower.upgradeFlash - dt * 1.6f).coerceAtLeast(0f)
            val range = tower.type.rangeAt(tower.level)

            val inRange = troopMap.values.filter {
                it.progress >= 0f && it.position.distanceTo(plotPos) <= range
            }

            if (rawNextCd <= 0f && inRange.isNotEmpty()) {
                val fireInterval = tower.type.fireIntervalAt(tower.level)
                val nextCooldownAfterShot = if (wasCoolingDown) {
                    (fireInterval + rawNextCd).coerceAtLeast(0f)
                } else {
                    fireInterval
                }

                if (tower.type == TowerType.FROST) {
                    val dmg = tower.type.damageAt(tower.level)
                    val slow = tower.type.slowFactorAt(tower.level)
                    val dur = tower.type.slowDurationAt(tower.level)
                    for (t in inRange) {
                        applyDamageToTroop(
                            troopId = t.id,
                            rawDamage = dmg,
                            armorPiercing = true,
                            sourceTowerType = TowerType.FROST,
                            sourceSlotIndex = slotIdx,
                            sourceTowerLevel = tower.level,
                            slowFactor = slow,
                            slowDuration = dur
                        )
                    }
                    effects.add(
                        VisualEffect(
                            id = allocId(),
                            kind = EffectKind.FROST_NOVA,
                            position = plotPos,
                            radius = range,
                            duration = if (tower.level >= 4) 0.50f else 0.42f
                        )
                    )
                    updatedTowers[slotIdx] = tower.copy(
                        cooldownRemaining = nextCooldownAfterShot,
                        firePulse = 1f,
                        upgradeFlash = nextUpgradeFlash
                    )
                } else {
                    val target = selectTarget(inRange, tower.targetingMode)
                    val targetPos = target.position
                    val angle = atan2(targetPos.y - plotPos.y, targetPos.x - plotPos.x)
                    val projSpeed = when (tower.type) {
                        TowerType.ARCHER -> 0.92f + (tower.level - 1) * 0.06f
                        TowerType.ARCANE -> 1.05f + (tower.level - 1) * 0.05f
                        TowerType.BOMBARD -> 0.62f + (tower.level - 1) * 0.03f
                        TowerType.FROST -> 0.80f
                    }
                    val baseDamage = tower.type.damageAt(tower.level)
                    val splashRadius = tower.type.splashRadiusAt(tower.level)
                    val slowFactor = tower.type.slowFactorAt(tower.level)
                    val slowDuration = tower.type.slowDurationAt(tower.level)
                    val chainCount = tower.type.chainTargetsAt(tower.level)

                    survivingProjectiles.add(
                        ProjectileEntity(
                            id = allocId(),
                            sourceTowerType = tower.type,
                            sourceSlotIndex = slotIdx,
                            towerLevel = tower.level,
                            from = plotPos,
                            current = plotPos,
                            targetTroopId = target.id,
                            lastKnownTargetPos = targetPos,
                            damage = baseDamage,
                            speed = projSpeed,
                            splashRadius = splashRadius,
                            slowFactor = slowFactor,
                            slowDuration = slowDuration,
                            chainCount = chainCount,
                            armorPiercing = tower.type.armorPiercing
                        )
                    )

                    // Archer Lv.3 (Twin-Bolt Keep) and Lv.4 (Sovereign Ballista) fire a secondary volley bolt
                    if (tower.type.volleyTargetsAt(tower.level) > 1) {
                        val remainingTargets = inRange.filter { it.id != target.id }
                        val secondaryTarget = if (remainingTargets.isNotEmpty()) {
                            selectTarget(remainingTargets, tower.targetingMode)
                        } else {
                            target
                        }
                        val secondaryDamageScale = when {
                            secondaryTarget.id != target.id && tower.level >= 4 -> 0.80f
                            secondaryTarget.id != target.id -> 0.65f
                            tower.level >= 4 -> 0.45f
                            else -> 0.35f
                        }
                        // Slight lateral offset from tower turret so twin bolts read distinctly in flight
                        val perpX = -kotlin.math.sin(angle) * 0.014f
                        val perpY = kotlin.math.cos(angle) * 0.014f
                        val twinStart = Vec2(plotPos.x + perpX, plotPos.y + perpY)
                        survivingProjectiles.add(
                            ProjectileEntity(
                                id = allocId(),
                                sourceTowerType = tower.type,
                                sourceSlotIndex = slotIdx,
                                towerLevel = tower.level,
                                from = twinStart,
                                current = twinStart,
                                targetTroopId = secondaryTarget.id,
                                lastKnownTargetPos = secondaryTarget.position,
                                damage = baseDamage * secondaryDamageScale,
                                speed = projSpeed * 0.94f,
                                splashRadius = splashRadius,
                                slowFactor = slowFactor,
                                slowDuration = slowDuration,
                                chainCount = chainCount,
                                armorPiercing = tower.type.armorPiercing
                            )
                        )
                    }

                    updatedTowers[slotIdx] = tower.copy(
                        cooldownRemaining = nextCooldownAfterShot,
                        aimAngleRadians = angle,
                        firePulse = 1f,
                        upgradeFlash = nextUpgradeFlash
                    )
                }
            } else {
                updatedTowers[slotIdx] = tower.copy(
                    cooldownRemaining = clampedNextCd,
                    firePulse = nextPulse,
                    upgradeFlash = nextUpgradeFlash
                )
            }
        }

        // Apply accumulated kill credits to surviving towers
        if (towerKillsGained.isNotEmpty()) {
            for ((slotIdx, kills) in towerKillsGained) {
                val tower = updatedTowers[slotIdx] ?: continue
                updatedTowers[slotIdx] = tower.copy(totalKills = tower.totalKills + kills)
            }
        }

        // Preserve stable ordering by progress so front-most troops draw cleanly on top
        val finalTroops = troopMap.values.sortedBy { it.progress }

        return KingdomStepResult(
            kingdom = kingdom.copy(
                gold = gold,
                castleHp = unclampedCastleHp.coerceAtLeast(0),
                castleHitFlash = castleHitFlash,
                incomeFlash = incomeFlash,
                towers = updatedTowers,
                troops = finalTroops,
                pendingSpawns = remainingPending,
                projectiles = survivingProjectiles,
                effects = effects,
                troopCooldowns = nextCooldowns,
                totalBountyGoldEarned = totalBountyGold,
                totalTroopsKilled = totalTroopsKilled
            ),
            unclampedCastleHp = unclampedCastleHp
        )
    }

    private fun selectTarget(candidates: List<TroopEntity>, mode: TargetingMode): TroopEntity {
        return when (mode) {
            TargetingMode.FIRST -> candidates.maxBy { it.progress }
            TargetingMode.STRONGEST -> candidates.maxBy { it.hp }
            TargetingMode.FASTEST -> candidates.maxBy { it.type.speed * it.slowFactor }
        }
    }

    private fun updateKingdom(
        state: BattleState,
        side: Side,
        transform: (KingdomState) -> KingdomState
    ): BattleState {
        return if (side == Side.PLAYER) {
            state.copy(player = transform(state.player))
        } else {
            state.copy(rival = transform(state.rival))
        }
    }
}
