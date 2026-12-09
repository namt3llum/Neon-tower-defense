package com.example.ui.battle.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.model.TowerType
import com.example.game.model.Vec2
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.SovereignGold
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared storybook illustration tokens and crisp comic-ink drawing primitives
 * used across the Kingdom Rush–inspired 2.5D tabletop renderers.
 */
internal object RenderTokens {
    val InkOutline = Color(0xFF14101B)
    val SoftShadow = Color(0x520B0D14)
    val DeepShadow = Color(0x78090B12)
    val StandardWaveAmber = Color(0xFFF59E0B)
    val StandardWaveTrim = Color(0xFFD97706)
    val SunHighlight = Color(0xFFFFF8DC)
    val StoneLight = Color(0xFFDCD6C8)
    val StoneMid = Color(0xFFB3ABA0)
    val StoneDark = Color(0xFF6B6763)
    val RivalStoneLight = Color(0xFF7D748D)
    val RivalStoneMid = Color(0xFF564D66)
    val RivalStoneDark = Color(0xFF332C40)
    val WoodLight = Color(0xFFB97A45)
    val WoodMid = Color(0xFF8C562B)
    val WoodDark = Color(0xFF543016)
}

internal fun DrawScope.toPx(v: Vec2): Offset = Offset(v.x * size.width, v.y * size.height)

internal fun DrawScope.aspectCorrectAngle(normalizedAngle: Float): Float =
    atan2(sin(normalizedAngle) * size.height, cos(normalizedAngle) * size.width)

internal fun towerAccentColor(type: TowerType): Color = when (type) {
    TowerType.ARCHER -> SovereignGold
    TowerType.ARCANE -> ArcaneViolet
    TowerType.FROST -> FrostCyan
    TowerType.PYRE -> PyreFlame
    TowerType.BOMBARD -> BombardEmber
}

internal fun DrawScope.drawFilledOutlinedPath(
    path: Path,
    fillColor: Color,
    outlineColor: Color = RenderTokens.InkOutline,
    outlineWidth: Float = 2f
) {
    drawPath(path, color = fillColor)
    if (outlineWidth > 0.1f) {
        drawPath(
            path = path,
            color = outlineColor,
            style = Stroke(width = outlineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

internal fun DrawScope.drawOutlinedCircle(
    center: Offset,
    radius: Float,
    fillColor: Color,
    outlineColor: Color = RenderTokens.InkOutline,
    outlineWidth: Float = 2f
) {
    drawCircle(color = fillColor, radius = radius, center = center)
    if (outlineWidth > 0.1f) {
        drawCircle(
            color = outlineColor,
            radius = radius,
            center = center,
            style = Stroke(width = outlineWidth)
        )
    }
}

internal fun DrawScope.drawRegularPolygon(
    center: Offset,
    radius: Float,
    sides: Int,
    rotationRad: Float,
    color: Color,
    strokeWidth: Float = 0f
) {
    val path = Path().apply {
        for (i in 0 until sides) {
            val angle = rotationRad + (i * 2.0 * PI / sides).toFloat()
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

internal fun DrawScope.drawStarPolygon(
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
            val angle = rotationRad + (i * PI / points).toFloat()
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
