package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleState
import com.example.game.model.Side
import com.example.game.model.TargetingMode
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import kotlin.random.Random

/**
 * Tactical AI commander with three distinct personalities (Squire, Knight, Warlord).
 * Evaluates incoming lane danger with type-weighted tower power, counter-builds against armor/swarms,
 * adjusts targeting modes, respects round-based troop unlocks, upgrades choke points,
 * and invests surplus gold into Eco troops or coordinated Siege pushes.
 */
class TacticalAiCommander(
    private val difficulty: AiDifficulty,
    private val random: Random = Random.Default
) : OpponentController {

    private var thinkTimer: Float = 0.7f
    private var rushReserveMode: Boolean = false

    // Prioritized choke-point slots across all 8 S-curve plots (center bends first)
    private val preferredSlotOrder = listOf(2, 1, 0, 4, 3, 5, 6, 7)

    override fun reset() {
        thinkTimer = 0.7f
        rushReserveMode = false
    }

    override fun decideCommands(state: BattleState, dtSeconds: Float): List<MatchCommand> {
        if (state.isFinished || state.isPaused) return emptyList()
        thinkTimer -= dtSeconds
        if (thinkTimer > 0f) return emptyList()

        // Slight natural jitter so AI timing feels organic
        thinkTimer = difficulty.decisionIntervalSeconds * (0.85f + random.nextFloat() * 0.30f)

        val ai = state.rival
        val player = state.player
        val commands = mutableListOf<MatchCommand>()
        var projectedGold = ai.gold
        val projectedTowers = ai.towers.toMutableMap()
        val projectedCooldowns = ai.troopCooldowns.toMutableMap()
        val maxActions = if (difficulty == AiDifficulty.HARD) 2 else 1
        var actionsUsed = 0

        // 1. Measure active + queued danger on AI's own lane
        val activeIncomingHp = ai.troops.sumOf { (it.hp * (0.65f + it.progress * 0.9f)).toDouble() }
        val queuedIncomingHp = ai.pendingSpawns.sumOf { it.troopType.maxHp * it.hpMultiplier * 0.45 }
        val incomingHp = (activeIncomingHp + queuedIncomingHp).toFloat()

        val hasHeavyArmoredThreat = ai.troops.any { it.type.armor >= 8f } ||
            ai.pendingSpawns.any { it.troopType.armor >= 8f }
        val hasArmoredThreat = hasHeavyArmoredThreat ||
            ai.troops.any { it.type.armor >= 4f } ||
            ai.pendingSpawns.any { it.troopType.armor >= 4f }
        val hasFastOrSwarmThreat = ai.troops.size >= 3 ||
            ai.troops.any { it.type == TroopType.WOLF_RIDER } ||
            ai.pendingSpawns.any { it.troopType == TroopType.WOLF_RIDER }

        val towerPower = estimateTowerPower(projectedTowers.values)
        val castleUrgent = ai.castleHp <= 12 || ai.troops.any { it.progress > 0.65f }
        val needsDefense = projectedTowers.isEmpty() ||
            (incomingHp > towerPower * 0.72f) ||
            (castleUrgent && projectedTowers.size < 5)

        // Free tactical targeting tweak on MEDIUM/HARD when countering armored or fast waves
        if (difficulty != AiDifficulty.EASY && projectedTowers.isNotEmpty()) {
            maybeAddTargetingTweak(
                towers = projectedTowers,
                hasHeavyArmoredThreat = hasHeavyArmoredThreat,
                hasFastThreat = hasFastOrSwarmThreat,
                commands = commands
            )
        }

        // 2. Build or upgrade defenses when threatened or opening the match
        if (needsDefense || projectedTowers.size < desiredMinimumTowers(state.elapsedSeconds)) {
            if (needsDefense && rushReserveMode) {
                rushReserveMode = false
            }

            val emptySlot = preferredSlotOrder.firstOrNull {
                it !in projectedTowers && it < ArenaMapLayout.buildPlots.size
            }
            val shouldUpgradeFirst = projectedTowers.isNotEmpty() &&
                (emptySlot == null || (projectedTowers.size >= 3 && random.nextFloat() < difficulty.upgradeThreshold))

            if (shouldUpgradeFirst && actionsUsed < maxActions) {
                val upgradeCandidate = pickAffordableUpgrade(projectedTowers.values, projectedGold)
                if (upgradeCandidate != null) {
                    val cost = upgradeCandidate.type.upgradeCostFrom(upgradeCandidate.level)!!
                    commands.add(MatchCommand.UpgradeTower(Side.RIVAL, upgradeCandidate.slotIndex))
                    projectedGold -= cost
                    projectedTowers[upgradeCandidate.slotIndex] =
                        upgradeCandidate.copy(level = upgradeCandidate.level + 1)
                    actionsUsed++
                    if (actionsUsed >= maxActions) return commands
                }
            }

            if (emptySlot != null && actionsUsed < maxActions) {
                val existingTypes = projectedTowers.values.map { it.type }
                val shouldSaveForCounter = shouldHoldGoldForCounterTower(
                    existingTypes = existingTypes,
                    hasArmoredThreat = hasArmoredThreat,
                    availableGold = projectedGold,
                    castleUrgent = castleUrgent,
                    castleHp = ai.castleHp
                )
                if (shouldSaveForCounter) {
                    return commands
                }

                val chosenTower = pickDefensiveTower(
                    existingTypes = existingTypes,
                    hasArmoredThreat = hasArmoredThreat,
                    hasFastOrSwarmThreat = hasFastOrSwarmThreat,
                    availableGold = projectedGold
                )
                if (chosenTower != null && projectedGold >= chosenTower.buildCost) {
                    commands.add(MatchCommand.BuildTower(Side.RIVAL, emptySlot, chosenTower))
                    projectedGold -= chosenTower.buildCost
                    projectedTowers[emptySlot] = TowerEntity(slotIndex = emptySlot, type = chosenTower, level = 1)
                    actionsUsed++
                    if (actionsUsed >= maxActions) return commands
                }
            }
        }

        // 3. Hard AI occasionally banks gold for a Siege Ram push if unlocked and stable
        if (difficulty == AiDifficulty.HARD &&
            TroopType.SIEGE_RAM.isUnlocked(state.currentRound) &&
            state.elapsedSeconds > 65f &&
            !needsDefense &&
            actionsUsed < maxActions
        ) {
            if (!rushReserveMode && ai.incomePerTick >= 36 && random.nextFloat() < 0.22f) {
                rushReserveMode = true
            }
            if (rushReserveMode) {
                if (projectedGold >= TroopType.SIEGE_RAM.cost && canSend(projectedCooldowns, TroopType.SIEGE_RAM)) {
                    commands.add(MatchCommand.SummonTroop(Side.RIVAL, TroopType.SIEGE_RAM))
                    projectedGold -= TroopType.SIEGE_RAM.cost
                    projectedCooldowns[TroopType.SIEGE_RAM] = TroopType.SIEGE_RAM.sendCooldown
                    rushReserveMode = false
                    actionsUsed++
                    // Follow up with a Wolf Rider if unlocked and affordable
                    if (actionsUsed < maxActions &&
                        TroopType.WOLF_RIDER.isUnlocked(state.currentRound) &&
                        projectedGold >= TroopType.WOLF_RIDER.cost &&
                        canSend(projectedCooldowns, TroopType.WOLF_RIDER)
                    ) {
                        commands.add(MatchCommand.SummonTroop(Side.RIVAL, TroopType.WOLF_RIDER))
                        projectedGold -= TroopType.WOLF_RIDER.cost
                    }
                    return commands
                } else {
                    // Hold gold briefly until affordable and off cooldown instead of leaking reserve
                    return commands
                }
            }
        }

        // 4. Economy & Offensive Pressure: summon unlocked troops to raise passive income and attack Player
        val shouldSummon = random.nextFloat() < difficulty.ecoPreference || projectedGold >= 165
        if (shouldSummon && actionsUsed < maxActions) {
            val troopToSend = pickOffensiveTroop(
                currentRound = state.currentRound,
                elapsedSeconds = state.elapsedSeconds,
                availableGold = projectedGold,
                cooldowns = projectedCooldowns,
                playerTowerCount = player.towers.size,
                playerHasArcane = player.towers.values.any { it.type == TowerType.ARCANE },
                isAtMaxIncome = ai.isAtMaxIncome
            )
            if (troopToSend != null) {
                commands.add(MatchCommand.SummonTroop(Side.RIVAL, troopToSend))
                projectedGold -= troopToSend.cost
                projectedCooldowns[troopToSend] = troopToSend.sendCooldown
                actionsUsed++
            }
        }

        // 5. Spend surplus gold on lowest-level affordable upgrade so late-game AI keeps scaling
        if (projectedGold >= 150 && actionsUsed < maxActions) {
            val candidate = pickAffordableUpgrade(projectedTowers.values, projectedGold)
            if (candidate != null) {
                commands.add(MatchCommand.UpgradeTower(Side.RIVAL, candidate.slotIndex))
            }
        }

        return commands
    }

    private fun estimateTowerPower(towers: Collection<TowerEntity>): Float {
        val hasFrost = towers.any { it.type == TowerType.FROST }
        return towers.sumOf { tower ->
            val basePower = when (tower.type) {
                TowerType.ARCHER -> 105.0
                TowerType.ARCANE -> 145.0
                TowerType.FROST -> 85.0
                TowerType.BOMBARD -> 155.0
            }
            val levelScale = when (tower.level) {
                1 -> 1.0
                2 -> 1.7
                3 -> 2.6
                else -> 3.8
            }
            val chillSynergy = if (hasFrost && tower.type.hasChillSynergy) {
                tower.type.chillBonusMultiplierAt(tower.level).toDouble()
            } else {
                1.0
            }
            basePower * levelScale * chillSynergy
        }.toFloat()
    }

    private fun pickAffordableUpgrade(
        towers: Collection<TowerEntity>,
        availableGold: Int
    ): TowerEntity? {
        return towers
            .filter { tower ->
                val cost = tower.type.upgradeCostFrom(tower.level)
                cost != null && availableGold >= cost
            }
            .minByOrNull { it.level }
    }

    private fun shouldHoldGoldForCounterTower(
        existingTypes: List<TowerType>,
        hasArmoredThreat: Boolean,
        availableGold: Int,
        castleUrgent: Boolean,
        castleHp: Int
    ): Boolean {
        if (difficulty == AiDifficulty.EASY || existingTypes.isEmpty()) return false
        val hasArcane = TowerType.ARCANE in existingTypes
        val hasFrost = TowerType.FROST in existingTypes
        val minTowerCost = TowerType.ARCHER.buildCost

        // Don't panic-buy an Archer against armored foes when nearly able to afford Arcane
        if (hasArmoredThreat && !hasArcane && availableGold in minTowerCost until TowerType.ARCANE.buildCost && castleHp > 5) {
            return true
        }
        // Save briefly for Frost synergy as second tower if castle is not immediately dying
        if (!hasFrost && existingTypes.size >= 1 && !castleUrgent && availableGold in minTowerCost until TowerType.FROST.buildCost) {
            return true
        }
        return false
    }

    private fun maybeAddTargetingTweak(
        towers: Map<Int, TowerEntity>,
        hasHeavyArmoredThreat: Boolean,
        hasFastThreat: Boolean,
        commands: MutableList<MatchCommand>
    ) {
        if (hasHeavyArmoredThreat) {
            val arcane = towers.values.firstOrNull {
                it.type == TowerType.ARCANE && it.type.supportsTargeting && it.targetingMode != TargetingMode.STRONGEST
            }
            if (arcane != null) {
                commands.add(MatchCommand.CycleTargeting(Side.RIVAL, arcane.slotIndex))
                return
            }
        }
        if (hasFastThreat && !hasHeavyArmoredThreat) {
            val archer = towers.values.firstOrNull {
                it.type == TowerType.ARCHER && it.type.supportsTargeting && it.targetingMode == TargetingMode.STRONGEST
            }
            if (archer != null) {
                commands.add(MatchCommand.CycleTargeting(Side.RIVAL, archer.slotIndex))
            }
        }
    }

    private fun desiredMinimumTowers(elapsedSeconds: Float): Int = when {
        elapsedSeconds < 18f -> 1
        elapsedSeconds < 45f -> 2
        elapsedSeconds < 90f -> if (difficulty == AiDifficulty.EASY) 3 else 4
        elapsedSeconds < 150f -> when (difficulty) {
            AiDifficulty.EASY -> 4
            AiDifficulty.MEDIUM -> 5
            AiDifficulty.HARD -> 6
        }
        else -> when (difficulty) {
            AiDifficulty.EASY -> 5
            AiDifficulty.MEDIUM -> 6
            AiDifficulty.HARD -> 7
        }
    }

    private fun pickDefensiveTower(
        existingTypes: List<TowerType>,
        hasArmoredThreat: Boolean,
        hasFastOrSwarmThreat: Boolean,
        availableGold: Int
    ): TowerType? {
        val hasFrost = TowerType.FROST in existingTypes
        val hasArcane = TowerType.ARCANE in existingTypes
        val hasBombard = TowerType.BOMBARD in existingTypes

        val priorityList: List<TowerType> = when (difficulty) {
            AiDifficulty.EASY -> listOf(
                TowerType.ARCHER,
                TowerType.FROST,
                TowerType.ARCANE,
                TowerType.BOMBARD
            )
            AiDifficulty.MEDIUM -> buildList {
                if (existingTypes.isEmpty()) add(TowerType.ARCHER)
                if (hasArmoredThreat && !hasArcane) add(TowerType.ARCANE)
                if (!hasFrost && existingTypes.size >= 1) add(TowerType.FROST)
                if (hasFastOrSwarmThreat && !hasBombard) add(TowerType.BOMBARD)
                add(TowerType.ARCANE)
                add(TowerType.ARCHER)
                add(TowerType.BOMBARD)
            }
            AiDifficulty.HARD -> buildList {
                if (existingTypes.isEmpty()) add(TowerType.ARCHER)
                if (hasArmoredThreat && !hasArcane) add(TowerType.ARCANE)
                if (!hasFrost) add(TowerType.FROST)
                if (!hasArcane) add(TowerType.ARCANE)
                if (!hasBombard) add(TowerType.BOMBARD)
                add(TowerType.ARCANE)
                add(TowerType.BOMBARD)
                add(TowerType.ARCHER)
            }
        }
        return priorityList.firstOrNull { availableGold >= it.buildCost }
    }

    private fun pickOffensiveTroop(
        currentRound: Int,
        elapsedSeconds: Float,
        availableGold: Int,
        cooldowns: Map<TroopType, Float>,
        playerTowerCount: Int,
        playerHasArcane: Boolean,
        isAtMaxIncome: Boolean
    ): TroopType? {
        val candidates = buildList {
            if (elapsedSeconds > 65f && difficulty != AiDifficulty.EASY) {
                add(TroopType.SIEGE_RAM)
            }
            if (elapsedSeconds > 35f && (!playerHasArcane || difficulty == AiDifficulty.HARD || isAtMaxIncome)) {
                add(TroopType.RUNE_GOLEM)
            }
            if (elapsedSeconds > 20f && (playerTowerCount <= 2 || random.nextFloat() < 0.45f || isAtMaxIncome)) {
                add(TroopType.WOLF_RIDER)
            }
            if (elapsedSeconds > 10f) {
                add(TroopType.IRON_FOOTMAN)
            }
            if (!isAtMaxIncome) {
                add(TroopType.GOBLIN_RAIDER)
            }
        }.filter {
            it.isUnlocked(currentRound) && availableGold >= it.cost && canSend(cooldowns, it)
        }

        if (candidates.isEmpty()) return null
        return if (difficulty == AiDifficulty.EASY && candidates.size > 1 && random.nextFloat() < 0.6f) {
            candidates.last()
        } else {
            candidates.first()
        }
    }

    private fun canSend(cooldowns: Map<TroopType, Float>, type: TroopType): Boolean {
        return (cooldowns[type] ?: 0f) <= 0f
    }
}
