package com.example.ui.battle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Upgrade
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.BattleState
import com.example.game.model.MatchSummary
import com.example.game.model.TowerEntity
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.EmeraldEcoDark
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnGoldDark
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import kotlin.math.ceil

@Composable
fun BattleScreen(
    state: BattleState,
    onPlotTapped: (Int?) -> Unit,
    onBuildTower: (TowerType) -> Unit,
    onUpgradeTower: () -> Unit,
    onSellTower: () -> Unit,
    onCycleTargeting: () -> Unit,
    onSummonTroop: (TroopType) -> Unit,
    onToggleSpeed: () -> Unit,
    onSetPaused: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onExitToWarRoom: () -> Unit
) {
    BackHandler {
        when {
            state.isFinished -> onExitToWarRoom()
            state.isPaused -> onSetPaused(false)
            state.selectedPlotIndex != null -> onPlotTapped(null)
            else -> onSetPaused(true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // 1. Rival Top Status Bar
            RivalHudBar(state = state)

            // 2. Top Arena (Rival Crimson Kingdom — your summoned troops attack here!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .border(1.5.dp, CrimsonBanner.copy(alpha = 0.55f), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            ) {
                BattleArenaCanvas(
                    kingdom = state.rival,
                    isInteractive = false,
                    selectedPlotIndex = null,
                    previewTowerType = null,
                    onPlotTapped = {}
                )
                ArenaCornerLabel(
                    text = "RIVAL KEEP",
                    accent = CrimsonBanner,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }

            // 3. Center Battle Horizon Strip (Income Payout Bar, Wave Timer, Speed, Pause)
            CenterBattleStrip(
                state = state,
                onToggleSpeed = onToggleSpeed,
                onPause = { onSetPaused(true) }
            )

            // 4. Bottom Arena (Player Royal Azure Kingdom — tap plots to build/upgrade!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                    .border(1.5.dp, RoyalAzure.copy(alpha = 0.65f), RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
            ) {
                BattleArenaCanvas(
                    kingdom = state.player,
                    isInteractive = true,
                    selectedPlotIndex = state.selectedPlotIndex,
                    previewTowerType = state.previewTowerType,
                    onPlotTapped = onPlotTapped,
                    modifier = Modifier.testTag("player_battle_canvas")
                )
                ArenaCornerLabel(
                    text = "YOUR BASTION",
                    accent = RoyalAzure,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }

            // 5. Player Gold / Eco / Castle HP Bar
            PlayerHudBar(state = state)

            // 6. Contextual Tactical Command Deck (Summon Rail / Tower Builder / Tower Inspector)
            BattleCommandDeck(
                state = state,
                onSummonTroop = onSummonTroop,
                onBuildTower = onBuildTower,
                onUpgradeTower = onUpgradeTower,
                onSellTower = onSellTower,
                onCycleTargeting = onCycleTargeting,
                onDismissSelection = { onPlotTapped(null) }
            )
        }

        // Pause Overlay
        if (state.isPaused && !state.isFinished) {
            PauseOverlayDialog(
                commanderName = state.difficulty.commanderName,
                onResume = { onSetPaused(false) },
                onRestart = onRestart,
                onSurrender = onExitToWarRoom
            )
        }

        // Victory / Defeat Summary Modal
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
private fun ArenaCornerLabel(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = ObsidianNight.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = ParchmentInk,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun RivalHudBar(state: BattleState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = state.difficulty.avatarRes),
                contentDescription = state.difficulty.commanderName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, CrimsonBanner, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = state.difficulty.commanderName,
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.difficulty.tierLabel} • ${state.rival.towers.size}/6 Towers",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudStatPill(
                icon = Icons.Filled.TrendingUp,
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
private fun CenterBattleStrip(
    state: BattleState,
    onToggleSpeed: () -> Unit,
    onPause: () -> Unit
) {
    val mins = (state.elapsedSeconds.toInt()) / 60
    val secs = (state.elapsedSeconds.toInt()) % 60
    val clockText = "%02d:%02d".format(mins, secs)
    val waveSecs = ceil(state.waveTimer).toInt().coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Match clock & wave chip
        Column(modifier = Modifier.width(68.dp)) {
            Text(
                text = clockText,
                style = MaterialTheme.typography.labelMedium,
                color = ParchmentInk
            )
            Text(
                text = "W${state.waveNumber} • ${waveSecs}s",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver
            )
        }

        // Live Passive Income Payout Meter
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "INCOME PAYOUT",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = SovereignGold
                )
                Text(
                    text = "+${state.player.incomePerTick}g",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldEco
                )
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ObsidianNight)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(state.incomeProgress)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(listOf(EmeraldEco, SovereignGoldBright))
                        )
                )
            }
        }

        // 1x / 2x Speed Toggle
        Surface(
            onClick = onToggleSpeed,
            modifier = Modifier
                .size(width = 48.dp, height = 34.dp)
                .testTag("speed_toggle_button"),
            shape = RoundedCornerShape(8.dp),
            color = if (state.speedMultiplier == 2) SovereignGold else SlateSurfaceHigh,
            border = BorderStroke(1.dp, if (state.speedMultiplier == 2) SovereignGoldBright else SlateBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = stringResource(R.string.cd_toggle_speed),
                    tint = if (state.speedMultiplier == 2) OnGoldDark else ParchmentInk,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "${state.speedMultiplier}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.speedMultiplier == 2) OnGoldDark else ParchmentInk
                )
            }
        }

        // Pause Button
        Surface(
            onClick = onPause,
            modifier = Modifier
                .size(width = 40.dp, height = 34.dp)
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
}

@Composable
private fun PlayerHudBar(state: BattleState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Player Castle HP
            HudStatPill(
                icon = Icons.Filled.Shield,
                value = "${state.player.castleHp}/${state.player.maxCastleHp}",
                tint = RoyalAzure,
                bg = RoyalAzureSoft
            )
            // Player Gold
            HudStatPill(
                icon = Icons.Filled.MonetizationOn,
                value = "${state.player.gold}g",
                tint = SovereignGoldBright,
                bg = SlateSurfaceHigh
            )
            // Player Passive Income (Eco)
            HudStatPill(
                icon = Icons.Filled.TrendingUp,
                value = "+${state.player.incomePerTick}/6s",
                tint = EmeraldEco,
                bg = EmeraldEcoDark
            )
        }

        val hintText = when {
            state.selectedPlotIndex == null -> "Tap plot to build"
            state.selectedPlotIndex in state.player.towers -> "Inspecting tower"
            else -> "Pick a tower"
        }
        Text(
            text = hintText,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver
        )
    }
}

@Composable
private fun HudStatPill(
    icon: ImageVector,
    value: String,
    tint: Color,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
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
                color = ParchmentInk
            )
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
    onBuildTower: (TowerType) -> Unit,
    onUpgradeTower: () -> Unit,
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
                    playerGold = state.player.gold,
                    cooldowns = state.player.troopCooldowns,
                    onSummonTroop = onSummonTroop
                )

                DeckMode.BUILD_TOWER -> ConstructTowerDock(
                    playerGold = state.player.gold,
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
    playerGold: Int,
    cooldowns: Map<TroopType, Float>,
    onSummonTroop: (TroopType) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.dock_summon_hint),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = SovereignGold
            )
            Text(
                text = "Tap to attack rival",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TroopType.entries.forEach { troop ->
                val cd = cooldowns[troop] ?: 0f
                val canAfford = playerGold >= troop.cost && cd <= 0f
                Surface(
                    onClick = { if (canAfford) onSummonTroop(troop) },
                    enabled = canAfford,
                    modifier = Modifier
                        .weight(1f)
                        .height(78.dp)
                        .testTag("summon_${troop.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (canAfford) SlateSurfaceHigh else ObsidianNight.copy(alpha = 0.7f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (canAfford) RoyalAzure.copy(alpha = 0.7f) else SlateBorder.copy(alpha = 0.45f)
                    )
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 3.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = troop.icon(),
                                contentDescription = troop.title,
                                tint = if (canAfford) troop.tintColor() else MutedSilver.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = troop.shortName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (canAfford) ParchmentInk else MutedSilver.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${troop.cost}g",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canAfford) SovereignGoldBright else MutedSilver.copy(alpha = 0.45f)
                            )
                            Text(
                                text = "+${troop.incomeBonus} eco",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (canAfford) EmeraldEco else MutedSilver.copy(alpha = 0.4f)
                            )
                        }

                        if (cd > 0f) {
                            val frac = (cd / troop.sendCooldown).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac)
                                    .align(Alignment.BottomCenter)
                                    .background(ObsidianNight.copy(alpha = 0.65f))
                            )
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
    onBuildTower: (TowerType) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.dock_build_hint),
                style = MaterialTheme.typography.labelMedium,
                color = SovereignGoldBright
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(32.dp)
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TowerType.entries.forEach { tower ->
                val canAfford = playerGold >= tower.buildCost
                val accent = tower.accentColor()
                Surface(
                    onClick = { if (canAfford) onBuildTower(tower) },
                    enabled = canAfford,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .testTag("build_${tower.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (canAfford) SlateSurfaceHigh else ObsidianNight.copy(alpha = 0.7f),
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (canAfford) accent.copy(alpha = 0.85f) else SlateBorder.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = tower.icon(),
                            contentDescription = tower.title,
                            tint = if (canAfford) accent else MutedSilver.copy(alpha = 0.4f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tower.shortName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (canAfford) ParchmentInk else MutedSilver.copy(alpha = 0.5f),
                            maxLines = 1
                        )
                        Text(
                            text = "${tower.buildCost}g",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canAfford) SovereignGoldBright else MutedSilver.copy(alpha = 0.45f)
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
    onUpgrade: () -> Unit,
    onSell: () -> Unit,
    onCycleTargeting: () -> Unit,
    onDismiss: () -> Unit
) {
    val upgradeCost = tower.type.upgradeCostFrom(tower.level)
    val canUpgrade = upgradeCost != null && playerGold >= upgradeCost
    val refund = tower.type.sellRefundAt(tower.level)
    val accent = tower.type.accentColor()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = tower.type.icon(),
                    contentDescription = tower.type.title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${tower.type.title}  Lv.${tower.level}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentInk
                )
                Spacer(Modifier.width(6.dp))
                Row {
                    repeat(tower.level) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = SovereignGoldBright,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("dismiss_inspect_dock")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_panel),
                    tint = MutedSilver,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Upgrade Button
            Button(
                onClick = onUpgrade,
                enabled = canUpgrade,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("upgrade_tower_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SovereignGold,
                    contentColor = OnGoldDark,
                    disabledContainerColor = SlateSurfaceHigh,
                    disabledContentColor = MutedSilver
                ),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Upgrade,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (upgradeCost != null) "Lv.${tower.level + 1} (${upgradeCost}g)" else stringResource(R.string.action_max_level),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }

            // Target Mode Button
            OutlinedButton(
                onClick = onCycleTargeting,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("cycle_targeting_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RoyalAzure.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GpsFixed,
                    contentDescription = null,
                    tint = RoyalAzure,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = tower.targetingMode.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = ParchmentInk,
                    maxLines = 1
                )
            }

            // Sell Button
            OutlinedButton(
                onClick = onSell,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("sell_tower_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CrimsonBanner.copy(alpha = 0.75f)),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_sell),
                    tint = CrimsonBanner,
                    modifier = Modifier.size(17.dp)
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
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSurrender: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.78f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.5.dp, SovereignGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.battle_paused_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SovereignGoldBright
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Duel vs. $commanderName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Spacer(Modifier.height(20.dp))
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
private fun MatchResultOverlay(
    summary: MatchSummary,
    onRematch: () -> Unit,
    onWarRoom: () -> Unit
) {
    val accent = if (summary.isVictory) SovereignGoldBright else CrimsonBanner
    val mins = summary.durationSeconds / 60
    val secs = summary.durationSeconds % 60

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.84f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (summary.isVictory) Icons.Rounded.EmojiEvents else Icons.Filled.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (summary.isVictory) {
                        stringResource(R.string.battle_victory_title)
                    } else {
                        stringResource(R.string.battle_defeat_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "vs. ${summary.difficulty.commanderName} (${summary.difficulty.tierLabel})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatBox(
                        label = "Duration",
                        value = "%02d:%02d".format(mins, secs),
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Castle HP",
                        value = "${summary.playerRemainingHp}/20",
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Peak Eco",
                        value = "+${summary.playerPeakIncome}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatBox(
                        label = "Troops Sent",
                        value = "${summary.playerTroopsSent}",
                        modifier = Modifier.weight(1f)
                    )
                    ResultStatBox(
                        label = "Towers Built",
                        value = "${summary.playerTowersBuilt}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(20.dp))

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
    modifier: Modifier = Modifier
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
            Text(text = value, style = MaterialTheme.typography.labelMedium, color = ParchmentInk)
            Spacer(Modifier.height(2.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
        }
    }
}

fun TowerType.icon(): ImageVector = when (this) {
    TowerType.ARCHER -> Icons.Filled.GpsFixed
    TowerType.ARCANE -> Icons.Filled.AutoFixHigh
    TowerType.FROST -> Icons.Rounded.AcUnit
    TowerType.BOMBARD -> Icons.Filled.LocalFireDepartment
}

fun TroopType.icon(): ImageVector = when (this) {
    TroopType.GOBLIN_RAIDER -> Icons.Filled.Bolt
    TroopType.IRON_FOOTMAN -> Icons.Rounded.Security
    TroopType.WOLF_RIDER -> Icons.Rounded.Pets
    TroopType.RUNE_GOLEM -> Icons.Filled.Shield
    TroopType.SIEGE_RAM -> Icons.Rounded.Whatshot
}

fun TroopType.tintColor(): Color = when (this) {
    TroopType.GOBLIN_RAIDER -> EmeraldEco
    TroopType.IRON_FOOTMAN -> Color(0xFFCBD5E1)
    TroopType.WOLF_RIDER -> Color(0xFF60A5FA)
    TroopType.RUNE_GOLEM -> SovereignGold
    TroopType.SIEGE_RAM -> CrimsonBanner
}
