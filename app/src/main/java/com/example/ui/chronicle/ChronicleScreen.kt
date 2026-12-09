package com.example.ui.chronicle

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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CampaignMedal
import com.example.data.CareerStats
import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.model.ArenaMapLayout
import com.example.game.model.MatchOutcome
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
import com.example.ui.theme.SubtleSteel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChronicleScreen(
    careerStats: CareerStats,
    records: List<MatchRecordEntity>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }
    val medals = remember(careerStats.medals) {
        careerStats.medals.ifEmpty { MatchRepository.computeMedals(emptyList()) }
    }

    val recordSummary = if (careerStats.draws > 0) {
        "${careerStats.wins}W – ${careerStats.draws}D – ${careerStats.losses}L"
    } else {
        "${careerStats.wins}W – ${careerStats.losses}L"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Battle Chronicle",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ParchmentInk
                    )
                    Text(
                        text = "$recordSummary  •  Current Streak: ${careerStats.currentWinStreak}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                }
                if (records.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirmDialog = true },
                        modifier = Modifier.testTag("clear_chronicle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear battle history",
                            tint = MutedSilver
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "campaign_medals") {
                    CampaignMedalsCard(medals = medals)
                }

                if (records.isEmpty()) {
                    item(key = "empty_chronicle") {
                        EmptyChroniclePlaceholder(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp)
                        )
                    }
                } else {
                    items(records, key = { it.id }) { record ->
                        MatchRecordCard(record = record, dateFormatter = dateFormatter)
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            containerColor = SlateSurfaceHigh,
            titleContentColor = ParchmentInk,
            textContentColor = MutedSilver,
            title = {
                Text(
                    text = "Clear Battle Chronicle?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This will permanently delete all recorded matches and reset your career stats.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_chronicle_button")
                ) {
                    Text(
                        text = "Clear History",
                        color = CrimsonBanner,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_clear_chronicle_button")
                ) {
                    Text(
                        text = "Cancel",
                        color = MutedSilver,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}

@Composable
private fun CampaignMedalsCard(
    medals: List<CampaignMedal>,
    modifier: Modifier = Modifier
) {
    val unlockedCount = medals.count { it.unlocked }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("campaign_medals_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (unlockedCount > 0) SovereignGold.copy(alpha = 0.45f) else SlateBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = SovereignGoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Campaign Medals",
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentInk
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (unlockedCount > 0) SovereignGold.copy(alpha = 0.16f) else SlateSurfaceHigh,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (unlockedCount > 0) SovereignGold.copy(alpha = 0.55f) else SlateBorder
                    )
                ) {
                    Text(
                        text = "$unlockedCount/${medals.size} Unlocked",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (unlockedCount > 0) SovereignGoldBright else MutedSilver,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            medals.chunked(2).forEach { rowMedals ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowMedals.forEach { medal ->
                        CampaignMedalTile(
                            medal = medal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowMedals.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignMedalTile(
    medal: CampaignMedal,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("medal_${medal.id}"),
        shape = RoundedCornerShape(10.dp),
        color = if (medal.unlocked) SovereignGold.copy(alpha = 0.14f) else ObsidianNight.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (medal.unlocked) SovereignGoldBright.copy(alpha = 0.70f) else SlateBorder.copy(alpha = 0.70f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (medal.unlocked) SovereignGold.copy(alpha = 0.24f) else SlateSurfaceHigh,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (medal.unlocked) Icons.Rounded.WorkspacePremium else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (medal.unlocked) SovereignGoldBright else SubtleSteel,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = medal.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (medal.unlocked) SovereignGoldBright else MutedSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = medal.requirement,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    ),
                    color = if (medal.unlocked) ParchmentInk.copy(alpha = 0.84f) else SubtleSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyChroniclePlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = SlateSurfaceHigh,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = SovereignGold,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.chronicle_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = ParchmentInk,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.chronicle_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSilver,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MatchRecordCard(
    record: MatchRecordEntity,
    dateFormatter: SimpleDateFormat
) {
    val diff = record.difficulty
    val outcome = record.outcome
    val outcomeColor = when (outcome) {
        MatchOutcome.VICTORY -> SovereignGoldBright
        MatchOutcome.DEFEAT -> CrimsonBanner
        MatchOutcome.DRAW -> RoyalAzureGlow
    }
    val outcomeLabel = when (outcome) {
        MatchOutcome.VICTORY -> "VICTORY"
        MatchOutcome.DEFEAT -> "DEFEAT"
        MatchOutcome.DRAW -> "DRAW"
    }
    val mins = record.durationSeconds / 60
    val secs = record.durationSeconds % 60
    val dateStr = remember(record.playedAtMillis, dateFormatter) {
        dateFormatter.format(Date(record.playedAtMillis))
    }
    val incomeSeconds = ArenaMapLayout.INCOME_TICK_SECONDS.toInt()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, outcomeColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = diff.avatarRes),
                contentDescription = diff.commanderName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, outcomeColor, CircleShape)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = outcomeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, outcomeColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = outcomeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = outcomeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "vs. ${diff.commanderName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentInk
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${diff.tierLabel} • %02d:%02d • $dateStr".format(mins, secs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        tint = SovereignGold,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = record.map.title,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ParchmentInk.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecordChip("R${record.roundsReached}", ParchmentInk)
                    RecordChip(
                        "HP ${record.playerRemainingHp}/${ArenaMapLayout.STARTING_CASTLE_HP}",
                        RoyalAzure
                    )
                    RecordChip("Eco +${record.peakIncome}/${incomeSeconds}s", EmeraldEco)
                }
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecordChip("Sent ${record.troopsSummoned}", SovereignGold)
                    RecordChip("Passive ${record.passiveGoldEarned}g", EmeraldEco)
                    RecordChip("Bounty ${record.bountyGoldEarned}g", SovereignGoldBright)
                }
            }
        }
    }
}

@Composable
private fun RecordChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
