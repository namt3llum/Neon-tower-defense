package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.BattleState
import com.example.game.model.CommanderPower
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
import kotlin.math.min

/**
 * Pure, stateless, deterministic 1v1 tower defense simulation engine.
 * Handles dual-arena combat across 3 symmetrical battlefields, passive Eco income drop ticks,
 * standard round waves with Boss Champions, additional summoned attackers via clean spawn queues,
 * active Commander Powers, armor/burn/armor-melt/chain/frost/chill-synergy/splash tower mechanics,
 * tower damage telemetry, and command validation.
 */
class MatchSimulation {

    fun createInitialState(
        difficulty: AiDifficulty,
        map: BattleMap = BattleMap.KINGSROAD_CROSSING
    ): BattleState {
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
            nextEntityId = 1L,
            map = map
        )
    }

    fun applyCommand(state: BattleState, command: MatchCommand): BattleState {
        if (state.isFinished) return state

        var idCursor = state.nextEntityId
        fun allocId(): Long = idCursor++

        val mapPlots = ArenaMapLayout.buildPlots(state.map)

        val updatedState = when (command) {
            is MatchCommand.BuildTower -> {
                if (command.slotIndex !in mapPlots.indices) return state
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
                if (command.slotIndex !in mapPlots.indices) return state
                updateKingdom(state, command.side) { kingdom ->
                    val existing = kingdom.towers[command.slotIndex] ?: return@updateKingdom kingdom
                    val upgradeCost = existing.type.upgradeCostFrom(existing.level) ?: return@updateKingdom kingdom
                    if (kingdom.gold < upgradeCost) return@updateKingdom kingdom
                    val nextLevel = existing.level + 1
                    val tier = existing.type.tierSpec(nextLevel)
                    val plotPos = mapPlots[command.slotIndex]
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
                if (command.slotIndex !in mapPlots.indices) return state
                updateKingdom(state, command.side) { kingdom ->
                    val existing = kingdom.towers[command.slotIndex] ?: return@updateKingdom kingdom
                    val refund = existing.type.sellRefundAt(existing.level)
                    val plotPos = mapPlots[command.slotIndex]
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

            is MatchCommand.ActivatePower -> handleActivatePower(state, command, ::allocId)
        }

        return if (idCursor != updatedState.nextEntityId) {
            updatedState.copy(nextEntityId = idCursor)
        } else {
            updatedState
        }
    }

    private fun handleActivatePower(
        state: BattleState,
        command: MatchCommand.ActivatePower,
        allocId: () -> Long
    ): BattleState {
        val sender = if (command.side == Side.PLAYER) state.player else state.rival
        val target = if (command.side == Side.PLAYER) state.rival else state.player

        return when (command.power) {
            CommanderPower.OVERCHARGE -> {
                if (sender.overchargeCooldown > 0f) return state
                val updatedSender = sender.copy(
                    overchargeTimer = CommanderPower.OVERCHARGE.durationSeconds,
                    overchargeCooldown = CommanderPower.OVERCHARGE.cooldownSeconds,
                    effects = sender.effects + VisualEffect(
                        id = allocId(),
                        kind = EffectKind.OVERCHARGE_PULSE,
                        position = ArenaMapLayout.castleGate(state.map),
                        radius = 0.28f,
                        label = "OVERCHARGE!",
                        duration = 0.85f
                    )
                )
                updateKingdom(state, command.side) { updatedSender }
            }

            CommanderPower.WAR_CRY -> {
                if (sender.warCryCooldown > 0f) return state
                val updatedSender = sender.copy(
                    warCryCooldown = CommanderPower.WAR_CRY.cooldownSeconds
                )
                val updatedTarget = target.copy(
                    frenziedSummonsTimer = CommanderPower.WAR_CRY.durationSeconds,
                    effects = target.effects + VisualEffect(
                        id = allocId(),
                        kind = EffectKind.WAR_CRY_BURST,
                        position = ArenaMapLayout.spawnGate(state.map),
                        radius = 0.24f,
                        label = "WAR CRY!",
                        duration = 0.85f
                    )
                )
                if (command.side == Side.PLAYER) {
                    state.copy(player = updatedSender, rival = updatedTarget)
                } else {
                    state.copy(rival = updatedSender, player = updatedTarget)
                }
            }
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
        val castleGate = ArenaMapLayout.castleGate(state.map)
        val ecoEffectPos = Vec2(
            x = (castleGate.x - 0.08f).coerceIn(0.10f, 0.90f),
            y = (castleGate.y + if (castleGate.y > 0.5f) -0.18f else 0.18f).coerceIn(0.10f, 0.90f)
        )
        val ecoEffects = if (actualEcoGain > 0) {
            sender.effects + VisualEffect(
                id = allocId(),
                kind = EffectKind.ECO_GAIN,
                position = ecoEffectPos,
                label = "+$actualEcoGain Eco",
                duration = 0.85f
            )
        } else {
            sender.effects
        }
        val scaledCooldown = command.troopType.sendCooldownForRound(state.currentRound)
        val updatedSender = sender.copy(
            gold = sender.gold - command.troopType.cost,
            summonedIncomeBonus = newSummonedBonus,
            peakIncome = max(sender.peakIncome, newIncome),
            totalTroopsSent = sender.totalTroopsSent + 1,
            troopCooldowns = sender.troopCooldowns + (command.troopType to scaledCooldown),
            effects = ecoEffects
        )

        val hpMultiplier = GameCatalog.summonedHpMultiplier(state.currentRound)
        val hasQueuedSummon = target.pendingSpawns.any { !it.isNeutralWave }
        val gateCheckProgress = 0.03f * ArenaMapLayout.pathSpeedScale(state.map)
        val hasTroopAtGate = target.troops.any { it.progress < gateCheckProgress }

        val updatedTarget = if (!hasQueuedSummon && !hasTroopAtGate) {
            val scaledHp = command.troopType.maxHp * hpMultiplier
            val spawnedTroop = TroopEntity(
                id = allocId(),
                type = command.troopType,
                progress = 0f,
                hp = scaledHp,
                maxHp = scaledHp,
                isNeutralWave = false,
                healCooldown = if (command.troopType.isHealer) command.troopType.healIntervalSeconds * 0.5f else 0f
            )
            target.copy(troops = target.troops + spawnedTroop)
        } else {
            val lastSummonDelay = target.pendingSpawns
                .filter { !it.isNeutralWave }
                .maxOfOrNull { it.delayRemaining } ?: 0f
            val spacing = ArenaMapLayout.summonSpawnSpacingSeconds(state.currentRound)
            val pending = PendingSpawn(
                troopType = command.troopType,
                delayRemaining = lastSummonDelay + spacing,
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

        // 1. Passive income drop interval tick
        var nextIncomeTimer = current.incomeTimer - dt
        if (nextIncomeTimer <= 0f) {
            nextIncomeTimer += ArenaMapLayout.INCOME_TICK_SECONDS
            current = current.copy(
                player = applyIncomePayout(current.player, current.map, ::allocId),
                rival = applyIncomePayout(current.rival, current.map, ::allocId),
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
        val playerResult = stepKingdom(current.player, current.map, dt, ::allocId)
        val rivalResult = stepKingdom(current.rival, current.map, dt, ::allocId)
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
                    playerTroopsKilled = nextPlayer.totalTroopsKilled,
                    map = current.map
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
        val leadIsBoss = waveSpec.hasBoss
        val bossScale = if (leadIsBoss) ArenaMapLayout.BOSS_HP_MULTIPLIER else 1f
        val firstHp = firstType.maxHp * waveSpec.hpMultiplier * bossScale
        val vanguard = TroopEntity(
            id = allocId(),
            type = firstType,
            progress = 0f,
            hp = firstHp,
            maxHp = firstHp,
            isNeutralWave = true,
            isBoss = leadIsBoss
        )

        val queuedRest = waveSpec.troops.drop(1).mapIndexed { idx, troopType ->
            PendingSpawn(
                troopType = troopType,
                delayRemaining = (idx + 1) * waveSpec.spawnIntervalSeconds,
                isNeutralWave = true,
                hpMultiplier = waveSpec.hpMultiplier,
                isBoss = false
            )
        }

        return kingdom.copy(
            troops = kingdom.troops + vanguard,
            pendingSpawns = kingdom.pendingSpawns + queuedRest
        )
    }

    private fun applyIncomePayout(
        kingdom: KingdomState,
        map: BattleMap,
        allocId: () -> Long
    ): KingdomState {
        val payout = kingdom.incomePerTick
        val gate = ArenaMapLayout.castleGate(map)
        val payoutPos = Vec2(
            x = (gate.x - 0.04f).coerceIn(0.10f, 0.90f),
            y = (gate.y + if (gate.y > 0.5f) -0.10f else 0.10f).coerceIn(0.10f, 0.90f)
        )
        return kingdom.copy(
            gold = kingdom.gold + payout,
            totalPassiveGoldEarned = kingdom.totalPassiveGoldEarned + payout,
            incomeFlash = 1f,
            effects = kingdom.effects + VisualEffect(
                id = allocId(),
                kind = EffectKind.INCOME_PAYOUT,
                position = payoutPos,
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
        map: BattleMap,
        dt: Float,
        allocId: () -> Long
    ): KingdomStepResult {
        val mapPlots = ArenaMapLayout.buildPlots(map)
        val mapCastleGate = ArenaMapLayout.castleGate(map)
        val mapSpeedScale = ArenaMapLayout.pathSpeedScale(map)

        val effects = kingdom.effects
            .map { it.copy(age = it.age + dt) }
            .filter { it.age < it.duration }
            .toMutableList()

        // Tick troop send cooldowns
        val nextCooldowns = kingdom.troopCooldowns
            .mapValues { (_, cd) -> (cd - dt).coerceAtLeast(0f) }
            .filterValues { it > 0f }

        // Active Commander Power multipliers for this step
        val overchargeFrac = if (kingdom.overchargeTimer > 0f) {
            (kingdom.overchargeTimer / dt).coerceIn(0f, 1f)
        } else {
            0f
        }
        val towerCooldownDt = dt * (1f + (ArenaMapLayout.OVERCHARGE_SPEED_MULTIPLIER - 1f) * overchargeFrac)

        val frenzyFrac = if (kingdom.frenziedSummonsTimer > 0f) {
            (kingdom.frenziedSummonsTimer / dt).coerceIn(0f, 1f)
        } else {
            0f
        }
        val summonHasteMultiplier = 1f + (ArenaMapLayout.WAR_CRY_SPEED_MULTIPLIER - 1f) * frenzyFrac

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
                val bossScale = if (pending.isBoss) ArenaMapLayout.BOSS_HP_MULTIPLIER else 1f
                val scaledHp = pending.troopType.maxHp * pending.hpMultiplier * bossScale
                val spawnHaste = if (!pending.isNeutralWave) summonHasteMultiplier else 1f
                val initialProgress =
                    (-nextDelay * pending.troopType.speed * mapSpeedScale * spawnHaste).coerceIn(0f, 0.04f)
                newlySpawnedTroops.add(
                    TroopEntity(
                        id = allocId(),
                        type = pending.troopType,
                        progress = initialProgress,
                        hp = scaledHp,
                        maxHp = scaledHp,
                        isNeutralWave = pending.isNeutralWave,
                        isBoss = pending.isBoss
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
            val haste = if (!troop.isNeutralWave) summonHasteMultiplier else 1f
            val nextProgress = troop.progress + (troop.type.speed * mapSpeedScale * effectiveSlow * haste * dt)
            val nextHitFlash = (troop.hitFlashTimer - dt * 4f).coerceAtLeast(0f)

            if (nextProgress >= 1f) {
                val breachDamage = troop.castleDamage
                unclampedCastleHp -= breachDamage
                castleHitFlash = 1f
                effects.add(
                    VisualEffect(
                        id = allocId(),
                        kind = EffectKind.CASTLE_BREACH,
                        position = mapCastleGate,
                        radius = if (troop.isBoss) 0.11f else 0.08f,
                        label = "-$breachDamage HP",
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
                        walkPhase = troop.walkPhase + dt * (8f * effectiveSlow * haste)
                    )
                )
            }
        }
        activeTroops.addAll(newlySpawnedTroops)

        // Mutable map for quick troop damage application
        val troopMap = activeTroops.associateBy { it.id }.toMutableMap()
        val deadTroopIds = mutableSetOf<Long>()
        val towerKillsGained = mutableMapOf<Int, Int>()
        val towerDamageGained = mutableMapOf<Int, Float>()

        fun handleTroopDeath(t: TroopEntity, killerSlotIndex: Int) {
            deadTroopIds.add(t.id)
            troopMap.remove(t.id)
            val bounty = t.killBounty
            val deathPos = t.position(map)
            gold += bounty
            totalBountyGold += bounty
            totalTroopsKilled += 1
            if (killerSlotIndex >= 0) {
                towerKillsGained[killerSlotIndex] = (towerKillsGained[killerSlotIndex] ?: 0) + 1
            }
            effects.add(
                VisualEffect(
                    id = allocId(),
                    kind = EffectKind.DEATH_BURST,
                    position = deathPos,
                    radius = t.type.visualRadius * if (t.isBoss) 2.2f else 1.55f,
                    duration = 0.28f
                )
            )
            effects.add(
                VisualEffect(
                    id = allocId(),
                    kind = EffectKind.KILL_BOUNTY,
                    position = deathPos,
                    label = "+${bounty}g",
                    duration = 0.7f
                )
            )
        }

        // 1.5 Tick Pyre burn DoT (armor-piercing fire damage) on burning troops
        for (troopId in troopMap.keys.toList()) {
            val t = troopMap[troopId] ?: continue
            if (troopId in deadTroopIds || !t.isBurning) continue

            val burnDt = min(dt, t.burnTimer)
            val burnDamage = t.burnDps * burnDt
            val actualBurnDamage = burnDamage.coerceAtMost(t.hp).coerceAtLeast(0f)
            if (t.burnSourceSlot >= 0 && actualBurnDamage > 0f) {
                towerDamageGained[t.burnSourceSlot] =
                    (towerDamageGained[t.burnSourceSlot] ?: 0f) + actualBurnDamage
            }

            val nextHp = t.hp - burnDamage
            if (nextHp <= 0f) {
                handleTroopDeath(t, t.burnSourceSlot)
            } else {
                val nextBurnTimer = (t.burnTimer - dt).coerceAtLeast(0f)
                troopMap[troopId] = if (nextBurnTimer <= 0f) {
                    t.copy(
                        hp = nextHp,
                        burnDps = 0f,
                        burnTimer = 0f,
                        burnSourceSlot = -1,
                        armorShred = 0f
                    )
                } else {
                    t.copy(
                        hp = nextHp,
                        burnTimer = nextBurnTimer
                    )
                }
            }
        }

        // 1.75 Tick Battle Cleric healing aura pulses to mend nearby damaged allies
        for (healerId in troopMap.keys.toList()) {
            val healer = troopMap[healerId] ?: continue
            if (healerId in deadTroopIds || !healer.type.isHealer) continue

            val nextHealCd = (healer.healCooldown - dt).coerceAtLeast(0f)
            if (nextHealCd <= 0f) {
                val healerPos = healer.position(map)
                val radius = healer.type.healRadius
                val scale = (healer.maxHp / healer.type.maxHp).coerceAtLeast(1f)
                val healPower = healer.type.healAmount * scale
                var healedAny = false

                for (allyId in troopMap.keys.toList()) {
                    val ally = troopMap[allyId] ?: continue
                    if (allyId in deadTroopIds || ally.hp >= ally.maxHp - 0.5f) continue
                    if (ally.position(map).distanceTo(healerPos) <= radius) {
                        val restoredHp = (ally.hp + healPower).coerceAtMost(ally.maxHp)
                        troopMap[allyId] = ally.copy(hp = restoredHp)
                        healedAny = true
                    }
                }

                if (healedAny) {
                    val refreshedHealer = troopMap[healerId] ?: healer
                    troopMap[healerId] = refreshedHealer.copy(healCooldown = healer.type.healIntervalSeconds)
                    effects.add(
                        VisualEffect(
                            id = allocId(),
                            kind = EffectKind.HEAL_PULSE,
                            position = healerPos,
                            radius = radius,
                            duration = 0.55f
                        )
                    )
                } else {
                    troopMap[healerId] = healer.copy(healCooldown = 0f)
                }
            } else {
                troopMap[healerId] = healer.copy(healCooldown = nextHealCd)
            }
        }

        fun applyDamageToTroop(
            troopId: Long,
            rawDamage: Float,
            armorPiercing: Boolean,
            sourceTowerType: TowerType,
            sourceSlotIndex: Int,
            sourceTowerLevel: Int = 1,
            slowFactor: Float = 1f,
            slowDuration: Float = 0f,
            burnDps: Float = 0f,
            burnDuration: Float = 0f,
            armorShred: Float = 0f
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
                max(boostedDamage - t.effectiveArmor, boostedDamage * 0.25f)
            }
            val actualDamage = effectiveDamage.coerceAtMost(t.hp).coerceAtLeast(0f)
            if (sourceSlotIndex >= 0 && actualDamage > 0f) {
                towerDamageGained[sourceSlotIndex] =
                    (towerDamageGained[sourceSlotIndex] ?: 0f) + actualDamage
            }

            val nextHp = t.hp - effectiveDamage
            if (nextHp <= 0f) {
                handleTroopDeath(t, sourceSlotIndex)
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

                var appliedBurnDps = t.burnDps
                var appliedBurnTimer = t.burnTimer
                var appliedArmorShred = t.armorShred
                var appliedBurnSourceSlot = t.burnSourceSlot
                if (burnDuration > 0f && burnDps > 0f) {
                    when {
                        t.burnTimer <= 0f || t.burnDps <= 0f -> {
                            appliedBurnDps = burnDps
                            appliedBurnTimer = burnDuration
                            appliedArmorShred = armorShred
                            appliedBurnSourceSlot = sourceSlotIndex
                        }
                        burnDps > t.burnDps + 0.001f -> {
                            appliedBurnDps = burnDps
                            appliedBurnTimer = max(t.burnTimer, burnDuration)
                            appliedArmorShred = max(t.armorShred, armorShred)
                            appliedBurnSourceSlot = sourceSlotIndex
                        }
                        abs(burnDps - t.burnDps) <= 0.001f -> {
                            appliedBurnTimer = max(t.burnTimer, burnDuration)
                            appliedArmorShred = max(t.armorShred, armorShred)
                            appliedBurnSourceSlot = sourceSlotIndex
                        }
                        // Weaker burn must not downgrade stronger burn DPS, armor shred, or remaining timer
                    }
                }

                troopMap[troopId] = t.copy(
                    hp = nextHp,
                    hitFlashTimer = 1f,
                    slowFactor = appliedSlow,
                    slowTimer = appliedSlowTimer,
                    burnDps = appliedBurnDps,
                    burnTimer = appliedBurnTimer,
                    burnSourceSlot = appliedBurnSourceSlot,
                    armorShred = appliedArmorShred
                )
            }
        }

        // 2. Advance projectiles & resolve impacts
        val survivingProjectiles = mutableListOf<ProjectileEntity>()
        for (proj in kingdom.projectiles) {
            val targetTroop = troopMap[proj.targetTroopId]
            val targetPos = targetTroop?.position(map) ?: proj.lastKnownTargetPos
            val dist = proj.current.distanceTo(targetPos)
            val stepDist = proj.speed * dt

            if (dist <= stepDist + 0.018f) {
                // Impact!
                when (proj.sourceTowerType) {
                    TowerType.BOMBARD -> {
                        val allTargets = troopMap.values.filter {
                            it.progress >= 0f && it.position(map).distanceTo(targetPos) <= proj.splashRadius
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

                    TowerType.PYRE -> {
                        val allTargets = troopMap.values.filter {
                            it.progress >= 0f && it.position(map).distanceTo(targetPos) <= proj.splashRadius
                        }
                        for (t in allTargets) {
                            applyDamageToTroop(
                                troopId = t.id,
                                rawDamage = proj.damage,
                                armorPiercing = proj.armorPiercing,
                                sourceTowerType = proj.sourceTowerType,
                                sourceSlotIndex = proj.sourceSlotIndex,
                                sourceTowerLevel = proj.towerLevel,
                                burnDps = proj.burnDps,
                                burnDuration = proj.burnDuration,
                                armorShred = proj.armorShred
                            )
                        }
                        effects.add(
                            VisualEffect(
                                id = allocId(),
                                kind = EffectKind.PYRE_FLARE,
                                position = targetPos,
                                radius = proj.splashRadius,
                                duration = if (proj.towerLevel >= 4) 0.44f else 0.36f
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
                                            it.position(map).distanceTo(lastPos) <= 0.17f
                                    }
                                    .minByOrNull { it.position(map).distanceTo(lastPos) }
                                if (nextBounce != null) {
                                    hitIds.add(nextBounce.id)
                                    val bouncePos = nextBounce.position(map)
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
            if (slotIdx !in mapPlots.indices) continue
            val plotPos = mapPlots[slotIdx]
            val wasCoolingDown = tower.cooldownRemaining > 0f
            val rawNextCd = tower.cooldownRemaining - towerCooldownDt
            val clampedNextCd = rawNextCd.coerceAtLeast(0f)
            val nextPulse = (tower.firePulse - dt * 4.5f).coerceAtLeast(0f)
            val nextUpgradeFlash = (tower.upgradeFlash - dt * 1.6f).coerceAtLeast(0f)
            val range = tower.type.rangeAt(tower.level)

            val inRange = troopMap.values.filter {
                it.progress >= 0f && it.position(map).distanceTo(plotPos) <= range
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
                    val target = selectTarget(inRange, tower.targetingMode, kingdom.isSummonsFrenzied)
                    val targetPos = target.position(map)
                    val angle = atan2(targetPos.y - plotPos.y, targetPos.x - plotPos.x)
                    val projSpeed = when (tower.type) {
                        TowerType.ARCHER -> 0.92f + (tower.level - 1) * 0.06f
                        TowerType.ARCANE -> 1.05f + (tower.level - 1) * 0.05f
                        TowerType.BOMBARD -> 0.62f + (tower.level - 1) * 0.03f
                        TowerType.PYRE -> 0.78f + (tower.level - 1) * 0.04f
                        TowerType.FROST -> 0.80f
                    }
                    val baseDamage = tower.type.damageAt(tower.level)
                    val splashRadius = tower.type.splashRadiusAt(tower.level)
                    val slowFactor = tower.type.slowFactorAt(tower.level)
                    val slowDuration = tower.type.slowDurationAt(tower.level)
                    val chainCount = tower.type.chainTargetsAt(tower.level)
                    val burnDps = tower.type.burnDpsAt(tower.level)
                    val burnDuration = tower.type.burnDurationAt(tower.level)
                    val armorShred = tower.type.armorShredAt(tower.level)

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
                            armorPiercing = tower.type.armorPiercing,
                            burnDps = burnDps,
                            burnDuration = burnDuration,
                            armorShred = armorShred
                        )
                    )

                    // Archer Lv.3 (Twin-Bolt Keep) and Lv.4 (Sovereign Ballista) fire a secondary volley bolt
                    if (tower.type.volleyTargetsAt(tower.level) > 1) {
                        val remainingTargets = inRange.filter { it.id != target.id }
                        val secondaryTarget = if (remainingTargets.isNotEmpty()) {
                            selectTarget(remainingTargets, tower.targetingMode, kingdom.isSummonsFrenzied)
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
                                lastKnownTargetPos = secondaryTarget.position(map),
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

        // Apply accumulated kill & damage credits to surviving towers
        if (towerKillsGained.isNotEmpty() || towerDamageGained.isNotEmpty()) {
            val touchedSlots = towerKillsGained.keys + towerDamageGained.keys
            for (slotIdx in touchedSlots) {
                val tower = updatedTowers[slotIdx] ?: continue
                updatedTowers[slotIdx] = tower.copy(
                    totalKills = tower.totalKills + (towerKillsGained[slotIdx] ?: 0),
                    totalDamageDealt = tower.totalDamageDealt + (towerDamageGained[slotIdx] ?: 0f)
                )
            }
        }

        // Tick Commander Power durations and cooldowns
        val nextOverchargeTimer = (kingdom.overchargeTimer - dt).coerceAtLeast(0f)
        val nextOverchargeCooldown = (kingdom.overchargeCooldown - dt).coerceAtLeast(0f)
        val nextWarCryCooldown = (kingdom.warCryCooldown - dt).coerceAtLeast(0f)
        val nextFrenziedSummonsTimer = (kingdom.frenziedSummonsTimer - dt).coerceAtLeast(0f)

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
                totalTroopsKilled = totalTroopsKilled,
                overchargeTimer = nextOverchargeTimer,
                overchargeCooldown = nextOverchargeCooldown,
                warCryCooldown = nextWarCryCooldown,
                frenziedSummonsTimer = nextFrenziedSummonsTimer
            ),
            unclampedCastleHp = unclampedCastleHp
        )
    }

    private fun selectTarget(
        candidates: List<TroopEntity>,
        mode: TargetingMode,
        isSummonsFrenzied: Boolean
    ): TroopEntity {
        return when (mode) {
            TargetingMode.FIRST -> candidates.maxBy { it.progress }
            TargetingMode.STRONGEST -> candidates.maxBy { it.hp }
            TargetingMode.FASTEST -> candidates.maxBy {
                val haste = if (isSummonsFrenzied && !it.isNeutralWave) {
                    ArenaMapLayout.WAR_CRY_SPEED_MULTIPLIER
                } else {
                    1f
                }
                it.type.speed * it.slowFactor * haste
            }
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
