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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.game.model.ArenaMapLayout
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
import com.example.ui.theme.RivalMoorDeep
import com.example.ui.theme.RivalMoorLight
import com.example.ui.theme.RivalMoorMid
import com.example.ui.theme.RivalRoadEdge
import com.example.ui.theme.RivalRoadFill
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val StandardWaveAmber = Color(0xFFF59E0B)
private val StandardWaveTrim = Color(0xFFD97706)
private val RefundParchmentGold = Color(0xFFFDE68A)

/**
 * Custom Jetpack Compose Canvas rendering one kingdom's tabletop battlefield:
 * terrain contours, winding cobblestone road, spawn gate with queue indicator, castle bastion,
 * 8 tactical build plots, upgradeable fantasy towers, distinct standard-wave vs. summoned troops,
 * homing projectiles, and clamped combat/economy visual effects.
 */
@Composable
fun BattleArenaCanvas(
    kingdom: KingdomState,
    isInteractive: Boolean,
    selectedPlotIndex: Int?,
    previewTowerType: TowerType?,
    onPlotTapped: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    isAnimating: Boolean = true
) {
    val pulsePhase = if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "arena_pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "plot_glow_phase"
        )
        animated
    } else {
        0.5f
    }

    val floatingTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val currentOnPlotTapped by rememberUpdatedState(onPlotTapped)

    val tapModifier = if (isInteractive) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                val hitRadiusPx = max(24.dp.toPx(), min(size.width, size.height).toFloat() * 0.085f)
                var nearestIdx: Int? = null
                var bestDistPx = hitRadiusPx
                val widthF = size.width.toFloat()
                val heightF = size.height.toFloat()
                ArenaMapLayout.buildPlots.forEachIndexed { idx, plot ->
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
        drawTerrainBackdrop(isPlayer)
        drawCobblestoneRoad(isPlayer)
        drawSpawnGate(kingdom, isPlayer, pulsePhase, floatingTextPaint)
        drawCastleFortress(kingdom, isPlayer, pulsePhase)

        // Draw range preview ring under towers so towers remain crisp on top
        if (isInteractive && selectedPlotIndex != null && selectedPlotIndex in ArenaMapLayout.buildPlots.indices) {
            val plot = ArenaMapLayout.buildPlots[selectedPlotIndex]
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
        ArenaMapLayout.buildPlots.forEachIndexed { idx, plot ->
            val tower = kingdom.towers[idx]
            val isSelected = isInteractive && selectedPlotIndex == idx
            drawBuildPlotBase(plot, isPlayer, isInteractive, isSelected, tower == null, pulsePhase)
            if (tower != null) {
                drawTower(plot, tower, isPlayer, pulsePhase)
            } else if (isSelected && previewTowerType != null) {
                // Translucent ghost preview of Lv.1 tower on the selected open plot
                val c = toPx(plot)
                val unit = min(size.width, size.height)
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
                    pipUnit = unit
                )
            }
        }

        // Draw active marching troops
        kingdom.troops.forEach { troop ->
            if (troop.progress >= -0.02f) {
                drawTroop(troop, isPlayer, pulsePhase)
            }
        }

        // Draw flying projectiles
        kingdom.projectiles.forEach { proj ->
            drawProjectile(proj)
        }

        // Draw combat effects & floating text
        kingdom.effects.forEach { effect ->
            drawVisualEffect(effect, floatingTextPaint)
        }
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

private fun DrawScope.toPx(v: Vec2): Offset = Offset(v.x * size.width, v.y * size.height)

private fun DrawScope.aspectCorrectAngle(normalizedAngle: Float): Float =
    atan2(sin(normalizedAngle) * size.height, cos(normalizedAngle) * size.width)

private fun DrawScope.drawTerrainBackdrop(isPlayer: Boolean) {
    val brush = if (isPlayer) {
        Brush.verticalGradient(
            colors = listOf(PlayerMeadowLight, PlayerMeadowMid, PlayerMeadowDeep)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(RivalMoorDeep, RivalMoorMid, RivalMoorLight)
        )
    }
    drawRect(brush = brush)

    // Soft rolling topography hills for painterly depth
    val hillColor = if (isPlayer) Color(0x18A7F3D0) else Color(0x14C084FC)
    drawOval(
        color = hillColor,
        topLeft = Offset(-size.width * 0.1f, size.height * 0.55f),
        size = Size(size.width * 0.45f, size.height * 0.65f)
    )
    drawOval(
        color = hillColor,
        topLeft = Offset(size.width * 0.62f, -size.height * 0.25f),
        size = Size(size.width * 0.48f, size.height * 0.6f)
    )

    // Decorative corner pines (Player) or twilight crags (Rival) tucked outside path & all 8 plots
    val decorPositions = listOf(
        Vec2(0.06f, 0.72f),
        Vec2(0.09f, 0.85f),
        Vec2(0.93f, 0.79f),
        Vec2(0.94f, 0.57f),
        Vec2(0.15f, 0.08f)
    )
    val unit = min(size.width, size.height)
    decorPositions.forEach { pos ->
        val c = toPx(pos)
        if (isPlayer) {
            drawCircle(
                color = Color(0xFF153322),
                radius = unit * 0.042f,
                center = c + Offset(2f, 3f)
            )
            drawCircle(
                color = Color(0xFF215236),
                radius = unit * 0.036f,
                center = c
            )
            drawCircle(
                color = Color(0xFF33784E),
                radius = unit * 0.020f,
                center = c - Offset(unit * 0.008f, unit * 0.008f)
            )
        } else {
            val crag = Path().apply {
                moveTo(c.x, c.y - unit * 0.04f)
                lineTo(c.x + unit * 0.035f, c.y + unit * 0.028f)
                lineTo(c.x - unit * 0.035f, c.y + unit * 0.028f)
                close()
            }
            drawPath(crag, color = Color(0xFF1B1424))
        }
    }
}

private fun DrawScope.drawCobblestoneRoad(isPlayer: Boolean) {
    val roadPath = Path().apply {
        ArenaMapLayout.pathPoints.forEachIndexed { index, pt ->
            val p = toPx(pt)
            if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
    }
    val unit = min(size.width, size.height)
    val roadWidth = unit * 0.145f

    // Outer recessed earthen curb
    drawPath(
        path = roadPath,
        color = if (isPlayer) PlayerRoadEdge else RivalRoadEdge,
        style = Stroke(
            width = roadWidth + unit * 0.032f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    // Main cobblestone surface
    drawPath(
        path = roadPath,
        color = if (isPlayer) PlayerRoadFill else RivalRoadFill,
        style = Stroke(
            width = roadWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    // Center dashed stone runner showing travel route
    drawPath(
        path = roadPath,
        color = Color(0x38FFFFFF),
        style = Stroke(
            width = unit * 0.022f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(unit * 0.045f, unit * 0.055f))
        )
    )
}

private fun DrawScope.drawSpawnGate(
    kingdom: KingdomState,
    isPlayer: Boolean,
    pulsePhase: Float,
    textPaint: Paint
) {
    val center = toPx(ArenaMapLayout.spawnGate)
    val unit = min(size.width, size.height)
    // Troops entering Player's lane are Rival's Crimson troops; troops entering Rival's lane are Player's Azure troops
    val portalColor = if (isPlayer) CrimsonBanner else RoyalAzure
    val glowColor = if (isPlayer) CrimsonGlow else RoyalAzureGlow

    drawCircle(
        color = portalColor.copy(alpha = 0.25f + 0.2f * pulsePhase),
        radius = unit * (0.095f + 0.015f * pulsePhase),
        center = center
    )
    drawCircle(
        color = Color(0xFF1A1D29),
        radius = unit * 0.068f,
        center = center
    )
    drawCircle(
        color = portalColor,
        radius = unit * 0.048f,
        center = center
    )
    drawCircle(
        color = glowColor,
        radius = unit * 0.024f,
        center = center
    )

    // Compact pulsing "+N" spawn queue pip whenever troops are queued at the gate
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
        val rawCenterX = center.x + unit * 0.015f
        val rawCenterY = center.y + unit * 0.118f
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

private fun DrawScope.drawCastleFortress(kingdom: KingdomState, isPlayer: Boolean, pulsePhase: Float) {
    val center = toPx(ArenaMapLayout.castleGate)
    val unit = min(size.width, size.height)
    val bannerColor = if (isPlayer) RoyalAzure else CrimsonBanner
    val castleW = unit * 0.165f
    val castleH = unit * 0.155f

    if (kingdom.castleHitFlash > 0.02f) {
        drawCircle(
            color = CrimsonBanner.copy(alpha = kingdom.castleHitFlash * 0.55f),
            radius = unit * 0.17f,
            center = center
        )
    }

    if (kingdom.incomeFlash > 0.02f) {
        drawCircle(
            color = SovereignGold.copy(alpha = kingdom.incomeFlash * 0.42f),
            radius = unit * (0.14f + (1f - kingdom.incomeFlash) * 0.06f),
            center = center,
            style = Stroke(width = 3f)
        )
    }

    // Drop shadow
    drawRoundRect(
        color = Color(0x55000000),
        topLeft = Offset(center.x - castleW * 0.5f + 3f, center.y - castleH * 0.45f + 5f),
        size = Size(castleW, castleH),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Main stone keep body
    val stoneColor = if (isPlayer) Color(0xFFD5D2C8) else Color(0xFF5D566B)
    val stoneDark = if (isPlayer) Color(0xFF9E9A8E) else Color(0xFF3E384A)
    drawRoundRect(
        color = stoneColor,
        topLeft = Offset(center.x - castleW * 0.48f, center.y - castleH * 0.44f),
        size = Size(castleW * 0.96f, castleH * 0.92f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = stoneDark,
        topLeft = Offset(center.x - castleW * 0.48f, center.y - castleH * 0.44f),
        size = Size(castleW * 0.96f, castleH * 0.92f),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 2.5f)
    )

    // Crenellations along top parapet
    val merlonW = castleW * 0.18f
    val merlonH = castleH * 0.18f
    for (i in 0..3) {
        val mx = center.x - castleW * 0.45f + i * (castleW * 0.24f)
        drawRect(
            color = stoneColor,
            topLeft = Offset(mx, center.y - castleH * 0.56f),
            size = Size(merlonW, merlonH)
        )
    }

    // Arched oak portcullis gate
    drawRoundRect(
        color = Color(0xFF472C1B),
        topLeft = Offset(center.x - castleW * 0.2f, center.y - castleH * 0.02f),
        size = Size(castleW * 0.4f, castleH * 0.48f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Pennant flag fluttering above keep
    val poleX = center.x
    val poleTopY = center.y - castleH * 0.85f
    drawLine(
        color = SovereignGold,
        start = Offset(poleX, center.y - castleH * 0.44f),
        end = Offset(poleX, poleTopY),
        strokeWidth = 3f
    )
    val flagTipOffset = sin(pulsePhase * 6.28f) * unit * 0.012f
    val flagPath = Path().apply {
        moveTo(poleX, poleTopY)
        lineTo(poleX + unit * 0.09f, poleTopY + unit * 0.022f + flagTipOffset)
        lineTo(poleX, poleTopY + unit * 0.052f)
        close()
    }
    drawPath(flagPath, color = bannerColor)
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
    val padRadius = unit * 0.068f

    if (isSelected) {
        drawCircle(
            color = SovereignGold.copy(alpha = 0.28f + 0.2f * pulsePhase),
            radius = padRadius * 1.38f,
            center = c
        )
        drawCircle(
            color = SovereignGoldBright,
            radius = padRadius * 1.22f,
            center = c,
            style = Stroke(width = 3f)
        )
    } else if (isInteractive && isEmpty) {
        // Gentle golden invite ring on player's empty plots
        drawCircle(
            color = SovereignGold.copy(alpha = 0.24f + 0.22f * pulsePhase),
            radius = padRadius * (1.12f + 0.08f * pulsePhase),
            center = c,
            style = Stroke(width = 2.2f)
        )
    }

    // Carved stone foundation plinth
    drawCircle(
        color = Color(0x44000000),
        radius = padRadius,
        center = c + Offset(2f, 3f)
    )
    drawCircle(
        color = if (isPlayer) Color(0xFF475569) else Color(0xFF3E354D),
        radius = padRadius,
        center = c
    )
    drawCircle(
        color = if (isPlayer) Color(0xFF64748B) else Color(0xFF564969),
        radius = padRadius * 0.80f,
        center = c
    )

    if (isEmpty && isInteractive) {
        // Subtle '+' builder emblem in center of open plot
        val arm = padRadius * 0.36f
        drawLine(
            color = SovereignGold.copy(alpha = 0.85f),
            start = Offset(c.x - arm, c.y),
            end = Offset(c.x + arm, c.y),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = SovereignGold.copy(alpha = 0.85f),
            start = Offset(c.x, c.y - arm),
            end = Offset(c.x, c.y + arm),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTower(
    plot: Vec2,
    tower: TowerEntity,
    isPlayer: Boolean,
    pulsePhase: Float
) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val r = unit * when (tower.level) {
        1 -> 0.056f
        2 -> 0.062f
        3 -> 0.068f
        else -> 0.074f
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
        pipUnit = unit
    )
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
    pipUnit: Float
) {
    val c = center
    val r = radius
    val tier = level.coerceIn(1, TowerType.MAX_LEVEL)
    val accent = type.accentColor()
    val factionColor = if (isPlayer) RoyalAzure else CrimsonBanner
    val phaseRad = pulsePhase * (Math.PI * 2.0).toFloat()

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
        drawCircle(
            color = accent.copy(alpha = firePulse * (0.38f + tier * 0.06f) * alpha),
            radius = r * (1.18f + (1f - firePulse) * (0.42f + tier * 0.08f)),
            center = c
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

    // --- Architectural Base / Pedestal Evolution (Lv.1 -> Lv.2 -> Lv.3 -> Lv.4) ---
    when (tier) {
        1 -> {
            // Lv.1: Classic circular faction ring + dark stone core
            drawCircle(color = factionColor.copy(alpha = alpha), radius = r * 1.06f, center = c)
            drawCircle(color = Color(0xFF1E2638).copy(alpha = alpha), radius = r * 0.88f, center = c)
        }

        2 -> {
            // Lv.2: Reinforced octagonal stone/steel parapet + metallic rivets
            drawRegularPolygon(c, r * 1.14f, 8, (Math.PI / 8.0).toFloat(), factionColor.copy(alpha = alpha))
            drawRegularPolygon(c, r * 1.02f, 8, (Math.PI / 8.0).toFloat(), Color(0xFF475569).copy(alpha = alpha))
            drawRegularPolygon(c, r * 0.86f, 8, (Math.PI / 8.0).toFloat(), Color(0xFF1E2638).copy(alpha = alpha))
            for (k in 0 until 4) {
                val a = (Math.PI / 4.0 + k * Math.PI / 2.0).toFloat()
                drawCircle(
                    color = Color(0xFFCBD5E1).copy(alpha = 0.85f * alpha),
                    radius = r * 0.10f,
                    center = c + Offset(cos(a) * r * 0.94f, sin(a) * r * 0.94f)
                )
            }
        }

        3 -> {
            // Lv.3: Battlemented keep with 4 protruding crenellations & golden rim trim
            for (k in 0 until 4) {
                val a = (Math.PI / 4.0 + k * Math.PI / 2.0).toFloat()
                val merlon = c + Offset(cos(a) * r * 0.96f, sin(a) * r * 0.96f)
                drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.28f, center = merlon)
                drawCircle(color = factionColor.copy(alpha = alpha), radius = r * 0.19f, center = merlon)
            }
            drawRegularPolygon(c, r * 1.12f, 8, 0f, SovereignGold.copy(alpha = alpha))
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
                color = SovereignGoldBright.copy(alpha = 0.92f * alpha)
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

    // --- Tower-Specific Weapon & Structure Visual Evolution ---
    when (type) {
        TowerType.ARCHER -> {
            val dx = cos(pixelAimAngle)
            val dy = sin(pixelAimAngle)
            val px = -dy
            val py = dx

            when (tier) {
                1 -> {
                    // Lv.1 Watchtower: Warm wooden deck, single timber bow limb & golden arrow
                    drawCircle(color = Color(0xFF9A6B3F).copy(alpha = alpha), radius = r * 0.72f, center = c)
                    val limbCenter = c + Offset(dx * r * 0.34f, dy * r * 0.34f)
                    drawLine(
                        color = Color(0xFF5C3A1E).copy(alpha = alpha),
                        start = limbCenter - Offset(px * r * 0.52f, py * r * 0.52f),
                        end = limbCenter + Offset(px * r * 0.52f, py * r * 0.52f),
                        strokeWidth = (r * 0.18f).coerceAtLeast(2.2f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = SovereignGoldBright.copy(alpha = alpha),
                        start = c - Offset(dx * r * 0.22f, dy * r * 0.22f),
                        end = c + Offset(dx * r * 0.96f, dy * r * 0.96f),
                        strokeWidth = (r * 0.20f).coerceAtLeast(2.6f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = ParchmentInk.copy(alpha = alpha), radius = r * 0.22f, center = c)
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
                    // Bowstring
                    drawLine(
                        color = ParchmentInk.copy(alpha = 0.75f * alpha),
                        start = leftTip,
                        end = stringNock,
                        strokeWidth = (r * 0.08f).coerceAtLeast(1.1f)
                    )
                    drawLine(
                        color = ParchmentInk.copy(alpha = 0.75f * alpha),
                        start = rightTip,
                        end = stringNock,
                        strokeWidth = (r * 0.08f).coerceAtLeast(1.1f)
                    )
                    // Swept recurve steel limbs
                    drawLine(
                        color = Color(0xFF94A3B8).copy(alpha = alpha),
                        start = limbBase,
                        end = leftTip,
                        strokeWidth = (r * 0.20f).coerceAtLeast(2.4f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF94A3B8).copy(alpha = alpha),
                        start = limbBase,
                        end = rightTip,
                        strokeWidth = (r * 0.20f).coerceAtLeast(2.4f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.11f, center = leftTip)
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.11f, center = rightTip)
                    // Steel-gold bolt
                    drawLine(
                        color = SovereignGoldBright.copy(alpha = alpha),
                        start = stringNock,
                        end = c + Offset(dx * r * 1.06f, dy * r * 1.06f),
                        strokeWidth = (r * 0.21f).coerceAtLeast(2.8f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.24f, center = c)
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
                    // Wide double-prodded crossbow crossbar
                    val crossCenter = c + Offset(dx * r * 0.36f, dy * r * 0.36f)
                    drawLine(
                        color = Color(0xFFCBD5E1).copy(alpha = alpha),
                        start = crossCenter - Offset(px * r * 0.72f, py * r * 0.72f),
                        end = crossCenter + Offset(px * r * 0.72f, py * r * 0.72f),
                        strokeWidth = (r * 0.20f).coerceAtLeast(2.6f),
                        cap = StrokeCap.Round
                    )
                    // Twin parallel golden bolts!
                    for (sideSign in listOf(-1f, 1f)) {
                        val offset = Offset(px * r * 0.28f * sideSign, py * r * 0.28f * sideSign)
                        drawLine(
                            color = Color(0xFF0F172A).copy(alpha = alpha),
                            start = c + offset - Offset(dx * r * 0.30f, dy * r * 0.30f),
                            end = c + offset + Offset(dx * r * 0.90f, dy * r * 0.90f),
                            strokeWidth = (r * 0.24f).coerceAtLeast(3.0f),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = SovereignGoldBright.copy(alpha = alpha),
                            start = c + offset - Offset(dx * r * 0.22f, dy * r * 0.22f),
                            end = c + offset + Offset(dx * r * 1.08f, dy * r * 1.08f),
                            strokeWidth = (r * 0.16f).coerceAtLeast(2.2f),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.22f, center = c)
                }

                else -> {
                    // Lv.4 Sovereign Ballista: Royal gilded turret, twin torsion arms, glowing azure-gold siege spear
                    drawCircle(color = Color(0xFF1E293B).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawRegularPolygon(c, r * 0.64f, 6, pixelAimAngle, Color(0xFF334155).copy(alpha = alpha))
                    // Ornate swept golden siege ballista arms
                    val armHub = c + Offset(dx * r * 0.38f, dy * r * 0.38f)
                    val leftArm = c + Offset(dx * r * 0.04f - px * r * 0.84f, dy * r * 0.04f - py * r * 0.84f)
                    val rightArm = c + Offset(dx * r * 0.04f + px * r * 0.84f, dy * r * 0.04f + py * r * 0.84f)
                    val nock = c - Offset(dx * r * 0.38f, dy * r * 0.38f)
                    // Glowing energy bowstring
                    drawLine(
                        color = FrostCyan.copy(alpha = 0.85f * alpha),
                        start = leftArm,
                        end = nock,
                        strokeWidth = (r * 0.10f).coerceAtLeast(1.4f)
                    )
                    drawLine(
                        color = FrostCyan.copy(alpha = 0.85f * alpha),
                        start = rightArm,
                        end = nock,
                        strokeWidth = (r * 0.10f).coerceAtLeast(1.4f)
                    )
                    // Heavy gilded torsion limbs
                    drawLine(
                        color = SovereignGold.copy(alpha = alpha),
                        start = armHub,
                        end = leftArm,
                        strokeWidth = (r * 0.24f).coerceAtLeast(3.0f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = SovereignGold.copy(alpha = alpha),
                        start = armHub,
                        end = rightArm,
                        strokeWidth = (r * 0.24f).coerceAtLeast(3.0f),
                        cap = StrokeCap.Round
                    )
                    // Twin glowing torsion coils
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.15f, center = leftArm)
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.15f, center = rightArm)
                    // Royal siege spear rail & blazing spearhead
                    val spearTip = c + Offset(dx * r * 1.24f, dy * r * 1.24f)
                    drawLine(
                        color = Color(0xFFFFFBEB).copy(alpha = alpha),
                        start = nock,
                        end = spearTip,
                        strokeWidth = (r * 0.24f).coerceAtLeast(3.0f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = SovereignGoldBright.copy(alpha = alpha),
                        start = c - Offset(dx * r * 0.15f, dy * r * 0.15f),
                        end = spearTip,
                        strokeWidth = (r * 0.14f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.26f, center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.9f * alpha), radius = r * 0.12f, center = c)
                }
            }
        }

        TowerType.ARCANE -> {
            when (tier) {
                1 -> {
                    // Lv.1 Apprentice Crystal: Single violet diamond crystal
                    val diamond = Path().apply {
                        moveTo(c.x, c.y - r * 0.82f)
                        lineTo(c.x + r * 0.56f, c.y)
                        lineTo(c.x, c.y + r * 0.82f)
                        lineTo(c.x - r * 0.56f, c.y)
                        close()
                    }
                    drawPath(diamond, color = ArcaneViolet.copy(alpha = alpha))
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
                    drawPath(innerDiamond, color = Color(0xFFD8B4FE).copy(alpha = alpha))
                    drawCircle(color = Color.White.copy(alpha = 0.9f * alpha), radius = r * 0.20f, center = c)
                    // 2 orbiting mana motes
                    for (k in 0 until 2) {
                        val a = phaseRad + k * Math.PI.toFloat()
                        val orb = c + Offset(cos(a) * r * 0.78f, sin(a) * r * 0.78f)
                        drawCircle(color = Color(0xFFF3E8FF).copy(alpha = alpha), radius = r * 0.16f, center = orb)
                    }
                }

                3 -> {
                    // Lv.3 Archmage Sanctum: Twin-spired violet prism with gold inlay + 3 orbiting golden-violet runes
                    drawCircle(
                        color = Color(0xFF3B0764).copy(alpha = 0.85f * alpha),
                        radius = r * 0.76f,
                        center = c
                    )
                    drawCircle(
                        color = SovereignGold.copy(alpha = 0.75f * alpha),
                        radius = r * 0.72f,
                        center = c,
                        style = Stroke(
                            width = (r * 0.10f).coerceAtLeast(1.5f),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                        )
                    )
                    // Twin side crystal spires + tall central obelisk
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
                        color = SovereignGoldBright.copy(alpha = 0.85f * alpha),
                        style = Stroke(width = (r * 0.08f).coerceAtLeast(1.2f))
                    )
                    drawCircle(color = Color(0xFFFAF5FF).copy(alpha = alpha), radius = r * 0.26f, center = c)
                    // 3 orbiting runes
                    for (k in 0 until 3) {
                        val a = phaseRad + (k * 2.0 * Math.PI / 3.0).toFloat()
                        val orb = c + Offset(cos(a) * r * 0.86f, sin(a) * r * 0.86f)
                        drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.16f, center = orb)
                        drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.08f, center = orb)
                    }
                }

                else -> {
                    // Lv.4 Astral Nexus: Celestial 6-point astral prism + counter-rotating astrolabe rings + 4 star motes
                    drawCircle(color = Color(0xFF2E1065).copy(alpha = 0.92f * alpha), radius = r * 0.82f, center = c)
                    // Astrolabe rings
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = 0.85f * alpha),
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
                        outerRadius = r * 0.64f,
                        innerRadius = r * 0.28f,
                        points = 6,
                        rotationRad = -phaseRad * 0.35f + (Math.PI / 6.0).toFloat(),
                        color = Color(0xFFE9D5FF).copy(alpha = 0.95f * alpha)
                    )
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.30f, center = c)
                    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.18f, center = c)
                    // 4 blazing astral motes
                    for (k in 0 until 4) {
                        val a = phaseRad + (k * Math.PI / 2.0).toFloat()
                        val orb = c + Offset(cos(a) * r * 0.98f, sin(a) * r * 0.98f)
                        drawCircle(color = Color(0xFFF3E8FF).copy(alpha = alpha), radius = r * 0.16f, center = orb)
                        drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.09f, center = orb)
                    }
                }
            }
        }

        TowerType.FROST -> {
            when (tier) {
                1 -> {
                    // Lv.1 Rime Pillar: Circular glacial basin + 6-point snowflake spokes
                    drawCircle(color = Color(0xFF0E7490).copy(alpha = alpha), radius = r * 0.74f, center = c)
                    for (k in 0..2) {
                        val angle = k * (Math.PI / 3.0)
                        val sx = (cos(angle) * r * 0.74f).toFloat()
                        val sy = (sin(angle) * r * 0.74f).toFloat()
                        drawLine(
                            color = Color(0xFFBAE6FD).copy(alpha = alpha),
                            start = c - Offset(sx, sy),
                            end = c + Offset(sx, sy),
                            strokeWidth = (r * 0.16f).coerceAtLeast(2.2f),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(color = FrostCyan.copy(alpha = alpha), radius = r * 0.28f, center = c)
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
                        outerRadius = r * 0.58f,
                        innerRadius = r * 0.28f,
                        points = 8,
                        rotationRad = 0f,
                        color = Color(0xFFE0F2FE).copy(alpha = alpha)
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.95f * alpha), radius = r * 0.20f, center = c)
                    // 3 orbiting crystal shards
                    for (k in 0 until 3) {
                        val a = -phaseRad + (k * 2.0 * Math.PI / 3.0).toFloat()
                        val sc = c + Offset(cos(a) * r * 0.92f, sin(a) * r * 0.92f)
                        drawRegularPolygon(sc, r * 0.17f, 4, a, Color(0xFFBAE6FD).copy(alpha = alpha))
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
                        outerRadius = r * 0.72f,
                        innerRadius = r * 0.34f,
                        points = 6,
                        rotationRad = -phaseRad * 0.25f,
                        color = Color(0xFFF0F9FF).copy(alpha = alpha)
                    )
                    drawRegularPolygon(c, r * 0.32f, 4, phaseRad * 0.3f, SovereignGoldBright.copy(alpha = alpha))
                    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.18f, center = c)
                    // 4 orbiting ice-crown diamonds
                    for (k in 0 until 4) {
                        val a = -phaseRad + (k * Math.PI / 2.0).toFloat()
                        val sc = c + Offset(cos(a) * r * 1.02f, sin(a) * r * 1.02f)
                        drawRegularPolygon(sc, r * 0.18f, 4, a, Color(0xFFE0F2FE).copy(alpha = alpha))
                    }
                }
            }
        }

        TowerType.BOMBARD -> {
            val dx = cos(pixelAimAngle)
            val dy = sin(pixelAimAngle)
            val px = -dy
            val py = dx

            when (tier) {
                1 -> {
                    // Lv.1 Iron Mortar: Stone platform + single iron cannon barrel + ember core
                    drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = r * 0.75f, center = c)
                    val barrelEnd = c + Offset(dx * r * 1.00f, dy * r * 1.00f)
                    drawLine(
                        color = Color(0xFF0F172A).copy(alpha = alpha),
                        start = c - Offset(dx * r * 0.24f, dy * r * 0.24f),
                        end = barrelEnd,
                        strokeWidth = r * 0.58f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF475569).copy(alpha = alpha),
                        start = c + Offset(dx * r * 0.08f, dy * r * 0.08f),
                        end = c + Offset(dx * r * 0.84f, dy * r * 0.84f),
                        strokeWidth = r * 0.17f,
                        cap = StrokeCap.Round
                    )
                    if (firePulse > 0.15f) {
                        drawCircle(
                            color = SovereignGoldBright.copy(alpha = firePulse * 0.85f * alpha),
                            radius = r * 0.28f,
                            center = barrelEnd
                        )
                    }
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.25f, center = c)
                }

                2 -> {
                    // Lv.2 Reinforced Howitzer: Riveted turret + thicker brass-banded heavy barrel
                    drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = r * 0.78f, center = c)
                    drawCircle(
                        color = Color(0xFF94A3B8).copy(alpha = 0.8f * alpha),
                        radius = r * 0.76f,
                        center = c,
                        style = Stroke(width = (r * 0.10f).coerceAtLeast(1.5f))
                    )
                    val barrelEnd = c + Offset(dx * r * 1.08f, dy * r * 1.08f)
                    drawLine(
                        color = Color(0xFF0F172A).copy(alpha = alpha),
                        start = c - Offset(dx * r * 0.30f, dy * r * 0.30f),
                        end = barrelEnd,
                        strokeWidth = r * 0.66f,
                        cap = StrokeCap.Round
                    )
                    // Two gleaming brass reinforcement bands across the barrel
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
                    if (firePulse > 0.15f) {
                        drawCircle(
                            color = SovereignGoldBright.copy(alpha = firePulse * 0.9f * alpha),
                            radius = r * 0.34f,
                            center = barrelEnd
                        )
                    }
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.30f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.14f, center = c)
                }

                3 -> {
                    // Lv.3 Twin Siege Battery: Armored bunker + TWIN side-by-side heavy cannons + gilded blast shield
                    drawRegularPolygon(c, r * 0.80f, 8, pixelAimAngle, Color(0xFF1E293B).copy(alpha = alpha))
                    for (sideSign in listOf(-1f, 1f)) {
                        val offset = Offset(px * r * 0.32f * sideSign, py * r * 0.32f * sideSign)
                        val start = c + offset - Offset(dx * r * 0.26f, dy * r * 0.26f)
                        val end = c + offset + Offset(dx * r * 1.08f, dy * r * 1.08f)
                        drawLine(
                            color = Color(0xFF090D16).copy(alpha = alpha),
                            start = start,
                            end = end,
                            strokeWidth = r * 0.42f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFF64748B).copy(alpha = alpha),
                            start = c + offset + Offset(dx * r * 0.10f, dy * r * 0.10f),
                            end = c + offset + Offset(dx * r * 0.92f, dy * r * 0.92f),
                            strokeWidth = r * 0.13f,
                            cap = StrokeCap.Round
                        )
                        if (firePulse > 0.15f) {
                            drawCircle(
                                color = SovereignGoldBright.copy(alpha = firePulse * 0.9f * alpha),
                                radius = r * 0.26f,
                                center = end
                            )
                        }
                    }
                    // Gilded armored blast shield across turret front
                    val shield = c + Offset(dx * r * 0.34f, dy * r * 0.34f)
                    drawLine(
                        color = SovereignGold.copy(alpha = alpha),
                        start = shield - Offset(px * r * 0.64f, py * r * 0.64f),
                        end = shield + Offset(px * r * 0.64f, py * r * 0.64f),
                        strokeWidth = (r * 0.18f).coerceAtLeast(2.4f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.32f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.16f, center = c)
                }

                else -> {
                    // Lv.4 Dragonfire Citadel: Gilded fortress, massive triple-banded mega-cannon + twin molten exhaust vents
                    drawRegularPolygon(c, r * 0.84f, 8, pixelAimAngle, Color(0xFF1F2937).copy(alpha = alpha))
                    // Twin rear-flanking molten furnace exhaust vents
                    for (sideSign in listOf(-1f, 1f)) {
                        val vent = c - Offset(dx * r * 0.24f, dy * r * 0.24f) +
                            Offset(px * r * 0.60f * sideSign, py * r * 0.60f * sideSign)
                        drawCircle(color = SovereignGold.copy(alpha = alpha), radius = r * 0.26f, center = vent)
                        drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.17f, center = vent)
                        drawCircle(color = Color(0xFFFEF08A).copy(alpha = alpha), radius = r * 0.08f, center = vent)
                    }
                    // Massive central dragonfire siege barrel
                    val barrelEnd = c + Offset(dx * r * 1.24f, dy * r * 1.24f)
                    drawLine(
                        color = Color(0xFF090D16).copy(alpha = alpha),
                        start = c - Offset(dx * r * 0.34f, dy * r * 0.34f),
                        end = barrelEnd,
                        strokeWidth = r * 0.78f,
                        cap = StrokeCap.Round
                    )
                    // Glowing molten core channel down the barrel
                    drawLine(
                        color = BombardEmber.copy(alpha = 0.85f * alpha),
                        start = c,
                        end = c + Offset(dx * r * 1.10f, dy * r * 1.10f),
                        strokeWidth = r * 0.20f,
                        cap = StrokeCap.Round
                    )
                    // Triple gilded dragon-bands along barrel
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
                    // Blazing muzzle ember
                    drawCircle(
                        color = SovereignGoldBright.copy(alpha = (0.55f + firePulse * 0.45f) * alpha),
                        radius = r * (0.24f + firePulse * 0.20f),
                        center = barrelEnd
                    )
                    // Blazing dragonfire furnace heart
                    drawCircle(color = BombardEmber.copy(alpha = alpha), radius = r * 0.36f, center = c)
                    drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = r * 0.22f, center = c)
                    drawCircle(color = Color.White.copy(alpha = 0.9f * alpha), radius = r * 0.10f, center = c)
                }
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
            // Radiant sovereign crown diamond perched at top of max-tier towers
            val crownPos = Offset(c.x, c.y - r * 1.24f)
            drawRegularPolygon(crownPos, pipRadius * 1.85f, 4, 0f, Color(0xFF141824).copy(alpha = alpha))
            drawRegularPolygon(crownPos, pipRadius * 1.35f, 4, 0f, SovereignGoldBright.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawTroop(troop: TroopEntity, isOnPlayerBoard: Boolean, pulsePhase: Float) {
    val base = toPx(troop.position)
    val unit = min(size.width, size.height)
    val bobY = sin(troop.walkPhase) * unit * 0.009f
    val c = Offset(base.x, base.y + bobY)
    val r = unit * troop.type.visualRadius * 1.72f

    // Team vanguard colors for summoned attackers:
    // Rival-sent summons on player board -> CrimsonBanner; Player-sent summons on rival board -> RoyalAzure
    val teamColor = if (isOnPlayerBoard) CrimsonBanner else RoyalAzure
    val teamGlow = if (isOnPlayerBoard) CrimsonGlow else RoyalAzureGlow
    val trimColor = if (troop.isNeutralWave) StandardWaveTrim else teamColor

    // 1. Ground contact shadow
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(base.x - r * 0.9f, base.y + r * 0.45f),
        size = Size(r * 1.8f, r * 0.7f)
    )

    // 2. Origin identity aura: distinct warm amber/gold standard-wave ring vs. vibrant team vanguard halo
    if (troop.isNeutralWave) {
        drawCircle(
            color = Color(0x880B0F1A),
            radius = r * 1.24f,
            center = c,
            style = Stroke(width = 4.0f)
        )
        drawCircle(
            color = StandardWaveAmber.copy(alpha = 0.92f),
            radius = r * 1.24f,
            center = c,
            style = Stroke(width = 2.2f)
        )
    } else {
        drawCircle(
            color = teamGlow.copy(alpha = 0.24f + 0.12f * pulsePhase),
            radius = r * 1.56f,
            center = c
        )
        drawCircle(
            color = Color(0x990B0F1A),
            radius = r * 1.28f,
            center = c,
            style = Stroke(width = 4.5f)
        )
        drawCircle(
            color = teamColor,
            radius = r * 1.28f,
            center = c,
            style = Stroke(width = 2.8f)
        )
    }

    val bodyColor = when {
        troop.hitFlashTimer > 0.25f -> Color.White
        troop.isSlowed -> Color(0xFF7DD3FC)
        else -> when (troop.type) {
            TroopType.GOBLIN_RAIDER -> Color(0xFF4ADE80)
            TroopType.IRON_FOOTMAN -> Color(0xFFCBD5E1)
            TroopType.WOLF_RIDER -> Color(0xFF94A3B8)
            TroopType.RUNE_GOLEM -> Color(0xFF6B7280)
            TroopType.SIEGE_RAM -> Color(0xFF92400E)
        }
    }

    // 3. Unit silhouette
    when (troop.type) {
        TroopType.SIEGE_RAM -> {
            // Armored wheeled battering ram
            drawRoundRect(
                color = trimColor,
                topLeft = Offset(c.x - r * 1.15f, c.y - r * 0.8f),
                size = Size(r * 2.3f, r * 1.55f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(c.x - r * 0.92f, c.y - r * 0.58f),
                size = Size(r * 1.84f, r * 1.12f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawCircle(
                color = Color(0xFFE2E8F0),
                radius = r * 0.30f,
                center = Offset(c.x + r * 0.58f, c.y)
            )
        }

        TroopType.RUNE_GOLEM -> {
            // Broad basalt colossus with violet-cyan rune core (distinct from standard-wave amber ring)
            drawCircle(color = trimColor, radius = r * 1.06f, center = c)
            drawCircle(color = bodyColor, radius = r * 0.86f, center = c)
            drawCircle(color = ArcaneViolet, radius = r * 0.42f, center = c)
            drawCircle(color = Color(0xFFE9D5FF), radius = r * 0.22f, center = c)
        }

        TroopType.WOLF_RIDER -> {
            // Sleek chevron cavalry silhouette
            val wolf = Path().apply {
                moveTo(c.x + r * 1.1f, c.y)
                lineTo(c.x - r * 0.85f, c.y - r * 0.85f)
                lineTo(c.x - r * 0.45f, c.y)
                lineTo(c.x - r * 0.85f, c.y + r * 0.85f)
                close()
            }
            drawPath(wolf, color = trimColor)
            drawCircle(color = bodyColor, radius = r * 0.46f, center = c)
        }

        TroopType.GOBLIN_RAIDER -> {
            drawCircle(color = trimColor, radius = r * 1.06f, center = c)
            drawCircle(color = bodyColor, radius = r * 0.78f, center = c)
        }

        TroopType.IRON_FOOTMAN -> {
            drawCircle(color = trimColor, radius = r * 1.06f, center = c)
            drawCircle(color = bodyColor, radius = r * 0.78f, center = c)
            // Steel buckler highlight
            drawCircle(
                color = Color(0xFF475569),
                radius = r * 0.35f,
                center = Offset(c.x + r * 0.25f, c.y + r * 0.1f)
            )
        }
    }

    // 4. Enhanced chilled/slowed frost crystal ring & orbiting ice-shard shimmer
    if (troop.isSlowed) {
        val frostRadius = r * 1.40f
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
        val baseAngle = pulsePhase * 0.9f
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

    // 5. Overhead origin badge: diamond crest (standard round wave) vs. forward chevron banner (summoned attacker)
    val badgeY = c.y - r * 1.44f
    if (troop.isNeutralWave) {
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

    // 6. Crisp HP bar above origin marker whenever damaged or for heavy units
    val hpFrac = (troop.hp / troop.maxHp).coerceIn(0f, 1f)
    if (hpFrac < 0.99f || troop.type == TroopType.RUNE_GOLEM || troop.type == TroopType.SIEGE_RAM) {
        val barW = r * 2.2f
        val barH = (unit * 0.017f).coerceAtLeast(3.5f)
        val barY = (badgeY - r * 0.58f - barH).coerceAtLeast(3f)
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
    }
}

private fun DrawScope.drawVisualEffect(effect: VisualEffect, textPaint: Paint) {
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
    TowerType.BOMBARD -> BombardEmber
}
