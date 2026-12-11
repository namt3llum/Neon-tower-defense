package com.example

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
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
import com.example.ui.battle.render.drawTowerMiniature25D
import com.example.ui.battle.render.drawTroopModel25D
import com.example.ui.battle.renderBattleArenaFrame
import com.example.ui.theme.PlayerMeadowDeep
import com.example.ui.theme.PlayerMeadowLight
import com.example.ui.theme.PlayerMeadowMid
import com.example.ui.theme.PlayerRoadEdge
import com.example.ui.theme.PlayerRoadFill
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VisualRenderTest {

    private fun loadSprites(): ArenaSpriteBank =
        ArenaSpriteBank.getOrLoad(ApplicationProvider.getApplicationContext())

    private fun renderBitmap(
        width: Int,
        height: Int,
        density: Float = 2.5f,
        fileName: String? = null,
        block: DrawScope.() -> Unit
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val composeCanvas = Canvas(android.graphics.Canvas(bitmap))
        val drawScope = CanvasDrawScope()
        drawScope.draw(
            density = Density(density = density, fontScale = 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = composeCanvas,
            size = Size(width.toFloat(), height.toFloat()),
            block = block
        )

        val dumpDir = System.getProperty("dumpVisualSnapshots")
            ?: System.getenv("DUMP_VISUAL_SNAPSHOTS")
        if (!dumpDir.isNullOrBlank() && fileName != null) {
            val outDir = File(dumpDir)
            outDir.mkdirs()
            FileOutputStream(File(outDir, fileName)).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        }
        return bitmap
    }

    private fun assertRichBitmap(bitmap: Bitmap, label: String) {
        val uniqueColors = HashSet<Int>()
        val stepX = (bitmap.width / 40).coerceAtLeast(1)
        val stepY = (bitmap.height / 40).coerceAtLeast(1)
        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                uniqueColors.add(bitmap.getPixel(x, y))
            }
        }
        assertTrue(
            "$label should render rich varied graphics (found ${uniqueColors.size} sampled colors)",
            uniqueColors.size >= 40
        )
    }

    @Test
    fun `all 86 realistic sprites walk cycles and map backdrops decode cleanly`() {
        val sprites = loadSprites()
        for (type in TowerType.entries) {
            for (lv in 1..TowerType.MAX_LEVEL) {
                assertNotNull("Missing tower sprite for $type Lv.$lv", sprites.towerSprite(type, lv))
            }
            assertNotNull(
                "Missing Lv.4 Branch B sprite for $type",
                sprites.towerSprite(type, TowerType.MAX_LEVEL, com.example.game.model.TowerBranch.B)
            )
        }
        for (type in TroopType.entries) {
            assertNotNull("Missing wave troop sprite for $type", sprites.troopSprite(type, isNeutralWave = true))
            assertNotNull("Missing summoned troop sprite for $type", sprites.troopSprite(type, isNeutralWave = false))
            assertTrue(
                "Expected 3 walk frames for wave $type",
                sprites.walkFrameCount(type, isNeutralWave = true) == 3
            )
            assertTrue(
                "Expected 3 walk frames for summoned $type",
                sprites.walkFrameCount(type, isNeutralWave = false) == 3
            )
        }
        assertNotNull("Missing player castle sprite", sprites.castleSprite(isPlayer = true))
        assertNotNull("Missing rival castle sprite", sprites.castleSprite(isPlayer = false))
        for (map in BattleMap.entries) {
            assertNotNull("Missing map backdrop for $map", sprites.mapBackdrop(map))
        }
    }

    @Test
    fun `render all 5 towers across 4 tiers sprite sheet`() {
        val sprites = loadSprites()
        val labelPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 24f
            color = Color(0xFFFDF3D6).toArgb()
        }
        val bitmap = renderBitmap(width = 1200, height = 1080, fileName = "sheet_towers.png") {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A251B), Color(0xFF223324), Color(0xFF172219))
                )
            )
            val types = TowerType.entries
            val rows = types.size
            val cols = 4
            val marginX = 36f
            val marginY = 36f
            val cellW = (size.width - marginX * 2f) / cols
            val cellH = (size.height - marginY * 2f) / rows

            types.forEachIndexed { row, type ->
                for (level in 1..4) {
                    val col = level - 1
                    val left = marginX + col * cellW + 10f
                    val top = marginY + row * cellH + 10f
                    val w = cellW - 20f
                    val h = cellH - 20f

                    // Sunlit grass diorama tile
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(PlayerMeadowLight, PlayerMeadowMid, PlayerMeadowDeep),
                            center = Offset(left + w * 0.5f, top + h * 0.58f),
                            radius = w * 0.68f
                        ),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(18f, 18f)
                    )
                    drawRoundRect(
                        color = Color(0xAA0C130E),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 2.5f)
                    )

                    val cx = left + w * 0.5f
                    val cy = top + h * 0.66f
                    val radius = (minOf(w, h) * 0.30f)

                    drawTowerMiniature25D(
                        baseCenter = Offset(cx, cy),
                        radius = radius,
                        type = type,
                        level = level,
                        isPlayer = true,
                        pixelAimAngle = -0.35f,
                        firePulse = if (level == 4) 0.55f else 0f,
                        upgradeFlash = 0f,
                        pulsePhase = 0.55f,
                        orbitPhase = 0.3f,
                        alpha = 1f,
                        drawTierPips = true,
                        pipUnit = 420f,
                        sprites = sprites
                    )

                    val caption = "${type.title} Lv.$level"
                    labelPaint.color = Color(0xFF0A0D14).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(caption, cx + 1.5f, top + 28f + 1.5f, labelPaint)
                    labelPaint.color = Color(0xFFFDF3D6).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(caption, cx, top + 28f, labelPaint)
                }
            }
        }
        assertRichBitmap(bitmap, "sheet_towers")
    }

    @Test
    fun `render all 5 troops and status variants sprite sheet`() {
        val sprites = loadSprites()
        val labelPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
        }
        val bitmap = renderBitmap(width = 1400, height = 580, fileName = "sheet_troops.png") {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(PlayerMeadowMid, PlayerMeadowDeep)
                )
            )
            // Warm cobblestone road band across top and bottom rows
            val rowCenters = listOf(size.height * 0.32f, size.height * 0.78f)
            rowCenters.forEach { ry ->
                drawRect(
                    color = PlayerRoadEdge,
                    topLeft = Offset(0f, ry - 72f),
                    size = Size(size.width, 144f)
                )
                drawRect(
                    color = PlayerRoadFill,
                    topLeft = Offset(0f, ry - 60f),
                    size = Size(size.width, 120f)
                )
            }

            val types = TroopType.entries
            val colW = size.width / types.size
            types.forEachIndexed { idx, type ->
                val cx = colW * (idx + 0.5f)
                // Row 1: Automatic Wave Ashen Raiders
                val y1 = rowCenters[0] + 34f
                drawTroopModel25D(
                    footCenter = Offset(cx, y1),
                    radius = 44f,
                    type = type,
                    facingRight = true,
                    walkPhase = 0.7f,
                    factionColor = Color(0xFFF59E0B),
                    factionGlow = Color(0xFFFDE68A),
                    isNeutralWave = true,
                    isSlowed = false,
                    hitFlash = 0f,
                    sprites = sprites
                )
                val waveTag = "WAVE: ${type.shortName}"
                labelPaint.color = Color(0xFF0B0F1A).toArgb()
                drawContext.canvas.nativeCanvas.drawText(waveTag, cx + 1.5f, y1 - 118f + 1.5f, labelPaint)
                labelPaint.color = Color(0xFFFDF3D6).toArgb()
                drawContext.canvas.nativeCanvas.drawText(waveTag, cx, y1 - 118f, labelPaint)

                // Row 2: Player-Summoned War-Forged Champions
                val y2 = rowCenters[1] + 34f
                drawTroopModel25D(
                    footCenter = Offset(cx, y2),
                    radius = 44f,
                    type = type,
                    facingRight = true,
                    walkPhase = 1.6f,
                    factionColor = Color(0xFF3B82F6),
                    factionGlow = Color(0xFF60A5FA),
                    isNeutralWave = false,
                    isSlowed = false,
                    hitFlash = 0f,
                    sprites = sprites
                )
                val summonTag = "SUMMON: ${type.shortName}"
                labelPaint.color = Color(0xFF0B0F1A).toArgb()
                drawContext.canvas.nativeCanvas.drawText(summonTag, cx + 1.5f, y2 - 118f + 1.5f, labelPaint)
                labelPaint.color = Color(0xFF93C5FD).toArgb()
                drawContext.canvas.nativeCanvas.drawText(summonTag, cx, y2 - 118f, labelPaint)
            }
        }
        assertRichBitmap(bitmap, "sheet_troops")
    }

    @Test
    fun `render full combat battlefields across all 3 maps`() {
        val sprites = loadSprites()
        val mapsToRender = listOf(
            Triple(BattleMap.KINGSROAD_CROSSING, Side.PLAYER, "arena_kingsroad_player.png"),
            Triple(BattleMap.TWIN_SWITCHBACK, Side.PLAYER, "arena_switchback_player.png"),
            Triple(BattleMap.TWIN_SWITCHBACK, Side.RIVAL, "arena_switchback_rival.png"),
            Triple(BattleMap.CITADEL_GAUNTLET, Side.PLAYER, "arena_citadel_player.png")
        )

        mapsToRender.forEach { (map, side, fileName) ->
            val plots = ArenaMapLayout.buildPlots(map)
            val towers = buildMap {
                if (plots.isNotEmpty()) put(0, TowerEntity(0, TowerType.ARCHER, level = 4, aimAngleRadians = 0.4f, firePulse = 0.6f))
                if (plots.size > 1) put(1, TowerEntity(1, TowerType.ARCANE, level = 3, aimAngleRadians = -0.3f, firePulse = 0.4f))
                if (plots.size > 2) put(2, TowerEntity(2, TowerType.FROST, level = 4, aimAngleRadians = 0.2f))
                if (plots.size > 3) put(3, TowerEntity(3, TowerType.PYRE, level = 3, aimAngleRadians = 0.9f, firePulse = 0.5f))
                if (plots.size > 4) put(4, TowerEntity(4, TowerType.BOMBARD, level = 4, aimAngleRadians = -0.5f, firePulse = 0.7f))
                if (plots.size > 6) put(6, TowerEntity(6, TowerType.ARCHER, level = 2, aimAngleRadians = 0.1f))
                if (plots.size > 7) put(7, TowerEntity(7, TowerType.BOMBARD, level = 1, aimAngleRadians = 0.0f))
            }

            val troops = listOf(
                TroopEntity(1L, TroopType.GOBLIN_RAIDER, progress = 0.14f, hp = 55f, maxHp = 80f, walkPhase = 1.2f, isNeutralWave = true),
                TroopEntity(2L, TroopType.IRON_FOOTMAN, progress = 0.30f, hp = 140f, maxHp = 210f, walkPhase = 2.4f, isNeutralWave = false, burnDps = 12f, burnTimer = 2f),
                TroopEntity(3L, TroopType.WOLF_RIDER, progress = 0.46f, hp = 110f, maxHp = 150f, walkPhase = 0.6f, isNeutralWave = true, slowFactor = 0.55f, slowTimer = 2f),
                TroopEntity(4L, TroopType.IRON_BEHEMOTH, progress = 0.62f, hp = 1200f, maxHp = 1500f, walkPhase = 1.8f, isNeutralWave = false, isBoss = true),
                TroopEntity(5L, TroopType.SIEGE_RAM, progress = 0.78f, hp = 590f, maxHp = 740f, walkPhase = 3.1f, isNeutralWave = false)
            )

            val p0 = plots[0]
            val p1 = plots[1]
            val p3 = plots[3]
            val p4 = plots[4]
            val t1Pos = troops[0].position(map)
            val t2Pos = troops[1].position(map)
            val t3Pos = troops[2].position(map)
            val t4Pos = troops[3].position(map)

            fun lerpVec(a: Vec2, b: Vec2, f: Float) = Vec2(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)

            val projectiles = listOf(
                ProjectileEntity(
                    id = 10L, sourceTowerType = TowerType.ARCHER, sourceSlotIndex = 0, towerLevel = 4,
                    from = p0, current = lerpVec(p0, t1Pos, 0.55f), targetTroopId = 1L, lastKnownTargetPos = t1Pos,
                    damage = 28f, speed = 1f, splashRadius = 0f, slowFactor = 1f, slowDuration = 0f, chainCount = 0, armorPiercing = false
                ),
                ProjectileEntity(
                    id = 11L, sourceTowerType = TowerType.ARCANE, sourceSlotIndex = 1, towerLevel = 3,
                    from = p1, current = lerpVec(p1, t2Pos, 0.50f), targetTroopId = 2L, lastKnownTargetPos = t2Pos,
                    damage = 35f, speed = 1f, splashRadius = 0f, slowFactor = 1f, slowDuration = 0f, chainCount = 2, armorPiercing = true
                ),
                ProjectileEntity(
                    id = 12L, sourceTowerType = TowerType.PYRE, sourceSlotIndex = 3, towerLevel = 3,
                    from = p3, current = lerpVec(p3, t3Pos, 0.52f), targetTroopId = 3L, lastKnownTargetPos = t3Pos,
                    damage = 24f, speed = 1f, splashRadius = 0.08f, slowFactor = 1f, slowDuration = 0f, chainCount = 0, armorPiercing = false,
                    burnDps = 14f, burnDuration = 3f
                ),
                ProjectileEntity(
                    id = 13L, sourceTowerType = TowerType.BOMBARD, sourceSlotIndex = 4, towerLevel = 4,
                    from = p4, current = lerpVec(p4, t4Pos, 0.50f), targetTroopId = 4L, lastKnownTargetPos = t4Pos,
                    damage = 65f, speed = 1f, splashRadius = 0.11f, slowFactor = 1f, slowDuration = 0f, chainCount = 0, armorPiercing = false
                )
            )

            val effects = listOf(
                VisualEffect(100L, EffectKind.BOMBARD_BLAST, position = t4Pos, radius = 0.10f, age = 0.14f, duration = 0.45f),
                VisualEffect(101L, EffectKind.FROST_NOVA, position = t3Pos, radius = 0.085f, age = 0.18f, duration = 0.45f),
                VisualEffect(102L, EffectKind.ARCANE_CHAIN, position = t2Pos, secondaryPosition = t3Pos, age = 0.10f, duration = 0.35f),
                VisualEffect(103L, EffectKind.KILL_BOUNTY, position = t1Pos, label = "+14g", age = 0.18f, duration = 0.9f),
                VisualEffect(104L, EffectKind.INCOME_PAYOUT, position = Vec2(0.84f, 0.28f), label = "+38g", age = 0.25f, duration = 1.1f)
            )

            val kingdom = KingdomState(
                side = side,
                gold = 240,
                baseIncomePerTick = 12,
                summonedIncomeBonus = 26,
                castleHp = 30,
                maxCastleHp = 35,
                towers = towers,
                troops = troops,
                projectiles = projectiles,
                effects = effects,
                overchargeTimer = if (map == BattleMap.CITADEL_GAUNTLET) 4.0f else 0f
            )

            val bitmap = renderBitmap(width = 1080, height = 560, fileName = fileName) {
                renderBattleArenaFrame(
                    kingdom = kingdom,
                    map = map,
                    isInteractive = side == Side.PLAYER,
                    selectedPlotIndex = if (plots.size > 5) 5 else null,
                    previewTowerType = null,
                    isAnimating = true,
                    pulsePhase = 0.55f,
                    spinPhase = 0.32f,
                    sprites = sprites
                )
            }
            assertRichBitmap(bitmap, fileName)
        }
    }
}
