package com.example.game.engine

import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.BattleState
import com.example.game.model.CommanderPower
import com.example.game.model.Side
import com.example.game.model.TargetingMode
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import kotlin.random.Random

/**
 * Tactical AI commander with three distinct personalities (Squire, Knight, Warlord).
 * Evaluates incoming lane danger with type-weighted tower power, counter-builds against armor/swarms
 * (including Pyre Spire armor-melt synergy), activates Overcharge and War Cry Commander Powers,
 * adjusts targeting modes across all 3 maps, respects round-based troop unlocks, upgrades choke points,
 * and invests surplus gold into Eco troops or coordinated Siege pushes.
 */
class TacticalAiCommander(
    private val difficulty: AiDifficulty,
    private val random: Random = Random.Default
) : OpponentController {

    private var thinkTimer: Float = 0.7f
    private var rushReserveMode: Boolean = false

    private fun preferredSlotOrderFor(map: BattleMap): List<Int> = when (map) {
        BattleMap.KINGSROAD_CROSSING -> listOf(2, 1, 0, 4, 3, 5, 6, 7)
        BattleMap.TWIN_SWITCHBACK -> listOf(1, 2, 0, 3, 4, 7, 6, 5)
        BattleMap.CITADEL_GAUNTLET -> listOf(0, 3, 4, 5, 1, 2, 6, 7)
    }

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
        val mapPlots = ArenaMapLayout.buildPlots(state.map)
        val preferredSlotOrder = preferredSlotOrderFor(state.map)
        val commands = mutableListOf<MatchCommand>()
        var projectedGold = ai.gold
        val projectedTowers = ai.towers.toMutableMap()
        val projectedCooldowns = ai.troopCooldowns.toMutableMap()
        val maxActions = if (difficulty == AiDifficulty.HARD || difficulty == AiDifficulty.SOVEREIGN) 2 else 1
        var actionsUsed = 0

        // 1. Measure active + queued danger on AI's own lane
        val activeIncomingHp = ai.troops.sumOf { (it.hp * (0.65f + it.progress * 0.9f)).toDouble() }
        val queuedIncomingHp = ai.pendingSpawns.sumOf { it.troopType.maxHp * it.hpMultiplier * 0.45 }
        val incomingHp = (activeIncomingHp + queuedIncomingHp).toFloat()

        val hasHeavyArmoredThreat = ai.troops.any { it.type.armor >= 8f || it.isBoss } ||
            ai.pendingSpawns.any { it.troopType.armor >= 8f || it.isBoss }
        val hasArmoredThreat = hasHeavyArmoredThreat ||
            ai.troops.any { it.type.armor >= 4f } ||
            ai.pendingSpawns.any { it.troopType.armor >= 4f }
        val hasFastOrSwarmThreat = ai.troops.size >= 3 ||
            ai.troops.any { it.type == TroopType.WOLF_RIDER } ||
            ai.pendingSpawns.any { it.troopType == TroopType.WOLF_RIDER }

        val towerPower = estimateTowerPower(projectedTowers.values)
        val castleUrgent = ai.castleHp <= (ai.maxCastleHp * 0.55f).toInt() || ai.troops.any { it.progress > 0.65f }
        val needsDefense = projectedTowers.isEmpty() ||
            (incomingHp > towerPower * 0.72f) ||
            (castleUrgent && projectedTowers.size < 5)

        // Commander Powers on MEDIUM/HARD: Overcharge defensively, War Cry offensively
        if (difficulty != AiDifficulty.EASY) {
            if (ai.overchargeCooldown <= 0f &&
                projectedTowers.isNotEmpty() &&
                ai.troops.isNotEmpty() &&
                (incomingHp > towerPower * 0.85f || castleUrgent)
            ) {
                commands.add(MatchCommand.ActivatePower(Side.RIVAL, CommanderPower.OVERCHARGE))
            }

            if (ai.warCryCooldown <= 0f && !player.isSummonsFrenzied) {
                val rivalSummonsOnPlayerLane = player.troops.filter { !it.isNeutralWave }
                val hasStrongPush = rivalSummonsOnPlayerLane.size >= 3 ||
                    rivalSummonsOnPlayerLane.any {
                        it.type == TroopType.RUNE_GOLEM ||
                            it.type == TroopType.SIEGE_RAM ||
                            it.type == TroopType.IRON_BEHEMOTH
                    }
                if (hasStrongPush) {
                    commands.add(MatchCommand.ActivatePower(Side.RIVAL, CommanderPower.WAR_CRY))
                }
            }
        }

        // Free tactical targeting tweak on MEDIUM/HARD when countering armored/boss or fast waves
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
                it !in projectedTowers && it < mapPlots.size
            }
            val shouldUpgradeFirst = projectedTowers.isNotEmpty() &&
                (emptySlot == null || (projectedTowers.size >= 3 && random.nextFloat() < difficulty.upgradeThreshold))

            if (shouldUpgradeFirst && actionsUsed < maxActions) {
                val upgradeCandidate = pickAffordableUpgrade(projectedTowers.values, projectedGold)
                if (upgradeCandidate != null) {
                    val cost = upgradeCandidate.type.upgradeCostFrom(upgradeCandidate.level)!!
                    val branch = pickUpgradeBranch(upgradeCandidate, hasArmoredThreat)
                    commands.add(MatchCommand.UpgradeTower(Side.RIVAL, upgradeCandidate.slotIndex, branch))
                    projectedGold -= cost
                    projectedTowers[upgradeCandidate.slotIndex] =
                        upgradeCandidate.copy(level = upgradeCandidate.level + 1, branch = branch)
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

        // 3. Hard & Sovereign AI occasionally bank gold for a Siege Ram / Obsidian Behemoth push if unlocked and stable
        val heavyFinisher = if (TroopType.IRON_BEHEMOTH.isUnlocked(state.currentRound) && ai.incomePerTick >= 90) {
            TroopType.IRON_BEHEMOTH
        } else {
            TroopType.SIEGE_RAM
        }
        if ((difficulty == AiDifficulty.HARD || difficulty == AiDifficulty.SOVEREIGN) &&
            heavyFinisher.isUnlocked(state.currentRound) &&
            state.elapsedSeconds > 140f &&
            !needsDefense &&
            actionsUsed < maxActions
        ) {
            val rushChance = if (difficulty == AiDifficulty.SOVEREIGN) 0.28f else 0.22f
            if (!rushReserveMode && ai.incomePerTick >= 40 && random.nextFloat() < rushChance) {
                rushReserveMode = true
            }
            if (rushReserveMode) {
                if (projectedGold >= heavyFinisher.cost && canSend(projectedCooldowns, heavyFinisher)) {
                    commands.add(MatchCommand.SummonTroop(Side.RIVAL, heavyFinisher))
                    projectedGold -= heavyFinisher.cost
                    projectedCooldowns[heavyFinisher] = heavyFinisher.sendCooldownForRound(state.currentRound)
                    rushReserveMode = false
                    actionsUsed++
                    // Follow up with a Battle Cleric (to heal the finisher) or Wolf Rider if affordable
                    val escort = if (TroopType.WAR_CLERIC.isUnlocked(state.currentRound) &&
                        projectedGold >= TroopType.WAR_CLERIC.cost &&
                        canSend(projectedCooldowns, TroopType.WAR_CLERIC)
                    ) {
                        TroopType.WAR_CLERIC
                    } else if (TroopType.WOLF_RIDER.isUnlocked(state.currentRound) &&
                        projectedGold >= TroopType.WOLF_RIDER.cost &&
                        canSend(projectedCooldowns, TroopType.WOLF_RIDER)
                    ) {
                        TroopType.WOLF_RIDER
                    } else {
                        null
                    }
                    if (actionsUsed < maxActions && escort != null) {
                        commands.add(MatchCommand.SummonTroop(Side.RIVAL, escort))
                        projectedGold -= escort.cost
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
                playerHasAntiArmor = player.towers.values.any {
                    it.type == TowerType.ARCANE || it.type == TowerType.PYRE
                },
                isAtMaxIncome = ai.isAtMaxIncome
            )
            if (troopToSend != null) {
                commands.add(MatchCommand.SummonTroop(Side.RIVAL, troopToSend))
                projectedGold -= troopToSend.cost
                projectedCooldowns[troopToSend] = troopToSend.sendCooldownForRound(state.currentRound)
                actionsUsed++
            }
        }

        // 5. Spend surplus gold on lowest-level affordable upgrade so late-game AI keeps scaling
        if (projectedGold >= 150 && actionsUsed < maxActions) {
            val candidate = pickAffordableUpgrade(projectedTowers.values, projectedGold)
            if (candidate != null) {
                val branch = pickUpgradeBranch(candidate, hasArmoredThreat)
                commands.add(MatchCommand.UpgradeTower(Side.RIVAL, candidate.slotIndex, branch))
            }
        }

        return commands
    }

    private fun pickUpgradeBranch(tower: TowerEntity, hasArmoredThreat: Boolean): com.example.game.model.TowerBranch {
        if (tower.level + 1 < TowerType.MAX_LEVEL) return tower.branch
        return if (hasArmoredThreat) {
            // Favor anti-armor/boss specialists (Venom, Void Beam, Brittle, Seismic, Solar)
            if (random.nextFloat() < 0.70f) com.example.game.model.TowerBranch.B else com.example.game.model.TowerBranch.A
        } else {
            // Favor AoE/volley/swarm clearers (3-Volley, 5-Chain, Deep Freeze, Cluster, Inferno)
            if (random.nextFloat() < 0.65f) com.example.game.model.TowerBranch.A else com.example.game.model.TowerBranch.B
        }
    }

    private fun estimateTowerPower(towers: Collection<TowerEntity>): Float {
        val hasFrost = towers.any { it.type == TowerType.FROST }
        val hasPyre = towers.any { it.type == TowerType.PYRE }
        return towers.sumOf { tower ->
            val basePower = when (tower.type) {
                TowerType.ARCHER -> 105.0
                TowerType.ARCANE -> 145.0
                TowerType.FROST -> 85.0
                TowerType.BOMBARD -> 155.0
                TowerType.PYRE -> 140.0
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
            val pyreArmorShredSynergy = if (hasPyre && (tower.type == TowerType.ARCHER || tower.type == TowerType.BOMBARD)) {
                1.15
            } else {
                1.0
            }
            basePower * levelScale * chillSynergy * pyreArmorShredSynergy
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
        val hasAntiArmor = TowerType.ARCANE in existingTypes || TowerType.PYRE in existingTypes
        val hasFrost = TowerType.FROST in existingTypes
        val minTowerCost = TowerType.ARCHER.buildCost

        // Don't panic-buy an Archer against armored foes when nearly able to afford Arcane or Pyre
        if (hasArmoredThreat && !hasAntiArmor && availableGold in minTowerCost until TowerType.ARCANE.buildCost && castleHp > 5) {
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
            val antiArmorTower = towers.values.firstOrNull {
                (it.type == TowerType.ARCANE || it.type == TowerType.PYRE) &&
                    it.type.supportsTargeting &&
                    it.targetingMode != TargetingMode.STRONGEST
            }
            if (antiArmorTower != null) {
                commands.add(MatchCommand.CycleTargeting(Side.RIVAL, antiArmorTower.slotIndex))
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
            AiDifficulty.SOVEREIGN -> 7
        }
        else -> when (difficulty) {
            AiDifficulty.EASY -> 5
            AiDifficulty.MEDIUM -> 6
            AiDifficulty.HARD -> 7
            AiDifficulty.SOVEREIGN -> 8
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
        val hasPyre = TowerType.PYRE in existingTypes
        val hasPhysicalCarry = TowerType.ARCHER in existingTypes || TowerType.BOMBARD in existingTypes

        val priorityList: List<TowerType> = when (difficulty) {
            AiDifficulty.EASY -> listOf(
                TowerType.ARCHER,
                TowerType.FROST,
                TowerType.ARCANE,
                TowerType.PYRE,
                TowerType.BOMBARD
            )
            AiDifficulty.MEDIUM -> buildList {
                if (existingTypes.isEmpty()) add(TowerType.ARCHER)
                if (hasArmoredThreat && !hasArcane && !hasPyre) {
                    add(TowerType.ARCANE)
                    add(TowerType.PYRE)
                }
                if (!hasFrost && existingTypes.size >= 1) add(TowerType.FROST)
                if (!hasPyre && (hasArmoredThreat || (hasFastOrSwarmThreat && hasPhysicalCarry) || existingTypes.size >= 2)) {
                    add(TowerType.PYRE)
                }
                if (hasFastOrSwarmThreat && !hasBombard) add(TowerType.BOMBARD)
                add(TowerType.PYRE)
                add(TowerType.ARCANE)
                add(TowerType.ARCHER)
                add(TowerType.BOMBARD)
            }
            AiDifficulty.HARD, AiDifficulty.SOVEREIGN -> buildList {
                if (existingTypes.isEmpty()) add(TowerType.ARCHER)
                if (hasArmoredThreat && !hasArcane && !hasPyre) {
                    add(TowerType.PYRE)
                    add(TowerType.ARCANE)
                }
                if (!hasFrost) add(TowerType.FROST)
                if (!hasPyre && (hasArmoredThreat || hasPhysicalCarry || existingTypes.size >= 2)) {
                    add(TowerType.PYRE)
                }
                if (!hasArcane) add(TowerType.ARCANE)
                if (!hasBombard) add(TowerType.BOMBARD)
                add(TowerType.PYRE)
                add(TowerType.BOMBARD)
                add(TowerType.ARCANE)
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
        playerHasAntiArmor: Boolean,
        isAtMaxIncome: Boolean
    ): TroopType? {
        val candidates = buildList {
            if (elapsedSeconds > 160f && difficulty != AiDifficulty.EASY) {
                add(TroopType.IRON_BEHEMOTH)
            }
            if (elapsedSeconds > 65f && difficulty != AiDifficulty.EASY) {
                add(TroopType.SIEGE_RAM)
            }
            if (elapsedSeconds > 50f && random.nextFloat() < 0.35f) {
                add(TroopType.WAR_CLERIC)
            }
            if (elapsedSeconds > 35f &&
                (!playerHasAntiArmor || difficulty == AiDifficulty.HARD || difficulty == AiDifficulty.SOVEREIGN || isAtMaxIncome)
            ) {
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
