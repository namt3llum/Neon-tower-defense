package com.example.ui.codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Whatshot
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.ArenaMapLayout
import com.example.game.model.CommanderPower
import com.example.game.model.GameCatalog
import com.example.game.model.TowerType
import com.example.game.model.TroopType
import com.example.ui.battle.TowerVisualPreview
import com.example.ui.battle.TroopVisualPreview
import com.example.ui.battle.accentColor
import com.example.ui.battle.tintColor
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.BombardEmber
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.EmeraldEco
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnGoldDark
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.PyreEmberGlow
import com.example.ui.theme.PyreFlame
import com.example.ui.theme.RoyalAzure
import com.example.ui.theme.RoyalAzureGlow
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
                text = "Master every tower synergy, offensive troop ratio, and 1v1 siege rule.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver
            )
            Spacer(Modifier.height(14.dp))

            // 3-Segment Tabs: Towers | Troops | Rules
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateSurface, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CodexTabButton(
                    label = "Towers",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_tab_towers")
                )
                CodexTabButton(
                    label = "Troops",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_tab_troops")
                )
                CodexTabButton(
                    label = "Rules",
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codex_tab_rules")
                )
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        items(TowerType.entries, key = { it.name }) { tower ->
                            TowerCodexCard(tower)
                        }
                    }

                    1 -> {
                        items(TroopType.entries, key = { it.name }) { troop ->
                            TroopCodexCard(troop)
                        }
                    }

                    else -> {
                        item(key = "rules_header") {
                            Text(
                                text = "1v1 Battle Rules & Economy",
                                style = MaterialTheme.typography.titleLarge,
                                color = SovereignGoldBright
                            )
                        }
                        item(key = "rules_standard_waves") {
                            val prepSec = ArenaMapLayout.INITIAL_WAVE_DELAY_SECONDS.toInt()
                            val waveSec = ArenaMapLayout.WAVE_INTERVAL_SECONDS.toInt()
                            val r1Title = GameCatalog.roundWaveSpec(1).title
                            val r15Title = GameCatalog.roundWaveSpec(15).title
                            RuleCodexCard(
                                icon = Icons.Filled.Shield,
                                accent = RoyalAzure,
                                title = "Standard Round Waves",
                                subtitle = "Steady Mirrored Pressure on Both Lanes",
                                description = "After a ${prepSec}s Prep Phase, mirrored standard waves launch onto both lanes every ${waveSec}s. Waves scale smoothly across 15 named rounds (R1 $r1Title through R15 $r15Title) into Overtime Surges (R16+) until a ${ArenaMapLayout.STARTING_CASTLE_HP} HP bastion falls.",
                                badges = listOf(
                                    "PREP" to "${prepSec}s",
                                    "INTERVAL" to "${waveSec}s",
                                    "OVERTIME" to "R16+"
                                )
                            )
                        }
                        item(key = "rules_summons") {
                            val ecoSec = ArenaMapLayout.INCOME_TICK_SECONDS.toInt()
                            RuleCodexCard(
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                accent = CrimsonBanner,
                                title = "Additional Summoned Attackers",
                                subtitle = "Offense Fuels Passive Income",
                                description = "Spend gold anytime to send extra attackers onto your rival's lane. Light units (Goblin, Footman) offer the best eco ROI, Battle Clerics heal nearby allies, and heavy siege titans (Golem, Siege Ram, Obsidian Behemoth) shatter maxed defenses. Passive drops pay every ${ecoSec}s (base +${ArenaMapLayout.STARTING_INCOME}g up to ${ArenaMapLayout.MAX_PASSIVE_INCOME}g cap), and summon cooldowns accelerate in later rounds.",
                                badges = listOf(
                                    "UNLOCKS" to "R1–R10",
                                    "PASSIVE DROP" to "Every ${ecoSec}s",
                                    "ECO CAP" to "${ArenaMapLayout.MAX_PASSIVE_INCOME}g"
                                )
                            )
                        }
                        item(key = "rules_bounties") {
                            RuleCodexCard(
                                icon = Icons.Filled.MonetizationOn,
                                accent = SovereignGoldBright,
                                title = "Instant Kill Bounties",
                                subtitle = "Immediate Gold on Every Takedown",
                                description = "Every defeated attacker—from both standard round waves and rival summons—awards instant bounty gold directly to your treasury (+${TroopType.GOBLIN_RAIDER.killBounty}g to +${TroopType.IRON_BEHEMOTH.killBounty}g). Clear waves cleanly to fund upgrades without leaking castle HP.",
                                badges = listOf(
                                    "PAYOUT" to "Instant",
                                    "SOURCES" to "Waves + Summons",
                                    "SELL REFUND" to "${ArenaMapLayout.SELL_REFUND_PERCENT}%"
                                )
                            )
                        }
                        item(key = "rules_synergy") {
                            val chillBonusPct = ((ArenaMapLayout.CHILL_SYNERGY_MULTIPLIER - 1f) * 100).toInt()
                            RuleCodexCard(
                                icon = Icons.Filled.AcUnit,
                                accent = FrostCyan,
                                title = "Chill Synergy & Counters",
                                subtitle = "Combo Towers Across ${ArenaMapLayout.MAX_TOWER_PLOTS} Plots",
                                description = "Frost Obelisks emit full-range AoE pulses that chill all nearby foes. Archer Spires and Bombard Cannons deal +${chillBonusPct}% bonus damage against Frost-slowed attackers. Pair Arcane Spires (armor-piercing chains) to shatter armored Golems and Siege Rams.",
                                badges = listOf(
                                    "CHILL BONUS" to "+${chillBonusPct}%",
                                    "ARMOR PIERCE" to "Arcane / Frost",
                                    "PLOTS" to "${ArenaMapLayout.MAX_TOWER_PLOTS}"
                                )
                            )
                        }
                        item(key = "rules_powers_bosses") {
                            val overchargePct = ((ArenaMapLayout.OVERCHARGE_SPEED_MULTIPLIER - 1f) * 100).toInt()
                            val overchargeDur = CommanderPower.OVERCHARGE.durationSeconds.toInt()
                            val overchargeCd = CommanderPower.OVERCHARGE.cooldownSeconds.toInt()
                            val warCryPct = ((ArenaMapLayout.WAR_CRY_SPEED_MULTIPLIER - 1f) * 100).toInt()
                            val warCryDur = CommanderPower.WAR_CRY.durationSeconds.toInt()
                            val warCryCd = CommanderPower.WAR_CRY.cooldownSeconds.toInt()
                            val shredMin = TowerType.PYRE.armorShredAt(1).toInt()
                            val shredMax = TowerType.PYRE.armorShredAt(TowerType.MAX_LEVEL).toInt()
                            RuleCodexCard(
                                icon = Icons.Filled.Whatshot,
                                accent = PyreFlame,
                                title = "Commander Powers & Boss Waves",
                                subtitle = "Active Abilities, Armor Melt & Champions",
                                description = "Trigger Overcharge (+${overchargePct}% tower fire rate for ${overchargeDur}s, ${overchargeCd}s CD) to repel heavy pushes, or War Cry (+${warCryPct}% speed for your summoned troops for ${warCryDur}s, ${warCryCd}s CD) to overwhelm your rival. Pyre Armor Melt strips -${shredMin} to -${shredMax} armor while burning targets so Archers and Bombards shred tanks. Crowned Boss Champions march every 5 waves (R5, R10, R15, R20…) with ${"%.2f".format(ArenaMapLayout.BOSS_HP_MULTIPLIER)}x HP, 2x kill bounty, and +1 gate damage.",
                                badges = listOf(
                                    "OVERCHARGE" to "+${overchargePct}% / ${overchargeDur}s",
                                    "WAR CRY" to "+${warCryPct}% / ${warCryDur}s",
                                    "BOSSES" to "Every 5 Waves"
                                )
                            )
                        }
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
                color = if (selected) OnGoldDark else MutedSilver,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TowerCodexCard(tower: TowerType) {
    val accent = tower.accentColor()
    val rangeLv1 = (tower.rangeAt(1) * 100).toInt()
    val rangeLvMax = (tower.rangeAt(TowerType.MAX_LEVEL) * 100).toInt()
    val targetingNote = if (tower.supportsTargeting) {
        "First / Strongest / Fastest"
    } else {
        "Full-range AoE"
    }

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
                            TowerVisualPreview(
                                type = tower,
                                level = TowerType.MAX_LEVEL,
                                modifier = Modifier.size(38.dp)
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

            // 4-Stage Visual Upgrade Showcase (Lv.1 -> Lv.2 -> Lv.3 -> Lv.4)
            Text(
                text = "VISUAL EVOLUTION (LV.1 → LV.${TowerType.MAX_LEVEL})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SovereignGold
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (tierLevel in 1..TowerType.MAX_LEVEL) {
                    val tier = tower.tierSpec(tierLevel)
                    val tierCost = when (tierLevel) {
                        1 -> "${tower.buildCost}g"
                        2 -> "+${tower.upgradeToLv2Cost}g"
                        3 -> "+${tower.upgradeToLv3Cost}g"
                        else -> "+${tower.upgradeToLv4Cost}g"
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (tierLevel == TowerType.MAX_LEVEL) {
                            SovereignGold.copy(alpha = 0.12f)
                        } else {
                            ObsidianNight.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (tierLevel == TowerType.MAX_LEVEL) {
                                SovereignGold.copy(alpha = 0.65f)
                            } else {
                                SlateBorder.copy(alpha = 0.65f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TowerVisualPreview(
                                type = tower,
                                level = tierLevel,
                                showTierPips = true,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Lv.$tierLevel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (tierLevel == TowerType.MAX_LEVEL) SovereignGoldBright else accent,
                                maxLines = 1
                            )
                            Text(
                                text = tier.tierTitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = ParchmentInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tierCost,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = SovereignGoldBright,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Synergy Hint & Targeting Callout
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Text(
                        text = "Synergy: ${tower.synergyHint}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ParchmentInk
                    )
                    Text(
                        text = "Targeting: $targetingNote",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tower.supportsTargeting) MutedSilver else FrostCyan
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodexStatBadge(
                    "DMG",
                    "${tower.damageAt(1).toInt()}→${tower.damageAt(TowerType.MAX_LEVEL).toInt()}",
                    SovereignGoldBright
                )
                CodexStatBadge(
                    "RATE",
                    "${"%.2f".format(tower.fireIntervalAt(1))}→${"%.2f".format(tower.fireIntervalAt(TowerType.MAX_LEVEL))}s",
                    RoyalAzure
                )
                CodexStatBadge("RANGE", "$rangeLv1→$rangeLvMax", RoyalAzureGlow)
                CodexStatBadge(
                    "UPGR",
                    "${tower.upgradeToLv2Cost}/${tower.upgradeToLv3Cost}/${tower.upgradeToLv4Cost}g",
                    EmeraldEco
                )
            }

            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tower.splashRadius > 0f) {
                    val s1 = (tower.splashRadiusAt(1) * 100).toInt()
                    val sMax = (tower.splashRadiusAt(TowerType.MAX_LEVEL) * 100).toInt()
                    CodexStatBadge("SPLASH", "$s1→$sMax AoE", BombardEmber)
                }
                if (tower.burnDpsAt(1) > 0f) {
                    val burnLv1 = tower.burnDpsAt(1).toInt()
                    val burnLvMax = tower.burnDpsAt(TowerType.MAX_LEVEL).toInt()
                    val shredLv1 = tower.armorShredAt(1).toInt()
                    val shredLvMax = tower.armorShredAt(TowerType.MAX_LEVEL).toInt()
                    CodexStatBadge("BURN", "$burnLv1→$burnLvMax/s", PyreFlame)
                    CodexStatBadge("MELT", "-$shredLv1→-$shredLvMax Arm", PyreEmberGlow)
                }
                if (tower.volleyTargetsAt(TowerType.MAX_LEVEL) > 1) {
                    CodexStatBadge("VOLLEY", "2 Bolts (Lv.3+)", SovereignGoldBright)
                }
                if (tower.chainCount > 0) {
                    CodexStatBadge(
                        "CHAIN",
                        "+${tower.chainTargetsAt(1)}→+${tower.chainTargetsAt(TowerType.MAX_LEVEL)}",
                        ArcaneViolet
                    )
                }
                if (tower.slowFactor < 1f) {
                    val slowLv1 = ((1f - tower.slowFactorAt(1)) * 100).toInt()
                    val slowLvMax = ((1f - tower.slowFactorAt(TowerType.MAX_LEVEL)) * 100).toInt()
                    CodexStatBadge(
                        "SLOW",
                        "$slowLv1%→$slowLvMax% (${"%.1f".format(tower.slowDurationAt(TowerType.MAX_LEVEL))}s)",
                        FrostCyan
                    )
                }
                if (tower.armorPiercing) {
                    CodexStatBadge("PIERCE", "Ignores Armor", ArcaneViolet)
                }
                if (tower.hasChillSynergy) {
                    val chillBase = ((tower.chillBonusMultiplierAt(1) - 1f) * 100).toInt()
                    val chillMax = ((tower.chillBonusMultiplierAt(TowerType.MAX_LEVEL) - 1f) * 100).toInt()
                    CodexStatBadge("CHILL", "+$chillBase→+$chillMax%", FrostCyan)
                }
                if (!tower.supportsTargeting) {
                    CodexStatBadge("PULSE", "Full-range AoE", FrostCyan)
                }
            }
        }
    }
}

@Composable
private fun TroopCodexCard(troop: TroopType) {
    val tint = troop.tintColor()
    val ecoRoi = troop.cost.toFloat() / troop.incomeBonus.coerceAtLeast(1)
    val ecoIntervalSec = ArenaMapLayout.INCOME_TICK_SECONDS.toInt()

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
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            TroopVisualPreview(
                                type = troop,
                                modifier = Modifier.size(40.dp),
                                isNeutralWave = false,
                                isPlayerSummon = true
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = troop.title, style = MaterialTheme.typography.titleLarge, color = ParchmentInk)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SovereignGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "Unlock R${troop.unlockRound}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SovereignGoldBright,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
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
                        text = "+${troop.incomeBonus}/${ecoIntervalSec}s",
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
                CodexStatBadge("SPEED", "${"%.1f".format(troop.speed * 100)}", RoyalAzureGlow)
                CodexStatBadge("GATE DMG", "-${troop.castleDamage}", CrimsonBanner)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodexStatBadge("COOLDOWN", "${"%.2f".format(troop.sendCooldown)}s", MutedSilver)
                CodexStatBadge("ECO ROI", "${"%.1f".format(ecoRoi)}g/eco", EmeraldEco)
                CodexStatBadge("BOUNTY", "+${troop.killBounty}g", SovereignGoldBright)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCodexCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    description: String,
    badges: List<Pair<String, String>>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleMedium, color = ParchmentInk)
                    Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                badges.forEach { (label, value) ->
                    CodexStatBadge(label = label, value = value, color = accent)
                }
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
