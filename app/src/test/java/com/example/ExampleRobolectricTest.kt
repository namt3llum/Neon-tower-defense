package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.BastionDatabase
import com.example.data.MatchRecordEntity
import com.example.data.MatchRepository
import com.example.game.model.AiDifficulty
import com.example.game.model.BattleMap
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Bastion Duel", appName)
  }

  @Test
  fun `bastion database migration 1 to 2 to 3 preserves records and supports map telemetry`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_1_2_3_test_${System.nanoTime()}.db"

    // 1. Create a v1 schema database directly and seed two legacy rows (1 victory, 1 defeat)
    val helper = FrameworkSQLiteOpenHelperFactory().create(
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : SupportSQLiteOpenHelper.Callback(1) {
          override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `match_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `difficultyName` TEXT NOT NULL,
                `isVictory` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `playerRemainingHp` INTEGER NOT NULL,
                `peakIncome` INTEGER NOT NULL,
                `troopsSummoned` INTEGER NOT NULL,
                `towersBuilt` INTEGER NOT NULL,
                `playedAtMillis` INTEGER NOT NULL
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              INSERT INTO match_records
                (id, difficultyName, isVictory, durationSeconds, playerRemainingHp, peakIncome, troopsSummoned, towersBuilt, playedAtMillis)
              VALUES
                (1, 'EASY', 1, 120, 18, 48, 8, 4, 1000),
                (2, 'MEDIUM', 0, 195, 0, 64, 11, 5, 2000)
              """.trimIndent()
            )
          }

          override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )
    helper.writableDatabase.close()

    // 2. Re-open with Room v3 applying MIGRATION_1_2 + MIGRATION_2_3
    val roomDb = Room.databaseBuilder(context, BastionDatabase::class.java, dbName)
      .addMigrations(BastionDatabase.MIGRATION_1_2, BastionDatabase.MIGRATION_2_3)
      .allowMainThreadQueries()
      .build()

    try {
      val repo = MatchRepository(roomDb.matchRecordDao())
      val migrated = repo.allRecords.first()
      assertEquals(2, migrated.size)

      val legacyDefeat = migrated.first { it.id == 2L }
      assertEquals(MatchOutcome.DEFEAT, legacyDefeat.outcome)
      assertEquals(1, legacyDefeat.roundsReached)
      assertEquals(0, legacyDefeat.passiveGoldEarned)
      assertEquals(0, legacyDefeat.bountyGoldEarned)
      assertEquals(BattleMap.KINGSROAD_CROSSING, legacyDefeat.map)
      assertEquals(BattleMap.KINGSROAD_CROSSING.name, legacyDefeat.mapName)

      val legacyVictory = migrated.first { it.id == 1L }
      assertEquals(MatchOutcome.VICTORY, legacyVictory.outcome)
      assertEquals(BattleMap.KINGSROAD_CROSSING, legacyVictory.map)

      // 3. Record a new DRAW match on Twin Switchback with full telemetry
      repo.recordMatch(
        MatchSummary(
          difficulty = AiDifficulty.HARD,
          outcome = MatchOutcome.DRAW,
          durationSeconds = 260,
          roundsReached = 9,
          playerRemainingHp = 0,
          rivalRemainingHp = 0,
          playerPeakIncome = 112,
          playerTroopsSent = 22,
          playerTowersBuilt = 7,
          playerPassiveGold = 640,
          playerBountyGold = 310,
          playerTroopsKilled = 44,
          map = BattleMap.TWIN_SWITCHBACK
        )
      )

      val updated = repo.allRecords.first()
      assertEquals(3, updated.size)
      val drawRec = updated.first()
      assertEquals(MatchOutcome.DRAW, drawRec.outcome)
      assertEquals(9, drawRec.roundsReached)
      assertEquals(640, drawRec.passiveGoldEarned)
      assertEquals(310, drawRec.bountyGoldEarned)
      assertEquals(BattleMap.TWIN_SWITCHBACK, drawRec.map)
      assertEquals(BattleMap.TWIN_SWITCHBACK.name, drawRec.mapName)

      val stats = repo.careerStats.first()
      assertEquals(3, stats.totalMatches)
      assertEquals(1, stats.wins)
      assertEquals(1, stats.draws)
      assertEquals(1, stats.losses)
      assertEquals(0, stats.currentWinStreak)
      assertEquals(1, stats.bestWinStreak)

      val medalMap = stats.medals.associateBy { it.id }
      assertEquals(7, medalMap.size)
      assertTrue(medalMap.getValue(MatchRepository.MEDAL_FIRST_VICTORY).unlocked)
      assertFalse(medalMap.getValue(MatchRepository.MEDAL_FLAWLESS_BASTION).unlocked)
      assertTrue(medalMap.getValue(MatchRepository.MEDAL_ECO_BARON).unlocked)
      assertFalse(medalMap.getValue(MatchRepository.MEDAL_OVERTIME_VICTOR).unlocked)
      assertFalse(medalMap.getValue(MatchRepository.MEDAL_WARLORD_SLAYER).unlocked)
      assertFalse(medalMap.getValue(MatchRepository.MEDAL_SOVEREIGN_BANE).unlocked)
      assertFalse(medalMap.getValue(MatchRepository.MEDAL_MASTER_CARTOGRAPHER).unlocked)
    } finally {
      roomDb.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `bastion database migration 2 to 3 defaults mapName and persists new maps`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_2_3_test_${System.nanoTime()}.db"

    // 1. Seed a v2 schema database directly (matching v1.2.0 installs)
    val helper = FrameworkSQLiteOpenHelperFactory().create(
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : SupportSQLiteOpenHelper.Callback(2) {
          override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `match_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `difficultyName` TEXT NOT NULL,
                `isVictory` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `playerRemainingHp` INTEGER NOT NULL,
                `peakIncome` INTEGER NOT NULL,
                `troopsSummoned` INTEGER NOT NULL,
                `towersBuilt` INTEGER NOT NULL,
                `playedAtMillis` INTEGER NOT NULL,
                `outcomeName` TEXT NOT NULL,
                `roundsReached` INTEGER NOT NULL,
                `passiveGoldEarned` INTEGER NOT NULL,
                `bountyGoldEarned` INTEGER NOT NULL
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              INSERT INTO match_records
                (id, difficultyName, isVictory, durationSeconds, playerRemainingHp, peakIncome, troopsSummoned, towersBuilt, playedAtMillis, outcomeName, roundsReached, passiveGoldEarned, bountyGoldEarned)
              VALUES
                (1, 'HARD', 1, 240, 20, 96, 15, 6, 5000, 'VICTORY', 11, 520, 280)
              """.trimIndent()
            )
          }

          override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )
    helper.writableDatabase.close()

    // 2. Upgrade directly v2 -> v3 with MIGRATION_2_3
    val roomDb = Room.databaseBuilder(context, BastionDatabase::class.java, dbName)
      .addMigrations(BastionDatabase.MIGRATION_1_2, BastionDatabase.MIGRATION_2_3)
      .allowMainThreadQueries()
      .build()

    try {
      val repo = MatchRepository(roomDb.matchRecordDao())
      val migrated = repo.allRecords.first()
      assertEquals(1, migrated.size)
      assertEquals(BattleMap.KINGSROAD_CROSSING, migrated.first().map)
      assertEquals(11, migrated.first().roundsReached)

      repo.recordMatch(
        MatchSummary(
          difficulty = AiDifficulty.MEDIUM,
          outcome = MatchOutcome.VICTORY,
          durationSeconds = 185,
          roundsReached = 7,
          playerRemainingHp = 16,
          rivalRemainingHp = 0,
          playerPeakIncome = 82,
          playerTroopsSent = 14,
          playerTowersBuilt = 5,
          playerPassiveGold = 410,
          playerBountyGold = 190,
          playerTroopsKilled = 29,
          map = BattleMap.TWIN_SWITCHBACK
        )
      )

      val updated = repo.allRecords.first()
      assertEquals(2, updated.size)
      assertEquals(BattleMap.TWIN_SWITCHBACK, updated.first().map)
      assertEquals(BattleMap.KINGSROAD_CROSSING, updated.last().map)
    } finally {
      roomDb.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `career stats tracks draws accurately and resets win streak`() {
    val records = listOf(
      // Newest first
      MatchRecordEntity(id = 4, difficultyName = "HARD", isVictory = true, outcomeName = MatchOutcome.VICTORY.name, durationSeconds = 180, playerRemainingHp = 10, peakIncome = 90, troopsSummoned = 12, towersBuilt = 6, roundsReached = 8, passiveGoldEarned = 400, bountyGoldEarned = 200),
      MatchRecordEntity(id = 3, difficultyName = "MEDIUM", isVictory = false, outcomeName = MatchOutcome.DRAW.name, durationSeconds = 210, playerRemainingHp = 0, peakIncome = 84, troopsSummoned = 14, towersBuilt = 5, roundsReached = 7, passiveGoldEarned = 360, bountyGoldEarned = 180),
      MatchRecordEntity(id = 2, difficultyName = "EASY", isVictory = true, outcomeName = MatchOutcome.VICTORY.name, durationSeconds = 130, playerRemainingHp = 19, peakIncome = 62, troopsSummoned = 9, towersBuilt = 4, roundsReached = 5, passiveGoldEarned = 220, bountyGoldEarned = 110),
      MatchRecordEntity(id = 1, difficultyName = "EASY", isVictory = true, outcomeName = MatchOutcome.VICTORY.name, durationSeconds = 115, playerRemainingHp = 20, peakIncome = 54, troopsSummoned = 7, towersBuilt = 3, roundsReached = 4, passiveGoldEarned = 180, bountyGoldEarned = 95)
    )

    val stats = MatchRepository.computeStats(records)
    assertEquals(4, stats.totalMatches)
    assertEquals(3, stats.wins)
    assertEquals(1, stats.draws)
    assertEquals(0, stats.losses)
    assertEquals(75, stats.winRatePercent)
    assertEquals(2, stats.bestWinStreak)
    assertEquals(1, stats.currentWinStreak)
  }

  @Test
  fun `career stats computes all 7 campaign medals accurately`() {
    // Empty history -> 7 locked medals
    val emptyStats = MatchRepository.computeStats(emptyList())
    assertEquals(7, emptyStats.medals.size)
    assertTrue(emptyStats.medals.none { it.unlocked })

    // Defeat on Hard in Round 12 with 99 eco unlocks zero medals
    val onlyLossStats = MatchRepository.computeStats(
      listOf(
        MatchRecordEntity(
          id = 1,
          difficultyName = AiDifficulty.HARD.name,
          isVictory = false,
          outcomeName = MatchOutcome.DEFEAT.name,
          durationSeconds = 300,
          playerRemainingHp = 0,
          peakIncome = 99,
          troopsSummoned = 20,
          towersBuilt = 6,
          roundsReached = 12,
          mapName = BattleMap.CITADEL_GAUNTLET.name
        )
      )
    )
    assertTrue(onlyLossStats.medals.none { it.unlocked })

    // Wins across 2 maps + 1 defeat on 3rd map does NOT unlock Master Cartographer
    val partialRecords = listOf(
      MatchRecordEntity(
        id = 3,
        difficultyName = AiDifficulty.EASY.name,
        isVictory = false,
        outcomeName = MatchOutcome.DEFEAT.name,
        durationSeconds = 140,
        playerRemainingHp = 0,
        peakIncome = 104,
        troopsSummoned = 10,
        towersBuilt = 4,
        roundsReached = 6,
        mapName = BattleMap.CITADEL_GAUNTLET.name
      ),
      MatchRecordEntity(
        id = 2,
        difficultyName = AiDifficulty.MEDIUM.name,
        isVictory = true,
        outcomeName = MatchOutcome.VICTORY.name,
        durationSeconds = 210,
        playerRemainingHp = com.example.game.model.ArenaMapLayout.STARTING_CASTLE_HP,
        peakIncome = 88,
        troopsSummoned = 14,
        towersBuilt = 5,
        roundsReached = 8,
        mapName = BattleMap.TWIN_SWITCHBACK.name
      ),
      MatchRecordEntity(
        id = 1,
        difficultyName = AiDifficulty.EASY.name,
        isVictory = true,
        outcomeName = MatchOutcome.VICTORY.name,
        durationSeconds = 135,
        playerRemainingHp = com.example.game.model.ArenaMapLayout.STARTING_CASTLE_HP - 1,
        peakIncome = 64,
        troopsSummoned = 9,
        towersBuilt = 4,
        roundsReached = 5,
        mapName = BattleMap.KINGSROAD_CROSSING.name
      )
    )
    val partialMedals = MatchRepository.computeStats(partialRecords).medals.associateBy { it.id }
    assertTrue(partialMedals.getValue(MatchRepository.MEDAL_FIRST_VICTORY).unlocked)
    assertTrue(partialMedals.getValue(MatchRepository.MEDAL_FLAWLESS_BASTION).unlocked)
    assertTrue(partialMedals.getValue(MatchRepository.MEDAL_ECO_BARON).unlocked)
    assertFalse(partialMedals.getValue(MatchRepository.MEDAL_OVERTIME_VICTOR).unlocked)
    assertFalse(partialMedals.getValue(MatchRepository.MEDAL_WARLORD_SLAYER).unlocked)
    assertFalse(partialMedals.getValue(MatchRepository.MEDAL_SOVEREIGN_BANE).unlocked)
    assertFalse(partialMedals.getValue(MatchRepository.MEDAL_MASTER_CARTOGRAPHER).unlocked)

    // Adding an Overtime Sovereign victory on Citadel Gauntlet unlocks all 7 medals (including Warlord Slayer & Sovereign's Bane)
    val allUnlockedRecords = listOf(
      MatchRecordEntity(
        id = 4,
        difficultyName = AiDifficulty.SOVEREIGN.name,
        isVictory = true,
        outcomeName = MatchOutcome.VICTORY.name,
        durationSeconds = 385,
        playerRemainingHp = 12,
        peakIncome = 118,
        troopsSummoned = 24,
        towersBuilt = 8,
        roundsReached = 16,
        mapName = BattleMap.CITADEL_GAUNTLET.name
      )
    ) + partialRecords

    val fullStats = MatchRepository.computeStats(allUnlockedRecords)
    assertEquals(7, fullStats.medals.size)
    assertTrue(fullStats.medals.all { it.unlocked })
  }
}
