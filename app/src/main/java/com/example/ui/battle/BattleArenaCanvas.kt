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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import com.example.ui.battle.render.ArenaSpriteBank
import com.example.ui.battle.render.RenderTokens
import com.example.ui.battle.render.drawBottomAnchoredSprite
import com.example.ui.battle.render.drawOutlinedCircle
import com.example.ui.battle.render.drawProjectile25D
import com.example.ui.battle.render.drawRegularPolygon
import com.example.ui.battle.render.drawStarPolygon
import com.example.ui.battle.render.drawTower25D
import com.example.ui.battle.render.drawTowerMiniature25D
import com.example.ui.battle.render.drawTroop25D
import com.example.ui.battle.render.drawTroopModel25D
import com.example.ui.battle.render.drawVisualEffect25D
import com.example.ui.battle.render.rememberArenaSpriteBank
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
import kotlin.math.roundToInt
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
    val ambientPhase: Float
    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "arena_pulse")
        val animatedPulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "plot_glow_phase"
        )
        val animatedSpin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arena_spin_phase"
        )
        val animatedAmbient by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "arena_ambient_phase"
        )
        pulsePhase = animatedPulse
        spinPhase = animatedSpin
        ambientPhase = animatedAmbient
    } else {
        pulsePhase = 0.5f
        spinPhase = 0f
        ambientPhase = 0.25f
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

    val sprites = rememberArenaSpriteBank()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(tapModifier)
    ) {
        renderBattleArenaFrameWithDecor(
            kingdom = kingdom,
            map = map,
            staticDecor = staticDecor,
            isInteractive = isInteractive,
            selectedPlotIndex = selectedPlotIndex,
            previewTowerType = previewTowerType,
            isAnimating = isAnimating,
            pulsePhase = pulsePhase,
            spinPhase = spinPhase,
            ambientPhase = ambientPhase,
            floatingTextPaint = floatingTextPaint,
            sprites = sprites
        )
    }
}

/**
 * Pure [DrawScope] entry point rendering a complete battlefield frame.
 * Shared by [BattleArenaCanvas] and deterministic visual-verification snapshot tests.
 */
internal fun DrawScope.renderBattleArenaFrame(
    kingdom: KingdomState,
    map: BattleMap,
    isInteractive: Boolean = true,
    selectedPlotIndex: Int? = null,
    previewTowerType: TowerType? = null,
    isAnimating: Boolean = true,
    pulsePhase: Float = 0.5f,
    spinPhase: Float = 0.25f,
    floatingTextPaint: Paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    },
    sprites: ArenaSpriteBank? = null
) {
    renderBattleArenaFrameWithDecor(
        kingdom = kingdom,
        map = map,
        staticDecor = buildArenaStaticDecor(map),
        isInteractive = isInteractive,
        selectedPlotIndex = selectedPlotIndex,
        previewTowerType = previewTowerType,
        isAnimating = isAnimating,
        pulsePhase = pulsePhase,
        spinPhase = spinPhase,
        ambientPhase = spinPhase,
        floatingTextPaint = floatingTextPaint,
        sprites = sprites
    )
}

private fun DrawScope.renderBattleArenaFrameWithDecor(
    kingdom: KingdomState,
    map: BattleMap,
    staticDecor: ArenaStaticDecor,
    isInteractive: Boolean,
    selectedPlotIndex: Int?,
    previewTowerType: TowerType?,
    isAnimating: Boolean,
    pulsePhase: Float,
    spinPhase: Float,
    ambientPhase: Float,
    floatingTextPaint: Paint,
    sprites: ArenaSpriteBank? = null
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
        val mapBackdrop = sprites?.mapBackdrop(map)
        if (mapBackdrop != null) {
            drawImage(
                image = mapBackdrop,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(
                    size.width.roundToInt().coerceAtLeast(1),
                    size.height.roundToInt().coerceAtLeast(1)
                ),
                filterQuality = FilterQuality.Medium
            )
            if (!isPlayer) {
                // Subtle dusky atmospheric glaze on Rival lane so both kingdoms remain distinct at a glance
                drawRect(color = Color(0x34160A1E))
            }
        } else {
            drawTerrainBackdrop(isPlayer, map, staticDecor, pulsePhase, spinPhase)
            drawCobblestoneRoad(isPlayer, map, staticDecor)
        }
        drawSpawnGate(kingdom, isPlayer, map, pulsePhase, spinPhase, floatingTextPaint, sprites)
        drawCastleFortress(kingdom, isPlayer, map, pulsePhase, spinPhase, sprites)

        // Draw range preview ring under towers so towers remain crisp on top
        if (isInteractive && selectedPlotIndex != null && selectedPlotIndex in buildPlots.indices) {
            val plot = buildPlots[selectedPlotIndex]
            val existing = kingdom.towers[selectedPlotIndex]
            val range = existing?.type?.rangeAt(existing.level, existing.branch)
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

        // Draw all 8 build plots and any constructed 2.5D towers (depth-sorted top->bottom for clean 2.5D overlap)
        val sortedPlotIndices = buildPlots.indices.sortedBy { buildPlots[it].y }
        for (idx in sortedPlotIndices) {
            val plot = buildPlots[idx]
            val tower = kingdom.towers[idx]
            val isSelected = isInteractive && selectedPlotIndex == idx
            drawBuildPlotBase(
                plot = plot,
                isPlayer = isPlayer,
                isInteractive = isInteractive,
                isSelected = isSelected,
                isEmpty = tower == null,
                pulsePhase = pulsePhase,
                hasRealisticMap = mapBackdrop != null
            )
            if (tower != null) {
                drawTower25D(plot, tower, isPlayer, kingdom.isOvercharged, pulsePhase, spinPhase, sprites)
            } else if (isSelected && previewTowerType != null) {
                val c = toPx(plot)
                drawTowerMiniature25D(
                    baseCenter = Offset(c.x, c.y + unit * 0.008f),
                    radius = unit * 0.060f,
                    type = previewTowerType,
                    level = 1,
                    isPlayer = isPlayer,
                    pixelAimAngle = -0.45f,
                    firePulse = 0f,
                    upgradeFlash = 0f,
                    pulsePhase = pulsePhase,
                    orbitPhase = spinPhase,
                    alpha = 0.58f,
                    drawTierPips = false,
                    pipUnit = unit,
                    sprites = sprites
                )
            }
        }

        // Draw active marching 2.5D troops (depth-sorted by screen Y so foreground troops cleanly overlap background ones)
        kingdom.troops
            .filter { it.progress >= -0.02f }
            .sortedBy { it.position(map).y }
            .forEach { troop ->
                drawTroop25D(troop, isPlayer, map, kingdom.isSummonsFrenzied, pulsePhase, spinPhase, sprites)
            }

        // Draw flying 2.5D arcing projectiles
        kingdom.projectiles.forEach { proj ->
            drawProjectile25D(proj)
        }

        // Draw combat effects & floating text
        kingdom.effects.forEach { effect ->
            drawVisualEffect25D(effect, isPlayer, floatingTextPaint)
        }

        // Subtle sunlit pollen motes (Player meadow) / delicate rising cinders (Rival moor)
        drawAmbientAtmosphere(isPlayer, ambientPhase)
    }

    // Dramatic crimson danger pulse along arena edges whenever the castle takes damage
    if (kingdom.castleHitFlash > 0.04f) {
        drawRect(
            color = CrimsonBanner.copy(alpha = kingdom.castleHitFlash * 0.34f),
            style = Stroke(width = (unit * 0.045f).coerceAtLeast(6f))
        )
    }
}

private fun DrawScope.drawAmbientAtmosphere(
    isPlayer: Boolean,
    ambientPhase: Float
) {
    val unit = min(size.width, size.height)
    // Strictly integer harmonics of 2*PI guarantee a 100% seamless loop with zero jump/snap.
    val tau = (PI * 2.0).toFloat()
    val t = ambientPhase * tau
    val coreColor = if (isPlayer) Color(0xFFFFFBE6) else Color(0xFFFFE4A3)
    val midGlow = if (isPlayer) Color(0xFFF6C956) else Color(0xFFFF7A29)
    val outerGlow = if (isPlayer) Color(0xFFCA8A04) else Color(0xFFB91C1C)

    for (i in 0 until 12) {
        val seedX = ((i * 0.173f + 0.09f) % 0.84f) + 0.08f
        val seedY = ((i * 0.271f + 0.12f) % 0.76f) + 0.12f
        val phaseOffset = i * (tau / 12f)

        val driftX: Float
        val driftY: Float
        val envelope: Float
        if (isPlayer) {
            // Gentle firefly meander across sunlit meadow
            driftX = (sin(t + phaseOffset) * 0.024f + cos(t * 2f + phaseOffset) * 0.008f) * size.width
            driftY = (cos(t + phaseOffset * 2f) * 0.022f) * size.height
            // Smooth breathing twinkle (some fireflies glow while others dim)
            envelope = (0.5f + 0.5f * sin(t + phaseOffset * 3f)).coerceIn(0f, 1f)
        } else {
            // Campfire/siege embers drifting gently upward and swaying in the breeze
            val rise = (ambientPhase + i / 12f) % 1f
            driftX = sin(t + phaseOffset) * size.width * 0.022f
            driftY = (0.5f - rise) * size.height * 0.22f
            // Smooth sine fade-in at bottom and fade-out at top
            envelope = sin(rise * PI.toFloat()).coerceIn(0f, 1f)
        }

        val alpha = (0.14f + 0.74f * envelope * envelope).coerceIn(0f, 0.88f)
        if (alpha < 0.06f) continue

        val cx = (seedX * size.width + driftX).coerceIn(6f, (size.width - 6f).coerceAtLeast(6f))
        val cy = (seedY * size.height + driftY).coerceIn(6f, (size.height - 6f).coerceAtLeast(6f))
        val glowR = (unit * (0.013f + (i % 3) * 0.0035f)).coerceIn(6.5f, 14f)
        val coreR = (glowR * 0.26f).coerceIn(1.8f, 3.6f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    midGlow.copy(alpha = alpha * 0.62f),
                    outerGlow.copy(alpha = alpha * 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = glowR
            ),
            radius = glowR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = coreColor.copy(alpha = alpha),
            radius = coreR,
            center = Offset(cx, cy)
        )
    }
}

/**
 * Standalone miniature preview rendering the exact 2.5D evolved tower visuals for any [TowerType]
 * and tier [level] (1..4), shared across the Build/Inspect docks and Codex showcase.
 */
@Composable
fun TowerVisualPreview(
    type: TowerType,
    level: Int,
    modifier: Modifier = Modifier,
    isPlayer: Boolean = true,
    showTierPips: Boolean = false,
    branch: com.example.game.model.TowerBranch = com.example.game.model.TowerBranch.A
) {
    val sprites = rememberArenaSpriteBank()
    Canvas(modifier = modifier) {
        val unit = min(size.width, size.height)
        val baseCenter = Offset(size.width * 0.5f, size.height * if (showTierPips) 0.72f else 0.76f)
        val radius = unit * when (level.coerceIn(1, TowerType.MAX_LEVEL)) {
            1 -> 0.29f
            2 -> 0.30f
            3 -> 0.31f
            else -> 0.31f
        }
        drawTowerMiniature25D(
            baseCenter = baseCenter,
            radius = radius,
            type = type,
            level = level.coerceIn(1, TowerType.MAX_LEVEL),
            isPlayer = isPlayer,
            pixelAimAngle = -0.35f,
            firePulse = 0f,
            upgradeFlash = 0f,
            pulsePhase = 0.5f,
            orbitPhase = 0.2f,
            alpha = 1f,
            drawTierPips = showTierPips,
            pipUnit = unit * 0.85f,
            sprites = sprites,
            branch = branch
        )
    }
}

/**
 * Standalone miniature preview rendering the exact 2.5D upright battlefield character model
 * for any [TroopType], shared across the Summon Troops dock and Codex showcase.
 */
@Composable
fun TroopVisualPreview(
    type: TroopType,
    modifier: Modifier = Modifier,
    isNeutralWave: Boolean = false,
    isPlayerSummon: Boolean = true
) {
    val sprites = rememberArenaSpriteBank()
    Canvas(modifier = modifier) {
        val unit = min(size.width, size.height)
        val footCenter = Offset(size.width * 0.50f, size.height * 0.86f)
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
            TroopType.GOBLIN_RAIDER -> 0.35f
            TroopType.IRON_FOOTMAN -> 0.34f
            TroopType.WOLF_RIDER -> 0.31f
            TroopType.WAR_CLERIC -> 0.32f
            TroopType.RUNE_GOLEM -> 0.31f
            TroopType.SIEGE_RAM -> 0.29f
            TroopType.IRON_BEHEMOTH -> 0.28f
        }

        // Subtle tabletop pedestal glow & contact shadow so miniature pops cleanly on UI cards
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(factionGlow.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.52f),
                radius = radius * 1.55f
            ),
            radius = radius * 1.55f,
            center = Offset(size.width * 0.5f, size.height * 0.52f)
        )
        drawOval(
            color = RenderTokens.DeepShadow,
            topLeft = Offset(footCenter.x - radius * 0.95f, footCenter.y - radius * 0.22f),
            size = Size(radius * 1.90f, radius * 0.52f)
        )

        drawTroopModel25D(
            footCenter = footCenter,
            radius = radius,
            type = type,
            facingRight = true,
            walkPhase = 0.55f,
            factionColor = factionColor,
            factionGlow = factionGlow,
            isNeutralWave = isNeutralWave,
            isSlowed = false,
            hitFlash = 0f,
            sprites = sprites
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
    val sprites = rememberArenaSpriteBank()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas
        val unit = min(w, h)
        val corner = CornerRadius(unit * 0.14f, unit * 0.14f)

        val backdrop = sprites?.mapBackdrop(map)
        if (backdrop != null) {
            drawImage(
                image = backdrop,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Medium
            )
            // Subtle edge vignette & selection frame
            drawRoundRect(
                color = if (isSelected) SovereignGoldBright else Color(0x88000000),
                cornerRadius = corner,
                style = Stroke(width = if (isSelected) 3.2f else 1.5f)
            )
            return@Canvas
        }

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
            colors = listOf(Color(0xFF5D9E4C), Color(0xFF457E3B), Color(0xFF2F5E30))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF422949), Color(0xFF311E39), Color(0xFF201329))
        )
    }
    drawRect(brush = baseBrush)

    // Atmospheric canyon wash (sunlit highland glade vs. glowing volcanic magma heat)
    drawRect(
        brush = Brush.radialGradient(
            colors = if (isPlayer) {
                listOf(Color(0x28A7F3D0), Color(0x1886EFAC), Color.Transparent)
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

    val bankShadowColor = if (isPlayer) Color(0x46102A18) else Color(0x6612060A)
    val bankRimColor = if (isPlayer) Color(0xFFC2AA7A) else Color(0xFF3E2228)
    val deepChannelColor = if (isPlayer) Color(0xFF15658A) else Color(0xFF881D1D)
    val midCurrentColor = if (isPlayer) Color(0xFF289AD1) else PyreFlame
    val innerGlowColor = if (isPlayer) {
        Color(0xFF67C9F2).copy(alpha = 0.72f + 0.16f * pulsePhase)
    } else {
        PyreEmberGlow.copy(alpha = 0.75f + 0.20f * pulsePhase)
    }
    val rippleColor = if (isPlayer) {
        Color(0xFFE0F7FF).copy(alpha = 0.42f + 0.16f * pulsePhase)
    } else {
        Color(0xFFFEF08A).copy(alpha = 0.54f + 0.20f * pulsePhase)
    }

    val rippleLen = (unit * 0.042f).coerceAtLeast(8f)
    val rippleGap = (unit * 0.095f).coerceAtLeast(18f)
    val flowPhase = -spinPhase * (rippleLen + rippleGap) * 2f

    fun strokeWaterway(path: Path, widthScale: Float) {
        val baseW = unit * 0.058f * widthScale
        // 1. Soft grassy/canyon bank depression
        drawPath(
            path = path,
            color = bankShadowColor,
            style = Stroke(width = baseW * 1.66f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 2. Warm sandy pebble riverbank / scorched basalt rim
        drawPath(
            path = path,
            color = bankRimColor,
            style = Stroke(width = baseW * 1.34f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 3. Crisp dark comic-ink water edge
        drawPath(
            path = path,
            color = RenderTokens.InkOutline.copy(alpha = 0.65f),
            style = Stroke(width = baseW * 1.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 4. Deep riverbed / magma trench
        drawPath(
            path = path,
            color = deepChannelColor,
            style = Stroke(width = baseW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 5. Vibrant sunlit turquoise-blue water / molten core
        drawPath(
            path = path,
            color = midCurrentColor,
            style = Stroke(width = baseW * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 6. Soft organic flowing current sheen
        drawPath(
            path = path,
            color = innerGlowColor,
            style = Stroke(width = baseW * 0.34f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 7. Delicate staggered water-foam glints (organic, non-highway)
        drawPath(
            path = path,
            color = rippleColor,
            style = Stroke(
                width = (baseW * 0.11f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(rippleLen, rippleGap, rippleLen * 0.55f, rippleGap * 1.2f), flowPhase)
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
                    // Organic wildflower grass tuft (no dark backing circle)
                    val blade = Color(0xFF2D6A2E).copy(alpha = 0.85f)
                    drawLine(blade, p + Offset(0f, s * 0.28f), p + Offset(-s * 0.44f, -s * 0.34f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(blade, p + Offset(0f, s * 0.28f), p + Offset(s * 0.42f, -s * 0.30f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(blade, p + Offset(0f, s * 0.28f), p + Offset(s * 0.04f, -s * 0.48f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    val petalColor = when {
                        prop.seed < 0.36f -> Color(0xFFFDE047)
                        prop.seed < 0.72f -> Color(0xFFFFFBEB)
                        else -> Color(0xFFFDA4AF)
                    }
                    val dotR = (s * 0.22f).coerceAtLeast(1.5f)
                    drawCircle(color = petalColor, radius = dotR, center = p + Offset(-s * 0.44f, -s * 0.36f))
                    drawCircle(color = Color(0xFFFFFBEB), radius = dotR * 0.85f, center = p + Offset(s * 0.42f, -s * 0.32f))
                    drawCircle(color = petalColor, radius = dotR * 0.90f, center = p + Offset(s * 0.04f, -s * 0.50f))
                    drawCircle(color = Color(0xFFF59E0B), radius = dotR * 0.42f, center = p + Offset(s * 0.04f, -s * 0.50f))
                }

                else -> {
                    // Painterly sunlit grass tuft blades
                    val bladeColor = Color(0xFF347330).copy(alpha = 0.78f)
                    val tipColor = Color(0xFF86C95E).copy(alpha = 0.75f)
                    drawLine(bladeColor, p, p + Offset(-s * 0.55f, -s * 0.72f), strokeWidth = 1.7f, cap = StrokeCap.Round)
                    drawLine(tipColor, p, p + Offset(0f, -s * 0.90f), strokeWidth = 1.7f, cap = StrokeCap.Round)
                    drawLine(bladeColor, p, p + Offset(s * 0.55f, -s * 0.68f), strokeWidth = 1.7f, cap = StrokeCap.Round)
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
    val isStorybookOak = ((rotSeed * 10f).toInt() % 2) == 0
    val ink = RenderTokens.InkOutline
    val tr = r * 1.24f

    // Angled directional ground shadow
    drawOval(
        color = Color(0x460D2812),
        topLeft = Offset(center.x - tr * 0.72f + tr * 0.24f, center.y + tr * 0.22f),
        size = Size(tr * 1.65f, tr * 0.76f)
    )

    if (isStorybookOak) {
        // Kingdom Rush plump multi-lobed storybook oak tree with sturdy trunk & sunlit canopy
        val trunkW = tr * 0.32f
        val trunkH = tr * 0.64f
        drawRoundRect(
            color = RenderTokens.WoodMid,
            topLeft = Offset(center.x - trunkW * 0.5f, center.y - tr * 0.02f),
            size = Size(trunkW, trunkH),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(center.x - trunkW * 0.5f, center.y - tr * 0.02f),
            size = Size(trunkW, trunkH),
            cornerRadius = CornerRadius(3f, 3f),
            style = Stroke(width = 1.7f)
        )
        // Lower deep-emerald foliage lobes
        drawOutlinedCircle(center + Offset(-tr * 0.42f, -tr * 0.14f), tr * 0.52f, Color(0xFF287030), ink, 1.9f)
        drawOutlinedCircle(center + Offset(tr * 0.44f, -tr * 0.12f), tr * 0.50f, Color(0xFF1F5C28), ink, 1.9f)
        // Main plump mid-canopy crown
        drawOutlinedCircle(center + Offset(0f, -tr * 0.38f), tr * 0.68f, Color(0xFF3E943D), ink, 2.0f)
        // Warm sunlit leaf puff highlight on top-left
        drawCircle(Color(0xFF72C252), tr * 0.42f, center + Offset(-tr * 0.20f, -tr * 0.52f))
        drawCircle(Color(0xFFA7E372).copy(alpha = 0.72f), tr * 0.20f, center + Offset(-tr * 0.28f, -tr * 0.62f))
    } else {
        // 2.5D upright layered storybook alpine spruce (matches 3/4 oblique camera!)
        val trunkW = tr * 0.28f
        val trunkH = tr * 0.50f
        drawRoundRect(
            color = RenderTokens.WoodDark,
            topLeft = Offset(center.x - trunkW * 0.5f, center.y + tr * 0.10f),
            size = Size(trunkW, trunkH),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(center.x - trunkW * 0.5f, center.y + tr * 0.10f),
            size = Size(trunkW, trunkH),
            cornerRadius = CornerRadius(2f, 2f),
            style = Stroke(width = 1.5f)
        )

        fun drawBoughTier(baseY: Float, halfW: Float, height: Float, fill: Color, lit: Color) {
            val bough = Path().apply {
                moveTo(center.x, baseY - height)
                lineTo(center.x + halfW, baseY)
                quadraticTo(center.x, baseY + height * 0.24f, center.x - halfW, baseY)
                close()
            }
            val litHalf = Path().apply {
                moveTo(center.x, baseY - height * 0.96f)
                lineTo(center.x - halfW * 0.12f, baseY + height * 0.12f)
                lineTo(center.x - halfW * 0.92f, baseY - height * 0.02f)
                close()
            }
            drawPath(bough, fill)
            drawPath(litHalf, lit)
            drawPath(bough, ink, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
        }

        drawBoughTier(center.y + tr * 0.14f, tr * 0.86f, tr * 0.72f, Color(0xFF1D572B), Color(0xFF2D7A3B))
        drawBoughTier(center.y - tr * 0.22f, tr * 0.68f, tr * 0.66f, Color(0xFF276E35), Color(0xFF429848))
        drawBoughTier(center.y - tr * 0.56f, tr * 0.48f, tr * 0.58f, Color(0xFF398C41), Color(0xFF6BC256))
    }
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
    textPaint: Paint,
    sprites: ArenaSpriteBank? = null
) {
    val center = toPx(ArenaMapLayout.spawnGate(map))
    val unit = min(size.width, size.height)
    // Troops entering Player's lane are Rival's Crimson troops; troops entering Rival's lane are Player's Azure troops
    val portalColor = if (isPlayer) CrimsonBanner else RoyalAzure
    val glowColor = if (isPlayer) CrimsonGlow else RoyalAzureGlow

    val outpostSprite = sprites?.castleSprite(!isPlayer)
    if (outpostSprite != null) {
        val gateW = unit * 0.195f
        val gateH = unit * 0.180f
        val gx = max(center.x + unit * 0.018f, gateW * 0.48f)
        val gy = center.y + gateH * 0.44f
        val shimmer = sin(spinPhase * PI.toFloat() * 2f) * unit * 0.006f

        // Ground contact shadow + subtle arcane summoning shimmer spilling from the gatehouse onto the road
        drawOval(
            color = Color(0x6606080C),
            topLeft = Offset(gx - gateW * 0.56f, gy - gateH * 0.28f),
            size = Size(gateW * 1.16f, gateH * 0.38f)
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.36f + 0.18f * pulsePhase),
                    portalColor.copy(alpha = 0.18f + 0.10f * pulsePhase),
                    Color.Transparent
                ),
                center = Offset(gx + gateW * 0.20f, center.y + gateH * 0.10f + shimmer),
                radius = gateW * 0.48f
            ),
            topLeft = Offset(gx - gateW * 0.22f, center.y - gateH * 0.20f + shimmer),
            size = Size(gateW * 0.88f, gateH * 0.62f)
        )
        drawBottomAnchoredSprite(
            image = outpostSprite,
            footAnchor = Offset(gx, gy),
            targetHeight = gateH,
            maxWidth = gateW,
            flipHorizontal = true
        )
    } else {
    // Upright 3/4 isometric Medieval Stone Gatehouse Archway matching tower & castle perspective
    val isInvasionGate = isPlayer // Crimson Rival gate on Player lane; Royal Sapphire gate on Rival lane
    val stoneLit = if (isInvasionGate) Color(0xFF7A736E) else Color(0xFF9E9689)
    val stoneMid = if (isInvasionGate) Color(0xFF56514E) else Color(0xFF787064)
    val stoneDark = if (isInvasionGate) Color(0xFF353130) else Color(0xFF4D473F)
    val stoneShadow = Color(0xFF232022)
    val ironDark = Color(0xFF1A1C22)
    val riftCore = if (isInvasionGate) Color(0xFFB91C1C) else Color(0xFF2563EB)
    val riftDeep = if (isInvasionGate) Color(0xFF3B090E) else Color(0xFF0A1D42)

    val gateW = unit * 0.135f
    val gateH = unit * 0.150f
    val gx = max(center.x + unit * 0.008f, gateW * 0.54f)
    val gy = center.y
    val baseY = gy + gateH * 0.30f
    val topY = baseY - gateH

    // 1. Grounded cast shadow & stone threshold apron blending into the road
    drawOval(
        color = Color(0x6606080C),
        topLeft = Offset(gx - gateW * 0.62f, baseY - gateH * 0.16f),
        size = Size(gateW * 1.38f, gateH * 0.42f)
    )

    // 2. Main 3/4 upright stone gatehouse facade (front + angled right side wall)
    val leftX = gx - gateW * 0.48f
    val frontRightX = gx + gateW * 0.24f
    val sideRightX = gx + gateW * 0.50f
    val wallTopY = topY + gateH * 0.16f

    // Front masonry face
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(stoneLit, stoneMid, stoneDark),
            startY = wallTopY,
            endY = baseY
        ),
        topLeft = Offset(leftX, wallTopY),
        size = Size(frontRightX - leftX, baseY - wallTopY)
    )
    // Shaded right-hand 3/4 return wall
    val rightWall = Path().apply {
        moveTo(frontRightX, wallTopY)
        lineTo(sideRightX, wallTopY + gateH * 0.08f)
        lineTo(sideRightX, baseY - gateH * 0.04f)
        lineTo(frontRightX, baseY)
        close()
    }
    drawPath(rightWall, color = stoneDark)
    drawPath(rightWall, color = ironDark, style = Stroke(width = 1.4f, join = StrokeJoin.Round))

    // Subtle horizontal stone masonry courses across front face
    for (row in 1..4) {
        val ly = wallTopY + (baseY - wallTopY) * (row / 5f)
        drawLine(
            color = stoneShadow.copy(alpha = 0.45f),
            start = Offset(leftX + 1.5f, ly),
            end = Offset(frontRightX - 1.5f, ly),
            strokeWidth = 1.1f
        )
    }
    drawRect(
        color = ironDark,
        topLeft = Offset(leftX, wallTopY),
        size = Size(frontRightX - leftX, baseY - wallTopY),
        style = Stroke(width = 1.6f)
    )

    // 3. Crenellated stone battlement parapet & merlons crowning the gatehouse
    val parapetH = gateH * 0.15f
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(stoneLit, stoneMid, stoneDark),
            startX = leftX - 3f,
            endX = sideRightX + 2f
        ),
        topLeft = Offset(leftX - 3f, wallTopY - parapetH * 0.55f),
        size = Size((sideRightX - leftX) + 5f, parapetH),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )
    drawRoundRect(
        color = ironDark,
        topLeft = Offset(leftX - 3f, wallTopY - parapetH * 0.55f),
        size = Size((sideRightX - leftX) + 5f, parapetH),
        cornerRadius = CornerRadius(2.5f, 2.5f),
        style = Stroke(width = 1.4f)
    )
    val merlonCount = 4
    val merlonSpan = (sideRightX - leftX) / merlonCount
    for (m in 0 until merlonCount) {
        val mx = leftX - 2f + m * merlonSpan + merlonSpan * 0.12f
        val mw = merlonSpan * 0.66f
        val mh = gateH * 0.12f
        val my = wallTopY - parapetH * 0.55f - mh * 0.85f
        drawRect(color = if (m < 3) stoneLit else stoneMid, topLeft = Offset(mx, my), size = Size(mw, mh))
        drawRect(color = ironDark, topLeft = Offset(mx, my), size = Size(mw, mh), style = Stroke(width = 1.3f))
    }

    // 4. Recessed Gothic Stone Archway with iron portcullis teeth & subtle misty rift inside
    val archW = (frontRightX - leftX) * 0.64f
    val archH = (baseY - wallTopY) * 0.70f
    val archCx = (leftX + frontRightX) * 0.5f + gateW * 0.03f
    val archTopY = baseY - archH
    val archPath = Path().apply {
        moveTo(archCx - archW * 0.5f, baseY)
        lineTo(archCx - archW * 0.5f, archTopY + archW * 0.45f)
        quadraticTo(archCx - archW * 0.5f, archTopY, archCx, archTopY - archH * 0.06f)
        quadraticTo(archCx + archW * 0.5f, archTopY, archCx + archW * 0.5f, archTopY + archW * 0.45f)
        lineTo(archCx + archW * 0.5f, baseY)
        close()
    }
    // Stone arch trim frame
    drawPath(archPath, color = stoneLit, style = Stroke(width = 4.2f, join = StrokeJoin.Round))
    drawPath(archPath, color = Color(0xFF0A0B0F))
    // Subtle deep crimson/sapphire recessed mist inside the tunnel (never bright neon)
    drawPath(
        archPath,
        brush = Brush.radialGradient(
            colors = listOf(
                riftCore.copy(alpha = 0.52f + 0.18f * pulsePhase),
                riftDeep.copy(alpha = 0.78f),
                Color(0xF008090D)
            ),
            center = Offset(archCx, baseY - archH * 0.44f),
            radius = archH * 0.75f
        )
    )
    // Raised wrought-iron portcullis spikes at top of archway
    val spikeBottomY = archTopY + archH * 0.30f
    for (s in -1..1) {
        val sx = archCx + s * archW * 0.24f
        drawLine(ironDark, Offset(sx, archTopY + 2f), Offset(sx, spikeBottomY), strokeWidth = 2.0f, cap = StrokeCap.Round)
    }
    drawLine(
        ironDark,
        Offset(archCx - archW * 0.40f, archTopY + archH * 0.20f),
        Offset(archCx + archW * 0.40f, archTopY + archH * 0.20f),
        strokeWidth = 2.0f
    )
    drawPath(archPath, color = ironDark, style = Stroke(width = 1.8f, join = StrokeJoin.Round))

    // 5. Twin flickering wall-mounted iron torch sconces flanking the archway
    for (sideSign in listOf(-1f, 1f)) {
        val tx = archCx + sideSign * (archW * 0.5f + unit * 0.011f)
        val ty = baseY - archH * 0.56f
        val glowR = unit * (0.019f + 0.004f * pulsePhase)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x88FF9E2C), Color.Transparent),
                center = Offset(tx, ty),
                radius = glowR
            ),
            radius = glowR,
            center = Offset(tx, ty)
        )
        drawLine(ironDark, Offset(tx, ty + unit * 0.014f), Offset(tx, ty), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFE86A17), radius = unit * 0.0065f, center = Offset(tx, ty - unit * 0.002f))
        drawCircle(Color(0xFFFFE596), radius = unit * 0.0036f, center = Offset(tx, ty - unit * 0.003f))
    }

    // 6. Waving medieval war-pennant atop the gatehouse
    val poleX = gx - gateW * 0.10f
    val poleBaseY = wallTopY - parapetH * 0.55f - gateH * 0.08f
    val poleTopY = max(unit * 0.02f, poleBaseY - gateH * 0.34f)
    drawLine(ironDark, Offset(poleX, poleBaseY), Offset(poleX, poleTopY), strokeWidth = 2.4f, cap = StrokeCap.Round)
    val flagWave = sin(spinPhase * PI.toFloat() * 2f) * unit * 0.006f
    val flagLen = unit * 0.056f
    val flagH = unit * 0.026f
    val pennant = Path().apply {
        moveTo(poleX, poleTopY + 1f)
        lineTo(poleX + flagLen, poleTopY + flagWave)
        lineTo(poleX + flagLen * 0.74f, poleTopY + flagH * 0.5f + flagWave * 0.6f)
        lineTo(poleX + flagLen, poleTopY + flagH + flagWave)
        lineTo(poleX, poleTopY + flagH)
        close()
    }
    drawPath(pennant, color = portalColor)
    drawPath(pennant, color = SovereignGold.copy(alpha = 0.85f), style = Stroke(width = 1.1f, join = StrokeJoin.Round))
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
    spinPhase: Float,
    sprites: ArenaSpriteBank? = null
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

    val castleSprite = sprites?.castleSprite(isPlayer)
    if (castleSprite != null) {
        val hitFilter = if (kingdom.castleHitFlash > 0.15f) {
            ColorFilter.tint(
                CrimsonBanner.copy(alpha = (kingdom.castleHitFlash * 0.45f).coerceAtMost(0.45f)),
                BlendMode.SrcAtop
            )
        } else {
            null
        }
        drawBottomAnchoredSprite(
            image = castleSprite,
            footAnchor = Offset(center.x, center.y + castleH * 0.68f),
            targetHeight = castleH * 1.68f,
            maxWidth = castleW * 1.72f,
            colorFilter = hitFilter
        )
        // Rising smoke & embers when heavily damaged
        if (hpRatio < 0.60f) {
            val smokeCount = if (hpRatio < 0.30f) 4 else 2
            for (i in 0 until smokeCount) {
                val cycle = (spinPhase * 0.8f + i * 0.28f) % 1f
                val sx = center.x + (i - (smokeCount - 1) * 0.5f) * castleW * 0.25f + sin(cycle * 5f + i) * unit * 0.015f
                val sy = center.y - castleH * 0.35f - cycle * unit * 0.12f
                val sAlpha = (1f - cycle).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = Color(0xFF1F2430).copy(alpha = sAlpha),
                    radius = unit * (0.016f + cycle * 0.022f),
                    center = Offset(sx, sy)
                )
            }
        }
        if (hpRatio < 0.30f) {
            for (i in 0 until 4) {
                val cycle = (spinPhase * 1.4f + i * 0.25f) % 1f
                val ex = center.x + (i - 1.5f) * castleW * 0.24f + cos(cycle * 6f + i) * unit * 0.012f
                val ey = center.y - castleH * 0.28f - cycle * unit * 0.12f
                val eAlpha = (1f - cycle).coerceIn(0f, 1f)
                drawCircle(color = BombardEmber.copy(alpha = eAlpha * 0.9f), radius = unit * 0.009f, center = Offset(ex, ey))
                drawCircle(color = SovereignGoldBright.copy(alpha = eAlpha), radius = unit * 0.0045f, center = Offset(ex, ey))
            }
        }
        return
    }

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
    pulsePhase: Float,
    hasRealisticMap: Boolean = false
) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val padRx = unit * 0.076f
    val padRy = padRx * 0.72f

    // Selection or empty-plot interactive glow halo
    if (isSelected) {
        val gRx = padRx * (1.32f + 0.07f * pulsePhase)
        val gRy = padRy * (1.32f + 0.07f * pulsePhase)
        drawOval(
            color = SovereignGold.copy(alpha = 0.30f + 0.16f * pulsePhase),
            topLeft = Offset(c.x - gRx, c.y - gRy + padRy * 0.10f),
            size = Size(gRx * 2f, gRy * 2f)
        )
    } else if (isInteractive && isEmpty) {
        val gRx = padRx * (1.16f + 0.05f * pulsePhase)
        val gRy = padRy * (1.16f + 0.05f * pulsePhase)
        drawOval(
            color = SovereignGold.copy(alpha = 0.16f + 0.10f * pulsePhase),
            topLeft = Offset(c.x - gRx, c.y - gRy + padRy * 0.10f),
            size = Size(gRx * 2f, gRy * 2f)
        )
    }

    if (hasRealisticMap) {
        // The realistic map already paints carved circular stone foundations at exact plot coordinates.
        // Draw only crisp interactive rim highlights and an empty-plot build '+' cue.
        if (isSelected) {
            drawOval(
                color = SovereignGoldBright.copy(alpha = 0.92f),
                topLeft = Offset(c.x - padRx * 1.06f, c.y - padRy * 1.06f),
                size = Size(padRx * 2.12f, padRy * 2.12f),
                style = Stroke(width = 2.6f)
            )
        } else if (isInteractive && isEmpty) {
            drawOval(
                color = SovereignGold.copy(alpha = 0.52f + 0.24f * pulsePhase),
                topLeft = Offset(c.x - padRx * 0.96f, c.y - padRy * 0.96f),
                size = Size(padRx * 1.92f, padRy * 1.92f),
                style = Stroke(width = 1.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
            )
            val plusArm = padRx * 0.28f
            val plusColor = SovereignGoldBright.copy(alpha = 0.72f + 0.22f * pulsePhase)
            drawLine(plusColor, Offset(c.x - plusArm, c.y), Offset(c.x + plusArm, c.y), strokeWidth = 2.6f, cap = StrokeCap.Round)
            drawLine(plusColor, Offset(c.x, c.y - plusArm * 0.75f), Offset(c.x, c.y + plusArm * 0.75f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        }
        return
    }

    // 1. Warm earth verge & cast drop shadow beneath 2.5D flagstone foundation
    drawOval(
        color = if (isPlayer) Color(0x552E2412) else Color(0x660B0612),
        topLeft = Offset(c.x - padRx * 1.12f, c.y - padRy * 0.92f + padRy * 0.24f),
        size = Size(padRx * 2.24f, padRy * 2.08f)
    )

    // 2. Lower stone plinth thickness (gives 2.5D step height)
    val outerRimColor = if (isPlayer) Color(0xFF7D6B52) else Color(0xFF423654)
    val stoneFillTop = if (isPlayer) Color(0xFFD6C5A3) else Color(0xFF6B5B82)
    val stoneFillMid = if (isPlayer) Color(0xFFB5A17E) else Color(0xFF524468)
    val innerWellColor = if (isPlayer) Color(0xFF8C7A5B) else Color(0xFF392E4A)

    drawOval(
        color = outerRimColor,
        topLeft = Offset(c.x - padRx, c.y - padRy + padRy * 0.22f),
        size = Size(padRx * 2f, padRy * 1.92f)
    )
    drawOval(
        color = ModelInk,
        topLeft = Offset(c.x - padRx, c.y - padRy + padRy * 0.22f),
        size = Size(padRx * 2f, padRy * 1.92f),
        style = Stroke(width = 2.0f)
    )

    // 3. Sunlit top flagstone surface with directional lighting
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(stoneFillTop, stoneFillMid),
            start = Offset(c.x - padRx, c.y - padRy),
            end = Offset(c.x + padRx, c.y + padRy)
        ),
        topLeft = Offset(c.x - padRx * 0.96f, c.y - padRy * 0.96f),
        size = Size(padRx * 1.92f, padRy * 1.84f)
    )
    drawOval(
        color = ModelInk,
        topLeft = Offset(c.x - padRx * 0.96f, c.y - padRy * 0.96f),
        size = Size(padRx * 1.92f, padRy * 1.84f),
        style = Stroke(width = 1.8f)
    )

    // 4. Inner recessed cobblestone circle & mortar joints
    val innerRx = padRx * 0.64f
    val innerRy = padRy * 0.62f
    drawOval(
        color = innerWellColor,
        topLeft = Offset(c.x - innerRx, c.y - innerRy),
        size = Size(innerRx * 2f, innerRy * 2f)
    )
    drawOval(
        color = Color(0x55FFFBEB),
        topLeft = Offset(c.x - innerRx, c.y - innerRy),
        size = Size(innerRx * 2f, innerRy * 2f),
        style = Stroke(width = 1.1f)
    )

    // 5. Crisp glowing golden corner brackets when selected
    if (isSelected) {
        val bracketSpanX = padRx * (1.16f + 0.04f * pulsePhase)
        val bracketSpanY = padRy * (1.22f + 0.04f * pulsePhase)
        val armLen = padRx * 0.34f
        val bracketColor = SovereignGoldBright.copy(alpha = 0.88f + 0.12f * pulsePhase)
        for (sx in listOf(-1f, 1f)) {
            for (sy in listOf(-1f, 1f)) {
                val cornerX = c.x + sx * bracketSpanX
                val cornerY = c.y + sy * bracketSpanY
                drawLine(bracketColor, Offset(cornerX, cornerY), Offset(cornerX - sx * armLen, cornerY), strokeWidth = 3.0f, cap = StrokeCap.Round)
                drawLine(bracketColor, Offset(cornerX, cornerY), Offset(cornerX, cornerY - sy * armLen * 0.85f), strokeWidth = 3.0f, cap = StrokeCap.Round)
            }
        }
    }

    // 6. Crisp '+' builder emblem in center of open interactive plot
    if (isEmpty && isInteractive) {
        val arm = padRx * 0.30f
        drawLine(Color(0xAA1C140A), Offset(c.x - arm, c.y + 1.2f), Offset(c.x + arm, c.y + 1.2f), strokeWidth = 4.6f, cap = StrokeCap.Round)
        drawLine(Color(0xAA1C140A), Offset(c.x, c.y - arm * 0.85f + 1.2f), Offset(c.x, c.y + arm * 0.85f + 1.2f), strokeWidth = 4.6f, cap = StrokeCap.Round)
        drawLine(SovereignGoldBright.copy(alpha = 0.94f), Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(SovereignGoldBright.copy(alpha = 0.94f), Offset(c.x, c.y - arm * 0.85f), Offset(c.x, c.y + arm * 0.85f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
}


fun TowerType.accentColor(): Color = when (this) {
    TowerType.ARCHER -> SovereignGold
    TowerType.ARCANE -> ArcaneViolet
    TowerType.FROST -> FrostCyan
    TowerType.PYRE -> PyreFlame
    TowerType.BOMBARD -> BombardEmber
}
