package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleState
import com.example.game.model.EffectKind
import com.example.game.model.KingdomState
import com.example.game.model.MatchSummary
import com.example.game.model.ProjectileEntity
import com.example.game.model.Side
import com.example.game.model.TargetingMode
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopEntity
import com.example.game.model.TroopType
import com.example.game.model.Vec2
import com.example.game.model.VisualEffect
import kotlin.math.atan2
import kotlin.math.max

/**
 * Pure Kotlin deterministic 1v1 tower defense simulation engine.
 * Handles dual-arena combat, passive Eco income payouts, neutral escalation waves,
 * armor/chain/frost/splash tower mechanics, and command validation.
 */
class MatchSimulation {

    private var nextEntityId: Long = 1L
    private fun allocId(): Long = nextEntityId++

    fun createInitialState(difficulty: AiDifficulty): BattleState {
        nextEntityId = 1L
        return BattleState(
            difficulty = difficulty,
            player = KingdomState(
                side = Side.PLAYER,
                gold = ArenaMapLayout.PLAYER_STARTING_GOLD,
                incomePerTick = ArenaMapLayout.PLAYER_STARTING_INCOME
            ),
            rival = KingdomState(
                side = Side.RIVAL,
                gold = difficulty.startingGold,
                incomePerTick = difficulty.startingIncome
            ),
            elapsedSeconds = 0f,
            incomeTimer = ArenaMapLayout.INCOME_TICK_SECONDS,
            waveTimer = 12f, // First neutral wave arrives briskly at 12s to kick off action
            waveNumber = 1
        )
    }

    fun applyCommand(state: BattleState, command: MatchCommand): BattleState {
        if (state.isFinished) return state

        return when (command) {
            is MatchCommand.BuildTower -> {
                if (command.slotIndex !in ArenaMapLayout.buildPlots.indices) return state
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
                    if (command.side == Side.PLAYER && updated.player.towers.containsKey(command.slotIndex)) {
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
                    val upgraded = existing.copy(level = existing.level + 1)
                    kingdom.copy(
                        gold = kingdom.gold - upgradeCost,
                        towers = kingdom.towers + (command.slotIndex to upgraded)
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
                            kind = EffectKind.GOLD_BOUNTY,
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
                    kingdom.copy(
                        towers = kingdom.towers + (command.slotIndex to existing.copy(targetingMode = existing.targetingMode.next()))
                    )
                }
            }

            is MatchCommand.SummonTroop -> {
                val sender = if (command.side == Side.PLAYER) state.player else state.rival
                val cooldown = sender.troopCooldowns[command.troopType] ?: 0f
                if (sender.gold < command.troopType.cost || cooldown > 0f) return state

                val newIncome = sender.incomePerTick + command.troopType.incomeBonus
                val updatedSender = sender.copy(
                    gold = sender.gold - command.troopType.cost,
                    incomePerTick = newIncome,
                    peakIncome = max(sender.peakIncome, newIncome),
                    totalTroopsSent = sender.totalTroopsSent + 1,
                    troopCooldowns = sender.troopCooldowns + (command.troopType to command.troopType.sendCooldown),
                    effects = sender.effects + VisualEffect(
                        id = allocId(),
                        kind = EffectKind.ECO_GAIN,
                        position = Vec2(0.84f, 0.42f),
                        label = "+${command.troopType.incomeBonus} Eco",
                        duration = 0.85f
                    )
                )

                val spawnedTroop = TroopEntity(
                    id = allocId(),
                    type = command.troopType,
                    progress = 0f,
                    hp = command.troopType.maxHp,
                    maxHp = command.troopType.maxHp,
                    isNeutralWave = false
                )

                if (command.side == Side.PLAYER) {
                    state.copy(
                        player = updatedSender,
                        rival = state.rival.copy(troops = state.rival.troops + spawnedTroop)
                    )
                } else {
                    state.copy(
                        rival = updatedSender,
                        player = state.player.copy(troops = state.player.troops + spawnedTroop)
                    )
                }
            }
        }
    }

    fun step(
        state: BattleState,
        rawDtSeconds: Float,
        opponentController: OpponentController?
    ): BattleState {
        if (state.isFinished || state.isPaused) return state

        val dt = (rawDtSeconds.coerceIn(0f, 0.05f)) * state.speedMultiplier
        if (dt <= 0f) return state

        var current = state.copy(elapsedSeconds = state.elapsedSeconds + dt)

        // 1. Income payout tick (every 6 seconds)
        var nextIncomeTimer = current.incomeTimer - dt
        if (nextIncomeTimer <= 0f) {
            nextIncomeTimer += ArenaMapLayout.INCOME_TICK_SECONDS
            current = current.copy(
                player = applyIncomePayout(current.player),
                rival = applyIncomePayout(current.rival),
                incomeTimer = nextIncomeTimer
            )
        } else {
            current = current.copy(incomeTimer = nextIncomeTimer)
        }

        // 2. Escalating neutral mercenary waves (every 20 seconds, mirrored identically on both lanes)
        var nextWaveTimer = current.waveTimer - dt
        if (nextWaveTimer <= 0f) {
            nextWaveTimer += ArenaMapLayout.NEUTRAL_WAVE_SECONDS
            val waveTroops = buildNeutralWave(current.waveNumber)
            val playerWave = waveTroops.mapIndexed { idx, type ->
                TroopEntity(
                    id = allocId(),
                    type = type,
                    progress = (-idx * 0.032f).coerceAtLeast(-0.15f),
                    hp = type.maxHp * neutralWaveHpScale(current.waveNumber),
                    maxHp = type.maxHp * neutralWaveHpScale(current.waveNumber),
                    isNeutralWave = true
                )
            }
            val rivalWave = waveTroops.mapIndexed { idx, type ->
                TroopEntity(
                    id = allocId(),
                    type = type,
                    progress = (-idx * 0.032f).coerceAtLeast(-0.15f),
                    hp = type.maxHp * neutralWaveHpScale(current.waveNumber),
                    maxHp = type.maxHp * neutralWaveHpScale(current.waveNumber),
                    isNeutralWave = true
                )
            }
            current = current.copy(
                player = current.player.copy(troops = current.player.troops + playerWave),
                rival = current.rival.copy(troops = current.rival.troops + rivalWave),
                waveTimer = nextWaveTimer,
                waveNumber = current.waveNumber + 1
            )
        } else {
            current = current.copy(waveTimer = nextWaveTimer)
        }

        // 3. Opponent AI commands
        val opponentCommands = opponentController?.decideCommands(current, dt).orEmpty()
        for (cmd in opponentCommands) {
            current = applyCommand(current, cmd)
        }

        // 4. Advance both arenas independently
        val nextPlayer = stepKingdom(current.player, dt)
        val nextRival = stepKingdom(current.rival, dt)

        current = current.copy(player = nextPlayer, rival = nextRival)

        // 5. Check win/loss condition
        if (nextRival.castleHp <= 0 || nextPlayer.castleHp <= 0) {
            val playerWon = nextRival.castleHp <= 0 && nextPlayer.castleHp > 0 ||
                (nextRival.castleHp <= 0 && nextPlayer.castleHp <= 0 && nextPlayer.castleHp >= nextRival.castleHp)
            current = current.copy(
                matchSummary = MatchSummary(
                    difficulty = current.difficulty,
                    isVictory = playerWon,
                    durationSeconds = current.elapsedSeconds.toInt(),
                    playerRemainingHp = nextPlayer.castleHp.coerceAtLeast(0),
                    rivalRemainingHp = nextRival.castleHp.coerceAtLeast(0),
                    playerPeakIncome = nextPlayer.peakIncome,
                    playerTroopsSent = nextPlayer.totalTroopsSent,
                    playerTowersBuilt = nextPlayer.totalTowersBuilt
                )
            )
        }

        return current
    }

    private fun applyIncomePayout(kingdom: KingdomState): KingdomState {
        return kingdom.copy(
            gold = kingdom.gold + kingdom.incomePerTick,
            incomeFlash = 1f,
            effects = kingdom.effects + VisualEffect(
                id = allocId(),
                kind = EffectKind.GOLD_BOUNTY,
                position = Vec2(0.90f, 0.36f),
                label = "+${kingdom.incomePerTick}g",
                duration = 0.95f
            )
        )
    }

    private fun neutralWaveHpScale(waveNumber: Int): Float {
        return 1f + ((waveNumber - 1).coerceAtLeast(0) * 0.08f)
    }

    private fun buildNeutralWave(waveNumber: Int): List<TroopType> = when (waveNumber) {
        1 -> listOf(TroopType.GOBLIN_RAIDER, TroopType.GOBLIN_RAIDER)
        2 -> listOf(TroopType.GOBLIN_RAIDER, TroopType.GOBLIN_RAIDER, TroopType.IRON_FOOTMAN)
        3 -> listOf(TroopType.IRON_FOOTMAN, TroopType.IRON_FOOTMAN, TroopType.WOLF_RIDER)
        4 -> listOf(TroopType.WOLF_RIDER, TroopType.WOLF_RIDER, TroopType.IRON_FOOTMAN, TroopType.IRON_FOOTMAN)
        5 -> listOf(TroopType.RUNE_GOLEM, TroopType.IRON_FOOTMAN, TroopType.WOLF_RIDER)
        else -> listOf(
            TroopType.RUNE_GOLEM,
            TroopType.WOLF_RIDER,
            TroopType.WOLF_RIDER,
            TroopType.IRON_FOOTMAN,
            if (waveNumber >= 8) TroopType.SIEGE_RAM else TroopType.GOBLIN_RAIDER
        )
    }

    private fun stepKingdom(kingdom: KingdomState, dt: Float): KingdomState {
        val effects = kingdom.effects
            .map { it.copy(age = it.age + dt) }
            .filter { it.age < it.duration }
            .toMutableList()

        // Tick troop send cooldowns
        val nextCooldowns = kingdom.troopCooldowns
            .mapValues { (_, cd) -> (cd - dt).coerceAtLeast(0f) }
            .filterValues { it > 0f }

        var castleHp = kingdom.castleHp
        var castleHitFlash = (kingdom.castleHitFlash - dt * 2.5f).coerceAtLeast(0f)
        val incomeFlash = (kingdom.incomeFlash - dt * 1.8f).coerceAtLeast(0f)
        var gold = kingdom.gold

        // 1. Move troops along path & resolve castle breaches
        val activeTroops = mutableListOf<TroopEntity>()
        for (troop in kingdom.troops) {
            val nextSlowTimer = (troop.slowTimer - dt).coerceAtLeast(0f)
            val effectiveSlow = if (nextSlowTimer > 0f) troop.slowFactor else 1f
            val nextProgress = troop.progress + (troop.type.speed * effectiveSlow * dt)
            val nextHitFlash = (troop.hitFlashTimer - dt * 4f).coerceAtLeast(0f)

            if (nextProgress >= 1f) {
                castleHp = (castleHp - troop.type.castleDamage).coerceAtLeast(0)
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

        // Mutable map for quick troop damage application
        val troopMap = activeTroops.associateBy { it.id }.toMutableMap()
        val deadTroopIds = mutableSetOf<Long>()

        fun applyDamageToTroop(
            troopId: Long,
            rawDamage: Float,
            armorPiercing: Boolean,
            slowFactor: Float = 1f,
            slowDuration: Float = 0f
        ) {
            val t = troopMap[troopId] ?: return
            if (troopId in deadTroopIds) return
            val effectiveDamage = if (armorPiercing) {
                rawDamage
            } else {
                max(rawDamage - t.type.armor, rawDamage * 0.25f)
            }
            val nextHp = t.hp - effectiveDamage
            if (nextHp <= 0f) {
                deadTroopIds.add(troopId)
                troopMap.remove(troopId)
                gold += t.type.killBounty
                effects.add(
                    VisualEffect(
                        id = allocId(),
                        kind = EffectKind.GOLD_BOUNTY,
                        position = t.position,
                        label = "+${t.type.killBounty}g",
                        duration = 0.7f
                    )
                )
            } else {
                val appliedSlow = if (slowDuration > 0f && slowFactor < t.slowFactor) slowFactor else t.slowFactor
                val appliedSlowTimer = if (slowDuration > 0f) max(t.slowTimer, slowDuration) else t.slowTimer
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
                            applyDamageToTroop(t.id, proj.damage, proj.armorPiercing)
                        }
                        effects.add(
                            VisualEffect(
                                id = allocId(),
                                kind = EffectKind.BOMBARD_BLAST,
                                position = targetPos,
                                radius = proj.splashRadius,
                                duration = 0.38f
                            )
                        )
                    }

                    TowerType.ARCANE -> {
                        if (targetTroop != null) {
                            applyDamageToTroop(targetTroop.id, proj.damage, armorPiercing = true)
                        }
                        effects.add(
                            VisualEffect(
                                id = allocId(),
                                kind = EffectKind.ARROW_HIT,
                                position = targetPos,
                                radius = 0.032f,
                                duration = 0.22f
                            )
                        )
                        // Chain lightning bounces
                        var lastPos = targetPos
                        val hitIds = mutableSetOf(proj.targetTroopId)
                        repeat(proj.chainCount) {
                            val nextBounce = troopMap.values
                                .filter { it.id !in hitIds && it.progress >= 0f && it.position.distanceTo(lastPos) <= 0.17f }
                                .minByOrNull { it.position.distanceTo(lastPos) }
                            if (nextBounce != null) {
                                hitIds.add(nextBounce.id)
                                val bouncePos = nextBounce.position
                                applyDamageToTroop(nextBounce.id, proj.damage * 0.65f, armorPiercing = true)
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

                    else -> {
                        if (targetTroop != null) {
                            applyDamageToTroop(
                                targetTroop.id,
                                proj.damage,
                                proj.armorPiercing,
                                proj.slowFactor,
                                proj.slowDuration
                            )
                        }
                        effects.add(
                            VisualEffect(
                                id = allocId(),
                                kind = EffectKind.ARROW_HIT,
                                position = targetPos,
                                radius = 0.025f,
                                duration = 0.18f
                            )
                        )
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
            val nextCd = (tower.cooldownRemaining - dt).coerceAtLeast(0f)
            val nextPulse = (tower.firePulse - dt * 4.5f).coerceAtLeast(0f)
            val range = tower.type.rangeAt(tower.level)

            val inRange = troopMap.values.filter {
                it.progress >= 0f && it.position.distanceTo(plotPos) <= range
            }

            if (nextCd <= 0f && inRange.isNotEmpty()) {
                if (tower.type == TowerType.FROST) {
                    val dmg = tower.type.damageAt(tower.level)
                    val slow = tower.type.slowFactorAt(tower.level)
                    val dur = tower.type.slowDuration
                    for (t in inRange) {
                        applyDamageToTroop(
                            troopId = t.id,
                            rawDamage = dmg,
                            armorPiercing = true,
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
                            duration = 0.42f
                        )
                    )
                    updatedTowers[slotIdx] = tower.copy(
                        cooldownRemaining = tower.type.fireIntervalAt(tower.level),
                        firePulse = 1f
                    )
                } else {
                    val target = selectTarget(inRange, tower.targetingMode)
                    val targetPos = target.position
                    val angle = atan2(targetPos.y - plotPos.y, targetPos.x - plotPos.x)
                    val projSpeed = when (tower.type) {
                        TowerType.ARCHER -> 0.92f
                        TowerType.ARCANE -> 1.05f
                        TowerType.BOMBARD -> 0.62f
                        TowerType.FROST -> 0.80f
                    }
                    survivingProjectiles.add(
                        ProjectileEntity(
                            id = allocId(),
                            sourceTowerType = tower.type,
                            from = plotPos,
                            current = plotPos,
                            targetTroopId = target.id,
                            lastKnownTargetPos = targetPos,
                            damage = tower.type.damageAt(tower.level),
                            speed = projSpeed,
                            splashRadius = tower.type.splashRadius,
                            slowFactor = tower.type.slowFactorAt(tower.level),
                            slowDuration = tower.type.slowDuration,
                            chainCount = tower.type.chainTargetsAt(tower.level),
                            armorPiercing = tower.type.armorPiercing
                        )
                    )
                    updatedTowers[slotIdx] = tower.copy(
                        cooldownRemaining = tower.type.fireIntervalAt(tower.level),
                        aimAngleRadians = angle,
                        firePulse = 1f
                    )
                }
            } else {
                updatedTowers[slotIdx] = tower.copy(
                    cooldownRemaining = nextCd,
                    firePulse = nextPulse
                )
            }
        }

        // Preserve stable ordering by progress so front-most troops draw cleanly on top
        val finalTroops = troopMap.values.sortedBy { it.progress }

        return kingdom.copy(
            gold = gold,
            castleHp = castleHp,
            castleHitFlash = castleHitFlash,
            incomeFlash = incomeFlash,
            towers = updatedTowers,
            troops = finalTroops,
            projectiles = survivingProjectiles,
            effects = effects,
            troopCooldowns = nextCooldowns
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
