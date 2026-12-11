package com.example.game.model

import kotlin.math.hypot

data class Vec2(val x: Float, val y: Float) {
    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)
}

/**
 * Symmetrical battlefield geometry shared by both kingdoms in normalized [0..1] space across
 * all selectable [BattleMap] layouts.
 * Using normalized space ensures identical fairness and responsive rendering on phones, foldables, and tablets.
 */
object ArenaMapLayout {
    const val STARTING_CASTLE_HP = 35
    const val PLAYER_STARTING_GOLD = 115
    const val PLAYER_STARTING_INCOME = 12
    const val STARTING_INCOME = PLAYER_STARTING_INCOME
    const val MAX_PASSIVE_INCOME = 320
    const val INCOME_TICK_SECONDS = 8.0f
    const val SELL_REFUND_RATE = 0.65f
    const val SELL_REFUND_PERCENT = 65
    const val INITIAL_WAVE_DELAY_SECONDS = 10.0f
    const val WAVE_INTERVAL_SECONDS = 24.0f
    const val NEUTRAL_WAVE_SECONDS = WAVE_INTERVAL_SECONDS
    const val SUMMON_MIN_SPAWN_SPACING_SECONDS = 0.35f
    const val CHILL_SYNERGY_MULTIPLIER = 1.20f
    const val OVERCHARGE_SPEED_MULTIPLIER = 1.45f
    const val WAR_CRY_SPEED_MULTIPLIER = 1.35f
    const val BOSS_HP_MULTIPLIER = 1.65f
    const val MAX_TOWER_PLOTS = 8

    /** Summoned troops pour out of the gate faster in later rounds (0.35s early down to 0.15s late). */
    fun summonSpawnSpacingSeconds(currentRound: Int): Float {
        val r = (maxOf(1, currentRound) - 1)
        return (SUMMON_MIN_SPAWN_SPACING_SECONDS - r * 0.015f).coerceAtLeast(0.15f)
    }

    private class MapGeometry(
        val pathPoints: List<Vec2>,
        val buildPlots: List<Vec2>
    ) {
        val spawnGate: Vec2 = pathPoints.first()
        val castleGate: Vec2 = pathPoints.last()
        val cumulativeLengths: FloatArray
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

    private val geometries: Map<BattleMap, MapGeometry> = mapOf(
        // Classic winding S-curve highway (preserved verbatim for backwards compatibility)
        BattleMap.KINGSROAD_CROSSING to MapGeometry(
            pathPoints = listOf(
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
            ),
            buildPlots = listOf(
                Vec2(0.18f, 0.42f),  // 0: Upper-left pocket (entry straight + left vertical)
                Vec2(0.485f, 0.25f), // 1: Upper-center island (left + right verticals)
                Vec2(0.485f, 0.54f), // 2: Lower-center island (triple-bend choke)
                Vec2(0.19f, 0.72f),  // 3: Lower-left flank (left vertical + bottom-left bend)
                Vec2(0.79f, 0.44f),  // 4: Upper-right pocket (right vertical + exit straight)
                Vec2(0.78f, 0.72f),  // 5: Lower-right flank (right vertical + bottom-right bend)
                Vec2(0.485f, 0.89f), // 6: South bastion (full bottom straight + both lower bends)
                Vec2(0.80f, 0.11f)   // 7: Keep watchpoint (final approach to castle gate)
            )
        ),

        // Long double-hairpin switchback (~2.31 normalized length) rewarding AoE Frost, Pyre & Bombard killboxes
        BattleMap.TWIN_SWITCHBACK to MapGeometry(
            pathPoints = listOf(
                Vec2(0.05f, 0.20f),
                Vec2(0.68f, 0.20f),
                Vec2(0.73f, 0.25f),
                Vec2(0.73f, 0.45f),
                Vec2(0.68f, 0.50f),
                Vec2(0.30f, 0.50f),
                Vec2(0.25f, 0.55f),
                Vec2(0.25f, 0.75f),
                Vec2(0.30f, 0.80f),
                Vec2(0.92f, 0.80f)
            ),
            buildPlots = listOf(
                Vec2(0.35f, 0.35f),  // 0: Upper-west killbox (top + middle legs)
                Vec2(0.58f, 0.35f),  // 1: Upper-east hairpin pocket (prime triple-leg choke)
                Vec2(0.40f, 0.65f),  // 2: Lower-west hairpin pocket (prime triple-leg choke)
                Vec2(0.63f, 0.65f),  // 3: Lower-east killbox (middle + bottom legs)
                Vec2(0.14f, 0.35f),  // 4: Northwest flank (entry lane + west turn)
                Vec2(0.13f, 0.66f),  // 5: Southwest flank (lower hairpin outer rim)
                Vec2(0.85f, 0.35f),  // 6: Northeast flank (upper hairpin outer rim)
                Vec2(0.84f, 0.65f)   // 7: Southeast bastion (final approach to castle gate)
            )
        ),

        // Shorter high-tempo siege lane (~1.50 normalized length) sweeping around a central fortified choke island
        BattleMap.CITADEL_GAUNTLET to MapGeometry(
            pathPoints = listOf(
                Vec2(0.05f, 0.60f),
                Vec2(0.22f, 0.60f),
                Vec2(0.27f, 0.54f),
                Vec2(0.27f, 0.27f),
                Vec2(0.33f, 0.22f),
                Vec2(0.65f, 0.22f),
                Vec2(0.71f, 0.27f),
                Vec2(0.71f, 0.54f),
                Vec2(0.76f, 0.60f),
                Vec2(0.92f, 0.60f)
            ),
            buildPlots = listOf(
                Vec2(0.49f, 0.365f), // 0: Central Citadel Crown (prime central choke island)
                Vec2(0.39f, 0.57f),  // 1: Central Island Southwest Bastion
                Vec2(0.59f, 0.57f),  // 2: Central Island Southeast Bastion
                Vec2(0.15f, 0.39f),  // 3: West Rampart (entry + west climb)
                Vec2(0.83f, 0.39f),  // 4: East Rampart (east descent + castle straight)
                Vec2(0.49f, 0.11f),  // 5: North Overlook (upper bridge)
                Vec2(0.17f, 0.74f),  // 6: Southwest Gatehouse (entry lane)
                Vec2(0.81f, 0.74f)   // 7: Southeast Keep Watch (final castle approach)
            )
        )
    )

    private fun geometryOf(map: BattleMap): MapGeometry =
        geometries.getValue(map)

    // Backwards-compatible Kingsroad Crossing delegates
    val pathPoints: List<Vec2> get() = pathPoints(BattleMap.KINGSROAD_CROSSING)
    val spawnGate: Vec2 get() = spawnGate(BattleMap.KINGSROAD_CROSSING)
    val castleGate: Vec2 get() = castleGate(BattleMap.KINGSROAD_CROSSING)
    val buildPlots: List<Vec2> get() = buildPlots(BattleMap.KINGSROAD_CROSSING)
    val totalPathLength: Float get() = totalPathLength(BattleMap.KINGSROAD_CROSSING)

    fun pathPoints(map: BattleMap): List<Vec2> = geometryOf(map).pathPoints
    fun buildPlots(map: BattleMap): List<Vec2> = geometryOf(map).buildPlots
    fun spawnGate(map: BattleMap): Vec2 = geometryOf(map).spawnGate
    fun castleGate(map: BattleMap): Vec2 = geometryOf(map).castleGate
    fun totalPathLength(map: BattleMap): Float = geometryOf(map).totalPathLength

    /**
     * Converts base troop progress speed into consistent world-distance traversal across maps:
     * longer maps take proportionally longer to traverse; shorter maps are faster and higher-tempo.
     */
    fun pathSpeedScale(map: BattleMap): Float =
        if (map == BattleMap.KINGSROAD_CROSSING) {
            1f
        } else {
            totalPathLength(BattleMap.KINGSROAD_CROSSING) / totalPathLength(map)
        }

    fun samplePosition(progress: Float, map: BattleMap = BattleMap.KINGSROAD_CROSSING): Vec2 =
        geometryOf(map).samplePosition(progress)

    /**
     * Returns a unit direction vector tangent to the road at [progress] on [map],
     * smoothed across corners via a short look-behind/look-ahead chord so marching models turn fluidly.
     */
    fun sampleDirection(progress: Float, map: BattleMap = BattleMap.KINGSROAD_CROSSING): Vec2 {
        val delta = 0.014f
        val p0 = samplePosition((progress - delta).coerceIn(0f, 1f), map)
        val p1 = samplePosition((progress + delta).coerceIn(0f, 1f), map)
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
    val branch: TowerBranch = TowerBranch.A,
    val targetingMode: TargetingMode = TargetingMode.FIRST,
    val cooldownRemaining: Float = 0f,
    val aimAngleRadians: Float = 0f,
    val firePulse: Float = 0f,
    val upgradeFlash: Float = 0f,
    val totalKills: Int = 0,
    val totalDamageDealt: Float = 0f,
    val pulseCounter: Int = 0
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
    val walkPhase: Float = 0f,
    val burnDps: Float = 0f,
    val burnTimer: Float = 0f,
    val burnSourceSlot: Int = -1,
    val burnExplodesOnDeath: Boolean = false,
    val armorShred: Float = 0f,
    val poisonDps: Float = 0f,
    val poisonTimer: Float = 0f,
    val poisonSourceSlot: Int = -1,
    val stunTimer: Float = 0f,
    val brittleMultiplier: Float = 1f,
    val brittleTimer: Float = 0f,
    val isBoss: Boolean = false,
    val healCooldown: Float = 0f
) {
    val position: Vec2 get() = ArenaMapLayout.samplePosition(progress, BattleMap.KINGSROAD_CROSSING)
    fun position(map: BattleMap): Vec2 = ArenaMapLayout.samplePosition(progress, map)
    val isSlowed: Boolean get() = slowTimer > 0f && slowFactor < 0.99f
    val isBurning: Boolean get() = burnTimer > 0f && burnDps > 0f
    val isPoisoned: Boolean get() = poisonTimer > 0f && poisonDps > 0f
    val isStunned: Boolean get() = stunTimer > 0f
    val isBrittle: Boolean get() = brittleTimer > 0f && brittleMultiplier > 1.01f
    val effectiveArmor: Float get() = (type.armor - if (isBurning) armorShred else 0f).coerceAtLeast(0f)
    val killBounty: Int get() = if (isBoss) type.killBounty * 2 else type.killBounty
    val castleDamage: Int get() = if (isBoss) type.castleDamage + 1 else type.castleDamage
}

data class PendingSpawn(
    val troopType: TroopType,
    val delayRemaining: Float,
    val isNeutralWave: Boolean,
    val hpMultiplier: Float = 1f,
    val isBoss: Boolean = false
)

data class ProjectileEntity(
    val id: Long,
    val sourceTowerType: TowerType,
    val sourceSlotIndex: Int,
    val towerLevel: Int = 1,
    val towerBranch: TowerBranch = TowerBranch.A,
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
    val armorPiercing: Boolean,
    val burnDps: Float = 0f,
    val burnDuration: Float = 0f,
    val armorShred: Float = 0f,
    val burnExplodesOnDeath: Boolean = false,
    val poisonDps: Float = 0f,
    val poisonDuration: Float = 0f,
    val stunDuration: Float = 0f,
    val armorBonusMultiplier: Float = 1f,
    val maxHpBonusFraction: Float = 0f,
    val clusterBomblets: Int = 0
)

enum class EffectKind {
    ARROW_HIT,
    POISON_SPLASH,
    ARCANE_CHAIN,
    VOID_BEAM,
    FROST_NOVA,
    BOMBARD_BLAST,
    SEISMIC_SLAM,
    PYRE_FLARE,
    INFERNO_DEATH_BURST,
    SOLAR_BEAM,
    HEAL_PULSE,
    OVERCHARGE_PULSE,
    WAR_CRY_BURST,
    DEATH_BURST,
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
    val peakIncome: Int = baseIncomePerTick + summonedIncomeBonus,
    val overchargeTimer: Float = 0f,
    val overchargeCooldown: Float = 0f,
    val warCryCooldown: Float = 0f,
    val frenziedSummonsTimer: Float = 0f
) {
    val incomePerTick: Int get() = (baseIncomePerTick + summonedIncomeBonus).coerceAtMost(ArenaMapLayout.MAX_PASSIVE_INCOME)
    val isAtMaxIncome: Boolean get() = incomePerTick >= ArenaMapLayout.MAX_PASSIVE_INCOME
    val activeStandardWaveCount: Int get() = troops.count { it.isNeutralWave }
    val activeSummonedCount: Int get() = troops.count { !it.isNeutralWave }
    val queuedStandardWaveCount: Int get() = pendingSpawns.count { it.isNeutralWave }
    val queuedSummonedCount: Int get() = pendingSpawns.count { !it.isNeutralWave }
    val isOvercharged: Boolean get() = overchargeTimer > 0f
    val isSummonsFrenzied: Boolean get() = frenziedSummonsTimer > 0f

    fun powerCooldownRemaining(power: CommanderPower): Float = when (power) {
        CommanderPower.OVERCHARGE -> overchargeCooldown
        CommanderPower.WAR_CRY -> warCryCooldown
    }

    fun isPowerReady(power: CommanderPower): Boolean = powerCooldownRemaining(power) <= 0f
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
    val playerTroopsKilled: Int = 0,
    val map: BattleMap = BattleMap.KINGSROAD_CROSSING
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
    val matchSummary: MatchSummary? = null,
    val map: BattleMap = BattleMap.KINGSROAD_CROSSING
) {
    val isFinished: Boolean get() = matchSummary != null
    val waveNumber: Int get() = maxOf(1, currentRound)
    val isPrepPhase: Boolean get() = currentRound == 0
    val incomeProgress: Float
        get() = (1f - (incomeTimer / ArenaMapLayout.INCOME_TICK_SECONDS)).coerceIn(0f, 1f)
}
