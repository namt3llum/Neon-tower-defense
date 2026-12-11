package com.example.ui.battle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioSettings
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.game.model.BattleState
import com.example.game.model.CommanderPower
import com.example.game.model.GameCatalog
import com.example.game.model.KingdomState
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import com.example.game.model.RoundWaveSpec
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.EmeraldEcoDark
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnGoldDark
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.PyreEmberGlow
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.RoyalAzureSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val BUILD_DOCK_TOWER_ORDER = listOf(
    TowerType.ARCHER,
    TowerType.FROST,
    TowerType.ARCANE,
    TowerType.PYRE,
    TowerType.BOMBARD
)

@Composable
fun BattleScreen(
    state: BattleState,
    onPlotTapped: (Int?) -> Unit,
    onPreviewTower: (TowerType?) -> Unit = {},
    onBuildTower: (TowerType) -> Unit,
    onUpgradeTower: (com.example.game.model.TowerBranch) -> Unit,
    onSellTower: () -> Unit,
    onCycleTargeting: () -> Unit,
    onSummonTroop: (TroopType) -> Unit,
    onActivatePower: (CommanderPower) -> Unit = {},
    onToggleSpeed: () -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onExitToWarRoom: () -> Unit,
    audioSettings: AudioSettings = AudioSettings(),
    onToggleMusic: () -> Unit = {},
    onToggleSfx: () -> Unit = {}
) {
    BackHandler {
        when {
            state.isFinished -> onExitToWarRoom()
            state.isPaused -> onSetPaused(false)
            state.selectedPlotIndex != null -> onPlotTapped(null)
            else -> onSetPaused(true)
        }
    }

    val haptics = LocalHapticFeedback.current
    var previousPlayerHp by remember { mutableIntStateOf(state.player.castleHp) }
    LaunchedEffect(state.player.castleHp) {
        if (state.player.castleHp < previousPlayerHp) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousPlayerHp = state.player.castleHp
    }
    val onBuildTowerWithHaptic: (TowerType) -> Unit = { tower ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onBuildTower(tower)
    }
    val onUpgradeTowerWithHaptic: (com.example.game.model.TowerBranch) -> Unit = { branch ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onUpgradeTower(branch)
    }
    val onSummonTroopWithHaptic: (TroopType) -> Unit = { troop ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSummonTroop(troop)
    }
    val onActivatePowerWithHaptic: (CommanderPower) -> Unit = { power ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onActivatePower(power)
    }

    val isAnimating = !state.isPaused && !state.isFinished
    val currentWaveSpec = if (state.isPrepPhase) null else GameCatalog.roundWaveSpec(state.currentRound)
    val isCurrentOvertime = currentWaveSpec?.isOvertime == true
    val isCurrentBoss = currentWaveSpec?.hasBoss == true
    val isAudioActive = audioSettings.musicEnabled || audioSettings.sfxEnabled
    val onToggleQuickMute: () -> Unit = {
        if (isAudioActive) {
            if (audioSettings.musicEnabled) onToggleMusic()
            if (audioSettings.sfxEnabled) onToggleSfx()
        } else {
            onToggleMusic()
            onToggleSfx()
        }
    }

    val playerBorderAccent = when {
        state.player.isOvercharged -> SovereignGoldBright
        state.player.isSummonsFrenzied -> PyreFlame
        else -> RoyalAzure
    }
    val rivalBorderAccent = when {
        state.rival.isOvercharged -> SovereignGoldBright
        state.rival.isSummonsFrenzied -> RoyalAzureGlow
        else -> CrimsonBanner
    }
    val rivalCornerPowerTag = when {
        state.rival.isOvercharged -> "⚡ OVERCHARGE"
        state.player.isSummonsFrenzied -> "WAR CRY"
        else -> null
    }
    val rivalCornerPowerColor = when {
        state.rival.isOvercharged -> SovereignGoldBright
        state.player.isSummonsFrenzied -> PyreFlame
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            val isLandscapeWide = maxWidth >= 600.dp && maxWidth > maxHeight

            if (isLandscapeWide) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact top tactical strip in landscape/tablet mode
                    CenterBattleStrip(
                        state = state,
                        isCurrentOvertime = isCurrentOvertime,
                        isAudioActive = isAudioActive,
                        onToggleQuickMute = onToggleQuickMute,
                        onToggleSpeed = onToggleSpeed,
                        onPause = { onSetPaused(true) }
                    )

                    // Side-by-side dual arenas: Player on left, Rival on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            PlayerHudBar(state = state, compact = true)
                            ArenaFrame(
                                kingdom = state.player,
                                map = state.map,
                                label = "YOUR BASTION",
                                borderAccent = playerBorderAccent,
                                summonAccent = CrimsonBanner,
                                shape = RoundedCornerShape(12.dp),
                                isInteractive = true,
                                isAnimating = isAnimating,
                                selectedPlotIndex = state.selectedPlotIndex,
                                previewTowerType = state.previewTowerType,
                                onPlotTapped = onPlotTapped,
                                canvasTestTag = "player_battle_canvas",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            RivalHudBar(state = state, compact = true, isAnimating = isAnimating)
                            ArenaFrame(
                                kingdom = state.rival,
                                map = state.map,
                                label = "RIVAL KEEP",
                                borderAccent = rivalBorderAccent,
                                summonAccent = RoyalAzureGlow,
                                shape = RoundedCornerShape(12.dp),
                                isInteractive = false,
                                isAnimating = isAnimating,
                                selectedPlotIndex = null,
                                previewTowerType = null,
                                onPlotTapped = {},
                                powerBadgeLabel = rivalCornerPowerTag,
                                powerBadgeColor = rivalCornerPowerColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    CommanderPowersStrip(
                        state = state,
                        isAnimating = isAnimating,
                        compact = true,
                        onActivatePower = onActivatePowerWithHaptic
                    )

                    BattleCommandDeck(
                        state = state,
                        onSummonTroop = onSummonTroopWithHaptic,
                        onPreviewTower = onPreviewTower,
                        onBuildTower = onBuildTowerWithHaptic,
                        onUpgradeTower = onUpgradeTowerWithHaptic,
                        onSellTower = onSellTower,
                        onCycleTargeting = onCycleTargeting,
                        onDismissSelection = { onPlotTapped(null) }
                    )
                }
            } else {
                // Portrait split-screen 1v1 layout
                Column(modifier = Modifier.fillMaxSize()) {
                    // 1. Rival Top Status Bar
                    RivalHudBar(state = state, compact = false, isAnimating = isAnimating)

                    // 2. Top Arena (Rival Crimson Kingdom — your summoned troops attack here!)
                    ArenaFrame(
                        kingdom = state.rival,
                        map = state.map,
                        label = "RIVAL KEEP",
                        borderAccent = rivalBorderAccent,
                        summonAccent = RoyalAzureGlow,
                        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                        isInteractive = false,
                        isAnimating = isAnimating,
                        selectedPlotIndex = null,
                        previewTowerType = null,
                        onPlotTapped = {},
                        powerBadgeLabel = rivalCornerPowerTag,
                        powerBadgeColor = rivalCornerPowerColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )

                    // 3. Center Battle Horizon Strip (Round/Wave Preview, Passive Drop Bar, Speed, Audio, Pause)
                    CenterBattleStrip(
                        state = state,
                        isCurrentOvertime = isCurrentOvertime,
                        isAudioActive = isAudioActive,
                        onToggleQuickMute = onToggleQuickMute,
                        onToggleSpeed = onToggleSpeed,
                        onPause = { onSetPaused(true) }
                    )

                    // 4. Bottom Arena (Player Royal Azure Kingdom — tap plots to build/upgrade!)
                    ArenaFrame(
                        kingdom = state.player,
                        map = state.map,
                        label = "YOUR BASTION",
                        borderAccent = playerBorderAccent,
                        summonAccent = CrimsonBanner,
                        shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                        isInteractive = true,
                        isAnimating = isAnimating,
                        selectedPlotIndex = state.selectedPlotIndex,
                        previewTowerType = state.previewTowerType,
                        onPlotTapped = onPlotTapped,
                        canvasTestTag = "player_battle_canvas",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )

                    // 5. Player Gold / Eco Breakdown / Castle HP Bar
                    PlayerHudBar(state = state, compact = false)

                    // 6. Active Commander Powers Bar (Overcharge & War Cry)
                    CommanderPowersStrip(
                        state = state,
                        isAnimating = isAnimating,
                        compact = false,
                        onActivatePower = onActivatePowerWithHaptic
                    )

                    // 7. Contextual Tactical Command Deck (Summon Rail / Tower Builder / Tower Inspector)
                    BattleCommandDeck(
                        state = state,
                        onSummonTroop = onSummonTroopWithHaptic,
                        onPreviewTower = onPreviewTower,
                        onBuildTower = onBuildTowerWithHaptic,
                        onUpgradeTower = onUpgradeTowerWithHaptic,
                        onSellTower = onSellTower,
                        onCycleTargeting = onCycleTargeting,
                        onDismissSelection = { onPlotTapped(null) }
                    )
                }
            }
        }

        // Unobtrusive Round Wave Banner Overlay (non-blocking)
        AnimatedVisibility(
            visible = state.waveAlertTimer > 0f && !state.isFinished && !state.isPrepPhase,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 52.dp)
        ) {
            RoundWaveBanner(
                roundNumber = state.currentRound,
                roundTitle = state.activeRoundTitle,
                isOvertime = isCurrentOvertime,
                hasBoss = isCurrentBoss
            )
        }

        // Pause Overlay
        if (state.isPaused && !state.isFinished) {
            PauseOverlayDialog(
                commanderName = state.difficulty.commanderName,
                mapTitle = state.map.title,
                audioSettings = audioSettings,
                onToggleMusic = onToggleMusic,
                onToggleSfx = onToggleSfx,
                onResume = { onSetPaused(false) },
                onRestart = onRestart,
                onSurrender = onExitToWarRoom
            )
        }

        // Victory / Defeat / Draw Summary Modal
        val summary = state.matchSummary
        if (summary != null) {
            MatchResultOverlay(
                summary = summary,
                onRematch = onRestart,
                onWarRoom = onExitToWarRoom
            )
        }
    }
}

@Composable
private fun ArenaFrame(
    kingdom: KingdomState,
    map: BattleMap,
    label: String,
    borderAccent: Color,
    summonAccent: Color,
    shape: RoundedCornerShape,
    isInteractive: Boolean,
    isAnimating: Boolean,
    selectedPlotIndex: Int?,
    previewTowerType: TowerType?,
    onPlotTapped: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    canvasTestTag: String? = null,
    powerBadgeLabel: String? = null,
    powerBadgeColor: Color? = null
) {
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.5.dp, borderAccent.copy(alpha = 0.65f), shape)
    ) {
        BattleArenaCanvas(
            kingdom = kingdom,
            isInteractive = isInteractive,
            selectedPlotIndex = selectedPlotIndex,
            previewTowerType = previewTowerType,
            onPlotTapped = onPlotTapped,
            modifier = if (canvasTestTag != null) Modifier.testTag(canvasTestTag) else Modifier,
            isAnimating = isAnimating,
            map = map
        )
        // Positioned at BottomStart so it stays clear of spawn & castle gates across all 3 maps
        ArenaCornerOverlay(
            text = label,
            accent = borderAccent,
            waveCount = kingdom.activeStandardWaveCount,
            summonedCount = kingdom.activeSummonedCount,
            summonAccent = summonAccent,
            powerBadgeLabel = powerBadgeLabel,
            powerBadgeColor = powerBadgeColor,
            isAnimating = isAnimating,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
        )
    }
}

@Composable
private fun ArenaCornerOverlay(
    text: String,
    accent: Color,
    waveCount: Int,
    summonedCount: Int,
    summonAccent: Color,
    powerBadgeLabel: String? = null,
    powerBadgeColor: Color? = null,
    isAnimating: Boolean = true,
    modifier: Modifier = Modifier
) {
    val badgePulse = rememberPowerPulseAlpha(active = powerBadgeLabel != null && isAnimating)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(7.dp),
        color = ObsidianNight.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = ParchmentInk,
                maxLines = 1
            )
            Text(
                text = "Wave $waveCount",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = SovereignGoldBright,
                maxLines = 1
            )
            Text(
                text = "Summoned $summonedCount",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = summonAccent,
                maxLines = 1
            )
            if (powerBadgeLabel != null && powerBadgeColor != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = powerBadgeColor.copy(alpha = 0.22f * badgePulse),
                    border = BorderStroke(0.8.dp, powerBadgeColor.copy(alpha = 0.9f * badgePulse))
                ) {
                    Text(
                        text = powerBadgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = powerBadgeColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberPowerPulseAlpha(active: Boolean): Float {
    if (!active) return 1f
    val infiniteTransition = rememberInfiniteTransition(label = "power_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "power_pulse_alpha"
    )
    return pulse
}

@Composable
private fun RoundWaveBanner(
    roundNumber: Int,
    roundTitle: String,
    isOvertime: Boolean,
    hasBoss: Boolean = false
) {
    val accent = when {
        isOvertime -> CrimsonGlow
        hasBoss -> SovereignGoldBright
        else -> SovereignGoldBright
    }
    val prefix = if (isOvertime) "OVERTIME R$roundNumber" else "ROUND $roundNumber"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianNight.copy(alpha = 0.92f),
        border = BorderStroke(
            width = if (hasBoss) 2.dp else 1.5.dp,
            color = if (hasBoss && !isOvertime) SovereignGoldBright else accent.copy(alpha = 0.85f)
        ),
        modifier = Modifier.testTag("round_wave_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasBoss) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (isOvertime) CrimsonBanner else SovereignGold,
                        modifier = Modifier.testTag("round_banner_boss_tag")
                    ) {
                        Text(
                            text = "BOSS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (isOvertime) ParchmentInk else OnGoldDark,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "$prefix • ${roundTitle.uppercase()}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (hasBoss) {
                    "Boss Champion Leading Both Lanes • 2× Bounty"
                } else {
                    "Standard Wave Entering Both Lanes"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (hasBoss) SovereignGoldBright.copy(alpha = 0.9f) else MutedSilver
            )
        }
    }
}

@Composable
private fun RivalHudBar(
    state: BattleState,
    compact: Boolean,
    isAnimating: Boolean = true
) {
    val rivalOvercharged = state.rival.isOvercharged
    val rivalWarCryActive = state.player.isSummonsFrenzied
    val hasActiveRivalPower = rivalOvercharged || rivalWarCryActive
    val powerPulse = rememberPowerPulseAlpha(active = hasActiveRivalPower && isAnimating)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Image(
                painter = painterResource(id = state.difficulty.avatarRes),
                contentDescription = state.difficulty.commanderName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(if (compact) 26.dp else 32.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (hasActiveRivalPower) 2.dp else 1.5.dp,
                        color = when {
                            rivalOvercharged -> SovereignGoldBright.copy(alpha = powerPulse)
                            rivalWarCryActive -> PyreFlame.copy(alpha = powerPulse)
                            else -> CrimsonBanner
                        },
                        shape = CircleShape
                    )
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = state.difficulty.commanderName,
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasActiveRivalPower) {
                    Row(
                        modifier = Modifier.testTag("rival_active_power_badge"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (rivalOvercharged) {
                            RivalPowerChip(
                                icon = Icons.Filled.Bolt,
                                label = "OC ${"%.1f".format(Locale.US, state.rival.overchargeTimer)}s",
                                color = SovereignGoldBright,
                                pulseAlpha = powerPulse
                            )
                        }
                        if (rivalWarCryActive) {
                            RivalPowerChip(
                                icon = Icons.Filled.Campaign,
                                label = "CRY ${"%.1f".format(Locale.US, state.player.frenziedSummonsTimer)}s",
                                color = PyreFlame,
                                pulseAlpha = powerPulse
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${state.difficulty.tierLabel} • ${state.rival.towers.size}/${ArenaMapLayout.MAX_TOWER_PLOTS} Towers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.width(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudStatPill(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                value = "+${state.rival.incomePerTick}",
                tint = EmeraldEco,
                bg = EmeraldEcoDark.copy(alpha = 0.65f)
            )
            HudStatPill(
                icon = Icons.Filled.MonetizationOn,
                value = "${state.rival.gold}g",
                tint = SovereignGold,
                bg = SlateSurfaceHigh
            )
            HudStatPill(
                icon = Icons.Filled.Favorite,
                value = "${state.rival.castleHp}",
                tint = CrimsonBanner,
                bg = CrimsonSoft
            )
        }
    }
}

@Composable
private fun RivalPowerChip(
    icon: ImageVector,
    label: String,
    color: Color,
    pulseAlpha: Float
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = color.copy(alpha = 0.20f * pulseAlpha),
        border = BorderStroke(1.dp, color.copy(alpha = 0.85f * pulseAlpha))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CenterBattleStrip(
    state: BattleState,
    isCurrentOvertime: Boolean,
    isAudioActive: Boolean,
    onToggleQuickMute: () -> Unit,
    onToggleSpeed: () -> Unit,
    onPause: () -> Unit
) {
    val mins = (state.elapsedSeconds.toInt()) / 60
    val secs = (state.elapsedSeconds.toInt()) % 60
    val clockText = "%02d:%02d".format(Locale.US, mins, secs)
    val waveSecs = ceil(state.waveTimer).toInt().coerceAtLeast(0)
    val dropSecs = state.incomeTimer.coerceAtLeast(0f)
    val incomeFlashing = state.player.incomeFlash > 0.05f

    val roundChipLabel = when {
        state.isPrepPhase -> "PREP"
        isCurrentOvertime -> "OT R${state.currentRound}"
        else -> "R${state.currentRound}"
    }
    val roundChipColor = when {
        state.isPrepPhase -> MutedSilver
        isCurrentOvertime -> CrimsonGlow
        else -> SovereignGoldBright
    }

    val nextWaveSummary = remember(state.nextWaveSpec) {
        formatWaveComposition(state.nextWaveSpec)
    }

    val speedBg = when (state.speedMultiplier) {
        3 -> BombardEmber
        2 -> SovereignGold
        else -> SlateSurfaceHigh
    }
    val speedBorder = when (state.speedMultiplier) {
        3 -> PyreEmberGlow
        2 -> SovereignGoldBright
        else -> SlateBorder
    }
    val speedContentColor = when (state.speedMultiplier) {
        3, 2 -> OnGoldDark
        else -> ParchmentInk
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurface)
            .border(
                width = if (incomeFlashing) 1.5.dp else 1.dp,
                color = if (incomeFlashing) SovereignGoldBright.copy(alpha = 0.85f) else SlateBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Match clock & round status chip
            Column(modifier = Modifier.width(70.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = roundChipLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = roundChipColor,
                        maxLines = 1
                    )
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver,
                        maxLines = 1
                    )
                }
                Text(
                    text = "Wave in ${waveSecs}s",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = ParchmentInk.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }

            // Live Passive Income Payout Meter
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DROP ${"%.1f".format(Locale.US, dropSecs)}s / ${ArenaMapLayout.INCOME_TICK_SECONDS.toInt()}s",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (incomeFlashing) SovereignGoldBright else SovereignGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "+${state.player.incomePerTick}g",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (incomeFlashing) SovereignGoldBright else EmeraldEco,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (incomeFlashing) SovereignGold.copy(alpha = 0.25f) else ObsidianNight
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(state.incomeProgress)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (incomeFlashing) {
                                        listOf(SovereignGoldBright, EmeraldEco)
                                    } else {
                                        listOf(EmeraldEco, SovereignGoldBright)
                                    }
                                )
                            )
                    )
                }
            }

            // 1x / 2x / 3x Speed Toggle
            Surface(
                onClick = onToggleSpeed,
                modifier = Modifier
                    .size(width = 48.dp, height = 34.dp)
                    .testTag("speed_toggle_button"),
                shape = RoundedCornerShape(8.dp),
                color = speedBg,
                border = BorderStroke(1.dp, speedBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = stringResource(R.string.cd_toggle_speed),
                        tint = speedContentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "${state.speedMultiplier}x",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = speedContentColor
                    )
                }
            }

            // Quick Audio Mute Toggle
            Surface(
                onClick = onToggleQuickMute,
                modifier = Modifier
                    .size(width = 34.dp, height = 34.dp)
                    .testTag("battle_audio_toggle"),
                shape = RoundedCornerShape(8.dp),
                color = SlateSurfaceHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAudioActive) SovereignGold.copy(alpha = 0.50f) else SlateBorder
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isAudioActive) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = if (isAudioActive) "Mute audio" else "Unmute audio",
                        tint = if (isAudioActive) SovereignGoldBright else MutedSilver,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Pause Button
            Surface(
                onClick = onPause,
                modifier = Modifier
                    .size(width = 36.dp, height = 34.dp)
                    .testTag("pause_button"),
                shape = RoundedCornerShape(8.dp),
                color = SlateSurfaceHigh,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.cd_pause_battle),
                        tint = ParchmentInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Compact Next Standard Wave Preview Strip (highlighted on Boss rounds)
        val nextHasBoss = state.nextWaveSpec.hasBoss
        val nextPrefix = if (state.nextWaveSpec.isOvertime) {
            "NEXT OT R${state.nextWaveSpec.roundNumber}"
        } else {
            "NEXT R${state.nextWaveSpec.roundNumber}"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(
                    when {
                        nextHasBoss && state.nextWaveSpec.isOvertime -> CrimsonSoft.copy(alpha = 0.55f)
                        nextHasBoss -> SovereignGold.copy(alpha = 0.14f)
                        else -> ObsidianNight.copy(alpha = 0.6f)
                    }
                )
                .then(
                    if (nextHasBoss) {
                        Modifier.border(
                            width = 1.dp,
                            color = if (state.nextWaveSpec.isOvertime) {
                                CrimsonGlow.copy(alpha = 0.65f)
                            } else {
                                SovereignGoldBright.copy(alpha = 0.6f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (nextHasBoss) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (state.nextWaveSpec.isOvertime) CrimsonBanner else SovereignGold,
                        modifier = Modifier.testTag("next_wave_boss_tag")
                    ) {
                        Text(
                            text = "BOSS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (state.nextWaveSpec.isOvertime) ParchmentInk else OnGoldDark,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                        )
                    }
                }
                Text(
                    text = "$nextPrefix • ${state.nextWaveSpec.title}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = when {
                        state.nextWaveSpec.isOvertime -> CrimsonGlow
                        nextHasBoss -> SovereignGoldBright
                        else -> SovereignGold
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = nextWaveSummary,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = ParchmentInk.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 1v1 Castle HP Tug-of-War Momentum Bar (Player RoyalAzure vs Rival CrimsonBanner)
        val totalHp = (state.player.castleHp + state.rival.castleHp).coerceAtLeast(1)
        val playerShare = (state.player.castleHp.toFloat() / totalHp.toFloat()).coerceIn(0.02f, 0.98f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ObsidianNight),
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(playerShare)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(RoyalAzure, RoyalAzureGlow)))
            )
            Box(
                modifier = Modifier
                    .weight(1f - playerShare)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(CrimsonGlow, CrimsonBanner)))
            )
        }
    }
}

private fun formatWaveComposition(spec: RoundWaveSpec): String {
    val counts = LinkedHashMap<TroopType, Int>()
    for (troop in spec.troops) {
        counts[troop] = (counts[troop] ?: 0) + 1
    }
    return counts.entries.joinToString(" ") { (troop, count) ->
        val abbr = when (troop) {
            TroopType.GOBLIN_RAIDER -> "Gob"
            TroopType.IRON_FOOTMAN -> "Foot"
            TroopType.WOLF_RIDER -> "Wolf"
            TroopType.WAR_CLERIC -> "Cleric"
            TroopType.RUNE_GOLEM -> "Golem"
            TroopType.SIEGE_RAM -> "Ram"
            TroopType.IRON_BEHEMOTH -> "Titan"
        }
        "${count}×$abbr"
    }
}

@Composable
private fun PlayerHudBar(
    state: BattleState,
    compact: Boolean
) {
    val incomeFlashing = state.player.incomeFlash > 0.05f
    val dropIntervalSec = ArenaMapLayout.INCOME_TICK_SECONDS.toInt()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Player Castle HP
            HudStatPill(
                icon = Icons.Filled.Shield,
                value = "${state.player.castleHp}/${state.player.maxCastleHp}",
                tint = RoyalAzure,
                bg = RoyalAzureSoft
            )
            // Player Gold (pulses on passive drop)
            HudStatPill(
                icon = Icons.Filled.MonetizationOn,
                value = "${state.player.gold}g",
                tint = SovereignGoldBright,
                bg = if (incomeFlashing) SovereignGold.copy(alpha = 0.28f) else SlateSurfaceHigh,
                borderColor = if (incomeFlashing) SovereignGoldBright else SovereignGoldBright.copy(alpha = 0.45f)
            )
            // Player Passive Income per Drop
            HudStatPill(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                value = "+${state.player.incomePerTick}g/${dropIntervalSec}s",
                tint = EmeraldEco,
                bg = if (incomeFlashing) EmeraldEco.copy(alpha = 0.28f) else EmeraldEcoDark
            )
        }

        val rightStatus = when {
            state.selectedPlotIndex in state.player.towers -> "Inspecting"
            state.selectedPlotIndex != null -> "Pick tower"
            state.player.isAtMaxIncome -> "MAX ECO (${ArenaMapLayout.MAX_PASSIVE_INCOME}g)"
            state.player.summonedIncomeBonus > 0 ->
                "Base ${state.player.baseIncomePerTick} +${state.player.summonedIncomeBonus} Eco"
            else -> "Tap plot • Base ${state.player.baseIncomePerTick}"
        }
        Text(
            text = rightStatus,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = when {
                state.player.isAtMaxIncome && state.selectedPlotIndex == null -> SovereignGoldBright
                state.player.summonedIncomeBonus > 0 && state.selectedPlotIndex == null -> EmeraldEco
                else -> MutedSilver
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

@Composable
private fun HudStatPill(
    icon: ImageVector,
    value: String,
    tint: Color,
    bg: Color,
    borderColor: Color = tint.copy(alpha = 0.45f)
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = ParchmentInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CommanderPowersStrip(
    state: BattleState,
    isAnimating: Boolean,
    compact: Boolean,
    onActivatePower: (CommanderPower) -> Unit
) {
    val canCast = !state.isPaused && !state.isFinished
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = if (compact) 2.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CommanderPowerButton(
            power = CommanderPower.OVERCHARGE,
            icon = Icons.Filled.Bolt,
            accent = SovereignGoldBright,
            activeTimer = state.player.overchargeTimer,
            cooldownRemaining = state.player.powerCooldownRemaining(CommanderPower.OVERCHARGE),
            isReady = canCast && state.player.isPowerReady(CommanderPower.OVERCHARGE),
            isAnimating = isAnimating,
            compact = compact,
            onClick = { onActivatePower(CommanderPower.OVERCHARGE) },
            modifier = Modifier
                .weight(1f)
                .testTag("power_overcharge_button")
        )
        CommanderPowerButton(
            power = CommanderPower.WAR_CRY,
            icon = Icons.Filled.Campaign,
            accent = PyreFlame,
            activeTimer = state.rival.frenziedSummonsTimer,
            cooldownRemaining = state.player.powerCooldownRemaining(CommanderPower.WAR_CRY),
            isReady = canCast && state.player.isPowerReady(CommanderPower.WAR_CRY),
            isAnimating = isAnimating,
            compact = compact,
            onClick = { onActivatePower(CommanderPower.WAR_CRY) },
            modifier = Modifier
                .weight(1f)
                .testTag("power_war_cry_button")
        )
    }
}

@Composable
private fun CommanderPowerButton(
    power: CommanderPower,
    icon: ImageVector,
    accent: Color,
    activeTimer: Float,
    cooldownRemaining: Float,
    isReady: Boolean,
    isAnimating: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = activeTimer > 0f
    val pulseAlpha = rememberPowerPulseAlpha(active = (isActive || isReady) && isAnimating)
    val buttonHeight = if (compact) 30.dp else 34.dp
    val statusText = when {
        isActive -> "${"%.1f".format(Locale.US, activeTimer)}s"
        isReady -> "READY"
        else -> "${ceil(cooldownRemaining).toInt().coerceAtLeast(1)}s"
    }
    val barProgress = when {
        isActive -> (activeTimer / power.durationSeconds).coerceIn(0f, 1f)
        isReady -> 1f
        else -> (1f - cooldownRemaining / power.cooldownSeconds).coerceIn(0f, 1f)
    }

    Surface(
        onClick = { if (isReady) onClick() },
        enabled = isReady,
        modifier = modifier.height(buttonHeight),
        shape = RoundedCornerShape(9.dp),
        color = when {
            isActive -> accent.copy(alpha = 0.24f * pulseAlpha)
            isReady -> accent.copy(alpha = 0.14f)
            else -> SlateSurfaceHigh.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (isActive || isReady) 1.25.dp else 1.dp,
            color = when {
                isActive -> accent.copy(alpha = pulseAlpha)
                isReady -> accent.copy(alpha = 0.72f + 0.24f * pulseAlpha)
                else -> SlateBorder.copy(alpha = 0.6f)
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle bottom progress sliver (duration countdown when active, recovery fill on cooldown)
            if (!isReady) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barProgress)
                        .height(2.5.dp)
                        .align(Alignment.BottomStart)
                        .background(
                            if (isActive) accent else accent.copy(alpha = 0.35f)
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = power.title,
                    tint = when {
                        isActive || isReady -> accent
                        else -> MutedSilver.copy(alpha = 0.6f)
                    },
                    modifier = Modifier.size(if (compact) 14.dp else 15.dp)
                )
                Text(
                    text = power.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = when {
                        isActive || isReady -> ParchmentInk
                        else -> MutedSilver.copy(alpha = 0.75f)
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = when {
                        isActive -> accent
                        isReady -> accent.copy(alpha = 0.22f)
                        else -> ObsidianNight.copy(alpha = 0.72f)
                    },
                    border = if (isReady) BorderStroke(0.8.dp, accent.copy(alpha = 0.65f)) else null
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = when {
                            isActive -> OnGoldDark
                            isReady -> accent
                            else -> MutedSilver
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

private enum class DeckMode {
    SUMMON_TROOPS,
    BUILD_TOWER,
    INSPECT_TOWER
}

@Composable
private fun BattleCommandDeck(
    state: BattleState,
    onSummonTroop: (TroopType) -> Unit,
    onPreviewTower: (TowerType?) -> Unit,
    onBuildTower: (TowerType) -> Unit,
    onUpgradeTower: (com.example.game.model.TowerBranch) -> Unit,
    onSellTower: () -> Unit,
    onCycleTargeting: () -> Unit,
    onDismissSelection: () -> Unit
) {
    val selectedPlot = state.selectedPlotIndex
    val selectedTower = selectedPlot?.let { state.player.towers[it] }
    val mode = when {
        selectedTower != null -> DeckMode.INSPECT_TOWER
        selectedPlot != null -> DeckMode.BUILD_TOWER
        else -> DeckMode.SUMMON_TROOPS
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "command_deck_transition"
        ) { deckMode ->
            when (deckMode) {
                DeckMode.SUMMON_TROOPS -> SummonTroopsDock(
                    currentRound = state.currentRound,
                    playerGold = state.player.gold,
                    cooldowns = state.player.troopCooldowns,
                    onSummonTroop = onSummonTroop
                )

                DeckMode.BUILD_TOWER -> ConstructTowerDock(
                    playerGold = state.player.gold,
                    previewTowerType = state.previewTowerType,
                    onPreviewTower = onPreviewTower,
                    onBuildTower = onBuildTower,
                    onDismiss = onDismissSelection
                )

                DeckMode.INSPECT_TOWER -> {
                    val tower = selectedTower
                    if (tower != null) {
                        InspectTowerDock(
                            tower = tower,
                            playerGold = state.player.gold,
                            onUpgrade = onUpgradeTower,
                            onSell = onSellTower,
                            onCycleTargeting = onCycleTargeting,
                            onDismiss = onDismissSelection
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummonTroopsDock(
    currentRound: Int,
    playerGold: Int,
    cooldowns: Map<TroopType, Float>,
    onSummonTroop: (TroopType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.dock_summon_hint),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = SovereignGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to attack rival",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TroopType.entries.forEach { troop ->
                val isUnlocked = troop.isUnlocked(currentRound)
                val cd = cooldowns[troop] ?: 0f
                val onCooldown = isUnlocked && cd > 0f
                val lowGold = isUnlocked && !onCooldown && playerGold < troop.cost
                val canSummon = isUnlocked && !onCooldown && playerGold >= troop.cost

                val cardLabel = when (troop) {
                    TroopType.GOBLIN_RAIDER -> "Goblin"
                    TroopType.IRON_FOOTMAN -> "Footman"
                    TroopType.WOLF_RIDER -> "Wolf"
                    TroopType.WAR_CLERIC -> "Cleric"
                    TroopType.RUNE_GOLEM -> "Golem"
                    TroopType.SIEGE_RAM -> "Ram"
                    TroopType.IRON_BEHEMOTH -> "Titan"
                }

                val borderColor = when {
                    canSummon -> RoyalAzure.copy(alpha = 0.78f)
                    onCooldown -> SovereignGold.copy(alpha = 0.45f)
                    lowGold -> CrimsonBanner.copy(alpha = 0.45f)
                    else -> SlateBorder.copy(alpha = 0.35f)
                }

                Surface(
                    onClick = { if (canSummon) onSummonTroop(troop) },
                    enabled = canSummon,
                    modifier = Modifier
                        .width(64.dp)
                        .height(86.dp)
                        .testTag("summon_${troop.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        canSummon -> SlateSurfaceHigh
                        onCooldown -> SlateSurfaceHigh.copy(alpha = 0.65f)
                        else -> ObsidianNight.copy(alpha = 0.75f)
                    },
                    border = BorderStroke(width = 1.dp, color = borderColor)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (isUnlocked) {
                                TroopVisualPreview(
                                    type = troop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .alpha(if (canSummon) 1f else 0.55f),
                                    isNeutralWave = false,
                                    isPlayerSummon = true
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = troop.title,
                                        tint = MutedSilver.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = cardLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isUnlocked) {
                                    if (canSummon) ParchmentInk else ParchmentInk.copy(alpha = 0.6f)
                                } else {
                                    MutedSilver.copy(alpha = 0.45f)
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!isUnlocked) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = SlateSurface,
                                    border = BorderStroke(0.8.dp, SlateBorder)
                                ) {
                                    Text(
                                        text = "R${troop.unlockRound}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MutedSilver,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = "+${troop.incomeBonus} eco",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = MutedSilver.copy(alpha = 0.35f),
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = "${troop.cost}g",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = when {
                                        canSummon -> SovereignGoldBright
                                        lowGold -> CrimsonGlow
                                        else -> MutedSilver.copy(alpha = 0.6f)
                                    },
                                    maxLines = 1
                                )
                                Text(
                                    text = "+${troop.incomeBonus} eco",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = if (canSummon) EmeraldEco else EmeraldEco.copy(alpha = 0.42f),
                                    maxLines = 1
                                )
                            }
                        }

                        if (onCooldown) {
                            val frac = (cd / troop.sendCooldown).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .align(Alignment.BottomCenter)
                                    .background(ObsidianNight.copy(alpha = 0.72f))
                            )
                            Surface(
                                modifier = Modifier.align(Alignment.Center),
                                shape = RoundedCornerShape(6.dp),
                                color = ObsidianNight.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = "${"%.1f".format(Locale.US, cd)}s",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SovereignGoldBright,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConstructTowerDock(
    playerGold: Int,
    previewTowerType: TowerType?,
    onPreviewTower: (TowerType?) -> Unit,
    onBuildTower: (TowerType) -> Unit,
    onDismiss: () -> Unit
) {
    val activePreview = previewTowerType ?: TowerType.ARCHER
    val previewAccent = activePreview.accentColor()
    val canBuildPreview = playerGold >= activePreview.buildCost

    val previewStatsText = if (activePreview == TowerType.PYRE) {
        "DMG ${activePreview.damageAt(1).toInt()} • Burn ${activePreview.burnDpsAt(1).toInt()}/s • -${activePreview.armorShredAt(1).toInt()} Arm"
    } else {
        "DMG ${activePreview.damageAt(1).toInt()} • ${"%.2f".format(Locale.US, activePreview.fireIntervalAt(1))}s • RNG ${(activePreview.rangeAt(1) * 100).toInt()}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        // Preview stat & synergy header + direct Build CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = activePreview.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = previewAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = previewStatsText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = ParchmentInk.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = activePreview.synergyHint,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = when {
                        activePreview == TowerType.PYRE -> PyreEmberGlow
                        activePreview.hasChillSynergy || activePreview == TowerType.FROST -> FrostCyan
                        else -> MutedSilver
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(6.dp))

            Button(
                onClick = { if (canBuildPreview) onBuildTower(activePreview) },
                enabled = canBuildPreview,
                modifier = Modifier
                    .height(32.dp)
                    .testTag("confirm_build_tower_button"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SovereignGold,
                    contentColor = OnGoldDark,
                    disabledContainerColor = SlateSurfaceHigh,
                    disabledContentColor = CrimsonGlow
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Build ${activePreview.buildCost}g",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(30.dp)
                    .testTag("dismiss_build_dock")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_panel),
                    tint = MutedSilver,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Crisp 5-column tower row sized to avoid any text truncation on 360dp portrait screens
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BUILD_DOCK_TOWER_ORDER.forEach { tower ->
                val canAfford = playerGold >= tower.buildCost
                val isPreviewed = tower == activePreview
                val accent = tower.accentColor()

                Surface(
                    onClick = {
                        if (isPreviewed) {
                            if (canAfford) onBuildTower(tower)
                        } else {
                            onPreviewTower(tower)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("build_${tower.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isPreviewed && canAfford -> accent.copy(alpha = 0.16f)
                        isPreviewed -> SlateSurfaceHigh
                        canAfford -> SlateSurfaceHigh
                        else -> ObsidianNight.copy(alpha = 0.72f)
                    },
                    border = BorderStroke(
                        width = if (isPreviewed) 2.dp else 1.dp,
                        color = when {
                            isPreviewed -> accent
                            canAfford -> accent.copy(alpha = 0.5f)
                            else -> SlateBorder.copy(alpha = 0.4f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        TowerVisualPreview(
                            type = tower,
                            level = 1,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = tower.shortName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (canAfford || isPreviewed) ParchmentInk else MutedSilver.copy(alpha = 0.55f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPreviewed && canAfford) {
                                "✓ ${tower.buildCost}g"
                            } else {
                                "${tower.buildCost}g"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (canAfford) SovereignGoldBright else CrimsonGlow,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectTowerDock(
    tower: TowerEntity,
    playerGold: Int,
    onUpgrade: (com.example.game.model.TowerBranch) -> Unit,
    onSell: () -> Unit,
    onCycleTargeting: () -> Unit,
    onDismiss: () -> Unit
) {
    val upgradeCost = tower.type.upgradeCostFrom(tower.level)
    val canUpgrade = upgradeCost != null && playerGold >= upgradeCost
    val refund = tower.type.sellRefundAt(tower.level)
    val accent = tower.type.accentColor()
    val currentTier = tower.type.tierSpec(tower.level, tower.branch)
    val nextLevel = (tower.level + 1).takeIf { upgradeCost != null }
    val isBranchChoice = nextLevel == TowerType.MAX_LEVEL
    val nextTier = nextLevel?.let { tower.type.tierSpec(it, tower.branch) }

    val curDmg = tower.type.damageAt(tower.level, tower.branch).toInt()
    val curRate = tower.type.fireIntervalAt(tower.level, tower.branch)
    val curRng = (tower.type.rangeAt(tower.level, tower.branch) * 100).toInt()

    val dmgText = if (nextLevel != null && !isBranchChoice) {
        "DMG $curDmg→${tower.type.damageAt(nextLevel).toInt()}"
    } else {
        "DMG $curDmg"
    }
    val rateText = if (nextLevel != null && !isBranchChoice) {
        "${"%.2f".format(Locale.US, curRate)}→${"%.2f".format(Locale.US, tower.type.fireIntervalAt(nextLevel))}s"
    } else {
        "${"%.2f".format(Locale.US, curRate)}s"
    }
    val rngText = if (nextLevel != null && !isBranchChoice) {
        "RNG $curRng→${(tower.type.rangeAt(nextLevel) * 100).toInt()}"
    } else {
        "RNG $curRng"
    }
    val specialText = when (tower.type) {
        TowerType.FROST -> {
            val slowPct = ((1f - tower.type.slowFactorAt(tower.level, tower.branch)) * 100).toInt()
            if (nextLevel != null && !isBranchChoice) {
                val nextSlow = ((1f - tower.type.slowFactorAt(nextLevel)) * 100).toInt()
                "Slow $slowPct→$nextSlow%"
            } else {
                "Slow $slowPct% (${"%.1f".format(Locale.US, tower.type.slowDurationAt(tower.level, tower.branch))}s)"
            }
        }

        TowerType.ARCANE -> {
            val chains = tower.type.chainTargetsAt(tower.level, tower.branch)
            if (nextLevel != null && !isBranchChoice) {
                "Chain $chains→${tower.type.chainTargetsAt(nextLevel)}"
            } else if (chains > 0) {
                "Chain $chains"
            } else {
                "Void Beam"
            }
        }

        TowerType.BOMBARD -> {
            val curSplash = (tower.type.splashRadiusAt(tower.level) * 100).toInt()
            if (nextLevel != null && !isBranchChoice) {
                "AoE $curSplash→${(tower.type.splashRadiusAt(nextLevel) * 100).toInt()}"
            } else {
                "AoE $curSplash"
            }
        }

        TowerType.ARCHER -> {
            val curVolley = tower.type.volleyTargetsAt(tower.level, tower.branch)
            if (tower.level >= TowerType.MAX_LEVEL && tower.branch == com.example.game.model.TowerBranch.B) {
                "Venom 28/s"
            } else if (nextLevel != null && !isBranchChoice && tower.type.volleyTargetsAt(nextLevel) > curVolley) {
                "Volley 1→2"
            } else if (curVolley >= 3) {
                "3-Bolt Volley"
            } else if (curVolley > 1) {
                "Twin Volley"
            } else {
                "Precision"
            }
        }

        TowerType.PYRE -> {
            val curBurn = tower.type.burnDpsAt(tower.level, tower.branch).toInt()
            val curShred = tower.type.armorShredAt(tower.level, tower.branch).toInt()
            if (nextLevel != null && !isBranchChoice) {
                val nextBurn = tower.type.burnDpsAt(nextLevel).toInt()
                val nextShred = tower.type.armorShredAt(nextLevel).toInt()
                "Burn $curBurn→$nextBurn/s • -$curShred→-$nextShred Arm"
            } else {
                "Burn $curBurn/s (${"%.1f".format(Locale.US, tower.type.burnDurationAt(tower.level, tower.branch))}s) • -$curShred Arm"
            }
        }
    }

    val statLine = if (tower.type == TowerType.PYRE) {
        "$dmgText • $specialText"
    } else {
        "$dmgText • $rateText • $rngText • $specialText"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                TowerVisualPreview(
                    type = tower.type,
                    level = tower.level,
                    branch = tower.branch,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${currentTier.tierTitle} Lv.${tower.level}",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    color = ParchmentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(3.dp))
                Row {
                    repeat(tower.level) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = SovereignGoldBright,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(
                        text = "${tower.totalKills} kills",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SovereignGoldBright,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, PyreEmberGlow.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("inspect_tower_damage")
                ) {
                    Text(
                        text = formatCompactDamage(tower.totalDamageDealt),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PyreEmberGlow,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(26.dp)
                        .testTag("dismiss_inspect_dock")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_dismiss_panel),
                        tint = MutedSilver,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Visual evolution preview or Lv.4 Branch prompt
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (tower.type == TowerType.PYRE) {
                        PyreEmberGlow.copy(alpha = 0.92f)
                    } else {
                        ParchmentInk.copy(alpha = 0.85f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isBranchChoice) {
                    Text(
                        text = "Choose Lv.4 Specialization (${upgradeCost}g):",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SovereignGoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (nextTier != null) {
                    Text(
                        text = "Next: ${nextTier.tierTitle} (${nextTier.combatPerk})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SovereignGoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "★ ${currentTier.combatPerk}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (nextLevel != null && !isBranchChoice) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        TowerVisualPreview(
                            type = tower.type,
                            level = tower.level,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SovereignGoldBright
                        )
                        TowerVisualPreview(
                            type = tower.type,
                            level = nextLevel,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else if (tower.level >= TowerType.MAX_LEVEL && tower.type.hasChillSynergy) {
                Spacer(Modifier.width(6.dp))
                val chillPct = ((tower.type.chillBonusMultiplierAt(tower.level) - 1f) * 100).toInt()
                Text(
                    text = "+${chillPct}% Chill",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = FrostCyan
                )
            }
        }

        // At Lv.3, show 2 dramatic side-by-side Lv.4 Specialization Branch cards
        if (isBranchChoice && upgradeCost != null) {
            val specA = tower.type.specialization(com.example.game.model.TowerBranch.A)
            val specB = tower.type.specialization(com.example.game.model.TowerBranch.B)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (spec in listOf(specA, specB)) {
                    val tag = if (spec.branch == com.example.game.model.TowerBranch.A) {
                        "upgrade_tower_button"
                    } else {
                        "upgrade_tower_branch_b_button"
                    }
                    Surface(
                        onClick = { if (canUpgrade) onUpgrade(spec.branch) },
                        enabled = canUpgrade,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag),
                        shape = RoundedCornerShape(10.dp),
                        color = if (canUpgrade) SlateSurfaceHigh else SlateSurface,
                        border = BorderStroke(
                            width = if (canUpgrade) 1.5.dp else 1.dp,
                            color = if (canUpgrade) {
                                if (spec.branch == com.example.game.model.TowerBranch.A) SovereignGold else EmeraldEco
                            } else {
                                SlateBorder
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TowerVisualPreview(
                                type = tower.type,
                                level = TowerType.MAX_LEVEL,
                                branch = spec.branch,
                                modifier = Modifier.size(32.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = if (canUpgrade) ParchmentInk else MutedSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = spec.abilityTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = if (canUpgrade) {
                                        if (spec.branch == com.example.game.model.TowerBranch.A) SovereignGoldBright else EmeraldEco
                                    } else {
                                        CrimsonGlow
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Standard Upgrade Button (Lv.1 -> Lv.2, Lv.2 -> Lv.3, or MAX badge at Lv.4)
            if (!isBranchChoice) {
                Button(
                    onClick = { onUpgrade(tower.branch) },
                    enabled = canUpgrade,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(44.dp)
                        .testTag("upgrade_tower_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SovereignGold,
                        contentColor = OnGoldDark,
                        disabledContainerColor = SlateSurfaceHigh,
                        disabledContentColor = if (upgradeCost != null) CrimsonGlow else MutedSilver
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Upgrade,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (upgradeCost != null) "Lv.${tower.level + 1} (${upgradeCost}g)" else stringResource(R.string.action_max_level),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            }

            // Target Mode Button (hidden for AoE towers like Frost that don't use targeting)
            if (tower.type.supportsTargeting) {
                OutlinedButton(
                    onClick = onCycleTargeting,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("cycle_targeting_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoyalAzure.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = null,
                        tint = RoyalAzure,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tower.targetingMode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = ParchmentInk,
                        maxLines = 1
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .weight(0.9f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.45f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Full-Range AoE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = FrostCyan,
                            maxLines = 1
                        )
                    }
                }
            }

            // Sell Button
            OutlinedButton(
                onClick = onSell,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("sell_tower_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CrimsonBanner.copy(alpha = 0.75f)),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_sell),
                    tint = CrimsonBanner,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "+${refund}g",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonBanner
                )
            }
        }
    }
}

@Composable
private fun PauseOverlayDialog(
    commanderName: String,
    mapTitle: String = "",
    audioSettings: AudioSettings,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSurrender: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.80f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.5.dp, SovereignGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.battle_paused_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SovereignGoldBright
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (mapTitle.isNotBlank()) "Duel vs. $commanderName • $mapTitle" else "Duel vs. $commanderName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PauseAudioToggleButton(
                        icon = if (audioSettings.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                        label = if (audioSettings.musicEnabled) "Music ON" else "Music OFF",
                        enabled = audioSettings.musicEnabled,
                        onClick = onToggleMusic,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_music_toggle")
                    )
                    PauseAudioToggleButton(
                        icon = if (audioSettings.sfxEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        label = if (audioSettings.sfxEnabled) "SFX ON" else "SFX OFF",
                        enabled = audioSettings.sfxEnabled,
                        onClick = onToggleSfx,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_sfx_toggle")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resume_battle_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SovereignGold, contentColor = OnGoldDark)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restart_battle_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(stringResource(R.string.action_restart), color = ParchmentInk)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSurrender,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("surrender_battle_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CrimsonBanner.copy(alpha = 0.65f))
                ) {
                    Text(stringResource(R.string.action_surrender), color = CrimsonBanner)
                }
            }
        }
    }
}

@Composable
private fun PauseAudioToggleButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) SovereignGold.copy(alpha = 0.16f) else SlateSurfaceHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) SovereignGold.copy(alpha = 0.65f) else SlateBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) SovereignGoldBright else MutedSilver,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) ParchmentInk else MutedSilver,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MatchResultOverlay(
    summary: MatchSummary,
    onRematch: () -> Unit,
    onWarRoom: () -> Unit
) {
    val accent = when (summary.outcome) {
        MatchOutcome.VICTORY -> SovereignGoldBright
        MatchOutcome.DEFEAT -> CrimsonBanner
        MatchOutcome.DRAW -> RoyalAzureGlow
    }
    val titleText = when (summary.outcome) {
        MatchOutcome.VICTORY -> stringResource(R.string.battle_victory_title)
        MatchOutcome.DEFEAT -> stringResource(R.string.battle_defeat_title)
        MatchOutcome.DRAW -> "Stalemate Draw"
    }
    val iconVector = when (summary.outcome) {
        MatchOutcome.VICTORY -> Icons.Rounded.EmojiEvents
        MatchOutcome.DEFEAT -> Icons.Filled.Shield
        MatchOutcome.DRAW -> Icons.Filled.Shield
    }
    val mins = summary.durationSeconds / 60
    val secs = summary.durationSeconds % 60
    val maxHp = ArenaMapLayout.STARTING_CASTLE_HP

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.86f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "vs. ${summary.difficulty.commanderName} (${summary.difficulty.tierLabel}) • %02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary.map.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SovereignGold
                )

                Spacer(Modifier.height(14.dp))

                // Row 1: Rounds & Castle HP Comparison
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatBox(
                        label = "Rounds",
                        value = "R${summary.roundsReached}",
                        valueColor = SovereignGoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Your HP",
                        value = "${summary.playerRemainingHp}/$maxHp",
                        valueColor = RoyalAzureGlow,
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Rival HP",
                        value = "${summary.rivalRemainingHp}/$maxHp",
                        valueColor = CrimsonGlow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Row 2: Economy Breakdown (Peak Drop, Passive Drops, Instant Kill Bounties)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatBox(
                        label = "Peak Drop",
                        value = "+${summary.playerPeakIncome}g",
                        valueColor = EmeraldEco,
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Passive Gold",
                        value = "+${summary.playerPassiveGold}g",
                        valueColor = EmeraldEco,
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Kill Bounties",
                        value = "+${summary.playerBountyGold}g",
                        valueColor = SovereignGoldBright,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Row 3: Combat & Build Telemetry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatBox(
                        label = "Summoned",
                        value = "${summary.playerTroopsSent}",
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Kills",
                        value = "${summary.playerTroopsKilled}",
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Towers Built",
                        value = "${summary.playerTowersBuilt}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onWarRoom,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_war_room_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text(stringResource(R.string.action_war_room), color = ParchmentInk)
                    }
                    Button(
                        onClick = onRematch,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_rematch_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SovereignGold,
                            contentColor = OnGoldDark
                        )
                    ) {
                        Text(stringResource(R.string.action_rematch), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = ParchmentInk
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MutedSilver,
                maxLines = 1
            )
        }
    }
}

private fun formatCompactDamage(damage: Float): String {
    val total = damage.toInt().coerceAtLeast(0)
    return when {
        total >= 10_000 -> "${"%.0f".format(total / 1000f)}k"
        total >= 1_000 -> "${"%.1f".format(total / 1000f)}k"
        else -> "$total"
    }
}

fun TowerType.icon(): ImageVector = when (this) {
    TowerType.ARCHER -> Icons.Filled.GpsFixed
    TowerType.ARCANE -> Icons.Filled.AutoFixHigh
    TowerType.FROST -> Icons.Rounded.AcUnit
    TowerType.PYRE -> Icons.Rounded.Whatshot
    TowerType.BOMBARD -> Icons.Filled.LocalFireDepartment
}

fun TroopType.icon(): ImageVector = when (this) {
    TroopType.GOBLIN_RAIDER -> Icons.Filled.Bolt
    TroopType.IRON_FOOTMAN -> Icons.Rounded.Security
    TroopType.WOLF_RIDER -> Icons.Rounded.Pets
    TroopType.WAR_CLERIC -> Icons.Filled.Favorite
    TroopType.RUNE_GOLEM -> Icons.Filled.Shield
    TroopType.SIEGE_RAM -> Icons.Rounded.Whatshot
    TroopType.IRON_BEHEMOTH -> Icons.Filled.LocalFireDepartment
}

fun TroopType.tintColor(): Color = when (this) {
    TroopType.GOBLIN_RAIDER -> EmeraldEco
    TroopType.IRON_FOOTMAN -> Color(0xFFCBD5E1)
    TroopType.WOLF_RIDER -> Color(0xFF60A5FA)
    TroopType.WAR_CLERIC -> Color(0xFF34D399)
    TroopType.RUNE_GOLEM -> SovereignGold
    TroopType.SIEGE_RAM -> CrimsonBanner
    TroopType.IRON_BEHEMOTH -> PyreFlame
}
