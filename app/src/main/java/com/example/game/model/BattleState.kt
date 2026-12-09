package com.example.game.model

import kotlin.math.hypot

data class Vec2(val x: Float, val y: Float) {
    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)
}

/**
 * Symmetrical S-curve battlefield geometry shared by both kingdoms in normalized [0..1] space.
 * Using normalized space ensures identical fairness and responsive rendering on phones, foldables, and tablets.
 */
object ArenaMapLayout {
    const val STARTING_CASTLE_HP = 20
    const val PLAYER_STARTING_GOLD = 160
    const val PLAYER_STARTING_INCOME = 20
    const val INCOME_TICK_SECONDS = 6.0f
    const val NEUTRAL_WAVE_SECONDS = 20.0f

    val pathPoints: List<Vec2> = listOf(
        Vec2(0.05f, 0.24f),
        Vec2(0.28f, 0.24f),
        Vec2(0.32f, 0.29f),
        Vec2(0.32f, 0.72f),
        Vec2(0.37f, 0.78f),
        Vec2(0.60f, 0.78f),
        Vec2(0.65f, 0.71f),
        Vec2(0.65f, 0.29f),
        Vec2(0.70f, 0.24f),
        Vec2(0.92f, 0.24f)
    )

    val spawnGate: Vec2 = pathPoints.first()
    val castleGate: Vec2 = pathPoints.last()

    // 6 tactical build plots tucked along the S-curve bends so each tower covers generous road arcs.
    val buildPlots: List<Vec2> = listOf(
        Vec2(0.18f, 0.50f),
        Vec2(0.485f, 0.26f),
        Vec2(0.485f, 0.55f),
        Vec2(0.19f, 0.80f),
        Vec2(0.79f, 0.52f),
        Vec2(0.81f, 0.80f)
    )

    private val cumulativeLengths: FloatArray
    val totalPathLength: Float

    init {
        val lengths = FloatArray(pathPoints.size)
        var acc = 0f
        for (i in 1 until pathPoints.size) {
            acc += pathPoints[i - 1].distanceTo(pathPoints[i])
            lengths[i] = acc
        }
        cumulativeLengths = lengths
        totalPathLength = acc
    }

    fun samplePosition(progress: Float): Vec2 {
        val clamped = progress.coerceIn(0f, 1f)
        val targetDist = clamped * totalPathLength
        for (i in 1 until pathPoints.size) {
            if (targetDist <= cumulativeLengths[i] || i == pathPoints.lastIndex) {
                val segStart = cumulativeLengths[i - 1]
                val segLen = (cumulativeLengths[i] - segStart).coerceAtLeast(0.0001f)
                val t = ((targetDist - segStart) / segLen).coerceIn(0f, 1f)
                val a = pathPoints[i - 1]
                val b = pathPoints[i]
                return Vec2(
                    x = a.x + (b.x - a.x) * t,
                    y = a.y + (b.y - a.y) * t
                )
            }
        }
        return pathPoints.last()
    }
}

data class TowerEntity(
    val slotIndex: Int,
    val type: TowerType,
    val level: Int = 1,
    val targetingMode: TargetingMode = TargetingMode.FIRST,
    val cooldownRemaining: Float = 0f,
    val aimAngleRadians: Float = 0f,
    val firePulse: Float = 0f,
    val totalKills: Int = 0
)

data class TroopEntity(
    val id: Long,
    val type: TroopType,
    val progress: Float = 0f,
    val hp: Float = type.maxHp,
    val maxHp: Float = type.maxHp,
    val slowFactor: Float = 1f,
    val slowTimer: Float = 0f,
    val isNeutralWave: Boolean = false,
    val hitFlashTimer: Float = 0f,
    val walkPhase: Float = 0f
) {
    val position: Vec2 get() = ArenaMapLayout.samplePosition(progress)
    val isSlowed: Boolean get() = slowTimer > 0f && slowFactor < 0.99f
}

data class ProjectileEntity(
    val id: Long,
    val sourceTowerType: TowerType,
    val from: Vec2,
    val current: Vec2,
    val targetTroopId: Long,
    val lastKnownTargetPos: Vec2,
    val damage: Float,
    val speed: Float,
    val splashRadius: Float,
    val slowFactor: Float,
    val slowDuration: Float,
    val chainCount: Int,
    val armorPiercing: Boolean
)

enum class EffectKind {
    ARROW_HIT,
    ARCANE_CHAIN,
    FROST_NOVA,
    BOMBARD_BLAST,
    GOLD_BOUNTY,
    ECO_GAIN,
    CASTLE_BREACH
}

data class VisualEffect(
    val id: Long,
    val kind: EffectKind,
    val position: Vec2,
    val secondaryPosition: Vec2? = null,
    val radius: Float = 0.05f,
    val label: String? = null,
    val age: Float = 0f,
    val duration: Float = 0.45f
) {
    val normalizedProgress: Float get() = (age / duration).coerceIn(0f, 1f)
}

data class KingdomState(
    val side: Side,
    val gold: Int,
    val incomePerTick: Int,
    val castleHp: Int = ArenaMapLayout.STARTING_CASTLE_HP,
    val maxCastleHp: Int = ArenaMapLayout.STARTING_CASTLE_HP,
    val towers: Map<Int, TowerEntity> = emptyMap(),
    val troops: List<TroopEntity> = emptyList(),
    val projectiles: List<ProjectileEntity> = emptyList(),
    val effects: List<VisualEffect> = emptyList(),
    val troopCooldowns: Map<TroopType, Float> = emptyMap(),
    val castleHitFlash: Float = 0f,
    val incomeFlash: Float = 0f,
    val totalTroopsSent: Int = 0,
    val totalTowersBuilt: Int = 0,
    val peakIncome: Int = incomePerTick
)

data class MatchSummary(
    val difficulty: AiDifficulty,
    val isVictory: Boolean,
    val durationSeconds: Int,
    val playerRemainingHp: Int,
    val rivalRemainingHp: Int,
    val playerPeakIncome: Int,
    val playerTroopsSent: Int,
    val playerTowersBuilt: Int
)

data class BattleState(
    val difficulty: AiDifficulty,
    val player: KingdomState,
    val rival: KingdomState,
    val elapsedSeconds: Float = 0f,
    val incomeTimer: Float = ArenaMapLayout.INCOME_TICK_SECONDS,
    val waveTimer: Float = ArenaMapLayout.NEUTRAL_WAVE_SECONDS,
    val waveNumber: Int = 1,
    val speedMultiplier: Int = 1,
    val isPaused: Boolean = false,
    val selectedPlotIndex: Int? = null,
    val previewTowerType: TowerType? = null,
    val matchSummary: MatchSummary? = null
) {
    val isFinished: Boolean get() = matchSummary != null
    val incomeProgress: Float
        get() = (1f - (incomeTimer / ArenaMapLayout.INCOME_TICK_SECONDS)).coerceIn(0f, 1f)
}
