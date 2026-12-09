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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Custom Jetpack Compose Canvas rendering one kingdom's tabletop battlefield:
 * terrain contours, winding cobblestone road, spawn gate, castle bastion, 6 build plots,
 * upgradeable fantasy towers, marching troops, homing projectiles, and floating gold/eco combat text.
 */
@Composable
fun BattleArenaCanvas(
    kingdom: KingdomState,
    isInteractive: Boolean,
    selectedPlotIndex: Int?,
    previewTowerType: TowerType?,
    onPlotTapped: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "arena_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "plot_glow_phase"
    )

    val floatingTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val tapModifier = if (isInteractive) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                val normTap = Vec2(offset.x / size.width.toFloat(), offset.y / size.height.toFloat())
                var nearestIdx: Int? = null
                var bestDist = 0.115f
                ArenaMapLayout.buildPlots.forEachIndexed { idx, plot ->
                    val d = normTap.distanceTo(plot)
                    if (d < bestDist) {
                        bestDist = d
                        nearestIdx = idx
                    }
                }
                onPlotTapped(nearestIdx)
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
        drawSpawnGate(isPlayer, pulsePhase)
        drawCastleFortress(kingdom, isPlayer, pulsePhase)

        // Draw range preview ring under towers so towers remain crisp on top
        if (isInteractive && selectedPlotIndex != null) {
            val plot = ArenaMapLayout.buildPlots[selectedPlotIndex]
            val existing = kingdom.towers[selectedPlotIndex]
            val range = existing?.type?.rangeAt(existing.level)
                ?: previewTowerType?.rangeAt(1)
            val accentColor = existing?.type?.accentColor()
                ?: previewTowerType?.accentColor()
                ?: SovereignGold
            if (range != null) {
                drawRangeIndicator(plot, range, accentColor)
            }
        }

        // Draw all 6 build plots and any constructed towers
        ArenaMapLayout.buildPlots.forEachIndexed { idx, plot ->
            val tower = kingdom.towers[idx]
            val isSelected = isInteractive && selectedPlotIndex == idx
            drawBuildPlotBase(plot, isPlayer, isInteractive, isSelected, tower == null, pulsePhase)
            if (tower != null) {
                drawTower(plot, tower, isPlayer)
            }
        }

        // Draw active marching troops
        kingdom.troops.forEach { troop ->
            if (troop.progress >= -0.02f) {
                drawTroop(troop, isPlayer)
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

private fun DrawScope.toPx(v: Vec2): Offset = Offset(v.x * size.width, v.y * size.height)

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

    // Decorative corner pines (Player) or twilight crags (Rival) tucked outside path/plots
    val decorPositions = listOf(
        Vec2(0.06f, 0.72f),
        Vec2(0.09f, 0.84f),
        Vec2(0.93f, 0.78f),
        Vec2(0.49f, 0.91f),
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

private fun DrawScope.drawSpawnGate(isPlayer: Boolean, pulsePhase: Float) {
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

private fun DrawScope.drawRangeIndicator(plot: Vec2, range: Float, color: Color) {
    val c = toPx(plot)
    val rx = range * size.width
    val ry = range * size.height
    drawOval(
        color = color.copy(alpha = 0.14f),
        topLeft = Offset(c.x - rx, c.y - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    drawOval(
        color = color.copy(alpha = 0.72f),
        topLeft = Offset(c.x - rx, c.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(
            width = 2.5f,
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
    val padRadius = unit * 0.072f

    if (isSelected) {
        drawCircle(
            color = SovereignGold.copy(alpha = 0.28f + 0.2f * pulsePhase),
            radius = padRadius * 1.45f,
            center = c
        )
        drawCircle(
            color = SovereignGoldBright,
            radius = padRadius * 1.24f,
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

private fun DrawScope.drawTower(plot: Vec2, tower: TowerEntity, isPlayer: Boolean) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val r = unit * (0.062f + tower.level * 0.006f)
    val accent = tower.type.accentColor()
    val factionColor = if (isPlayer) RoyalAzure else CrimsonBanner

    // Firing recoil flash aura
    if (tower.firePulse > 0.05f) {
        drawCircle(
            color = accent.copy(alpha = tower.firePulse * 0.45f),
            radius = r * (1.2f + (1f - tower.firePulse) * 0.5f),
            center = c
        )
    }

    // Outer faction ring
    drawCircle(color = factionColor, radius = r * 1.06f, center = c)
    // Stone tower core
    drawCircle(color = Color(0xFF1E2638), radius = r * 0.88f, center = c)

    when (tower.type) {
        TowerType.ARCHER -> {
            // Wooden archer bastion with aiming bow arm
            drawCircle(color = Color(0xFF9A6B3F), radius = r * 0.72f, center = c)
            val dx = cos(tower.aimAngleRadians)
            val dy = sin(tower.aimAngleRadians)
            drawLine(
                color = SovereignGoldBright,
                start = c - Offset(dx * r * 0.2f, dy * r * 0.2f),
                end = c + Offset(dx * r * 0.95f, dy * r * 0.95f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
            drawCircle(color = ParchmentInk, radius = r * 0.24f, center = c)
        }

        TowerType.ARCANE -> {
            // Floating violet diamond crystal spire
            val diamond = Path().apply {
                moveTo(c.x, c.y - r * 0.82f)
                lineTo(c.x + r * 0.58f, c.y)
                lineTo(c.x, c.y + r * 0.82f)
                lineTo(c.x - r * 0.58f, c.y)
                close()
            }
            drawPath(diamond, color = ArcaneViolet)
            drawCircle(color = Color(0xFFE9D5FF), radius = r * 0.28f, center = c)
        }

        TowerType.FROST -> {
            // Glacial 6-point frost obelisk
            drawCircle(color = Color(0xFF0E7490), radius = r * 0.74f, center = c)
            for (k in 0..2) {
                val angle = k * (Math.PI / 3.0)
                val sx = (cos(angle) * r * 0.75f).toFloat()
                val sy = (sin(angle) * r * 0.75f).toFloat()
                drawLine(
                    color = Color(0xFFBAE6FD),
                    start = c - Offset(sx, sy),
                    end = c + Offset(sx, sy),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color = FrostCyan, radius = r * 0.30f, center = c)
        }

        TowerType.BOMBARD -> {
            // Heavy iron mortar barrel pointing toward target
            drawCircle(color = Color(0xFF334155), radius = r * 0.76f, center = c)
            val dx = cos(tower.aimAngleRadians)
            val dy = sin(tower.aimAngleRadians)
            drawLine(
                color = Color(0xFF0F172A),
                start = c - Offset(dx * r * 0.25f, dy * r * 0.25f),
                end = c + Offset(dx * r * 0.98f, dy * r * 0.98f),
                strokeWidth = r * 0.62f,
                cap = StrokeCap.Round
            )
            drawCircle(color = BombardEmber, radius = r * 0.26f, center = c)
        }
    }

    // Golden tier pips along bottom rim of tower (1..3)
    val pipRadius = unit * 0.013f
    val pipSpacing = pipRadius * 2.7f
    val startX = c.x - ((tower.level - 1) * pipSpacing * 0.5f)
    val pipY = c.y + r * 1.18f
    for (i in 0 until tower.level) {
        drawCircle(
            color = Color(0xFF141824),
            radius = pipRadius * 1.35f,
            center = Offset(startX + i * pipSpacing, pipY)
        )
        drawCircle(
            color = SovereignGoldBright,
            radius = pipRadius,
            center = Offset(startX + i * pipSpacing, pipY)
        )
    }
}

private fun DrawScope.drawTroop(troop: TroopEntity, isOnPlayerBoard: Boolean) {
    val base = toPx(troop.position)
    val unit = min(size.width, size.height)
    val bobY = sin(troop.walkPhase) * unit * 0.010f
    val c = Offset(base.x, base.y + bobY)
    val r = unit * troop.type.visualRadius * 1.75f

    // Attacker color: Neutral waves wear bronze-amber; Rival troops on Player board wear Crimson; Player troops on Rival board wear Azure
    val trimColor = when {
        troop.isNeutralWave -> SovereignGold
        isOnPlayerBoard -> CrimsonBanner
        else -> RoyalAzure
    }

    // Ground contact shadow
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(base.x - r * 0.9f, base.y + r * 0.45f),
        size = Size(r * 1.8f, r * 0.7f)
    )

    // Frost aura ring when slowed
    if (troop.isSlowed) {
        drawCircle(
            color = FrostCyan.copy(alpha = 0.45f),
            radius = r * 1.32f,
            center = c,
            style = Stroke(width = 2.5f)
        )
    }

    val bodyColor = when {
        troop.hitFlashTimer > 0.25f -> Color.White
        troop.isSlowed -> Color(0xFF7DD3FC)
        else -> when (troop.type) {
            TroopType.GOBLIN_RAIDER -> Color(0xFF4ADE80)
            TroopType.IRON_FOOTMAN -> Color(0xFFCBD5E1)
            TroopType.WOLF_RIDER -> Color(0xFF94A3B8)
            TroopType.RUNE_GOLEM -> Color(0xFF78716C)
            TroopType.SIEGE_RAM -> Color(0xFF92400E)
        }
    }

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
            drawCircle(color = SovereignGoldBright, radius = r * 0.34f, center = Offset(c.x + r * 0.6f, c.y))
        }

        TroopType.RUNE_GOLEM -> {
            // Broad stone colossus with glowing rune core
            drawCircle(color = trimColor, radius = r * 1.08f, center = c)
            drawCircle(color = bodyColor, radius = r * 0.88f, center = c)
            drawCircle(color = SovereignGold, radius = r * 0.32f, center = c)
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

        else -> {
            // Goblin Raider & Iron Footman circular crest tokens
            drawCircle(color = trimColor, radius = r * 1.08f, center = c)
            drawCircle(color = bodyColor, radius = r * 0.78f, center = c)
            if (troop.type == TroopType.IRON_FOOTMAN) {
                // Steel shield highlight
                drawCircle(
                    color = Color(0xFF475569),
                    radius = r * 0.35f,
                    center = Offset(c.x + r * 0.25f, c.y + r * 0.1f)
                )
            }
        }
    }

    // Crisp HP bar above troop whenever damaged or for heavy units
    val hpFrac = (troop.hp / troop.maxHp).coerceIn(0f, 1f)
    if (hpFrac < 0.99f || troop.type == TroopType.RUNE_GOLEM || troop.type == TroopType.SIEGE_RAM) {
        val barW = r * 2.2f
        val barH = (unit * 0.017f).coerceAtLeast(3.5f)
        val barTopLeft = Offset(c.x - barW * 0.5f, c.y - r * 1.48f)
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
    when (proj.sourceTowerType) {
        TowerType.ARCHER -> {
            val prev = toPx(proj.from)
            val dx = p.x - prev.x
            val dy = p.y - prev.y
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            drawLine(
                color = SovereignGoldBright,
                start = Offset(p.x - ux * unit * 0.045f, p.y - uy * unit * 0.045f),
                end = p,
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
        }

        TowerType.ARCANE -> {
            drawCircle(color = ArcaneViolet.copy(alpha = 0.4f), radius = unit * 0.036f, center = p)
            drawCircle(color = Color(0xFFF3E8FF), radius = unit * 0.018f, center = p)
        }

        TowerType.BOMBARD -> {
            drawCircle(color = BombardEmber.copy(alpha = 0.5f), radius = unit * 0.038f, center = p)
            drawCircle(color = Color(0xFF1E293B), radius = unit * 0.025f, center = p)
        }

        TowerType.FROST -> {
            drawCircle(color = FrostCyan, radius = unit * 0.022f, center = p)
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
            drawCircle(
                color = SovereignGoldBright.copy(alpha = alpha * 0.7f),
                radius = unit * effect.radius * (0.6f + t * 0.9f),
                center = p,
                style = Stroke(width = 2.5f)
            )
        }

        EffectKind.ARCANE_CHAIN -> {
            val end = effect.secondaryPosition?.let { toPx(it) } ?: return
            drawLine(
                color = ArcaneViolet.copy(alpha = alpha),
                start = p,
                end = end,
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = alpha * 0.9f),
                start = p,
                end = end,
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
        }

        EffectKind.FROST_NOVA -> {
            val rx = effect.radius * size.width * (0.25f + 0.75f * t)
            val ry = effect.radius * size.height * (0.25f + 0.75f * t)
            drawOval(
                color = FrostCyan.copy(alpha = alpha * 0.25f),
                topLeft = Offset(p.x - rx, p.y - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            drawOval(
                color = Color(0xFFBAE6FD).copy(alpha = alpha * 0.85f),
                topLeft = Offset(p.x - rx, p.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 3f)
            )
        }

        EffectKind.BOMBARD_BLAST -> {
            val rx = effect.radius * size.width * (0.35f + 0.7f * t)
            val ry = effect.radius * size.height * (0.35f + 0.7f * t)
            drawOval(
                color = BombardEmber.copy(alpha = alpha * 0.42f),
                topLeft = Offset(p.x - rx, p.y - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            drawOval(
                color = SovereignGoldBright.copy(alpha = alpha * 0.9f),
                topLeft = Offset(p.x - rx * 0.6f, p.y - ry * 0.6f),
                size = Size(rx * 1.2f, ry * 1.2f),
                style = Stroke(width = 3f)
            )
        }

        EffectKind.GOLD_BOUNTY, EffectKind.ECO_GAIN, EffectKind.CASTLE_BREACH -> {
            val text = effect.label ?: return
            val floatY = p.y - (t * unit * 0.14f)
            val textColor = when (effect.kind) {
                EffectKind.GOLD_BOUNTY -> SovereignGoldBright
                EffectKind.ECO_GAIN -> EmeraldEco
                EffectKind.CASTLE_BREACH -> CrimsonGlow
                else -> ParchmentInk
            }
            textPaint.textSize = (unit * 0.068f).coerceIn(22f, 36f)
            // Subtle dark outline shadow for readability over bright meadows
            textPaint.color = Color(0xFF0A0D14).copy(alpha = alpha * 0.85f).toArgb()
            drawContext.canvas.nativeCanvas.drawText(text, p.x + 2f, floatY + 2f, textPaint)
            textPaint.color = textColor.copy(alpha = alpha).toArgb()
            drawContext.canvas.nativeCanvas.drawText(text, p.x, floatY, textPaint)
        }
    }
}

fun TowerType.accentColor(): Color = when (this) {
    TowerType.ARCHER -> SovereignGold
    TowerType.ARCANE -> ArcaneViolet
    TowerType.FROST -> FrostCyan
    TowerType.BOMBARD -> BombardEmber
}
