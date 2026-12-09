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
    const val PLAYER_STARTING_GOLD = 115
    const val PLAYER_STARTING_INCOME = 12
    const val STARTING_INCOME = PLAYER_STARTING_INCOME
    const val MAX_PASSIVE_INCOME = 150
    const val INCOME_TICK_SECONDS = 8.0f
    const val SELL_REFUND_RATE = 0.65f
    const val SELL_REFUND_PERCENT = 65
    const val INITIAL_WAVE_DELAY_SECONDS = 8.0f
    const val WAVE_INTERVAL_SECONDS = 20.0f
    const val NEUTRAL_WAVE_SECONDS = WAVE_INTERVAL_SECONDS
    const val SUMMON_MIN_SPAWN_SPACING_SECONDS = 0.35f
    const val CHILL_SYNERGY_MULTIPLIER = 1.20f
    const val MAX_TOWER_PLOTS = 8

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

    // 8 balanced tactical build plots tucked along the S-curve bends so every tower covers generous road arcs.
    val buildPlots: List<Vec2> = listOf(
        Vec2(0.18f, 0.42f),  // 0: Upper-left pocket (entry straight + left vertical)
        Vec2(0.485f, 0.25f), // 1: Upper-center island (left + right verticals)
        Vec2(0.485f, 0.54f), // 2: Lower-center island (triple-bend choke)
        Vec2(0.19f, 0.72f),  // 3: Lower-left flank (left vertical + bottom-left bend)
        Vec2(0.79f, 0.44f),  // 4: Upper-right pocket (right vertical + exit straight)
        Vec2(0.78f, 0.72f),  // 5: Lower-right flank (right vertical + bottom-right bend)
        Vec2(0.485f, 0.89f), // 6: South bastion (full bottom straight + both lower bends)
        Vec2(0.80f, 0.11f)   // 7: Keep watchpoint (final approach to castle gate)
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

    /**
     * Returns a unit direction vector tangent to the S-curve road at [progress],
     * smoothed across corners via a short look-behind/look-ahead chord so marching models turn fluidly.
     */
    fun sampleDirection(progress: Float): Vec2 {
        val delta = 0.014f
        val p0 = samplePosition((progress - delta).coerceIn(0f, 1f))
        val p1 = samplePosition((progress + delta).coerceIn(0f, 1f))
        val dx = p1.x - p0.x
        val dy = p1.y - p0.y
        val len = hypot(dx, dy)
        return if (len > 0.0001f) Vec2(dx / len, dy / len) else Vec2(1f, 0f)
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
    val upgradeFlash: Float = 0f,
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

data class PendingSpawn(
    val troopType: TroopType,
    val delayRemaining: Float,
    val isNeutralWave: Boolean,
    val hpMultiplier: Float = 1f
)

data class ProjectileEntity(
    val id: Long,
    val sourceTowerType: TowerType,
    val sourceSlotIndex: Int,
    val towerLevel: Int = 1,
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
    TOWER_UPGRADE,
    GOLD_BOUNTY,
    INCOME_PAYOUT,
    KILL_BOUNTY,
    SELL_REFUND,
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
    val baseIncomePerTick: Int = ArenaMapLayout.STARTING_INCOME,
    val summonedIncomeBonus: Int = 0,
    val castleHp: Int = ArenaMapLayout.STARTING_CASTLE_HP,
    val maxCastleHp: Int = ArenaMapLayout.STARTING_CASTLE_HP,
    val towers: Map<Int, TowerEntity> = emptyMap(),
    val troops: List<TroopEntity> = emptyList(),
    val pendingSpawns: List<PendingSpawn> = emptyList(),
    val projectiles: List<ProjectileEntity> = emptyList(),
    val effects: List<VisualEffect> = emptyList(),
    val troopCooldowns: Map<TroopType, Float> = emptyMap(),
    val castleHitFlash: Float = 0f,
    val incomeFlash: Float = 0f,
    val totalTroopsSent: Int = 0,
    val totalTowersBuilt: Int = 0,
    val totalPassiveGoldEarned: Int = 0,
    val totalBountyGoldEarned: Int = 0,
    val totalTroopsKilled: Int = 0,
    val peakIncome: Int = baseIncomePerTick + summonedIncomeBonus
) {
    val incomePerTick: Int get() = (baseIncomePerTick + summonedIncomeBonus).coerceAtMost(ArenaMapLayout.MAX_PASSIVE_INCOME)
    val isAtMaxIncome: Boolean get() = incomePerTick >= ArenaMapLayout.MAX_PASSIVE_INCOME
    val activeStandardWaveCount: Int get() = troops.count { it.isNeutralWave }
    val activeSummonedCount: Int get() = troops.count { !it.isNeutralWave }
    val queuedStandardWaveCount: Int get() = pendingSpawns.count { it.isNeutralWave }
    val queuedSummonedCount: Int get() = pendingSpawns.count { !it.isNeutralWave }
}

enum class MatchOutcome {
    VICTORY,
    DEFEAT,
    DRAW
}

data class MatchSummary(
    val difficulty: AiDifficulty,
    val outcome: MatchOutcome,
    val durationSeconds: Int,
    val roundsReached: Int,
    val playerRemainingHp: Int,
    val rivalRemainingHp: Int,
    val playerPeakIncome: Int,
    val playerTroopsSent: Int,
    val playerTowersBuilt: Int,
    val playerPassiveGold: Int = 0,
    val playerBountyGold: Int = 0,
    val playerTroopsKilled: Int = 0
) {
    val isVictory: Boolean get() = outcome == MatchOutcome.VICTORY
    val playerWon: Boolean get() = outcome == MatchOutcome.VICTORY
}

/**
 * Snapshot of an active 1v1 match.
 *
 * Round semantics:
 * - [currentRound] starts at `0` during the initial prep countdown ([ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS]),
 *   then increments to `1`, `2`, ... each time that round's standard wave launches.
 * - [nextWaveSpec] always describes the upcoming round (`currentRound + 1`) that will spawn when [waveTimer] hits `0`.
 * - [waveNumber] is a 1-indexed compatibility alias equal to `maxOf(1, currentRound)`.
 */
data class BattleState(
    val difficulty: AiDifficulty,
    val player: KingdomState,
    val rival: KingdomState,
    val elapsedSeconds: Float = 0f,
    val incomeTimer: Float = ArenaMapLayout.INCOME_TICK_SECONDS,
    val waveTimer: Float = ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS,
    val currentRound: Int = 0,
    val nextWaveSpec: RoundWaveSpec = GameCatalog.roundWaveSpec(1),
    val activeRoundTitle: String = "Prep Phase",
    val waveAlertTimer: Float = 0f,
    val nextEntityId: Long = 1L,
    val speedMultiplier: Int = 1,
    val isPaused: Boolean = false,
    val selectedPlotIndex: Int? = null,
    val previewTowerType: TowerType? = null,
    val matchSummary: MatchSummary? = null
) {
    val isFinished: Boolean get() = matchSummary != null
    val waveNumber: Int get() = maxOf(1, currentRound)
    val isPrepPhase: Boolean get() = currentRound == 0
    val incomeProgress: Float
        get() = (1f - (incomeTimer / ArenaMapLayout.INCOME_TICK_SECONDS)).coerceIn(0f, 1f)
}
