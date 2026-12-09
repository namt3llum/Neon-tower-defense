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
import com.example.game.model.MatchOutcome
import com.example.game.model.MatchSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
  fun `bastion database migration 1 to 2 preserves records and supports telemetry`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_test_${System.nanoTime()}.db"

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

    // 2. Re-open with Room v2 and MIGRATION_1_2
    val roomDb = Room.databaseBuilder(context, BastionDatabase::class.java, dbName)
      .addMigrations(BastionDatabase.MIGRATION_1_2)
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

      val legacyVictory = migrated.first { it.id == 1L }
      assertEquals(MatchOutcome.VICTORY, legacyVictory.outcome)

      // 3. Record a new DRAW match with full telemetry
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
          playerTroopsKilled = 44
        )
      )

      val updated = repo.allRecords.first()
      assertEquals(3, updated.size)
      val drawRec = updated.first()
      assertEquals(MatchOutcome.DRAW, drawRec.outcome)
      assertEquals(9, drawRec.roundsReached)
      assertEquals(640, drawRec.passiveGoldEarned)
      assertEquals(310, drawRec.bountyGoldEarned)

      val stats = repo.careerStats.first()
      assertEquals(3, stats.totalMatches)
      assertEquals(1, stats.wins)
      assertEquals(1, stats.draws)
      assertEquals(1, stats.losses)
      assertEquals(0, stats.currentWinStreak)
      assertEquals(1, stats.bestWinStreak)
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
}
