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
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.TroopEntity
import com.example.game.model.TroopType
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.PyreEmberGlow
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Kingdom Rush–inspired 2.5D upright expressive troop renderer.
 * Characters stand upright in 3/4 view (flipping horizontally left/right along road travel
 * rather than rotating upside-down) with chunky comic-ink outlines, bouncy stride cycles,
 * expressive weapons/helmets/mounts, and clear status/origin readability.
 */
internal fun DrawScope.drawTroop25D(
    troop: TroopEntity,
    isOnPlayerBoard: Boolean,
    map: BattleMap,
    isSummonsFrenzied: Boolean,
    pulsePhase: Float,
    spinPhase: Float,
    sprites: ArenaSpriteBank? = null
) {
    val base = toPx(troop.position(map))
    val unit = min(size.width, size.height)
    val bossScale = if (troop.isBoss) 1.25f else 1f
    val r = unit * troop.type.visualRadius * 1.78f * bossScale

    val dir = ArenaMapLayout.sampleDirection(troop.progress, map)
    val facingRight = dir.x >= -0.08f
    val hasWalkCycle = (sprites?.walkFrameCount(troop.type, troop.isNeutralWave) ?: 0) >= 3
    val hopAmp = when (troop.type) {
        TroopType.SIEGE_RAM -> 0.001f
        TroopType.IRON_BEHEMOTH -> if (hasWalkCycle) 0.002f else 0.004f
        TroopType.RUNE_GOLEM -> if (hasWalkCycle) 0.0025f else 0.006f
        TroopType.WOLF_RIDER -> if (hasWalkCycle) 0.0045f else 0.011f
        else -> if (hasWalkCycle) 0.0032f else 0.009f
    }
    val hopY = if (troop.isStunned) 0f else -abs(sin(troop.walkPhase)) * unit * hopAmp
    val bodyAnchor = Offset(base.x, base.y + hopY)

    val teamColor = if (isOnPlayerBoard) CrimsonBanner else RoyalAzure
    val teamGlow = if (isOnPlayerBoard) CrimsonGlow else RoyalAzureGlow

    // 1. Ground contact shadow + subtle footstep dust puff
    val shadowW = when (troop.type) {
        TroopType.IRON_BEHEMOTH -> r * 2.65f
        TroopType.SIEGE_RAM -> r * 2.55f
        TroopType.WOLF_RIDER -> r * 2.25f
        else -> r * 1.75f
    }
    val shadowH = r * 0.72f
    drawOval(
        color = RenderTokens.DeepShadow,
        topLeft = Offset(base.x - shadowW * 0.5f, base.y + r * 0.14f),
        size = Size(shadowW, shadowH)
    )
    val dustAlpha = if (troop.isStunned) 0f else (0.24f * (1f - abs(sin(troop.walkPhase)))).coerceIn(0f, 0.24f)
    if (dustAlpha > 0.05f) {
        val dustX = base.x + (if (facingRight) -r * 0.85f else r * 0.85f)
        drawCircle(
            color = Color(0xFFD6C7A9).copy(alpha = dustAlpha),
            radius = r * 0.24f,
            center = Offset(dustX, base.y + r * 0.34f)
        )
    }

    // 2. Ground origin ring (Standard Wave amber vs Summoned team halo vs Boss Champion radiant circle)
    val ringY = base.y + r * 0.36f
    if (troop.isBoss) {
        drawOval(
            color = SovereignGoldBright.copy(alpha = 0.26f + 0.12f * pulsePhase),
            topLeft = Offset(base.x - r * 1.60f, ringY - r * 0.74f),
            size = Size(r * 3.20f, r * 1.48f)
        )
        drawOval(
            color = SovereignGoldBright.copy(alpha = 0.92f),
            topLeft = Offset(base.x - r * 1.38f, ringY - r * 0.62f),
            size = Size(r * 2.76f, r * 1.24f),
            style = Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 5f)))
        )
    } else if (troop.isNeutralWave) {
        drawOval(
            color = RenderTokens.StandardWaveAmber.copy(alpha = 0.72f),
            topLeft = Offset(base.x - r * 1.10f, ringY - r * 0.46f),
            size = Size(r * 2.20f, r * 0.92f),
            style = Stroke(width = 1.8f)
        )
    } else {
        drawOval(
            color = teamGlow.copy(alpha = 0.28f + 0.14f * pulsePhase),
            topLeft = Offset(base.x - r * 1.48f, ringY - r * 0.66f),
            size = Size(r * 2.96f, r * 1.32f)
        )
        drawOval(
            color = teamColor,
            topLeft = Offset(base.x - r * 1.24f, ringY - r * 0.56f),
            size = Size(r * 2.48f, r * 1.12f),
            style = Stroke(width = 2.5f)
        )
    }

    // 2b. War Cry frenzy haste streaks behind summoned attackers
    if (isSummonsFrenzied && !troop.isNeutralWave) {
        val trailDir = if (facingRight) -1f else 1f
        for (yOff in listOf(-r * 0.55f, -r * 0.12f, r * 0.22f)) {
            val start = Offset(bodyAnchor.x + trailDir * r * 0.55f, bodyAnchor.y + yOff)
            val len = r * (0.85f + 0.30f * pulsePhase)
            drawLine(PyreFlame.copy(alpha = 0.82f), start, Offset(start.x + trailDir * len, start.y), strokeWidth = (r * 0.15f).coerceAtLeast(2f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = 0.90f), start, Offset(start.x + trailDir * len * 0.52f, start.y), strokeWidth = (r * 0.08f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        }
    }

    // 3. Upright 2.5D Animated Character Model (shared 1:1 with TroopVisualPreview)
    drawTroopModel25D(
        footCenter = Offset(bodyAnchor.x, bodyAnchor.y + r * 0.35f),
        radius = r,
        type = troop.type,
        facingRight = facingRight,
        walkPhase = troop.walkPhase,
        factionColor = teamColor,
        factionGlow = teamGlow,
        isNeutralWave = troop.isNeutralWave,
        isSlowed = troop.isSlowed,
        hitFlash = troop.hitFlashTimer,
        sprites = sprites,
        isPoisoned = troop.isPoisoned
    )

    // 4a. Burning flames when ignited by Pyre Spire
    if (troop.isBurning) {
        val spinRad = spinPhase * (PI * 2.0).toFloat()
        for (k in 0 until 4) {
            val a = spinRad + k * (PI / 2.0).toFloat()
            val fx = bodyAnchor.x + cos(a) * r * 0.88f
            val fy = bodyAnchor.y - r * 0.18f + sin(a) * r * 0.44f
            val fh = r * (0.44f + 0.14f * sin(spinRad * 2f + k))
            val fw = r * 0.20f
            val tongue = Path().apply {
                moveTo(fx, fy - fh)
                lineTo(fx + fw, fy)
                lineTo(fx, fy + fw * 0.5f)
                lineTo(fx - fw, fy)
                close()
            }
            drawPath(tongue, color = PyreFlame.copy(alpha = 0.92f))
            drawCircle(PyreEmberGlow, fw * 0.5f, Offset(fx, fy - fh * 0.22f))
        }
    }

    // 4b. Venomwood poison bubbles when poisoned
    if (troop.isPoisoned) {
        val spinRad = spinPhase * (PI * 2.0).toFloat()
        for (k in 0 until 3) {
            val rise = ((spinPhase + k * 0.33f) % 1f)
            val px = bodyAnchor.x + cos(spinRad + k * 2.1f) * r * 0.58f
            val py = bodyAnchor.y + r * 0.10f - rise * r * 1.15f
            val pAlpha = sin(rise * PI.toFloat()).coerceIn(0f, 1f) * 0.90f
            drawCircle(Color(0xFF22C55E).copy(alpha = pAlpha), radius = (r * 0.17f).coerceAtLeast(2.2f), center = Offset(px, py))
            drawCircle(Color(0xFFBBF7D0).copy(alpha = pAlpha), radius = (r * 0.08f).coerceAtLeast(1.1f), center = Offset(px - 1f, py - 1f))
        }
    }

    // 4c. Chilled frost ring & crystal shards (+ Brittle Rime vulnerability ring)
    if (troop.isSlowed || troop.isBrittle) {
        val frostR = r * 1.32f
        val ringCol = if (troop.isBrittle) Color(0xFF38BDF8) else Color(0xFFBAE6FD)
        drawOval(
            color = ringCol.copy(alpha = 0.88f),
            topLeft = Offset(base.x - frostR, ringY - frostR * 0.48f),
            size = Size(frostR * 2f, frostR * 0.96f),
            style = Stroke(width = if (troop.isBrittle) 2.6f else 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f)))
        )
        val spinRad = spinPhase * (PI * 2.0).toFloat()
        val shardSize = (r * 0.24f).coerceAtLeast(2.4f)
        for (i in 0 until 3) {
            val a = spinRad + i * (2.0 * PI / 3.0).toFloat()
            val sx = bodyAnchor.x + cos(a) * frostR * 0.85f
            val sy = bodyAnchor.y - r * 0.25f + sin(a) * frostR * 0.35f
            drawRegularPolygon(Offset(sx, sy), shardSize, 4, 0f, Color(0xFFE0F2FE))
            drawRegularPolygon(Offset(sx, sy), shardSize, 4, 0f, FrostCyan, strokeWidth = 1.2f)
        }
    }

    // 4d. Stunned spinning stars overhead (Deep Freeze / Seismic Slam)
    if (troop.isStunned) {
        val spinRad = spinPhase * (PI * 4.0).toFloat()
        val starY = bodyAnchor.y - r * 1.18f
        for (k in 0 until 3) {
            val a = spinRad + k * (2.0 * PI / 3.0).toFloat()
            val sx = bodyAnchor.x + cos(a) * r * 0.62f
            val sy = starY + sin(a) * r * 0.22f
            drawCircle(SovereignGoldBright, radius = (r * 0.16f).coerceAtLeast(2.2f), center = Offset(sx, sy))
            drawCircle(Color.White, radius = (r * 0.08f).coerceAtLeast(1.0f), center = Offset(sx, sy))
        }
    }

    // 5. Overhead origin badge (Boss Crown / Standard Diamond / Summoned Vanguard Chevron)
    val badgeY = bodyAnchor.y - r * 1.62f
    if (troop.isBoss) {
        val cw = (r * 0.58f).coerceAtLeast(6.5f)
        val ch = (r * 0.42f).coerceAtLeast(4.8f)
        val crown = Path().apply {
            moveTo(bodyAnchor.x - cw, badgeY + ch * 0.45f)
            lineTo(bodyAnchor.x - cw * 0.85f, badgeY - ch * 0.55f)
            lineTo(bodyAnchor.x - cw * 0.35f, badgeY + ch * 0.02f)
            lineTo(bodyAnchor.x, badgeY - ch * 0.85f)
            lineTo(bodyAnchor.x + cw * 0.35f, badgeY + ch * 0.02f)
            lineTo(bodyAnchor.x + cw * 0.85f, badgeY - ch * 0.55f)
            lineTo(bodyAnchor.x + cw, badgeY + ch * 0.45f)
            close()
        }
        drawFilledOutlinedPath(crown, SovereignGoldBright, RenderTokens.InkOutline, 2.4f)
        drawCircle(CrimsonBanner, ch * 0.18f, Offset(bodyAnchor.x, badgeY + ch * 0.14f))
    } else if (troop.isNeutralWave) {
        val dh = (r * 0.28f).coerceAtLeast(3.2f)
        drawRegularPolygon(Offset(bodyAnchor.x, badgeY), dh, 4, 0f, RenderTokens.StandardWaveAmber)
        drawRegularPolygon(Offset(bodyAnchor.x, badgeY), dh, 4, 0f, RenderTokens.InkOutline, strokeWidth = 1.8f)
    } else {
        val ch = (r * 0.34f).coerceAtLeast(3.8f)
        val cw = ch * 1.2f
        val chev = Path().apply {
            moveTo(bodyAnchor.x - cw * 0.65f, badgeY - ch)
            lineTo(bodyAnchor.x + cw * 0.82f, badgeY)
            lineTo(bodyAnchor.x - cw * 0.65f, badgeY + ch)
            lineTo(bodyAnchor.x - cw * 0.18f, badgeY)
            close()
        }
        drawFilledOutlinedPath(chev, teamColor, RenderTokens.InkOutline, 2.2f)
    }

    // 6. Crisp HP bar above badge whenever damaged, heavy, healer, or Boss Champion
    val hpFrac = (troop.hp / troop.maxHp).coerceIn(0f, 1f)
    if (troop.isBoss || hpFrac < 0.99f ||
        troop.type == TroopType.WAR_CLERIC ||
        troop.type == TroopType.RUNE_GOLEM ||
        troop.type == TroopType.SIEGE_RAM ||
        troop.type == TroopType.IRON_BEHEMOTH
    ) {
        val barW = r * (if (troop.isBoss || troop.type == TroopType.IRON_BEHEMOTH) 2.45f else 2.05f)
        val barH = (unit * (if (troop.isBoss || troop.type == TroopType.IRON_BEHEMOTH) 0.021f else 0.016f)).coerceAtLeast(3.5f)
        val barY = (badgeY - r * 0.52f - barH).coerceAtLeast(3f)
        val tl = Offset(bodyAnchor.x - barW * 0.5f, barY)
        drawRoundRect(Color(0xDD0B0F1A), tl, Size(barW, barH), CornerRadius(3f, 3f))
        val hpColor = when {
            troop.isPoisoned -> Color(0xFF22C55E)
            hpFrac > 0.55f -> EmeraldEco
            hpFrac > 0.28f -> SovereignGold
            else -> CrimsonBanner
        }
        drawRoundRect(hpColor, tl, Size(barW * hpFrac, barH), CornerRadius(3f, 3f))
        if (troop.isBoss) {
            drawRoundRect(SovereignGoldBright, tl, Size(barW, barH), CornerRadius(3f, 3f), style = Stroke(width = 1.2f))
        }
    }
}

private fun tintColor(base: Color, hitFlash: Boolean, isSlowed: Boolean): Color = when {
    hitFlash -> Color.White
    isSlowed -> Color(
        red = base.red * 0.55f + 0.30f,
        green = base.green * 0.60f + 0.36f,
        blue = (base.blue * 0.50f + 0.50f).coerceAtMost(1f),
        alpha = base.alpha
    )
    else -> base
}

/**
 * Shared 2.5D upright miniature model used both on the battlefield and in [com.example.ui.battle.TroopVisualPreview].
 * Drawn in local space with origin at [footCenter] (bottom of feet/wheels) and mirrored when [facingRight] is false.
 */
internal fun DrawScope.drawTroopModel25D(
    footCenter: Offset,
    radius: Float,
    type: TroopType,
    facingRight: Boolean,
    walkPhase: Float,
    factionColor: Color,
    factionGlow: Color,
    isNeutralWave: Boolean,
    isSlowed: Boolean,
    hitFlash: Float,
    sprites: ArenaSpriteBank? = null,
    isPoisoned: Boolean = false
) {
    val r = radius
    val flash = hitFlash > 0.25f
    val accent = if (isNeutralWave) RenderTokens.StandardWaveAmber else factionColor
    val ink = RenderTokens.InkOutline
    val outlineW = (r * 0.13f).coerceIn(1.3f, 2.8f)
    val stride = sin(walkPhase)
    val hasWalkCycle = (sprites?.walkFrameCount(type, isNeutralWave) ?: 0) >= 3
    val tiltDeg = when (type) {
        TroopType.SIEGE_RAM -> 0f
        TroopType.IRON_BEHEMOTH -> stride * if (hasWalkCycle) 1.0f else 2.5f
        TroopType.RUNE_GOLEM -> stride * if (hasWalkCycle) 1.2f else 3.5f
        else -> stride * if (hasWalkCycle) 1.6f else 5.5f
    }

    val sprite = sprites?.troopWalkSprite(type, isNeutralWave, walkPhase)
    if (sprite != null) {
        val targetHeight = r * when (type) {
            TroopType.GOBLIN_RAIDER -> 2.30f
            TroopType.IRON_FOOTMAN -> 2.45f
            TroopType.WOLF_RIDER -> 2.45f
            TroopType.WAR_CLERIC -> 2.60f
            TroopType.RUNE_GOLEM -> 2.72f
            TroopType.SIEGE_RAM -> 2.75f
            TroopType.IRON_BEHEMOTH -> 2.95f
        }
        val colorFilter = when {
            flash -> androidx.compose.ui.graphics.ColorFilter.tint(
                Color.White.copy(alpha = 0.58f),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            isPoisoned -> androidx.compose.ui.graphics.ColorFilter.tint(
                Color(0xFF22C55E).copy(alpha = 0.34f),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            isSlowed -> androidx.compose.ui.graphics.ColorFilter.tint(
                FrostCyan.copy(alpha = 0.34f),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            !isNeutralWave && factionColor == CrimsonBanner -> androidx.compose.ui.graphics.ColorFilter.tint(
                CrimsonBanner.copy(alpha = 0.16f),
                androidx.compose.ui.graphics.BlendMode.SrcAtop
            )
            else -> null
        }
        drawBottomAnchoredSprite(
            image = sprite,
            footAnchor = Offset(footCenter.x, footCenter.y + r * 0.08f),
            targetHeight = targetHeight,
            maxWidth = targetHeight * 1.40f,
            flipHorizontal = !facingRight,
            tiltDegrees = tiltDeg,
            colorFilter = colorFilter
        )
        return
    }

    withTransform({
        translate(left = footCenter.x, top = footCenter.y)
        scale(scaleX = if (facingRight) 1f else -1f, scaleY = 1f, pivot = Offset.Zero)
        rotate(degrees = tiltDeg, pivot = Offset(0f, -r * 0.4f))
    }) {
        when (type) {
            TroopType.GOBLIN_RAIDER -> {
                val skin = tintColor(Color(0xFF56C958), flash, isSlowed)
                val skinDark = tintColor(Color(0xFF2D8A38), flash, isSlowed)
                val vest = tintColor(Color(0xFF6B4226), flash, isSlowed)
                val scarf = tintColor(accent, flash, isSlowed)

                // Darting feet
                drawOutlinedCircle(Offset(-r * 0.30f + stride * r * 0.28f, -r * 0.10f), r * 0.20f, Color(0xFF3E2723), ink, outlineW * 0.7f)
                drawOutlinedCircle(Offset(r * 0.28f - stride * r * 0.28f, -r * 0.10f), r * 0.20f, Color(0xFF3E2723), ink, outlineW * 0.7f)

                // Hunched leather vest torso + faction scarf
                drawOval(vest, Offset(-r * 0.48f, -r * 0.88f), Size(r * 0.96f, r * 0.74f))
                drawOval(ink, Offset(-r * 0.48f, -r * 0.88f), Size(r * 0.96f, r * 0.74f), style = Stroke(width = outlineW))
                // Fluttering scarf tail
                val scarfTail = Path().apply {
                    moveTo(-r * 0.30f, -r * 0.76f)
                    lineTo(-r * 0.96f, -r * 0.62f + stride * r * 0.12f)
                    lineTo(-r * 0.78f, -r * 0.38f + stride * r * 0.10f)
                    lineTo(-r * 0.22f, -r * 0.56f)
                    close()
                }
                drawFilledOutlinedPath(scarfTail, scarf, ink, outlineW * 0.75f)

                // Expressive oversized goblin head + long pointed ears!
                val headC = Offset(r * 0.08f, -r * 1.12f)
                val backEar = Path().apply {
                    moveTo(headC.x - r * 0.36f, headC.y - r * 0.08f)
                    lineTo(headC.x - r * 1.05f, headC.y - r * 0.34f)
                    lineTo(headC.x - r * 0.32f, headC.y + r * 0.20f)
                    close()
                }
                val frontEar = Path().apply {
                    moveTo(headC.x + r * 0.32f, headC.y - r * 0.06f)
                    lineTo(headC.x + r * 0.88f, headC.y - r * 0.26f)
                    lineTo(headC.x + r * 0.28f, headC.y + r * 0.18f)
                    close()
                }
                drawFilledOutlinedPath(backEar, skinDark, ink, outlineW * 0.8f)
                drawFilledOutlinedPath(frontEar, skin, ink, outlineW * 0.8f)
                drawOutlinedCircle(headC, r * 0.50f, skin, ink, outlineW)
                // Mischievous glowing yellow eyes, fierce angled brow & cheeky tusk grin
                drawCircle(Color(0xFFFEF08A), r * 0.14f, Offset(headC.x + r * 0.18f, headC.y - r * 0.05f))
                drawCircle(ink, r * 0.065f, Offset(headC.x + r * 0.22f, headC.y - r * 0.05f))
                drawLine(ink, Offset(headC.x + r * 0.02f, headC.y - r * 0.22f), Offset(headC.x + r * 0.36f, headC.y - r * 0.14f), strokeWidth = (r * 0.09f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
                drawLine(ink, Offset(headC.x + r * 0.06f, headC.y + r * 0.20f), Offset(headC.x + r * 0.34f, headC.y + r * 0.14f), strokeWidth = (r * 0.08f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                drawCircle(Color.White, r * 0.055f, Offset(headC.x + r * 0.28f, headC.y + r * 0.14f))

                // Curved jagged steel dagger held forward
                val knifeBase = Offset(r * 0.44f, -r * 0.56f - stride * r * 0.12f)
                val blade = Path().apply {
                    moveTo(knifeBase.x, knifeBase.y)
                    quadraticTo(knifeBase.x + r * 0.46f, knifeBase.y - r * 0.16f, knifeBase.x + r * 0.62f, knifeBase.y - r * 0.54f)
                    lineTo(knifeBase.x + r * 0.22f, knifeBase.y - r * 0.22f)
                    close()
                }
                drawFilledOutlinedPath(blade, Color(0xFFE2E8F0), ink, outlineW * 0.75f)
                // Small wooden buckler on side
                drawOutlinedCircle(Offset(-r * 0.32f, -r * 0.48f), r * 0.30f, RenderTokens.WoodLight, ink, outlineW * 0.8f)
                drawCircle(SovereignGold, r * 0.09f, Offset(-r * 0.32f, -r * 0.48f))
            }

            TroopType.IRON_FOOTMAN -> {
                val steel = tintColor(Color(0xFFCBD5E1), flash, isSlowed)
                val steelDark = tintColor(Color(0xFF64748B), flash, isSlowed)
                val crest = tintColor(accent, flash, isSlowed)

                // Armored sabaton boots
                drawOutlinedCircle(Offset(-r * 0.28f + stride * r * 0.24f, -r * 0.12f), r * 0.22f, steelDark, ink, outlineW * 0.75f)
                drawOutlinedCircle(Offset(r * 0.26f - stride * r * 0.24f, -r * 0.12f), r * 0.22f, steelDark, ink, outlineW * 0.75f)

                // Raised gleaming broadsword behind/right
                val swordBase = Offset(r * 0.40f, -r * 0.62f + stride * r * 0.10f)
                drawLine(ink, swordBase, Offset(swordBase.x + r * 0.42f, swordBase.y - r * 0.76f), strokeWidth = (r * 0.24f).coerceAtLeast(3f), cap = StrokeCap.Round)
                drawLine(Color(0xFFF1F5F9), swordBase, Offset(swordBase.x + r * 0.42f, swordBase.y - r * 0.76f), strokeWidth = (r * 0.13f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                drawLine(SovereignGold, Offset(swordBase.x - r * 0.12f, swordBase.y - r * 0.04f), Offset(swordBase.x + r * 0.22f, swordBase.y + r * 0.08f), strokeWidth = (r * 0.12f).coerceAtLeast(1.6f), cap = StrokeCap.Round)

                // Steel breastplate torso
                val torso = Path().apply {
                    moveTo(-r * 0.54f, -r * 0.24f)
                    lineTo(-r * 0.50f, -r * 1.00f)
                    lineTo(r * 0.50f, -r * 1.00f)
                    lineTo(r * 0.54f, -r * 0.24f)
                    close()
                }
                drawFilledOutlinedPath(torso, steelDark, ink, outlineW)
                drawOutlinedCircle(Offset(-r * 0.46f, -r * 0.88f), r * 0.24f, steel, ink, outlineW * 0.75f)

                // Crested Knight Great-Helm + Faction Plume!
                val helmC = Offset(0f, -r * 1.24f)
                val plume = Path().apply {
                    moveTo(helmC.x - r * 0.08f, helmC.y - r * 0.44f)
                    quadraticTo(helmC.x - r * 0.56f, helmC.y - r * 0.82f, helmC.x - r * 0.74f, helmC.y - r * 0.26f + stride * r * 0.08f)
                    quadraticTo(helmC.x - r * 0.36f, helmC.y - r * 0.36f, helmC.x - r * 0.10f, helmC.y - r * 0.20f)
                    close()
                }
                drawFilledOutlinedPath(plume, crest, ink, outlineW * 0.75f)
                drawOutlinedCircle(helmC, r * 0.44f, steel, ink, outlineW)
                // Metallic helm highlight & dark T-visor slit
                drawCircle(Color.White.copy(alpha = 0.55f), r * 0.13f, Offset(helmC.x - r * 0.14f, helmC.y - r * 0.18f))
                drawLine(ink, Offset(helmC.x + r * 0.04f, helmC.y - r * 0.04f), Offset(helmC.x + r * 0.40f, helmC.y - r * 0.04f), strokeWidth = (r * 0.13f).coerceAtLeast(1.8f), cap = StrokeCap.Round)

                // Large Heraldic Kite Shield in foreground
                val shield = Path().apply {
                    moveTo(-r * 0.10f, -r * 0.96f)
                    lineTo(r * 0.66f, -r * 0.92f)
                    lineTo(r * 0.58f, -r * 0.36f)
                    lineTo(r * 0.26f, -r * 0.08f)
                    lineTo(-r * 0.12f, -r * 0.38f)
                    close()
                }
                drawFilledOutlinedPath(shield, crest, ink, outlineW)
                drawPath(shield, SovereignGoldBright, style = Stroke(width = (r * 0.08f).coerceAtLeast(1.2f)))
                drawLine(SovereignGoldBright, Offset(r * 0.26f, -r * 0.86f), Offset(r * 0.26f, -r * 0.24f), strokeWidth = (r * 0.10f).coerceAtLeast(1.4f))
                drawLine(SovereignGoldBright, Offset(r * 0.04f, -r * 0.60f), Offset(r * 0.50f, -r * 0.60f), strokeWidth = (r * 0.10f).coerceAtLeast(1.4f))
            }

            TroopType.WOLF_RIDER -> {
                val fur = tintColor(Color(0xFF475569), flash, isSlowed)
                val furLight = tintColor(Color(0xFF94A3B8), flash, isSlowed)
                val furBelly = tintColor(Color(0xFFCBD5E1), flash, isSlowed)
                val riderCloak = tintColor(accent, flash, isSlowed)

                // Bushy wagging wolf tail
                val tail = Path().apply {
                    moveTo(-r * 0.82f, -r * 0.58f)
                    quadraticTo(-r * 1.44f, -r * 0.94f + stride * r * 0.18f, -r * 1.24f, -r * 0.36f)
                    close()
                }
                drawFilledOutlinedPath(tail, fur, ink, outlineW * 0.75f)

                // Galloping wolf legs (4-leg silhouette with darker back legs)
                drawLine(ink, Offset(-r * 0.52f, -r * 0.42f), Offset(-r * 0.34f - stride * r * 0.28f, -r * 0.06f), strokeWidth = (r * 0.22f).coerceAtLeast(2.6f), cap = StrokeCap.Round)
                drawLine(ink, Offset(r * 0.44f, -r * 0.42f), Offset(r * 0.34f + stride * r * 0.28f, -r * 0.06f), strokeWidth = (r * 0.22f).coerceAtLeast(2.6f), cap = StrokeCap.Round)
                drawLine(ink, Offset(-r * 0.66f, -r * 0.42f), Offset(-r * 0.94f + stride * r * 0.34f, -r * 0.04f), strokeWidth = (r * 0.26f).coerceAtLeast(3f), cap = StrokeCap.Round)
                drawLine(fur, Offset(-r * 0.66f, -r * 0.42f), Offset(-r * 0.94f + stride * r * 0.34f, -r * 0.04f), strokeWidth = (r * 0.15f).coerceAtLeast(1.9f), cap = StrokeCap.Round)
                drawLine(ink, Offset(r * 0.58f, -r * 0.42f), Offset(r * 0.92f - stride * r * 0.34f, -r * 0.04f), strokeWidth = (r * 0.26f).coerceAtLeast(3f), cap = StrokeCap.Round)
                drawLine(furLight, Offset(r * 0.58f, -r * 0.42f), Offset(r * 0.92f - stride * r * 0.34f, -r * 0.04f), strokeWidth = (r * 0.15f).coerceAtLeast(1.9f), cap = StrokeCap.Round)

                // Muscular wolf torso + pale chest ruff
                drawOval(fur, Offset(-r * 0.95f, -r * 0.92f), Size(r * 1.78f, r * 0.64f))
                drawOval(furBelly.copy(alpha = 0.7f), Offset(-r * 0.38f, -r * 0.52f), Size(r * 1.05f, r * 0.22f))
                drawOval(ink, Offset(-r * 0.95f, -r * 0.92f), Size(r * 1.78f, r * 0.64f), style = Stroke(width = outlineW))
                drawOutlinedCircle(Offset(r * 0.64f, -r * 0.78f), r * 0.36f, furLight, ink, outlineW * 0.85f)

                // Fierce wolf snout, nose, fang & perked ears
                val head = Path().apply {
                    moveTo(r * 0.72f, -r * 1.02f)
                    lineTo(r * 1.38f, -r * 0.76f)
                    lineTo(r * 1.24f, -r * 0.62f)
                    lineTo(r * 0.80f, -r * 0.56f)
                    close()
                }
                drawFilledOutlinedPath(head, furLight, ink, outlineW * 0.85f)
                // Black nose tip + white fang
                drawCircle(ink, r * 0.08f, Offset(r * 1.35f, -r * 0.76f))
                drawCircle(Color.White, r * 0.065f, Offset(r * 1.16f, -r * 0.61f))
                val ear = Path().apply {
                    moveTo(r * 0.64f, -r * 1.00f)
                    lineTo(r * 0.74f, -r * 1.36f)
                    lineTo(r * 0.94f, -r * 0.94f)
                    close()
                }
                drawFilledOutlinedPath(ear, fur, ink, outlineW * 0.75f)
                drawCircle(Color(0xFFFBBF24), r * 0.095f, Offset(r * 0.96f, -r * 0.84f))
                drawCircle(ink, r * 0.04f, Offset(r * 0.99f, -r * 0.84f))

                // Flowing rider cape behind saddle
                val cape = Path().apply {
                    moveTo(-r * 0.30f, -r * 1.24f)
                    lineTo(-r * 1.18f, -r * 1.16f + stride * r * 0.14f)
                    lineTo(-r * 0.96f, -r * 0.78f + stride * r * 0.10f)
                    lineTo(-r * 0.24f, -r * 0.88f)
                    close()
                }
                drawFilledOutlinedPath(cape, riderCloak, ink, outlineW * 0.75f)

                // Rider armored torso + horned raider helm
                drawRoundRect(riderCloak, Offset(-r * 0.42f, -r * 1.34f), Size(r * 0.68f, r * 0.56f), CornerRadius(r * 0.22f, r * 0.22f))
                drawRoundRect(ink, Offset(-r * 0.42f, -r * 1.34f), Size(r * 0.68f, r * 0.56f), CornerRadius(r * 0.22f, r * 0.22f), style = Stroke(width = outlineW * 0.85f))
                val helmC = Offset(-r * 0.06f, -r * 1.50f)
                // Curved Viking horns on rider helm
                val hornL = Path().apply {
                    moveTo(helmC.x - r * 0.24f, helmC.y - r * 0.12f)
                    quadraticTo(helmC.x - r * 0.54f, helmC.y - r * 0.30f, helmC.x - r * 0.44f, helmC.y - r * 0.52f)
                    lineTo(helmC.x - r * 0.18f, helmC.y - r * 0.26f)
                    close()
                }
                val hornR = Path().apply {
                    moveTo(helmC.x + r * 0.20f, helmC.y - r * 0.14f)
                    quadraticTo(helmC.x + r * 0.48f, helmC.y - r * 0.32f, helmC.x + r * 0.38f, helmC.y - r * 0.52f)
                    lineTo(helmC.x + r * 0.14f, helmC.y - r * 0.26f)
                    close()
                }
                drawFilledOutlinedPath(hornL, Color(0xFFF5E6C8), ink, outlineW * 0.65f)
                drawFilledOutlinedPath(hornR, Color(0xFFF5E6C8), ink, outlineW * 0.65f)
                drawOutlinedCircle(helmC, r * 0.30f, Color(0xFF475569), ink, outlineW * 0.85f)
                drawCircle(Color(0xFFFEF08A), r * 0.07f, Offset(helmC.x + r * 0.14f, helmC.y + r * 0.02f))

                // Angled war-spear with sharp steel blade & fluttering pennon
                val spearStart = Offset(-r * 0.38f, -r * 1.00f)
                val spearTip = Offset(r * 1.48f, -r * 1.24f)
                drawLine(ink, spearStart, spearTip, strokeWidth = (r * 0.16f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                drawLine(RenderTokens.WoodLight, spearStart, spearTip, strokeWidth = (r * 0.08f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                val spearHead = Path().apply {
                    moveTo(spearTip.x + r * 0.24f, spearTip.y - r * 0.03f)
                    lineTo(spearTip.x - r * 0.14f, spearTip.y - r * 0.14f)
                    lineTo(spearTip.x - r * 0.12f, spearTip.y + r * 0.10f)
                    close()
                }
                drawFilledOutlinedPath(spearHead, Color(0xFFE2E8F0), ink, outlineW * 0.65f)
                val pennant = Path().apply {
                    moveTo(r * 1.06f, -r * 1.18f)
                    lineTo(r * 0.62f, -r * 0.90f + stride * r * 0.08f)
                    lineTo(r * 0.82f, -r * 1.16f)
                    close()
                }
                drawFilledOutlinedPath(pennant, riderCloak, ink, outlineW * 0.65f)
            }

            TroopType.RUNE_GOLEM -> {
                val rock = tintColor(Color(0xFF57534E), flash, isSlowed)
                val rockLight = tintColor(Color(0xFF78716C), flash, isSlowed)
                val rockDark = tintColor(Color(0xFF292524), flash, isSlowed)
                val runeColor = if (flash) Color.White else ArcaneViolet

                // Heavy stomping boulder legs
                drawRoundRect(rockDark, Offset(-r * 0.56f, -r * 0.42f + stride * r * 0.12f), Size(r * 0.42f, r * 0.42f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(-r * 0.56f, -r * 0.42f + stride * r * 0.12f), Size(r * 0.42f, r * 0.42f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.8f))
                drawRoundRect(rockDark, Offset(r * 0.14f, -r * 0.42f - stride * r * 0.12f), Size(r * 0.42f, r * 0.42f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(r * 0.14f, -r * 0.42f - stride * r * 0.12f), Size(r * 0.42f, r * 0.42f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.8f))

                // Hulking faceted basalt torso
                val torso = Path().apply {
                    moveTo(-r * 0.72f, -r * 0.34f)
                    lineTo(-r * 0.92f, -r * 1.16f)
                    lineTo(-r * 0.42f, -r * 1.48f)
                    lineTo(r * 0.48f, -r * 1.48f)
                    lineTo(r * 0.92f, -r * 1.14f)
                    lineTo(r * 0.68f, -r * 0.34f)
                    close()
                }
                drawPath(
                    torso,
                    brush = Brush.horizontalGradient(listOf(rockLight, rock, rockDark), -r * 0.92f, r * 0.92f)
                )
                drawPath(torso, ink, style = Stroke(width = outlineW, join = StrokeJoin.Round))

                // Glowing arcane rune cracks & chest core!
                val core = Offset(0f, -r * 0.92f)
                drawLine(runeColor.copy(alpha = 0.75f), core, Offset(-r * 0.52f, -r * 1.18f), strokeWidth = (r * 0.08f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                drawLine(runeColor.copy(alpha = 0.75f), core, Offset(r * 0.52f, -r * 1.14f), strokeWidth = (r * 0.08f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                drawLine(runeColor.copy(alpha = 0.70f), core, Offset(-r * 0.34f, -r * 0.52f), strokeWidth = (r * 0.07f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                drawLine(runeColor.copy(alpha = 0.70f), core, Offset(r * 0.36f, -r * 0.54f), strokeWidth = (r * 0.07f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                drawCircle(runeColor.copy(alpha = 0.45f), r * 0.44f, core)
                drawRegularPolygon(core, r * 0.28f, 4, 0f, runeColor)
                drawCircle(Color(0xFFF3E8FF), r * 0.13f, core)

                // Chiseled hexagonal boulder shoulders & gauntlets
                drawRegularPolygon(Offset(-r * 0.84f, -r * 1.02f), r * 0.35f, 6, 0.2f, rockLight)
                drawRegularPolygon(Offset(-r * 0.84f, -r * 1.02f), r * 0.35f, 6, 0.2f, ink, strokeWidth = outlineW * 0.85f)
                drawRegularPolygon(Offset(r * 0.84f, -r * 1.02f), r * 0.35f, 6, -0.2f, rock)
                drawRegularPolygon(Offset(r * 0.84f, -r * 1.02f), r * 0.35f, 6, -0.2f, ink, strokeWidth = outlineW * 0.85f)
                drawRegularPolygon(Offset(-r * 0.96f, -r * 0.52f - stride * r * 0.20f), r * 0.33f, 6, 0.3f, rockLight)
                drawRegularPolygon(Offset(-r * 0.96f, -r * 0.52f - stride * r * 0.20f), r * 0.33f, 6, 0.3f, ink, strokeWidth = outlineW * 0.85f)
                drawRegularPolygon(Offset(r * 0.96f, -r * 0.52f + stride * r * 0.20f), r * 0.33f, 6, -0.3f, rock)
                drawRegularPolygon(Offset(r * 0.96f, -r * 0.52f + stride * r * 0.20f), r * 0.33f, 6, -0.3f, ink, strokeWidth = outlineW * 0.85f)

                // Monolithic stone head with glowing violet rune eyes
                val headBox = Path().apply {
                    moveTo(-r * 0.36f, -r * 1.36f)
                    lineTo(-r * 0.30f, -r * 1.76f)
                    lineTo(r * 0.32f, -r * 1.76f)
                    lineTo(r * 0.38f, -r * 1.36f)
                    close()
                }
                drawFilledOutlinedPath(headBox, rockLight, ink, outlineW * 0.9f)
                drawCircle(Color(0xFFE9D5FF), r * 0.10f, Offset(r * 0.12f, -r * 1.56f))
                drawCircle(Color(0xFFE9D5FF), r * 0.08f, Offset(-r * 0.08f, -r * 1.56f))
            }

            TroopType.SIEGE_RAM -> {
                val oak = tintColor(RenderTokens.WoodMid, flash, isSlowed)
                val oakLight = tintColor(RenderTokens.WoodLight, flash, isSlowed)
                val iron = tintColor(Color(0xFF334155), flash, isSlowed)
                val bannerCol = tintColor(accent, flash, isSlowed)

                // Protruding bronze horned battering ram log in front!
                drawRoundRect(RenderTokens.WoodDark, Offset(r * 0.45f, -r * 0.66f), Size(r * 0.88f, r * 0.34f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(r * 0.45f, -r * 0.66f), Size(r * 0.88f, r * 0.34f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.8f))
                // Swept bronze ram horn behind the ram head
                val ramHorn = Path().apply {
                    moveTo(r * 1.24f, -r * 0.66f)
                    quadraticTo(r * 1.10f, -r * 0.96f, r * 0.88f, -r * 0.78f)
                    quadraticTo(r * 1.06f, -r * 0.74f, r * 1.16f, -r * 0.56f)
                    close()
                }
                drawFilledOutlinedPath(ramHorn, SovereignGoldBright, ink, outlineW * 0.65f)
                drawOutlinedCircle(Offset(r * 1.32f, -r * 0.50f), r * 0.26f, SovereignGold, ink, outlineW * 0.85f)
                drawCircle(SovereignGoldBright, r * 0.12f, Offset(r * 1.36f, -r * 0.54f))

                // Pitched armored timber roof canopy (3/4 oblique perspective)
                val roof = Path().apply {
                    moveTo(-r * 1.12f, -r * 0.32f)
                    lineTo(-r * 0.96f, -r * 1.18f)
                    lineTo(r * 0.78f, -r * 1.18f)
                    lineTo(r * 1.02f, -r * 0.32f)
                    close()
                }
                drawPath(roof, brush = Brush.verticalGradient(listOf(oakLight, oak, RenderTokens.WoodDark), -r * 1.18f, -r * 0.32f))
                drawPath(roof, ink, style = Stroke(width = outlineW, join = StrokeJoin.Round))

                // Iron plating ribs & faction banner stripe across roof
                for (rx in listOf(-r * 0.58f, 0f, r * 0.52f)) {
                    drawLine(iron, Offset(rx, -r * 1.16f), Offset(rx + r * 0.06f, -r * 0.34f), strokeWidth = (r * 0.15f).coerceAtLeast(2.2f))
                }
                drawLine(bannerCol, Offset(-r * 0.90f, -r * 0.84f), Offset(r * 0.80f, -r * 0.84f), strokeWidth = (r * 0.18f).coerceAtLeast(2.4f))

                // Fluttering war banner atop stern
                drawLine(SovereignGold, Offset(-r * 0.78f, -r * 1.18f), Offset(-r * 0.78f, -r * 1.72f), strokeWidth = (r * 0.10f).coerceAtLeast(1.5f))
                val flag = Path().apply {
                    moveTo(-r * 0.78f, -r * 1.72f)
                    lineTo(-r * 1.40f, -r * 1.56f + stride * r * 0.08f)
                    lineTo(-r * 0.78f, -r * 1.38f)
                    close()
                }
                drawFilledOutlinedPath(flag, bannerCol, ink, outlineW * 0.7f)

                // Rotating spoked iron wheels (visibly turning with walkPhase!)
                val wheelR = r * 0.32f
                val spokeRot = walkPhase * 1.6f
                for (wx in listOf(-r * 0.68f, r * 0.56f)) {
                    val wc = Offset(wx, -wheelR * 0.72f)
                    drawOutlinedCircle(wc, wheelR, iron, ink, outlineW * 0.85f)
                    for (k in 0 until 2) {
                        val a = spokeRot + k * (PI / 2.0).toFloat()
                        drawLine(SovereignGold, wc - Offset(cos(a) * wheelR * 0.78f, sin(a) * wheelR * 0.78f), wc + Offset(cos(a) * wheelR * 0.78f, sin(a) * wheelR * 0.78f), strokeWidth = (r * 0.08f).coerceAtLeast(1.2f))
                    }
                    drawCircle(SovereignGoldBright, wheelR * 0.25f, wc)
                }
            }

            TroopType.WAR_CLERIC -> {
                val robe = tintColor(Color(0xFFF3EFE6), flash, isSlowed)
                val robeShade = tintColor(Color(0xFFD6CEC0), flash, isSlowed)
                val mantle = tintColor(accent, flash, isSlowed)
                val healGlow = if (flash) Color.White else EmeraldEco

                // Marching boots beneath clerical vestments
                drawOutlinedCircle(Offset(-r * 0.24f + stride * r * 0.22f, -r * 0.10f), r * 0.19f, RenderTokens.WoodDark, ink, outlineW * 0.7f)
                drawOutlinedCircle(Offset(r * 0.22f - stride * r * 0.22f, -r * 0.10f), r * 0.19f, RenderTokens.WoodDark, ink, outlineW * 0.7f)

                // Golden radiant halo behind hooded head
                drawCircle(
                    color = SovereignGoldBright.copy(alpha = 0.85f),
                    radius = r * 0.46f,
                    center = Offset(0f, -r * 1.24f),
                    style = Stroke(width = (r * 0.10f).coerceAtLeast(1.5f))
                )

                // Flowing ivory-and-gold robe skirt
                val robePath = Path().apply {
                    moveTo(-r * 0.62f, -r * 0.16f)
                    lineTo(-r * 0.44f, -r * 1.02f)
                    lineTo(r * 0.44f, -r * 1.02f)
                    lineTo(r * 0.62f, -r * 0.16f)
                    close()
                }
                drawPath(robePath, brush = Brush.horizontalGradient(listOf(robe, robeShade), -r * 0.62f, r * 0.62f))
                drawPath(robePath, ink, style = Stroke(width = outlineW, join = StrokeJoin.Round))

                // Faction shoulder mantle & emerald healing cross crest
                val stole = Path().apply {
                    moveTo(-r * 0.48f, -r * 0.98f)
                    lineTo(r * 0.48f, -r * 0.98f)
                    lineTo(r * 0.32f, -r * 0.46f)
                    lineTo(-r * 0.32f, -r * 0.46f)
                    close()
                }
                drawFilledOutlinedPath(stole, mantle, ink, outlineW * 0.75f)
                drawLine(healGlow, Offset(0f, -r * 0.88f), Offset(0f, -r * 0.56f), strokeWidth = (r * 0.12f).coerceAtLeast(1.7f), cap = StrokeCap.Round)
                drawLine(healGlow, Offset(-r * 0.16f, -r * 0.72f), Offset(r * 0.16f, -r * 0.72f), strokeWidth = (r * 0.12f).coerceAtLeast(1.7f), cap = StrokeCap.Round)

                // Hooded cleric head with warm glowing eyes
                val headC = Offset(0f, -r * 1.22f)
                drawOutlinedCircle(headC, r * 0.38f, robe, ink, outlineW * 0.9f)
                drawCircle(Color(0xFF1E293B), r * 0.22f, Offset(headC.x + r * 0.08f, headC.y + r * 0.02f))
                drawCircle(SovereignGoldBright, r * 0.07f, Offset(headC.x + r * 0.14f, headC.y))

                // Radiant healing sun-staff held forward
                val staffBase = Offset(r * 0.56f, -r * 0.18f)
                val staffTop = Offset(r * 0.76f, -r * 1.44f - stride * r * 0.06f)
                drawLine(ink, staffBase, staffTop, strokeWidth = (r * 0.16f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                drawLine(SovereignGold, staffBase, staffTop, strokeWidth = (r * 0.08f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                drawCircle(healGlow.copy(alpha = 0.42f), r * 0.34f, staffTop)
                drawOutlinedCircle(staffTop, r * 0.20f, healGlow, ink, outlineW * 0.65f)
                drawCircle(Color(0xFFFFFBEB), r * 0.09f, staffTop)
            }

            TroopType.IRON_BEHEMOTH -> {
                val armorDark = tintColor(Color(0xFF1E2433), flash, isSlowed)
                val armorMid = tintColor(Color(0xFF374151), flash, isSlowed)
                val armorTrim = tintColor(SovereignGold, flash, isSlowed)
                val furnace = if (flash) Color.White else PyreFlame

                // Colossal armored greave feet
                drawRoundRect(armorDark, Offset(-r * 0.66f, -r * 0.44f + stride * r * 0.10f), Size(r * 0.48f, r * 0.44f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(-r * 0.66f, -r * 0.44f + stride * r * 0.10f), Size(r * 0.48f, r * 0.44f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.85f))
                drawRoundRect(armorDark, Offset(r * 0.18f, -r * 0.44f - stride * r * 0.10f), Size(r * 0.48f, r * 0.44f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(r * 0.18f, -r * 0.44f - stride * r * 0.10f), Size(r * 0.48f, r * 0.44f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.85f))

                // Towering obsidian dreadnought chassis
                val hull = Path().apply {
                    moveTo(-r * 0.84f, -r * 0.34f)
                    lineTo(-r * 1.02f, -r * 1.24f)
                    lineTo(-r * 0.46f, -r * 1.62f)
                    lineTo(r * 0.48f, -r * 1.62f)
                    lineTo(r * 1.02f, -r * 1.24f)
                    lineTo(r * 0.82f, -r * 0.34f)
                    close()
                }
                drawPath(hull, brush = Brush.horizontalGradient(listOf(armorMid, armorDark, Color(0xFF111827)), -r * 1.02f, r * 1.02f))
                drawPath(hull, ink, style = Stroke(width = outlineW, join = StrokeJoin.Round))

                // Blazing molten furnace grate in chest + gilded trim
                val coreC = Offset(0f, -r * 0.94f)
                drawCircle(furnace.copy(alpha = 0.45f), r * 0.46f, coreC)
                drawRoundRect(furnace, Offset(-r * 0.34f, -r * 1.14f), Size(r * 0.68f, r * 0.40f), CornerRadius(r * 0.14f, r * 0.14f))
                drawRoundRect(PyreEmberGlow, Offset(-r * 0.22f, -r * 1.06f), Size(r * 0.44f, r * 0.24f), CornerRadius(r * 0.10f, r * 0.10f))
                drawRoundRect(armorTrim, Offset(-r * 0.34f, -r * 1.14f), Size(r * 0.68f, r * 0.40f), CornerRadius(r * 0.14f, r * 0.14f), style = Stroke(width = (r * 0.08f).coerceAtLeast(1.4f)))

                // Spiked bronze-trimmed pauldrons & colossal war-hammer arm
                drawOutlinedCircle(Offset(-r * 0.92f, -r * 1.18f), r * 0.38f, armorMid, ink, outlineW * 0.85f)
                drawOutlinedCircle(Offset(r * 0.92f, -r * 1.18f), r * 0.38f, armorDark, ink, outlineW * 0.85f)
                drawCircle(armorTrim, r * 0.14f, Offset(-r * 0.92f, -r * 1.18f))
                drawCircle(armorTrim, r * 0.14f, Offset(r * 0.92f, -r * 1.18f))

                // Heavy forward war-hammer
                val hammerGrip = Offset(r * 0.92f, -r * 0.66f + stride * r * 0.16f)
                val hammerHead = Offset(r * 1.38f, -r * 1.24f + stride * r * 0.16f)
                drawLine(ink, hammerGrip, hammerHead, strokeWidth = (r * 0.20f).coerceAtLeast(2.6f), cap = StrokeCap.Round)
                drawLine(armorTrim, hammerGrip, hammerHead, strokeWidth = (r * 0.10f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                drawRoundRect(armorMid, Offset(hammerHead.x - r * 0.28f, hammerHead.y - r * 0.32f), Size(r * 0.56f, r * 0.44f), CornerRadius(4f, 4f))
                drawRoundRect(ink, Offset(hammerHead.x - r * 0.28f, hammerHead.y - r * 0.32f), Size(r * 0.56f, r * 0.44f), CornerRadius(4f, 4f), style = Stroke(width = outlineW * 0.8f))

                // Horned dreadnought great-helm with glowing magma visor
                val helmC = Offset(0f, -r * 1.66f)
                val hornL = Path().apply {
                    moveTo(helmC.x - r * 0.30f, helmC.y - r * 0.10f)
                    quadraticTo(helmC.x - r * 0.78f, helmC.y - r * 0.28f, helmC.x - r * 0.66f, helmC.y - r * 0.66f)
                    lineTo(helmC.x - r * 0.24f, helmC.y - r * 0.30f)
                    close()
                }
                val hornR = Path().apply {
                    moveTo(helmC.x + r * 0.30f, helmC.y - r * 0.10f)
                    quadraticTo(helmC.x + r * 0.78f, helmC.y - r * 0.28f, helmC.x + r * 0.66f, helmC.y - r * 0.66f)
                    lineTo(helmC.x + r * 0.24f, helmC.y - r * 0.30f)
                    close()
                }
                drawFilledOutlinedPath(hornL, SovereignGoldBright, ink, outlineW * 0.75f)
                drawFilledOutlinedPath(hornR, SovereignGoldBright, ink, outlineW * 0.75f)
                drawOutlinedCircle(helmC, r * 0.38f, armorDark, ink, outlineW * 0.9f)
                drawLine(furnace, Offset(helmC.x - r * 0.16f, helmC.y), Offset(helmC.x + r * 0.26f, helmC.y), strokeWidth = (r * 0.12f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            }
        }
    }
}
