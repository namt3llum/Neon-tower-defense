package com.example.game.model

import androidx.annotation.DrawableRes
import com.example.R

enum class Side {
    PLAYER,
    RIVAL
}

enum class TargetingMode(val label: String) {
    FIRST("First"),
    STRONGEST("Strongest"),
    FASTEST("Fastest");

    fun next(): TargetingMode = entries[(ordinal + 1) % entries.size]
}

enum class TowerType(
    val title: String,
    val shortName: String,
    val roleTag: String,
    val description: String,
    val buildCost: Int,
    val upgradeToLv2Cost: Int,
    val upgradeToLv3Cost: Int,
    val baseDamage: Float,
    val baseRange: Float,
    val baseFireInterval: Float,
    val splashRadius: Float = 0f,
    val slowFactor: Float = 1f,
    val slowDuration: Float = 0f,
    val chainCount: Int = 0,
    val armorPiercing: Boolean = false
) {
    ARCHER(
        title = "Archer Spire",
        shortName = "Archer",
        roleTag = "Rapid Precision",
        description = "Long-range watchtower firing swift arrows to shred swarms and fast raiders.",
        buildCost = 50,
        upgradeToLv2Cost = 65,
        upgradeToLv3Cost = 105,
        baseDamage = 15f,
        baseRange = 0.30f,
        baseFireInterval = 0.56f
    ),
    ARCANE(
        title = "Arcane Spire",
        shortName = "Arcane",
        roleTag = "Armor Pierce • Chain",
        description = "Channels violet runic bolts that ignore armor and arc to a nearby second enemy.",
        buildCost = 85,
        upgradeToLv2Cost = 95,
        upgradeToLv3Cost = 145,
        baseDamage = 26f,
        baseRange = 0.27f,
        baseFireInterval = 0.95f,
        chainCount = 1,
        armorPiercing = true
    ),
    FROST(
        title = "Frost Obelisk",
        shortName = "Frost",
        roleTag = "AoE Chill • Control",
        description = "Emits freezing pulses that slow every enemy in range, multiplying nearby tower DPS.",
        buildCost = 75,
        upgradeToLv2Cost = 85,
        upgradeToLv3Cost = 125,
        baseDamage = 12f,
        baseRange = 0.24f,
        baseFireInterval = 1.20f,
        splashRadius = 0.14f,
        slowFactor = 0.62f,
        slowDuration = 2.4f,
        armorPiercing = true
    ),
    BOMBARD(
        title = "Bombard Cannon",
        shortName = "Bombard",
        roleTag = "Heavy Splash",
        description = "Lobs black-powder siege shells that explode on impact, devastating clustered waves.",
        buildCost = 110,
        upgradeToLv2Cost = 120,
        upgradeToLv3Cost = 175,
        baseDamage = 44f,
        baseRange = 0.28f,
        baseFireInterval = 1.55f,
        splashRadius = 0.115f
    );

    fun damageAt(level: Int): Float = when (level) {
        1 -> baseDamage
        2 -> baseDamage * 1.55f
        else -> baseDamage * 2.35f
    }

    fun rangeAt(level: Int): Float = when (level) {
        1 -> baseRange
        2 -> baseRange * 1.10f
        else -> baseRange * 1.22f
    }

    fun fireIntervalAt(level: Int): Float = when (level) {
        1 -> baseFireInterval
        2 -> baseFireInterval * 0.88f
        else -> baseFireInterval * 0.76f
    }

    fun slowFactorAt(level: Int): Float = when {
        slowFactor >= 1f -> 1f
        level == 1 -> slowFactor
        level == 2 -> slowFactor - 0.08f
        else -> slowFactor - 0.15f
    }

    fun chainTargetsAt(level: Int): Int = when {
        chainCount <= 0 -> 0
        level == 1 -> chainCount
        level == 2 -> chainCount + 1
        else -> chainCount + 2
    }

    fun upgradeCostFrom(level: Int): Int? = when (level) {
        1 -> upgradeToLv2Cost
        2 -> upgradeToLv3Cost
        else -> null
    }

    fun totalInvestedAt(level: Int): Int = when (level) {
        1 -> buildCost
        2 -> buildCost + upgradeToLv2Cost
        else -> buildCost + upgradeToLv2Cost + upgradeToLv3Cost
    }

    fun sellRefundAt(level: Int): Int = (totalInvestedAt(level) * 0.70f).toInt()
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
    val visualRadius: Float
) {
    GOBLIN_RAIDER(
        title = "Goblin Raider",
        shortName = "Goblin",
        roleTag = "Eco Swarm",
        description = "Cheap, nimble skirmisher ideal for rapidly building passive income and swarming early lanes.",
        cost = 20,
        incomeBonus = 4,
        maxHp = 48f,
        speed = 0.088f,
        armor = 0f,
        killBounty = 7,
        castleDamage = 1,
        sendCooldown = 0.45f,
        visualRadius = 0.022f
    ),
    IRON_FOOTMAN(
        title = "Iron Footman",
        shortName = "Footman",
        roleTag = "Balanced • Armored",
        description = "Disciplined vanguard soldier with iron buckler that shrugs off light arrow fire.",
        cost = 40,
        incomeBonus = 7,
        maxHp = 105f,
        speed = 0.064f,
        armor = 4f,
        killBounty = 12,
        castleDamage = 1,
        sendCooldown = 0.75f,
        visualRadius = 0.026f
    ),
    WOLF_RIDER(
        title = "Dire Wolf Rider",
        shortName = "Wolf Rider",
        roleTag = "High Speed",
        description = "Blistering cavalry scout that sprints past poorly placed defenses before they can reload.",
        cost = 65,
        incomeBonus = 10,
        maxHp = 120f,
        speed = 0.112f,
        armor = 2f,
        killBounty = 18,
        castleDamage = 1,
        sendCooldown = 1.0f,
        visualRadius = 0.028f
    ),
    RUNE_GOLEM(
        title = "Rune Golem",
        shortName = "Golem",
        roleTag = "Heavy Armor",
        description = "Ancient stone colossus resistant to arrows and shells. Demands Arcane magic to topple.",
        cost = 110,
        incomeBonus = 16,
        maxHp = 290f,
        speed = 0.046f,
        armor = 10f,
        killBounty = 30,
        castleDamage = 2,
        sendCooldown = 1.5f,
        visualRadius = 0.034f
    ),
    SIEGE_RAM(
        title = "Royal Siege Ram",
        shortName = "Siege Ram",
        roleTag = "Castle Breaker",
        description = "Reinforced war engine that absorbs tremendous punishment and deals 4 damage to castle gates.",
        cost = 180,
        incomeBonus = 25,
        maxHp = 560f,
        speed = 0.038f,
        armor = 12f,
        killBounty = 52,
        castleDamage = 4,
        sendCooldown = 2.4f,
        visualRadius = 0.040f
    )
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
        startingGold = 150,
        startingIncome = 18,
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
        startingGold = 170,
        startingIncome = 21,
        upgradeThreshold = 0.48f
    ),
    HARD(
        tierLabel = "Warlord",
        commanderName = "Warlord Malakor",
        commanderTitle = "Sovereign of the Iron Spire",
        strategySummary = "Aggressively snowballs passive income, pairs Frost with Bombard, and launches Siege Ram pushes.",
        avatarRes = R.drawable.img_commander_warlord_1796778060416,
        decisionIntervalSeconds = 1.05f,
        ecoPreference = 0.68f,
        startingGold = 195,
        startingIncome = 24,
        upgradeThreshold = 0.65f
    )
}
