package com.example.ui.battle.render

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.game.model.BattleMap
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import kotlin.math.roundToInt

/**
 * Process-wide cached bank of realistic 2.5D raster sprites (towers Lv.1-4, distinct Automatic Wave
 * vs. Summoned Champion troops, Player/Rival castles, and exact-aligned battlefield maps).
 *
 * Decoding happens lazily once per process so 60 FPS Canvas frames allocate zero bitmaps.
 */
class ArenaSpriteBank private constructor(
    private val towers: Map<Pair<TowerType, Int>, ImageBitmap>,
    private val waveTroops: Map<TroopType, ImageBitmap>,
    private val summonTroops: Map<TroopType, ImageBitmap>,
    private val playerCastle: ImageBitmap?,
    private val rivalCastle: ImageBitmap?,
    private val mapBackdrops: Map<BattleMap, ImageBitmap>
) {
    fun towerSprite(type: TowerType, level: Int): ImageBitmap? =
        towers[type to level.coerceIn(1, TowerType.MAX_LEVEL)]

    fun troopSprite(type: TroopType, isNeutralWave: Boolean): ImageBitmap? =
        if (isNeutralWave) waveTroops[type] else summonTroops[type]

    fun castleSprite(isPlayer: Boolean): ImageBitmap? =
        if (isPlayer) playerCastle else rivalCastle

    fun mapBackdrop(map: BattleMap): ImageBitmap? =
        mapBackdrops[map]

    companion object {
        @Volatile
        private var cached: ArenaSpriteBank? = null

        fun getOrLoad(context: Context): ArenaSpriteBank {
            cached?.let { return it }
            return synchronized(this) {
                cached ?: loadFromResources(context.applicationContext ?: context).also {
                    cached = it
                }
            }
        }

        private fun loadFromResources(context: Context): ArenaSpriteBank {
            val res = context.resources
            val opts = BitmapFactory.Options().apply {
                inScaled = false
            }

            fun decode(@DrawableRes id: Int): ImageBitmap? =
                runCatching {
                    BitmapFactory.decodeResource(res, id, opts)?.asImageBitmap()
                }.getOrNull()

            val towerMap = buildMap<Pair<TowerType, Int>, ImageBitmap> {
                fun putTower(type: TowerType, lv: Int, @DrawableRes id: Int) {
                    decode(id)?.let { put(type to lv, it) }
                }
                putTower(TowerType.ARCHER, 1, R.drawable.sprite_tower_archer_lv1)
                putTower(TowerType.ARCHER, 2, R.drawable.sprite_tower_archer_lv2)
                putTower(TowerType.ARCHER, 3, R.drawable.sprite_tower_archer_lv3)
                putTower(TowerType.ARCHER, 4, R.drawable.sprite_tower_archer_lv4)

                putTower(TowerType.ARCANE, 1, R.drawable.sprite_tower_arcane_lv1)
                putTower(TowerType.ARCANE, 2, R.drawable.sprite_tower_arcane_lv2)
                putTower(TowerType.ARCANE, 3, R.drawable.sprite_tower_arcane_lv3)
                putTower(TowerType.ARCANE, 4, R.drawable.sprite_tower_arcane_lv4)

                putTower(TowerType.FROST, 1, R.drawable.sprite_tower_frost_lv1)
                putTower(TowerType.FROST, 2, R.drawable.sprite_tower_frost_lv2)
                putTower(TowerType.FROST, 3, R.drawable.sprite_tower_frost_lv3)
                putTower(TowerType.FROST, 4, R.drawable.sprite_tower_frost_lv4)

                putTower(TowerType.BOMBARD, 1, R.drawable.sprite_tower_bombard_lv1)
                putTower(TowerType.BOMBARD, 2, R.drawable.sprite_tower_bombard_lv2)
                putTower(TowerType.BOMBARD, 3, R.drawable.sprite_tower_bombard_lv3)
                putTower(TowerType.BOMBARD, 4, R.drawable.sprite_tower_bombard_lv4)

                putTower(TowerType.PYRE, 1, R.drawable.sprite_tower_pyre_lv1)
                putTower(TowerType.PYRE, 2, R.drawable.sprite_tower_pyre_lv2)
                putTower(TowerType.PYRE, 3, R.drawable.sprite_tower_pyre_lv3)
                putTower(TowerType.PYRE, 4, R.drawable.sprite_tower_pyre_lv4)
            }

            val waveMap = buildMap<TroopType, ImageBitmap> {
                decode(R.drawable.sprite_troop_wave_goblin)?.let { put(TroopType.GOBLIN_RAIDER, it) }
                decode(R.drawable.sprite_troop_wave_footman)?.let { put(TroopType.IRON_FOOTMAN, it) }
                decode(R.drawable.sprite_troop_wave_wolf_rider)?.let { put(TroopType.WOLF_RIDER, it) }
                decode(R.drawable.sprite_troop_wave_war_cleric)?.let { put(TroopType.WAR_CLERIC, it) }
                decode(R.drawable.sprite_troop_wave_rune_golem)?.let { put(TroopType.RUNE_GOLEM, it) }
                decode(R.drawable.sprite_troop_wave_siege_ram)?.let { put(TroopType.SIEGE_RAM, it) }
                decode(R.drawable.sprite_troop_wave_iron_behemoth)?.let { put(TroopType.IRON_BEHEMOTH, it) }
            }

            val summonMap = buildMap<TroopType, ImageBitmap> {
                decode(R.drawable.sprite_troop_summon_goblin)?.let { put(TroopType.GOBLIN_RAIDER, it) }
                decode(R.drawable.sprite_troop_summon_footman)?.let { put(TroopType.IRON_FOOTMAN, it) }
                decode(R.drawable.sprite_troop_summon_wolf_rider)?.let { put(TroopType.WOLF_RIDER, it) }
                decode(R.drawable.sprite_troop_summon_war_cleric)?.let { put(TroopType.WAR_CLERIC, it) }
                decode(R.drawable.sprite_troop_summon_rune_golem)?.let { put(TroopType.RUNE_GOLEM, it) }
                decode(R.drawable.sprite_troop_summon_siege_ram)?.let { put(TroopType.SIEGE_RAM, it) }
                decode(R.drawable.sprite_troop_summon_iron_behemoth)?.let { put(TroopType.IRON_BEHEMOTH, it) }
            }

            val maps = buildMap<BattleMap, ImageBitmap> {
                decode(R.drawable.bg_map_kingsroad)?.let { put(BattleMap.KINGSROAD_CROSSING, it) }
                decode(R.drawable.bg_map_switchback)?.let { put(BattleMap.TWIN_SWITCHBACK, it) }
                decode(R.drawable.bg_map_citadel)?.let { put(BattleMap.CITADEL_GAUNTLET, it) }
            }

            return ArenaSpriteBank(
                towers = towerMap,
                waveTroops = waveMap,
                summonTroops = summonMap,
                playerCastle = decode(R.drawable.sprite_castle_player),
                rivalCastle = decode(R.drawable.sprite_castle_rival),
                mapBackdrops = maps
            )
        }
    }
}

@Composable
fun rememberArenaSpriteBank(): ArenaSpriteBank? {
    val context = LocalContext.current
    return remember(context) {
        runCatching { ArenaSpriteBank.getOrLoad(context) }.getOrNull()
    }
}

/**
 * Draws a transparent sprite anchored by its bottom-center [footAnchor], preserving aspect ratio
 * within [targetHeight] (or clamped by [maxWidth]), with optional horizontal flip, subtle tilt,
 * alpha, and [colorFilter].
 */
internal fun DrawScope.drawBottomAnchoredSprite(
    image: ImageBitmap,
    footAnchor: Offset,
    targetHeight: Float,
    maxWidth: Float = targetHeight * 1.45f,
    flipHorizontal: Boolean = false,
    tiltDegrees: Float = 0f,
    alpha: Float = 1f,
    colorFilter: ColorFilter? = null
) {
    if (image.width <= 0 || image.height <= 0 || targetHeight <= 1f) return
    val aspect = image.width.toFloat() / image.height.toFloat()
    var drawH = targetHeight
    var drawW = drawH * aspect
    if (drawW > maxWidth) {
        drawW = maxWidth
        drawH = drawW / aspect
    }
    val wInt = drawW.roundToInt().coerceAtLeast(1)
    val hInt = drawH.roundToInt().coerceAtLeast(1)
    val left = (footAnchor.x - drawW * 0.5f).roundToInt()
    val top = (footAnchor.y - drawH).roundToInt()

    if (!flipHorizontal && tiltDegrees == 0f) {
        drawImage(
            image = image,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(wInt, hInt),
            alpha = alpha,
            colorFilter = colorFilter,
            filterQuality = FilterQuality.Medium
        )
    } else {
        withTransform({
            if (tiltDegrees != 0f) {
                rotate(degrees = tiltDegrees, pivot = footAnchor)
            }
            if (flipHorizontal) {
                scale(scaleX = -1f, scaleY = 1f, pivot = footAnchor)
            }
        }) {
            drawImage(
                image = image,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(wInt, hInt),
                alpha = alpha,
                colorFilter = colorFilter,
                filterQuality = FilterQuality.Medium
            )
        }
    }
}
