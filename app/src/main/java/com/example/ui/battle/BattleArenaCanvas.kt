package com.example.ui.battle

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.EffectKind
import com.example.game.model.KingdomState
import com.example.game.model.ProjectileEntity
import com.example.game.model.Side
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopEntity
import com.example.game.model.TroopType
import com.example.game.model.Vec2
import com.example.game.model.VisualEffect
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.EmeraldEcoDark
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.PlayerMeadowDeep
import com.example.ui.theme.PlayerMeadowLight
import com.example.ui.theme.PlayerMeadowMid
import com.example.ui.theme.PlayerRoadEdge
import com.example.ui.theme.PlayerRoadFill
import com.example.ui.theme.PyreEmberGlow
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.RivalMoorDeep
import com.example.ui.theme.RivalMoorLight
import com.example.ui.theme.RivalMoorMid
import com.example.ui.theme.RivalRoadEdge
import com.example.ui.theme.RivalRoadFill
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val StandardWaveAmber = Color(0xFFF59E0B)
private val StandardWaveTrim = Color(0xFFD97706)
private val RefundParchmentGold = Color(0xFFFDE68A)
private val ModelInk = Color(0xEE0B0F1A)

private data class CobblePiece(
    val alongOffset: Float,
    val crossOffset: Float,
    val lengthScale: Float,
    val widthScale: Float,
    val shadeDelta: Float
)

private data class CobbleStation(
    val pos: Vec2,
    val dir: Vec2,
    val pieces: List<CobblePiece>
)

private data class RoadChevronSample(
    val pos: Vec2,
    val dir: Vec2
)

private data class TerrainLandmark(
    val pos: Vec2,
    val scale: Float,
    val rotationSeed: Float,
    val variant: Int
)

private data class GroundScatterProp(
    val pos: Vec2,
    val scale: Float,
    val seed: Float,
    val kind: Int
)

private data class ArenaStaticDecor(
    val cobbleStations: List<CobbleStation>,
    val roadChevrons: List<RoadChevronSample>,
    val landmarks: List<TerrainLandmark>,
    val scatterProps: List<GroundScatterProp>
)

private val SwitchbackMainBrookPoints = listOf(
    Vec2(-0.02f, 0.07f),
    Vec2(0.18f, 0.06f),
    Vec2(0.36f, 0.08f),
    Vec2(0.45f, 0.14f),
    Vec2(0.47f, 0.20f),
    Vec2(0.465f, 0.35f),
    Vec2(0.495f, 0.50f),
    Vec2(0.515f, 0.65f),
    Vec2(0.54f, 0.80f),
    Vec2(0.61f, 0.91f),
    Vec2(0.80f, 0.94f),
    Vec2(1.02f, 0.93f)
)

private val SwitchbackSouthWestBrookPoints = listOf(
    Vec2(-0.02f, 0.89f),
    Vec2(0.18f, 0.94f),
    Vec2(0.42f, 0.94f),
    Vec2(0.61f, 0.91f)
)

private val SwitchbackNorthEastBrookPoints = listOf(
    Vec2(0.84f, -0.02f),
    Vec2(0.94f, 0.09f),
    Vec2(1.02f, 0.22f)
)

private val SwitchbackBridgeCenters = listOf(
    Vec2(0.47f, 0.20f),
    Vec2(0.495f, 0.50f),
    Vec2(0.54f, 0.80f)
)

private val CitadelBrazierPositions = listOf(
    Vec2(0.33f, 0.13f),
    Vec2(0.65f, 0.13f),
    Vec2(0.36f, 0.32f),
    Vec2(0.62f, 0.32f)
)

private fun buildArenaStaticDecor(map: BattleMap): ArenaStaticDecor {
    var rngState = 0x5EED4A91L xor (map.ordinal.toLong() * 0x1F3D5B79L)
    fun nextFloat(): Float {
        rngState = (rngState * 1664525L + 1013904223L) and 0x7FFFFFFFL
        return (rngState and 0xFFFFFL).toFloat() / 0x100000.toFloat()
    }

    // 1. Sample cobblestone stations scaled cleanly to the selected map's path length
    val baseLen = ArenaMapLayout.totalPathLength(BattleMap.KINGSROAD_CROSSING)
    val stationCount = ((ArenaMapLayout.totalPathLength(map) / baseLen) * 42f).toInt().coerceIn(34, 56)
    val cobbleStations = ArrayList<CobbleStation>(stationCount)
    for (i in 0 until stationCount) {
        val progress = 0.025f + (i.toFloat() / (stationCount - 1).toFloat()) * 0.95f
        val pos = ArenaMapLayout.samplePosition(progress, map)
        val dir = ArenaMapLayout.sampleDirection(progress, map)
        val pieces = if (i % 2 == 0) {
            listOf(
                CobblePiece(
                    alongOffset = (nextFloat() - 0.5f) * 0.08f,
                    crossOffset = -0.24f + (nextFloat() - 0.5f) * 0.06f,
                    lengthScale = 0.25f + nextFloat() * 0.08f,
                    widthScale = 0.23f + nextFloat() * 0.06f,
                    shadeDelta = (nextFloat() - 0.5f) * 2f
                ),
                CobblePiece(
                    alongOffset = (nextFloat() - 0.5f) * 0.08f,
                    crossOffset = 0.24f + (nextFloat() - 0.5f) * 0.06f,
                    lengthScale = 0.25f + nextFloat() * 0.08f,
                    widthScale = 0.23f + nextFloat() * 0.06f,
                    shadeDelta = (nextFloat() - 0.5f) * 2f
                )
            )
        } else {
            listOf(
                CobblePiece(
                    alongOffset = (nextFloat() - 0.5f) * 0.06f,
                    crossOffset = (nextFloat() - 0.5f) * 0.05f,
                    lengthScale = 0.28f + nextFloat() * 0.06f,
                    widthScale = 0.28f + nextFloat() * 0.06f,
                    shadeDelta = 0.35f + nextFloat() * 0.5f
                ),
                CobblePiece(
                    alongOffset = (nextFloat() - 0.5f) * 0.08f,
                    crossOffset = -0.35f + (nextFloat() - 0.5f) * 0.04f,
                    lengthScale = 0.20f + nextFloat() * 0.06f,
                    widthScale = 0.15f + nextFloat() * 0.04f,
                    shadeDelta = -0.5f + nextFloat() * 0.6f
                ),
                CobblePiece(
                    alongOffset = (nextFloat() - 0.5f) * 0.08f,
                    crossOffset = 0.35f + (nextFloat() - 0.5f) * 0.04f,
                    lengthScale = 0.20f + nextFloat() * 0.06f,
                    widthScale = 0.15f + nextFloat() * 0.04f,
                    shadeDelta = -0.5f + nextFloat() * 0.6f
                )
            )
        }
        cobbleStations.add(CobbleStation(pos = pos, dir = dir, pieces = pieces))
    }

    // 2. Subtle directional travel chevrons centered on straight stretches of the selected map
    val chevronProgresses = when (map) {
        BattleMap.KINGSROAD_CROSSING -> listOf(0.08f, 0.22f, 0.33f, 0.50f, 0.67f, 0.78f, 0.89f)
        BattleMap.TWIN_SWITCHBACK -> listOf(0.08f, 0.22f, 0.37f, 0.50f, 0.64f, 0.79f, 0.91f)
        BattleMap.CITADEL_GAUNTLET -> listOf(0.07f, 0.24f, 0.42f, 0.58f, 0.76f, 0.92f)
    }
    val roadChevrons = chevronProgresses.map { prog ->
        RoadChevronSample(
            pos = ArenaMapLayout.samplePosition(prog, map),
            dir = ArenaMapLayout.sampleDirection(prog, map)
        )
    }

    // 3. Curated perimeter landmarks tailored per map layout
    val landmarks = when (map) {
        BattleMap.KINGSROAD_CROSSING -> listOf(
            TerrainLandmark(Vec2(0.055f, 0.70f), scale = 1.04f, rotationSeed = 0.2f, variant = 0),
            TerrainLandmark(Vec2(0.095f, 0.84f), scale = 1.15f, rotationSeed = 1.1f, variant = 1),
            TerrainLandmark(Vec2(0.042f, 0.90f), scale = 0.82f, rotationSeed = 2.4f, variant = 2),
            TerrainLandmark(Vec2(0.055f, 0.51f), scale = 0.88f, rotationSeed = 0.8f, variant = 1),
            TerrainLandmark(Vec2(0.16f, 0.085f), scale = 0.96f, rotationSeed = 1.7f, variant = 0),
            TerrainLandmark(Vec2(0.24f, 0.075f), scale = 0.78f, rotationSeed = 2.9f, variant = 2),
            TerrainLandmark(Vec2(0.385f, 0.085f), scale = 0.86f, rotationSeed = 0.5f, variant = 1),
            TerrainLandmark(Vec2(0.585f, 0.085f), scale = 0.90f, rotationSeed = 2.1f, variant = 0),
            TerrainLandmark(Vec2(0.945f, 0.55f), scale = 1.00f, rotationSeed = 1.4f, variant = 1),
            TerrainLandmark(Vec2(0.935f, 0.77f), scale = 1.12f, rotationSeed = 0.3f, variant = 0),
            TerrainLandmark(Vec2(0.895f, 0.90f), scale = 0.86f, rotationSeed = 2.6f, variant = 2),
            TerrainLandmark(Vec2(0.295f, 0.91f), scale = 0.80f, rotationSeed = 1.9f, variant = 2),
            TerrainLandmark(Vec2(0.68f, 0.91f), scale = 0.84f, rotationSeed = 0.7f, variant = 1)
        )

        BattleMap.TWIN_SWITCHBACK -> listOf(
            TerrainLandmark(Vec2(0.58f, 0.08f), scale = 0.92f, rotationSeed = 0.4f, variant = 0),
            TerrainLandmark(Vec2(0.76f, 0.09f), scale = 1.04f, rotationSeed = 1.5f, variant = 1),
            TerrainLandmark(Vec2(0.89f, 0.17f), scale = 0.86f, rotationSeed = 2.3f, variant = 2),
            TerrainLandmark(Vec2(0.95f, 0.48f), scale = 0.96f, rotationSeed = 0.9f, variant = 1),
            TerrainLandmark(Vec2(0.055f, 0.50f), scale = 0.94f, rotationSeed = 1.8f, variant = 0),
            TerrainLandmark(Vec2(0.075f, 0.79f), scale = 0.88f, rotationSeed = 2.7f, variant = 2),
            TerrainLandmark(Vec2(0.25f, 0.095f), scale = 0.82f, rotationSeed = 1.1f, variant = 1),
            TerrainLandmark(Vec2(0.72f, 0.91f), scale = 0.84f, rotationSeed = 0.3f, variant = 0),
            TerrainLandmark(Vec2(0.92f, 0.92f), scale = 0.88f, rotationSeed = 2.0f, variant = 2)
        ).filter { lm -> isClearOfGameplay(lm.pos, map, emptyList(), emptyList(), allowNearEdge = true) }

        BattleMap.CITADEL_GAUNTLET -> listOf(
            TerrainLandmark(Vec2(0.09f, 0.14f), scale = 0.92f, rotationSeed = 0.2f, variant = 0),
            TerrainLandmark(Vec2(0.20f, 0.13f), scale = 0.82f, rotationSeed = 1.2f, variant = 1),
            TerrainLandmark(Vec2(0.79f, 0.13f), scale = 0.82f, rotationSeed = 2.1f, variant = 1),
            TerrainLandmark(Vec2(0.90f, 0.14f), scale = 0.92f, rotationSeed = 0.7f, variant = 0),
            TerrainLandmark(Vec2(0.09f, 0.85f), scale = 0.88f, rotationSeed = 1.6f, variant = 0),
            TerrainLandmark(Vec2(0.32f, 0.85f), scale = 0.86f, rotationSeed = 2.5f, variant = 2),
            TerrainLandmark(Vec2(0.49f, 0.85f), scale = 0.96f, rotationSeed = 0.4f, variant = 0),
            TerrainLandmark(Vec2(0.66f, 0.85f), scale = 0.86f, rotationSeed = 1.9f, variant = 2),
            TerrainLandmark(Vec2(0.90f, 0.85f), scale = 0.88f, rotationSeed = 2.8f, variant = 1)
        ).filter { lm -> isClearOfGameplay(lm.pos, map, emptyList(), emptyList(), allowNearEdge = true) }
    }

    // 4. Deterministically scattered ground props clear of gameplay paths, plots, gates, and water/braziers
    val targetScatterCount = if (map == BattleMap.CITADEL_GAUNTLET) 18 else 26
    val scatterProps = ArrayList<GroundScatterProp>(targetScatterCount + 2)
    var attempts = 0
    while (scatterProps.size < targetScatterCount && attempts < 260) {
        attempts++
        val candidate = Vec2(
            x = 0.06f + nextFloat() * 0.88f,
            y = 0.07f + nextFloat() * 0.86f
        )
        if (!isClearOfGameplay(candidate, map, landmarks, scatterProps)) continue
        val roll = nextFloat()
        val kind = when {
            roll < 0.36f -> 0 // mossy rock / obsidian crystal shard / carved paver
            roll < 0.72f -> 1 // wildflower cluster / glowing ember crack / inlaid stone rune
            else -> 2         // grass tuft / slate ash rubble / weathered stone crack
        }
        scatterProps.add(
            GroundScatterProp(
                pos = candidate,
                scale = 0.78f + nextFloat() * 0.45f,
                seed = nextFloat(),
                kind = kind
            )
        )
    }

    return ArenaStaticDecor(
        cobbleStations = cobbleStations,
        roadChevrons = roadChevrons,
        landmarks = landmarks,
        scatterProps = scatterProps
    )
}

private fun pointToSegmentDistance(p: Vec2, a: Vec2, b: Vec2): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq < 0.00001f) return p.distanceTo(a)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + dx * t
    val projY = a.y + dy * t
    return hypot(p.x - projX, p.y - projY)
}

private fun pointToPolylineDistance(p: Vec2, polyline: List<Vec2>): Float {
    var best = Float.MAX_VALUE
    for (i in 1 until polyline.size) {
        val d = pointToSegmentDistance(p, polyline[i - 1], polyline[i])
        if (d < best) best = d
    }
    return best
}

private fun isClearOfGameplay(
    p: Vec2,
    map: BattleMap,
    landmarks: List<TerrainLandmark>,
    existing: List<GroundScatterProp>,
    allowNearEdge: Boolean = false
): Boolean {
    if (p.distanceTo(ArenaMapLayout.spawnGate(map)) < 0.135f) return false
    if (p.distanceTo(ArenaMapLayout.castleGate(map)) < 0.145f) return false
    for (plot in ArenaMapLayout.buildPlots(map)) {
        if (p.distanceTo(plot) < 0.098f) return false
    }
    val pts = ArenaMapLayout.pathPoints(map)
    for (i in 1 until pts.size) {
        if (pointToSegmentDistance(p, pts[i - 1], pts[i]) < 0.088f) return false
    }
    when (map) {
        BattleMap.KINGSROAD_CROSSING -> Unit
        BattleMap.TWIN_SWITCHBACK -> {
            if (pointToPolylineDistance(p, SwitchbackMainBrookPoints) < 0.068f) return false
            if (pointToPolylineDistance(p, SwitchbackSouthWestBrookPoints) < 0.060f) return false
            if (pointToPolylineDistance(p, SwitchbackNorthEastBrookPoints) < 0.060f) return false
        }

        BattleMap.CITADEL_GAUNTLET -> {
            if (!allowNearEdge && (p.x < 0.08f || p.x > 0.92f || p.y < 0.09f || p.y > 0.91f)) {
                return false
            }
            for (brazier in CitadelBrazierPositions) {
                if (p.distanceTo(brazier) < 0.065f) return false
            }
        }
    }
    for (lm in landmarks) {
        if (p.distanceTo(lm.pos) < 0.062f) return false
    }
    for (prop in existing) {
        if (p.distanceTo(prop.pos) < 0.068f) return false
    }
    return true
}

/**
 * Custom Jetpack Compose Canvas rendering one kingdom's tabletop battlefield across all
 * selectable [BattleMap] layouts: painterly terrain with map-distinct biomes, cobblestone road
 * with oriented paving stones, carved runic spawn portal, multi-tower royal citadel keep,
 * beveled octagonal build plots, shaded 4-tier fantasy towers, animated directional troop models,
 * boss champions, live status auras, homing projectiles, and clamped combat/economy visual effects.
 */
@Composable
fun BattleArenaCanvas(
    kingdom: KingdomState,
    isInteractive: Boolean,
    selectedPlotIndex: Int?,
    previewTowerType: TowerType?,
    onPlotTapped: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    isAnimating: Boolean = true,
    map: BattleMap = BattleMap.KINGSROAD_CROSSING
) {
    val pulsePhase: Float
    val spinPhase: Float
    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "arena_pulse")
        val animatedPulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "plot_glow_phase"
        )
        val animatedSpin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arena_spin_phase"
        )
        pulsePhase = animatedPulse
        spinPhase = animatedSpin
    } else {
        pulsePhase = 0.5f
        spinPhase = 0f
    }

    val staticDecor = remember(map) { buildArenaStaticDecor(map) }

    val floatingTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val currentOnPlotTapped by rememberUpdatedState(onPlotTapped)
    val currentMap by rememberUpdatedState(map)

    val tapModifier = if (isInteractive) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                val hitRadiusPx = max(24.dp.toPx(), min(size.width, size.height).toFloat() * 0.085f)
                var nearestIdx: Int? = null
                var bestDistPx = hitRadiusPx
                val widthF = size.width.toFloat()
                val heightF = size.height.toFloat()
                ArenaMapLayout.buildPlots(currentMap).forEachIndexed { idx, plot ->
                    val plotX = plot.x * widthF
                    val plotY = plot.y * heightF
                    val distPx = hypot(offset.x - plotX, offset.y - plotY)
                    if (distPx <= bestDistPx) {
                        bestDistPx = distPx
                        nearestIdx = idx
                    }
                }
                currentOnPlotTapped(nearestIdx)
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(tapModifier)
    ) {
        val isPlayer = kingdom.side == Side.PLAYER
        val buildPlots = ArenaMapLayout.buildPlots(map)
        val unit = min(size.width, size.height)

        // Subtle damped micro-camera shake on castle breaches, heavy Bombard blasts, or Overcharge/Upgrade bursts
        val blastShake = kingdom.effects.maxOfOrNull { fx ->
            val t = fx.normalizedProgress
            when (fx.kind) {
                EffectKind.BOMBARD_BLAST -> if (t < 0.35f) (1f - t / 0.35f) * 0.42f else 0f
                EffectKind.OVERCHARGE_PULSE, EffectKind.WAR_CRY_BURST -> if (t < 0.30f) (1f - t / 0.30f) * 0.38f else 0f
                EffectKind.TOWER_UPGRADE -> if (t < 0.25f) (1f - t / 0.25f) * 0.28f else 0f
                else -> 0f
            }
        } ?: 0f
        val shakeIntensity = if (isAnimating) {
            max(kingdom.castleHitFlash * 0.95f, blastShake).coerceIn(0f, 1f)
        } else {
            0f
        }
        val shakeAmp = unit * 0.016f * shakeIntensity
        val shakePhase = spinPhase * 115f
        val shakeX = if (shakeAmp > 0.1f) sin(shakePhase) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0.1f) cos(shakePhase * 1.37f) * shakeAmp * 0.8f else 0f

        withTransform({
            if (shakeAmp > 0.1f) {
                translate(left = shakeX, top = shakeY)
            }
        }) {
            drawTerrainBackdrop(isPlayer, map, staticDecor, pulsePhase, spinPhase)
            drawCobblestoneRoad(isPlayer, map, staticDecor)
            drawSpawnGate(kingdom, isPlayer, map, pulsePhase, spinPhase, floatingTextPaint)
            drawCastleFortress(kingdom, isPlayer, map, pulsePhase, spinPhase)

            // Draw range preview ring under towers so towers remain crisp on top
            if (isInteractive && selectedPlotIndex != null && selectedPlotIndex in buildPlots.indices) {
                val plot = buildPlots[selectedPlotIndex]
                val existing = kingdom.towers[selectedPlotIndex]
                val range = existing?.type?.rangeAt(existing.level)
                    ?: previewTowerType?.rangeAt(1)
                val accentColor = existing?.type?.accentColor()
                    ?: previewTowerType?.accentColor()
                    ?: SovereignGold
                if (range != null) {
                    // Show next-tier expanded range silhouette when an upgrade is available
                    if (existing != null && existing.type.upgradeCostFrom(existing.level) != null) {
                        val nextRange = existing.type.rangeAt(existing.level + 1)
                        drawRangeIndicator(plot, nextRange, SovereignGoldBright, fillAlpha = 0.05f, strokeAlpha = 0.42f)
                    }
                    drawRangeIndicator(plot, range, accentColor)
                }
            }

            // Draw all 8 build plots and any constructed towers
            buildPlots.forEachIndexed { idx, plot ->
                val tower = kingdom.towers[idx]
                val isSelected = isInteractive && selectedPlotIndex == idx
                drawBuildPlotBase(plot, isPlayer, isInteractive, isSelected, tower == null, pulsePhase)
                if (tower != null) {
                    drawTower(plot, tower, isPlayer, kingdom.isOvercharged, pulsePhase, spinPhase)
                } else if (isSelected && previewTowerType != null) {
                    // Translucent ghost preview of Lv.1 tower on the selected open plot
                    val c = toPx(plot)
                    drawTowerBody(
                        center = c,
                        radius = unit * 0.058f,
                        type = previewTowerType,
                        level = 1,
                        isPlayer = isPlayer,
                        pixelAimAngle = -0.45f,
                        firePulse = 0f,
                        upgradeFlash = 0f,
                        pulsePhase = pulsePhase,
                        alpha = 0.55f,
                        drawTierPips = false,
                        pipUnit = unit,
                        orbitPhase = spinPhase
                    )
                }
            }

            // Draw active marching troops
            kingdom.troops.forEach { troop ->
                if (troop.progress >= -0.02f) {
                    drawTroop(troop, isPlayer, map, kingdom.isSummonsFrenzied, pulsePhase, spinPhase)
                }
            }

            // Draw flying projectiles
            kingdom.projectiles.forEach { proj ->
                drawProjectile(proj)
            }

            // Draw combat effects & floating text
            kingdom.effects.forEach { effect ->
                drawVisualEffect(effect, isPlayer, floatingTextPaint)
            }

            // Ambient drifting golden fireflies (Player meadow) / rising volcanic embers (Rival moor)
            drawAmbientAtmosphere(isPlayer, spinPhase, pulsePhase)
        }

        // Dramatic crimson danger pulse along arena edges whenever the castle takes damage
        if (kingdom.castleHitFlash > 0.04f) {
            drawRect(
                color = CrimsonBanner.copy(alpha = kingdom.castleHitFlash * 0.34f),
                style = Stroke(width = (unit * 0.045f).coerceAtLeast(6f))
            )
        }
    }
}

private fun DrawScope.drawAmbientAtmosphere(
    isPlayer: Boolean,
    spinPhase: Float,
    pulsePhase: Float
) {
    val unit = min(size.width, size.height)
    val t = spinPhase * (PI * 2.0).toFloat()
    val moteColor = if (isPlayer) Color(0xFFFEF08A) else PyreEmberGlow
    val glowColor = if (isPlayer) EmeraldEco else PyreFlame
    for (i in 0 until 8) {
        val seedX = ((i * 0.137f + 0.08f) % 0.88f) + 0.06f
        val seedY = ((i * 0.213f + 0.14f) % 0.78f) + 0.11f
        val driftX = sin(t * (0.65f + (i % 3) * 0.25f) + i * 1.4f) * size.width * 0.028f
        val driftY = if (isPlayer) {
            cos(t * (0.55f + (i % 2) * 0.3f) + i * 1.1f) * size.height * 0.025f
        } else {
            // Volcanic embers gently drift upward across Rival moor
            val rise = ((spinPhase * (0.5f + (i % 3) * 0.2f) + i * 0.17f) % 1f)
            (0.5f - rise) * size.height * 0.18f
        }
        val twinkle = (0.28f + 0.52f * (0.5f + 0.5f * sin(t * 2f + i * 2.1f + pulsePhase))).coerceIn(0.15f, 0.82f)
        val cx = (seedX * size.width + driftX).coerceIn(4f, (size.width - 4f).coerceAtLeast(4f))
        val cy = (seedY * size.height + driftY).coerceIn(4f, (size.height - 4f).coerceAtLeast(4f))
        val r = (unit * (0.008f + (i % 3) * 0.0025f)).coerceAtLeast(1.4f)
        drawCircle(color = glowColor.copy(alpha = twinkle * 0.35f), radius = r * 2.4f, center = Offset(cx, cy))
        drawCircle(color = moteColor.copy(alpha = twinkle), radius = r, center = Offset(cx, cy))
    }
}

/**
 * Standalone miniature preview rendering the exact evolved tower visuals for any [TowerType]
 * and tier [level] (1..4), shared across the Build/Inspect docks and Codex showcase.
 */
@Composable
fun TowerVisualPreview(
    type: TowerType,
    level: Int,
    modifier: Modifier = Modifier,
    isPlayer: Boolean = true,
    showTierPips: Boolean = false
) {
    Canvas(modifier = modifier) {
        val unit = min(size.width, size.height)
        val center = Offset(size.width * 0.5f, size.height * if (showTierPips) 0.45f else 0.50f)
        val radius = unit * when (level.coerceIn(1, TowerType.MAX_LEVEL)) {
            1 -> 0.31f
            2 -> 0.33f
            3 -> 0.35f
            else -> 0.36f
        }
        drawTowerBody(
            center = center,
            radius = radius,
            type = type,
            level = level.coerceIn(1, TowerType.MAX_LEVEL),
            isPlayer = isPlayer,
            pixelAimAngle = -0.55f,
            firePulse = 0f,
            upgradeFlash = 0f,
            pulsePhase = 0.5f,
            alpha = 1f,
            drawTierPips = showTierPips,
            pipUnit = unit * 0.85f
        )
    }
}

/**
 * Standalone miniature preview rendering the exact animated directional battlefield model
 * for any [TroopType], shared across the Summon Troops dock and Codex showcase.
 */
@Composable
fun TroopVisualPreview(
    type: TroopType,
    modifier: Modifier = Modifier,
    isNeutralWave: Boolean = false,
    isPlayerSummon: Boolean = true
) {
    Canvas(modifier = modifier) {
        val unit = min(size.width, size.height)
        val center = Offset(size.width * 0.50f, size.height * 0.52f)
        val factionColor = when {
            isNeutralWave -> StandardWaveAmber
            isPlayerSummon -> RoyalAzure
            else -> CrimsonBanner
        }
        val factionGlow = when {
            isNeutralWave -> SovereignGoldBright
            isPlayerSummon -> RoyalAzureGlow
            else -> CrimsonGlow
        }
        val radius = unit * when (type) {
            TroopType.GOBLIN_RAIDER -> 0.36f
            TroopType.IRON_FOOTMAN -> 0.36f
            TroopType.WOLF_RIDER -> 0.32f
            TroopType.RUNE_GOLEM -> 0.35f
            TroopType.SIEGE_RAM -> 0.32f
        }

        // Subtle tabletop pedestal glow & contact shadow so miniature pops cleanly on UI cards
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(factionGlow.copy(alpha = 0.24f), Color.Transparent),
                center = center,
                radius = radius * 1.48f
            ),
            radius = radius * 1.48f,
            center = center
        )
        drawOval(
            color = Color(0x5A050812),
            topLeft = Offset(center.x - radius * 0.95f, center.y + radius * 0.34f),
            size = Size(radius * 1.90f, radius * 0.68f)
        )

        drawTroopModel(
            center = center,
            radius = radius,
            type = type,
            facingDegrees = -12f,
            walkPhase = 0.55f,
            factionColor = factionColor,
            factionGlow = factionGlow,
            isNeutralWave = isNeutralWave,
            isSlowed = false,
            hitFlash = 0f
        )
    }
}

/**
 * Crisp miniature dark-tabletop tactical map preview rendering the selected [BattleMap]'s
 * path polyline, spawn/castle gate markers, subtle biome hint, and all 8 golden build-plot pips.
 */
@Composable
fun BattleMapThumbnail(
    map: BattleMap,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas
        val unit = min(w, h)
        val corner = CornerRadius(unit * 0.14f, unit * 0.14f)

        val padX = w * 0.08f
        val padY = h * 0.11f
        val innerW = (w - padX * 2f).coerceAtLeast(1f)
        val innerH = (h - padY * 2f).coerceAtLeast(1f)
        fun mapPt(v: Vec2): Offset = Offset(padX + v.x * innerW, padY + v.y * innerH)

        // 1. Dark tabletop tactical board surface tinted subtly by biome
        val bgColors = when (map) {
            BattleMap.KINGSROAD_CROSSING -> listOf(Color(0xFF152520), Color(0xFF0E1719))
            BattleMap.TWIN_SWITCHBACK -> listOf(Color(0xFF12232B), Color(0xFF0D151F))
            BattleMap.CITADEL_GAUNTLET -> listOf(Color(0xFF1D2434), Color(0xFF111622))
        }
        drawRoundRect(
            brush = Brush.verticalGradient(colors = bgColors),
            cornerRadius = corner
        )

        // 2. Subtle tactical parchment-slate gridlines
        val gridColor = Color(0x14CBD5E1)
        for (gx in 1..3) {
            val x = w * (gx / 4f)
            drawLine(gridColor, Offset(x, padY * 0.6f), Offset(x, h - padY * 0.6f), strokeWidth = 1f)
        }
        for (gy in 1..2) {
            val y = h * (gy / 3f)
            drawLine(gridColor, Offset(padX * 0.6f, y), Offset(w - padX * 0.6f, y), strokeWidth = 1f)
        }

        // 3. Miniature map-specific environmental silhouette
        when (map) {
            BattleMap.KINGSROAD_CROSSING -> {
                drawOval(
                    color = Color(0x164ADE80),
                    topLeft = Offset(w * 0.02f, h * 0.56f),
                    size = Size(w * 0.36f, h * 0.42f)
                )
                drawOval(
                    color = Color(0x164ADE80),
                    topLeft = Offset(w * 0.62f, h * 0.02f),
                    size = Size(w * 0.36f, h * 0.36f)
                )
            }

            BattleMap.TWIN_SWITCHBACK -> {
                val brookPath = Path().apply {
                    SwitchbackMainBrookPoints.forEachIndexed { idx, pt ->
                        val p = mapPt(Vec2(pt.x.coerceIn(0f, 1f), pt.y.coerceIn(0f, 1f)))
                        if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
                drawPath(
                    path = brookPath,
                    color = FrostCyan.copy(alpha = 0.28f),
                    style = Stroke(width = (unit * 0.065f).coerceAtLeast(2.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            BattleMap.CITADEL_GAUNTLET -> {
                val islandTopLeft = mapPt(Vec2(0.32f, 0.29f))
                val islandBotRight = mapPt(Vec2(0.66f, 0.68f))
                drawRoundRect(
                    color = Color(0x2294A3B8),
                    topLeft = islandTopLeft,
                    size = Size(islandBotRight.x - islandTopLeft.x, islandBotRight.y - islandTopLeft.y),
                    cornerRadius = CornerRadius(unit * 0.05f, unit * 0.05f)
                )
                drawRoundRect(
                    color = Color(0x40CBD5E1),
                    topLeft = islandTopLeft,
                    size = Size(islandBotRight.x - islandTopLeft.x, islandBotRight.y - islandTopLeft.y),
                    cornerRadius = CornerRadius(unit * 0.05f, unit * 0.05f),
                    style = Stroke(width = 1.2f)
                )
            }
        }

        // 4. Road polyline (outer dark bevel + warm road ribbon + crisp inner trace)
        val roadPath = Path().apply {
            ArenaMapLayout.pathPoints(map).forEachIndexed { idx, pt ->
                val p = mapPt(pt)
                if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        val roadStroke = (unit * 0.095f).coerceIn(3.5f, 8.5f)
        drawPath(
            path = roadPath,
            color = Color(0xAA060912),
            style = Stroke(width = roadStroke + 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = roadPath,
            color = if (isSelected) Color(0xFFD9C396) else PlayerRoadFill.copy(alpha = 0.80f),
            style = Stroke(width = roadStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = roadPath,
            color = Color(0x45FFFBEB),
            style = Stroke(width = (roadStroke * 0.34f).coerceAtLeast(1.1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // 5. All 8 golden build-plot pips
        val pipR = (unit * 0.044f).coerceIn(2.2f, 4.4f)
        ArenaMapLayout.buildPlots(map).forEach { plot ->
            val p = mapPt(plot)
            drawCircle(color = ModelInk, radius = pipR * 1.42f, center = p)
            drawCircle(
                color = if (isSelected) SovereignGoldBright else SovereignGold.copy(alpha = 0.88f),
                radius = pipR,
                center = p
            )
        }

        // 6. Spawn portal marker (crimson) & Citadel keep marker (azure-gold)
        val gateR = (unit * 0.062f).coerceIn(3.0f, 6.0f)
        val spawnPos = mapPt(ArenaMapLayout.spawnGate(map))
        drawCircle(color = CrimsonGlow.copy(alpha = 0.36f), radius = gateR * 1.65f, center = spawnPos)
        drawCircle(color = ModelInk, radius = gateR * 1.25f, center = spawnPos)
        drawCircle(color = CrimsonBanner, radius = gateR, center = spawnPos)
        drawCircle(color = CrimsonGlow, radius = gateR * 0.45f, center = spawnPos)

        val castlePos = mapPt(ArenaMapLayout.castleGate(map))
        drawCircle(color = RoyalAzureGlow.copy(alpha = 0.36f), radius = gateR * 1.65f, center = castlePos)
        drawCircle(color = ModelInk, radius = gateR * 1.25f, center = castlePos)
        drawCircle(color = RoyalAzure, radius = gateR, center = castlePos)
        drawCircle(
            color = SovereignGoldBright,
            radius = gateR,
            center = castlePos,
            style = Stroke(width = 1.4f)
        )

        // 7. Outer tactical map frame
        drawRoundRect(
            color = if (isSelected) SovereignGoldBright else Color(0xFF303C58),
            cornerRadius = corner,
            style = Stroke(width = if (isSelected) 2.2f else 1.2f)
        )
    }
}

private fun DrawScope.toPx(v: Vec2): Offset = Offset(v.x * size.width, v.y * size.height)

private fun DrawScope.aspectCorrectAngle(normalizedAngle: Float): Float =
    atan2(sin(normalizedAngle) * size.height, cos(normalizedAngle) * size.width)

private fun DrawScope.drawTerrainBackdrop(
    isPlayer: Boolean,
    map: BattleMap,
    decor: ArenaStaticDecor,
    pulsePhase: Float,
    spinPhase: Float
) {
    val unit = min(size.width, size.height)

    when (map) {
        BattleMap.KINGSROAD_CROSSING -> {
            drawKingsroadTerrainBase(isPlayer, unit)
            drawGroundScatterProps(isPlayer, decor, unit, pulsePhase, isCourtyard = false)
            decor.landmarks.forEach { landmark ->
                val c = toPx(landmark.pos)
                val r = unit * 0.038f * landmark.scale
                if (isPlayer) {
                    drawEvergreenPine(c, r, landmark.rotationSeed)
                } else {
                    drawVolcanicCrag(c, r, landmark.variant, pulsePhase)
                }
            }
        }

        BattleMap.TWIN_SWITCHBACK -> {
            drawSwitchbackCanyonBase(isPlayer, unit)
            drawSwitchbackWaterways(isPlayer, unit, pulsePhase, spinPhase)
            drawGroundScatterProps(isPlayer, decor, unit, pulsePhase, isCourtyard = false)
            decor.landmarks.forEach { landmark ->
                val c = toPx(landmark.pos)
                val r = unit * 0.036f * landmark.scale
                if (isPlayer) {
                    drawEvergreenPine(c, r, landmark.rotationSeed)
                } else {
                    drawVolcanicCrag(c, r, landmark.variant, pulsePhase)
                }
            }
        }

        BattleMap.CITADEL_GAUNTLET -> {
            drawCitadelCourtyardBase(isPlayer, unit)
            drawGroundScatterProps(isPlayer, decor, unit, pulsePhase, isCourtyard = true)
            decor.landmarks.forEach { landmark ->
                val c = toPx(landmark.pos)
                val r = unit * 0.030f * landmark.scale
                drawCitadelStoneObelisk(c, r, isPlayer, pulsePhase)
            }
            drawCitadelPerimeterBattlements(isPlayer, unit)
            CitadelBrazierPositions.forEachIndexed { idx, pos ->
                drawCourtyardBrazier(
                    center = toPx(pos),
                    unit = unit,
                    isPlayer = isPlayer,
                    pulsePhase = pulsePhase,
                    spinPhase = spinPhase,
                    phaseOffset = idx * 0.27f
                )
            }
        }
    }

    // Soft tabletop edge vignette framing the battlefield
    val edgeDepthV = size.height * 0.095f
    val edgeDepthH = size.width * 0.055f
    val vigDark = Color(0x52050811)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(vigDark, Color.Transparent),
            startY = 0f,
            endY = edgeDepthV
        ),
        topLeft = Offset.Zero,
        size = Size(size.width, edgeDepthV)
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, vigDark),
            startY = size.height - edgeDepthV,
            endY = size.height
        ),
        topLeft = Offset(0f, size.height - edgeDepthV),
        size = Size(size.width, edgeDepthV)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(vigDark, Color.Transparent),
            startX = 0f,
            endX = edgeDepthH
        ),
        topLeft = Offset.Zero,
        size = Size(edgeDepthH, size.height)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, vigDark),
            startX = size.width - edgeDepthH,
            endX = size.width
        ),
        topLeft = Offset(size.width - edgeDepthH, 0f),
        size = Size(edgeDepthH, size.height)
    )
}

private fun DrawScope.drawKingsroadTerrainBase(isPlayer: Boolean, unit: Float) {
    // 1. Rich layered base terrain gradient
    val baseBrush = if (isPlayer) {
        Brush.verticalGradient(
            colors = listOf(PlayerMeadowLight, PlayerMeadowMid, PlayerMeadowDeep)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(RivalMoorDeep, RivalMoorMid, RivalMoorLight)
        )
    }
    drawRect(brush = baseBrush)

    // Atmospheric directional sunlight (Player) vs. deep volcanic twilight wash (Rival)
    drawRect(
        brush = Brush.radialGradient(
            colors = if (isPlayer) {
                listOf(Color(0x28D9F99D), Color(0x0E86EFAC), Color.Transparent)
            } else {
                listOf(Color(0x22EF4444), Color(0x167E22CE), Color.Transparent)
            },
            center = if (isPlayer) Offset(size.width * 0.18f, size.height * 0.14f)
            else Offset(size.width * 0.84f, size.height * 0.86f),
            radius = max(size.width, size.height) * 0.78f
        )
    )

    // 2. Layered rolling hills + topographic elevation contour arcs
    val hillFillA = if (isPlayer) Color(0x1EA7F3D0) else Color(0x18C084FC)
    val hillFillB = if (isPlayer) Color(0x1814532D) else Color(0x26120B1C)
    val contourStroke = if (isPlayer) Color(0x1FE6F7EC) else Color(0x1FD8B4FE)

    // Lower-left elevated knoll
    val hill1TopLeft = Offset(-size.width * 0.12f, size.height * 0.54f)
    val hill1Size = Size(size.width * 0.46f, size.height * 0.66f)
    drawOval(color = hillFillA, topLeft = hill1TopLeft, size = hill1Size)
    for (ring in 0..2) {
        val inset = ring * unit * 0.055f
        val w = hill1Size.width - inset * 2f
        val h = hill1Size.height - inset * 2f
        if (w > 4f && h > 4f) {
            drawOval(
                color = contourStroke.copy(alpha = contourStroke.alpha * (1f - ring * 0.22f)),
                topLeft = Offset(hill1TopLeft.x + inset, hill1TopLeft.y + inset),
                size = Size(w, h),
                style = Stroke(width = 1.4f)
            )
        }
    }

    // Upper-right highland ridge
    val hill2TopLeft = Offset(size.width * 0.58f, -size.height * 0.24f)
    val hill2Size = Size(size.width * 0.52f, size.height * 0.62f)
    drawOval(color = hillFillA, topLeft = hill2TopLeft, size = hill2Size)
    for (ring in 0..2) {
        val inset = ring * unit * 0.055f
        val w = hill2Size.width - inset * 2f
        val h = hill2Size.height - inset * 2f
        if (w > 4f && h > 4f) {
            drawOval(
                color = contourStroke.copy(alpha = contourStroke.alpha * (1f - ring * 0.22f)),
                topLeft = Offset(hill2TopLeft.x + inset, hill2TopLeft.y + inset),
                size = Size(w, h),
                style = Stroke(width = 1.4f)
            )
        }
    }

    // Subtle central valley depression contour
    val valleyTopLeft = Offset(size.width * 0.34f, size.height * 0.28f)
    val valleySize = Size(size.width * 0.30f, size.height * 0.48f)
    drawOval(color = hillFillB, topLeft = valleyTopLeft, size = valleySize)
    drawOval(
        color = contourStroke.copy(alpha = 0.09f),
        topLeft = valleyTopLeft,
        size = valleySize,
        style = Stroke(width = 1.2f)
    )
}

private fun DrawScope.drawSwitchbackCanyonBase(isPlayer: Boolean, unit: Float) {
    // Rich alpine canyon highland (Player) vs. volcanic magma gorge (Rival)
    val baseBrush = if (isPlayer) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF336950), Color(0xFF234D3C), Color(0xFF17362A))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF3A243F), Color(0xFF2B1B33), Color(0xFF1C1124))
        )
    }
    drawRect(brush = baseBrush)

    // Atmospheric canyon wash (cool highland sunlight vs. glowing volcanic magma heat)
    drawRect(
        brush = Brush.radialGradient(
            colors = if (isPlayer) {
                listOf(Color(0x2867E8F9), Color(0x146EE7B7), Color.Transparent)
            } else {
                listOf(Color(0x2EFF6B2C), Color(0x18DC2626), Color.Transparent)
            },
            center = Offset(size.width * 0.50f, size.height * 0.50f),
            radius = max(size.width, size.height) * 0.72f
        )
    )

    // Stepped canyon ridge contours flanking the western & eastern mesas
    val mesaFill = if (isPlayer) Color(0x1D5EEAD4) else Color(0x1EF97316)
    val ridgeStroke = if (isPlayer) Color(0x22BAE6FD) else Color(0x24FDBA74)

    val westMesa = Offset(-size.width * 0.10f, size.height * 0.22f)
    val westSize = Size(size.width * 0.34f, size.height * 0.58f)
    drawOval(color = mesaFill, topLeft = westMesa, size = westSize)
    for (ring in 0..2) {
        val inset = ring * unit * 0.048f
        val w = westSize.width - inset * 2f
        val h = westSize.height - inset * 2f
        if (w > 4f && h > 4f) {
            drawOval(
                color = ridgeStroke.copy(alpha = ridgeStroke.alpha * (1f - ring * 0.24f)),
                topLeft = Offset(westMesa.x + inset, westMesa.y + inset),
                size = Size(w, h),
                style = Stroke(width = 1.4f)
            )
        }
    }

    val eastMesa = Offset(size.width * 0.74f, size.height * 0.16f)
    val eastSize = Size(size.width * 0.36f, size.height * 0.64f)
    drawOval(color = mesaFill, topLeft = eastMesa, size = eastSize)
    for (ring in 0..2) {
        val inset = ring * unit * 0.048f
        val w = eastSize.width - inset * 2f
        val h = eastSize.height - inset * 2f
        if (w > 4f && h > 4f) {
            drawOval(
                color = ridgeStroke.copy(alpha = ridgeStroke.alpha * (1f - ring * 0.24f)),
                topLeft = Offset(eastMesa.x + inset, eastMesa.y + inset),
                size = Size(w, h),
                style = Stroke(width = 1.4f)
            )
        }
    }
}

private fun DrawScope.drawSwitchbackWaterways(
    isPlayer: Boolean,
    unit: Float,
    pulsePhase: Float,
    spinPhase: Float
) {
    fun buildSmoothPath(points: List<Vec2>): Path = Path().apply {
        if (points.isEmpty()) return@apply
        val first = toPx(points.first())
        moveTo(first.x, first.y)
        if (points.size == 2) {
            val end = toPx(points[1])
            lineTo(end.x, end.y)
            return@apply
        }
        for (i in 1 until points.size - 1) {
            val cur = toPx(points[i])
            val next = toPx(points[i + 1])
            val mid = Offset((cur.x + next.x) * 0.5f, (cur.y + next.y) * 0.5f)
            quadraticTo(cur.x, cur.y, mid.x, mid.y)
        }
        val last = toPx(points.last())
        lineTo(last.x, last.y)
    }

    val mainBrook = buildSmoothPath(SwitchbackMainBrookPoints)
    val swBrook = buildSmoothPath(SwitchbackSouthWestBrookPoints)
    val neBrook = buildSmoothPath(SwitchbackNorthEastBrookPoints)

    val bankShadowColor = if (isPlayer) Color(0x52081924) else Color(0x6612060A)
    val bankRimColor = if (isPlayer) Color(0xFF4C686B) else Color(0xFF3A1D24)
    val deepChannelColor = if (isPlayer) Color(0xFF0C4A6E) else Color(0xFF7F1D1D)
    val midCurrentColor = if (isPlayer) Color(0xFF0284C7) else PyreFlame
    val innerGlowColor = if (isPlayer) {
        FrostCyan.copy(alpha = 0.68f + 0.22f * pulsePhase)
    } else {
        PyreEmberGlow.copy(alpha = 0.72f + 0.24f * pulsePhase)
    }
    val highlightDashColor = if (isPlayer) {
        Color(0xFFE0F2FE).copy(alpha = 0.52f + 0.20f * pulsePhase)
    } else {
        Color(0xFFFEF08A).copy(alpha = 0.64f + 0.24f * pulsePhase)
    }

    val flowDashLen = (unit * 0.055f).coerceAtLeast(10f)
    val flowGapLen = (unit * 0.065f).coerceAtLeast(12f)
    val flowPhase = -spinPhase * (flowDashLen + flowGapLen) * 2f

    fun strokeWaterway(path: Path, widthScale: Float) {
        val baseW = unit * 0.056f * widthScale
        // 1. Soft recessed canyon chasm shadow
        drawPath(
            path = path,
            color = bankShadowColor,
            style = Stroke(width = baseW * 1.62f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 2. Pebbled shoreline / scorched volcanic bank rim
        drawPath(
            path = path,
            color = bankRimColor,
            style = Stroke(width = baseW * 1.32f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 3. Deep azure channel / molten magma trench
        drawPath(
            path = path,
            color = deepChannelColor,
            style = Stroke(width = baseW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 4. Mid vibrant azure stream / fiery magma body
        drawPath(
            path = path,
            color = midCurrentColor,
            style = Stroke(width = baseW * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 5. Glowing center current / molten vein
        drawPath(
            path = path,
            color = innerGlowColor,
            style = Stroke(width = baseW * 0.34f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 6. Animated downstream current ripples / flowing lava sparks
        drawPath(
            path = path,
            color = highlightDashColor,
            style = Stroke(
                width = (baseW * 0.16f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(flowDashLen, flowGapLen), flowPhase)
            )
        )
    }

    strokeWaterway(swBrook, widthScale = 0.78f)
    strokeWaterway(neBrook, widthScale = 0.72f)
    strokeWaterway(mainBrook, widthScale = 1.0f)
}

private fun DrawScope.drawCitadelCourtyardBase(isPlayer: Boolean, unit: Float) {
    // 1. Grand fortified stone courtyard base gradient
    val baseBrush = if (isPlayer) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF3E4C61), Color(0xFF2D394C), Color(0xFF212B3B))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF382A47), Color(0xFF281E35), Color(0xFF1B1325))
        )
    }
    drawRect(brush = baseBrush)

    // Subtle sunlit courtyard bloom (Player) vs. dark twilight torch wash (Rival)
    drawRect(
        brush = Brush.radialGradient(
            colors = if (isPlayer) {
                listOf(Color(0x22E2E8F0), Color(0x1094A3B8), Color.Transparent)
            } else {
                listOf(Color(0x20A855F7), Color(0x14EF4444), Color.Transparent)
            },
            center = Offset(size.width * 0.49f, size.height * 0.44f),
            radius = max(size.width, size.height) * 0.68f
        )
    )

    // 2. Staggered stone courtyard ashlar flagstone masonry grid
    val rows = 10
    val cols = 14
    val tileH = size.height / rows.toFloat()
    val tileW = size.width / cols.toFloat()
    val mortarColor = if (isPlayer) Color(0x420F172A) else Color(0x5209060E)
    val bevelColor = if (isPlayer) Color(0x18F8FAFC) else Color(0x14E9D5FF)
    val shadeLight = if (isPlayer) Color(0x14CBD5E1) else Color(0x127C6899)
    val shadeDark = if (isPlayer) Color(0x1A0F172A) else Color(0x2009060E)

    for (r in 0 until rows) {
        val y = r * tileH
        val offsetX = if (r % 2 == 0) 0f else tileW * 0.5f
        // Subtle weathered stone tone variations per flagstone block
        for (c in -1..cols) {
            val hash = ((r * 31 + c * 17) and 0x7)
            if (hash == 1 || hash == 4 || hash == 6) {
                val tx = c * tileW + offsetX
                val tint = if (hash == 1) shadeLight else shadeDark
                drawRect(
                    color = tint,
                    topLeft = Offset(tx + 1f, y + 1f),
                    size = Size(tileW - 2f, tileH - 2f)
                )
            }
            val vx = c * tileW + offsetX
            if (vx > 0f && vx < size.width) {
                drawLine(mortarColor, Offset(vx, y), Offset(vx, y + tileH), strokeWidth = 1.2f)
                drawLine(bevelColor, Offset(vx + 1.2f, y + 1.5f), Offset(vx + 1.2f, y + tileH - 1.5f), strokeWidth = 0.9f)
            }
        }
        if (r > 0) {
            drawLine(mortarColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.3f)
            drawLine(bevelColor, Offset(0f, y + 1.3f), Offset(size.width, y + 1.3f), strokeWidth = 0.9f)
        }
    }

    // 3. Elevated fortified Central Citadel Island dais framing the inner choke bastion (Plots 0, 1, 2)
    val daisLeft = size.width * 0.315f
    val daisTop = size.height * 0.285f
    val daisW = size.width * 0.35f
    val daisH = size.height * 0.39f
    val daisCorner = CornerRadius(unit * 0.036f, unit * 0.036f)
    val daisShadow = Color(0x4E060912)
    val daisFill = if (isPlayer) Color(0xFF3B4A60) else Color(0xFF332642)
    val daisTrim = if (isPlayer) Color(0xFF64748B) else Color(0xFF56426E)
    val inlayColor = if (isPlayer) SovereignGold.copy(alpha = 0.34f) else CrimsonGlow.copy(alpha = 0.30f)

    drawRoundRect(
        color = daisShadow,
        topLeft = Offset(daisLeft + 2.5f, daisTop + 4f),
        size = Size(daisW, daisH),
        cornerRadius = daisCorner
    )
    drawRoundRect(
        color = daisFill,
        topLeft = Offset(daisLeft, daisTop),
        size = Size(daisW, daisH),
        cornerRadius = daisCorner
    )
    drawRoundRect(
        color = daisTrim,
        topLeft = Offset(daisLeft, daisTop),
        size = Size(daisW, daisH),
        cornerRadius = daisCorner,
        style = Stroke(width = 2.6f)
    )
    val inset = unit * 0.020f
    drawRoundRect(
        color = inlayColor,
        topLeft = Offset(daisLeft + inset, daisTop + inset),
        size = Size((daisW - inset * 2f).coerceAtLeast(2f), (daisH - inset * 2f).coerceAtLeast(2f)),
        cornerRadius = CornerRadius(unit * 0.024f, unit * 0.024f),
        style = Stroke(width = 1.5f)
    )

    // Subtle carved citadel rose medallion etched into the central courtyard stone
    val crestCenter = Offset(size.width * 0.49f, size.height * 0.475f)
    val crestR = unit * 0.095f
    drawCircle(
        color = inlayColor.copy(alpha = 0.24f),
        radius = crestR,
        center = crestCenter,
        style = Stroke(width = 1.6f)
    )
    drawStarPolygon(
        center = crestCenter,
        outerRadius = crestR * 0.84f,
        innerRadius = crestR * 0.38f,
        points = 8,
        rotationRad = 0f,
        color = inlayColor.copy(alpha = 0.18f),
        strokeWidth = 1.2f
    )
}

private fun DrawScope.drawCitadelPerimeterBattlements(isPlayer: Boolean, unit: Float) {
    val wallThick = (unit * 0.032f).coerceIn(6f, 14f)
    val wallBody = if (isPlayer) Color(0xFF4B5B73) else Color(0xFF3E3050)
    val wallLight = if (isPlayer) Color(0xFF7B8CA6) else Color(0xFF614D7A)
    val wallDark = if (isPlayer) Color(0xFF1E293B) else Color(0xFF1D1528)
    val trimAccent = if (isPlayer) SovereignGold.copy(alpha = 0.42f) else CrimsonBanner.copy(alpha = 0.38f)

    // Top and bottom stone rampart wall strips
    for (isTop in listOf(true, false)) {
        val y = if (isTop) 0f else size.height - wallThick
        val shadowY = if (isTop) wallThick else size.height - wallThick - 4f
        drawRect(Color(0x4A050811), Offset(0f, shadowY), Size(size.width, 4f))
        drawRect(wallBody, Offset(0f, y), Size(size.width, wallThick))
        drawLine(
            color = wallLight,
            start = Offset(0f, if (isTop) y + wallThick * 0.22f else y + 1.5f),
            end = Offset(size.width, if (isTop) y + wallThick * 0.22f else y + 1.5f),
            strokeWidth = 1.6f
        )
        drawLine(
            color = ModelInk,
            start = Offset(0f, if (isTop) wallThick else y),
            end = Offset(size.width, if (isTop) wallThick else y),
            strokeWidth = 1.8f
        )

        // Crenellated stone merlon teeth rhythmically spaced along the parapet
        val merlonCount = 12
        val step = size.width / merlonCount.toFloat()
        val merlonW = step * 0.46f
        val merlonH = wallThick * 0.56f
        for (i in 0 until merlonCount) {
            val mx = i * step + (step - merlonW) * 0.5f
            val my = if (isTop) wallThick - merlonH * 0.35f else y - merlonH * 0.65f
            drawRoundRect(
                color = wallDark,
                topLeft = Offset(mx + 1f, my + 1.5f),
                size = Size(merlonW, merlonH),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = wallLight,
                topLeft = Offset(mx, my),
                size = Size(merlonW, merlonH),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = ModelInk,
                topLeft = Offset(mx, my),
                size = Size(merlonW, merlonH),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(width = 1.3f)
            )
        }
    }

    // Left and right flanking wall segments (leaving clean embrasures at Spawn & Castle gates y ~ 0.60)
    val gateOpenTop = size.height * 0.46f
    val gateOpenBottom = size.height * 0.74f
    for (isLeft in listOf(true, false)) {
        val x = if (isLeft) 0f else size.width - wallThick
        val innerEdgeX = if (isLeft) wallThick else x
        // Upper flank wall
        drawRect(wallBody, Offset(x, wallThick), Size(wallThick, (gateOpenTop - wallThick).coerceAtLeast(0f)))
        drawLine(ModelInk, Offset(innerEdgeX, wallThick), Offset(innerEdgeX, gateOpenTop), strokeWidth = 1.8f)
        // Lower flank wall
        val lowerH = (size.height - wallThick - gateOpenBottom).coerceAtLeast(0f)
        drawRect(wallBody, Offset(x, gateOpenBottom), Size(wallThick, lowerH))
        drawLine(ModelInk, Offset(innerEdgeX, gateOpenBottom), Offset(innerEdgeX, size.height - wallThick), strokeWidth = 1.8f)
    }

    // Corner fortified stone bastion blocks with gilded/crimson crest pips
    val cornerSize = wallThick * 1.48f
    val corners = listOf(
        Offset(0f, 0f),
        Offset(size.width - cornerSize, 0f),
        Offset(0f, size.height - cornerSize),
        Offset(size.width - cornerSize, size.height - cornerSize)
    )
    corners.forEach { tl ->
        drawRect(wallLight, tl, Size(cornerSize, cornerSize))
        drawRect(ModelInk, tl, Size(cornerSize, cornerSize), style = Stroke(width = 1.8f))
        drawCircle(
            color = trimAccent,
            radius = cornerSize * 0.22f,
            center = Offset(tl.x + cornerSize * 0.5f, tl.y + cornerSize * 0.5f)
        )
    }
}

private fun DrawScope.drawCitadelStoneObelisk(
    center: Offset,
    r: Float,
    isPlayer: Boolean,
    pulsePhase: Float
) {
    val stoneLight = if (isPlayer) Color(0xFF94A3B8) else Color(0xFF5D4D73)
    val stoneMid = if (isPlayer) Color(0xFF64748B) else Color(0xFF423454)
    val stoneDark = if (isPlayer) Color(0xFF334155) else Color(0xFF241B30)
    val accent = if (isPlayer) RoyalAzureGlow else CrimsonGlow

    // Ground drop shadow
    drawRegularPolygon(
        center = center + Offset(r * 0.22f, r * 0.28f),
        radius = r * 1.04f,
        sides = 4,
        rotationRad = (PI / 4.0).toFloat(),
        color = Color(0x52060912)
    )
    // Stepped stone pedestal base
    drawRegularPolygon(center, r * 1.00f, 4, (PI / 4.0).toFloat(), stoneDark)
    drawRegularPolygon(center, r * 1.00f, 4, (PI / 4.0).toFloat(), ModelInk, strokeWidth = 1.6f)
    drawRegularPolygon(center - Offset(r * 0.04f, r * 0.04f), r * 0.68f, 4, (PI / 4.0).toFloat(), stoneMid)
    drawRegularPolygon(center - Offset(r * 0.06f, r * 0.06f), r * 0.44f, 4, (PI / 4.0).toFloat(), stoneLight)
    drawRegularPolygon(center - Offset(r * 0.04f, r * 0.04f), r * 0.68f, 4, (PI / 4.0).toFloat(), ModelInk, strokeWidth = 1.2f)
    // Glowing crest inlay pip
    drawCircle(
        color = accent.copy(alpha = 0.55f + 0.35f * pulsePhase),
        radius = r * 0.20f,
        center = center - Offset(r * 0.05f, r * 0.05f)
    )
}

private fun DrawScope.drawCourtyardBrazier(
    center: Offset,
    unit: Float,
    isPlayer: Boolean,
    pulsePhase: Float,
    spinPhase: Float,
    phaseOffset: Float
) {
    val r = unit * 0.030f
    val flicker = 0.78f + 0.22f * sin((pulsePhase + phaseOffset) * PI.toFloat() * 2f)
    val glowOuter = if (isPlayer) SovereignGoldBright else PyreFlame
    val glowMid = if (isPlayer) BombardEmber else CrimsonGlow

    // 1. Warm firelight halo spilling onto the surrounding courtyard flagstones
    val haloR = r * (3.1f + 0.45f * flicker)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowOuter.copy(alpha = 0.36f * flicker),
                glowMid.copy(alpha = 0.16f * flicker),
                Color.Transparent
            ),
            center = center,
            radius = haloR
        ),
        radius = haloR,
        center = center
    )

    // 2. Ground shadow & octagonal stone plinth
    drawCircle(color = Color(0x5A050811), radius = r * 1.18f, center = center + Offset(r * 0.18f, r * 0.24f))
    drawRegularPolygon(center, r * 1.12f, 8, (PI / 8.0).toFloat(), Color(0xFF475569))
    drawRegularPolygon(center, r * 1.12f, 8, (PI / 8.0).toFloat(), ModelInk, strokeWidth = 1.5f)

    // 3. Forged iron cauldron bowl with glowing ember bed
    drawCircle(color = Color(0xFF1E293B), radius = r * 0.84f, center = center)
    drawCircle(color = ModelInk, radius = r * 0.84f, center = center, style = Stroke(width = 1.4f))
    drawCircle(color = PyreFlame.copy(alpha = 0.90f), radius = r * 0.62f, center = center)

    // 4. Flickering animated multi-layer torch flame
    val sway = sin((spinPhase + phaseOffset) * PI.toFloat() * 2f) * r * 0.20f
    val flameH = r * (1.28f + 0.25f * flicker)
    val outerFlame = Path().apply {
        moveTo(center.x - r * 0.48f, center.y + r * 0.14f)
        quadraticTo(center.x - r * 0.56f, center.y - r * 0.45f, center.x + sway, center.y - flameH)
        quadraticTo(center.x + r * 0.56f, center.y - r * 0.45f, center.x + r * 0.48f, center.y + r * 0.14f)
        close()
    }
    val innerFlame = Path().apply {
        moveTo(center.x - r * 0.26f, center.y + r * 0.08f)
        quadraticTo(center.x - r * 0.28f, center.y - r * 0.30f, center.x + sway * 0.7f, center.y - flameH * 0.68f)
        quadraticTo(center.x + r * 0.28f, center.y - r * 0.30f, center.x + r * 0.26f, center.y + r * 0.08f)
        close()
    }
    drawPath(outerFlame, color = PyreFlame)
    drawPath(innerFlame, color = PyreEmberGlow)
    drawCircle(color = Color(0xFFFEF08A), radius = r * 0.22f * flicker, center = center - Offset(0f, r * 0.14f))

    // 5. Tiny rising ember spark
    val sparkCycle = (spinPhase * 1.5f + phaseOffset) % 1f
    val sparkPos = Offset(
        x = center.x + sin(sparkCycle * 6.28f + phaseOffset) * r * 0.42f,
        y = center.y - r * 0.45f - sparkCycle * r * 1.55f
    )
    drawCircle(
        color = PyreEmberGlow.copy(alpha = (1f - sparkCycle) * 0.90f),
        radius = (r * 0.16f * (1f - sparkCycle * 0.5f)).coerceAtLeast(1.0f),
        center = sparkPos
    )
}

private fun DrawScope.drawGroundScatterProps(
    isPlayer: Boolean,
    decor: ArenaStaticDecor,
    unit: Float,
    pulsePhase: Float,
    isCourtyard: Boolean
) {
    decor.scatterProps.forEach { prop ->
        val p = toPx(prop.pos)
        val s = unit * 0.022f * prop.scale
        if (isCourtyard) {
            // Subtle architectural courtyard stone details (carved paving tiles, weathered mortar cracks, gilded/obsidian studs)
            when (prop.kind) {
                0 -> {
                    val stoneTone = if (isPlayer) Color(0xFF64748B) else Color(0xFF47375C)
                    drawRoundRect(
                        color = stoneTone.copy(alpha = 0.55f),
                        topLeft = Offset(p.x - s * 0.75f, p.y - s * 0.48f),
                        size = Size(s * 1.50f, s * 0.96f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = ModelInk.copy(alpha = 0.40f),
                        topLeft = Offset(p.x - s * 0.75f, p.y - s * 0.48f),
                        size = Size(s * 1.50f, s * 0.96f),
                        cornerRadius = CornerRadius(2f, 2f),
                        style = Stroke(width = 1.0f)
                    )
                }

                1 -> {
                    val crack = Path().apply {
                        moveTo(p.x - s * 0.85f, p.y - s * 0.15f)
                        lineTo(p.x - s * 0.15f, p.y + s * 0.22f)
                        lineTo(p.x + s * 0.75f, p.y - s * 0.18f)
                    }
                    drawPath(
                        path = crack,
                        color = Color(0x660A0E17),
                        style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                else -> {
                    val accent = if (isPlayer) SovereignGold else CrimsonGlow
                    drawRegularPolygon(
                        center = p,
                        radius = s * 0.42f,
                        sides = 4,
                        rotationRad = 0f,
                        color = accent.copy(alpha = 0.25f + 0.14f * pulsePhase)
                    )
                }
            }
        } else if (isPlayer) {
            when (prop.kind) {
                0 -> {
                    // Mossy meadow stone with shadow, stone highlight, and moss cap
                    drawOval(
                        color = Color(0x400A1F12),
                        topLeft = Offset(p.x - s * 0.85f + 1.5f, p.y - s * 0.45f + 2f),
                        size = Size(s * 1.75f, s * 1.15f)
                    )
                    drawOval(
                        color = Color(0xFF64748B),
                        topLeft = Offset(p.x - s * 0.85f, p.y - s * 0.55f),
                        size = Size(s * 1.70f, s * 1.12f)
                    )
                    drawOval(
                        color = Color(0xFF94A3B8),
                        topLeft = Offset(p.x - s * 0.62f, p.y - s * 0.46f),
                        size = Size(s * 0.95f, s * 0.52f)
                    )
                    drawOval(
                        color = Color(0xFF34D399).copy(alpha = 0.72f),
                        topLeft = Offset(p.x - s * 0.72f, p.y - s * 0.52f),
                        size = Size(s * 0.78f, s * 0.46f)
                    )
                }

                1 -> {
                    // Wildflower cluster
                    drawCircle(color = Color(0xFF1F5135), radius = s * 0.82f, center = p)
                    val petalColor = when {
                        prop.seed < 0.34f -> Color(0xFFFDE047)
                        prop.seed < 0.68f -> Color(0xFFFEF3C7)
                        else -> Color(0xFF93C5FD)
                    }
                    val dotR = (s * 0.25f).coerceAtLeast(1.4f)
                    drawCircle(color = petalColor, radius = dotR, center = p + Offset(-s * 0.42f, -s * 0.20f))
                    drawCircle(color = petalColor, radius = dotR * 0.9f, center = p + Offset(s * 0.38f, -s * 0.28f))
                    drawCircle(color = Color(0xFFFDA4AF), radius = dotR * 0.85f, center = p + Offset(s * 0.06f, s * 0.34f))
                    drawCircle(color = Color(0xFFFEF08A), radius = dotR * 0.45f, center = p + Offset(-s * 0.42f, -s * 0.20f))
                }

                else -> {
                    // Painterly grass tuft blades
                    val bladeColor = Color(0xFF4F9D69).copy(alpha = 0.72f)
                    drawLine(bladeColor, p, p + Offset(-s * 0.55f, -s * 0.75f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(bladeColor, p, p + Offset(0f, -s * 0.92f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(bladeColor, p, p + Offset(s * 0.55f, -s * 0.70f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                }
            }
        } else {
            when (prop.kind) {
                0 -> {
                    // Jagged obsidian crystal shard cluster
                    val angle = (prop.seed - 0.5f) * 42f
                    withTransform({
                        translate(left = p.x, top = p.y)
                        rotate(degrees = angle, pivot = Offset.Zero)
                    }) {
                        val shard = Path().apply {
                            moveTo(0f, -s * 1.15f)
                            lineTo(s * 0.62f, s * 0.15f)
                            lineTo(s * 0.18f, s * 0.75f)
                            lineTo(-s * 0.58f, s * 0.30f)
                            close()
                        }
                        val facet = Path().apply {
                            moveTo(0f, -s * 1.15f)
                            lineTo(s * 0.62f, s * 0.15f)
                            lineTo(0f, s * 0.30f)
                            close()
                        }
                        drawPath(shard, color = Color(0xFF160E21))
                        drawPath(facet, color = Color(0xFF3B2454))
                        drawPath(
                            shard,
                            color = ArcaneViolet.copy(alpha = 0.42f + 0.18f * pulsePhase),
                            style = Stroke(width = 1.1f)
                        )
                    }
                }

                1 -> {
                    // Glowing volcanic ember fissure crack
                    val crackAngle = prop.seed * 180f
                    val emberGlowAlpha = 0.38f + 0.36f * pulsePhase
                    withTransform({
                        translate(left = p.x, top = p.y)
                        rotate(degrees = crackAngle, pivot = Offset.Zero)
                    }) {
                        val crack = Path().apply {
                            moveTo(-s * 1.25f, -s * 0.15f)
                            lineTo(-s * 0.35f, s * 0.25f)
                            lineTo(s * 0.40f, -s * 0.22f)
                            lineTo(s * 1.25f, s * 0.18f)
                        }
                        val branch = Path().apply {
                            moveTo(-s * 0.35f, s * 0.25f)
                            lineTo(s * 0.10f, s * 0.85f)
                        }
                        drawPath(crack, color = Color(0xAA0C0712), style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(branch, color = Color(0xAA0C0712), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                        drawPath(crack, color = BombardEmber.copy(alpha = emberGlowAlpha), style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(branch, color = CrimsonGlow.copy(alpha = emberGlowAlpha * 0.85f), style = Stroke(width = 1.3f, cap = StrokeCap.Round))
                    }
                }

                else -> {
                    // Volcanic slate rubble pebbles
                    drawOval(
                        color = Color(0xFF1B1326),
                        topLeft = Offset(p.x - s * 0.65f, p.y - s * 0.40f),
                        size = Size(s * 1.30f, s * 0.85f)
                    )
                    drawOval(
                        color = Color(0xFF392B4B),
                        topLeft = Offset(p.x - s * 0.45f, p.y - s * 0.32f),
                        size = Size(s * 0.72f, s * 0.42f)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawEvergreenPine(center: Offset, r: Float, rotSeed: Float) {
    // Angled ground shadow
    drawOval(
        color = Color(0x4E071B10),
        topLeft = Offset(center.x - r * 0.92f + r * 0.24f, center.y - r * 0.72f + r * 0.34f),
        size = Size(r * 1.95f, r * 1.58f)
    )
    // Short bark trunk anchored beneath foliage
    drawRoundRect(
        color = Color(0xFF4A2E1B),
        topLeft = Offset(center.x - r * 0.16f, center.y + r * 0.28f),
        size = Size(r * 0.32f, r * 0.56f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    // Tier 1 (bottom): Deep shadow evergreen canopy
    drawStarPolygon(
        center = center + Offset(0f, r * 0.10f),
        outerRadius = r * 1.06f,
        innerRadius = r * 0.62f,
        points = 7,
        rotationRad = rotSeed,
        color = Color(0xFF133622)
    )
    drawStarPolygon(
        center = center + Offset(0f, r * 0.10f),
        outerRadius = r * 1.06f,
        innerRadius = r * 0.62f,
        points = 7,
        rotationRad = rotSeed,
        color = Color(0xAA07160D),
        strokeWidth = 1.4f
    )
    // Tier 2 (mid): Rich forest pine boughs
    drawStarPolygon(
        center = center - Offset(r * 0.04f, r * 0.12f),
        outerRadius = r * 0.80f,
        innerRadius = r * 0.44f,
        points = 7,
        rotationRad = rotSeed + 0.45f,
        color = Color(0xFF1F5836)
    )
    // Tier 3 (crown): Sunlit spruce apex
    drawStarPolygon(
        center = center - Offset(r * 0.08f, r * 0.30f),
        outerRadius = r * 0.50f,
        innerRadius = r * 0.26f,
        points = 6,
        rotationRad = rotSeed + 0.9f,
        color = Color(0xFF348450)
    )
    drawCircle(
        color = Color(0xFF6EE7B7).copy(alpha = 0.48f),
        radius = r * 0.16f,
        center = center - Offset(r * 0.10f, r * 0.34f)
    )
}

private fun DrawScope.drawVolcanicCrag(center: Offset, r: Float, variant: Int, pulsePhase: Float) {
    // Ground shadow
    drawOval(
        color = Color(0x5C07040C),
        topLeft = Offset(center.x - r * 0.98f + r * 0.20f, center.y - r * 0.42f + r * 0.35f),
        size = Size(r * 2.05f, r * 1.12f)
    )

    // Main faceted volcanic crag spire
    val peakX = center.x + if (variant % 2 == 0) -r * 0.10f else r * 0.12f
    val peakY = center.y - r * 1.08f
    val baseLeft = Offset(center.x - r * 0.92f, center.y + r * 0.66f)
    val baseMid = Offset(center.x + r * 0.06f, center.y + r * 0.78f)
    val baseRight = Offset(center.x + r * 0.92f, center.y + r * 0.56f)

    val shadowFace = Path().apply {
        moveTo(peakX, peakY)
        lineTo(baseMid.x, baseMid.y)
        lineTo(baseLeft.x, baseLeft.y)
        lineTo(center.x - r * 0.62f, center.y - r * 0.18f)
        close()
    }
    val litFace = Path().apply {
        moveTo(peakX, peakY)
        lineTo(center.x + r * 0.58f, center.y - r * 0.12f)
        lineTo(baseRight.x, baseRight.y)
        lineTo(baseMid.x, baseMid.y)
        close()
    }
    drawPath(shadowFace, color = Color(0xFF171022))
    drawPath(litFace, color = Color(0xFF332347))
    drawPath(shadowFace, color = ModelInk, style = Stroke(width = 1.5f, join = StrokeJoin.Round))
    drawPath(litFace, color = ModelInk, style = Stroke(width = 1.5f, join = StrokeJoin.Round))

    // Glowing crimson lava vein along ridge seam
    drawLine(
        color = CrimsonBanner.copy(alpha = 0.58f + 0.34f * pulsePhase),
        start = Offset(peakX, peakY + r * 0.26f),
        end = Offset(baseMid.x - r * 0.08f, baseMid.y - r * 0.14f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = CrimsonGlow.copy(alpha = 0.42f + 0.32f * pulsePhase),
        start = Offset(peakX + r * 0.04f, peakY + r * 0.38f),
        end = Offset(center.x + r * 0.42f, center.y + r * 0.22f),
        strokeWidth = 1.1f,
        cap = StrokeCap.Round
    )

    // Secondary companion obsidian shard
    val sideOffset = if (variant % 2 == 0) r * 0.64f else -r * 0.64f
    val subPeak = Offset(center.x + sideOffset, center.y - r * 0.44f)
    val subCrag = Path().apply {
        moveTo(subPeak.x, subPeak.y)
        lineTo(subPeak.x + r * 0.42f, center.y + r * 0.64f)
        lineTo(subPeak.x - r * 0.38f, center.y + r * 0.68f)
        close()
    }
    drawPath(subCrag, color = Color(0xFF231733))
    drawPath(subCrag, color = ModelInk, style = Stroke(width = 1.3f, join = StrokeJoin.Round))
}

private fun DrawScope.drawCobblestoneRoad(
    isPlayer: Boolean,
    map: BattleMap,
    decor: ArenaStaticDecor
) {
    val roadPath = Path().apply {
        ArenaMapLayout.pathPoints(map).forEachIndexed { index, pt ->
            val p = toPx(pt)
            if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
    }
    val unit = min(size.width, size.height)
    val roadWidth = unit * 0.148f

    // 1. Soft recessed drop shadow under road verge
    withTransform({
        translate(left = 0f, top = unit * 0.012f)
    }) {
        drawPath(
            path = roadPath,
            color = Color(0x4A060912),
            style = Stroke(
                width = roadWidth + unit * 0.052f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }

    // 2. Outer earthen curb verge
    drawPath(
        path = roadPath,
        color = if (isPlayer) Color(0xFF473A25) else Color(0xFF281F31),
        style = Stroke(
            width = roadWidth + unit * 0.042f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 3. Beveled outer stone curbing
    drawPath(
        path = roadPath,
        color = if (isPlayer) PlayerRoadEdge else RivalRoadEdge,
        style = Stroke(
            width = roadWidth + unit * 0.020f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 4. Main stone mortar bed & raised pavement crown
    drawPath(
        path = roadPath,
        color = if (isPlayer) PlayerRoadFill else RivalRoadFill,
        style = Stroke(
            width = roadWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawPath(
        path = roadPath,
        color = if (isPlayer) Color(0x28FFF7E0) else Color(0x1EE9D5FF),
        style = Stroke(
            width = roadWidth * 0.78f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 5. Precomputed procedural cobblestone paving stones oriented smoothly along the road
    val cobbleLight = if (isPlayer) Color(0xFFDFCEAA) else Color(0xFFA696AE)
    val cobbleMid = if (isPlayer) Color(0xFFCBB68E) else Color(0xFF8C7C95)
    val cobbleDark = if (isPlayer) Color(0xFFA8936C) else Color(0xFF6B5C74)
    val mortarColor = if (isPlayer) Color(0x7058472D) else Color(0x782D2237)
    val highlightColor = if (isPlayer) Color(0x45FFFBEB) else Color(0x30F3E8FF)

    decor.cobbleStations.forEach { station ->
        val p = toPx(station.pos)
        val angleRad = atan2(station.dir.y * size.height, station.dir.x * size.width)
        val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()

        withTransform({
            translate(left = p.x, top = p.y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            station.pieces.forEach { piece ->
                val cx = piece.alongOffset * roadWidth
                val cy = piece.crossOffset * roadWidth
                val stoneLen = piece.lengthScale * roadWidth
                val stoneWid = piece.widthScale * roadWidth
                val corner = CornerRadius(min(stoneLen, stoneWid) * 0.34f, min(stoneLen, stoneWid) * 0.34f)
                val topLeft = Offset(cx - stoneLen * 0.5f, cy - stoneWid * 0.5f)
                val stoneColor = if (piece.shadeDelta >= 0f) {
                    lerp(cobbleMid, cobbleLight, piece.shadeDelta.coerceIn(0f, 1f))
                } else {
                    lerp(cobbleMid, cobbleDark, (-piece.shadeDelta).coerceIn(0f, 1f))
                }

                // Mortar shadow under stone
                drawRoundRect(
                    color = mortarColor,
                    topLeft = Offset(topLeft.x + 1.1f, topLeft.y + 1.3f),
                    size = Size(stoneLen, stoneWid),
                    cornerRadius = corner
                )
                // Main stone body
                drawRoundRect(
                    color = stoneColor,
                    topLeft = topLeft,
                    size = Size(stoneLen, stoneWid),
                    cornerRadius = corner
                )
                // Subtle top-left bevel sheen
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(topLeft.x + stoneLen * 0.10f, topLeft.y + stoneWid * 0.10f),
                    size = Size(stoneLen * 0.56f, stoneWid * 0.36f),
                    cornerRadius = corner
                )
            }
        }
    }

    // 5.5 Map-distinct bridge deck & choke parapet accents
    when (map) {
        BattleMap.KINGSROAD_CROSSING -> Unit
        BattleMap.TWIN_SWITCHBACK -> drawSwitchbackTimberBridges(isPlayer, unit, roadWidth)
        BattleMap.CITADEL_GAUNTLET -> drawCitadelBridgeChokeParapets(isPlayer, unit, roadWidth)
    }

    // 6. Subtle inlaid directional travel chevrons guiding eye along path
    val chevronShadow = Color(0x45120E14)
    val chevronColor = if (isPlayer) Color(0x5AFFFBEB) else Color(0x4CECE2F5)
    val chevLen = roadWidth * 0.24f
    val chevHalfW = roadWidth * 0.20f
    decor.roadChevrons.forEach { sample ->
        val p = toPx(sample.pos)
        val angleRad = atan2(sample.dir.y * size.height, sample.dir.x * size.width)
        val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()
        withTransform({
            translate(left = p.x, top = p.y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            val chevron = Path().apply {
                moveTo(-chevLen * 0.55f, -chevHalfW)
                lineTo(chevLen * 0.60f, 0f)
                lineTo(-chevLen * 0.55f, chevHalfW)
            }
            drawPath(
                path = chevron,
                color = chevronShadow,
                style = Stroke(width = 4.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = chevron,
                color = chevronColor,
                style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

private fun DrawScope.drawSwitchbackTimberBridges(
    isPlayer: Boolean,
    unit: Float,
    roadWidth: Float
) {
    val bridgeLen = unit * 0.135f
    val deckH = roadWidth * 1.12f
    val plankBase = if (isPlayer) Color(0xFF7C4A22) else Color(0xFF4F2E28)
    val plankLight = if (isPlayer) Color(0xFF9F6332) else Color(0xFF6B3E34)
    val plankDark = if (isPlayer) Color(0xFF4D2B12) else Color(0xFF321B18)
    val ironRail = if (isPlayer) Color(0xFF334155) else Color(0xFF27272A)
    val ironHi = if (isPlayer) Color(0xFF94A3B8) else Color(0xFF71717A)
    val studGold = if (isPlayer) SovereignGold else PyreEmberGlow

    SwitchbackBridgeCenters.forEach { bridgeCenter ->
        val c = toPx(bridgeCenter)
        val left = c.x - bridgeLen * 0.5f
        val top = c.y - deckH * 0.5f
        val corner = CornerRadius(4f, 4f)

        // Drop shadow over canyon brook / magma chasm
        drawRoundRect(
            color = Color(0x66050811),
            topLeft = Offset(left + 2f, top + 4f),
            size = Size(bridgeLen, deckH),
            cornerRadius = corner
        )
        // Warm timber bridge deck body
        drawRoundRect(
            color = plankBase,
            topLeft = Offset(left, top),
            size = Size(bridgeLen, deckH),
            cornerRadius = corner
        )

        // Transverse oak/ironwood planks
        val plankCount = 7
        val plankW = bridgeLen / plankCount.toFloat()
        for (i in 0 until plankCount) {
            val px = left + i * plankW
            val plankTint = if (i % 2 == 0) plankLight else plankBase
            drawRect(
                color = plankTint,
                topLeft = Offset(px + 1.2f, top + deckH * 0.10f),
                size = Size((plankW - 2.4f).coerceAtLeast(1f), deckH * 0.80f)
            )
            if (i > 0) {
                drawLine(
                    color = plankDark,
                    start = Offset(px, top + 2f),
                    end = Offset(px, top + deckH - 2f),
                    strokeWidth = 1.5f
                )
            }
        }

        // Crisp dark bridge perimeter outline
        drawRoundRect(
            color = ModelInk,
            topLeft = Offset(left, top),
            size = Size(bridgeLen, deckH),
            cornerRadius = corner,
            style = Stroke(width = 1.9f)
        )

        // Twin forged iron bridge side rails & corner anchor posts
        val railH = (deckH * 0.14f).coerceAtLeast(3.5f)
        for (railY in listOf(top - railH * 0.25f, top + deckH - railH * 0.75f)) {
            drawRoundRect(
                color = ironRail,
                topLeft = Offset(left - 2f, railY),
                size = Size(bridgeLen + 4f, railH),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
            drawLine(
                color = ironHi.copy(alpha = 0.72f),
                start = Offset(left, railY + railH * 0.32f),
                end = Offset(left + bridgeLen, railY + railH * 0.32f),
                strokeWidth = 1.2f
            )
            drawRoundRect(
                color = ModelInk,
                topLeft = Offset(left - 2f, railY),
                size = Size(bridgeLen + 4f, railH),
                cornerRadius = CornerRadius(2.5f, 2.5f),
                style = Stroke(width = 1.3f)
            )
            for (postX in listOf(left + 2f, c.x, left + bridgeLen - 2f)) {
                val postC = Offset(postX, railY + railH * 0.5f)
                drawCircle(color = ModelInk, radius = railH * 0.76f, center = postC)
                drawCircle(color = studGold, radius = railH * 0.44f, center = postC)
            }
        }
    }
}

private fun DrawScope.drawCitadelBridgeChokeParapets(
    isPlayer: Boolean,
    unit: Float,
    roadWidth: Float
) {
    // Reinforced fortified stone parapet walls along the elevated central upper bridge choke
    val startPx = toPx(Vec2(0.35f, 0.22f))
    val endPx = toPx(Vec2(0.63f, 0.22f))
    val span = (endPx.x - startPx.x).coerceAtLeast(10f)
    val parapetH = (unit * 0.022f).coerceIn(4.5f, 9f)
    val offsetY = roadWidth * 0.56f
    val stoneBody = if (isPlayer) Color(0xFF64748B) else Color(0xFF4B3B61)
    val stoneCap = if (isPlayer) Color(0xFFCBD5E1) else Color(0xFF786394)
    val trimPip = if (isPlayer) SovereignGold else CrimsonGlow

    for (sideSign in listOf(-1f, 1f)) {
        val ry = startPx.y + sideSign * offsetY - parapetH * 0.5f
        drawRoundRect(
            color = Color(0x52050811),
            topLeft = Offset(startPx.x, ry + 2.5f),
            size = Size(span, parapetH),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawRoundRect(
            color = stoneBody,
            topLeft = Offset(startPx.x, ry),
            size = Size(span, parapetH),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawLine(
            color = stoneCap.copy(alpha = 0.75f),
            start = Offset(startPx.x + 2f, ry + parapetH * 0.3f),
            end = Offset(endPx.x - 2f, ry + parapetH * 0.3f),
            strokeWidth = 1.2f
        )
        drawRoundRect(
            color = ModelInk,
            topLeft = Offset(startPx.x, ry),
            size = Size(span, parapetH),
            cornerRadius = CornerRadius(2.5f, 2.5f),
            style = Stroke(width = 1.4f)
        )
        // Carved stone piers along bridge parapet
        for (k in 0..3) {
            val px = startPx.x + span * (k / 3f)
            val pierC = Offset(px, ry + parapetH * 0.5f)
            drawCircle(color = ModelInk, radius = parapetH * 0.68f, center = pierC)
            drawCircle(color = stoneCap, radius = parapetH * 0.46f, center = pierC)
            drawCircle(color = trimPip, radius = parapetH * 0.22f, center = pierC)
        }
    }
}

private fun DrawScope.drawSpawnGate(
    kingdom: KingdomState,
    isPlayer: Boolean,
    map: BattleMap,
    pulsePhase: Float,
    spinPhase: Float,
    textPaint: Paint
) {
    val center = toPx(ArenaMapLayout.spawnGate(map))
    val unit = min(size.width, size.height)
    // Troops entering Player's lane are Rival's Crimson troops; troops entering Rival's lane are Player's Azure troops
    val portalColor = if (isPlayer) CrimsonBanner else RoyalAzure
    val glowColor = if (isPlayer) CrimsonGlow else RoyalAzureGlow

    val stoneBody = if (isPlayer) Color(0xFF475569) else Color(0xFF433857)
    val stoneLight = if (isPlayer) Color(0xFF7B8BA3) else Color(0xFF6B5C87)
    val stoneDark = if (isPlayer) Color(0xFF1E293B) else Color(0xFF211A2E)

    // 1. Dark threshold flagstones extending onto the road entry
    val slabW = unit * 0.13f
    val slabH = unit * 0.175f
    drawRoundRect(
        color = Color(0x55060912),
        topLeft = Offset(center.x - unit * 0.045f + 2f, center.y - slabH * 0.5f + 3f),
        size = Size(slabW, slabH),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = stoneDark,
        topLeft = Offset(center.x - unit * 0.045f, center.y - slabH * 0.5f),
        size = Size(slabW, slabH),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Threshold flagstone mortar lines
    for (row in -1..1) {
        val ly = center.y + row * slabH * 0.28f
        drawLine(
            color = Color(0x44CBD5E1),
            start = Offset(center.x - unit * 0.03f, ly),
            end = Offset(center.x + unit * 0.075f, ly),
            strokeWidth = 1.2f
        )
    }

    // 2. Swirling multi-ring runic energy vortex
    val vortexCenter = Offset(center.x + unit * 0.012f, center.y)
    val vortexR = unit * 0.068f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.42f + 0.18f * pulsePhase),
                portalColor.copy(alpha = 0.22f + 0.12f * pulsePhase),
                Color.Transparent
            ),
            center = vortexCenter,
            radius = vortexR * 1.65f
        ),
        radius = vortexR * 1.65f,
        center = vortexCenter
    )
    drawCircle(
        color = Color(0xFF0A0D18),
        radius = vortexR,
        center = vortexCenter
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.85f),
                glowColor.copy(alpha = 0.92f),
                portalColor.copy(alpha = 0.72f),
                Color(0xFF0E1322)
            ),
            center = vortexCenter,
            radius = vortexR * 0.96f
        ),
        radius = vortexR * 0.94f,
        center = vortexCenter
    )

    // Animated rotating spiral arcs inside the vortex
    val spinDeg = spinPhase * 360f
    val outerArcR = vortexR * 0.78f
    for (k in 0 until 3) {
        drawArc(
            color = glowColor.copy(alpha = 0.88f),
            startAngle = spinDeg + k * 120f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = Offset(vortexCenter.x - outerArcR, vortexCenter.y - outerArcR),
            size = Size(outerArcR * 2f, outerArcR * 2f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    }
    val innerArcR = vortexR * 0.46f
    for (k in 0 until 2) {
        drawArc(
            color = Color.White.copy(alpha = 0.85f),
            startAngle = -spinDeg * 1.5f + k * 180f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = Offset(vortexCenter.x - innerArcR, vortexCenter.y - innerArcR),
            size = Size(innerArcR * 2f, innerArcR * 2f),
            style = Stroke(width = 1.9f, cap = StrokeCap.Round)
        )
    }
    drawCircle(
        color = Color.White.copy(alpha = 0.85f + 0.15f * pulsePhase),
        radius = vortexR * (0.22f + 0.06f * pulsePhase),
        center = vortexCenter
    )

    // 3. Stone Portal Archway span connecting twin obelisk pillars
    val archR = unit * 0.084f
    drawArc(
        color = ModelInk,
        startAngle = 112f,
        sweepAngle = 136f,
        useCenter = false,
        topLeft = Offset(vortexCenter.x - archR, vortexCenter.y - archR),
        size = Size(archR * 2f, archR * 2f),
        style = Stroke(width = unit * 0.032f, cap = StrokeCap.Butt)
    )
    drawArc(
        color = stoneBody,
        startAngle = 115f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(vortexCenter.x - archR, vortexCenter.y - archR),
        size = Size(archR * 2f, archR * 2f),
        style = Stroke(width = unit * 0.022f, cap = StrokeCap.Butt)
    )
    // Keystone crown gem on the western arch apex
    val keystonePos = Offset(vortexCenter.x - archR, vortexCenter.y)
    drawRegularPolygon(keystonePos, unit * 0.022f, 4, 0f, stoneLight)
    drawRegularPolygon(keystonePos, unit * 0.022f, 4, 0f, ModelInk, strokeWidth = 1.4f)
    drawCircle(color = glowColor, radius = unit * 0.010f, center = keystonePos)

    // 4. Twin carved stone obelisk pillars flanking the road entry (top & bottom)
    val pillarW = unit * 0.048f
    val pillarH = unit * 0.056f
    val pillarSpanY = unit * 0.082f
    val pillarX = center.x + unit * 0.016f
    for (sideSign in listOf(-1f, 1f)) {
        val py = center.y + sideSign * pillarSpanY
        val pTopLeft = Offset(pillarX - pillarW * 0.5f, py - pillarH * 0.5f)
        // Drop shadow
        drawRoundRect(
            color = Color(0x5A060912),
            topLeft = Offset(pTopLeft.x + 2f, pTopLeft.y + 3f),
            size = Size(pillarW, pillarH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Carved stone obelisk base
        drawRoundRect(
            color = stoneBody,
            topLeft = pTopLeft,
            size = Size(pillarW, pillarH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Lit top-left bevel face
        drawRoundRect(
            color = stoneLight,
            topLeft = Offset(pTopLeft.x + 2f, pTopLeft.y + 2f),
            size = Size(pillarW * 0.52f, pillarH * 0.65f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        // Dark crisp ink outline
        drawRoundRect(
            color = ModelInk,
            topLeft = pTopLeft,
            size = Size(pillarW, pillarH),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 1.8f)
        )
        // Carved glowing faction rune etched into the obelisk face
        val runeAlpha = 0.65f + 0.35f * pulsePhase
        val runeH = pillarH * 0.30f
        val runeW = pillarW * 0.22f
        val runePath = Path().apply {
            moveTo(pillarX, py - runeH)
            lineTo(pillarX + runeW, py)
            lineTo(pillarX, py + runeH)
            lineTo(pillarX - runeW, py)
            close()
        }
        drawPath(runePath, color = portalColor.copy(alpha = runeAlpha))
        drawCircle(
            color = glowColor.copy(alpha = runeAlpha),
            radius = unit * 0.008f,
            center = Offset(pillarX, py)
        )
    }

    // 5. Compact pulsing "+N" spawn queue pip whenever troops are queued at the gate
    val queuedCount = kingdom.pendingSpawns.size
    if (queuedCount > 0) {
        val hasSummonedQueued = kingdom.queuedSummonedCount > 0
        val pipAccent = if (hasSummonedQueued) portalColor else StandardWaveAmber
        val pipTextColor = if (hasSummonedQueued) glowColor else SovereignGoldBright
        val label = "+$queuedCount"

        textPaint.textSize = (unit * 0.056f).coerceIn(18f, 28f)
        val fm = textPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent
        val textWidth = textPaint.measureText(label)
        val padH = max(6.dp.toPx(), unit * 0.024f)
        val padV = max(3.dp.toPx(), unit * 0.014f)
        val pillW = textWidth + padH * 2f
        val pillH = textHeight + padV * 2f

        val edgeMargin = max(4.dp.toPx(), unit * 0.018f)
        val rawCenterX = center.x + unit * 0.018f
        val rawCenterY = center.y + unit * 0.145f
        val halfW = pillW * 0.5f
        val halfH = pillH * 0.5f
        val cx = if (size.width > (halfW + edgeMargin) * 2f) {
            rawCenterX.coerceIn(halfW + edgeMargin, size.width - halfW - edgeMargin)
        } else {
            size.width * 0.5f
        }
        val cy = if (size.height > (halfH + edgeMargin) * 2f) {
            rawCenterY.coerceIn(halfH + edgeMargin, size.height - halfH - edgeMargin)
        } else {
            size.height * 0.5f
        }
        val corner = CornerRadius(pillH * 0.5f, pillH * 0.5f)

        // Pulsing halo behind pip
        val glowGrow = 2.5f + pulsePhase * 2.5f
        drawRoundRect(
            color = pipAccent.copy(alpha = 0.22f + 0.18f * pulsePhase),
            topLeft = Offset(cx - halfW - glowGrow, cy - halfH - glowGrow),
            size = Size(pillW + glowGrow * 2f, pillH + glowGrow * 2f),
            cornerRadius = CornerRadius(pillH * 0.5f + glowGrow, pillH * 0.5f + glowGrow)
        )
        // Dark crisp pill body
        drawRoundRect(
            color = Color(0xEB0B0F1A),
            topLeft = Offset(cx - halfW, cy - halfH),
            size = Size(pillW, pillH),
            cornerRadius = corner
        )
        // Pulsing colored border
        drawRoundRect(
            color = pipAccent.copy(alpha = 0.72f + 0.28f * pulsePhase),
            topLeft = Offset(cx - halfW, cy - halfH),
            size = Size(pillW, pillH),
            cornerRadius = corner,
            style = Stroke(width = 2.2f)
        )

        val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
        textPaint.color = pipTextColor.toArgb()
        drawContext.canvas.nativeCanvas.drawText(label, cx, baselineY, textPaint)
    }
}

private fun DrawScope.drawCastleFortress(
    kingdom: KingdomState,
    isPlayer: Boolean,
    map: BattleMap,
    pulsePhase: Float,
    spinPhase: Float
) {
    val rawCenter = toPx(ArenaMapLayout.castleGate(map))
    val unit = min(size.width, size.height)
    // Keep the full multi-tower silhouette comfortably inside edges and clear of Plot 7
    val castleW = unit * 0.168f
    val castleH = unit * 0.150f
    val maxRight = size.width - unit * 0.022f
    val center = Offset(
        x = min(rawCenter.x, maxRight - castleW * 0.60f),
        y = rawCenter.y
    )

    val bannerColor = if (isPlayer) RoyalAzure else CrimsonBanner
    val bannerGlow = if (isPlayer) RoyalAzureGlow else CrimsonGlow
    val turretRoofDark = if (isPlayer) Color(0xFF1D4ED8) else Color(0xFF991B1B)
    val turretRoofMid = if (isPlayer) RoyalAzure else CrimsonBanner
    val turretRoofLight = if (isPlayer) Color(0xFF93C5FD) else Color(0xFFFDA4AF)

    val stoneLight = if (isPlayer) Color(0xFFE5E1D6) else Color(0xFF6B627D)
    val stoneMid = if (isPlayer) Color(0xFFC8C3B5) else Color(0xFF4F4760)
    val stoneDark = if (isPlayer) Color(0xFF8E897C) else Color(0xFF332C40)

    val hpRatio = if (kingdom.maxCastleHp > 0) {
        (kingdom.castleHp.toFloat() / kingdom.maxCastleHp.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    // Hit / income feedback bursts
    if (kingdom.castleHitFlash > 0.02f) {
        drawCircle(
            color = CrimsonBanner.copy(alpha = kingdom.castleHitFlash * 0.55f),
            radius = unit * 0.175f,
            center = center
        )
    }
    if (kingdom.incomeFlash > 0.02f) {
        drawCircle(
            color = SovereignGold.copy(alpha = kingdom.incomeFlash * 0.44f),
            radius = unit * (0.145f + (1f - kingdom.incomeFlash) * 0.065f),
            center = center,
            style = Stroke(width = 3.2f)
        )
    }

    // 1. Foundation drop shadow beneath entire citadel
    drawOval(
        color = Color(0x5C050811),
        topLeft = Offset(center.x - castleW * 0.64f + 2f, center.y + castleH * 0.22f),
        size = Size(castleW * 1.32f, castleH * 0.52f)
    )

    // 2. Elevated central keep donjon rising behind curtain wall
    val keepW = castleW * 0.44f
    val keepH = castleH * 0.52f
    val keepTopY = center.y - castleH * 0.62f
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(stoneLight, stoneMid, stoneDark),
            startX = center.x - keepW * 0.5f,
            endX = center.x + keepW * 0.5f
        ),
        topLeft = Offset(center.x - keepW * 0.5f, keepTopY),
        size = Size(keepW, keepH),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = ModelInk,
        topLeft = Offset(center.x - keepW * 0.5f, keepTopY),
        size = Size(keepW, keepH),
        cornerRadius = CornerRadius(3f, 3f),
        style = Stroke(width = 1.8f)
    )
    // Central keep pointed spire roof
    val keepPeakY = keepTopY - castleH * 0.22f
    val keepRoof = Path().apply {
        moveTo(center.x, keepPeakY)
        lineTo(center.x + keepW * 0.62f, keepTopY + 2f)
        lineTo(center.x - keepW * 0.62f, keepTopY + 2f)
        close()
    }
    drawPath(keepRoof, color = turretRoofMid)
    val keepRoofShade = Path().apply {
        moveTo(center.x, keepPeakY)
        lineTo(center.x + keepW * 0.62f, keepTopY + 2f)
        lineTo(center.x, keepTopY + 2f)
        close()
    }
    drawPath(keepRoofShade, color = turretRoofDark)
    drawPath(keepRoof, color = ModelInk, style = Stroke(width = 1.6f, join = StrokeJoin.Round))

    // 3. Main wide stone curtain wall with mortar courses
    val wallLeft = center.x - castleW * 0.46f
    val wallTop = center.y - castleH * 0.36f
    val wallW = castleW * 0.92f
    val wallH = castleH * 0.84f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(stoneLight, stoneMid, stoneDark),
            startY = wallTop,
            endY = wallTop + wallH
        ),
        topLeft = Offset(wallLeft, wallTop),
        size = Size(wallW, wallH),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Subtle stone brick & mortar courses
    val mortarLineColor = stoneDark.copy(alpha = 0.52f)
    for (row in 1..3) {
        val ry = wallTop + wallH * (row / 4f)
        drawLine(
            color = mortarLineColor,
            start = Offset(wallLeft + 2f, ry),
            end = Offset(wallLeft + wallW - 2f, ry),
            strokeWidth = 1.1f
        )
        val stagger = if (row % 2 == 0) 0.14f else 0.04f
        for (col in 0..3) {
            val vx = wallLeft + wallW * (stagger + col * 0.24f)
            if (vx > wallLeft + 3f && vx < wallLeft + wallW - 3f) {
                drawLine(
                    color = mortarLineColor,
                    start = Offset(vx, ry - wallH * 0.25f),
                    end = Offset(vx, ry),
                    strokeWidth = 1.0f
                )
            }
        }
    }

    drawRoundRect(
        color = ModelInk,
        topLeft = Offset(wallLeft, wallTop),
        size = Size(wallW, wallH),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(width = 2.0f)
    )

    // 4. Beveled stone battlements / crenellations along curtain parapet
    val merlonCount = 4
    val merlonW = wallW * 0.165f
    val merlonH = castleH * 0.16f
    for (i in 0 until merlonCount) {
        val mx = wallLeft + wallW * 0.08f + i * (wallW * 0.225f)
        val my = wallTop - merlonH * 0.78f
        drawRect(
            color = stoneMid,
            topLeft = Offset(mx, my),
            size = Size(merlonW, merlonH)
        )
        // Lit top bevel cap
        drawRect(
            color = stoneLight,
            topLeft = Offset(mx + 1f, my + 1f),
            size = Size(merlonW - 2f, merlonH * 0.35f)
        )
        drawRect(
            color = ModelInk,
            topLeft = Offset(mx, my),
            size = Size(merlonW, merlonH),
            style = Stroke(width = 1.4f)
        )
    }

    // 5. Twin flanking round corner watchtowers with pointed tiled turrets
    val towerW = castleW * 0.32f
    val towerH = castleH * 0.96f
    val towerTopY = center.y - castleH * 0.48f
    for (sideSign in listOf(-1f, 1f)) {
        val tx = center.x + sideSign * castleW * 0.45f
        val tLeft = tx - towerW * 0.5f

        // Cylindrical stone watchtower shaft with 3D lighting gradient
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(stoneLight, stoneMid, stoneDark),
                startX = tLeft,
                endX = tLeft + towerW
            ),
            topLeft = Offset(tLeft, towerTopY),
            size = Size(towerW, towerH),
            cornerRadius = CornerRadius(towerW * 0.32f, towerW * 0.20f)
        )
        // Horizontal stone trim bands
        drawLine(
            color = stoneDark,
            start = Offset(tLeft + 1.5f, towerTopY + towerH * 0.34f),
            end = Offset(tLeft + towerW - 1.5f, towerTopY + towerH * 0.34f),
            strokeWidth = 1.6f
        )
        drawLine(
            color = stoneDark,
            start = Offset(tLeft + 1.5f, towerTopY + towerH * 0.68f),
            end = Offset(tLeft + towerW - 1.5f, towerTopY + towerH * 0.68f),
            strokeWidth = 1.6f
        )
        // Narrow dark arrow-slit embrasure
        drawRoundRect(
            color = Color(0xFF0E131F),
            topLeft = Offset(tx - towerW * 0.11f, towerTopY + towerH * 0.42f),
            size = Size(towerW * 0.22f, towerH * 0.20f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = ModelInk,
            topLeft = Offset(tLeft, towerTopY),
            size = Size(towerW, towerH),
            cornerRadius = CornerRadius(towerW * 0.32f, towerW * 0.20f),
            style = Stroke(width = 1.8f)
        )

        // Pointed conical tiled turret roof
        val roofBaseY = towerTopY + castleH * 0.05f
        val roofPeakY = towerTopY - castleH * 0.34f
        val roofHalfW = towerW * 0.68f
        val turretRoof = Path().apply {
            moveTo(tx, roofPeakY)
            lineTo(tx + roofHalfW, roofBaseY)
            lineTo(tx - roofHalfW, roofBaseY)
            close()
        }
        val turretDarkHalf = Path().apply {
            moveTo(tx, roofPeakY)
            lineTo(tx + roofHalfW, roofBaseY)
            lineTo(tx, roofBaseY)
            close()
        }
        drawPath(turretRoof, color = turretRoofMid)
        drawPath(turretDarkHalf, color = turretRoofDark)
        // Sunlit roof edge highlight & horizontal tile shingle bands
        drawLine(
            color = turretRoofLight.copy(alpha = 0.72f),
            start = Offset(tx - roofHalfW * 0.12f, roofPeakY + castleH * 0.05f),
            end = Offset(tx - roofHalfW * 0.76f, roofBaseY - 1.5f),
            strokeWidth = 1.5f,
            cap = StrokeCap.Round
        )
        for (band in 1..2) {
            val frac = band / 3f
            val by = roofPeakY + (roofBaseY - roofPeakY) * frac
            val bw = roofHalfW * frac
            drawLine(
                color = ModelInk.copy(alpha = 0.35f),
                start = Offset(tx - bw * 0.88f, by),
                end = Offset(tx + bw * 0.88f, by),
                strokeWidth = 1.1f
            )
        }
        drawPath(turretRoof, color = ModelInk, style = Stroke(width = 1.6f, join = StrokeJoin.Round))
        // Golden finial orb
        drawCircle(color = SovereignGoldBright, radius = unit * 0.009f, center = Offset(tx, roofPeakY - 1f))
    }

    // 6. Recessed dark stone archway with oak door & iron portcullis lattice bars
    val gateW = castleW * 0.38f
    val gateH = castleH * 0.50f
    val gateLeft = center.x - gateW * 0.5f
    val gateTop = wallTop + wallH - gateH
    val archCorner = CornerRadius(gateW * 0.48f, gateW * 0.48f)

    // Carved stone voussoir surround
    drawRoundRect(
        color = stoneDark,
        topLeft = Offset(gateLeft - 3.2f, gateTop - 3.2f),
        size = Size(gateW + 6.4f, gateH + 3.2f),
        cornerRadius = CornerRadius(gateW * 0.52f, gateW * 0.52f)
    )
    // Oak timber door fill
    drawRoundRect(
        color = Color(0xFF422514),
        topLeft = Offset(gateLeft, gateTop),
        size = Size(gateW, gateH),
        cornerRadius = archCorner
    )
    // Recessed inner upper shadow
    drawRoundRect(
        color = Color(0x66090B12),
        topLeft = Offset(gateLeft + 1.5f, gateTop + 1.5f),
        size = Size(gateW - 3f, gateH * 0.35f),
        cornerRadius = archCorner
    )
    // Iron portcullis vertical & horizontal lattice bars
    val ironColor = Color(0xFF94A3B8)
    for (k in 1..3) {
        val bx = gateLeft + gateW * (k / 4f)
        drawLine(
            color = ironColor,
            start = Offset(bx, gateTop + gateH * 0.14f),
            end = Offset(bx, gateTop + gateH - 1f),
            strokeWidth = 1.4f
        )
    }
    for (k in 1..2) {
        val by = gateTop + gateH * (0.28f + k * 0.25f)
        drawLine(
            color = ironColor,
            start = Offset(gateLeft + 2f, by),
            end = Offset(gateLeft + gateW - 2f, by),
            strokeWidth = 1.4f
        )
    }
    drawRoundRect(
        color = ModelInk,
        topLeft = Offset(gateLeft, gateTop),
        size = Size(gateW, gateH),
        cornerRadius = archCorner,
        style = Stroke(width = 1.8f)
    )

    // 7. Flickering warm golden torchlight sconces flanking the gate
    val torchFlicker = 0.72f + 0.28f * sin(pulsePhase * PI.toFloat() * 2f)
    val torchY = gateTop + gateH * 0.36f
    for (sideSign in listOf(-1f, 1f)) {
        val torchX = center.x + sideSign * (gateW * 0.68f)
        val torchPos = Offset(torchX, torchY)
        // Warm halo light spill on masonry
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SovereignGoldBright.copy(alpha = 0.55f * torchFlicker),
                    BombardEmber.copy(alpha = 0.22f * torchFlicker),
                    Color.Transparent
                ),
                center = torchPos,
                radius = unit * (0.032f + 0.008f * torchFlicker)
            ),
            radius = unit * (0.032f + 0.008f * torchFlicker),
            center = torchPos
        )
        // Iron sconce bracket
        drawLine(
            color = Color(0xFF1E293B),
            start = Offset(torchX, torchY + unit * 0.015f),
            end = torchPos,
            strokeWidth = 2.0f,
            cap = StrokeCap.Round
        )
        // Flickering flame droplet
        drawCircle(color = BombardEmber, radius = unit * 0.0095f * torchFlicker, center = torchPos)
        drawCircle(color = Color(0xFFFEF08A), radius = unit * 0.0052f * torchFlicker, center = torchPos)
    }

    // 8. Visible damage masonry cracks, rising smoke wisps (< 60% HP) & fiery embers (< 30% HP)
    if (hpRatio < 0.60f) {
        val crackColor = Color(0xDD110E14)
        val crack1 = Path().apply {
            moveTo(wallLeft + wallW * 0.24f, wallTop + wallH * 0.08f)
            lineTo(wallLeft + wallW * 0.30f, wallTop + wallH * 0.30f)
            lineTo(wallLeft + wallW * 0.23f, wallTop + wallH * 0.52f)
        }
        drawPath(crack1, color = crackColor, style = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val crack2 = Path().apply {
            moveTo(wallLeft + wallW * 0.78f, wallTop + wallH * 0.14f)
            lineTo(wallLeft + wallW * 0.72f, wallTop + wallH * 0.42f)
            lineTo(wallLeft + wallW * 0.80f, wallTop + wallH * 0.62f)
        }
        drawPath(crack2, color = crackColor, style = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (hpRatio < 0.30f) {
            // Heavy structural fracture on towers & scorched battlements
            val crack3 = Path().apply {
                moveTo(center.x - castleW * 0.48f, towerTopY + towerH * 0.25f)
                lineTo(center.x - castleW * 0.40f, towerTopY + towerH * 0.48f)
                lineTo(center.x - castleW * 0.46f, towerTopY + towerH * 0.70f)
            }
            val crack4 = Path().apply {
                moveTo(center.x + castleW * 0.42f, towerTopY + towerH * 0.22f)
                lineTo(center.x + castleW * 0.49f, towerTopY + towerH * 0.52f)
            }
            drawPath(crack3, color = crackColor, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
            drawPath(crack4, color = crackColor, style = Stroke(width = 2.0f, cap = StrokeCap.Round))
        }

        // Animated rising smoke wisps
        val wispCount = if (hpRatio < 0.30f) 5 else 3
        for (i in 0 until wispCount) {
            val cycle = (spinPhase + i.toFloat() / wispCount.toFloat()) % 1f
            val baseX = center.x + (i - (wispCount - 1) * 0.5f) * castleW * 0.24f
            val driftX = sin(cycle * PI.toFloat() * 2f + i) * unit * 0.016f
            val wy = wallTop - unit * 0.02f - cycle * unit * 0.11f
            val wispR = unit * (0.015f + cycle * 0.024f)
            val wispAlpha = ((1f - cycle) * if (hpRatio < 0.30f) 0.58f else 0.40f).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFF18181B).copy(alpha = wispAlpha),
                radius = wispR,
                center = Offset(baseX + driftX, wy)
            )
        }

        // Glowing rising fire embers below 30% HP
        if (hpRatio < 0.30f) {
            for (i in 0 until 4) {
                val cycle = (spinPhase * 1.4f + i * 0.25f) % 1f
                val ex = center.x + (i - 1.5f) * castleW * 0.26f + cos(cycle * 6f + i) * unit * 0.012f
                val ey = wallTop + unit * 0.01f - cycle * unit * 0.12f
                val eAlpha = (1f - cycle).coerceIn(0f, 1f)
                drawCircle(
                    color = BombardEmber.copy(alpha = eAlpha * 0.9f),
                    radius = unit * (0.010f * (1f - cycle * 0.5f)),
                    center = Offset(ex, ey)
                )
                drawCircle(
                    color = SovereignGoldBright.copy(alpha = eAlpha),
                    radius = unit * 0.005f,
                    center = Offset(ex, ey)
                )
            }
        }
    }

    // 9. Waving gilded swallowtail banner flying above the central keep
    val poleX = center.x
    val poleBaseY = keepPeakY + 2f
    val poleTopY = max(unit * 0.024f, keepPeakY - castleH * 0.34f)
    drawLine(
        color = ModelInk,
        start = Offset(poleX, poleBaseY),
        end = Offset(poleX, poleTopY),
        strokeWidth = 4.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = SovereignGold,
        start = Offset(poleX, poleBaseY),
        end = Offset(poleX, poleTopY),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )
    drawCircle(color = SovereignGoldBright, radius = unit * 0.010f, center = Offset(poleX, poleTopY))

    val waveA = sin(spinPhase * PI.toFloat() * 2f) * unit * 0.009f
    val waveB = cos(spinPhase * PI.toFloat() * 2f) * unit * 0.011f
    val flagLen = min(unit * 0.094f, (size.width - poleX - unit * 0.018f).coerceAtLeast(unit * 0.042f))
    val flagH = unit * 0.046f
    val swallowtail = Path().apply {
        moveTo(poleX, poleTopY + 1f)
        lineTo(poleX + flagLen * 0.52f, poleTopY + waveA * 0.6f)
        lineTo(poleX + flagLen, poleTopY + waveB)
        lineTo(poleX + flagLen * 0.72f, poleTopY + flagH * 0.50f + waveA * 0.8f)
        lineTo(poleX + flagLen, poleTopY + flagH + waveB)
        lineTo(poleX + flagLen * 0.52f, poleTopY + flagH + waveA * 0.6f)
        lineTo(poleX, poleTopY + flagH)
        close()
    }
    drawPath(swallowtail, color = bannerColor)
    drawPath(swallowtail, color = SovereignGoldBright, style = Stroke(width = 1.4f, join = StrokeJoin.Round))
    drawCircle(
        color = bannerGlow,
        radius = unit * 0.009f,
        center = Offset(poleX + flagLen * 0.28f, poleTopY + flagH * 0.50f + waveA * 0.3f)
    )
}

private fun DrawScope.drawRangeIndicator(
    plot: Vec2,
    range: Float,
    color: Color,
    fillAlpha: Float = 0.12f,
    strokeAlpha: Float = 0.82f
) {
    val c = toPx(plot)
    // Normalized Euclidean range in engine maps to an ellipse (rx = range * W, ry = range * H) in pixel space
    val rx = range * size.width
    val ry = range * size.height
    val topLeft = Offset(c.x - rx, c.y - ry)
    val ovalSize = Size(rx * 2f, ry * 2f)

    // Subtle tinted footprint fill
    drawOval(
        color = color.copy(alpha = fillAlpha),
        topLeft = topLeft,
        size = ovalSize
    )
    // Dark contrast halo beneath dashed border for readability over both road and meadow
    drawOval(
        color = Color(0x55080C14).copy(alpha = strokeAlpha * 0.45f),
        topLeft = topLeft,
        size = ovalSize,
        style = Stroke(width = 4.5f)
    )
    // Crisp dashed range boundary
    drawOval(
        color = color.copy(alpha = strokeAlpha),
        topLeft = topLeft,
        size = ovalSize,
        style = Stroke(
            width = 2.4f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )
    )
}

private fun DrawScope.drawBuildPlotBase(
    plot: Vec2,
    isPlayer: Boolean,
    isInteractive: Boolean,
    isSelected: Boolean,
    isEmpty: Boolean,
    pulsePhase: Float
) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val padRadius = unit * 0.070f
    val octRot = (PI / 8.0).toFloat()

    // Selection or empty-plot interactive glow halo
    if (isSelected) {
        drawRegularPolygon(
            center = c,
            radius = padRadius * (1.36f + 0.08f * pulsePhase),
            sides = 8,
            rotationRad = octRot,
            color = SovereignGold.copy(alpha = 0.26f + 0.18f * pulsePhase)
        )
    } else if (isInteractive && isEmpty) {
        drawRegularPolygon(
            center = c,
            radius = padRadius * (1.20f + 0.06f * pulsePhase),
            sides = 8,
            rotationRad = octRot,
            color = SovereignGold.copy(alpha = 0.12f + 0.12f * pulsePhase)
        )
    }

    // 1. Offset drop shadow beneath carved octagonal stone plinth
    drawRegularPolygon(
        center = c + Offset(2.2f, 3.4f),
        radius = padRadius * 1.04f,
        sides = 8,
        rotationRad = octRot,
        color = Color(0x5A060912)
    )

    // 2. Outer beveled masonry rim octagon
    val outerRimColor = if (isPlayer) Color(0xFF475569) else Color(0xFF3E3452)
    val bevelFillColor = if (isPlayer) Color(0xFF64748B) else Color(0xFF56476D)
    val innerRecessColor = if (isPlayer) Color(0xFF334155) else Color(0xFF2B223B)

    drawRegularPolygon(c, padRadius * 1.03f, 8, octRot, outerRimColor)
    drawRegularPolygon(c, padRadius * 1.03f, 8, octRot, ModelInk, strokeWidth = 2.0f)

    // 3. Recessed flagstone bevel ring + subtle upper-left lighting sheen
    drawRegularPolygon(c, padRadius * 0.85f, 8, octRot, bevelFillColor)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
            center = c - Offset(padRadius * 0.28f, padRadius * 0.28f),
            radius = padRadius * 0.95f
        ),
        radius = padRadius * 0.82f,
        center = c
    )

    // 4. Carved stone joint lines radiating cleanly across the flagstone bevel
    val jointColor = Color(0x660F172A)
    for (k in 0 until 4) {
        val a = (PI / 4.0 + k * PI / 2.0).toFloat()
        val cosA = cos(a)
        val sinA = sin(a)
        drawLine(
            color = jointColor,
            start = Offset(c.x + cosA * padRadius * 0.50f, c.y + sinA * padRadius * 0.50f),
            end = Offset(c.x + cosA * padRadius * 0.94f, c.y + sinA * padRadius * 0.94f),
            strokeWidth = 1.4f
        )
    }

    // 5. Recessed inner masonry socket well
    drawRegularPolygon(c, padRadius * 0.56f, 8, octRot, innerRecessColor)
    drawRegularPolygon(
        center = c,
        radius = padRadius * 0.56f,
        sides = 8,
        rotationRad = octRot,
        color = Color(0x55CBD5E1),
        strokeWidth = 1.1f
    )

    // 6. Crisp glowing golden corner brackets when empty or selected
    if (isSelected || (isInteractive && isEmpty)) {
        val bracketSpan = padRadius * if (isSelected) (1.16f + 0.04f * pulsePhase) else (1.08f + 0.04f * pulsePhase)
        val armLen = padRadius * if (isSelected) 0.42f else 0.30f
        val bracketAlpha = if (isSelected) (0.86f + 0.14f * pulsePhase) else (0.48f + 0.34f * pulsePhase)
        val bracketColor = (if (isSelected) SovereignGoldBright else SovereignGold).copy(alpha = bracketAlpha)
        val strokeW = if (isSelected) 3.0f else 2.1f

        for (sx in listOf(-1f, 1f)) {
            for (sy in listOf(-1f, 1f)) {
                val cornerX = c.x + sx * bracketSpan
                val cornerY = c.y + sy * bracketSpan
                val bracketPath = Path().apply {
                    moveTo(cornerX - sx * armLen, cornerY)
                    lineTo(cornerX, cornerY)
                    lineTo(cornerX, cornerY - sy * armLen)
                }
                drawPath(
                    path = bracketPath,
                    color = Color(0xB0090D16).copy(alpha = bracketAlpha),
                    style = Stroke(width = strokeW + 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = bracketPath,
                    color = bracketColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }

    // 7. Crisp '+' builder emblem in center of open interactive plot
    if (isEmpty && isInteractive) {
        val arm = padRadius * 0.34f
        drawLine(
            color = Color(0xAA0B0F1A),
            start = Offset(c.x - arm, c.y + 1f),
            end = Offset(c.x + arm, c.y + 1f),
            strokeWidth = 4.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xAA0B0F1A),
            start = Offset(c.x, c.y - arm + 1f),
            end = Offset(c.x, c.y + arm + 1f),
            strokeWidth = 4.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = SovereignGoldBright.copy(alpha = 0.88f),
            start = Offset(c.x - arm, c.y),
            end = Offset(c.x + arm, c.y),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = SovereignGoldBright.copy(alpha = 0.88f),
            start = Offset(c.x, c.y - arm),
            end = Offset(c.x, c.y + arm),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTower(
    plot: Vec2,
    tower: TowerEntity,
    isPlayer: Boolean,
    isOvercharged: Boolean,
    pulsePhase: Float,
    spinPhase: Float
) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val r = unit * when (tower.level) {
        1 -> 0.056f
        2 -> 0.062f
        3 -> 0.068f
        else -> 0.074f
    }
    if (isOvercharged) {
        drawOverchargeTowerHalo(center = c, radius = r, pulsePhase = pulsePhase, spinPhase = spinPhase)
    }
    drawTowerBody(
        center = c,
        radius = r,
        type = tower.type,
        level = tower.level,
        isPlayer = isPlayer,
        pixelAimAngle = aspectCorrectAngle(tower.aimAngleRadians),
        firePulse = tower.firePulse,
        upgradeFlash = tower.upgradeFlash,
        pulsePhase = pulsePhase,
        alpha = 1f,
        drawTierPips = true,
        pipUnit = unit,
        orbitPhase = spinPhase
    )
    if (isOvercharged) {
        drawOverchargeSparkArcs(center = c, radius = r, pulsePhase = pulsePhase, spinPhase = spinPhase)
    }
}

private fun DrawScope.drawOverchargeTowerHalo(
    center: Offset,
    radius: Float,
    pulsePhase: Float,
    spinPhase: Float
) {
    val haloR = radius * (1.58f + 0.10f * pulsePhase)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFEF08A).copy(alpha = 0.36f + 0.14f * pulsePhase),
                SovereignGoldBright.copy(alpha = 0.22f + 0.10f * pulsePhase),
                Color.Transparent
            ),
            center = center,
            radius = haloR
        ),
        radius = haloR,
        center = center
    )
    val speedRingR = radius * (1.36f + 0.05f * pulsePhase)
    drawCircle(
        color = SovereignGoldBright.copy(alpha = 0.72f + 0.24f * pulsePhase),
        radius = speedRingR,
        center = center,
        style = Stroke(
            width = (radius * 0.11f).coerceAtLeast(1.8f),
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(radius * 0.55f, radius * 0.35f),
                phase = -spinPhase * radius * 6.28f
            )
        )
    )
}

private fun DrawScope.drawOverchargeSparkArcs(
    center: Offset,
    radius: Float,
    pulsePhase: Float,
    spinPhase: Float
) {
    val orbitR = radius * 1.40f
    val baseRad = spinPhase * (PI * 4.0).toFloat()
    val strokeOuter = (radius * 0.13f).coerceAtLeast(2.2f)
    val strokeCore = (radius * 0.065f).coerceAtLeast(1.1f)
    val crackleAlpha = 0.78f + 0.22f * pulsePhase

    for (k in 0 until 3) {
        val a0 = baseRad + k * (2.0 * PI / 3.0).toFloat()
        val a1 = a0 + 0.34f
        val a2 = a0 + 0.68f
        val a3 = a0 + 1.02f
        val jig1 = if (k % 2 == 0) 1.16f else 0.88f
        val jig2 = if (k % 2 == 0) 0.90f else 1.15f
        val p0 = Offset(center.x + cos(a0) * orbitR, center.y + sin(a0) * orbitR)
        val p1 = Offset(center.x + cos(a1) * orbitR * jig1, center.y + sin(a1) * orbitR * jig1)
        val p2 = Offset(center.x + cos(a2) * orbitR * jig2, center.y + sin(a2) * orbitR * jig2)
        val p3 = Offset(center.x + cos(a3) * orbitR, center.y + sin(a3) * orbitR)
        val arcPath = Path().apply {
            moveTo(p0.x, p0.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
        }
        drawPath(
            path = arcPath,
            color = SovereignGoldBright.copy(alpha = crackleAlpha * 0.85f),
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = arcPath,
            color = Color(0xFFFFFBEB).copy(alpha = crackleAlpha),
            style = Stroke(width = strokeCore, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Bright orbiting electric spark node at arc lead tip
        drawCircle(
            color = SovereignGoldBright.copy(alpha = crackleAlpha),
            radius = (radius * 0.14f).coerceAtLeast(2.0f),
            center = p3
        )
        drawCircle(
            color = Color.White.copy(alpha = crackleAlpha),
            radius = (radius * 0.075f).coerceAtLeast(1.1f),
            center = p3
        )
    }
}

private fun DrawScope.drawRegularPolygon(
    center: Offset,
    radius: Float,
    sides: Int,
    rotationRad: Float,
    color: Color,
    strokeWidth: Float = 0f
) {
    val path = Path().apply {
        for (i in 0 until sides) {
            val angle = rotationRad + (i * 2.0 * Math.PI / sides).toFloat()
            val px = center.x + cos(angle) * radius
            val py = center.y + sin(angle) * radius
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    if (strokeWidth > 0f) {
        drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
    } else {
        drawPath(path, color = color)
    }
}

private fun DrawScope.drawStarPolygon(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    points: Int,
    rotationRad: Float,
    color: Color,
    strokeWidth: Float = 0f
) {
    val path = Path().apply {
        val total = points * 2
        for (i in 0 until total) {
            val angle = rotationRad + (i * Math.PI / points).toFloat()
            val rad = if (i % 2 == 0) outerRadius else innerRadius
            val px = center.x + cos(angle) * rad
            val py = center.y + sin(angle) * rad
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    if (strokeWidth > 0f) {
        drawPath(path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
    } else {
        drawPath(path, color = color)
    }
}

private fun DrawScope.drawTowerBody(
    center: Offset,
    radius: Float,
    type: TowerType,
    level: Int,
    isPlayer: Boolean,
    pixelAimAngle: Float,
    firePulse: Float,
    upgradeFlash: Float,
    pulsePhase: Float,
    alpha: Float,
    drawTierPips: Boolean,
    pipUnit: Float,
    orbitPhase: Float = pulsePhase
) {
    val c = center
    val r = radius
    val tier = level.coerceIn(1, TowerType.MAX_LEVEL)
    val accent = type.accentColor()
    val factionColor = if (isPlayer) RoyalAzure else CrimsonBanner
    val phaseRad = pulsePhase * (Math.PI * 2.0).toFloat()
    val orbitRad = orbitPhase * (Math.PI * 2.0).toFloat()
    val inkColor = ModelInk.copy(alpha = 0.90f * alpha)
    val outlineStroke = (r * 0.085f).coerceAtLeast(1.4f)

    // Upgrade flash starburst glow directly around tower after leveling up
    if (upgradeFlash > 0.02f) {
        val burstR = r * (1.28f + (1f - upgradeFlash) * 0.85f)
        drawCircle(
            color = SovereignGoldBright.copy(alpha = upgradeFlash * 0.42f * alpha),
            radius = burstR,
            center = c
        )
        drawCircle(
            color = Color.White.copy(alpha = upgradeFlash * 0.78f * alpha),
            radius = burstR * 0.92f,
            center = c,
            style = Stroke(width = 2.6f)
        )
    }

    // Firing recoil flash aura (stronger at higher tiers)
    if (firePulse > 0.05f) {
        val pulseR = r * (1.22f + (1f - firePulse) * (0.48f + tier * 0.09f))
        drawCircle(
            color = accent.copy(alpha = firePulse * (0.42f + tier * 0.06f) * alpha),
            radius = pulseR,
            center = c
        )
        drawCircle(
            color = Color.White.copy(alpha = firePulse * 0.62f * alpha),
            radius = pulseR * 0.92f,
            center = c,
            style = Stroke(width = (r * 0.09f).coerceAtLeast(1.5f))
        )
    }

    // Lv.3 subtle accent halo & Lv.4 radiant sovereign mastery crown aura
    if (tier >= 3) {
        val auraAlpha = if (tier >= 4) (0.20f + 0.14f * pulsePhase) else (0.12f + 0.08f * pulsePhase)
        drawCircle(
            color = (if (tier >= 4) SovereignGoldBright else accent).copy(alpha = auraAlpha * alpha),
            radius = r * (if (tier >= 4) 1.38f else 1.24f),
            center = c
        )
    }

    // Offset realistic ground drop shadow beneath tower pedestal
    val shadowCenter = c + Offset(r * 0.14f, r * 0.22f)
    if (tier == 1) {
        drawCircle(
            color = Color(0x62050811).copy(alpha = 0.56f * alpha),
            radius = r * 1.12f,
            center = shadowCenter
        )
    } else {
        drawRegularPolygon(
            center = shadowCenter,
            radius = r * (if (tier >= 4) 1.25f else 1.18f),
            sides = 8,
            rotationRad = (Math.PI / 8.0).toFloat(),
            color = Color(0x66050811).copy(alpha = 0.58f * alpha)
        )
    }

    // --- Architectural Base / Pedestal Evolution (Lv.1 -> Lv.2 -> Lv.3 -> Lv.4) ---
    when (tier) {
        1 -> {
            // Lv.1: Classic circular faction ring + shaded stone core + crisp dark ink outline
            drawCircle(color = factionColor.copy(alpha = alpha), radius = r * 1.06f, center = c)
            drawCircle(
                color = inkColor,
                radius = r * 1.06f,
                center = c,
                style = Stroke(width = outlineStroke)
            )
            drawCircle(color = Color(0xFF1E2638).copy(alpha = alpha), radius = r * 0.88f, center = c)
        }

        2 -> {
            // Lv.2: Reinforced octagonal stone/steel parapet + metallic rivets + ink outline
            val rot = (Math.PI / 8.0).toFloat()
            drawRegularPolygon(c, r * 1.14f, 8, rot, factionColor.copy(alpha = alpha))
            drawRegularPolygon(c, r * 1.14f, 8, rot, inkColor, strokeWidth = outlineStroke)
            drawRegularPolygon(c, r * 1.02f, 8, rot, Color(0xFF475569).copy(alpha = alpha))
            drawRegularPolygon(c, r * 0.86f, 8, rot, Color(0xFF1E2638).copy(alpha = alpha))
            for (k in 0 until 4) {
                val a = (Math.PI / 4.0 + k * Math.PI / 2.0).toFloat()
                val rivetPos = c + Offset(cos(a) * r * 0.94f, sin(a) * r * 0.94f)
                drawCircle(color = inkColor, radius = r * 0.13f, center = rivetPos)
                drawCircle(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.90f * alpha),
                    radius = r * 0.095f,
                    center = rivetPos
                )
            }
        }

        3 -> {
            // Lv.3: Battlemented keep with 4 protruding crenellations & golden rim trim
            for (k in 0 until 4) {
                val a = (Math.PI / 4.0 + k * Math.PI / 2.0).toFloat()
                val merlon = c + Offset(cos(a) * r * 0.96f, sin(a) * r * 0.96f)
                drawCircle(color = inkColor, radius = r * 0.31f, center = merlon)
                drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.27f, center = merlon)
                drawCircle(color = factionColor.copy(alpha = alpha), radius = r * 0.18f, center = merlon)
            }
            drawRegularPolygon(c, r * 1.12f, 8, 0f, SovereignGold.copy(alpha = alpha))
            drawRegularPolygon(c, r * 1.12f, 8, 0f, inkColor, strokeWidth = outlineStroke)
            drawCircle(color = factionColor.copy(alpha = alpha), radius = r * 0.98f, center = c)
            drawCircle(color = Color(0xFF171E2E).copy(alpha = alpha), radius = r * 0.84f, center = c)
        }

        else -> {
            // Lv.4: Sovereign gilded citadel — 8-point sunburst collar, gold filigree ring, faction royal core
            drawStarPolygon(
                center = c,
                outerRadius = r * 1.30f,
                innerRadius = r * 1.04f,
                points = 8,
                rotationRad = phaseRad * 0.12f,
                color = SovereignGoldBright.copy(alpha = 0.94f * alpha)
            )
            drawStarPolygon(
                center = c,
                outerRadius = r * 1.30f,
                innerRadius = r * 1.04f,
                points = 8,
                rotationRad = phaseRad * 0.12f,
                color = inkColor,
                strokeWidth = (outlineStroke * 0.85f).coerceAtLeast(1.1f)
            )
            drawRegularPolygon(c, r * 1.12f, 8, (Math.PI / 8.0).toFloat(), factionColor.copy(alpha = alpha))
            drawCircle(
                color = SovereignGold.copy(alpha = alpha),
                radius = r * 1.00f,
                center = c,
                style = Stroke(width = (r * 0.12f).coerceAtLeast(1.8f))
            )
            drawCircle(color = Color(0xFF111827).copy(alpha = alpha), radius = r * 0.88f, center = c)
        }
    }

    // Subtle metallic/stone top-left radial highlight sheen across pedestal
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f * alpha),
                Color.Transparent
            ),
            center = c - Offset(r * 0.30f, r * 0.30f),
            radius = r * 1.05f
        ),
        radius = r * 0.96f,
        center = c
    )

    // --- Tower-Specific Weapon & Structure Visual Evolution ---
    when (type) {
        TowerType.ARCHER -> {
            val dx = cos(pixelAimAngle)
            val dy = sin(pixelAimAngle)
            val px = -dy
            val py = dx

            when (tier) {
                1 -> {
                    // Lv.1 Watchtower: Warm wooden deck, outlined timber bow limb & golden arrow
                    drawCircle(color = Color(0xFF9A6B3F).copy(alpha = alpha), radius = r * 0.72f, center = c)
                    drawCircle(color = inkColor, radius = r * 0.72f, center = c, style = Stroke(width = outlineStroke * 0.85f))
                    val limbCenter = c + Offset(dx * r * 0.34f, dy * r * 0.34f)
                    val limbStart = limbCenter - Offset(px * r * 0.52f, py * r * 0.52f)
                    val limbEnd = limbCenter + Offset(px * r * 0.52f, py * r * 0.52f)
                    val arrowTip = c + Offset(dx * r * 0.98f, dy * r * 0.98f)
                    drawLine(inkColor, limbStart, limbEnd, strokeWidth = (r * 0.27f).coerceAtLeast(3.4f), cap = StrokeCap.Round)
                    drawLine(Color(0xFF6B4223).copy(alpha = alpha), limbStart, limbEnd, strokeWidth = (r * 0.18f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                    drawLine(inkColor, c - Offset(dx * r * 0.24f, dy * r * 0.24f), arrowTip, strokeWidth = (r * 0.29f).coerceAtLeast(3.8f), cap = StrokeCap.Round)
                    drawLine(SovereignGoldBright.copy(alpha = alpha), c - Offset(dx * r * 0.22f, dy * r * 0.22f), arrowTip, strokeWidth = (r * 0.19f).coerceAtLeast(2.5f), cap = StrokeCap.Round)
                    drawCircle(color = inkColor, radius = r * 0.25f, center = c)
                    drawCircle(color = ParchmentInk.copy(alpha = alpha), radius = r * 0.19f, center = c)
                    if (firePulse > 0.10f) {
                        drawMuzzleSpark(arrowTip, r * 0.34f, SovereignGoldBright, firePulse * alpha)
                    }
                }

                2 -> {
                    // Lv.2 Marksman Bastion: Stone-steel parapet, recurve steel bow with brass tips & bowstring
                    drawCircle(color = Color(0xFF6B4F35).copy(alpha = alpha), radius = r * 0.74f, center = c)
                    drawCircle(
                        color = Color(0xFFCBD5E1).copy(alpha = 0.85f * alpha),
                        radius = r * 0.74f,
                        center = c,
                        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.5f))
                    )
                    val limbBase = c + Offset(dx * r * 0.42f, dy * r * 0.42f)
                    val leftTip = c + Offset(dx * r * 0.12f - px * r * 0.64f, dy * r * 0.12f - py * r * 0.64f)
                    val rightTip = c + Offset(dx * r * 0.12f + px * r * 0.64f, dy * r * 0.12f + py * r * 0.64f)
                    val stringNock = c - Offset(dx * r * 0.26f, dy * r * 0.26f)
                    val boltTip = c + Offset(dx * r * 1.08f, dy * r * 1.08f)
                    drawLine(ParchmentInk.copy(alpha = 0.78f * alpha), leftTip, stringNock, strokeWidth = (r * 0.08f).coerceAtLeast(1.1f))
                    drawLine(ParchmentInk.copy(alpha = 0.78f * alpha), rightTip, stringNock, strokeWidth = (r * 0.08f).coerceAtLeast(1.1f))
                    // Outlined swept recurve steel limbs
                    drawLine(inkColor, limbBase, leftTip, strokeWidth = (r * 0.28f).coerceAtLeast(3.6f), cap = StrokeCap.Round)
                    drawLine(inkColor, limbBase, rightTip, strokeWidth = (r * 0.28f).coerceAtLeast(3.6f), cap = StrokeCap.Round)
                    drawLine(Color(0xFFCBD5E1).copy(alpha = alpha), limbBase, leftTip, strokeWidth = (r * 0.19f).coerceAtLeast(2.3f), cap = StrokeCap.Round)
                    drawLine(Color(0xFFCBD5E1).copy(alpha = alpha), limbBase, rightTip, strokeWidth = (r * 0.19f).coerceAtLeast(2.3f), cap = StrokeCap.Round)
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.11f, center = leftTip)
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.11f, center = rightTip)
                    // Outlined steel-gold bolt
                    drawLine(inkColor, stringNock, boltTip, strokeWidth = (r * 0.30f).coerceAtLeast(3.9f), cap = StrokeCap.Round)
                    drawLine(SovereignGoldBright.copy(alpha = alpha), stringNock, boltTip, strokeWidth = (r * 0.20f).coerceAtLeast(2.6f), cap = StrokeCap.Round)
                    drawCircle(color = inkColor, radius = r * 0.27f, center = c)
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.21f, center = c)
                    if (firePulse > 0.10f) {
                        drawMuzzleSpark(boltTip, r * 0.40f, SovereignGoldBright, firePulse * alpha)
                    }
                }

                3 -> {
                    // Lv.3 Twin-Bolt Keep: Ironclad turret with TWIN parallel repeater crossbow tracks & dual bolts
                    drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = r * 0.75f, center = c)
                    drawCircle(
                        color = SovereignGold.copy(alpha = alpha),
                        radius = r * 0.56f,
                        center = c,
                        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.5f))
                    )
                    val crossCenter = c + Offset(dx * r * 0.36f, dy * r * 0.36f)
                    val crossStart = crossCenter - Offset(px * r * 0.72f, py * r * 0.72f)
                    val crossEnd = crossCenter + Offset(px * r * 0.72f, py * r * 0.72f)
                    drawLine(inkColor, crossStart, crossEnd, strokeWidth = (r * 0.29f).coerceAtLeast(3.8f), cap = StrokeCap.Round)
                    drawLine(Color(0xFFCBD5E1).copy(alpha = alpha), crossStart, crossEnd, strokeWidth = (r * 0.20f).coerceAtLeast(2.5f), cap = StrokeCap.Round)
                    for (sideSign in listOf(-1f, 1f)) {
                        val offset = Offset(px * r * 0.28f * sideSign, py * r * 0.28f * sideSign)
                        val tip = c + offset + Offset(dx * r * 1.10f, dy * r * 1.10f)
                        drawLine(
                            color = inkColor,
                            start = c + offset - Offset(dx * r * 0.30f, dy * r * 0.30f),
                            end = tip,
                            strokeWidth = (r * 0.28f).coerceAtLeast(3.4f),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = SovereignGoldBright.copy(alpha = alpha),
                            start = c + offset - Offset(dx * r * 0.22f, dy * r * 0.22f),
                            end = tip,
                            strokeWidth = (r * 0.16f).coerceAtLeast(2.2f),
                            cap = StrokeCap.Round
                        )
                        if (firePulse > 0.10f) {
                            drawMuzzleSpark(tip, r * 0.32f, SovereignGoldBright, firePulse * alpha)
                        }
                    }
                    drawCircle(color = inkColor, radius = r * 0.26f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.20f, center = c)
                }

                else -> {
                    // Lv.4 Sovereign Ballista: Royal gilded turret, twin torsion arms, glowing azure-gold siege spear
                    drawCircle(color = Color(0xFF1E293B).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawRegularPolygon(c, r * 0.64f, 6, pixelAimAngle, Color(0xFF334155).copy(alpha = alpha))
                    val armHub = c + Offset(dx * r * 0.38f, dy * r * 0.38f)
                    val leftArm = c + Offset(dx * r * 0.04f - px * r * 0.84f, dy * r * 0.04f - py * r * 0.84f)
                    val rightArm = c + Offset(dx * r * 0.04f + px * r * 0.84f, dy * r * 0.04f + py * r * 0.84f)
                    val nock = c - Offset(dx * r * 0.38f, dy * r * 0.38f)
                    drawLine(FrostCyan.copy(alpha = 0.85f * alpha), leftArm, nock, strokeWidth = (r * 0.10f).coerceAtLeast(1.4f))
                    drawLine(FrostCyan.copy(alpha = 0.85f * alpha), rightArm, nock, strokeWidth = (r * 0.10f).coerceAtLeast(1.4f))
                    // Heavy gilded torsion limbs with dark ink outlines
                    drawLine(inkColor, armHub, leftArm, strokeWidth = (r * 0.32f).coerceAtLeast(4.2f), cap = StrokeCap.Round)
                    drawLine(inkColor, armHub, rightArm, strokeWidth = (r * 0.32f).coerceAtLeast(4.2f), cap = StrokeCap.Round)
                    drawLine(SovereignGold.copy(alpha = alpha), armHub, leftArm, strokeWidth = (r * 0.23f).coerceAtLeast(2.9f), cap = StrokeCap.Round)
                    drawLine(SovereignGold.copy(alpha = alpha), armHub, rightArm, strokeWidth = (r * 0.23f).coerceAtLeast(2.9f), cap = StrokeCap.Round)
                    drawCircle(color = inkColor, radius = r * 0.18f, center = leftArm)
                    drawCircle(color = inkColor, radius = r * 0.18f, center = rightArm)
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.14f, center = leftArm)
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.14f, center = rightArm)
                    val spearTip = c + Offset(dx * r * 1.24f, dy * r * 1.24f)
                    drawLine(inkColor, nock, spearTip, strokeWidth = (r * 0.33f).coerceAtLeast(4.2f), cap = StrokeCap.Round)
                    drawLine(Color(0xFFFFFBEB).copy(alpha = alpha), nock, spearTip, strokeWidth = (r * 0.23f).coerceAtLeast(2.9f), cap = StrokeCap.Round)
                    drawLine(SovereignGoldBright.copy(alpha = alpha), c - Offset(dx * r * 0.15f, dy * r * 0.15f), spearTip, strokeWidth = (r * 0.13f).coerceAtLeast(1.7f), cap = StrokeCap.Round)
                    drawCircle(color = inkColor, radius = r * 0.29f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.24f, center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.92f * alpha), radius = r * 0.11f, center = c)
                    if (firePulse > 0.10f) {
                        drawMuzzleSpark(spearTip, r * 0.48f, FrostCyan, firePulse * alpha)
                    }
                }
            }
        }

        TowerType.ARCANE -> {
            when (tier) {
                1 -> {
                    // Lv.1 Apprentice Crystal: Faceted violet diamond crystal with crisp dark contour
                    val diamond = Path().apply {
                        moveTo(c.x, c.y - r * 0.82f)
                        lineTo(c.x + r * 0.56f, c.y)
                        lineTo(c.x, c.y + r * 0.82f)
                        lineTo(c.x - r * 0.56f, c.y)
                        close()
                    }
                    val litFacet = Path().apply {
                        moveTo(c.x, c.y - r * 0.82f)
                        lineTo(c.x, c.y)
                        lineTo(c.x - r * 0.56f, c.y)
                        close()
                    }
                    drawPath(diamond, color = ArcaneViolet.copy(alpha = alpha))
                    drawPath(litFacet, color = Color(0xFFD8B4FE).copy(alpha = 0.55f * alpha))
                    drawPath(diamond, color = inkColor, style = Stroke(width = outlineStroke, join = StrokeJoin.Round))
                    drawCircle(color = Color(0xFFE9D5FF).copy(alpha = alpha), radius = r * 0.26f, center = c)
                }

                2 -> {
                    // Lv.2 Runic Conduit: Etched rune ring, faceted double crystal & 2 orbiting mana motes
                    drawCircle(
                        color = ArcaneViolet.copy(alpha = 0.65f * alpha),
                        radius = r * 0.72f,
                        center = c,
                        style = Stroke(width = (r * 0.11f).coerceAtLeast(1.6f))
                    )
                    val outerDiamond = Path().apply {
                        moveTo(c.x, c.y - r * 0.88f)
                        lineTo(c.x + r * 0.62f, c.y)
                        lineTo(c.x, c.y + r * 0.88f)
                        lineTo(c.x - r * 0.62f, c.y)
                        close()
                    }
                    val innerDiamond = Path().apply {
                        moveTo(c.x, c.y - r * 0.50f)
                        lineTo(c.x + r * 0.34f, c.y)
                        lineTo(c.x, c.y + r * 0.50f)
                        lineTo(c.x - r * 0.34f, c.y)
                        close()
                    }
                    drawPath(outerDiamond, color = ArcaneViolet.copy(alpha = alpha))
                    drawPath(outerDiamond, color = inkColor, style = Stroke(width = outlineStroke, join = StrokeJoin.Round))
                    drawPath(innerDiamond, color = Color(0xFFD8B4FE).copy(alpha = alpha))
                    drawCircle(color = Color.White.copy(alpha = 0.92f * alpha), radius = r * 0.20f, center = c)
                    for (k in 0 until 2) {
                        val a = phaseRad + k * Math.PI.toFloat()
                        val orb = c + Offset(cos(a) * r * 0.78f, sin(a) * r * 0.78f)
                        drawCircle(color = inkColor, radius = r * 0.19f, center = orb)
                        drawCircle(color = Color(0xFFF3E8FF).copy(alpha = alpha), radius = r * 0.15f, center = orb)
                    }
                }

                3 -> {
                    // Lv.3 Archmage Sanctum: Twin-spired violet prism with gold inlay + 3 orbiting golden-violet runes
                    drawCircle(color = Color(0xFF3B0764).copy(alpha = 0.85f * alpha), radius = r * 0.76f, center = c)
                    drawCircle(
                        color = SovereignGold.copy(alpha = 0.78f * alpha),
                        radius = r * 0.72f,
                        center = c,
                        style = Stroke(
                            width = (r * 0.10f).coerceAtLeast(1.5f),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                    )
                    for (sideSign in listOf(-1f, 1f)) {
                        val sc = c + Offset(r * 0.34f * sideSign, 0f)
                        val sideCrystal = Path().apply {
                            moveTo(sc.x, sc.y - r * 0.54f)
                            lineTo(sc.x + r * 0.24f, sc.y)
                            lineTo(sc.x, sc.y + r * 0.54f)
                            lineTo(sc.x - r * 0.24f, sc.y)
                            close()
                        }
                        drawPath(sideCrystal, color = Color(0xFF9333EA).copy(alpha = alpha))
                        drawPath(sideCrystal, color = inkColor, style = Stroke(width = outlineStroke * 0.75f, join = StrokeJoin.Round))
                    }
                    val mainCrystal = Path().apply {
                        moveTo(c.x, c.y - r * 0.96f)
                        lineTo(c.x + r * 0.44f, c.y)
                        lineTo(c.x, c.y + r * 0.96f)
                        lineTo(c.x - r * 0.44f, c.y)
                        close()
                    }
                    drawPath(mainCrystal, color = ArcaneViolet.copy(alpha = alpha))
                    drawPath(
                        mainCrystal,
                        color = SovereignGoldBright.copy(alpha = 0.88f * alpha),
                        style = Stroke(width = (r * 0.09f).coerceAtLeast(1.3f))
                    )
                    drawCircle(color = Color(0xFFFAF5FF).copy(alpha = alpha), radius = r * 0.26f, center = c)
                    for (k in 0 until 3) {
                        val a = phaseRad + (k * 2.0 * Math.PI / 3.0).toFloat()
                        val orb = c + Offset(cos(a) * r * 0.86f, sin(a) * r * 0.86f)
                        drawCircle(color = inkColor, radius = r * 0.19f, center = orb)
                        drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.15f, center = orb)
                        drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.08f, center = orb)
                    }
                }

                else -> {
                    // Lv.4 Astral Nexus: Celestial 6-point astral prism + counter-rotating astrolabe rings + 4 star motes
                    drawCircle(color = Color(0xFF2E1065).copy(alpha = 0.92f * alpha), radius = r * 0.82f, center = c)
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = 0.88f * alpha),
                        radius = r * 0.84f,
                        center = c,
                        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.6f))
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.96f,
                        innerRadius = r * 0.42f,
                        points = 6,
                        rotationRad = phaseRad * 0.35f,
                        color = ArcaneViolet.copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.96f,
                        innerRadius = r * 0.42f,
                        points = 6,
                        rotationRad = phaseRad * 0.35f,
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.75f
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.64f,
                        innerRadius = r * 0.28f,
                        points = 6,
                        rotationRad = -phaseRad * 0.35f + (Math.PI / 6.0).toFloat(),
                        color = Color(0xFFE9D5FF).copy(alpha = 0.95f * alpha)
                    )
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.30f, center = c)
                    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.18f, center = c)
                    for (k in 0 until 4) {
                        val a = phaseRad + (k * Math.PI / 2.0).toFloat()
                        val orb = c + Offset(cos(a) * r * 0.98f, sin(a) * r * 0.98f)
                        drawCircle(color = inkColor, radius = r * 0.19f, center = orb)
                        drawCircle(color = Color(0xFFF3E8FF).copy(alpha = alpha), radius = r * 0.15f, center = orb)
                        drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.085f, center = orb)
                    }
                }
            }

            // Radiant arcane glyph glow ring when casting
            if (firePulse > 0.08f) {
                val ringR = r * (0.88f + (1f - firePulse) * 0.65f)
                drawCircle(
                    color = Color(0xFFF3E8FF).copy(alpha = firePulse * 0.85f * alpha),
                    radius = ringR,
                    center = c,
                    style = Stroke(width = (r * 0.11f).coerceAtLeast(1.8f))
                )
                drawMuzzleSpark(c, r * 0.62f, Color(0xFFE9D5FF), firePulse * 0.85f * alpha)
            }
        }

        TowerType.FROST -> {
            when (tier) {
                1 -> {
                    // Lv.1 Rime Pillar: Circular glacial basin + dark-outlined 6-point snowflake spokes
                    drawCircle(color = Color(0xFF0E7490).copy(alpha = alpha), radius = r * 0.74f, center = c)
                    drawCircle(color = inkColor, radius = r * 0.74f, center = c, style = Stroke(width = outlineStroke * 0.8f))
                    for (k in 0..2) {
                        val angle = k * (Math.PI / 3.0)
                        val sx = (cos(angle) * r * 0.74f).toFloat()
                        val sy = (sin(angle) * r * 0.74f).toFloat()
                        drawLine(inkColor, c - Offset(sx, sy), c + Offset(sx, sy), strokeWidth = (r * 0.25f).coerceAtLeast(3.2f), cap = StrokeCap.Round)
                        drawLine(Color(0xFFBAE6FD).copy(alpha = alpha), c - Offset(sx, sy), c + Offset(sx, sy), strokeWidth = (r * 0.15f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
                    }
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.28f, center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.85f * alpha), radius = r * 0.12f, center = c)
                }

                2 -> {
                    // Lv.2 Glacier Spire: Hexagonal ice basin + sharpened 6-point crystalline star + inner diamond
                    drawRegularPolygon(c, r * 0.80f, 6, 0f, Color(0xFF0E7490).copy(alpha = alpha))
                    drawRegularPolygon(
                        c,
                        r * 0.80f,
                        6,
                        0f,
                        Color(0xFF7DD3FC).copy(alpha = 0.85f * alpha),
                        strokeWidth = (r * 0.10f).coerceAtLeast(1.5f)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.82f,
                        innerRadius = r * 0.36f,
                        points = 6,
                        rotationRad = (Math.PI / 6.0).toFloat(),
                        color = Color(0xFFBAE6FD).copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.82f,
                        innerRadius = r * 0.36f,
                        points = 6,
                        rotationRad = (Math.PI / 6.0).toFloat(),
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.7f
                    )
                    drawRegularPolygon(c, r * 0.34f, 4, 0f, FrostCyan.copy(alpha = alpha))
                    drawCircle(color = Color(0xFFE0F2FE).copy(alpha = alpha), radius = r * 0.16f, center = c)
                }

                3 -> {
                    // Lv.3 Permafrost Citadel: 8-point frost fortress star + frosted mist ring + 3 orbiting ice shards
                    drawCircle(color = Color(0xFF0C4A6E).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.92f,
                        innerRadius = r * 0.44f,
                        points = 8,
                        rotationRad = (Math.PI / 8.0).toFloat(),
                        color = FrostCyan.copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.92f,
                        innerRadius = r * 0.44f,
                        points = 8,
                        rotationRad = (Math.PI / 8.0).toFloat(),
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.7f
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.58f,
                        innerRadius = r * 0.28f,
                        points = 8,
                        rotationRad = 0f,
                        color = Color(0xFFE0F2FE).copy(alpha = alpha)
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.95f * alpha), radius = r * 0.20f, center = c)
                    for (k in 0 until 3) {
                        val a = -phaseRad + (k * 2.0 * Math.PI / 3.0).toFloat()
                        val sc = c + Offset(cos(a) * r * 0.92f, sin(a) * r * 0.92f)
                        drawRegularPolygon(sc, r * 0.17f, 4, a, Color(0xFFBAE6FD).copy(alpha = alpha))
                        drawRegularPolygon(sc, r * 0.17f, 4, a, inkColor, strokeWidth = 1.0f)
                    }
                }

                else -> {
                    // Lv.4 Absolute Zero Crown: 12-point crystalline sunburst + twin frozen halos + orbiting crown crystals
                    drawCircle(color = Color(0xFF082F49).copy(alpha = alpha), radius = r * 0.84f, center = c)
                    drawCircle(
                        color = FrostCyan.copy(alpha = 0.85f * alpha),
                        radius = r * 0.86f,
                        center = c,
                        style = Stroke(width = (r * 0.11f).coerceAtLeast(1.6f))
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 1.04f,
                        innerRadius = r * 0.52f,
                        points = 12,
                        rotationRad = phaseRad * 0.18f,
                        color = Color(0xFF7DD3FC).copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 1.04f,
                        innerRadius = r * 0.52f,
                        points = 12,
                        rotationRad = phaseRad * 0.18f,
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.65f
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.72f,
                        innerRadius = r * 0.34f,
                        points = 6,
                        rotationRad = -phaseRad * 0.25f,
                        color = Color(0xFFF0F9FF).copy(alpha = alpha)
                    )
                    drawRegularPolygon(c, r * 0.32f, 4, phaseRad * 0.3f, SovereignGoldBright.copy(alpha = alpha))
                    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.18f, center = c)
                    for (k in 0 until 4) {
                        val a = -phaseRad + (k * Math.PI / 2.0).toFloat()
                        val sc = c + Offset(cos(a) * r * 1.02f, sin(a) * r * 1.02f)
                        drawRegularPolygon(sc, r * 0.18f, 4, a, Color(0xFFE0F2FE).copy(alpha = alpha))
                        drawRegularPolygon(sc, r * 0.18f, 4, a, inkColor, strokeWidth = 1.0f)
                    }
                }
            }

            if (firePulse > 0.08f) {
                val cryoR = r * (0.95f + (1f - firePulse) * 0.72f)
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = firePulse * 0.85f * alpha),
                    radius = cryoR,
                    center = c,
                    style = Stroke(width = (r * 0.10f).coerceAtLeast(1.6f))
                )
            }
        }

        TowerType.BOMBARD -> {
            val dx = cos(pixelAimAngle)
            val dy = sin(pixelAimAngle)
            val px = -dy
            val py = dx

            when (tier) {
                1 -> {
                    // Lv.1 Iron Mortar: Stone platform + single iron cannon barrel + metallic specular highlight
                    drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = r * 0.75f, center = c)
                    drawCircle(color = inkColor, radius = r * 0.75f, center = c, style = Stroke(width = outlineStroke * 0.8f))
                    val barrelEnd = c + Offset(dx * r * 1.00f, dy * r * 1.00f)
                    drawLine(inkColor, c - Offset(dx * r * 0.26f, dy * r * 0.26f), barrelEnd, strokeWidth = r * 0.68f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF1E293B).copy(alpha = alpha), c - Offset(dx * r * 0.24f, dy * r * 0.24f), barrelEnd, strokeWidth = r * 0.56f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF64748B).copy(alpha = alpha), c + Offset(dx * r * 0.06f, dy * r * 0.06f), c + Offset(dx * r * 0.84f, dy * r * 0.84f), strokeWidth = r * 0.17f, cap = StrokeCap.Round)
                    if (firePulse > 0.10f) {
                        drawMuzzleSpark(barrelEnd, r * 0.48f, SovereignGoldBright, firePulse * alpha)
                    }
                    drawCircle(color = inkColor, radius = r * 0.29f, center = c)
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.24f, center = c)
                }

                2 -> {
                    // Lv.2 Reinforced Howitzer: Riveted turret + thicker brass-banded heavy barrel
                    drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawCircle(
                        color = Color(0xFF94A3B8).copy(alpha = 0.85f * alpha),
                        radius = r * 0.76f,
                        center = c,
                        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.5f))
                    )
                    val barrelEnd = c + Offset(dx * r * 1.08f, dy * r * 1.08f)
                    drawLine(inkColor, c - Offset(dx * r * 0.32f, dy * r * 0.32f), barrelEnd, strokeWidth = r * 0.76f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF1E293B).copy(alpha = alpha), c - Offset(dx * r * 0.30f, dy * r * 0.30f), barrelEnd, strokeWidth = r * 0.64f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF64748B).copy(alpha = alpha), c + Offset(dx * r * 0.05f, dy * r * 0.05f), c + Offset(dx * r * 0.90f, dy * r * 0.90f), strokeWidth = r * 0.18f, cap = StrokeCap.Round)
                    for (tPos in listOf(0.45f, 0.82f)) {
                        val bandCenter = c + Offset(dx * r * tPos, dy * r * tPos)
                        drawLine(
                            color = SovereignGold.copy(alpha = alpha),
                            start = bandCenter - Offset(px * r * 0.33f, py * r * 0.33f),
                            end = bandCenter + Offset(px * r * 0.33f, py * r * 0.33f),
                            strokeWidth = (r * 0.14f).coerceAtLeast(2.0f),
                            cap = StrokeCap.Round
                        )
                    }
                    if (firePulse > 0.10f) {
                        drawMuzzleSpark(barrelEnd, r * 0.56f, SovereignGoldBright, firePulse * alpha)
                    }
                    drawCircle(color = inkColor, radius = r * 0.34f, center = c)
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.29f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.14f, center = c)
                }

                3 -> {
                    // Lv.3 Twin Siege Battery: Armored bunker + TWIN side-by-side heavy cannons + gilded blast shield
                    drawRegularPolygon(c, r * 0.80f, 8, pixelAimAngle, Color(0xFF1E293B).copy(alpha = alpha))
                    drawRegularPolygon(c, r * 0.80f, 8, pixelAimAngle, inkColor, strokeWidth = outlineStroke * 0.8f)
                    for (sideSign in listOf(-1f, 1f)) {
                        val offset = Offset(px * r * 0.32f * sideSign, py * r * 0.32f * sideSign)
                        val start = c + offset - Offset(dx * r * 0.26f, dy * r * 0.26f)
                        val end = c + offset + Offset(dx * r * 1.08f, dy * r * 1.08f)
                        drawLine(inkColor, start, end, strokeWidth = r * 0.50f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF1E293B).copy(alpha = alpha), start, end, strokeWidth = r * 0.39f, cap = StrokeCap.Round)
                        drawLine(
                            color = Color(0xFF94A3B8).copy(alpha = alpha),
                            start = c + offset + Offset(dx * r * 0.10f, dy * r * 0.10f),
                            end = c + offset + Offset(dx * r * 0.92f, dy * r * 0.92f),
                            strokeWidth = r * 0.12f,
                            cap = StrokeCap.Round
                        )
                        if (firePulse > 0.10f) {
                            drawMuzzleSpark(end, r * 0.44f, SovereignGoldBright, firePulse * alpha)
                        }
                    }
                    val shield = c + Offset(dx * r * 0.34f, dy * r * 0.34f)
                    drawLine(inkColor, shield - Offset(px * r * 0.66f, py * r * 0.66f), shield + Offset(px * r * 0.66f, py * r * 0.66f), strokeWidth = (r * 0.26f).coerceAtLeast(3.4f), cap = StrokeCap.Round)
                    drawLine(SovereignGold.copy(alpha = alpha), shield - Offset(px * r * 0.64f, py * r * 0.64f), shield + Offset(px * r * 0.64f, py * r * 0.64f), strokeWidth = (r * 0.17f).coerceAtLeast(2.3f), cap = StrokeCap.Round)
                    drawCircle(color = inkColor, radius = r * 0.35f, center = c)
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.30f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.15f, center = c)
                }

                else -> {
                    // Lv.4 Dragonfire Citadel: Gilded fortress, massive triple-banded mega-cannon + twin molten exhaust vents
                    drawRegularPolygon(c, r * 0.84f, 8, pixelAimAngle, Color(0xFF1F2937).copy(alpha = alpha))
                    drawRegularPolygon(c, r * 0.84f, 8, pixelAimAngle, inkColor, strokeWidth = outlineStroke * 0.85f)
                    for (sideSign in listOf(-1f, 1f)) {
                        val vent = c - Offset(dx * r * 0.24f, dy * r * 0.24f) +
                            Offset(px * r * 0.60f * sideSign, py * r * 0.60f * sideSign)
                        drawCircle(color = inkColor, radius = r * 0.29f, center = vent)
                        drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.25f, center = vent)
                        drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.16f, center = vent)
                        drawCircle(color = Color(0xFFFEF08A).copy(alpha = alpha), radius = r * 0.08f, center = vent)
                    }
                    val barrelEnd = c + Offset(dx * r * 1.24f, dy * r * 1.24f)
                    drawLine(inkColor, c - Offset(dx * r * 0.36f, dy * r * 0.36f), barrelEnd, strokeWidth = r * 0.88f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF111827).copy(alpha = alpha), c - Offset(dx * r * 0.34f, dy * r * 0.34f), barrelEnd, strokeWidth = r * 0.76f, cap = StrokeCap.Round)
                    drawLine(
                        color = BombardEmber.copy(alpha = 0.88f * alpha),
                        start = c,
                        end = c + Offset(dx * r * 1.10f, dy * r * 1.10f),
                        strokeWidth = r * 0.20f,
                        cap = StrokeCap.Round
                    )
                    for (tPos in listOf(0.32f, 0.66f, 0.98f)) {
                        val band = c + Offset(dx * r * tPos, dy * r * tPos)
                        drawLine(
                            color = SovereignGoldBright.copy(alpha = alpha),
                            start = band - Offset(px * r * 0.40f, py * r * 0.40f),
                            end = band + Offset(px * r * 0.40f, py * r * 0.40f),
                            strokeWidth = (r * 0.14f).coerceAtLeast(2.0f),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = (0.55f + firePulse * 0.45f) * alpha),
                        radius = r * (0.24f + firePulse * 0.22f),
                        center = barrelEnd
                    )
                    if (firePulse > 0.08f) {
                        drawMuzzleSpark(barrelEnd, r * 0.68f, SovereignGoldBright, firePulse * alpha)
                    }
                    drawCircle(color = inkColor, radius = r * 0.40f, center = c)
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.35f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.21f, center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.92f * alpha), radius = r * 0.10f, center = c)
                }
            }
        }

        TowerType.PYRE -> {
            val flicker = 0.85f + 0.15f * sin(phaseRad)
            when (tier) {
                1 -> {
                    // Lv.1 Ember Brazier: Ribbed dark bronze fire bowl filled with glowing ember coals + crackling flame core
                    drawCircle(color = Color(0xFF4A2511).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawCircle(
                        color = Color(0xFFB45309).copy(alpha = alpha),
                        radius = r * 0.78f,
                        center = c,
                        style = Stroke(width = (r * 0.13f).coerceAtLeast(1.8f))
                    )
                    drawCircle(color = inkColor, radius = r * 0.82f, center = c, style = Stroke(width = outlineStroke * 0.85f))

                    // 6 cast-bronze radial bowl ribs around the brazier rim
                    for (k in 0 until 6) {
                        val a = (k * PI / 3.0).toFloat()
                        val innerPt = c + Offset(cos(a) * r * 0.44f, sin(a) * r * 0.44f)
                        val outerPt = c + Offset(cos(a) * r * 0.78f, sin(a) * r * 0.78f)
                        drawLine(inkColor, innerPt, outerPt, strokeWidth = (r * 0.15f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
                        drawLine(Color(0xFFD97706).copy(alpha = alpha), innerPt, outerPt, strokeWidth = (r * 0.085f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                    }

                    // Glowing ember coal basin inside bowl
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                PyreEmberGlow.copy(alpha = 0.95f * alpha),
                                PyreFlame.copy(alpha = 0.90f * alpha),
                                Color(0xFF6B1D0C).copy(alpha = alpha)
                            ),
                            center = c,
                            radius = r * 0.62f
                        ),
                        radius = r * 0.60f,
                        center = c
                    )
                    // Scattered glowing ember coals
                    for (k in 0 until 5) {
                        val a = (k * 2.0 * PI / 5.0 + 0.3).toFloat()
                        val coalPos = c + Offset(cos(a) * r * 0.34f, sin(a) * r * 0.34f)
                        drawCircle(color = Color(0xFF3A0F06).copy(alpha = alpha), radius = r * 0.14f, center = coalPos)
                        drawCircle(color = PyreFlame.copy(alpha = 0.92f * alpha), radius = r * 0.095f, center = coalPos)
                    }

                    // Crackling central flame core
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * (0.44f * flicker),
                        innerRadius = r * 0.20f,
                        points = 5,
                        rotationRad = phaseRad * 0.25f,
                        color = PyreFlame.copy(alpha = alpha)
                    )
                    drawCircle(color = PyreEmberGlow.copy(alpha = alpha), radius = r * (0.24f * flicker), center = c)
                    drawCircle(color = Color(0xFFFFFBEB).copy(alpha = 0.94f * alpha), radius = r * 0.12f, center = c)
                }

                2 -> {
                    // Lv.2 Alchemist Furnace: Iron-banded cylindrical kiln with twin glowing side bellows/vents + rising orange-gold flame plume
                    val dx = cos(pixelAimAngle)
                    val dy = sin(pixelAimAngle)
                    val px = -dy
                    val py = dx

                    // Twin glowing side bellows / exhaust vents flanking the furnace
                    for (sideSign in listOf(-1f, 1f)) {
                        val ventBase = c + Offset(px * r * 0.62f * sideSign, py * r * 0.62f * sideSign)
                        val ventTip = c + Offset(px * r * 0.92f * sideSign, py * r * 0.92f * sideSign)
                        // Fiery vent exhaust glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    PyreEmberGlow.copy(alpha = 0.72f * flicker * alpha),
                                    PyreFlame.copy(alpha = 0.32f * alpha),
                                    Color.Transparent
                                ),
                                center = ventTip,
                                radius = r * 0.36f
                            ),
                            radius = r * 0.36f,
                            center = ventTip
                        )
                        drawLine(inkColor, ventBase, ventTip, strokeWidth = (r * 0.42f).coerceAtLeast(4.2f), cap = StrokeCap.Round)
                        drawLine(Color(0xFF44403C).copy(alpha = alpha), ventBase, ventTip, strokeWidth = (r * 0.30f).coerceAtLeast(3.0f), cap = StrokeCap.Round)
                        drawCircle(color = PyreFlame.copy(alpha = alpha), radius = r * 0.15f, center = ventTip)
                        drawCircle(color = PyreEmberGlow.copy(alpha = alpha), radius = r * 0.08f, center = ventTip)
                    }

                    // Iron-banded cylindrical kiln drum
                    drawCircle(color = Color(0xFF292524).copy(alpha = alpha), radius = r * 0.80f, center = c)
                    drawCircle(
                        color = Color(0xFFB45309).copy(alpha = alpha),
                        radius = r * 0.72f,
                        center = c,
                        style = Stroke(width = (r * 0.15f).coerceAtLeast(2.0f))
                    )
                    drawCircle(color = inkColor, radius = r * 0.80f, center = c, style = Stroke(width = outlineStroke * 0.9f))

                    // Riveted iron bands across kiln mouth
                    drawCircle(color = Color(0xFF4A1205).copy(alpha = alpha), radius = r * 0.56f, center = c)
                    drawCircle(color = PyreFlame.copy(alpha = 0.92f * alpha), radius = r * 0.48f, center = c)
                    drawLine(
                        color = Color(0xFF1C1917).copy(alpha = 0.85f * alpha),
                        start = c - Offset(dx * r * 0.50f, dy * r * 0.50f),
                        end = c + Offset(dx * r * 0.50f, dy * r * 0.50f),
                        strokeWidth = (r * 0.10f).coerceAtLeast(1.4f)
                    )
                    drawLine(
                        color = Color(0xFF1C1917).copy(alpha = 0.85f * alpha),
                        start = c - Offset(px * r * 0.50f, py * r * 0.50f),
                        end = c + Offset(px * r * 0.50f, py * r * 0.50f),
                        strokeWidth = (r * 0.10f).coerceAtLeast(1.4f)
                    )

                    // Rising orange-gold alchemical flame plume
                    val plumeTip = Offset(c.x + sin(phaseRad) * r * 0.10f, c.y - r * (0.72f * flicker))
                    val outerPlume = Path().apply {
                        moveTo(c.x - r * 0.36f, c.y + r * 0.12f)
                        quadraticTo(c.x - r * 0.46f, c.y - r * 0.30f, plumeTip.x, plumeTip.y)
                        quadraticTo(c.x + r * 0.46f, c.y - r * 0.30f, c.x + r * 0.36f, c.y + r * 0.12f)
                        close()
                    }
                    val innerPlume = Path().apply {
                        moveTo(c.x - r * 0.20f, c.y + r * 0.08f)
                        quadraticTo(c.x - r * 0.24f, c.y - r * 0.22f, plumeTip.x * 0.7f + c.x * 0.3f, c.y - r * (0.48f * flicker))
                        quadraticTo(c.x + r * 0.24f, c.y - r * 0.22f, c.x + r * 0.20f, c.y + r * 0.08f)
                        close()
                    }
                    drawPath(outerPlume, color = inkColor, style = Stroke(width = outlineStroke * 0.8f, join = StrokeJoin.Round))
                    drawPath(outerPlume, color = PyreFlame.copy(alpha = alpha))
                    drawPath(innerPlume, color = PyreEmberGlow.copy(alpha = alpha))
                    drawCircle(color = Color(0xFFFFFBEB).copy(alpha = 0.95f * alpha), radius = r * 0.15f, center = c - Offset(0f, r * 0.08f))
                }

                3 -> {
                    // Lv.3 Solar Obelisk: Gilded 8-ray bronze sun-crest turret with bright amber prism heart + pulsing heat halo
                    val heatR = r * (1.12f + 0.10f * pulsePhase)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                PyreEmberGlow.copy(alpha = (0.34f + 0.14f * pulsePhase) * alpha),
                                PyreFlame.copy(alpha = (0.20f + 0.10f * pulsePhase) * alpha),
                                Color.Transparent
                            ),
                            center = c,
                            radius = heatR
                        ),
                        radius = heatR,
                        center = c
                    )
                    drawCircle(
                        color = PyreEmberGlow.copy(alpha = (0.55f + 0.25f * pulsePhase) * alpha),
                        radius = r * (0.94f + 0.05f * pulsePhase),
                        center = c,
                        style = Stroke(
                            width = (r * 0.08f).coerceAtLeast(1.3f),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                    )

                    // Scorched bronze sanctum bed
                    drawCircle(color = Color(0xFF3A1106).copy(alpha = alpha), radius = r * 0.76f, center = c)

                    // Gilded 8-ray bronze sun-crest turret
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.96f,
                        innerRadius = r * 0.48f,
                        points = 8,
                        rotationRad = (PI / 8.0).toFloat(),
                        color = Color(0xFFD97706).copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.96f,
                        innerRadius = r * 0.48f,
                        points = 8,
                        rotationRad = (PI / 8.0).toFloat(),
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.78f
                    )
                    // Offset inner solar flame star
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.72f,
                        innerRadius = r * 0.36f,
                        points = 8,
                        rotationRad = 0f,
                        color = PyreFlame.copy(alpha = alpha)
                    )
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = 0.85f * alpha),
                        radius = r * 0.46f,
                        center = c,
                        style = Stroke(width = (r * 0.08f).coerceAtLeast(1.2f))
                    )

                    // Bright faceted amber prism heart
                    val prism = Path().apply {
                        moveTo(c.x, c.y - r * 0.50f)
                        lineTo(c.x + r * 0.38f, c.y)
                        lineTo(c.x, c.y + r * 0.50f)
                        lineTo(c.x - r * 0.38f, c.y)
                        close()
                    }
                    val prismLit = Path().apply {
                        moveTo(c.x, c.y - r * 0.50f)
                        lineTo(c.x, c.y)
                        lineTo(c.x - r * 0.38f, c.y)
                        close()
                    }
                    drawPath(prism, color = PyreEmberGlow.copy(alpha = alpha))
                    drawPath(prismLit, color = Color(0xFFFEF08A).copy(alpha = 0.78f * alpha))
                    drawPath(prism, color = inkColor, style = Stroke(width = outlineStroke * 0.75f, join = StrokeJoin.Round))
                    drawCircle(color = Color.White.copy(alpha = 0.95f * alpha), radius = r * (0.14f * flicker), center = c)
                }

                else -> {
                    // Lv.4 Phoenix Crucible: Royal gilded solar crown furnace with counter-rotating flame star + 4 orbiting phoenix fire wisps
                    val crownHaloR = r * (1.24f + 0.10f * pulsePhase)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                PyreEmberGlow.copy(alpha = (0.38f + 0.16f * pulsePhase) * alpha),
                                PyreFlame.copy(alpha = (0.24f + 0.12f * pulsePhase) * alpha),
                                Color.Transparent
                            ),
                            center = c,
                            radius = crownHaloR
                        ),
                        radius = crownHaloR,
                        center = c
                    )

                    // Molten crucible hearth well & gilded solar crown rim
                    drawCircle(color = Color(0xFF2A0A04).copy(alpha = alpha), radius = r * 0.84f, center = c)
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = 0.92f * alpha),
                        radius = r * 0.84f,
                        center = c,
                        style = Stroke(width = (r * 0.11f).coerceAtLeast(1.6f))
                    )

                    // Outer rotating blazing phoenix flame star (+orbitRad)
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 1.04f,
                        innerRadius = r * 0.50f,
                        points = 8,
                        rotationRad = orbitRad * 0.28f,
                        color = PyreFlame.copy(alpha = alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 1.04f,
                        innerRadius = r * 0.50f,
                        points = 8,
                        rotationRad = orbitRad * 0.28f,
                        color = inkColor,
                        strokeWidth = outlineStroke * 0.72f
                    )

                    // Inner counter-rotating gilded solar flame star (-orbitRad)
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.72f,
                        innerRadius = r * 0.34f,
                        points = 6,
                        rotationRad = -orbitRad * 0.40f + (PI / 6.0).toFloat(),
                        color = PyreEmberGlow.copy(alpha = 0.96f * alpha)
                    )
                    drawStarPolygon(
                        center = c,
                        outerRadius = r * 0.72f,
                        innerRadius = r * 0.34f,
                        points = 6,
                        rotationRad = -orbitRad * 0.40f + (PI / 6.0).toFloat(),
                        color = SovereignGoldBright.copy(alpha = 0.90f * alpha),
                        strokeWidth = (r * 0.06f).coerceAtLeast(1.0f)
                    )

                    // Molten white-gold phoenix core
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.32f, center = c)
                    drawCircle(color = Color(0xFFFFFBEB).copy(alpha = alpha), radius = r * (0.20f * flicker), center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.96f * alpha), radius = r * 0.11f, center = c)

                    // 4 orbiting phoenix fire wisps with swept fiery tails
                    for (k in 0 until 4) {
                        val a = orbitRad + (k * PI / 2.0).toFloat()
                        val wispOrbitR = r * 1.02f
                        val wispPos = c + Offset(cos(a) * wispOrbitR, sin(a) * wispOrbitR)
                        val tailAngle = a - 0.36f
                        val tailPos = c + Offset(cos(tailAngle) * (wispOrbitR * 0.96f), sin(tailAngle) * (wispOrbitR * 0.96f))

                        // Swept phoenix wisp flame tail
                        drawLine(
                            color = PyreFlame.copy(alpha = 0.78f * alpha),
                            start = tailPos,
                            end = wispPos,
                            strokeWidth = (r * 0.22f).coerceAtLeast(2.4f),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = PyreEmberGlow.copy(alpha = 0.90f * alpha),
                            start = Offset((tailPos.x + wispPos.x) * 0.5f, (tailPos.y + wispPos.y) * 0.5f),
                            end = wispPos,
                            strokeWidth = (r * 0.12f).coerceAtLeast(1.4f),
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = inkColor, radius = r * 0.20f, center = wispPos)
                        drawCircle(color = PyreFlame.copy(alpha = alpha), radius = r * 0.16f, center = wispPos)
                        drawCircle(color = PyreEmberGlow.copy(alpha = alpha), radius = r * 0.11f, center = wispPos)
                        drawCircle(color = Color.White.copy(alpha = 0.95f * alpha), radius = r * 0.055f, center = wispPos)
                    }
                }
            }

            // Alchemical ignition ring burst when firing
            if (firePulse > 0.08f) {
                val flareR = r * (0.90f + (1f - firePulse) * 0.70f)
                drawCircle(
                    color = PyreEmberGlow.copy(alpha = firePulse * 0.88f * alpha),
                    radius = flareR,
                    center = c,
                    style = Stroke(width = (r * 0.11f).coerceAtLeast(1.7f))
                )
                drawMuzzleSpark(c, r * 0.62f, PyreEmberGlow, firePulse * 0.88f * alpha)
            }
        }
    }

    // Golden tier pips along bottom rim (1..4) + crown gem for Max Tier Lv.4
    if (drawTierPips) {
        val pipRadius = pipUnit * 0.012f
        val pipSpacing = pipRadius * 2.55f
        val startX = c.x - ((tier - 1) * pipSpacing * 0.5f)
        val pipY = c.y + r * 1.16f
        for (i in 0 until tier) {
            val pipCenter = Offset(startX + i * pipSpacing, pipY)
            drawCircle(
                color = Color(0xFF141824).copy(alpha = alpha),
                radius = pipRadius * 1.38f,
                center = pipCenter
            )
            drawCircle(
                color = if (tier >= TowerType.MAX_LEVEL) Color(0xFFFEF08A).copy(alpha = alpha) else SovereignGoldBright.copy(alpha = alpha),
                radius = pipRadius,
                center = pipCenter
            )
        }
        if (tier >= TowerType.MAX_LEVEL) {
            val crownPos = Offset(c.x, c.y - r * 1.24f)
            drawRegularPolygon(crownPos, pipRadius * 1.85f, 4, 0f, Color(0xFF141824).copy(alpha = alpha))
            drawRegularPolygon(crownPos, pipRadius * 1.35f, 4, 0f, SovereignGoldBright.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawMuzzleSpark(
    origin: Offset,
    sparkRadius: Float,
    color: Color,
    intensity: Float
) {
    val clamped = intensity.coerceIn(0f, 1f)
    drawCircle(
        color = color.copy(alpha = clamped * 0.45f),
        radius = sparkRadius,
        center = origin
    )
    drawCircle(
        color = Color.White.copy(alpha = clamped * 0.92f),
        radius = sparkRadius * 0.42f,
        center = origin
    )
    for (k in 0 until 4) {
        val a = (k * PI / 2.0 + PI / 4.0).toFloat()
        val end = origin + Offset(cos(a) * sparkRadius * 1.15f, sin(a) * sparkRadius * 1.15f)
        drawLine(
            color = Color(0xFFFFFBEB).copy(alpha = clamped * 0.92f),
            start = origin,
            end = end,
            strokeWidth = (sparkRadius * 0.16f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTroop(
    troop: TroopEntity,
    isOnPlayerBoard: Boolean,
    map: BattleMap,
    isSummonsFrenzied: Boolean,
    pulsePhase: Float,
    spinPhase: Float
) {
    val base = toPx(troop.position(map))
    val unit = min(size.width, size.height)
    val bobAmp = when (troop.type) {
        TroopType.SIEGE_RAM -> 0.003f
        TroopType.RUNE_GOLEM -> 0.006f
        else -> 0.009f
    }
    val bobY = sin(troop.walkPhase) * unit * bobAmp
    val c = Offset(base.x, base.y + bobY)
    val bossScale = if (troop.isBoss) 1.24f else 1f
    val r = unit * troop.type.visualRadius * 1.72f * bossScale

    // Aspect-corrected travel facing angle along active BattleMap path
    val dir = ArenaMapLayout.sampleDirection(troop.progress, map)
    val facingRad = atan2(dir.y * size.height, dir.x * size.width)
    val facingDeg = Math.toDegrees(facingRad.toDouble()).toFloat()

    // Team vanguard colors for summoned attackers:
    // Rival-sent summons on player board -> CrimsonBanner; Player-sent summons on rival board -> RoyalAzure
    val teamColor = if (isOnPlayerBoard) CrimsonBanner else RoyalAzure
    val teamGlow = if (isOnPlayerBoard) CrimsonGlow else RoyalAzureGlow

    // 1. Ground contact shadow oriented with elongated units
    withTransform({
        translate(left = base.x, top = base.y + r * 0.42f)
        rotate(degrees = facingDeg, pivot = Offset.Zero)
    }) {
        val shadowW = when (troop.type) {
            TroopType.SIEGE_RAM, TroopType.WOLF_RIDER -> r * 2.25f
            else -> r * 1.85f
        }
        val shadowH = when (troop.type) {
            TroopType.SIEGE_RAM -> r * 1.18f
            else -> r * 0.78f
        }
        drawOval(
            color = Color(0x5A000000),
            topLeft = Offset(-shadowW * 0.5f, -shadowH * 0.35f),
            size = Size(shadowW, shadowH)
        )
    }

    // 1b. War Cry frenzy haste streaks behind summoned attackers
    if (isSummonsFrenzied && !troop.isNeutralWave) {
        val dx = cos(facingRad)
        val dy = sin(facingRad)
        val px = -dy
        val py = dx
        drawCircle(
            color = PyreEmberGlow.copy(alpha = 0.22f + 0.14f * pulsePhase),
            radius = r * 1.62f,
            center = c
        )
        for (laneSign in listOf(-0.62f, 0f, 0.62f)) {
            val tailStart = c - Offset(dx * r * 0.85f, dy * r * 0.85f) + Offset(px * r * laneSign, py * r * laneSign)
            val tailLen = r * (0.90f + 0.35f * pulsePhase)
            val tailEnd = tailStart - Offset(dx * tailLen, dy * tailLen)
            drawLine(
                color = PyreFlame.copy(alpha = 0.78f),
                start = tailStart,
                end = tailEnd,
                strokeWidth = (r * 0.16f).coerceAtLeast(2.0f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = SovereignGoldBright.copy(alpha = 0.90f),
                start = tailStart,
                end = tailStart - Offset(dx * tailLen * 0.52f, dy * tailLen * 0.52f),
                strokeWidth = (r * 0.08f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }
    }

    // 1c. Boss Champion radiant golden underfoot aura
    if (troop.isBoss) {
        val bossAuraR = r * (1.58f + 0.10f * pulsePhase)
        drawCircle(
            color = SovereignGoldBright.copy(alpha = 0.24f + 0.12f * pulsePhase),
            radius = bossAuraR,
            center = c
        )
        drawCircle(
            color = SovereignGoldBright.copy(alpha = 0.85f),
            radius = r * 1.40f,
            center = c,
            style = Stroke(
                width = 2.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 5f))
            )
        )
    }

    // 2. Origin identity aura: distinct warm amber/gold standard-wave ring vs. vibrant team vanguard halo
    if (troop.isNeutralWave) {
        drawCircle(
            color = Color(0x880B0F1A),
            radius = r * 1.26f,
            center = c,
            style = Stroke(width = 4.0f)
        )
        drawCircle(
            color = if (troop.isBoss) SovereignGoldBright else StandardWaveAmber.copy(alpha = 0.92f),
            radius = r * 1.26f,
            center = c,
            style = Stroke(width = if (troop.isBoss) 2.8f else 2.2f)
        )
    } else {
        drawCircle(
            color = teamGlow.copy(alpha = 0.24f + 0.12f * pulsePhase),
            radius = r * 1.56f,
            center = c
        )
        drawCircle(
            color = Color(0x990B0F1A),
            radius = r * 1.30f,
            center = c,
            style = Stroke(width = 4.5f)
        )
        drawCircle(
            color = teamColor,
            radius = r * 1.30f,
            center = c,
            style = Stroke(width = 2.8f)
        )
    }

    // 3. Detailed directional animated miniature troop model (shared 1:1 with TroopVisualPreview!)
    drawTroopModel(
        center = c,
        radius = r,
        type = troop.type,
        facingDegrees = facingDeg,
        walkPhase = troop.walkPhase,
        factionColor = teamColor,
        factionGlow = teamGlow,
        isNeutralWave = troop.isNeutralWave,
        isSlowed = troop.isSlowed,
        hitFlash = troop.hitFlashTimer
    )

    // 4a. Burning & Armor-Melt flickering flame wisps when ignited by Pyre Spire
    if (troop.isBurning) {
        val burnR = r * 1.34f
        drawCircle(
            color = PyreFlame.copy(alpha = 0.20f + 0.10f * pulsePhase),
            radius = burnR * 1.06f,
            center = c
        )
        drawCircle(
            color = PyreEmberGlow.copy(alpha = 0.85f),
            radius = burnR,
            center = c,
            style = Stroke(
                width = 2.0f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
            )
        )
        val spinRad = spinPhase * (PI * 2.0).toFloat()
        for (k in 0 until 4) {
            val a = spinRad + k * (PI / 2.0).toFloat()
            val fx = c.x + cos(a) * r * 0.92f
            val fy = c.y + sin(a) * r * 0.72f
            val flameH = r * (0.42f + 0.16f * sin(spinRad * 2f + k))
            val flameW = r * 0.20f
            val tongue = Path().apply {
                moveTo(fx, fy - flameH)
                lineTo(fx + flameW, fy)
                lineTo(fx, fy + flameW * 0.55f)
                lineTo(fx - flameW, fy)
                close()
            }
            drawPath(tongue, color = PyreFlame.copy(alpha = 0.92f))
            drawCircle(color = PyreEmberGlow, radius = flameW * 0.55f, center = Offset(fx, fy - flameH * 0.2f))
        }
    }

    // 4b. Enhanced chilled/slowed frost crystal ring & orbiting ice-shard shimmer
    if (troop.isSlowed) {
        val frostRadius = r * 1.42f
        drawCircle(
            color = FrostCyan.copy(alpha = 0.20f + 0.08f * pulsePhase),
            radius = frostRadius * 1.08f,
            center = c
        )
        drawCircle(
            color = Color(0xFFBAE6FD).copy(alpha = 0.88f),
            radius = frostRadius,
            center = c,
            style = Stroke(
                width = 2.2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
            )
        )
        val shardSize = (r * 0.28f).coerceAtLeast(2.6f)
        val baseAngle = spinPhase * (PI * 2.0).toFloat()
        for (i in 0 until 4) {
            val angle = baseAngle + i * (Math.PI / 2.0).toFloat()
            val sx = c.x + cos(angle) * frostRadius
            val sy = c.y + sin(angle) * frostRadius
            val shard = Path().apply {
                moveTo(sx, sy - shardSize)
                lineTo(sx + shardSize * 0.72f, sy)
                lineTo(sx, sy + shardSize)
                lineTo(sx - shardSize * 0.72f, sy)
                close()
            }
            drawPath(shard, color = Color(0xFFE0F2FE))
            drawPath(shard, color = FrostCyan, style = Stroke(width = 1.2f))
        }
    }

    // 5. Overhead origin badge: Boss 3-point crown / diamond crest (standard wave) / chevron (summoned)
    val badgeY = c.y - r * 1.48f
    if (troop.isBoss) {
        val cw = (r * 0.62f).coerceAtLeast(6.5f)
        val ch = (r * 0.44f).coerceAtLeast(4.8f)
        val crown = Path().apply {
            moveTo(c.x - cw, badgeY + ch * 0.45f)
            lineTo(c.x - cw * 0.85f, badgeY - ch * 0.55f)
            lineTo(c.x - cw * 0.35f, badgeY + ch * 0.02f)
            lineTo(c.x, badgeY - ch * 0.85f)
            lineTo(c.x + cw * 0.35f, badgeY + ch * 0.02f)
            lineTo(c.x + cw * 0.85f, badgeY - ch * 0.55f)
            lineTo(c.x + cw, badgeY + ch * 0.45f)
            close()
        }
        drawPath(crown, color = Color(0xEE0B0F1A), style = Stroke(width = 3.6f, join = StrokeJoin.Round))
        drawPath(crown, color = SovereignGoldBright)
        drawCircle(color = CrimsonBanner, radius = ch * 0.18f, center = Offset(c.x, badgeY + ch * 0.12f))
    } else if (troop.isNeutralWave) {
        val dh = (r * 0.34f).coerceAtLeast(3.5f)
        val dw = dh * 0.92f
        val crest = Path().apply {
            moveTo(c.x, badgeY - dh)
            lineTo(c.x + dw, badgeY)
            lineTo(c.x, badgeY + dh)
            lineTo(c.x - dw, badgeY)
            close()
        }
        drawPath(crest, color = Color(0xDD0B0F1A), style = Stroke(width = 3.2f, join = StrokeJoin.Round))
        drawPath(crest, color = StandardWaveAmber)
        drawCircle(color = SovereignGoldBright, radius = dh * 0.36f, center = Offset(c.x, badgeY))
    } else {
        val ch = (r * 0.38f).coerceAtLeast(4.2f)
        val cw = ch * 1.25f
        val chevron = Path().apply {
            moveTo(c.x - cw * 0.7f, badgeY - ch)
            lineTo(c.x + cw * 0.85f, badgeY)
            lineTo(c.x - cw * 0.7f, badgeY + ch)
            lineTo(c.x - cw * 0.2f, badgeY)
            close()
        }
        drawPath(chevron, color = Color(0xEE0B0F1A), style = Stroke(width = 3.6f, join = StrokeJoin.Round))
        drawPath(chevron, color = teamColor)
        drawPath(
            path = Path().apply {
                moveTo(c.x - cw * 0.35f, badgeY - ch * 0.55f)
                lineTo(c.x + cw * 0.55f, badgeY)
                lineTo(c.x - cw * 0.35f, badgeY + ch * 0.55f)
            },
            color = teamGlow,
            style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 6. Crisp HP bar above origin marker whenever damaged, heavy, or Boss Champion
    val hpFrac = (troop.hp / troop.maxHp).coerceIn(0f, 1f)
    if (troop.isBoss || hpFrac < 0.99f || troop.type == TroopType.RUNE_GOLEM || troop.type == TroopType.SIEGE_RAM) {
        val barW = r * (if (troop.isBoss) 2.5f else 2.2f)
        val barH = (unit * (if (troop.isBoss) 0.022f else 0.017f)).coerceAtLeast(3.5f)
        val barY = (badgeY - r * 0.62f - barH).coerceAtLeast(3f)
        val barTopLeft = Offset(c.x - barW * 0.5f, barY)
        drawRoundRect(
            color = Color(0xCC0B0F1A),
            topLeft = barTopLeft,
            size = Size(barW, barH),
            cornerRadius = CornerRadius(3f, 3f)
        )
        val hpColor = when {
            hpFrac > 0.55f -> EmeraldEco
            hpFrac > 0.28f -> SovereignGold
            else -> CrimsonBanner
        }
        drawRoundRect(
            color = hpColor,
            topLeft = barTopLeft,
            size = Size(barW * hpFrac, barH),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

private fun applyTroopTint(base: Color, hitFlash: Boolean, isSlowed: Boolean): Color = when {
    hitFlash -> lerp(base, Color.White, 0.76f)
    isSlowed -> lerp(base, Color(0xFF7DD3FC), 0.36f)
    else -> base
}

/**
 * Shared directional miniature renderer used by both the live battlefield [drawTroop]
 * and the UI card preview [TroopVisualPreview]. Local +X is forward along travel direction.
 */
private fun DrawScope.drawTroopModel(
    center: Offset,
    radius: Float,
    type: TroopType,
    facingDegrees: Float,
    walkPhase: Float,
    factionColor: Color,
    factionGlow: Color,
    isNeutralWave: Boolean,
    isSlowed: Boolean,
    hitFlash: Float
) {
    val r = radius
    val flash = hitFlash > 0.25f
    val outline = (r * 0.11f).coerceAtLeast(1.3f)
    val accent = applyTroopTint(if (isNeutralWave) StandardWaveAmber else factionColor, flash, isSlowed)
    val accentHi = applyTroopTint(if (isNeutralWave) SovereignGoldBright else factionGlow, flash, isSlowed)
    val stride = sin(walkPhase)

    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = facingDegrees, pivot = Offset.Zero)
    }) {
        when (type) {
            TroopType.GOBLIN_RAIDER -> {
                val skin = applyTroopTint(Color(0xFF4ADE80), flash, isSlowed)
                val skinDark = applyTroopTint(Color(0xFF16A34A), flash, isSlowed)
                val leather = applyTroopTint(Color(0xFF92400E), flash, isSlowed)
                val leatherDark = applyTroopTint(Color(0xFF5C2808), flash, isSlowed)
                val steel = applyTroopTint(Color(0xFFE2E8F0), flash, isSlowed)
                val bootColor = applyTroopTint(Color(0xFF3F2312), flash, isSlowed)

                // 1. Darting goblin feet animated by walkPhase
                val leftFoot = Offset(-r * 0.24f + stride * r * 0.34f, -r * 0.42f)
                val rightFoot = Offset(-r * 0.24f - stride * r * 0.34f, r * 0.42f)
                drawOval(color = ModelInk, topLeft = leftFoot - Offset(r * 0.26f, r * 0.17f), size = Size(r * 0.52f, r * 0.34f))
                drawOval(color = bootColor, topLeft = leftFoot - Offset(r * 0.20f, r * 0.12f), size = Size(r * 0.40f, r * 0.24f))
                drawOval(color = ModelInk, topLeft = rightFoot - Offset(r * 0.26f, r * 0.17f), size = Size(r * 0.52f, r * 0.34f))
                drawOval(color = bootColor, topLeft = rightFoot - Offset(r * 0.20f, r * 0.12f), size = Size(r * 0.40f, r * 0.24f))

                // 2. Fluttering faction scarf tails trailing behind (-X)
                val scarfSway = sin(walkPhase * 1.4f) * r * 0.16f
                val scarf = Path().apply {
                    moveTo(-r * 0.24f, -r * 0.24f)
                    lineTo(-r * 1.05f, -r * 0.34f + scarfSway)
                    lineTo(-r * 0.80f, r * 0.02f + scarfSway * 0.7f)
                    lineTo(-r * 0.98f, r * 0.32f + scarfSway)
                    lineTo(-r * 0.24f, r * 0.22f)
                    close()
                }
                drawPath(scarf, color = accent)
                drawPath(scarf, color = ModelInk, style = Stroke(width = outline * 0.85f, join = StrokeJoin.Round))

                // 3. Swinging curved steel dagger (front-left weapon arm)
                val swing = stride * r * 0.24f
                val armStart = Offset(r * 0.05f, -r * 0.48f)
                val hiltPos = Offset(r * 0.46f + swing, -r * 0.62f)
                drawLine(ModelInk, armStart, hiltPos, strokeWidth = r * 0.28f, cap = StrokeCap.Round)
                drawLine(skinDark, armStart, hiltPos, strokeWidth = r * 0.18f, cap = StrokeCap.Round)
                val dagger = Path().apply {
                    moveTo(hiltPos.x, hiltPos.y - r * 0.06f)
                    lineTo(hiltPos.x + r * 0.66f, hiltPos.y - r * 0.14f)
                    lineTo(hiltPos.x + r * 0.48f, hiltPos.y + r * 0.16f)
                    lineTo(hiltPos.x, hiltPos.y + r * 0.08f)
                    close()
                }
                drawPath(dagger, color = steel)
                drawPath(dagger, color = ModelInk, style = Stroke(width = outline * 0.8f, join = StrokeJoin.Round))
                drawCircle(color = SovereignGold, radius = r * 0.12f, center = hiltPos)

                // 4. Round wooden buckler on off-hand (front-right flank)
                val bucklerPos = Offset(r * 0.34f - swing * 0.45f, r * 0.58f)
                drawCircle(color = ModelInk, radius = r * 0.40f, center = bucklerPos)
                drawCircle(color = leather, radius = r * 0.33f, center = bucklerPos)
                drawCircle(color = accent, radius = r * 0.33f, center = bucklerPos, style = Stroke(width = outline * 0.9f))
                drawCircle(color = steel, radius = r * 0.12f, center = bucklerPos)

                // 5. Hunched leather tunic torso
                drawOval(
                    color = leatherDark,
                    topLeft = Offset(-r * 0.56f, -r * 0.56f),
                    size = Size(r * 1.00f, r * 1.12f)
                )
                drawOval(
                    color = leather,
                    topLeft = Offset(-r * 0.48f, -r * 0.46f),
                    size = Size(r * 0.84f, r * 0.92f)
                )
                drawOval(
                    color = ModelInk,
                    topLeft = Offset(-r * 0.56f, -r * 0.56f),
                    size = Size(r * 1.00f, r * 1.12f),
                    style = Stroke(width = outline)
                )
                // Faction scarf collar
                drawArc(
                    color = accentHi,
                    startAngle = 115f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(-r * 0.44f, -r * 0.44f),
                    size = Size(r * 0.88f, r * 0.88f),
                    style = Stroke(width = r * 0.18f, cap = StrokeCap.Round)
                )

                // 6. Long pointed goblin ears sticking out on both flanks
                for (earSign in listOf(-1f, 1f)) {
                    val ear = Path().apply {
                        moveTo(r * 0.18f, earSign * r * 0.30f)
                        lineTo(-r * 0.18f, earSign * r * 0.96f)
                        lineTo(-r * 0.08f, earSign * r * 0.24f)
                        close()
                    }
                    drawPath(ear, color = skinDark)
                    drawPath(ear, color = ModelInk, style = Stroke(width = outline * 0.85f, join = StrokeJoin.Round))
                }

                // 7. Hunched goblin head + mischievous glowing amber eyes
                val headCenter = Offset(r * 0.24f, 0f)
                drawCircle(color = ModelInk, radius = r * 0.48f, center = headCenter)
                drawCircle(color = skin, radius = r * 0.40f, center = headCenter)
                drawCircle(color = Color(0xFF86EFAC).copy(alpha = 0.55f), radius = r * 0.20f, center = headCenter - Offset(r * 0.08f, r * 0.08f))
                // Glowing amber eyes looking forward (+X)
                val eyeColor = if (flash) Color.White else Color(0xFFFBBF24)
                val eyeCore = Color(0xFFFEF08A)
                for (eyeSign in listOf(-1f, 1f)) {
                    val eyePos = Offset(headCenter.x + r * 0.20f, eyeSign * r * 0.16f)
                    drawCircle(color = ModelInk, radius = r * 0.12f, center = eyePos)
                    drawCircle(color = eyeColor, radius = r * 0.085f, center = eyePos)
                    drawCircle(color = eyeCore, radius = r * 0.04f, center = eyePos)
                }
            }

            TroopType.IRON_FOOTMAN -> {
                val steelLight = applyTroopTint(Color(0xFFE2E8F0), flash, isSlowed)
                val steelMid = applyTroopTint(Color(0xFF94A3B8), flash, isSlowed)
                val steelDark = applyTroopTint(Color(0xFF475569), flash, isSlowed)
                val gold = applyTroopTint(SovereignGold, flash, isSlowed)
                val goldBright = applyTroopTint(SovereignGoldBright, flash, isSlowed)

                // 1. Marching armored greave boots
                val leftBoot = Offset(-r * 0.18f + stride * r * 0.28f, -r * 0.36f)
                val rightBoot = Offset(-r * 0.18f - stride * r * 0.28f, r * 0.36f)
                drawRoundRect(ModelInk, leftBoot - Offset(r * 0.24f, r * 0.15f), Size(r * 0.48f, r * 0.30f), CornerRadius(3f, 3f))
                drawRoundRect(steelDark, leftBoot - Offset(r * 0.18f, r * 0.10f), Size(r * 0.36f, r * 0.20f), CornerRadius(2f, 2f))
                drawRoundRect(ModelInk, rightBoot - Offset(r * 0.24f, r * 0.15f), Size(r * 0.48f, r * 0.30f), CornerRadius(3f, 3f))
                drawRoundRect(steelDark, rightBoot - Offset(r * 0.18f, r * 0.10f), Size(r * 0.36f, r * 0.20f), CornerRadius(2f, 2f))

                // 2. Short faction surcoat / cloak hem behind armor
                val cape = Path().apply {
                    moveTo(-r * 0.22f, -r * 0.46f)
                    lineTo(-r * 0.86f, -r * 0.36f)
                    lineTo(-r * 0.78f, r * 0.36f)
                    lineTo(-r * 0.22f, r * 0.46f)
                    close()
                }
                drawPath(cape, color = accent)
                drawPath(cape, color = ModelInk, style = Stroke(width = outline * 0.85f, join = StrokeJoin.Round))

                // 3. Thrusting steel broadsword (front-left arm)
                val thrust = stride * r * 0.22f
                val swordBase = Offset(r * 0.28f + thrust, -r * 0.56f)
                val swordTip = Offset(r * 1.18f + thrust, -r * 0.56f)
                val bladePath = Path().apply {
                    moveTo(swordBase.x, swordBase.y - r * 0.11f)
                    lineTo(swordTip.x - r * 0.20f, swordTip.y - r * 0.09f)
                    lineTo(swordTip.x, swordTip.y)
                    lineTo(swordTip.x - r * 0.20f, swordTip.y + r * 0.09f)
                    lineTo(swordBase.x, swordBase.y + r * 0.11f)
                    close()
                }
                drawPath(bladePath, color = ModelInk, style = Stroke(width = outline * 1.5f, join = StrokeJoin.Round))
                drawPath(bladePath, color = steelLight)
                drawLine(Color.White.copy(alpha = 0.85f), swordBase + Offset(r * 0.08f, 0f), swordTip - Offset(r * 0.12f, 0f), strokeWidth = (r * 0.07f).coerceAtLeast(1.0f))
                // Gold crossguard & pommel
                drawLine(ModelInk, Offset(swordBase.x, swordBase.y - r * 0.26f), Offset(swordBase.x, swordBase.y + r * 0.26f), strokeWidth = r * 0.20f, cap = StrokeCap.Round)
                drawLine(gold, Offset(swordBase.x, swordBase.y - r * 0.24f), Offset(swordBase.x, swordBase.y + r * 0.24f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)

                // 4. Gleaming steel breastplate & twin armored pauldrons
                drawOval(
                    color = steelMid,
                    topLeft = Offset(-r * 0.44f, -r * 0.62f),
                    size = Size(r * 0.90f, r * 1.24f)
                )
                drawOval(
                    color = ModelInk,
                    topLeft = Offset(-r * 0.44f, -r * 0.62f),
                    size = Size(r * 0.90f, r * 1.24f),
                    style = Stroke(width = outline)
                )
                for (sideSign in listOf(-1f, 1f)) {
                    val pauldronCenter = Offset(-r * 0.04f, sideSign * r * 0.56f)
                    drawCircle(color = ModelInk, radius = r * 0.34f, center = pauldronCenter)
                    drawCircle(color = steelLight, radius = r * 0.26f, center = pauldronCenter)
                    drawCircle(color = accent, radius = r * 0.12f, center = pauldronCenter)
                }

                // 5. Large heraldic kite/heater shield held defensively forward (+Y / +X)
                val shieldShift = -stride * r * 0.10f
                val shield = Path().apply {
                    moveTo(r * 0.46f + shieldShift, r * 0.04f)
                    lineTo(r * 0.98f + shieldShift, r * 0.20f)
                    lineTo(r * 1.06f + shieldShift, r * 0.52f)
                    lineTo(r * 0.72f + shieldShift, r * 0.84f)
                    lineTo(r * 0.26f + shieldShift, r * 0.72f)
                    lineTo(r * 0.32f + shieldShift, r * 0.26f)
                    close()
                }
                drawPath(shield, color = accent)
                drawPath(shield, color = gold, style = Stroke(width = (r * 0.16f).coerceAtLeast(1.8f), join = StrokeJoin.Round))
                drawPath(shield, color = ModelInk, style = Stroke(width = outline * 0.75f, join = StrokeJoin.Round))
                // Golden heraldic emblem cross in center of shield
                val shC = Offset(r * 0.66f + shieldShift, r * 0.48f)
                drawLine(goldBright, shC - Offset(r * 0.16f, 0f), shC + Offset(r * 0.16f, 0f), strokeWidth = (r * 0.10f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                drawLine(goldBright, shC - Offset(0f, r * 0.16f), shC + Offset(0f, r * 0.16f), strokeWidth = (r * 0.10f).coerceAtLeast(1.3f), cap = StrokeCap.Round)

                // 6. Crested iron knight helm with visor & flowing faction plume
                val helmCenter = Offset(r * 0.10f, 0f)
                drawCircle(color = ModelInk, radius = r * 0.46f, center = helmCenter)
                drawCircle(color = steelLight, radius = r * 0.38f, center = helmCenter)
                // Dark visor slit along front of helm
                drawArc(
                    color = Color(0xFF0F172A),
                    startAngle = -38f,
                    sweepAngle = 76f,
                    useCenter = false,
                    topLeft = Offset(helmCenter.x - r * 0.28f, helmCenter.y - r * 0.28f),
                    size = Size(r * 0.56f, r * 0.56f),
                    style = Stroke(width = (r * 0.11f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                )
                // Sweeping faction crest plume
                val plumeSway = sin(walkPhase * 1.2f) * r * 0.10f
                val plume = Path().apply {
                    moveTo(helmCenter.x + r * 0.18f, 0f)
                    lineTo(helmCenter.x - r * 0.22f, -r * 0.15f)
                    lineTo(helmCenter.x - r * 0.72f, plumeSway)
                    lineTo(helmCenter.x - r * 0.22f, r * 0.15f)
                    close()
                }
                drawPath(plume, color = accent)
                drawPath(plume, color = ModelInk, style = Stroke(width = outline * 0.7f, join = StrokeJoin.Round))
                drawLine(accentHi, Offset(helmCenter.x + r * 0.08f, 0f), Offset(helmCenter.x - r * 0.46f, plumeSway * 0.7f), strokeWidth = (r * 0.08f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
            }

            TroopType.WOLF_RIDER -> {
                val furDark = applyTroopTint(Color(0xFF334155), flash, isSlowed)
                val furMid = applyTroopTint(Color(0xFF64748B), flash, isSlowed)
                val furLight = applyTroopTint(Color(0xFFCBD5E1), flash, isSlowed)
                val armor = applyTroopTint(Color(0xFFE2E8F0), flash, isSlowed)

                // 1. Wagging bushy wolf tail at stern (-X)
                val tailWag = sin(walkPhase * 1.5f) * r * 0.26f
                val tail = Path().apply {
                    moveTo(-r * 0.72f, -r * 0.14f)
                    lineTo(-r * 1.26f, tailWag)
                    lineTo(-r * 0.72f, r * 0.16f)
                    close()
                }
                drawPath(tail, color = furMid)
                drawPath(tail, color = ModelInk, style = Stroke(width = outline * 0.8f, join = StrokeJoin.Round))
                drawCircle(color = furLight, radius = r * 0.11f, center = Offset(-r * 1.12f, tailWag * 0.85f))

                // 2. Bounding lupine front & rear paws (galloping animation!)
                val frontGallop = sin(walkPhase) * r * 0.30f
                val rearGallop = sin(walkPhase + 2.4f) * r * 0.28f
                val paws = listOf(
                    Offset(r * 0.56f + frontGallop, -r * 0.46f),
                    Offset(r * 0.52f + frontGallop * 0.85f, r * 0.46f),
                    Offset(-r * 0.56f + rearGallop, -r * 0.46f),
                    Offset(-r * 0.52f + rearGallop * 0.85f, r * 0.46f)
                )
                paws.forEach { paw ->
                    drawOval(color = ModelInk, topLeft = paw - Offset(r * 0.26f, r * 0.14f), size = Size(r * 0.52f, r * 0.28f))
                    drawOval(color = furDark, topLeft = paw - Offset(r * 0.20f, r * 0.10f), size = Size(r * 0.40f, r * 0.20f))
                }

                // 3. Sleek furred lupine torso + shaggy neck mane/ruff
                val body = Path().apply {
                    moveTo(r * 0.74f, 0f)
                    lineTo(r * 0.42f, -r * 0.44f)
                    lineTo(-r * 0.42f, -r * 0.42f)
                    lineTo(-r * 0.82f, -r * 0.20f)
                    lineTo(-r * 0.82f, r * 0.20f)
                    lineTo(-r * 0.42f, r * 0.42f)
                    lineTo(r * 0.42f, r * 0.44f)
                    close()
                }
                drawPath(body, color = furMid)
                drawPath(body, color = ModelInk, style = Stroke(width = outline, join = StrokeJoin.Round))
                // Shaggy neck ruff / mane spikes behind head
                val mane = Path().apply {
                    moveTo(r * 0.72f, 0f)
                    lineTo(r * 0.48f, -r * 0.52f)
                    lineTo(r * 0.30f, -r * 0.34f)
                    lineTo(r * 0.18f, -r * 0.48f)
                    lineTo(r * 0.12f, 0f)
                    lineTo(r * 0.18f, r * 0.48f)
                    lineTo(r * 0.30f, r * 0.34f)
                    lineTo(r * 0.48f, r * 0.52f)
                    close()
                }
                drawPath(mane, color = furLight)
                drawPath(mane, color = ModelInk, style = Stroke(width = outline * 0.75f, join = StrokeJoin.Round))

                // 4. Pointed wolf snout, swept ears & fierce glowing eyes
                val wolfHead = Path().apply {
                    moveTo(r * 1.18f, 0f)
                    lineTo(r * 0.78f, -r * 0.26f)
                    lineTo(r * 0.48f, -r * 0.28f)
                    lineTo(r * 0.48f, r * 0.28f)
                    lineTo(r * 0.78f, r * 0.26f)
                    close()
                }
                drawPath(wolfHead, color = furMid)
                drawPath(wolfHead, color = ModelInk, style = Stroke(width = outline * 0.85f, join = StrokeJoin.Round))
                // Dark snout nose tip
                drawCircle(color = ModelInk, radius = r * 0.09f, center = Offset(r * 1.13f, 0f))
                // Swept triangular wolf ears
                for (earSign in listOf(-1f, 1f)) {
                    val ear = Path().apply {
                        moveTo(r * 0.66f, earSign * r * 0.20f)
                        lineTo(r * 0.36f, earSign * r * 0.52f)
                        lineTo(r * 0.50f, earSign * r * 0.16f)
                        close()
                    }
                    drawPath(ear, color = furDark)
                    drawPath(ear, color = ModelInk, style = Stroke(width = outline * 0.7f, join = StrokeJoin.Round))
                }
                // Glowing fierce wolf eyes
                val wolfEye = if (flash) Color.White else Color(0xFFFDE047)
                drawCircle(color = wolfEye, radius = r * 0.075f, center = Offset(r * 0.80f, -r * 0.12f))
                drawCircle(color = wolfEye, radius = r * 0.075f, center = Offset(r * 0.80f, r * 0.12f))

                // 5. Armored cavalry rider astride with faction saddlecloth
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(-r * 0.44f, -r * 0.40f),
                    size = Size(r * 0.58f, r * 0.80f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = ModelInk,
                    topLeft = Offset(-r * 0.44f, -r * 0.40f),
                    size = Size(r * 0.58f, r * 0.80f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = outline * 0.75f)
                )
                // Rider armored shoulders & cavalry helm
                val riderCenter = Offset(-r * 0.12f, 0f)
                drawOval(color = furDark, topLeft = riderCenter - Offset(r * 0.24f, r * 0.36f), size = Size(r * 0.48f, r * 0.72f))
                drawCircle(color = ModelInk, radius = r * 0.30f, center = riderCenter)
                drawCircle(color = armor, radius = r * 0.23f, center = riderCenter)
                drawCircle(color = accentHi, radius = r * 0.10f, center = riderCenter - Offset(r * 0.08f, 0f))

                // 6. Leveled cavalry lance with fluttering faction pennant
                val lanceY = -r * 0.44f
                val lanceStart = Offset(-r * 0.42f, lanceY)
                val lanceTip = Offset(r * 1.32f, lanceY)
                drawLine(ModelInk, lanceStart, lanceTip, strokeWidth = (r * 0.19f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                drawLine(Color(0xFF92400E), lanceStart, Offset(r * 0.98f, lanceY), strokeWidth = (r * 0.11f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                // Steel lance tip
                val spearhead = Path().apply {
                    moveTo(r * 0.94f, lanceY - r * 0.10f)
                    lineTo(lanceTip.x, lanceY)
                    lineTo(r * 0.94f, lanceY + r * 0.10f)
                    close()
                }
                drawPath(spearhead, color = armor)
                // Fluttering faction pennant tied behind spearhead
                val pennantWave = sin(walkPhase * 1.8f) * r * 0.12f
                val pennant = Path().apply {
                    moveTo(r * 0.92f, lanceY)
                    lineTo(r * 0.46f, lanceY - r * 0.28f + pennantWave)
                    lineTo(r * 0.62f, lanceY - r * 0.04f + pennantWave * 0.5f)
                    close()
                }
                drawPath(pennant, color = accent)
                drawPath(pennant, color = SovereignGoldBright, style = Stroke(width = (r * 0.055f).coerceAtLeast(0.9f), join = StrokeJoin.Round))
            }

            TroopType.RUNE_GOLEM -> {
                val basaltDark = applyTroopTint(Color(0xFF374151), flash, isSlowed)
                val basaltMid = applyTroopTint(Color(0xFF525B6B), flash, isSlowed)
                val basaltLight = applyTroopTint(Color(0xFF818B9C), flash, isSlowed)
                val runeViolet = applyTroopTint(ArcaneViolet, flash, isSlowed)
                val runeCyan = applyTroopTint(FrostCyan, flash, isSlowed)

                // 1. Lumbering heavy polygonal stone feet
                val footShift = stride * r * 0.22f
                for (sideSign in listOf(-1f, 1f)) {
                    val fx = -r * 0.14f + sideSign * footShift
                    val fy = sideSign * r * 0.46f
                    drawRegularPolygon(Offset(fx, fy), r * 0.28f, 6, 0.2f, basaltDark)
                    drawRegularPolygon(Offset(fx, fy), r * 0.28f, 6, 0.2f, ModelInk, strokeWidth = outline * 0.8f)
                }

                // 2. Articulated counter-swinging heavy basalt gauntlets
                val armSwing = stride * r * 0.30f
                val leftFist = Offset(r * 0.34f + armSwing, -r * 0.78f)
                val rightFist = Offset(r * 0.34f - armSwing, r * 0.78f)
                for ((fistPos, sideSign) in listOf(leftFist to -1f, rightFist to 1f)) {
                    // Thick articulated stone forearm connecting shoulder to gauntlet
                    val shoulder = Offset(-r * 0.06f, sideSign * r * 0.54f)
                    drawLine(ModelInk, shoulder, fistPos, strokeWidth = r * 0.44f, cap = StrokeCap.Round)
                    drawLine(basaltDark, shoulder, fistPos, strokeWidth = r * 0.32f, cap = StrokeCap.Round)
                    // Heavy polygonal basalt boulder gauntlet
                    drawRegularPolygon(fistPos, r * 0.38f, 6, 0.35f * sideSign, basaltMid)
                    drawRegularPolygon(fistPos - Offset(r * 0.06f, r * 0.06f), r * 0.20f, 5, 0f, basaltLight)
                    drawRegularPolygon(fistPos, r * 0.38f, 6, 0.35f * sideSign, ModelInk, strokeWidth = outline * 0.9f)
                    // Glowing runic fissure across knuckles
                    drawLine(
                        color = runeCyan,
                        start = fistPos + Offset(r * 0.08f, -r * 0.14f),
                        end = fistPos + Offset(r * 0.14f, r * 0.14f),
                        strokeWidth = (r * 0.09f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round
                    )
                }

                // 3. Broad hulking polygonal basalt torso & boulder shoulders
                val torso = Path().apply {
                    moveTo(r * 0.62f, -r * 0.38f)
                    lineTo(r * 0.62f, r * 0.38f)
                    lineTo(r * 0.16f, r * 0.74f)
                    lineTo(-r * 0.56f, r * 0.62f)
                    lineTo(-r * 0.76f, 0f)
                    lineTo(-r * 0.56f, -r * 0.62f)
                    lineTo(r * 0.16f, -r * 0.74f)
                    close()
                }
                drawPath(torso, color = basaltMid)
                drawPath(torso, color = ModelInk, style = Stroke(width = outline * 1.1f, join = StrokeJoin.Round))

                // Massive articulated boulder shoulder pauldrons with faction trim runes
                for (sideSign in listOf(-1f, 1f)) {
                    val sc = Offset(-r * 0.04f, sideSign * r * 0.58f)
                    drawRegularPolygon(sc, r * 0.36f, 6, 0.4f, basaltLight)
                    drawRegularPolygon(sc, r * 0.36f, 6, 0.4f, ModelInk, strokeWidth = outline * 0.9f)
                    drawCircle(color = accent, radius = r * 0.12f, center = sc)
                }

                // 4. Cracked violet-cyan glowing runic core & radiating chest fissures
                val coreCenter = Offset(-r * 0.12f, 0f)
                val fissureStroke = (r * 0.10f).coerceAtLeast(1.4f)
                for (aDeg in listOf(-140f, -55f, 55f, 140f)) {
                    val aRad = Math.toRadians(aDeg.toDouble()).toFloat()
                    drawLine(
                        color = runeViolet.copy(alpha = 0.88f),
                        start = coreCenter,
                        end = coreCenter + Offset(cos(aRad) * r * 0.54f, sin(aRad) * r * 0.54f),
                        strokeWidth = fissureStroke,
                        cap = StrokeCap.Round
                    )
                }
                drawRegularPolygon(coreCenter, r * 0.36f, 6, 0f, runeViolet)
                drawRegularPolygon(coreCenter, r * 0.24f, 6, (PI / 6.0).toFloat(), runeCyan)
                drawCircle(color = Color(0xFFF5F3FF), radius = r * 0.12f, center = coreCenter)

                // 5. Carved rune-eyed stone monolith head
                val headCenter = Offset(r * 0.42f, 0f)
                drawRegularPolygon(headCenter, r * 0.36f, 6, (PI / 6.0).toFloat(), basaltLight)
                drawRegularPolygon(headCenter, r * 0.36f, 6, (PI / 6.0).toFloat(), ModelInk, strokeWidth = outline * 0.95f)
                // Glowing cyan-violet carved rune eyes
                for (eyeSign in listOf(-1f, 1f)) {
                    val eyePos = Offset(headCenter.x + r * 0.14f, eyeSign * r * 0.13f)
                    drawCircle(color = ModelInk, radius = r * 0.10f, center = eyePos)
                    drawCircle(color = runeCyan, radius = r * 0.072f, center = eyePos)
                    drawCircle(color = Color.White, radius = r * 0.032f, center = eyePos)
                }
            }

            TroopType.SIEGE_RAM -> {
                val oakDark = applyTroopTint(Color(0xFF6B3410), flash, isSlowed)
                val oakLight = applyTroopTint(Color(0xFF9A4E1A), flash, isSlowed)
                val ironDark = applyTroopTint(Color(0xFF1E293B), flash, isSlowed)
                val ironMid = applyTroopTint(Color(0xFF475569), flash, isSlowed)
                val ironLight = applyTroopTint(Color(0xFFCBD5E1), flash, isSlowed)
                val bronze = applyTroopTint(SovereignGold, flash, isSlowed)
                val bronzeBright = applyTroopTint(SovereignGoldBright, flash, isSlowed)

                // 1. Heavy iron axles & 4 spoked iron wheels visibly rotating with walkPhase!
                val axleXs = listOf(-r * 0.48f, r * 0.38f)
                val wheelW = r * 0.48f
                val wheelH = r * 0.25f
                for (ax in axleXs) {
                    // Iron cross axle beam
                    drawLine(
                        color = ironDark,
                        start = Offset(ax, -r * 0.88f),
                        end = Offset(ax, r * 0.88f),
                        strokeWidth = (r * 0.16f).coerceAtLeast(2.0f),
                        cap = StrokeCap.Round
                    )
                    for (sideSign in listOf(-1f, 1f)) {
                        val wy = sideSign * r * 0.78f
                        val wTopLeft = Offset(ax - wheelW * 0.5f, wy - wheelH * 0.5f)
                        val wCorner = CornerRadius(wheelH * 0.38f, wheelH * 0.38f)
                        // Iron-banded wheel tire
                        drawRoundRect(ModelInk, wTopLeft - Offset(1.2f, 1.2f), Size(wheelW + 2.4f, wheelH + 2.4f), wCorner)
                        drawRoundRect(ironDark, wTopLeft, Size(wheelW, wheelH), wCorner)
                        drawRoundRect(
                            color = oakDark,
                            topLeft = Offset(wTopLeft.x + wheelW * 0.10f, wTopLeft.y + wheelH * 0.18f),
                            size = Size(wheelW * 0.80f, wheelH * 0.64f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                        // Turning iron wheel spokes rolling across the wheel face with walkPhase!
                        for (k in 0 until 4) {
                            val spokeAngle = walkPhase * 1.8f + k * (PI.toFloat() * 0.5f)
                            if (cos(spokeAngle) >= -0.15f) {
                                val sx = ax + sin(spokeAngle) * (wheelW * 0.38f)
                                drawLine(
                                    color = ironLight,
                                    start = Offset(sx, wy - wheelH * 0.42f),
                                    end = Offset(sx, wy + wheelH * 0.42f),
                                    strokeWidth = (r * 0.065f).coerceAtLeast(1.1f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        // Outer iron axle hub cap
                        drawCircle(color = ironLight, radius = r * 0.07f, center = Offset(ax, wy + sideSign * wheelH * 0.44f))
                    }
                }

                // 2. Heavy battering ram timber log & gleaming bronze/iron horned ram-head protruding forward (+X)
                val ramSwing = sin(walkPhase * 0.9f) * r * 0.07f
                val ramStart = Offset(r * 0.46f, 0f)
                val ramEnd = Offset(r * 1.18f + ramSwing, 0f)
                drawLine(ModelInk, ramStart, ramEnd, strokeWidth = r * 0.38f, cap = StrokeCap.Round)
                drawLine(oakDark, ramStart, ramEnd - Offset(r * 0.12f, 0f), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
                // Swept curved bronze/iron ram horns
                for (hornSign in listOf(-1f, 1f)) {
                    val horn = Path().apply {
                        moveTo(ramEnd.x - r * 0.08f, hornSign * r * 0.12f)
                        lineTo(ramEnd.x - r * 0.02f, hornSign * r * 0.42f)
                        lineTo(ramEnd.x - r * 0.28f, hornSign * r * 0.36f)
                        lineTo(ramEnd.x - r * 0.18f, hornSign * r * 0.16f)
                        close()
                    }
                    drawPath(horn, color = ironLight)
                    drawPath(horn, color = ModelInk, style = Stroke(width = outline * 0.7f, join = StrokeJoin.Round))
                }
                // Cast bronze ram-head snout cap
                val ramHead = Path().apply {
                    moveTo(ramEnd.x + r * 0.16f, 0f)
                    lineTo(ramEnd.x - r * 0.06f, -r * 0.22f)
                    lineTo(ramEnd.x - r * 0.24f, -r * 0.16f)
                    lineTo(ramEnd.x - r * 0.24f, r * 0.16f)
                    lineTo(ramEnd.x - r * 0.06f, r * 0.22f)
                    close()
                }
                drawPath(ramHead, color = bronze)
                drawPath(ramHead, color = ModelInk, style = Stroke(width = outline * 0.8f, join = StrokeJoin.Round))
                drawCircle(color = bronzeBright, radius = r * 0.08f, center = Offset(ramEnd.x + r * 0.02f, 0f))

                // 3. Pitched iron-plated oak roof canopy with beam ribs & metallic rivets
                val hullLeft = -r * 0.88f
                val hullTop = -r * 0.66f
                val hullW = r * 1.62f
                val hullH = r * 1.32f
                val hullCorner = CornerRadius(r * 0.18f, r * 0.18f)

                // Lower/upper pitched roof slopes (two-tone 3D ridge shading)
                drawRoundRect(oakDark, Offset(hullLeft, hullTop), Size(hullW, hullH), hullCorner)
                drawRoundRect(
                    color = oakLight,
                    topLeft = Offset(hullLeft + 1f, hullTop + 1f),
                    size = Size(hullW - 2f, hullH * 0.50f),
                    cornerRadius = hullCorner
                )
                // Faction heraldic side-plates along eaves
                drawRect(accent, Offset(hullLeft + r * 0.20f, hullTop + r * 0.05f), Size(hullW - r * 0.40f, r * 0.14f))
                drawRect(accent, Offset(hullLeft + r * 0.20f, hullTop + hullH - r * 0.19f), Size(hullW - r * 0.40f, r * 0.14f))

                // 3 heavy iron cross-beam reinforcement ribs + gleaming rivets
                val ribXs = listOf(-r * 0.60f, -r * 0.08f, r * 0.44f)
                for (rx in ribXs) {
                    drawLine(
                        color = ironDark,
                        start = Offset(rx, hullTop + 2f),
                        end = Offset(rx, hullTop + hullH - 2f),
                        strokeWidth = (r * 0.16f).coerceAtLeast(2.0f)
                    )
                    drawLine(
                        color = ironMid,
                        start = Offset(rx, hullTop + 3f),
                        end = Offset(rx, hullTop + hullH - 3f),
                        strokeWidth = (r * 0.08f).coerceAtLeast(1.1f)
                    )
                    // Metallic rivets along each iron strap
                    for (ry in listOf(-r * 0.42f, 0f, r * 0.42f)) {
                        drawCircle(color = ironLight, radius = (r * 0.055f).coerceAtLeast(0.9f), center = Offset(rx, ry))
                    }
                }
                // Central armored iron roof ridge spine
                drawLine(
                    color = ironDark,
                    start = Offset(hullLeft + 2f, 0f),
                    end = Offset(hullLeft + hullW - 2f, 0f),
                    strokeWidth = (r * 0.18f).coerceAtLeast(2.2f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = ironLight,
                    start = Offset(hullLeft + 4f, 0f),
                    end = Offset(hullLeft + hullW - 4f, 0f),
                    strokeWidth = (r * 0.07f).coerceAtLeast(1.0f),
                    cap = StrokeCap.Round
                )
                // Crisp outer ink outline around roof canopy
                drawRoundRect(
                    color = ModelInk,
                    topLeft = Offset(hullLeft, hullTop),
                    size = Size(hullW, hullH),
                    cornerRadius = hullCorner,
                    style = Stroke(width = outline * 1.05f)
                )

                // 4. Twin fluttering faction banners mounted at the stern (-X)
                val bannerWave = sin(walkPhase * 1.6f) * r * 0.14f
                for (sideSign in listOf(-1f, 1f)) {
                    val polePos = Offset(-r * 0.80f, sideSign * r * 0.48f)
                    val flag = Path().apply {
                        moveTo(polePos.x, polePos.y - r * 0.11f)
                        lineTo(polePos.x - r * 0.52f, polePos.y - r * 0.14f + bannerWave * sideSign)
                        lineTo(polePos.x - r * 0.36f, polePos.y + bannerWave * 0.5f * sideSign)
                        lineTo(polePos.x - r * 0.52f, polePos.y + r * 0.14f + bannerWave * sideSign)
                        lineTo(polePos.x, polePos.y + r * 0.11f)
                        close()
                    }
                    drawPath(flag, color = accent)
                    drawPath(flag, color = bronzeBright, style = Stroke(width = (r * 0.055f).coerceAtLeast(0.9f), join = StrokeJoin.Round))
                    drawCircle(color = ModelInk, radius = r * 0.10f, center = polePos)
                    drawCircle(color = bronzeBright, radius = r * 0.065f, center = polePos)
                }
            }
        }
    }
}

private fun DrawScope.drawProjectile(proj: ProjectileEntity) {
    val p = toPx(proj.current)
    val unit = min(size.width, size.height)
    val tier = proj.towerLevel.coerceIn(1, TowerType.MAX_LEVEL)
    when (proj.sourceTowerType) {
        TowerType.ARCHER -> {
            val prev = toPx(proj.from)
            val dx = p.x - prev.x
            val dy = p.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            val tailLen = unit * (0.042f + tier * 0.008f)
            val tail = Offset(p.x - ux * tailLen, p.y - uy * tailLen)
            if (tier >= 4) {
                // Radiant azure-gold royal ballista spear trail
                drawLine(
                    color = FrostCyan.copy(alpha = 0.60f),
                    start = Offset(p.x - ux * tailLen * 1.35f, p.y - uy * tailLen * 1.35f),
                    end = p,
                    strokeWidth = 6.2f,
                    cap = StrokeCap.Round
                )
            } else if (tier >= 3) {
                drawLine(
                    color = SovereignGold.copy(alpha = 0.45f),
                    start = Offset(p.x - ux * tailLen * 1.18f, p.y - uy * tailLen * 1.18f),
                    end = p,
                    strokeWidth = 5.0f,
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = if (tier >= 4) Color(0xFFFFFBEB) else SovereignGoldBright,
                start = tail,
                end = p,
                strokeWidth = 3.2f + tier * 0.45f,
                cap = StrokeCap.Round
            )
            if (tier >= 2) {
                drawCircle(
                    color = if (tier >= 4) FrostCyan else Color.White,
                    radius = unit * (0.010f + tier * 0.002f),
                    center = p
                )
            }
        }

        TowerType.ARCANE -> {
            val outerR = unit * (0.032f + tier * 0.005f)
            drawCircle(color = ArcaneViolet.copy(alpha = 0.42f + tier * 0.05f), radius = outerR, center = p)
            if (tier >= 3) {
                drawCircle(
                    color = SovereignGoldBright.copy(alpha = if (tier >= 4) 0.90f else 0.60f),
                    radius = outerR * 0.85f,
                    center = p,
                    style = Stroke(width = if (tier >= 4) 2.4f else 1.6f)
                )
            }
            drawCircle(
                color = if (tier >= 4) Color(0xFFFEF08A) else Color(0xFFF3E8FF),
                radius = unit * (0.016f + tier * 0.0025f),
                center = p
            )
        }

        TowerType.BOMBARD -> {
            val shellR = unit * (0.023f + tier * 0.004f)
            drawCircle(
                color = (if (tier >= 4) SovereignGoldBright else BombardEmber).copy(alpha = 0.48f + tier * 0.07f),
                radius = shellR * 1.55f,
                center = p
            )
            drawCircle(
                color = if (tier >= 4) BombardEmber else Color(0xFF1E293B),
                radius = shellR,
                center = p
            )
            if (tier >= 2) {
                drawCircle(
                    color = if (tier >= 4) Color(0xFFFFFBEB) else SovereignGoldBright,
                    radius = shellR * (0.35f + tier * 0.07f),
                    center = p
                )
            }
        }

        TowerType.FROST -> {
            drawCircle(color = FrostCyan, radius = unit * (0.020f + tier * 0.003f), center = p)
        }

        TowerType.PYRE -> {
            val prev = toPx(proj.from)
            val dx = p.x - prev.x
            val dy = p.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            val orbR = unit * (0.024f + tier * 0.004f)
            val wakeLen = unit * (0.048f + tier * 0.010f)
            // Blazing alchemical ember wake
            drawLine(
                color = PyreFlame.copy(alpha = 0.72f),
                start = Offset(p.x - ux * wakeLen, p.y - uy * wakeLen),
                end = p,
                strokeWidth = orbR * 1.35f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = PyreEmberGlow.copy(alpha = 0.88f),
                start = Offset(p.x - ux * wakeLen * 0.55f, p.y - uy * wakeLen * 0.55f),
                end = p,
                strokeWidth = orbR * 0.65f,
                cap = StrokeCap.Round
            )
            drawCircle(color = PyreFlame.copy(alpha = 0.50f), radius = orbR * 1.65f, center = p)
            drawCircle(color = PyreFlame, radius = orbR, center = p)
            drawCircle(color = PyreEmberGlow, radius = orbR * 0.68f, center = p)
            drawCircle(color = Color(0xFFFFFBEB), radius = orbR * 0.34f, center = p)
        }
    }
}

private fun DrawScope.drawVisualEffect(effect: VisualEffect, isPlayer: Boolean, textPaint: Paint) {
    val p = toPx(effect.position)
    val t = effect.normalizedProgress
    val alpha = (1f - t).coerceIn(0f, 1f)
    val unit = min(size.width, size.height)

    when (effect.kind) {
        EffectKind.ARROW_HIT -> {
            val radius = unit * effect.radius * (0.65f + t * 0.95f)
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.75f),
                radius = radius,
                center = p,
                style = Stroke(width = 2.4f)
            )
            // Crisp radial impact sparks
            val inner = radius * 0.45f
            val outer = radius * 1.25f
            for (i in 0 until 4) {
                val angle = (Math.PI / 4.0 + i * Math.PI / 2.0).toFloat()
                val cosA = cos(angle)
                val sinA = sin(angle)
                drawLine(
                    color = Color.White.copy(alpha = alpha * 0.85f),
                    start = Offset(p.x + cosA * inner, p.y + sinA * inner),
                    end = Offset(p.x + cosA * outer, p.y + sinA * outer),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }

        EffectKind.ARCANE_CHAIN -> {
            val end = effect.secondaryPosition?.let { toPx(it) } ?: return
            val dx = end.x - p.x
            val dy = end.y - p.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / dist
            val ny = dx / dist
            val sign = if ((effect.id and 1L) == 0L) 1f else -1f
            val jitter = min(unit * 0.032f, dist * 0.16f) * sign

            val mid1 = Offset(p.x + dx * 0.34f + nx * jitter, p.y + dy * 0.34f + ny * jitter)
            val mid2 = Offset(p.x + dx * 0.68f - nx * jitter * 0.85f, p.y + dy * 0.68f - ny * jitter * 0.85f)
            val boltPath = Path().apply {
                moveTo(p.x, p.y)
                lineTo(mid1.x, mid1.y)
                lineTo(mid2.x, mid2.y)
                lineTo(end.x, end.y)
            }

            drawPath(
                path = boltPath,
                color = ArcaneViolet.copy(alpha = alpha * 0.95f),
                style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = boltPath,
                color = Color(0xFFF3E8FF).copy(alpha = alpha),
                style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                color = ArcaneViolet.copy(alpha = alpha * 0.55f),
                radius = unit * 0.038f * (1f - t * 0.4f),
                center = end
            )
        }

        EffectKind.FROST_NOVA -> {
            val expand = 0.28f + 0.72f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)

            drawOval(
                color = FrostCyan.copy(alpha = alpha * 0.22f),
                topLeft = topLeft,
                size = ovalSize
            )
            drawOval(
                color = Color(0xFFBAE6FD).copy(alpha = alpha * 0.9f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = 3f)
            )
            val innerScale = 0.72f
            drawOval(
                color = FrostCyan.copy(alpha = alpha * 0.55f),
                topLeft = Offset(p.x - rx * innerScale, p.y - ry * innerScale),
                size = Size(rx * 2f * innerScale, ry * 2f * innerScale),
                style = Stroke(
                    width = 1.8f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )
            // 6 subtle radial frost crystal spokes inside expanding nova
            for (k in 0 until 6) {
                val angle = (k * Math.PI / 3.0).toFloat()
                val cosA = cos(angle)
                val sinA = sin(angle)
                drawLine(
                    color = Color(0xFFE0F2FE).copy(alpha = alpha * 0.65f),
                    start = Offset(p.x + cosA * rx * 0.35f, p.y + sinA * ry * 0.35f),
                    end = Offset(p.x + cosA * rx * 0.92f, p.y + sinA * ry * 0.92f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }

        EffectKind.BOMBARD_BLAST -> {
            val expand = 0.34f + 0.66f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)

            drawOval(
                color = BombardEmber.copy(alpha = alpha * 0.38f),
                topLeft = topLeft,
                size = ovalSize
            )
            drawOval(
                color = BombardEmber.copy(alpha = alpha * 0.85f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = 3f)
            )
            drawOval(
                color = SovereignGoldBright.copy(alpha = alpha * 0.92f),
                topLeft = Offset(p.x - rx * 0.62f, p.y - ry * 0.62f),
                size = Size(rx * 1.24f, ry * 1.24f),
                style = Stroke(width = 2.6f)
            )
            val coreAlpha = (1f - t * 2.1f).coerceIn(0f, 1f)
            if (coreAlpha > 0.01f) {
                drawOval(
                    color = Color(0xFFFFFBEB).copy(alpha = coreAlpha * 0.75f),
                    topLeft = Offset(p.x - rx * 0.34f, p.y - ry * 0.34f),
                    size = Size(rx * 0.68f, ry * 0.68f)
                )
            }
        }

        EffectKind.TOWER_UPGRADE -> {
            val burstR = unit * (0.065f + t * 0.145f)
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.28f),
                radius = burstR,
                center = p
            )
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.92f),
                radius = burstR,
                center = p,
                style = Stroke(width = 3.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.75f),
                radius = burstR * 0.68f,
                center = p,
                style = Stroke(width = 2.0f)
            )
            // 8 golden radial construction rays
            for (k in 0 until 8) {
                val angle = (k * Math.PI / 4.0 + t * 0.35).toFloat()
                val cosA = cos(angle)
                val sinA = sin(angle)
                drawLine(
                    color = Color(0xFFFEF08A).copy(alpha = alpha * 0.85f),
                    start = Offset(p.x + cosA * burstR * 0.45f, p.y + sinA * burstR * 0.45f),
                    end = Offset(p.x + cosA * burstR * 1.18f, p.y + sinA * burstR * 1.18f),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }
            val label = effect.label
            if (label != null) {
                drawClampedFloatingText(
                    text = label,
                    desiredX = p.x,
                    desiredBaselineY = p.y - unit * (0.09f + t * 0.12f),
                    textColor = SovereignGoldBright,
                    alpha = alpha,
                    textSizePx = (unit * 0.064f).coerceIn(22f, 36f),
                    unit = unit,
                    textPaint = textPaint
                )
            }
        }

        EffectKind.PYRE_FLARE -> {
            val expand = 0.30f + 0.70f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)

            drawOval(
                color = PyreFlame.copy(alpha = alpha * 0.34f),
                topLeft = topLeft,
                size = ovalSize
            )
            drawOval(
                color = PyreEmberGlow.copy(alpha = alpha * 0.90f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = 2.8f)
            )
            // 6 rising alchemical flame sparks
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + t * 0.85).toFloat()
                val sx = p.x + cos(a) * rx * 0.78f
                val sy = p.y + sin(a) * ry * 0.78f - t * unit * 0.045f
                drawCircle(
                    color = PyreEmberGlow.copy(alpha = alpha * 0.92f),
                    radius = (unit * 0.015f * (1f - t * 0.45f)).coerceAtLeast(1.8f),
                    center = Offset(sx, sy)
                )
            }
        }

        EffectKind.OVERCHARGE_PULSE -> {
            val pulseR = unit * (0.12f + t * 0.75f)
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.20f),
                radius = pulseR,
                center = p
            )
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.92f),
                radius = pulseR,
                center = p,
                style = Stroke(width = 3.8f)
            )
            drawCircle(
                color = FrostCyan.copy(alpha = alpha * 0.78f),
                radius = pulseR * 0.76f,
                center = p,
                style = Stroke(
                    width = 2.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
            )
            for (k in 0 until 8) {
                val a = (k * PI / 4.0 + t * 0.4).toFloat()
                val inner = pulseR * 0.55f
                val outer = pulseR * 1.08f
                drawLine(
                    color = Color(0xFFFFFBEB).copy(alpha = alpha * 0.85f),
                    start = Offset(p.x + cos(a) * inner, p.y + sin(a) * inner),
                    end = Offset(p.x + cos(a) * outer, p.y + sin(a) * outer),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }
            val label = effect.label ?: "OVERCHARGE!"
            drawClampedFloatingText(
                text = label,
                desiredX = p.x,
                desiredBaselineY = p.y - unit * (0.10f + t * 0.14f),
                textColor = SovereignGoldBright,
                alpha = alpha,
                textSizePx = (unit * 0.072f).coerceIn(24f, 40f),
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.WAR_CRY_BURST -> {
            val cryColor = if (isPlayer) CrimsonBanner else RoyalAzure
            val cryGlow = if (isPlayer) CrimsonGlow else RoyalAzureGlow
            val rippleR = unit * (0.10f + t * 0.55f)
            drawCircle(
                color = cryColor.copy(alpha = alpha * 0.22f),
                radius = rippleR,
                center = p
            )
            drawCircle(
                color = cryGlow.copy(alpha = alpha * 0.92f),
                radius = rippleR,
                center = p,
                style = Stroke(width = 3.6f)
            )
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.82f),
                radius = rippleR * 0.66f,
                center = p,
                style = Stroke(width = 2.4f)
            )
            val label = effect.label ?: "WAR CRY!"
            drawClampedFloatingText(
                text = label,
                desiredX = p.x,
                desiredBaselineY = p.y - unit * (0.09f + t * 0.14f),
                textColor = cryGlow,
                alpha = alpha,
                textSizePx = (unit * 0.070f).coerceIn(24f, 38f),
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.DEATH_BURST -> {
            val spread = unit * (0.015f + t * 0.075f)
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + (effect.id % 5L) * 0.21).toFloat()
                val px = p.x + cos(a) * spread
                val py = p.y + sin(a) * spread - t * unit * 0.018f
                val dotR = (unit * 0.015f * (1f - t * 0.65f)).coerceAtLeast(1.4f)
                drawCircle(
                    color = (if (k % 2 == 0) ParchmentInk else SovereignGoldBright).copy(alpha = alpha * 0.85f),
                    radius = dotR,
                    center = Offset(px, py)
                )
            }
        }

        EffectKind.INCOME_PAYOUT -> {
            val rawLabel = effect.label ?: return
            val text = if (rawLabel.contains("Drop", ignoreCase = true)) rawLabel else "$rawLabel Drop"
            val desiredY = p.y - (t * unit * 0.14f)
            drawIncomePayoutBadge(
                text = text,
                desiredCenterX = p.x,
                desiredCenterY = desiredY,
                alpha = alpha,
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.KILL_BOUNTY -> {
            drawBountyPop(
                position = p,
                label = effect.label,
                t = t,
                alpha = alpha,
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.GOLD_BOUNTY -> {
            drawBountyPop(
                position = p,
                label = effect.label,
                t = t,
                alpha = alpha,
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.SELL_REFUND -> {
            // Expanding warm parchment-gold refund ring at cleared plot
            drawCircle(
                color = RefundParchmentGold.copy(alpha = alpha * 0.55f),
                radius = unit * (0.045f + t * 0.055f),
                center = p,
                style = Stroke(width = 2.4f)
            )
            val text = effect.label ?: return
            val floatY = p.y - (t * unit * 0.14f)
            drawClampedFloatingText(
                text = text,
                desiredX = p.x,
                desiredBaselineY = floatY,
                textColor = RefundParchmentGold,
                alpha = alpha,
                textSizePx = (unit * 0.066f).coerceIn(22f, 34f),
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.ECO_GAIN -> {
            val text = effect.label ?: return
            val floatY = p.y - (t * unit * 0.15f)
            // Subtle emerald pulse ring at origin
            drawCircle(
                color = EmeraldEco.copy(alpha = alpha * 0.45f),
                radius = unit * (0.025f + t * 0.042f),
                center = p,
                style = Stroke(width = 2.2f)
            )
            drawClampedFloatingText(
                text = text,
                desiredX = p.x,
                desiredBaselineY = floatY,
                textColor = EmeraldEco,
                alpha = alpha,
                textSizePx = (unit * 0.066f).coerceIn(22f, 35f),
                unit = unit,
                textPaint = textPaint
            )
        }

        EffectKind.CASTLE_BREACH -> {
            // Expanding crimson impact shockwave at castle gate
            val breachRadius = unit * (effect.radius.coerceAtLeast(0.06f) * (0.55f + t * 1.15f))
            drawCircle(
                color = CrimsonBanner.copy(alpha = alpha * 0.35f),
                radius = breachRadius,
                center = p
            )
            drawCircle(
                color = CrimsonGlow.copy(alpha = alpha * 0.9f),
                radius = breachRadius,
                center = p,
                style = Stroke(width = 3.2f)
            )
            val text = effect.label ?: return
            val floatY = p.y - (t * unit * 0.15f)
            drawClampedFloatingText(
                text = text,
                desiredX = p.x,
                desiredBaselineY = floatY,
                textColor = CrimsonGlow,
                alpha = alpha,
                textSizePx = (unit * 0.072f).coerceIn(24f, 38f),
                unit = unit,
                textPaint = textPaint
            )
        }
    }
}

private fun DrawScope.drawBountyPop(
    position: Offset,
    label: String?,
    t: Float,
    alpha: Float,
    unit: Float,
    textPaint: Paint
) {
    // Small sovereign-gold coin glint & 4-point sparkle at kill site
    val glintAlpha = (1f - t * 1.35f).coerceIn(0f, 1f)
    if (glintAlpha > 0.02f) {
        val coinR = unit * (0.016f + t * 0.014f)
        drawCircle(
            color = SovereignGold.copy(alpha = glintAlpha * 0.85f),
            radius = coinR,
            center = position
        )
        drawCircle(
            color = SovereignGoldBright.copy(alpha = glintAlpha),
            radius = coinR * 0.55f,
            center = position
        )
        val sparkLen = coinR * 1.9f
        drawLine(
            color = Color(0xFFFFFBEB).copy(alpha = glintAlpha * 0.9f),
            start = Offset(position.x - sparkLen, position.y),
            end = Offset(position.x + sparkLen, position.y),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFFBEB).copy(alpha = glintAlpha * 0.9f),
            start = Offset(position.x, position.y - sparkLen),
            end = Offset(position.x, position.y + sparkLen),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
    }

    if (label != null) {
        val floatY = position.y - unit * 0.025f - (t * unit * 0.135f)
        drawClampedFloatingText(
            text = label,
            desiredX = position.x,
            desiredBaselineY = floatY,
            textColor = SovereignGoldBright,
            alpha = alpha,
            textSizePx = (unit * 0.064f).coerceIn(21f, 34f),
            unit = unit,
            textPaint = textPaint
        )
    }
}

private fun DrawScope.drawIncomePayoutBadge(
    text: String,
    desiredCenterX: Float,
    desiredCenterY: Float,
    alpha: Float,
    unit: Float,
    textPaint: Paint
) {
    textPaint.textSize = (unit * 0.066f).coerceIn(22f, 34f)
    val fm = textPaint.fontMetrics
    val textHeight = fm.descent - fm.ascent
    val textWidth = textPaint.measureText(text)

    val coinRadius = (textHeight * 0.24f).coerceAtLeast(4f)
    val coinGap = coinRadius * 2.4f
    val padH = max(9.dp.toPx(), unit * 0.032f)
    val padV = max(4.dp.toPx(), unit * 0.018f)
    val pillW = textWidth + coinGap + padH * 2f
    val pillH = textHeight + padV * 2f

    val safeMarginX = max(8.dp.toPx(), unit * 0.03f)
    val safeMarginY = max(6.dp.toPx(), unit * 0.025f)
    val halfW = pillW * 0.5f
    val halfH = pillH * 0.5f

    val cx = if (size.width > (halfW + safeMarginX) * 2f) {
        desiredCenterX.coerceIn(halfW + safeMarginX, size.width - halfW - safeMarginX)
    } else {
        size.width * 0.5f
    }
    val cy = if (size.height > (halfH + safeMarginY) * 2f) {
        desiredCenterY.coerceIn(halfH + safeMarginY, size.height - halfH - safeMarginY)
    } else {
        size.height * 0.5f
    }

    val topLeft = Offset(cx - halfW, cy - halfH)
    val corner = CornerRadius(pillH * 0.5f, pillH * 0.5f)

    // Subtle emerald-gold outer glow
    drawRoundRect(
        color = EmeraldEco.copy(alpha = alpha * 0.28f),
        topLeft = Offset(topLeft.x - 2.5f, topLeft.y - 2.5f),
        size = Size(pillW + 5f, pillH + 5f),
        cornerRadius = CornerRadius(pillH * 0.5f + 2.5f, pillH * 0.5f + 2.5f)
    )
    // Rich emerald-night badge fill
    drawRoundRect(
        color = EmeraldEcoDark.copy(alpha = alpha * 0.94f),
        topLeft = topLeft,
        size = Size(pillW, pillH),
        cornerRadius = corner
    )
    // Sovereign gold border
    drawRoundRect(
        color = SovereignGold.copy(alpha = alpha * 0.95f),
        topLeft = topLeft,
        size = Size(pillW, pillH),
        cornerRadius = corner,
        style = Stroke(width = 2.4f)
    )

    // Golden coin emblem on left side of pill
    val coinCenter = Offset(topLeft.x + padH + coinRadius * 0.75f, cy)
    drawCircle(
        color = SovereignGold.copy(alpha = alpha),
        radius = coinRadius,
        center = coinCenter
    )
    drawCircle(
        color = SovereignGoldBright.copy(alpha = alpha),
        radius = coinRadius * 0.55f,
        center = coinCenter
    )

    // Centered bold emerald-gold text shifted right of coin emblem
    val textCenterX = cx + coinGap * 0.45f
    val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
    textPaint.color = Color(0xFF06120D).copy(alpha = alpha * 0.8f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, textCenterX + 1.5f, baselineY + 1.5f, textPaint)
    textPaint.color = SovereignGoldBright.copy(alpha = alpha).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, textCenterX, baselineY, textPaint)
}

private fun DrawScope.drawClampedFloatingText(
    text: String,
    desiredX: Float,
    desiredBaselineY: Float,
    textColor: Color,
    alpha: Float,
    textSizePx: Float,
    unit: Float,
    textPaint: Paint
) {
    textPaint.textSize = textSizePx
    val fm = textPaint.fontMetrics
    val halfW = textPaint.measureText(text) * 0.5f
    val padX = halfW + max(8.dp.toPx(), unit * 0.03f)
    val padY = max(6.dp.toPx(), unit * 0.025f)

    val clampedX = if (size.width > padX * 2f) {
        desiredX.coerceIn(padX, size.width - padX)
    } else {
        size.width * 0.5f
    }
    val minBaselineY = padY - fm.ascent
    val maxBaselineY = size.height - padY - fm.descent
    val clampedY = if (maxBaselineY >= minBaselineY) {
        desiredBaselineY.coerceIn(minBaselineY, maxBaselineY)
    } else {
        size.height * 0.5f
    }

    // Crisp dark shadow for legibility over bright meadows and dark moors
    textPaint.color = Color(0xFF0A0D14).copy(alpha = alpha * 0.88f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, clampedX + 2f, clampedY + 2f, textPaint)
    textPaint.color = textColor.copy(alpha = alpha).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, clampedX, clampedY, textPaint)
}

fun TowerType.accentColor(): Color = when (this) {
    TowerType.ARCHER -> SovereignGold
    TowerType.ARCANE -> ArcaneViolet
    TowerType.FROST -> FrostCyan
    TowerType.PYRE -> PyreFlame
    TowerType.BOMBARD -> BombardEmber
}
