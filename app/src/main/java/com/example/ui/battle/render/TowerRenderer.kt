package com.example.ui.battle.render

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
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.Vec2
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.PyreEmberGlow
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Kingdom Rush–inspired 2.5D storybook tower renderer.
 * Every tower rises vertically upward in 3/4 oblique perspective with cast ground shadows,
 * comic-ink outlines, shaded masonry/timber courses, faction banners, and animated defenders/weapons
 * across all 5 tower types x 4 visual evolution tiers.
 */
internal fun DrawScope.drawTower25D(
    plot: Vec2,
    tower: TowerEntity,
    isPlayer: Boolean,
    isOvercharged: Boolean,
    pulsePhase: Float,
    spinPhase: Float,
    sprites: ArenaSpriteBank? = null
) {
    val c = toPx(plot)
    val unit = min(size.width, size.height)
    val r = unit * when (tower.level) {
        1 -> 0.060f
        2 -> 0.065f
        3 -> 0.071f
        else -> 0.082f
    }
    if (isOvercharged) {
        drawOverchargeTowerAura(c, r, pulsePhase, spinPhase)
    }
    drawTowerMiniature25D(
        baseCenter = Offset(c.x, c.y + r * 0.14f),
        radius = r,
        type = tower.type,
        level = tower.level,
        isPlayer = isPlayer,
        pixelAimAngle = aspectCorrectAngle(tower.aimAngleRadians),
        firePulse = tower.firePulse,
        upgradeFlash = tower.upgradeFlash,
        pulsePhase = pulsePhase,
        orbitPhase = spinPhase,
        alpha = 1f,
        drawTierPips = true,
        pipUnit = unit,
        sprites = sprites,
        branch = tower.branch
    )
    if (isOvercharged) {
        drawOverchargeSparks(c, r, spinPhase)
    }
}

private fun DrawScope.drawOverchargeTowerAura(
    center: Offset,
    r: Float,
    pulsePhase: Float,
    spinPhase: Float
) {
    val spinRad = spinPhase * (PI * 2.0).toFloat()
    val rx = r * (1.55f + 0.10f * pulsePhase)
    val ry = r * (0.95f + 0.06f * pulsePhase)
    drawOval(
        color = SovereignGoldBright.copy(alpha = 0.22f + 0.12f * pulsePhase),
        topLeft = Offset(center.x - rx, center.y - ry + r * 0.12f),
        size = Size(rx * 2f, ry * 2f)
    )
    drawOval(
        color = SovereignGoldBright.copy(alpha = 0.85f),
        topLeft = Offset(center.x - r * 1.38f, center.y - r * 0.80f + r * 0.12f),
        size = Size(r * 2.76f, r * 1.60f),
        style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f), phase = spinRad * 8f))
    )
}

private fun DrawScope.drawOverchargeSparks(center: Offset, r: Float, spinPhase: Float) {
    val spinRad = spinPhase * (PI * 2.0).toFloat()
    for (k in 0 until 3) {
        val a = spinRad * 1.6f + k * (2.0 * PI / 3.0).toFloat()
        val sx = center.x + cos(a) * r * 1.15f
        val sy = center.y - r * 0.35f + sin(a) * r * 0.58f
        drawCircle(color = FrostCyan.copy(alpha = 0.7f), radius = (r * 0.16f).coerceAtLeast(2f), center = Offset(sx, sy))
        drawCircle(color = Color.White, radius = (r * 0.08f).coerceAtLeast(1.1f), center = Offset(sx, sy))
    }
}

private fun lv4BranchAuraColor(type: TowerType, branch: com.example.game.model.TowerBranch): Color = when (type) {
    TowerType.ARCHER -> if (branch == com.example.game.model.TowerBranch.B) Color(0xFF22C55E) else SovereignGoldBright
    TowerType.ARCANE -> if (branch == com.example.game.model.TowerBranch.B) Color(0xFFE11D48) else ArcaneViolet
    TowerType.FROST -> if (branch == com.example.game.model.TowerBranch.B) Color(0xFF38BDF8) else Color(0xFFBAE6FD)
    TowerType.BOMBARD -> if (branch == com.example.game.model.TowerBranch.B) Color(0xFFF59E0B) else BombardEmber
    TowerType.PYRE -> if (branch == com.example.game.model.TowerBranch.B) Color(0xFFFEF08A) else PyreFlame
}

/**
 * Shared 2.5D architectural miniature renderer used both on the live battlefield and in
 * [com.example.ui.battle.TowerVisualPreview] (Build Dock, Inspect Dock, and Codex).
 */
internal fun DrawScope.drawTowerMiniature25D(
    baseCenter: Offset,
    radius: Float,
    type: TowerType,
    level: Int,
    isPlayer: Boolean,
    pixelAimAngle: Float,
    firePulse: Float,
    upgradeFlash: Float,
    pulsePhase: Float,
    orbitPhase: Float,
    alpha: Float,
    drawTierPips: Boolean,
    pipUnit: Float,
    sprites: ArenaSpriteBank? = null,
    branch: com.example.game.model.TowerBranch = com.example.game.model.TowerBranch.A
) {
    val c = baseCenter
    val r = radius
    val tier = level.coerceIn(1, TowerType.MAX_LEVEL)
    val accent = if (tier >= TowerType.MAX_LEVEL) lv4BranchAuraColor(type, branch) else towerAccentColor(type)
    val faction = if (isPlayer) RoyalAzure else CrimsonBanner
    val factionGlow = if (isPlayer) RoyalAzureGlow else CrimsonGlow
    val ink = RenderTokens.InkOutline.copy(alpha = alpha)
    val outlineW = (r * 0.11f).coerceIn(1.3f, 2.8f)
    val orbitRad = orbitPhase * (PI * 2.0).toFloat()

    // 1. Directional cast ground shadow (sunlight from top-left -> shadow extends down-right)
    drawOval(
        color = RenderTokens.SoftShadow.copy(alpha = 0.44f * alpha),
        topLeft = Offset(c.x - r * 0.92f, c.y - r * 0.16f),
        size = Size(r * 2.24f, r * 1.06f)
    )

    // 2. Upgrade starburst aura & firing recoil aura
    if (upgradeFlash > 0.02f) {
        val burstR = r * (1.42f + (1f - upgradeFlash) * 0.95f)
        drawCircle(color = accent.copy(alpha = upgradeFlash * 0.44f * alpha), radius = burstR, center = Offset(c.x, c.y - r * 0.45f))
        drawCircle(color = Color.White.copy(alpha = upgradeFlash * 0.85f * alpha), radius = burstR * 0.90f, center = Offset(c.x, c.y - r * 0.45f), style = Stroke(width = 2.8f))
    }
    if (firePulse > 0.05f) {
        drawCircle(
            color = accent.copy(alpha = firePulse * (0.30f + tier * 0.05f) * alpha),
            radius = r * (1.15f + (1f - firePulse) * 0.48f),
            center = Offset(c.x, c.y - r * 0.45f)
        )
    }

    // 3. Dramatic Lv.4 Specialization Aura (branch-colored pulsing sovereign halo & runic rim)
    if (tier >= 4) {
        val auraRx = r * (1.48f + 0.08f * pulsePhase)
        val auraRy = r * (0.72f + 0.04f * pulsePhase)
        drawOval(
            color = accent.copy(alpha = (0.24f + 0.14f * pulsePhase) * alpha),
            topLeft = Offset(c.x - auraRx, c.y - auraRy + r * 0.08f),
            size = Size(auraRx * 2f, auraRy * 2f)
        )
        drawOval(
            color = accent.copy(alpha = (0.72f + 0.22f * pulsePhase) * alpha),
            topLeft = Offset(c.x - r * 1.24f, c.y - r * 0.52f + r * 0.10f),
            size = Size(r * 2.48f, r * 1.04f),
            style = Stroke(width = (r * 0.08f).coerceIn(1.6f, 2.8f))
        )
    }

    // 4. Realistic 2.5D Sprite (when available) or procedural vector fallback
    val sprite = sprites?.towerSprite(type, tier, branch)
    if (sprite != null) {
        if (!isPlayer) {
            // Subtle crimson base rim cue so Rival towers stay immediately readable on Rival board
            drawOval(
                color = CrimsonBanner.copy(alpha = 0.42f * alpha),
                topLeft = Offset(c.x - r * 1.10f, c.y - r * 0.24f),
                size = Size(r * 2.20f, r * 0.92f),
                style = Stroke(width = (r * 0.09f).coerceIn(1.5f, 2.8f))
            )
        }
        val recoilScale = 1f + firePulse * 0.06f + upgradeFlash * 0.08f
        val spriteHeight = r * when (tier) {
            1 -> 2.38f
            2 -> 2.58f
            3 -> 2.78f
            else -> 3.22f
        } * recoilScale
        val colorFilter = when {
            upgradeFlash > 0.20f -> androidx.compose.ui.graphics.ColorFilter.tint(
                accent.copy(alpha = (upgradeFlash * 0.38f).coerceAtMost(0.42f)),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            firePulse > 0.25f -> androidx.compose.ui.graphics.ColorFilter.tint(
                accent.copy(alpha = (firePulse * 0.24f).coerceAtMost(0.26f)),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            else -> null
        }
        drawBottomAnchoredSprite(
            image = sprite,
            footAnchor = Offset(c.x, c.y + r * 0.56f),
            targetHeight = spriteHeight,
            maxWidth = r * 3.05f * recoilScale,
            alpha = alpha,
            colorFilter = colorFilter
        )
        // Subtle orbiting specialization motes on Lv.4 citadels
        if (tier >= 4 && alpha > 0.85f) {
            for (m in 0 until 2) {
                val a = orbitRad + m * PI.toFloat()
                val mx = c.x + cos(a) * r * 1.05f
                val my = c.y - r * 1.15f + sin(a) * r * 0.34f
                drawCircle(color = accent.copy(alpha = 0.55f), radius = (r * 0.14f).coerceIn(2.2f, 4.5f), center = Offset(mx, my))
                drawCircle(color = Color.White.copy(alpha = 0.90f), radius = (r * 0.07f).coerceIn(1.1f, 2.3f), center = Offset(mx, my))
            }
        }
    } else {
        // Stepped 2.5D Stone/Timber Plinth Foundation
        drawTowerPlinth25D(c, r, tier, isPlayer, faction, ink, outlineW, alpha)

        // Tower-Specific Vertical 2.5D Architecture & Animated Crew/Weapon
        when (type) {
            TowerType.ARCHER -> drawArcherTower25D(c, r, tier, isPlayer, faction, factionGlow, pixelAimAngle, firePulse, pulsePhase, ink, outlineW, alpha)
            TowerType.ARCANE -> drawArcaneTower25D(c, r, tier, isPlayer, faction, firePulse, pulsePhase, orbitRad, ink, outlineW, alpha)
            TowerType.FROST -> drawFrostTower25D(c, r, tier, isPlayer, faction, firePulse, pulsePhase, orbitRad, ink, outlineW, alpha)
            TowerType.PYRE -> drawPyreTower25D(c, r, tier, isPlayer, faction, firePulse, pulsePhase, orbitRad, ink, outlineW, alpha)
            TowerType.BOMBARD -> drawBombardTower25D(c, r, tier, isPlayer, faction, pixelAimAngle, firePulse, pulsePhase, ink, outlineW, alpha)
        }
    }

    // 6. Golden tier stars/pips along bottom rim (1..4) — Lv.4 uses branch accent crown pip
    if (drawTierPips) {
        val pipR = (pipUnit * 0.0115f).coerceIn(2.2f, 5.0f)
        val spacing = pipR * 2.6f
        val startX = c.x - ((tier - 1) * spacing * 0.5f)
        val pipY = c.y + r * 0.68f
        for (i in 0 until tier) {
            val pc = Offset(startX + i * spacing, pipY)
            drawCircle(color = Color(0xFF12101A).copy(alpha = alpha), radius = pipR * 1.42f, center = pc)
            drawCircle(
                color = if (tier >= TowerType.MAX_LEVEL) accent.copy(alpha = alpha) else SovereignGoldBright.copy(alpha = alpha),
                radius = pipR,
                center = pc
            )
        }
    }
}

private fun DrawScope.drawTowerPlinth25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    val stoneLight = (if (isPlayer) RenderTokens.StoneLight else RenderTokens.RivalStoneLight).copy(alpha = alpha)
    val stoneMid = (if (isPlayer) RenderTokens.StoneMid else RenderTokens.RivalStoneMid).copy(alpha = alpha)
    val stoneDark = (if (isPlayer) RenderTokens.StoneDark else RenderTokens.RivalStoneDark).copy(alpha = alpha)
    val plinthW = r * (1.84f + tier * 0.06f)
    val plinthH = r * 0.84f
    val topLeft = Offset(c.x - plinthW * 0.5f, c.y - plinthH * 0.32f)

    // Lower stone skirt
    drawOval(color = stoneDark, topLeft = Offset(topLeft.x, topLeft.y + r * 0.10f), size = Size(plinthW, plinthH))
    drawOval(color = ink, topLeft = Offset(topLeft.x, topLeft.y + r * 0.10f), size = Size(plinthW, plinthH), style = Stroke(width = outlineW))

    // Upper stone rim with directional light gradient
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(stoneLight, stoneMid, stoneDark),
            start = Offset(topLeft.x, topLeft.y),
            end = Offset(topLeft.x + plinthW, topLeft.y + plinthH)
        ),
        topLeft = topLeft,
        size = Size(plinthW, plinthH * 0.88f)
    )
    // Faction banner stripe around plinth edge
    drawOval(
        color = if (tier >= 3) SovereignGold.copy(alpha = 0.90f * alpha) else faction.copy(alpha = 0.85f * alpha),
        topLeft = Offset(topLeft.x + r * 0.08f, topLeft.y + r * 0.05f),
        size = Size(plinthW - r * 0.16f, plinthH * 0.78f),
        style = Stroke(width = (r * 0.11f).coerceAtLeast(1.4f))
    )
    drawOval(color = ink, topLeft = topLeft, size = Size(plinthW, plinthH * 0.88f), style = Stroke(width = outlineW * 0.85f))
}

/** Helper drawing a shaded 2.5D stone/timber tower cylinder/tapered body rising upward from [c]. */
private fun DrawScope.drawKeepBody25D(
    c: Offset,
    bottomHalfW: Float,
    topHalfW: Float,
    height: Float,
    leftColor: Color,
    midColor: Color,
    rightColor: Color,
    ink: Color,
    outlineW: Float,
    brickCourses: Int = 2
) {
    val bodyPath = Path().apply {
        moveTo(c.x - bottomHalfW, c.y + height * 0.06f)
        lineTo(c.x - topHalfW, c.y - height)
        lineTo(c.x + topHalfW, c.y - height)
        lineTo(c.x + bottomHalfW, c.y + height * 0.06f)
        quadraticTo(c.x, c.y + height * 0.24f, c.x - bottomHalfW, c.y + height * 0.06f)
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(leftColor, midColor, rightColor),
            startX = c.x - bottomHalfW,
            endX = c.x + bottomHalfW
        )
    )
    // Subtle staggered masonry mortar courses
    for (i in 1..brickCourses) {
        val frac = i.toFloat() / (brickCourses + 1)
        val y = c.y - height * frac
        val hw = bottomHalfW + (topHalfW - bottomHalfW) * frac
        drawLine(
            color = ink.copy(alpha = ink.alpha * 0.30f),
            start = Offset(c.x - hw * 0.92f, y),
            end = Offset(c.x + hw * 0.92f, y),
            strokeWidth = (outlineW * 0.50f).coerceAtLeast(0.8f)
        )
        // Staggered vertical stone block seams
        val nextFrac = (i + 1).toFloat() / (brickCourses + 1)
        val yTop = c.y - height * nextFrac
        val cols = if (i % 2 == 0) listOf(-0.42f, 0.22f) else listOf(-0.18f, 0.46f)
        cols.forEach { cxFrac ->
            val bx = c.x + hw * cxFrac
            drawLine(
                color = ink.copy(alpha = ink.alpha * 0.24f),
                start = Offset(bx, y),
                end = Offset(bx, yTop),
                strokeWidth = (outlineW * 0.45f).coerceAtLeast(0.75f)
            )
        }
    }
    drawPath(bodyPath, color = ink, style = Stroke(width = outlineW, join = StrokeJoin.Round))
}

// =================================================================================================
// 1. ARCHER SPIRE (Watchtower -> Marksman Bastion -> Twin-Bolt Keep -> Sovereign Ballista)
// =================================================================================================
private fun DrawScope.drawArcherTower25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    factionGlow: Color,
    pixelAimAngle: Float,
    firePulse: Float,
    pulsePhase: Float,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    val wallH = r * (0.92f + tier * 0.14f)
    val botW = r * (0.64f + tier * 0.04f)
    val topW = r * (0.58f + tier * 0.05f)
    val deckY = c.y - wallH

    // Body material evolves: Timber (Lv.1) -> Stone + Timber (Lv.2) -> White-Stone Keep (Lv.3) -> Gilded Citadel (Lv.4)
    val leftCol = when (tier) {
        1 -> RenderTokens.WoodLight.copy(alpha = alpha)
        2 -> (if (isPlayer) RenderTokens.StoneLight else RenderTokens.RivalStoneLight).copy(alpha = alpha)
        3 -> Color(0xFFE7E2D6).copy(alpha = alpha)
        else -> Color(0xFFF3EFE4).copy(alpha = alpha)
    }
    val midCol = when (tier) {
        1 -> RenderTokens.WoodMid.copy(alpha = alpha)
        2 -> (if (isPlayer) RenderTokens.StoneMid else RenderTokens.RivalStoneMid).copy(alpha = alpha)
        3 -> Color(0xFFBDB7AB).copy(alpha = alpha)
        else -> Color(0xFFD1C9B8).copy(alpha = alpha)
    }
    val rightCol = when (tier) {
        1 -> RenderTokens.WoodDark.copy(alpha = alpha)
        2 -> (if (isPlayer) RenderTokens.StoneDark else RenderTokens.RivalStoneDark).copy(alpha = alpha)
        3 -> Color(0xFF7B766E).copy(alpha = alpha)
        else -> Color(0xFF8C826E).copy(alpha = alpha)
    }

    drawKeepBody25D(c, botW, topW, wallH, leftCol, midCol, rightCol, ink, outlineW, brickCourses = if (tier == 1) 1 else 2)

    if (tier == 1) {
        // Timber corner struts & diagonal X-brace on Lv.1 wooden watchtower
        drawLine(RenderTokens.WoodDark.copy(alpha = 0.85f * alpha), Offset(c.x - botW * 0.62f, c.y), Offset(c.x + topW * 0.62f, deckY + r * 0.12f), strokeWidth = (r * 0.11f).coerceAtLeast(1.4f))
        drawLine(RenderTokens.WoodDark.copy(alpha = 0.85f * alpha), Offset(c.x + botW * 0.62f, c.y), Offset(c.x - topW * 0.62f, deckY + r * 0.12f), strokeWidth = (r * 0.11f).coerceAtLeast(1.4f))
    }

    // Arched doorway / arrow slit on front wall
    val slitW = r * 0.22f
    val slitH = r * 0.36f
    drawRoundRect(
        color = Color(0xFF1A1624).copy(alpha = alpha),
        topLeft = Offset(c.x - slitW * 0.5f, c.y - wallH * 0.52f),
        size = Size(slitW, slitH),
        cornerRadius = CornerRadius(slitW * 0.5f, slitW * 0.5f)
    )
    if (tier >= 2) {
        // Hanging faction heraldic tapestry banner on front wall
        val bW = r * 0.30f
        val bH = r * 0.42f
        val banner = Path().apply {
            moveTo(c.x - bW * 0.5f, deckY + r * 0.14f)
            lineTo(c.x + bW * 0.5f, deckY + r * 0.14f)
            lineTo(c.x + bW * 0.5f, deckY + r * 0.14f + bH)
            lineTo(c.x, deckY + r * 0.14f + bH * 0.78f)
            lineTo(c.x - bW * 0.5f, deckY + r * 0.14f + bH)
            close()
        }
        drawFilledOutlinedPath(banner, faction.copy(alpha = alpha), ink, outlineW * 0.7f)
        if (tier >= 3) {
            drawCircle(color = SovereignGoldBright.copy(alpha = alpha), radius = bW * 0.22f, center = Offset(c.x, deckY + r * 0.29f))
        }
    }

    // Top fighting deck & crenellations/parapet
    val deckW = topW * 2.28f
    val deckH = r * 0.44f
    val deckFill = if (tier == 1) RenderTokens.WoodMid.copy(alpha = alpha) else Color(0xFF334155).copy(alpha = alpha)
    drawOval(color = deckFill, topLeft = Offset(c.x - deckW * 0.5f, deckY - deckH * 0.5f), size = Size(deckW, deckH))
    drawOval(color = ink, topLeft = Offset(c.x - deckW * 0.5f, deckY - deckH * 0.5f), size = Size(deckW, deckH), style = Stroke(width = outlineW))

    // Animated miniature Archer / Crossbowmen / Ballista on top deck (drawn BEFORE front merlons for 3D depth!)
    val dx = cos(pixelAimAngle)
    val dy = sin(pixelAimAngle) * 0.65f
    val px = -sin(pixelAimAngle)
    val py = cos(pixelAimAngle) * 0.65f
    val deckCenter = Offset(c.x, deckY - r * 0.16f)

    when (tier) {
        1 -> {
            // Hooded forest ranger aiming recurve bow
            drawMiniArcherDefender(deckCenter, r * 0.34f, faction, Color(0xFF2E6F40).copy(alpha = alpha), ink, outlineW * 0.75f, alpha)
            val bowCenter = deckCenter + Offset(dx * r * 0.34f, dy * r * 0.26f)
            drawLine(RenderTokens.WoodDark.copy(alpha = alpha), bowCenter - Offset(px * r * 0.34f, py * r * 0.34f), bowCenter + Offset(px * r * 0.34f, py * r * 0.34f), strokeWidth = (r * 0.14f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = alpha), deckCenter, deckCenter + Offset(dx * r * 0.66f, dy * r * 0.52f), strokeWidth = (r * 0.11f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        }

        2 -> {
            // Marksman with steel recurve crossbow
            drawMiniArcherDefender(deckCenter, r * 0.36f, faction, Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.75f, alpha)
            val limbHub = deckCenter + Offset(dx * r * 0.38f, dy * r * 0.28f)
            val leftTip = deckCenter + Offset(dx * r * 0.14f - px * r * 0.42f, dy * r * 0.10f - py * r * 0.42f)
            val rightTip = deckCenter + Offset(dx * r * 0.14f + px * r * 0.42f, dy * r * 0.10f + py * r * 0.42f)
            drawLine(Color(0xFFCBD5E1).copy(alpha = alpha), limbHub, leftTip, strokeWidth = (r * 0.14f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
            drawLine(Color(0xFFCBD5E1).copy(alpha = alpha), limbHub, rightTip, strokeWidth = (r * 0.14f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = alpha), deckCenter - Offset(dx * r * 0.10f, dy * r * 0.08f), deckCenter + Offset(dx * r * 0.76f, dy * r * 0.58f), strokeWidth = (r * 0.13f).coerceAtLeast(1.7f), cap = StrokeCap.Round)
        }

        3 -> {
            // Twin hooded marksmen cleanly spaced on left & right of parapet
            for (s in listOf(-1f, 1f)) {
                val pos = Offset(deckCenter.x + s * r * 0.34f, deckCenter.y - r * 0.04f)
                drawMiniArcherDefender(pos, r * 0.29f, faction, SovereignGold.copy(alpha = alpha), ink, outlineW * 0.7f, alpha)
                drawLine(
                    color = SovereignGoldBright.copy(alpha = alpha),
                    start = pos,
                    end = pos + Offset(dx * r * 0.56f, dy * r * 0.42f),
                    strokeWidth = (r * 0.11f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
            }
        }

        else -> {
            // Lv.4 Sovereign Ballista: clean elevated gilded turret + sweeping torsion arms + glowing siege bolt
            val turretCenter = Offset(c.x, deckY - r * 0.28f)
            val armHub = turretCenter + Offset(dx * r * 0.30f, dy * r * 0.24f)
            val leftArm = turretCenter + Offset(dx * r * 0.02f - px * r * 0.64f, dy * r * 0.02f - py * r * 0.56f)
            val rightArm = turretCenter + Offset(dx * r * 0.02f + px * r * 0.64f, dy * r * 0.02f + py * r * 0.56f)
            val nock = turretCenter - Offset(dx * r * 0.28f, dy * r * 0.20f)

            drawLine(FrostCyan.copy(alpha = 0.85f * alpha), leftArm, nock, strokeWidth = (r * 0.08f).coerceAtLeast(1.1f))
            drawLine(FrostCyan.copy(alpha = 0.85f * alpha), rightArm, nock, strokeWidth = (r * 0.08f).coerceAtLeast(1.1f))
            drawLine(ink, armHub, leftArm, strokeWidth = (r * 0.24f).coerceAtLeast(3.0f), cap = StrokeCap.Round)
            drawLine(ink, armHub, rightArm, strokeWidth = (r * 0.24f).coerceAtLeast(3.0f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = alpha), armHub, leftArm, strokeWidth = (r * 0.15f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = alpha), armHub, rightArm, strokeWidth = (r * 0.15f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
            drawOutlinedCircle(leftArm, r * 0.11f, FrostCyan.copy(alpha = alpha), ink, outlineW * 0.55f)
            drawOutlinedCircle(rightArm, r * 0.11f, FrostCyan.copy(alpha = alpha), ink, outlineW * 0.55f)

            val spearTip = turretCenter + Offset(dx * r * 0.92f, dy * r * 0.72f)
            drawLine(ink, nock, spearTip, strokeWidth = (r * 0.22f).coerceAtLeast(2.6f), cap = StrokeCap.Round)
            drawLine(Color(0xFFFFFBEB).copy(alpha = alpha), nock, spearTip, strokeWidth = (r * 0.12f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
            drawOutlinedCircle(turretCenter, r * 0.22f, SovereignGoldBright.copy(alpha = alpha), ink, outlineW * 0.7f)
            drawCircle(factionGlow.copy(alpha = alpha), r * 0.10f, turretCenter)
        }
    }

    // Front battlement merlons framing the defenders (Lv.2+)
    if (tier >= 2) {
        val merlonColor = if (tier >= 4) SovereignGold.copy(alpha = alpha) else leftCol
        for (i in -1..1) {
            val mx = c.x + i * topW * 0.72f
            drawRoundRect(
                color = merlonColor,
                topLeft = Offset(mx - r * 0.16f, deckY - r * 0.04f),
                size = Size(r * 0.32f, r * 0.22f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(mx - r * 0.16f, deckY - r * 0.04f),
                size = Size(r * 0.32f, r * 0.22f),
                cornerRadius = CornerRadius(2f, 2f),
                style = Stroke(width = outlineW * 0.75f)
            )
        }
    }

    // Fluttering side pennant flag on Lv.3–4
    if (tier >= 3) {
        val poleX = c.x - topW * 0.92f
        val poleTop = deckY - r * 0.78f
        drawLine(SovereignGold.copy(alpha = alpha), Offset(poleX, deckY), Offset(poleX, poleTop), strokeWidth = (r * 0.09f).coerceAtLeast(1.4f))
        val wave = sin(pulsePhase * 6.28f) * r * 0.08f
        val flag = Path().apply {
            moveTo(poleX, poleTop)
            lineTo(poleX + r * 0.46f, poleTop + r * 0.12f + wave)
            lineTo(poleX, poleTop + r * 0.26f)
            close()
        }
        drawFilledOutlinedPath(flag, faction.copy(alpha = alpha), ink, outlineW * 0.6f)
    }

    if (firePulse > 0.15f) {
        drawMuzzleBurst(deckCenter + Offset(dx * r * 0.72f, dy * r * 0.56f), r * 0.30f, SovereignGoldBright, firePulse * alpha)
    }
}

private fun DrawScope.drawMiniArcherDefender(
    pos: Offset,
    s: Float,
    cloakColor: Color,
    hoodColor: Color,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    // Shoulders/cloak
    drawOval(
        color = cloakColor.copy(alpha = alpha),
        topLeft = Offset(pos.x - s * 0.72f, pos.y - s * 0.15f),
        size = Size(s * 1.44f, s * 0.92f)
    )
    drawOval(
        color = ink,
        topLeft = Offset(pos.x - s * 0.72f, pos.y - s * 0.15f),
        size = Size(s * 1.44f, s * 0.92f),
        style = Stroke(width = outlineW)
    )
    // Hooded head
    drawOutlinedCircle(Offset(pos.x, pos.y - s * 0.36f), s * 0.46f, hoodColor, ink, outlineW)
    // Warm face highlight
    drawCircle(Color(0xFFFDE6C4).copy(alpha = alpha), s * 0.22f, Offset(pos.x + s * 0.10f, pos.y - s * 0.32f))
}

// =================================================================================================
// 2. ARCANE SPIRE (Apprentice Crystal -> Runic Conduit -> Archmage Sanctum -> Astral Nexus)
// =================================================================================================
private fun DrawScope.drawArcaneTower25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    firePulse: Float,
    pulsePhase: Float,
    orbitRad: Float,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    val wallH = r * (1.02f + tier * 0.16f)
    val botW = r * (0.60f + tier * 0.03f)
    val topW = r * (0.44f + tier * 0.03f)
    val topY = c.y - wallH

    // Tapered dark-violet/slate wizard spire
    drawKeepBody25D(
        c = c,
        bottomHalfW = botW,
        topHalfW = topW,
        height = wallH,
        leftColor = (if (isPlayer) Color(0xFF9E98B3) else Color(0xFF7B6C94)).copy(alpha = alpha),
        midColor = Color(0xFF564B73).copy(alpha = alpha),
        rightColor = Color(0xFF2D2542).copy(alpha = alpha),
        ink = ink,
        outlineW = outlineW,
        brickCourses = 2
    )

    // Glowing arcane rune window slit on tower face
    val winH = r * 0.34f
    val winW = r * 0.18f
    drawRoundRect(
        color = ArcaneViolet.copy(alpha = (0.78f + 0.22f * pulsePhase) * alpha),
        topLeft = Offset(c.x - winW * 0.5f, c.y - wallH * 0.58f),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(winW * 0.5f, winW * 0.5f)
    )
    drawRoundRect(
        color = Color(0xFFF3E8FF).copy(alpha = alpha),
        topLeft = Offset(c.x - winW * 0.25f, c.y - wallH * 0.52f),
        size = Size(winW * 0.5f, winH * 0.55f),
        cornerRadius = CornerRadius(winW * 0.25f, winW * 0.25f)
    )

    // Pointed wizard spire roof collar (Lv.1-2) or gilded sanctum crown collar (Lv.3-4)
    val collarW = topW * 2.5f
    val collarH = r * 0.36f
    drawOval(
        color = (if (tier >= 3) SovereignGold else faction).copy(alpha = alpha),
        topLeft = Offset(c.x - collarW * 0.5f, topY - collarH * 0.5f),
        size = Size(collarW, collarH)
    )
    drawOval(
        color = ink,
        topLeft = Offset(c.x - collarW * 0.5f, topY - collarH * 0.5f),
        size = Size(collarW, collarH),
        style = Stroke(width = outlineW)
    )

    // Levitating Arcane Crystal & Orbiting Runes above spire!
    val bob = sin(orbitRad * 2f) * r * 0.08f
    val crystalCenter = Offset(c.x, topY - r * (0.48f + tier * 0.06f) + bob)

    // Magical glow halo behind crystal
    drawCircle(
        color = ArcaneViolet.copy(alpha = (0.28f + 0.16f * pulsePhase + firePulse * 0.3f) * alpha),
        radius = r * (0.58f + tier * 0.12f),
        center = crystalCenter
    )

    // Lv.3-4 astrolabe golden halo ring
    if (tier >= 3) {
        drawOval(
            color = SovereignGoldBright.copy(alpha = 0.85f * alpha),
            topLeft = Offset(crystalCenter.x - r * 0.72f, crystalCenter.y - r * 0.28f),
            size = Size(r * 1.44f, r * 0.56f),
            style = Stroke(width = (r * 0.09f).coerceAtLeast(1.4f))
        )
    }

    // Faceted levitating crystal diamond
    val ch = r * (0.48f + tier * 0.07f)
    val cw = r * (0.30f + tier * 0.04f)
    val crystal = Path().apply {
        moveTo(crystalCenter.x, crystalCenter.y - ch)
        lineTo(crystalCenter.x + cw, crystalCenter.y)
        lineTo(crystalCenter.x, crystalCenter.y + ch)
        lineTo(crystalCenter.x - cw, crystalCenter.y)
        close()
    }
    drawFilledOutlinedPath(crystal, ArcaneViolet.copy(alpha = alpha), ink, outlineW)
    // Bright sunlit left facet
    val leftFacet = Path().apply {
        moveTo(crystalCenter.x, crystalCenter.y - ch * 0.86f)
        lineTo(crystalCenter.x, crystalCenter.y + ch * 0.86f)
        lineTo(crystalCenter.x - cw * 0.82f, crystalCenter.y)
        close()
    }
    drawPath(leftFacet, color = Color(0xFFD8B4FE).copy(alpha = 0.85f * alpha))
    drawCircle(Color(0xFFFAF5FF).copy(alpha = alpha), r * 0.15f, Offset(crystalCenter.x - cw * 0.15f, crystalCenter.y - ch * 0.18f))

    // Orbiting mana motes (tier 2 -> 2 motes, tier 3 -> 3 gold runes, tier 4 -> 4 astral stars)
    val orbCount = when (tier) {
        1 -> 0
        2 -> 2
        3 -> 3
        else -> 4
    }
    for (k in 0 until orbCount) {
        val a = orbitRad + (k * 2.0 * PI / orbCount).toFloat()
        val ox = crystalCenter.x + cos(a) * r * (0.64f + tier * 0.06f)
        val oy = crystalCenter.y + sin(a) * r * 0.30f
        val orbColor = if (tier >= 3) SovereignGoldBright else Color(0xFFE9D5FF)
        drawOutlinedCircle(Offset(ox, oy), r * 0.12f, orbColor.copy(alpha = alpha), ink, outlineW * 0.55f)
    }
}

// =================================================================================================
// 3. FROST OBELISK (Rime Pillar -> Glacier Spire -> Permafrost Citadel -> Absolute Zero Crown)
// =================================================================================================
private fun DrawScope.drawFrostTower25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    firePulse: Float,
    pulsePhase: Float,
    orbitRad: Float,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    // Snowdrift frosted stone base collar
    drawOval(
        color = Color(0xFFE0F2FE).copy(alpha = 0.90f * alpha),
        topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.32f),
        size = Size(r * 1.68f, r * 0.68f)
    )
    drawOval(
        color = ink,
        topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.32f),
        size = Size(r * 1.68f, r * 0.68f),
        style = Stroke(width = outlineW * 0.8f)
    )

    // Flanking secondary glacier crystal buttresses (Lv.2+)
    if (tier >= 2) {
        for (s in listOf(-1f, 1f)) {
            val bx = c.x + s * r * 0.52f
            val bh = r * (0.72f + tier * 0.12f)
            val bw = r * 0.24f
            val shard = Path().apply {
                moveTo(bx, c.y - bh)
                lineTo(bx + bw, c.y + r * 0.04f)
                lineTo(bx - bw, c.y + r * 0.04f)
                close()
            }
            drawFilledOutlinedPath(shard, Color(0xFF0284C7).copy(alpha = alpha), ink, outlineW * 0.85f)
            val highlight = Path().apply {
                moveTo(bx, c.y - bh * 0.92f)
                lineTo(bx, c.y + r * 0.02f)
                lineTo(bx - bw * 0.78f, c.y + r * 0.02f)
                close()
            }
            drawPath(highlight, Color(0xFF7DD3FC).copy(alpha = 0.85f * alpha))
        }
    }

    // Tall central faceted Glacial Obelisk rising upward
    val spireH = r * (1.28f + tier * 0.18f)
    val spireW = r * (0.46f + tier * 0.04f)
    val obelisk = Path().apply {
        moveTo(c.x, c.y - spireH)
        lineTo(c.x + spireW, c.y - spireH * 0.35f)
        lineTo(c.x + spireW * 0.84f, c.y + r * 0.14f)
        lineTo(c.x - spireW * 0.84f, c.y + r * 0.14f)
        lineTo(c.x - spireW, c.y - spireH * 0.35f)
        close()
    }
    drawFilledOutlinedPath(obelisk, Color(0xFF0E7490).copy(alpha = alpha), ink, outlineW)

    // Bright icy left facet & specular snow-white ridge
    val leftIce = Path().apply {
        moveTo(c.x, c.y - spireH * 0.96f)
        lineTo(c.x, c.y + r * 0.12f)
        lineTo(c.x - spireW * 0.80f, c.y + r * 0.12f)
        lineTo(c.x - spireW * 0.94f, c.y - spireH * 0.35f)
        close()
    }
    drawPath(leftIce, color = FrostCyan.copy(alpha = 0.92f * alpha))
    drawLine(
        color = Color(0xFFF0F9FF).copy(alpha = 0.92f * alpha),
        start = Offset(c.x, c.y - spireH * 0.92f),
        end = Offset(c.x, c.y + r * 0.06f),
        strokeWidth = (r * 0.10f).coerceAtLeast(1.4f),
        cap = StrokeCap.Round
    )

    // Glowing glacial heart gem
    val heartPos = Offset(c.x, c.y - spireH * 0.48f)
    drawCircle(FrostCyan.copy(alpha = (0.35f + 0.2f * pulsePhase + firePulse * 0.3f) * alpha), r * 0.42f, heartPos)
    drawRegularPolygon(heartPos, r * 0.24f, 4, 0f, if (tier >= 4) SovereignGoldBright.copy(alpha = alpha) else Color(0xFFE0F2FE).copy(alpha = alpha))

    // Orbiting levitating frost shards (Lv.3 -> 3 shards, Lv.4 -> 4 crown shards + sunburst)
    if (tier >= 3) {
        val count = if (tier >= 4) 4 else 3
        val crownCenter = Offset(c.x, c.y - spireH * 0.82f)
        if (tier >= 4) {
            drawStarPolygon(crownCenter, r * 0.56f, r * 0.26f, 8, orbitRad * 0.3f, Color(0xFFBAE6FD).copy(alpha = 0.72f * alpha))
        }
        for (k in 0 until count) {
            val a = -orbitRad + (k * 2.0 * PI / count).toFloat()
            val sc = Offset(crownCenter.x + cos(a) * r * 0.68f, crownCenter.y + sin(a) * r * 0.28f)
            drawRegularPolygon(sc, r * 0.15f, 4, a, Color(0xFFE0F2FE).copy(alpha = alpha))
            drawRegularPolygon(sc, r * 0.15f, 4, a, ink, strokeWidth = outlineW * 0.55f)
        }
    }
}

// =================================================================================================
// 4. PYRE SPIRE (Ember Brazier -> Alchemist Furnace -> Solar Obelisk -> Phoenix Crucible)
// =================================================================================================
private fun DrawScope.drawPyreTower25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    firePulse: Float,
    pulsePhase: Float,
    orbitRad: Float,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    val wallH = r * (0.84f + tier * 0.14f)
    val botW = r * (0.66f + tier * 0.04f)
    val topW = r * (0.56f + tier * 0.04f)
    val rimY = c.y - wallH

    // Dark iron/bronze kiln body
    drawKeepBody25D(
        c = c,
        bottomHalfW = botW,
        topHalfW = topW,
        height = wallH,
        leftColor = (if (tier >= 3) Color(0xFF92400E) else Color(0xFF57534E)).copy(alpha = alpha),
        midColor = Color(0xFF3F3B3A).copy(alpha = alpha),
        rightColor = Color(0xFF1C1917).copy(alpha = alpha),
        ink = ink,
        outlineW = outlineW,
        brickCourses = 2
    )

    // Glowing furnace grate mouth in front wall (Lv.2+)
    if (tier >= 2) {
        val grateW = r * 0.44f
        val grateH = r * 0.30f
        drawRoundRect(
            color = PyreFlame.copy(alpha = (0.82f + 0.18f * pulsePhase) * alpha),
            topLeft = Offset(c.x - grateW * 0.5f, c.y - wallH * 0.44f),
            size = Size(grateW, grateH),
            cornerRadius = CornerRadius(grateW * 0.35f, grateW * 0.35f)
        )
        drawRoundRect(
            color = PyreEmberGlow.copy(alpha = alpha),
            topLeft = Offset(c.x - grateW * 0.30f, c.y - wallH * 0.38f),
            size = Size(grateW * 0.60f, grateH * 0.55f),
            cornerRadius = CornerRadius(grateW * 0.25f, grateW * 0.25f)
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(c.x - grateW * 0.5f, c.y - wallH * 0.44f),
            size = Size(grateW, grateH),
            cornerRadius = CornerRadius(grateW * 0.35f, grateW * 0.35f),
            style = Stroke(width = outlineW * 0.75f)
        )
    }

    // Flared bronze/gilded cauldron bowl rim at top + curved wrought-iron claw brackets
    val bowlW = topW * 2.48f
    val bowlH = r * 0.44f
    val rimColor = if (tier >= 3) SovereignGold.copy(alpha = alpha) else Color(0xFFB45309).copy(alpha = alpha)
    for (s in listOf(-1f, 1f)) {
        val claw = Path().apply {
            moveTo(c.x + s * topW * 0.86f, rimY + r * 0.28f)
            quadraticTo(c.x + s * (bowlW * 0.62f), rimY + r * 0.08f, c.x + s * (bowlW * 0.54f), rimY - r * 0.24f)
            lineTo(c.x + s * (bowlW * 0.44f), rimY - r * 0.14f)
            quadraticTo(c.x + s * (bowlW * 0.48f), rimY + r * 0.06f, c.x + s * topW * 0.78f, rimY + r * 0.16f)
            close()
        }
        drawFilledOutlinedPath(claw, if (tier >= 3) SovereignGold.copy(alpha = alpha) else Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.65f)
    }
    drawOval(color = rimColor, topLeft = Offset(c.x - bowlW * 0.5f, rimY - bowlH * 0.5f), size = Size(bowlW, bowlH))
    drawOval(color = Color(0xFF7C2D12).copy(alpha = alpha), topLeft = Offset(c.x - bowlW * 0.42f, rimY - bowlH * 0.36f), size = Size(bowlW * 0.84f, bowlH * 0.72f))
    drawOval(color = ink, topLeft = Offset(c.x - bowlW * 0.5f, rimY - bowlH * 0.5f), size = Size(bowlW, bowlH), style = Stroke(width = outlineW))

    // Animated blazing alchemical flame plume rising from cauldron!
    val flicker = 0.90f + 0.16f * sin(orbitRad * 3f + pulsePhase * 3.14f)
    val flameCenter = Offset(c.x, rimY - r * 0.14f)
    drawCircle(
        color = PyreFlame.copy(alpha = (0.30f + 0.18f * pulsePhase + firePulse * 0.25f) * alpha),
        radius = r * (0.65f + tier * 0.12f),
        center = Offset(flameCenter.x, flameCenter.y - r * 0.28f)
    )
    val flameH = r * (0.62f + tier * 0.14f) * flicker
    val flameW = r * (0.38f + tier * 0.05f)
    val sway = sin(orbitRad * 2.5f) * r * 0.10f
    val outerFlame = Path().apply {
        moveTo(flameCenter.x + sway, flameCenter.y - flameH)
        quadraticTo(flameCenter.x + flameW * 1.15f, flameCenter.y - flameH * 0.35f, flameCenter.x + flameW * 0.68f, flameCenter.y + r * 0.08f)
        quadraticTo(flameCenter.x, flameCenter.y + r * 0.20f, flameCenter.x - flameW * 0.68f, flameCenter.y + r * 0.08f)
        quadraticTo(flameCenter.x - flameW * 1.15f, flameCenter.y - flameH * 0.35f, flameCenter.x + sway, flameCenter.y - flameH)
        close()
    }
    drawFilledOutlinedPath(outerFlame, PyreFlame.copy(alpha = alpha), ink, outlineW * 0.8f)

    val innerFlame = Path().apply {
        moveTo(flameCenter.x + sway * 0.6f, flameCenter.y - flameH * 0.70f)
        quadraticTo(flameCenter.x + flameW * 0.62f, flameCenter.y - flameH * 0.22f, flameCenter.x + flameW * 0.36f, flameCenter.y + r * 0.04f)
        quadraticTo(flameCenter.x, flameCenter.y + r * 0.10f, flameCenter.x - flameW * 0.36f, flameCenter.y + r * 0.04f)
        quadraticTo(flameCenter.x - flameW * 0.62f, flameCenter.y - flameH * 0.22f, flameCenter.x + sway * 0.6f, flameCenter.y - flameH * 0.70f)
        close()
    }
    drawPath(innerFlame, PyreEmberGlow.copy(alpha = alpha))
    drawCircle(Color(0xFFFFFBEB).copy(alpha = alpha), r * 0.14f, Offset(flameCenter.x, flameCenter.y - flameH * 0.18f))

    // Lv.3 solar rays / Lv.4 4 orbiting phoenix fire wisps
    if (tier >= 3) {
        val count = if (tier >= 4) 4 else 3
        for (k in 0 until count) {
            val a = orbitRad + (k * 2.0 * PI / count).toFloat()
            val wx = flameCenter.x + cos(a) * r * (0.70f + tier * 0.05f)
            val wy = flameCenter.y - r * 0.34f + sin(a) * r * 0.28f
            drawCircle(PyreFlame.copy(alpha = 0.85f * alpha), r * 0.15f, Offset(wx, wy))
            drawCircle(Color(0xFFFFFBEB).copy(alpha = alpha), r * 0.07f, Offset(wx, wy))
        }
    }
}

// =================================================================================================
// 5. BOMBARD CANNON (Iron Mortar -> Howitzer -> Twin Siege Battery -> Dragonfire Citadel)
// =================================================================================================
private fun DrawScope.drawBombardTower25D(
    c: Offset,
    r: Float,
    tier: Int,
    isPlayer: Boolean,
    faction: Color,
    pixelAimAngle: Float,
    firePulse: Float,
    pulsePhase: Float,
    ink: Color,
    outlineW: Float,
    alpha: Float
) {
    val wallH = r * (0.76f + tier * 0.10f)
    val botW = r * (0.76f + tier * 0.04f)
    val topW = r * (0.70f + tier * 0.04f)
    val deckY = c.y - wallH

    // Heavy dwarven iron-and-stone bastion bunker
    drawKeepBody25D(
        c = c,
        bottomHalfW = botW,
        topHalfW = topW,
        height = wallH,
        leftColor = Color(0xFF788294).copy(alpha = alpha),
        midColor = Color(0xFF475569).copy(alpha = alpha),
        rightColor = Color(0xFF1E293B).copy(alpha = alpha),
        ink = ink,
        outlineW = outlineW,
        brickCourses = 1
    )

    // Iron armor rivets & brass band on front wall
    val bandY = c.y - wallH * 0.42f
    drawLine(
        color = (if (tier >= 3) SovereignGold else Color(0xFF94A3B8)).copy(alpha = alpha),
        start = Offset(c.x - botW * 0.88f, bandY),
        end = Offset(c.x + botW * 0.88f, bandY),
        strokeWidth = (r * 0.14f).coerceAtLeast(1.8f),
        cap = StrokeCap.Round
    )

    // Stacked cannonballs beside base (charming Kingdom Rush detail!)
    val stackBase = Offset(c.x - botW * 0.72f, c.y + r * 0.16f)
    val ballR = r * 0.14f
    drawOutlinedCircle(stackBase, ballR, Color(0xFF1E293B).copy(alpha = alpha), ink, outlineW * 0.55f)
    drawOutlinedCircle(Offset(stackBase.x + ballR * 1.6f, stackBase.y), ballR, Color(0xFF1E293B).copy(alpha = alpha), ink, outlineW * 0.55f)
    drawOutlinedCircle(Offset(stackBase.x + ballR * 0.8f, stackBase.y - ballR * 1.3f), ballR, Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.55f)

    // Turret platform deck
    val deckW = topW * 2.24f
    val deckH = r * 0.46f
    drawOval(color = Color(0xFF334155).copy(alpha = alpha), topLeft = Offset(c.x - deckW * 0.5f, deckY - deckH * 0.5f), size = Size(deckW, deckH))
    drawOval(color = ink, topLeft = Offset(c.x - deckW * 0.5f, deckY - deckH * 0.5f), size = Size(deckW, deckH), style = Stroke(width = outlineW))

    // Cannon turret assembly aimed toward pixel target (with upward 2.5D mortar pitch!)
    val dx = cos(pixelAimAngle)
    val dy = sin(pixelAimAngle) * 0.72f - 0.24f
    val px = -sin(pixelAimAngle)
    val py = cos(pixelAimAngle) * 0.72f
    val turretPivot = Offset(c.x, deckY - r * 0.14f)

    when (tier) {
        1, 2 -> {
            val barrelLen = r * (0.90f + tier * 0.08f)
            val barrelW = r * (0.46f + tier * 0.06f)
            val barrelEnd = turretPivot + Offset(dx * barrelLen, dy * barrelLen)
            val barrelStart = turretPivot - Offset(dx * r * 0.24f, dy * r * 0.24f)

            drawLine(ink, barrelStart, barrelEnd, strokeWidth = barrelW + outlineW * 1.8f, cap = StrokeCap.Round)
            drawLine(Color(0xFF1E293B).copy(alpha = alpha), barrelStart, barrelEnd, strokeWidth = barrelW, cap = StrokeCap.Round)
            // Metallic upper highlight ridge
            drawLine(Color(0xFF64748B).copy(alpha = alpha), turretPivot, turretPivot + Offset(dx * barrelLen * 0.82f, dy * barrelLen * 0.82f), strokeWidth = barrelW * 0.24f, cap = StrokeCap.Round)
            if (tier >= 2) {
                // Gleaming brass reinforcement bands
                for (tPos in listOf(0.38f, 0.74f)) {
                    val b = turretPivot + Offset(dx * barrelLen * tPos, dy * barrelLen * tPos)
                    drawLine(SovereignGold.copy(alpha = alpha), b - Offset(px * barrelW * 0.48f, py * barrelW * 0.48f), b + Offset(px * barrelW * 0.48f, py * barrelW * 0.48f), strokeWidth = (r * 0.13f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                }
            }
            // Flared muzzle collar + hollow black-iron bore at barrel tip
            drawOutlinedCircle(barrelEnd, barrelW * 0.56f, if (tier >= 2) SovereignGold.copy(alpha = alpha) else Color(0xFF475569).copy(alpha = alpha), ink, outlineW * 0.75f)
            drawCircle(Color(0xFF090D16).copy(alpha = alpha), barrelW * 0.34f, barrelEnd)
            // Riveted iron breech & glowing fuse spark at rear
            drawOutlinedCircle(barrelStart, barrelW * 0.42f, Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.7f)
            drawCircle(BombardEmber.copy(alpha = (0.75f + 0.25f * pulsePhase) * alpha), r * 0.11f, barrelStart - Offset(dx * r * 0.16f, dy * r * 0.16f))
            if (firePulse > 0.15f) {
                drawMuzzleBurst(barrelEnd, r * 0.44f, SovereignGoldBright, firePulse * alpha)
            }
        }

        3 -> {
            // Lv.3 Twin Siege Battery: dual parallel iron barrels + gilded blast shield
            val barrelLen = r * 0.98f
            val barrelW = r * 0.34f
            for (s in listOf(-1f, 1f)) {
                val off = Offset(px * r * 0.25f * s, py * r * 0.25f * s)
                val bStart = turretPivot + off - Offset(dx * r * 0.22f, dy * r * 0.22f)
                val bEnd = turretPivot + off + Offset(dx * barrelLen, dy * barrelLen)
                drawLine(ink, bStart, bEnd, strokeWidth = barrelW + outlineW * 1.7f, cap = StrokeCap.Round)
                drawLine(Color(0xFF0F172A).copy(alpha = alpha), bStart, bEnd, strokeWidth = barrelW, cap = StrokeCap.Round)
                drawLine(Color(0xFF94A3B8).copy(alpha = alpha), turretPivot + off, turretPivot + off + Offset(dx * barrelLen * 0.80f, dy * barrelLen * 0.80f), strokeWidth = barrelW * 0.22f, cap = StrokeCap.Round)
                drawOutlinedCircle(bEnd, barrelW * 0.56f, SovereignGold.copy(alpha = alpha), ink, outlineW * 0.65f)
                drawCircle(Color(0xFF090D16).copy(alpha = alpha), barrelW * 0.32f, bEnd)
                if (firePulse > 0.15f) {
                    drawMuzzleBurst(bEnd, r * 0.36f, SovereignGoldBright, firePulse * alpha)
                }
            }
            val shield = turretPivot + Offset(dx * r * 0.22f, dy * r * 0.22f)
            drawLine(SovereignGoldBright.copy(alpha = alpha), shield - Offset(px * r * 0.54f, py * r * 0.54f), shield + Offset(px * r * 0.54f, py * r * 0.54f), strokeWidth = (r * 0.16f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
            drawOutlinedCircle(turretPivot - Offset(dx * r * 0.18f, dy * r * 0.18f), r * 0.22f, Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.65f)
        }

        else -> {
            // Lv.4 Dragonfire Citadel: twin glowing furnace exhaust chimneys + massive gilded dragon-cannon
            for (s in listOf(-1f, 1f)) {
                val vent = turretPivot + Offset(px * r * 0.54f * s, py * r * 0.40f * s - r * 0.10f)
                drawOutlinedCircle(vent, r * 0.20f, SovereignGold.copy(alpha = alpha), ink, outlineW * 0.65f)
                drawCircle(BombardEmber.copy(alpha = (0.85f + 0.15f * pulsePhase) * alpha), r * 0.11f, vent)
            }
            val barrelLen = r * 1.10f
            val barrelW = r * 0.56f
            val bStart = turretPivot - Offset(dx * r * 0.26f, dy * r * 0.26f)
            val bEnd = turretPivot + Offset(dx * barrelLen, dy * barrelLen)
            drawLine(ink, bStart, bEnd, strokeWidth = barrelW + outlineW * 2f, cap = StrokeCap.Round)
            drawLine(Color(0xFF111827).copy(alpha = alpha), bStart, bEnd, strokeWidth = barrelW, cap = StrokeCap.Round)
            drawLine(BombardEmber.copy(alpha = 0.85f * alpha), turretPivot, turretPivot + Offset(dx * barrelLen * 0.84f, dy * barrelLen * 0.84f), strokeWidth = barrelW * 0.24f, cap = StrokeCap.Round)
            for (tPos in listOf(0.30f, 0.64f)) {
                val b = turretPivot + Offset(dx * barrelLen * tPos, dy * barrelLen * tPos)
                drawLine(SovereignGoldBright.copy(alpha = alpha), b - Offset(px * barrelW * 0.50f, py * barrelW * 0.50f), b + Offset(px * barrelW * 0.50f, py * barrelW * 0.50f), strokeWidth = (r * 0.14f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
            }
            // Flared golden dragon-muzzle bore
            drawOutlinedCircle(bEnd, barrelW * 0.58f, SovereignGoldBright.copy(alpha = alpha), ink, outlineW * 0.8f)
            drawCircle(Color(0xFF090D16).copy(alpha = alpha), barrelW * 0.36f, bEnd)
            drawCircle(BombardEmber.copy(alpha = (0.55f + 0.35f * pulsePhase) * alpha), barrelW * 0.18f, bEnd)
            drawOutlinedCircle(bStart, barrelW * 0.42f, Color(0xFF334155).copy(alpha = alpha), ink, outlineW * 0.7f)
            if (firePulse > 0.15f) {
                drawMuzzleBurst(bEnd, r * (0.28f + firePulse * 0.32f), SovereignGoldBright, (0.45f + firePulse * 0.55f) * alpha)
            }
        }
    }
}

private fun DrawScope.drawMuzzleBurst(origin: Offset, sparkRadius: Float, color: Color, intensity: Float) {
    val clamped = intensity.coerceIn(0f, 1f)
    drawCircle(color = color.copy(alpha = clamped * 0.45f), radius = sparkRadius, center = origin)
    drawCircle(color = Color.White.copy(alpha = clamped * 0.92f), radius = sparkRadius * 0.42f, center = origin)
    for (k in 0 until 4) {
        val a = (k * PI / 2.0 + PI / 4.0).toFloat()
        val end = origin + Offset(cos(a) * sparkRadius * 1.15f, sin(a) * sparkRadius * 1.15f)
        drawLine(
            color = Color(0xFFFFFBEB).copy(alpha = clamped * 0.90f),
            start = origin,
            end = end,
            strokeWidth = (sparkRadius * 0.16f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )
    }
}
