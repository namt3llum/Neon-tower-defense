package com.example.game.model

import androidx.annotation.DrawableRes
import com.example.R

enum class Side {
    PLAYER,
    RIVAL
}

enum class BattleMap(
    val title: String,
    val subtitle: String,
    val description: String
) {
    KINGSROAD_CROSSING(
        title = "Kingsroad Crossing",
        subtitle = "Balanced S-Curve",
        description = "Classic winding highway with 8 balanced bend chokes."
    ),
    TWIN_SWITCHBACK(
        title = "Twin Switchback",
        subtitle = "Long Killbox",
        description = "Tight double-hairpin switchbacks rewarding AoE Frost, Pyre, and Bombard setups."
    ),
    CITADEL_GAUNTLET(
        title = "Citadel Gauntlet",
        subtitle = "Fast Assault",
        description = "Shorter high-tempo siege lane with a central fortified choke island."
    )
}

enum class CommanderPower(
    val title: String,
    val shortLabel: String,
    val cooldownSeconds: Float,
    val durationSeconds: Float,
    val summary: String
) {
    OVERCHARGE(
        title = "Overcharge",
        shortLabel = "Overcharge",
        cooldownSeconds = 35f,
        durationSeconds = 6.0f,
        summary = "+45% tower attack speed for 6s"
    ),
    WAR_CRY(
        title = "War Cry",
        shortLabel = "War Cry",
        cooldownSeconds = 38f,
        durationSeconds = 5.0f,
        summary = "+35% speed for your summoned troops for 5s"
    )
}

enum class TargetingMode(val label: String) {
    FIRST("First"),
    STRONGEST("Strongest"),
    FASTEST("Fastest");

    fun next(): TargetingMode = entries[(ordinal + 1) % entries.size]
}

enum class TowerBranch {
    A,
    B
}

data class TowerUpgradeTier(
    val level: Int,
    val tierTitle: String,
    val combatPerk: String,
    val visualSummary: String
)

data class TowerSpecialization(
    val branch: TowerBranch,
    val title: String,
    val shortLabel: String,
    val abilityTag: String,
    val combatPerk: String,
    val visualSummary: String
)

enum class TowerType(
    val title: String,
    val shortName: String,
    val roleTag: String,
    val description: String,
    val synergyHint: String,
    val buildCost: Int,
    val upgradeToLv2Cost: Int,
    val upgradeToLv3Cost: Int,
    val upgradeToLv4Cost: Int,
    val baseDamage: Float,
    val baseRange: Float,
    val baseFireInterval: Float,
    val splashRadius: Float = 0f,
    val slowFactor: Float = 1f,
    val slowDuration: Float = 0f,
    val chainCount: Int = 0,
    val armorPiercing: Boolean = false,
    val supportsTargeting: Boolean = true
) {
    ARCHER(
        title = "Archer Spire",
        shortName = "Archer",
        roleTag = "Rapid Precision • Volley",
        description = "Long-range watchtower evolving from a rapid bow into a twin-bolt keep, then branching into Sovereign Volley (3-arrow barrage) or Venomwood Marksman (armor-ignoring poison arrows).",
        synergyHint = "+20% dmg vs Chilled (+35% at Lv.4); Lv.4 chooses 3-Arrow Volley or Poison",
        buildCost = 60,
        upgradeToLv2Cost = 110,
        upgradeToLv3Cost = 220,
        upgradeToLv4Cost = 420,
        baseDamage = 17f,
        baseRange = 0.30f,
        baseFireInterval = 0.51f
    ),
    ARCANE(
        title = "Arcane Spire",
        shortName = "Arcane",
        roleTag = "Armor Pierce • Chain",
        description = "Channels violet runic bolts that ignore armor, branching at Lv.4 into Astral Nexus (5-target storm chain) or Void Disintegrator (high-damage boss-shredding beam).",
        synergyHint = "Ignores armor; Lv.4 chooses 5-Chain Storm or Void Disintegrator",
        buildCost = 105,
        upgradeToLv2Cost = 175,
        upgradeToLv3Cost = 320,
        upgradeToLv4Cost = 580,
        baseDamage = 30f,
        baseRange = 0.27f,
        baseFireInterval = 0.88f,
        chainCount = 1,
        armorPiercing = true
    ),
    FROST(
        title = "Frost Obelisk",
        shortName = "Frost",
        roleTag = "AoE Chill • Control",
        description = "Emits freezing pulses that slow advancing waves, branching at Lv.4 into Absolute Zero (periodic ice stun) or Brittle Rime (+28% damage taken from all towers).",
        synergyHint = "Chills all in range; Lv.4 chooses Deep Freeze Stun or Brittle Vulnerability",
        buildCost = 90,
        upgradeToLv2Cost = 150,
        upgradeToLv3Cost = 280,
        upgradeToLv4Cost = 520,
        baseDamage = 14f,
        baseRange = 0.24f,
        baseFireInterval = 1.12f,
        splashRadius = 0f,
        slowFactor = 0.62f,
        slowDuration = 2.4f,
        armorPiercing = true,
        supportsTargeting = false
    ),
    BOMBARD(
        title = "Bombard Cannon",
        shortName = "Bombard",
        roleTag = "Heavy Splash • Siege",
        description = "Black-powder artillery branching at Lv.4 into Dragonfire Citadel (3-bomblet cluster barrage) or Tremor Siege (seismic stun + anti-armor slam).",
        synergyHint = "+20% splash vs Chilled (+35% at Lv.4); Lv.4 chooses Cluster Bomblets or Seismic Stun",
        buildCost = 135,
        upgradeToLv2Cost = 215,
        upgradeToLv3Cost = 380,
        upgradeToLv4Cost = 680,
        baseDamage = 50f,
        baseRange = 0.28f,
        baseFireInterval = 1.44f,
        splashRadius = 0.115f
    ),
    PYRE(
        title = "Pyre Spire",
        shortName = "Pyre",
        roleTag = "Burn DoT • Armor Melt",
        description = "Hurls alchemical fireballs that ignite foes and melt armor, branching at Lv.4 into Phoenix Crucible (burning foes explode on death) or Sunfire Beacon (long-range solar beam).",
        synergyHint = "Melts armor & burns over time; Lv.4 chooses Inferno Death-Nova or Solar Lance",
        buildCost = 115,
        upgradeToLv2Cost = 190,
        upgradeToLv3Cost = 340,
        upgradeToLv4Cost = 600,
        baseDamage = 21f,
        baseRange = 0.27f,
        baseFireInterval = 1.06f,
        splashRadius = 0.085f,
        armorPiercing = true,
        supportsTargeting = true
    );

    val hasChillSynergy: Boolean
        get() = this == ARCHER || this == BOMBARD

    fun specialization(branch: TowerBranch): TowerSpecialization = when (this) {
        ARCHER -> when (branch) {
            TowerBranch.A -> TowerSpecialization(
                branch = TowerBranch.A,
                title = "Sovereign Volley",
                shortLabel = "3-Volley",
                abilityTag = "3-Bolt Barrage",
                combatPerk = "Fires 3 simultaneous arrows, +35% vs Chilled",
                visualSummary = "Gilded ballista citadel & golden volley aura"
            )
            TowerBranch.B -> TowerSpecialization(
                branch = TowerBranch.B,
                title = "Venomwood Marksman",
                shortLabel = "Venom",
                abilityTag = "Poison Arrows",
                combatPerk = "Armor-ignoring venom DoT (28 DPS for 4.5s)",
                visualSummary = "Thorn-vine spire with bubbling venom vats"
            )
        }

        ARCANE -> when (branch) {
            TowerBranch.A -> TowerSpecialization(
                branch = TowerBranch.A,
                title = "Astral Nexus",
                shortLabel = "5-Chain",
                abilityTag = "Arcane Storm",
                combatPerk = "Chains lightning across 5 foes with wider reach",
                visualSummary = "Celestial brass astrolabe crown & astral halo"
            )
            TowerBranch.B -> TowerSpecialization(
                branch = TowerBranch.B,
                title = "Void Disintegrator",
                shortLabel = "Void Beam",
                abilityTag = "Single-Target Beam",
                combatPerk = "+65% DMG & +8% max-HP shred vs heavy/bosses",
                visualSummary = "Obsidian rift spire & dark singularity orb"
            )
        }

        FROST -> when (branch) {
            TowerBranch.A -> TowerSpecialization(
                branch = TowerBranch.A,
                title = "Absolute Zero",
                shortLabel = "Freeze",
                abilityTag = "Deep Freeze Stun",
                combatPerk = "64% slow & shatters/stuns foes every 3rd pulse",
                visualSummary = "Frozen cathedral spire & radiant crystal crown"
            )
            TowerBranch.B -> TowerSpecialization(
                branch = TowerBranch.B,
                title = "Brittle Rime",
                shortLabel = "Brittle",
                abilityTag = "+28% Fragile Mark",
                combatPerk = "Chilled foes take +28% DMG from ALL towers",
                visualSummary = "Sapphire diamond-prism spire & razor shards"
            )
        }

        BOMBARD -> when (branch) {
            TowerBranch.A -> TowerSpecialization(
                branch = TowerBranch.A,
                title = "Dragonfire Citadel",
                shortLabel = "Cluster",
                abilityTag = "Cluster Barrage",
                combatPerk = "Blasts scatter 3 secondary mini-bomblets",
                visualSummary = "Gilded dragon-cannon keep & molten vents"
            )
            TowerBranch.B -> TowerSpecialization(
                branch = TowerBranch.B,
                title = "Tremor Siege",
                shortLabel = "Seismic",
                abilityTag = "Stun & Anti-Armor",
                combatPerk = "0.55s AoE stun & +40% DMG vs armored/siege",
                visualSummary = "Bronze earth-breaker monolith & tectonic cracks"
            )
        }

        PYRE -> when (branch) {
            TowerBranch.A -> TowerSpecialization(
                branch = TowerBranch.A,
                title = "Phoenix Crucible",
                shortLabel = "Inferno",
                abilityTag = "Death Explosion",
                combatPerk = "Melts 14 armor; burning foes explode on death",
                visualSummary = "Obsidian phoenix furnace & blazing fire crown"
            )
            TowerBranch.B -> TowerSpecialization(
                branch = TowerBranch.B,
                title = "Sunfire Beacon",
                shortLabel = "Solar",
                abilityTag = "Solar Lance",
                combatPerk = "+32% range & +50% direct solar burn DMG",
                visualSummary = "Ivory-gold solar temple & parabolic sun mirror"
            )
        }
    }

    fun tierSpec(level: Int, branch: TowerBranch = TowerBranch.A): TowerUpgradeTier {
        if (level >= MAX_LEVEL) {
            val spec = specialization(branch)
            return TowerUpgradeTier(MAX_LEVEL, spec.title, spec.combatPerk, spec.visualSummary)
        }
        return when (this) {
            ARCHER -> when (level.coerceIn(1, 3)) {
                1 -> TowerUpgradeTier(1, "Watchtower", "Swift single-target arrows", "Timber parapet & recurve bow")
                2 -> TowerUpgradeTier(2, "Marksman Bastion", "+60% DMG, faster draw", "Stone bastion & steel bow")
                else -> TowerUpgradeTier(3, "Twin-Bolt Keep", "Fires 2-bolt volley", "Battlemented turret & twin crossbows")
            }

            ARCANE -> when (level.coerceIn(1, 3)) {
                1 -> TowerUpgradeTier(1, "Apprentice Crystal", "Armor-piercing 1-chain bolt", "Slate plinth & floating crystal")
                2 -> TowerUpgradeTier(2, "Runic Conduit", "Chains to 2 nearby foes", "Etched rune ring & 2 orbiting motes")
                else -> TowerUpgradeTier(3, "Archmage Sanctum", "Chains to 3 nearby foes", "Gilded sanctum & twin-spired prism")
            }

            FROST -> when (level.coerceIn(1, 3)) {
                1 -> TowerUpgradeTier(1, "Rime Pillar", "38% AoE slow (2.4s)", "Circular ice core & 6-point spokes")
                2 -> TowerUpgradeTier(2, "Glacier Spire", "46% AoE slow (2.6s)", "Hexagonal ice base & crystal star")
                else -> TowerUpgradeTier(3, "Permafrost Citadel", "53% AoE slow (2.8s)", "8-point frost fortress & ice shards")
            }

            BOMBARD -> when (level.coerceIn(1, 3)) {
                1 -> TowerUpgradeTier(1, "Iron Mortar", "Explosive siege shells", "Stone platform & single iron barrel")
                2 -> TowerUpgradeTier(2, "Reinforced Howitzer", "Wider splash & heavier blast", "Riveted turret & brass-banded cannon")
                else -> TowerUpgradeTier(3, "Twin Siege Battery", "Expanded AoE bombardment", "Armored bunker & twin heavy barrels")
            }

            PYRE -> when (level.coerceIn(1, 3)) {
                1 -> TowerUpgradeTier(1, "Ember Brazier", "Ignites foes & melts 4 armor", "Bronze fire bowl & cinder orb")
                2 -> TowerUpgradeTier(2, "Alchemist Furnace", "Stronger burn, melts 6 armor", "Iron-banded kiln & twin vents")
                else -> TowerUpgradeTier(3, "Solar Obelisk", "Blazing AoE, melts 8 armor", "Gilded sun spire & flame halo")
            }
        }
    }

    fun burnDpsAt(level: Int, branch: TowerBranch = TowerBranch.A): Float = when {
        this != PYRE -> 0f
        level <= 1 -> 14f
        level == 2 -> 24f
        level == 3 -> 38f
        branch == TowerBranch.B -> 64f
        else -> 54f
    }

    fun burnDurationAt(level: Int, branch: TowerBranch = TowerBranch.A): Float = when {
        this != PYRE -> 0f
        level <= 1 -> 3.5f
        level == 2 -> 4.0f
        level == 3 -> 4.5f
        branch == TowerBranch.B -> 5.0f
        else -> 5.5f
    }

    fun armorShredAt(level: Int, branch: TowerBranch = TowerBranch.A): Float = when {
        this != PYRE -> 0f
        level <= 1 -> 4f
        level == 2 -> 6f
        level == 3 -> 9f
        branch == TowerBranch.A -> 14f
        else -> 11f
    }

    fun poisonDpsAt(level: Int, branch: TowerBranch): Float =
        if (this == ARCHER && level >= MAX_LEVEL && branch == TowerBranch.B) 28f else 0f

    fun poisonDurationAt(level: Int, branch: TowerBranch): Float =
        if (this == ARCHER && level >= MAX_LEVEL && branch == TowerBranch.B) 4.5f else 0f

    fun damageAt(level: Int, branch: TowerBranch = TowerBranch.A): Float {
        val base = when (level) {
            1 -> baseDamage
            2 -> baseDamage * 1.62f
            3 -> baseDamage * 2.48f
            else -> baseDamage * 3.60f
        }
        if (level < MAX_LEVEL) return base
        return when (this) {
            ARCANE -> if (branch == TowerBranch.B) base * 1.65f else base
            PYRE -> if (branch == TowerBranch.B) base * 1.50f else base
            else -> base
        }
    }

    fun rangeAt(level: Int, branch: TowerBranch = TowerBranch.A): Float {
        val base = when (level) {
            1 -> baseRange
            2 -> baseRange * 1.10f
            3 -> baseRange * 1.22f
            else -> baseRange * 1.32f
        }
        return if (this == PYRE && level >= MAX_LEVEL && branch == TowerBranch.B) base * 1.32f else base
    }

    fun fireIntervalAt(level: Int, branch: TowerBranch = TowerBranch.A): Float {
        val base = when (level) {
            1 -> baseFireInterval
            2 -> baseFireInterval * 0.86f
            3 -> baseFireInterval * 0.74f
            else -> baseFireInterval * 0.64f
        }
        return if (this == ARCANE && level >= MAX_LEVEL && branch == TowerBranch.B) base * 1.08f else base
    }

    fun splashRadiusAt(level: Int): Float = when {
        splashRadius <= 0f -> 0f
        level == 1 -> splashRadius
        level == 2 -> splashRadius * 1.15f
        level == 3 -> splashRadius * 1.30f
        else -> splashRadius * 1.48f
    }

    fun slowFactorAt(level: Int, branch: TowerBranch = TowerBranch.A): Float = when {
        slowFactor >= 1f -> 1f
        level == 1 -> slowFactor
        level == 2 -> slowFactor - 0.08f
        level == 3 -> slowFactor - 0.15f
        branch == TowerBranch.A -> slowFactor - 0.26f
        else -> slowFactor - 0.20f
    }

    fun slowDurationAt(level: Int, branch: TowerBranch = TowerBranch.A): Float = when {
        slowDuration <= 0f -> 0f
        level == 1 -> slowDuration
        level == 2 -> slowDuration + 0.15f
        level == 3 -> slowDuration + 0.40f
        branch == TowerBranch.A -> slowDuration + 1.0f
        else -> slowDuration + 0.80f
    }

    fun chainTargetsAt(level: Int, branch: TowerBranch = TowerBranch.A): Int = when {
        chainCount <= 0 -> 0
        level == 1 -> chainCount
        level == 2 -> chainCount + 1
        level == 3 -> chainCount + 2
        branch == TowerBranch.A -> chainCount + 4 // 5-target Arcane Storm
        else -> 0 // Void Disintegrator focuses all power into a single beam
    }

    fun volleyTargetsAt(level: Int, branch: TowerBranch = TowerBranch.A): Int = when {
        this == ARCHER && level >= MAX_LEVEL && branch == TowerBranch.A -> 3
        this == ARCHER && level >= 3 -> 2
        else -> 1
    }

    fun chillBonusMultiplierAt(level: Int): Float = when {
        !hasChillSynergy -> 1f
        level >= 4 -> 1.35f
        else -> ArenaMapLayout.CHILL_SYNERGY_MULTIPLIER
    }

    fun upgradeCostFrom(level: Int): Int? = when (level) {
        1 -> upgradeToLv2Cost
        2 -> upgradeToLv3Cost
        3 -> upgradeToLv4Cost
        else -> null
    }

    fun totalInvestedAt(level: Int): Int = when (level) {
        1 -> buildCost
        2 -> buildCost + upgradeToLv2Cost
        3 -> buildCost + upgradeToLv2Cost + upgradeToLv3Cost
        else -> buildCost + upgradeToLv2Cost + upgradeToLv3Cost + upgradeToLv4Cost
    }

    fun sellRefundAt(level: Int): Int = (totalInvestedAt(level) * ArenaMapLayout.SELL_REFUND_RATE).toInt()

    companion object {
        const val MAX_LEVEL: Int = 4
    }
}

enum class TroopType(
    val title: String,
    val shortName: String,
    val roleTag: String,
    val description: String,
    val cost: Int,
    val incomeBonus: Int,
    val maxHp: Float,
    val speed: Float,
    val armor: Float,
    val killBounty: Int,
    val castleDamage: Int,
    val sendCooldown: Float,
    val visualRadius: Float,
    val unlockRound: Int,
    val healAmount: Float = 0f,
    val healRadius: Float = 0f,
    val healIntervalSeconds: Float = 0f
) {
    GOBLIN_RAIDER(
        title = "Goblin Raider",
        shortName = "Goblin",
        roleTag = "Eco Swarm",
        description = "Cheap, nimble skirmisher with the best passive-income payback for steady eco scaling.",
        cost = 25,
        incomeBonus = 2,
        maxHp = 48f,
        speed = 0.088f,
        armor = 0f,
        killBounty = 4,
        castleDamage = 1,
        sendCooldown = 1.15f,
        visualRadius = 0.022f,
        unlockRound = 1
    ),
    IRON_FOOTMAN(
        title = "Iron Footman",
        shortName = "Footman",
        roleTag = "Balanced • Armored",
        description = "Disciplined vanguard soldier with iron buckler that pairs steady eco with early lane pressure.",
        cost = 55,
        incomeBonus = 4,
        maxHp = 110f,
        speed = 0.064f,
        armor = 4f,
        killBounty = 8,
        castleDamage = 1,
        sendCooldown = 1.60f,
        visualRadius = 0.026f,
        unlockRound = 1
    ),
    WOLF_RIDER(
        title = "Dire Wolf Rider",
        shortName = "Wolf Rider",
        roleTag = "High Speed",
        description = "Blistering cavalry scout that punishes greedy defenses; moderate eco return for high leak threat.",
        cost = 95,
        incomeBonus = 6,
        maxHp = 130f,
        speed = 0.112f,
        armor = 2f,
        killBounty = 13,
        castleDamage = 1,
        sendCooldown = 2.10f,
        visualRadius = 0.028f,
        unlockRound = 3
    ),
    WAR_CLERIC(
        title = "Battle Cleric",
        shortName = "Cleric",
        roleTag = "Healer • Aura",
        description = "Armored war-priest that pulses radiant healing every 2.4s to mend nearby allied troops and sustain siege pushes.",
        cost = 135,
        incomeBonus = 7,
        maxHp = 240f,
        speed = 0.056f,
        armor = 4f,
        killBounty = 18,
        castleDamage = 2,
        sendCooldown = 2.60f,
        visualRadius = 0.029f,
        unlockRound = 4,
        healAmount = 44f,
        healRadius = 0.16f,
        healIntervalSeconds = 2.4f
    ),
    RUNE_GOLEM(
        title = "Rune Golem",
        shortName = "Golem",
        roleTag = "Heavy Armor",
        description = "Ancient stone colossus resistant to arrows and shells. Heavy frontline tank that absorbs massive fire.",
        cost = 165,
        incomeBonus = 8,
        maxHp = 360f,
        speed = 0.046f,
        armor = 10f,
        killBounty = 22,
        castleDamage = 2,
        sendCooldown = 3.00f,
        visualRadius = 0.034f,
        unlockRound = 5
    ),
    SIEGE_RAM(
        title = "Royal Siege Ram",
        shortName = "Siege Ram",
        roleTag = "Castle Breaker",
        description = "Armored siege engine that absorbs heavy punishment and deals 4 castle damage. Pair with Battle Clerics to breach bastions.",
        cost = 280,
        incomeBonus = 11,
        maxHp = 740f,
        speed = 0.038f,
        armor = 12f,
        killBounty = 36,
        castleDamage = 4,
        sendCooldown = 4.00f,
        visualRadius = 0.040f,
        unlockRound = 7
    ),
    IRON_BEHEMOTH(
        title = "Obsidian Behemoth",
        shortName = "Behemoth",
        roleTag = "Titan • Finisher",
        description = "Colossal late-game dreadnought with 1,500 base HP and 15 armor that shatters maxed defenses and deals 5 gate damage.",
        cost = 460,
        incomeBonus = 15,
        maxHp = 1500f,
        speed = 0.032f,
        armor = 15f,
        killBounty = 60,
        castleDamage = 5,
        sendCooldown = 4.50f,
        visualRadius = 0.044f,
        unlockRound = 10
    );

    val isHealer: Boolean get() = healAmount > 0f
    fun isUnlocked(currentRound: Int): Boolean = maxOf(1, currentRound) >= unlockRound

    /** Summon cooldown speeds up in later rounds (down to 45% in late/overtime rounds) so armies pour out faster. */
    fun sendCooldownForRound(currentRound: Int): Float {
        val r = (maxOf(1, currentRound) - 1)
        val scale = (1f - r * 0.035f).coerceAtLeast(0.45f)
        return (sendCooldown * scale).coerceAtLeast(0.40f)
    }
}

data class RoundWaveSpec(
    val roundNumber: Int,
    val title: String,
    val troops: List<TroopType>,
    val hpMultiplier: Float,
    val spawnIntervalSeconds: Float,
    val isOvertime: Boolean = false,
    val hasBoss: Boolean = false
)

object GameCatalog {

    /**
     * Round-scaled HP multiplier for summoned attackers:
     * - Gentle early/mid curve (R1..R10: +5.5%/round) so matches comfortably pass 5 minutes.
     * - Decisive late-game ramp (R11..R15: +16%/round, R16+: +28%/round) so summoned siege
     *   pushes can break maxed Lv.4 specialized defenses instead of stalling into endless matches.
     */
    fun summonedHpMultiplier(currentRound: Int): Float {
        val r = maxOf(1, currentRound)
        return when {
            r <= 10 -> 1f + (r - 1) * 0.055f
            r <= 15 -> 1.495f + (r - 10) * 0.16f
            else -> 2.295f + (r - 15) * 0.28f
        }
    }

    /**
     * Mirrored automatic round waves tuned for 5+ minute strategic duels:
     * - Standard waves apply steady, manageable pressure so summoned attackers remain the decisive 1v1 lever.
     * - Spawn cadence accelerates smoothly in later rounds so action stays crisp and intense.
     * - A crowned Boss Champion leads the wave strictly every 5 waves (R5, R10, R15, R20, ...).
     */
    fun roundWaveSpec(roundNumber: Int): RoundWaveSpec {
        val round = roundNumber.coerceAtLeast(1)
        return when (round) {
            1 -> RoundWaveSpec(
                roundNumber = 1,
                title = "Scouting Party",
                troops = listOf(
                    TroopType.GOBLIN_RAIDER,
                    TroopType.GOBLIN_RAIDER,
                    TroopType.GOBLIN_RAIDER
                ),
                hpMultiplier = 0.80f,
                spawnIntervalSeconds = 0.95f
            )

            2 -> RoundWaveSpec(
                roundNumber = 2,
                title = "Border Skirmish",
                troops = listOf(
                    TroopType.GOBLIN_RAIDER,
                    TroopType.GOBLIN_RAIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.GOBLIN_RAIDER
                ),
                hpMultiplier = 0.85f,
                spawnIntervalSeconds = 0.88f
            )

            3 -> RoundWaveSpec(
                roundNumber = 3,
                title = "Vanguard March",
                troops = listOf(
                    TroopType.IRON_FOOTMAN,
                    TroopType.GOBLIN_RAIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.GOBLIN_RAIDER
                ),
                hpMultiplier = 0.90f,
                spawnIntervalSeconds = 0.82f
            )

            4 -> RoundWaveSpec(
                roundNumber = 4,
                title = "Fang & Steel",
                troops = listOf(
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 0.95f,
                spawnIntervalSeconds = 0.76f
            )

            5 -> RoundWaveSpec(
                roundNumber = 5,
                title = "Iron Champion",
                troops = listOf(
                    TroopType.IRON_FOOTMAN,
                    TroopType.WAR_CLERIC,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER,
                    TroopType.GOBLIN_RAIDER
                ),
                hpMultiplier = 1.00f,
                spawnIntervalSeconds = 0.72f,
                hasBoss = true
            )

            6 -> RoundWaveSpec(
                roundNumber = 6,
                title = "Howling Pack",
                troops = listOf(
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.04f,
                spawnIntervalSeconds = 0.68f
            )

            7 -> RoundWaveSpec(
                roundNumber = 7,
                title = "Shield & Staff",
                troops = listOf(
                    TroopType.IRON_FOOTMAN,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.08f,
                spawnIntervalSeconds = 0.64f
            )

            8 -> RoundWaveSpec(
                roundNumber = 8,
                title = "Stone Vanguard",
                troops = listOf(
                    TroopType.RUNE_GOLEM,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.12f,
                spawnIntervalSeconds = 0.62f
            )

            9 -> RoundWaveSpec(
                roundNumber = 9,
                title = "Iron Phalanx",
                troops = listOf(
                    TroopType.RUNE_GOLEM,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.16f,
                spawnIntervalSeconds = 0.58f
            )

            10 -> RoundWaveSpec(
                roundNumber = 10,
                title = "Runic Colossus",
                troops = listOf(
                    TroopType.RUNE_GOLEM,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.22f,
                spawnIntervalSeconds = 0.56f,
                hasBoss = true
            )

            11 -> RoundWaveSpec(
                roundNumber = 11,
                title = "Cavalry Raid",
                troops = listOf(
                    TroopType.WOLF_RIDER,
                    TroopType.RUNE_GOLEM,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN
                ),
                hpMultiplier = 1.28f,
                spawnIntervalSeconds = 0.52f
            )

            12 -> RoundWaveSpec(
                roundNumber = 12,
                title = "Twin Colossi",
                troops = listOf(
                    TroopType.RUNE_GOLEM,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.RUNE_GOLEM,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.34f,
                spawnIntervalSeconds = 0.50f
            )

            13 -> RoundWaveSpec(
                roundNumber = 13,
                title = "Battering Host",
                troops = listOf(
                    TroopType.SIEGE_RAM,
                    TroopType.RUNE_GOLEM,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.IRON_FOOTMAN,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.40f,
                spawnIntervalSeconds = 0.46f
            )

            14 -> RoundWaveSpec(
                roundNumber = 14,
                title = "Siege Convoy",
                troops = listOf(
                    TroopType.SIEGE_RAM,
                    TroopType.RUNE_GOLEM,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER,
                    TroopType.RUNE_GOLEM,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.48f,
                spawnIntervalSeconds = 0.44f
            )

            15 -> RoundWaveSpec(
                roundNumber = 15,
                title = "Sovereign Siegebreaker",
                troops = listOf(
                    TroopType.SIEGE_RAM,
                    TroopType.WAR_CLERIC,
                    TroopType.RUNE_GOLEM,
                    TroopType.WOLF_RIDER,
                    TroopType.WAR_CLERIC,
                    TroopType.WOLF_RIDER
                ),
                hpMultiplier = 1.56f,
                spawnIntervalSeconds = 0.42f,
                hasBoss = true
            )

            else -> {
                val overtimeTier = round - 15
                val isBossRound = round % 5 == 0
                val behemothCount = (if (isBossRound) 1 else (overtimeTier / 3)).coerceAtMost(3)
                val ramCount = (1 + (overtimeTier / 3)).coerceAtMost(3)
                val clericCount = (1 + (overtimeTier / 4)).coerceAtMost(2)
                val golemCount = (1 + ((overtimeTier + 1) / 2)).coerceAtMost(3)
                val wolfCount = (2 + (overtimeTier / 2)).coerceAtMost(4)
                val troops = buildList {
                    if (isBossRound) {
                        add(TroopType.IRON_BEHEMOTH)
                    }
                    val remainingBehemoths = (behemothCount - if (isBossRound) 1 else 0).coerceAtLeast(0)
                    val maxGroups = maxOf(remainingBehemoths, ramCount, clericCount, golemCount, wolfCount)
                    for (i in 0 until maxGroups) {
                        if (i < remainingBehemoths) add(TroopType.IRON_BEHEMOTH)
                        if (i < ramCount) add(TroopType.SIEGE_RAM)
                        if (i < clericCount) add(TroopType.WAR_CLERIC)
                        if (i < golemCount) add(TroopType.RUNE_GOLEM)
                        if (i < wolfCount) add(TroopType.WOLF_RIDER)
                    }
                }
                RoundWaveSpec(
                    roundNumber = round,
                    title = if (isBossRound) "Overtime Titan #$overtimeTier" else "Overtime Surge #$overtimeTier",
                    troops = troops,
                    hpMultiplier = 1.70f + overtimeTier * 0.24f,
                    spawnIntervalSeconds = (0.40f - (overtimeTier - 1) * 0.025f).coerceAtLeast(0.22f),
                    isOvertime = true,
                    hasBoss = isBossRound
                )
            }
        }
    }
}

enum class AiDifficulty(
    val tierLabel: String,
    val commanderName: String,
    val commanderTitle: String,
    val strategySummary: String,
    @DrawableRes val avatarRes: Int,
    val decisionIntervalSeconds: Float,
    val ecoPreference: Float,
    val startingGold: Int,
    val startingIncome: Int,
    val upgradeThreshold: Float
) {
    EASY(
        tierLabel = "Squire",
        commanderName = "Squire Cedric",
        commanderTitle = "Recruit of the Red Watch",
        strategySummary = "Builds basic watchtowers at a measured pace and sends small raiding bands.",
        avatarRes = R.drawable.img_commander_squire_1796778058910,
        decisionIntervalSeconds = 2.6f,
        ecoPreference = 0.42f,
        startingGold = 105,
        startingIncome = 11,
        upgradeThreshold = 0.25f
    ),
    MEDIUM(
        tierLabel = "Knight",
        commanderName = "Dame Valerie",
        commanderTitle = "Tactician of the Crimson Keep",
        strategySummary = "Balances eco growth with Frost and Arcane synergies, reinforcing whenever pressured.",
        avatarRes = R.drawable.img_commander_knight_1796778059540,
        decisionIntervalSeconds = 1.65f,
        ecoPreference = 0.56f,
        startingGold = 115,
        startingIncome = 12,
        upgradeThreshold = 0.48f
    ),
    HARD(
        tierLabel = "Warlord",
        commanderName = "Warlord Malakor",
        commanderTitle = "Sovereign of the Iron Spire",
        strategySummary = "Aggressively scales passive income, pairs Frost with Bombard, and launches Siege Ram pushes.",
        avatarRes = R.drawable.img_commander_warlord_1796778060416,
        decisionIntervalSeconds = 1.05f,
        ecoPreference = 0.68f,
        startingGold = 130,
        startingIncome = 14,
        upgradeThreshold = 0.65f
    ),
    SOVEREIGN(
        tierLabel = "Sovereign",
        commanderName = "Emperor Vaelen",
        commanderTitle = "Grand Architect of the Obsidian Throne",
        strategySummary = "Apex grandmaster combining Frost, Pyre armor-melt, Lv.4 upgrades, and War Cry Siege Ram pushes.",
        avatarRes = R.drawable.img_commander_warlord_1796778060416,
        decisionIntervalSeconds = 0.78f,
        ecoPreference = 0.74f,
        startingGold = 145,
        startingIncome = 16,
        upgradeThreshold = 0.75f
    )
}
