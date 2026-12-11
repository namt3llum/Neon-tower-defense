package com.example.game.engine

import com.example.game.model.BattleState
import com.example.game.model.CommanderPower
import com.example.game.model.Side
import com.example.game.model.TowerBranch
import com.example.game.model.TowerType
import com.example.game.model.TroopType

/**
 * Discrete, deterministic actions that mutate a 1v1 match.
 * Both the local player and the opponent controller emit these commands, keeping the engine
 * cleanly ready for future networked multiplayer transports.
 */
sealed interface MatchCommand {
    val side: Side

    data class BuildTower(
        override val side: Side,
        val slotIndex: Int,
        val towerType: TowerType
    ) : MatchCommand

    data class UpgradeTower(
        override val side: Side,
        val slotIndex: Int,
        val branch: TowerBranch = TowerBranch.A
    ) : MatchCommand

    data class SellTower(
        override val side: Side,
        val slotIndex: Int
    ) : MatchCommand

    data class CycleTargeting(
        override val side: Side,
        val slotIndex: Int
    ) : MatchCommand

    data class SummonTroop(
        override val side: Side,
        val troopType: TroopType
    ) : MatchCommand

    data class ActivatePower(
        override val side: Side,
        val power: CommanderPower
    ) : MatchCommand
}

/**
 * Pluggable opponent abstraction. Currently backed by [TacticalAiCommander], and designed so an
 * online multiplayer transport can drop in without altering the battle engine or UI.
 */
interface OpponentController {
    fun reset()
    fun decideCommands(state: BattleState, dtSeconds: Float): List<MatchCommand>
}
