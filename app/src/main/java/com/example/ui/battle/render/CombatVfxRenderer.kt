package com.example.ui.battle.render

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.game.model.EffectKind
import com.example.game.model.ProjectileEntity
import com.example.game.model.TowerType
import com.example.game.model.VisualEffect
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.EmeraldEco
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 2.5D parabolic arcing projectile renderer with ground shadows and tier-scaled trails.
 * Arrows, cannonballs, and pyre fireballs arc upward in pseudo-height (`sin(flight * PI) * peak`)
 * while casting a soft elliptical shadow along the terrain underneath.
 */
internal fun DrawScope.drawProjectile25D(proj: ProjectileEntity) {
    val startPx = toPx(proj.from)
    val groundPx = toPx(proj.current)
    val endPx = toPx(proj.lastKnownTargetPos)
    val unit = min(size.width, size.height)
    val tier = proj.towerLevel.coerceIn(1, TowerType.MAX_LEVEL)

    val totalDist = hypot(endPx.x - startPx.x, endPx.y - startPx.y).coerceAtLeast(1f)
    val traveled = hypot(groundPx.x - startPx.x, groundPx.y - startPx.y)
    val flightFrac = (traveled / totalDist).coerceIn(0f, 1f)

    val arcPeak = when (proj.sourceTowerType) {
        TowerType.BOMBARD -> (totalDist * 0.28f).coerceIn(unit * 0.06f, unit * 0.24f)
        TowerType.PYRE -> (totalDist * 0.18f).coerceIn(unit * 0.04f, unit * 0.16f)
        TowerType.ARCHER -> (totalDist * 0.14f).coerceIn(unit * 0.03f, unit * 0.12f)
        TowerType.ARCANE, TowerType.FROST -> unit * 0.025f
    }
    val liftY = sin(flightFrac * PI.toFloat()) * arcPeak
    val p = Offset(groundPx.x, groundPx.y - liftY)

    // Soft ground shadow directly beneath arcing projectile
    if (arcPeak > unit * 0.03f) {
        val shadowScale = (1f - sin(flightFrac * PI.toFloat()) * 0.35f).coerceIn(0.55f, 1f)
        val shadowR = unit * 0.022f * shadowScale
        drawOval(
            color = RenderTokens.SoftShadow.copy(alpha = 0.38f),
            topLeft = Offset(groundPx.x - shadowR, groundPx.y - shadowR * 0.45f),
            size = Size(shadowR * 2f, shadowR * 0.9f)
        )
    }

    // Approximate visual tangent along the 2.5D arc so arrows pitch upward on launch & dive into targets
    val dx = endPx.x - startPx.x
    val dy = (endPx.y - startPx.y) - cos(flightFrac * PI.toFloat()) * PI.toFloat() * arcPeak
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len

    val nx = -uy
    val ny = ux

    when (proj.sourceTowerType) {
        TowerType.ARCHER -> {
            val isVenom = proj.poisonDps > 0f
            val tailLen = unit * (0.044f + tier * 0.005f)
            val tail = Offset(p.x - ux * tailLen, p.y - uy * tailLen)
            val tip = Offset(p.x + ux * unit * 0.010f, p.y + uy * unit * 0.010f)
            // Crisp wind motion streak behind arrow (emerald toxin streak for Venomwood Marksman)
            val streakColor = when {
                isVenom -> Color(0xFF22C55E)
                tier >= 4 -> SovereignGoldBright
                else -> Color.White
            }
            drawLine(
                color = streakColor.copy(alpha = if (isVenom) 0.65f else 0.42f),
                start = Offset(p.x - ux * tailLen * 1.65f, p.y - uy * tailLen * 1.65f),
                end = tail,
                strokeWidth = if (isVenom) 3.2f else 2.6f,
                cap = StrokeCap.Round
            )
            // Fletching feathers
            val fletchLen = unit * 0.011f
            val fletchSpread = unit * 0.007f
            val fColor = when {
                isVenom -> Color(0xFF86EFAC)
                tier >= 4 -> Color(0xFFFEF08A)
                else -> ParchmentInk
            }
            drawLine(fColor, tail, Offset(tail.x - ux * fletchLen + nx * fletchSpread, tail.y - uy * fletchLen + ny * fletchSpread), strokeWidth = 2.0f, cap = StrokeCap.Round)
            drawLine(fColor, tail, Offset(tail.x - ux * fletchLen - nx * fletchSpread, tail.y - uy * fletchLen - ny * fletchSpread), strokeWidth = 2.0f, cap = StrokeCap.Round)
            // Dark-inked hardwood shaft
            drawLine(RenderTokens.InkOutline, tail, p, strokeWidth = 3.8f, cap = StrokeCap.Round)
            drawLine(if (isVenom) Color(0xFF16A34A) else if (tier >= 3) SovereignGoldBright else Color(0xFFD6A86E), tail, p, strokeWidth = 2.0f, cap = StrokeCap.Round)
            // Sharp triangular arrowhead
            val headW = unit * 0.0085f
            val head = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(p.x - ux * unit * 0.008f + nx * headW, p.y - uy * unit * 0.008f + ny * headW)
                lineTo(p.x - ux * unit * 0.004f, p.y - uy * unit * 0.004f)
                lineTo(p.x - ux * unit * 0.008f - nx * headW, p.y - uy * unit * 0.008f - ny * headW)
                close()
            }
            drawFilledOutlinedPath(head, if (isVenom) Color(0xFF4ADE80) else if (tier >= 4) SovereignGoldBright else Color(0xFFE2E8F0), RenderTokens.InkOutline, 1.4f)
        }

        TowerType.ARCANE -> {
            val isVoid = tier >= TowerType.MAX_LEVEL && proj.towerBranch == com.example.game.model.TowerBranch.B
            val boltCol = if (isVoid) Color(0xFFE11D48) else ArcaneViolet
            val coreR = unit * (0.013f + tier * 0.0018f) * if (isVoid) 1.2f else 1f
            val tail = Offset(p.x - ux * unit * 0.048f, p.y - uy * unit * 0.048f)
            drawLine(boltCol.copy(alpha = 0.50f), tail, p, strokeWidth = coreR * 1.30f, cap = StrokeCap.Round)
            drawLine(Color(0xFFF3E8FF).copy(alpha = 0.72f), Offset(p.x - ux * unit * 0.026f, p.y - uy * unit * 0.026f), p, strokeWidth = coreR * 0.55f, cap = StrokeCap.Round)
            drawCircle(boltCol.copy(alpha = 0.36f), radius = coreR * 1.55f, center = p)
            drawOutlinedCircle(p, coreR, boltCol, RenderTokens.InkOutline, 1.5f)
            drawCircle(if (isVoid) Color(0xFF1F0716) else if (tier >= 4) Color(0xFFFEF08A) else Color(0xFFFDF4FF), radius = coreR * 0.54f, center = p)
        }

        TowerType.BOMBARD -> {
            val shellR = unit * (0.015f + tier * 0.0016f)
            // Puffy cartoon smoke trail behind arcing iron cannonball
            val smoke1 = Offset(p.x - ux * unit * 0.028f, p.y - uy * unit * 0.028f)
            val smoke2 = Offset(p.x - ux * unit * 0.052f, p.y - uy * unit * 0.052f)
            drawCircle(Color(0xFFCBD5E1).copy(alpha = 0.44f), radius = shellR * 0.85f, center = smoke1)
            drawCircle(Color(0xFF94A3B8).copy(alpha = 0.24f), radius = shellR * 1.05f, center = smoke2)
            // Dark iron cannonball with metallic rim highlight & sizzling orange fuse spark
            drawOutlinedCircle(p, shellR, Color(0xFF273142), RenderTokens.InkOutline, 2.0f)
            drawCircle(Color(0xFF64748B), radius = shellR * 0.36f, center = Offset(p.x - shellR * 0.28f, p.y - shellR * 0.28f))
            // Glowing fuse spark at rear of shell
            val fusePos = Offset(p.x - ux * shellR * 0.95f, p.y - uy * shellR * 0.95f)
            drawCircle(BombardEmber.copy(alpha = 0.85f), radius = shellR * 0.52f, center = fusePos)
            drawCircle(Color(0xFFFFFBEB), radius = shellR * 0.26f, center = fusePos)
            if (tier >= 4) {
                drawCircle(SovereignGoldBright.copy(alpha = 0.75f), radius = shellR * 1.25f, center = p, style = Stroke(width = 1.6f))
            }
        }

        TowerType.PYRE -> {
            val isSolar = tier >= TowerType.MAX_LEVEL && proj.towerBranch == com.example.game.model.TowerBranch.B
            val orbR = unit * (0.014f + tier * 0.0018f)
            val wakeLen = unit * (0.042f + tier * 0.006f)
            val primaryCol = if (isSolar) SovereignGoldBright else PyreFlame
            val innerCol = if (isSolar) Color(0xFFFFFBEB) else PyreEmberGlow
            drawLine(primaryCol.copy(alpha = 0.65f), Offset(p.x - ux * wakeLen, p.y - uy * wakeLen), p, strokeWidth = orbR * 1.25f, cap = StrokeCap.Round)
            drawLine(innerCol.copy(alpha = 0.85f), Offset(p.x - ux * wakeLen * 0.55f, p.y - uy * wakeLen * 0.55f), p, strokeWidth = orbR * 0.62f, cap = StrokeCap.Round)
            drawCircle(primaryCol.copy(alpha = 0.38f), radius = orbR * 1.50f, center = p)
            drawOutlinedCircle(p, orbR, primaryCol, RenderTokens.InkOutline, 1.5f)
            drawCircle(innerCol, radius = orbR * 0.62f, center = p)
            drawCircle(Color(0xFFFFFBEB), radius = orbR * 0.30f, center = p)
        }

        TowerType.FROST -> {
            val iceLen = unit * (0.022f + tier * 0.002f)
            val iceW = unit * 0.009f
            val shard = Path().apply {
                moveTo(p.x + ux * iceLen, p.y + uy * iceLen)
                lineTo(p.x + nx * iceW, p.y + ny * iceW)
                lineTo(p.x - ux * iceLen * 0.7f, p.y - uy * iceLen * 0.7f)
                lineTo(p.x - nx * iceW, p.y - ny * iceW)
                close()
            }
            drawFilledOutlinedPath(shard, FrostCyan, RenderTokens.InkOutline, 1.5f)
            drawCircle(Color.White.copy(alpha = 0.85f), radius = iceW * 0.45f, center = p)
        }
    }
}

/**
 * Storybook comic-crisp combat visual effects & clamped floating text badges.
 */
internal fun DrawScope.drawVisualEffect25D(effect: VisualEffect, isPlayer: Boolean, textPaint: Paint) {
    val p = toPx(effect.position)
    val t = effect.normalizedProgress
    val alpha = (1f - t).coerceIn(0f, 1f)
    val unit = min(size.width, size.height)

    when (effect.kind) {
        EffectKind.ARROW_HIT -> {
            val radius = unit * effect.radius * (0.65f + t * 0.95f)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.78f), radius = radius, center = p, style = Stroke(width = 2.4f))
            val inner = radius * 0.45f
            val outer = radius * 1.25f
            for (i in 0 until 4) {
                val angle = (PI / 4.0 + i * PI / 2.0).toFloat()
                drawLine(
                    color = Color.White.copy(alpha = alpha * 0.88f),
                    start = Offset(p.x + cos(angle) * inner, p.y + sin(angle) * inner),
                    end = Offset(p.x + cos(angle) * outer, p.y + sin(angle) * outer),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }

        EffectKind.POISON_SPLASH -> {
            val radius = unit * effect.radius * (0.55f + t * 1.1f)
            drawCircle(Color(0xFF22C55E).copy(alpha = alpha * 0.28f), radius = radius, center = p)
            drawCircle(Color(0xFF4ADE80).copy(alpha = alpha * 0.90f), radius = radius, center = p, style = Stroke(width = 2.4f))
            for (k in 0 until 5) {
                val a = (k * 2.0 * PI / 5.0 + t * 0.8).toFloat()
                val bx = p.x + cos(a) * radius * 0.85f
                val by = p.y + sin(a) * radius * 0.65f - t * unit * 0.025f
                drawCircle(Color(0xFF86EFAC).copy(alpha = alpha * 0.85f), radius = (unit * 0.011f).coerceAtLeast(2f), center = Offset(bx, by))
            }
        }

        EffectKind.VOID_BEAM -> {
            val end = effect.secondaryPosition?.let { toPx(it) } ?: return
            drawLine(Color(0xFFE11D48).copy(alpha = alpha * 0.55f), p, end, strokeWidth = 11f * (1f - t * 0.45f), cap = StrokeCap.Round)
            drawLine(Color(0xFFF43F5E).copy(alpha = alpha * 0.90f), p, end, strokeWidth = 5.2f * (1f - t * 0.35f), cap = StrokeCap.Round)
            drawLine(Color(0xFF1F0716).copy(alpha = alpha), p, end, strokeWidth = 2.2f, cap = StrokeCap.Round)
            val burstR = unit * 0.055f * (0.6f + t * 0.85f)
            drawCircle(Color(0xFFE11D48).copy(alpha = alpha * 0.45f), radius = burstR, center = end)
            drawCircle(Color(0xFFFDA4AF).copy(alpha = alpha * 0.92f), radius = burstR * 0.65f, center = end, style = Stroke(width = 2.4f))
        }

        EffectKind.SOLAR_BEAM -> {
            val end = effect.secondaryPosition?.let { toPx(it) } ?: return
            drawLine(SovereignGold.copy(alpha = alpha * 0.50f), p, end, strokeWidth = 12f * (1f - t * 0.45f), cap = StrokeCap.Round)
            drawLine(SovereignGoldBright.copy(alpha = alpha * 0.92f), p, end, strokeWidth = 5.6f * (1f - t * 0.35f), cap = StrokeCap.Round)
            drawLine(Color(0xFFFFFBEB).copy(alpha = alpha), p, end, strokeWidth = 2.6f, cap = StrokeCap.Round)
            val burstR = unit * 0.060f * (0.6f + t * 0.85f)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.42f), radius = burstR, center = end)
        }

        EffectKind.SEISMIC_SLAM -> {
            val expand = 0.25f + 0.75f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            drawOval(Color(0xFF78350F).copy(alpha = alpha * 0.28f), Offset(p.x - rx, p.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFF59E0B).copy(alpha = alpha * 0.92f), Offset(p.x - rx, p.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 3.8f))
            drawOval(SovereignGoldBright.copy(alpha = alpha * 0.85f), Offset(p.x - rx * 0.62f, p.y - ry * 0.62f), Size(rx * 1.24f, ry * 1.24f), style = Stroke(width = 2.4f))
        }

        EffectKind.INFERNO_DEATH_BURST -> {
            val expand = 0.28f + 0.72f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            drawOval(PyreFlame.copy(alpha = alpha * 0.36f), Offset(p.x - rx, p.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(PyreEmberGlow.copy(alpha = alpha * 0.94f), Offset(p.x - rx, p.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 3.2f))
            drawCircle(Color(0xFFFFFBEB).copy(alpha = (1f - t * 1.8f).coerceIn(0f, 1f)), radius = min(rx, ry) * 0.42f, center = p)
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
            drawPath(boltPath, color = ArcaneViolet.copy(alpha = alpha * 0.95f), style = Stroke(width = 5.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(boltPath, color = Color(0xFFF3E8FF).copy(alpha = alpha), style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(ArcaneViolet.copy(alpha = alpha * 0.55f), radius = unit * 0.038f * (1f - t * 0.4f), center = end)
        }

        EffectKind.FROST_NOVA -> {
            val expand = 0.28f + 0.72f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            drawOval(FrostCyan.copy(alpha = alpha * 0.20f), topLeft, ovalSize)
            drawOval(Color(0xFFBAE6FD).copy(alpha = alpha * 0.90f), topLeft, ovalSize, style = Stroke(width = 3.0f))
            for (k in 0 until 6) {
                val angle = (k * PI / 3.0).toFloat()
                drawLine(
                    color = Color(0xFFE0F2FE).copy(alpha = alpha * 0.68f),
                    start = Offset(p.x + cos(angle) * rx * 0.35f, p.y + sin(angle) * ry * 0.35f),
                    end = Offset(p.x + cos(angle) * rx * 0.92f, p.y + sin(angle) * ry * 0.92f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }

        EffectKind.BOMBARD_BLAST -> {
            val expand = 0.32f + 0.68f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            // Scorch crater decal beneath blast
            drawOval(Color(0xFF1C1917).copy(alpha = alpha * 0.34f), Offset(p.x - rx * 0.72f, p.y - ry * 0.52f), Size(rx * 1.44f, ry * 1.04f))
            // Expanding comic smoke puffs around rim
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + t * 0.4).toFloat()
                val puffPos = Offset(p.x + cos(a) * rx * 0.64f, p.y + sin(a) * ry * 0.64f - t * unit * 0.03f)
                val puffR = (unit * 0.036f * (0.75f + t * 0.45f)).coerceAtLeast(3f)
                drawCircle(Color(0xFF475569).copy(alpha = alpha * 0.55f), puffR, puffPos)
                drawCircle(BombardEmber.copy(alpha = alpha * 0.62f), puffR * 0.62f, puffPos)
            }
            drawOval(BombardEmber.copy(alpha = alpha * 0.85f), topLeft, ovalSize, style = Stroke(width = 3.0f))
            drawOval(SovereignGoldBright.copy(alpha = alpha * 0.92f), Offset(p.x - rx * 0.60f, p.y - ry * 0.60f), Size(rx * 1.20f, ry * 1.20f), style = Stroke(width = 2.6f))
            val coreAlpha = (1f - t * 2.1f).coerceIn(0f, 1f)
            if (coreAlpha > 0.01f) {
                drawOval(Color(0xFFFFFBEB).copy(alpha = coreAlpha * 0.82f), Offset(p.x - rx * 0.34f, p.y - ry * 0.34f), Size(rx * 0.68f, ry * 0.68f))
            }
        }

        EffectKind.TOWER_UPGRADE -> {
            val burstR = unit * (0.065f + t * 0.145f)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.28f), burstR, p)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.92f), burstR, p, style = Stroke(width = 3.2f))
            drawCircle(Color.White.copy(alpha = alpha * 0.75f), burstR * 0.68f, p, style = Stroke(width = 2.0f))
            for (k in 0 until 8) {
                val angle = (k * PI / 4.0 + t * 0.35).toFloat()
                drawLine(
                    Color(0xFFFEF08A).copy(alpha = alpha * 0.85f),
                    Offset(p.x + cos(angle) * burstR * 0.45f, p.y + sin(angle) * burstR * 0.45f),
                    Offset(p.x + cos(angle) * burstR * 1.18f, p.y + sin(angle) * burstR * 1.18f),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }
            effect.label?.let { label ->
                drawClampedFloatingText25D(label, p.x, p.y - unit * (0.10f + t * 0.12f), SovereignGoldBright, alpha, (unit * 0.064f).coerceIn(22f, 36f), unit, textPaint)
            }
        }

        EffectKind.HEAL_PULSE -> {
            val rx = size.width * effect.radius * (0.45f + t * 0.65f)
            val ry = size.height * effect.radius * (0.45f + t * 0.65f)
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            drawOval(EmeraldEco.copy(alpha = alpha * 0.22f), topLeft, ovalSize)
            drawOval(EmeraldEco.copy(alpha = alpha * 0.85f), topLeft, ovalSize, style = Stroke(width = 2.6f))
            drawOval(
                SovereignGoldBright.copy(alpha = alpha * 0.72f),
                Offset(p.x - rx * 0.68f, p.y - ry * 0.68f),
                Size(rx * 1.36f, ry * 1.36f),
                style = Stroke(width = 1.8f)
            )
            // Rising radiant '+' healing crosses
            val crossArm = (unit * 0.014f).coerceAtLeast(3.5f)
            for (k in 0 until 4) {
                val angle = (k * PI / 2.0 + PI / 4.0).toFloat()
                val cx = p.x + cos(angle) * rx * 0.55f
                val cy = p.y + sin(angle) * ry * 0.55f - t * unit * 0.06f
                drawLine(Color(0xFFECFDF5).copy(alpha = alpha), Offset(cx - crossArm, cy), Offset(cx + crossArm, cy), strokeWidth = 2.4f, cap = StrokeCap.Round)
                drawLine(Color(0xFFECFDF5).copy(alpha = alpha), Offset(cx, cy - crossArm), Offset(cx, cy + crossArm), strokeWidth = 2.4f, cap = StrokeCap.Round)
            }
        }

        EffectKind.PYRE_FLARE -> {
            val expand = 0.30f + 0.70f * t
            val rx = effect.radius * size.width * expand
            val ry = effect.radius * size.height * expand
            val topLeft = Offset(p.x - rx, p.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            drawOval(PyreFlame.copy(alpha = alpha * 0.32f), topLeft, ovalSize)
            drawOval(PyreEmberGlow.copy(alpha = alpha * 0.90f), topLeft, ovalSize, style = Stroke(width = 2.8f))
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + t * 0.85).toFloat()
                val sx = p.x + cos(a) * rx * 0.78f
                val sy = p.y + sin(a) * ry * 0.78f - t * unit * 0.045f
                drawCircle(PyreEmberGlow.copy(alpha = alpha * 0.92f), (unit * 0.015f * (1f - t * 0.45f)).coerceAtLeast(1.8f), Offset(sx, sy))
            }
        }

        EffectKind.OVERCHARGE_PULSE -> {
            val pulseR = unit * (0.12f + t * 0.75f)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.20f), pulseR, p)
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.92f), pulseR, p, style = Stroke(width = 3.8f))
            drawCircle(FrostCyan.copy(alpha = alpha * 0.78f), pulseR * 0.76f, p, style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))))
            for (k in 0 until 8) {
                val a = (k * PI / 4.0 + t * 0.4).toFloat()
                drawLine(Color(0xFFFFFBEB).copy(alpha = alpha * 0.85f), Offset(p.x + cos(a) * pulseR * 0.55f, p.y + sin(a) * pulseR * 0.55f), Offset(p.x + cos(a) * pulseR * 1.08f, p.y + sin(a) * pulseR * 1.08f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            }
            drawClampedFloatingText25D(effect.label ?: "OVERCHARGE!", p.x, p.y - unit * (0.10f + t * 0.14f), SovereignGoldBright, alpha, (unit * 0.072f).coerceIn(24f, 40f), unit, textPaint)
        }

        EffectKind.WAR_CRY_BURST -> {
            val cryColor = if (isPlayer) CrimsonBanner else RoyalAzure
            val cryGlow = if (isPlayer) CrimsonGlow else RoyalAzureGlow
            val rippleR = unit * (0.10f + t * 0.55f)
            drawCircle(cryColor.copy(alpha = alpha * 0.22f), rippleR, p)
            drawCircle(cryGlow.copy(alpha = alpha * 0.92f), rippleR, p, style = Stroke(width = 3.6f))
            drawCircle(SovereignGoldBright.copy(alpha = alpha * 0.82f), rippleR * 0.66f, p, style = Stroke(width = 2.4f))
            drawClampedFloatingText25D(effect.label ?: "WAR CRY!", p.x, p.y - unit * (0.09f + t * 0.14f), cryGlow, alpha, (unit * 0.070f).coerceIn(24f, 38f), unit, textPaint)
        }

        EffectKind.DEATH_BURST -> {
            val spread = unit * (0.015f + t * 0.075f)
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + (effect.id % 5L) * 0.21).toFloat()
                val px = p.x + cos(a) * spread
                val py = p.y + sin(a) * spread - t * unit * 0.022f
                val dotR = (unit * 0.016f * (1f - t * 0.62f)).coerceAtLeast(1.5f)
                drawCircle((if (k % 2 == 0) ParchmentInk else SovereignGoldBright).copy(alpha = alpha * 0.88f), dotR, Offset(px, py))
            }
        }

        EffectKind.INCOME_PAYOUT -> {
            val rawLabel = effect.label ?: return
            val text = if (rawLabel.contains("Drop", ignoreCase = true)) rawLabel else "$rawLabel Drop"
            drawIncomePayoutBadge25D(text, p.x, p.y - (t * unit * 0.14f), alpha, unit, textPaint)
        }

        EffectKind.KILL_BOUNTY, EffectKind.GOLD_BOUNTY -> {
            drawBountyPop25D(p, effect.label, t, alpha, unit, textPaint)
        }

        EffectKind.SELL_REFUND -> {
            val label = effect.label ?: return
            drawCircle(ParchmentInk.copy(alpha = alpha * 0.45f), unit * (0.045f + t * 0.055f), p, style = Stroke(width = 2.2f))
            drawClampedFloatingText25D(label, p.x, p.y - (t * unit * 0.15f), ParchmentInk, alpha, (unit * 0.068f).coerceIn(22f, 36f), unit, textPaint)
        }

        EffectKind.ECO_GAIN -> {
            val label = effect.label ?: return
            drawCircle(EmeraldEco.copy(alpha = alpha * 0.4f), unit * (0.03f + t * 0.05f), p, style = Stroke(width = 2.2f))
            drawClampedFloatingText25D(label, p.x, p.y - (t * unit * 0.16f), EmeraldEco, alpha, (unit * 0.074f).coerceIn(26f, 40f), unit, textPaint)
        }

        EffectKind.CASTLE_BREACH -> {
            val shockRadius = unit * (0.055f + t * 0.135f)
            drawCircle(CrimsonBanner.copy(alpha = alpha * 0.25f), shockRadius, p)
            drawCircle(CrimsonGlow.copy(alpha = alpha * 0.85f), shockRadius, p, style = Stroke(width = 3.2f))
            effect.label?.let { label ->
                drawClampedFloatingText25D(label, p.x, p.y - (t * unit * 0.18f), CrimsonGlow, alpha, (unit * 0.082f).coerceIn(28f, 44f), unit, textPaint)
            }
        }
    }
}

private fun DrawScope.drawBountyPop25D(
    position: Offset,
    label: String?,
    t: Float,
    alpha: Float,
    unit: Float,
    textPaint: Paint
) {
    val coinY = position.y - (t * unit * 0.14f)
    val coinR = (unit * 0.022f).coerceIn(4.5f, 8.5f)
    val glintScale = 1f - t * 0.3f
    drawCircle(SovereignGold.copy(alpha = alpha * 0.95f), coinR * glintScale, Offset(position.x, coinY))
    drawCircle(SovereignGoldBright.copy(alpha = alpha), coinR * 0.58f * glintScale, Offset(position.x, coinY))
    if (label != null) {
        drawClampedFloatingText25D(label, position.x, coinY - coinR * 1.25f, SovereignGoldBright, alpha, (unit * 0.044f).coerceIn(16f, 26f), unit, textPaint)
    }
}

private fun DrawScope.drawIncomePayoutBadge25D(
    text: String,
    desiredCenterX: Float,
    desiredCenterY: Float,
    alpha: Float,
    unit: Float,
    textPaint: Paint
) {
    textPaint.textSize = (unit * 0.042f).coerceIn(15f, 24f)
    val fm = textPaint.fontMetrics
    val textW = textPaint.measureText(text)
    val textH = fm.descent - fm.ascent
    val padH = max(8.dp.toPx(), unit * 0.022f)
    val padV = max(3.dp.toPx(), unit * 0.011f)
    val coinR = (textH * 0.28f).coerceIn(4f, 7f)
    val coinGap = coinR * 2.2f
    val pillW = textW + padH * 2f + coinGap
    val pillH = textH + padV * 2f
    val halfW = pillW * 0.5f
    val halfH = pillH * 0.5f
    val edgeMargin = max(6.dp.toPx(), unit * 0.025f)

    val cx = if (size.width > (halfW + edgeMargin) * 2f) {
        desiredCenterX.coerceIn(halfW + edgeMargin, size.width - halfW - edgeMargin)
    } else size.width * 0.5f
    val cy = if (size.height > (halfH + edgeMargin) * 2f) {
        desiredCenterY.coerceIn(halfH + edgeMargin, size.height - halfH - edgeMargin)
    } else size.height * 0.5f

    val topLeft = Offset(cx - halfW, cy - halfH)
    val corner = CornerRadius(pillH * 0.5f, pillH * 0.5f)
    drawRoundRect(Color(0xE80A1F18).copy(alpha = alpha * 0.92f), topLeft, Size(pillW, pillH), corner)
    drawRoundRect(EmeraldEco.copy(alpha = alpha * 0.90f), topLeft, Size(pillW, pillH), corner, style = Stroke(width = 2.4f))

    val coinC = Offset(topLeft.x + padH + coinR * 0.75f, cy)
    drawCircle(SovereignGold.copy(alpha = alpha), coinR, coinC)
    drawCircle(SovereignGoldBright.copy(alpha = alpha), coinR * 0.55f, coinC)

    val textCenterX = cx + coinGap * 0.45f
    val baselineY = cy - (fm.ascent + fm.descent) * 0.5f
    textPaint.color = Color(0xFF06120D).copy(alpha = alpha * 0.8f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, textCenterX + 1.5f, baselineY + 1.5f, textPaint)
    textPaint.color = SovereignGoldBright.copy(alpha = alpha).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, textCenterX, baselineY, textPaint)
}

internal fun DrawScope.drawClampedFloatingText25D(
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
    val clampedX = if (size.width > padX * 2f) desiredX.coerceIn(padX, size.width - padX) else size.width * 0.5f
    val minBaselineY = padY - fm.ascent
    val maxBaselineY = size.height - padY - fm.descent
    val clampedY = if (maxBaselineY >= minBaselineY) desiredBaselineY.coerceIn(minBaselineY, maxBaselineY) else size.height * 0.5f

    textPaint.color = Color(0xFF0A0D14).copy(alpha = alpha * 0.88f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, clampedX + 2f, clampedY + 2f, textPaint)
    textPaint.color = textColor.copy(alpha = alpha).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, clampedX, clampedY, textPaint)
}
