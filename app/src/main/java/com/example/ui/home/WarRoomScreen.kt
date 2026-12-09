package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.audio.AudioSettings
import com.example.data.CareerStats
import com.example.game.model.AiDifficulty
import com.example.game.model.ArenaMapLayout
import com.example.game.model.BattleMap
import com.example.ui.battle.BattleMapThumbnail
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnGoldDark
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright

@Composable
fun WarRoomScreen(
    careerStats: CareerStats,
    onStartMatch: (AiDifficulty) -> Unit,
    modifier: Modifier = Modifier,
    audioSettings: AudioSettings = AudioSettings(),
    onToggleMusic: () -> Unit = {},
    onToggleSfx: () -> Unit = {},
    selectedMap: BattleMap = BattleMap.KINGSROAD_CROSSING,
    onSelectMap: (BattleMap) -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Kingdom Clash Banner
            item {
                WarRoomHeroHeader(
                    audioSettings = audioSettings,
                    onToggleMusic = onToggleMusic,
                    onToggleSfx = onToggleSfx
                )
            }

            // 2. Career Campaign Record Bar
            item {
                CareerStatsRow(
                    stats = careerStats,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 3. Tactical Rule Callout
            item {
                TacticalRuleBanner(modifier = Modifier.padding(horizontal = 16.dp))
            }

            // 4. Select Battlefield (3 Symmetrical Arenas)
            item {
                BattlefieldSelectorSection(
                    selectedMap = selectedMap,
                    onSelectMap = onSelectMap,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 5. Section Title: Challenge a Rival Commander
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_choose_rival),
                        style = MaterialTheme.typography.headlineSmall,
                        color = ParchmentInk
                    )
                    Text(
                        text = "1v1 vs. AI",
                        style = MaterialTheme.typography.labelMedium,
                        color = SovereignGold
                    )
                }
            }

            // 6. Three Selectable AI Commander Cards
            items(AiDifficulty.entries, key = { it.name }) { difficulty ->
                CommanderChallengeCard(
                    difficulty = difficulty,
                    winsAgainstTier = careerStats.winsByDifficulty[difficulty] ?: 0,
                    onLaunch = { onStartMatch(difficulty) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun BattlefieldSelectorSection(
    selectedMap: BattleMap,
    onSelectMap: (BattleMap) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Select Battlefield",
                style = MaterialTheme.typography.headlineSmall,
                color = ParchmentInk
            )
            Text(
                text = selectedMap.title,
                style = MaterialTheme.typography.labelMedium,
                color = SovereignGoldBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BattleMap.entries.forEach { map ->
                val isSelected = map == selectedMap
                Surface(
                    onClick = { onSelectMap(map) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_card_${map.name.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) SovereignGold.copy(alpha = 0.14f) else SlateSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.75.dp else 1.dp,
                        color = if (isSelected) SovereignGoldBright else SlateBorder
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        BattleMapThumbnail(
                            map = map,
                            isSelected = isSelected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        )
                        Text(
                            text = map.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSelected) SovereignGoldBright else ParchmentInk,
                            textAlign = TextAlign.Center,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = map.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            ),
                            color = if (isSelected) ParchmentInk.copy(alpha = 0.85f) else MutedSilver,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Map,
                contentDescription = null,
                tint = SovereignGold,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = selectedMap.description,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WarRoomHeroHeader(
    audioSettings: AudioSettings,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_kingdom_clash_banner_1796778058125),
            contentDescription = stringResource(R.string.cd_kingdom_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianNight.copy(alpha = 0.35f),
                            ObsidianNight.copy(alpha = 0.55f),
                            ObsidianNight
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WarRoomAudioPill(
                icon = if (audioSettings.musicEnabled) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                label = "Music",
                enabled = audioSettings.musicEnabled,
                contentDescription = if (audioSettings.musicEnabled) "Mute music" else "Enable music",
                onClick = onToggleMusic,
                modifier = Modifier.testTag("war_room_music_toggle")
            )
            WarRoomAudioPill(
                icon = if (audioSettings.sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                label = "SFX",
                enabled = audioSettings.sfxEnabled,
                contentDescription = if (audioSettings.sfxEnabled) "Mute sound effects" else "Enable sound effects",
                onClick = onToggleSfx,
                modifier = Modifier.testTag("war_room_sfx_toggle")
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("war_room_version_badge"),
            shape = RoundedCornerShape(999.dp),
            color = ObsidianNight.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.45f))
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = ParchmentInk.copy(alpha = 0.90f),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = SovereignGold.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f))
            ) {
                Text(
                    text = stringResource(R.string.subtitle_war_room).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = SovereignGoldBright,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = ParchmentInk
            )
            Text(
                text = "Fortify your bastion. Summon siege legions to fuel your gold income.",
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentInk.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
private fun WarRoomAudioPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) ObsidianNight.copy(alpha = 0.80f) else ObsidianNight.copy(alpha = 0.68f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) SovereignGold.copy(alpha = 0.60f) else SlateBorder.copy(alpha = 0.75f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) SovereignGoldBright else MutedSilver.copy(alpha = 0.65f),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) ParchmentInk.copy(alpha = 0.92f) else MutedSilver.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CareerStatsRow(
    stats: CareerStats,
    modifier: Modifier = Modifier
) {
    val recordValue = when {
        stats.totalMatches == 0 -> "0-0"
        stats.draws > 0 -> "${stats.wins}-${stats.draws}-${stats.losses}"
        else -> "${stats.wins}-${stats.losses}"
    }
    val recordLabel = if (stats.draws > 0) "W-D-L" else "W-L"

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatTile(
            label = recordLabel,
            value = recordValue,
            accent = SovereignGoldBright,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = stringResource(R.string.stat_win_rate),
            value = if (stats.totalMatches == 0) "—" else "${stats.winRatePercent}%",
            accent = RoyalAzure,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = stringResource(R.string.stat_streak),
            value = "${stats.bestWinStreak}",
            accent = CrimsonBanner,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = stringResource(R.string.stat_peak_eco),
            value = if (stats.highestEco == 0) "—" else "+${stats.highestEco}",
            accent = EmeraldEco,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TacticalRuleBanner(modifier: Modifier = Modifier) {
    val prepSec = ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS.toInt()
    val waveSec = ArenaMapLayout.WAVE_INTERVAL_SECONDS.toInt()
    val ecoSec = ArenaMapLayout.INCOME_TICK_SECONDS.toInt()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = SovereignGold.copy(alpha = 0.16f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = SovereignGoldBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dual Economy Strategy",
                    style = MaterialTheme.typography.titleSmall,
                    color = SovereignGoldBright
                )
                Text(
                    text = "Defend mirrored round waves (every ${waveSec}s after ${prepSec}s prep) for instant kill bounties, and summon additional attackers onto your rival to permanently boost ${ecoSec}s passive gold drops.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSilver
                )
            }
        }
    }
}

@Composable
private fun CommanderChallengeCard(
    difficulty: AiDifficulty,
    winsAgainstTier: Int,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tierColor = when (difficulty) {
        AiDifficulty.EASY -> EmeraldEco
        AiDifficulty.MEDIUM -> SovereignGold
        AiDifficulty.HARD -> CrimsonBanner
        AiDifficulty.SOVEREIGN -> ArcaneViolet
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(
            width = if (difficulty == AiDifficulty.SOVEREIGN) 1.5.dp else 1.dp,
            color = when (difficulty) {
                AiDifficulty.SOVEREIGN -> SovereignGold.copy(alpha = 0.72f)
                AiDifficulty.HARD -> CrimsonBanner.copy(alpha = 0.5f)
                else -> SlateBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = difficulty.avatarRes),
                    contentDescription = difficulty.commanderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, tierColor.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tierColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tierColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = difficulty.tierLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = tierColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (winsAgainstTier > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = SovereignGoldBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "$winsAgainstTier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SovereignGoldBright
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = difficulty.commanderName,
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentInk
                    )
                    Text(
                        text = difficulty.commanderTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSilver
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = difficulty.strategySummary,
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentInk.copy(alpha = 0.85f)
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniMetaBadge(
                        icon = Icons.Filled.Shield,
                        label = "${difficulty.startingGold}g start",
                        tint = MutedSilver
                    )
                    MiniMetaBadge(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = "+${difficulty.startingIncome}/${ArenaMapLayout.INCOME_TICK_SECONDS.toInt()}s eco",
                        tint = tierColor
                    )
                }

                Button(
                    onClick = onLaunch,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("launch_${difficulty.name.lowercase()}_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (difficulty == AiDifficulty.HARD) CrimsonBanner else SovereignGold,
                        contentColor = if (difficulty == AiDifficulty.HARD) ParchmentInk else OnGoldDark
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_launch_duel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetaBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateSurfaceHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
        }
    }
}
