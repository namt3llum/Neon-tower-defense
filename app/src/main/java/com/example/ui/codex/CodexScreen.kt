package com.example.ui.codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import com.example.ui.battle.accentColor
import com.example.ui.battle.icon
import com.example.ui.battle.tintColor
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
fun CodexScreen(
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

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
            Text(
                text = "Royal Codex",
                style = MaterialTheme.typography.headlineMedium,
                color = ParchmentInk
            )
            Text(
                text = "Master every tower synergy and offensive troop ratio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver
            )
            Spacer(Modifier.height(14.dp))

            // Segmented Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateSurface, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CodexTabButton(
                    label = stringResource(R.string.codex_tab_towers),
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_tab_towers")
                )
                CodexTabButton(
                    label = stringResource(R.string.codex_tab_troops),
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_tab_troops")
                )
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    items(TowerType.entries, key = { it.name }) { tower ->
                        TowerCodexCard(tower)
                    }
                } else {
                    items(TroopType.entries, key = { it.name }) { troop ->
                        TroopCodexCard(troop)
                    }
                }
            }
        }
    }
}

@Composable
private fun CodexTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) SovereignGold else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) OnGoldDark else MutedSilver
            )
        }
    }
}

@Composable
private fun TowerCodexCard(tower: TowerType) {
    val accent = tower.accentColor()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = tower.icon(),
                                contentDescription = tower.title,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(text = tower.title, style = MaterialTheme.typography.titleLarge, color = ParchmentInk)
                        Text(text = tower.roleTag, style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${tower.buildCost}g",
                        style = MaterialTheme.typography.labelMedium,
                        color = SovereignGoldBright,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(text = tower.description, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodexStatBadge("DMG", "${tower.damageAt(1).toInt()}→${tower.damageAt(3).toInt()}", SovereignGoldBright)
                CodexStatBadge("RATE", "${"%.2f".format(tower.baseFireInterval)}s", RoyalAzure)
                CodexStatBadge("UPGR", "${tower.upgradeToLv2Cost}g / ${tower.upgradeToLv3Cost}g", EmeraldEco)
            }
        }
    }
}

@Composable
private fun TroopCodexCard(troop: TroopType) {
    val tint = troop.tintColor()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tint.copy(alpha = 0.16f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = troop.icon(),
                                contentDescription = troop.title,
                                tint = tint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(text = troop.title, style = MaterialTheme.typography.titleLarge, color = ParchmentInk)
                        Text(text = troop.roleTag, style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${troop.cost}g",
                        style = MaterialTheme.typography.labelMedium,
                        color = SovereignGoldBright
                    )
                    Text(
                        text = "+${troop.incomeBonus} Eco",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldEco
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(text = troop.description, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodexStatBadge("HP", "${troop.maxHp.toInt()}", EmeraldEco)
                CodexStatBadge("ARMOR", "${troop.armor.toInt()}", RoyalAzure)
                CodexStatBadge("GATE DMG", "-${troop.castleDamage}", CrimsonBanner)
                CodexStatBadge("BOUNTY", "+${troop.killBounty}g", SovereignGoldBright)
            }
        }
    }
}

@Composable
private fun CodexStatBadge(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSilver)
        }
    }
}
