package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleState
import com.example.game.model.Side
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import kotlin.random.Random

/**
 * Tactical AI commander with three distinct personalities (Squire, Knight, Warlord).
 * Evaluates incoming lane danger, counter-builds against armor/swarms, upgrades choke points,
 * and invests surplus gold into Eco troops or coordinated Siege pushes.
 */
class TacticalAiCommander(
    private val difficulty: AiDifficulty,
    private val random: Random = Random.Default
) : OpponentController {

    private var thinkTimer: Float = 0.7f
    private var rushReserveMode: Boolean = false

    // Prioritized choke-point slots on the S-curve (center bends first)
    private val preferredSlotOrder = listOf(2, 1, 0, 4, 3, 5)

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

        // 1. Measure active danger on AI's own lane
        val incomingHp = ai.troops.sumOf { (it.hp * (0.65f + it.progress * 0.9f)).toDouble() }.toFloat()
        val hasArmoredThreat = ai.troops.any { it.type.armor >= 4f }
        val hasFastOrSwarmThreat = ai.troops.size >= 3 || ai.troops.any { it.type == TroopType.WOLF_RIDER }
        val towerPower = ai.towers.values.sumOf { it.level * 110 }
        val castleUrgent = ai.castleHp <= 12 || ai.troops.any { it.progress > 0.65f }
        val needsDefense = ai.towers.isEmpty() ||
            (incomingHp > towerPower * 0.72f) ||
            (castleUrgent && ai.towers.size < 4)

        // 2. Build or upgrade defenses when threatened or opening the match
        if (needsDefense || (ai.towers.size < desiredMinimumTowers(state.elapsedSeconds))) {
            val emptySlot = preferredSlotOrder.firstOrNull { it !in ai.towers && it < ArenaMapLayout.buildPlots.size }
            val shouldUpgradeFirst = ai.towers.isNotEmpty() &&
                (emptySlot == null || (ai.towers.size >= 3 && random.nextFloat() < difficulty.upgradeThreshold))

            if (shouldUpgradeFirst) {
                val upgradeCandidate = ai.towers.values
                    .filter { it.level < 3 }
                    .sortedBy { it.level }
                    .firstOrNull { tower ->
                        val cost = tower.type.upgradeCostFrom(tower.level)
                        cost != null && projectedGold >= cost
                    }
                if (upgradeCandidate != null) {
                    val cost = upgradeCandidate.type.upgradeCostFrom(upgradeCandidate.level)!!
                    commands.add(MatchCommand.UpgradeTower(Side.RIVAL, upgradeCandidate.slotIndex))
                    projectedGold -= cost
                    return commands
                }
            }

            if (emptySlot != null) {
                val chosenTower = pickDefensiveTower(
                    existingTypes = ai.towers.values.map { it.type },
                    hasArmoredThreat = hasArmoredThreat,
                    hasFastOrSwarmThreat = hasFastOrSwarmThreat,
                    availableGold = projectedGold
                )
                if (chosenTower != null && projectedGold >= chosenTower.buildCost) {
                    commands.add(MatchCommand.BuildTower(Side.RIVAL, emptySlot, chosenTower))
                    projectedGold -= chosenTower.buildCost
                    return commands
                }
            }
        }

        // 3. Hard AI occasionally banks gold for a Siege Ram or Golem push if stable
        if (difficulty == AiDifficulty.HARD && state.elapsedSeconds > 55f && !needsDefense) {
            if (!rushReserveMode && ai.incomePerTick >= 55 && random.nextFloat() < 0.22f) {
                rushReserveMode = true
            }
            if (rushReserveMode) {
                if (projectedGold >= TroopType.SIEGE_RAM.cost && canSend(ai.troopCooldowns, TroopType.SIEGE_RAM)) {
                    commands.add(MatchCommand.SummonTroop(Side.RIVAL, TroopType.SIEGE_RAM))
                    projectedGold -= TroopType.SIEGE_RAM.cost
                    rushReserveMode = false
                    // Follow up with a Wolf Rider if affordable
                    if (projectedGold >= TroopType.WOLF_RIDER.cost && canSend(ai.troopCooldowns, TroopType.WOLF_RIDER)) {
                        commands.add(MatchCommand.SummonTroop(Side.RIVAL, TroopType.WOLF_RIDER))
                    }
                    return commands
                } else if (projectedGold < TroopType.SIEGE_RAM.cost) {
                    // Hold gold briefly for the rush
                    return emptyList()
                }
            }
        }

        // 4. Economy & Offensive Pressure: summon troops to raise passive income and attack Player
        val shouldSummon = random.nextFloat() < difficulty.ecoPreference || projectedGold >= 135
        if (shouldSummon) {
            val troopToSend = pickOffensiveTroop(
                elapsedSeconds = state.elapsedSeconds,
                availableGold = projectedGold,
                cooldowns = ai.troopCooldowns,
                playerTowerCount = player.towers.size,
                playerHasArcane = player.towers.values.any { it.type == TowerType.ARCANE }
            )
            if (troopToSend != null) {
                commands.add(MatchCommand.SummonTroop(Side.RIVAL, troopToSend))
                projectedGold -= troopToSend.cost
            }
        }

        // 5. Spend surplus gold on upgrades so late-game AI keeps scaling
        if (projectedGold >= 150) {
            val candidate = ai.towers.values
                .filter { it.level < 3 }
                .minByOrNull { it.level }
            val cost = candidate?.let { it.type.upgradeCostFrom(it.level) }
            if (candidate != null && cost != null && projectedGold >= cost) {
                commands.add(MatchCommand.UpgradeTower(Side.RIVAL, candidate.slotIndex))
            }
        }

        return commands
    }

    private fun desiredMinimumTowers(elapsedSeconds: Float): Int = when {
        elapsedSeconds < 18f -> 1
        elapsedSeconds < 45f -> 2
        elapsedSeconds < 90f -> if (difficulty == AiDifficulty.EASY) 3 else 4
        else -> if (difficulty == AiDifficulty.EASY) 4 else 5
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
                if (!hasFrost && existingTypes.size >= 1) add(TowerType.FROST)
                if (hasArmoredThreat && !hasArcane) add(TowerType.ARCANE)
                if (hasFastOrSwarmThreat && !hasBombard) add(TowerType.BOMBARD)
                add(TowerType.ARCANE)
                add(TowerType.ARCHER)
                add(TowerType.BOMBARD)
            }
            AiDifficulty.HARD -> buildList {
                if (existingTypes.isEmpty()) add(TowerType.ARCHER)
                if (!hasFrost) add(TowerType.FROST)
                if (hasArmoredThreat || !hasArcane) add(TowerType.ARCANE)
                if (!hasBombard) add(TowerType.BOMBARD)
                add(TowerType.ARCANE)
                add(TowerType.BOMBARD)
                add(TowerType.ARCHER)
            }
        }
        return priorityList.firstOrNull { availableGold >= it.buildCost }
    }

    private fun pickOffensiveTroop(
        elapsedSeconds: Float,
        availableGold: Int,
        cooldowns: Map<TroopType, Float>,
        playerTowerCount: Int,
        playerHasArcane: Boolean
    ): TroopType? {
        val candidates = buildList {
            if (elapsedSeconds > 65f && difficulty != AiDifficulty.EASY) {
                add(TroopType.SIEGE_RAM)
            }
            if (elapsedSeconds > 35f && (!playerHasArcane || difficulty == AiDifficulty.HARD)) {
                add(TroopType.RUNE_GOLEM)
            }
            if (elapsedSeconds > 20f && (playerTowerCount <= 2 || random.nextFloat() < 0.45f)) {
                add(TroopType.WOLF_RIDER)
            }
            if (elapsedSeconds > 10f) {
                add(TroopType.IRON_FOOTMAN)
            }
            add(TroopType.GOBLIN_RAIDER)
        }.filter { availableGold >= it.cost && canSend(cooldowns, it) }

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
