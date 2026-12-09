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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CareerStats
import com.example.data.MatchRecordEntity
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.SovereignGoldBright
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
                        text = "${careerStats.wins}W – ${careerStats.losses}L  •  Current Streak: ${careerStats.currentWinStreak}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                }
                if (records.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHistory,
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

            if (records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(records, key = { it.id }) { record ->
                        MatchRecordCard(record)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchRecordCard(record: MatchRecordEntity) {
    val diff = record.difficulty
    val outcomeColor = if (record.isVictory) SovereignGoldBright else CrimsonBanner
    val mins = record.durationSeconds / 60
    val secs = record.durationSeconds % 60
    val dateStr = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(record.playedAtMillis))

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
                    Text(
                        text = if (record.isVictory) "VICTORY" else "DEFEAT",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = outcomeColor
                    )
                    Text(
                        text = "vs. ${diff.commanderName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentInk
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${diff.tierLabel} • %02d:%02d • $dateStr".format(mins, secs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecordChip("HP ${record.playerRemainingHp}/20", RoyalAzure)
                    RecordChip("Eco +${record.peakIncome}", EmeraldEco)
                    RecordChip("${record.troopsSummoned} Sent", SovereignGold)
                }
            }
        }
    }
}

@Composable
private fun RecordChip(text: String, color: androidx.compose.ui.graphics.Color) {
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
