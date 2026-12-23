/*
 * Copyright 2026 SheepiesLab
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.sheepieslab.journallauncher

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sheepieslab.journallauncher.data.local.JournalLauncherDatabase
import com.sheepieslab.journallauncher.data.repository.JournalCommand
import com.sheepieslab.journallauncher.data.repository.RoomJournalCommandHandler
import com.sheepieslab.journallauncher.data.repository.RoomJournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.SingleThreadJournalCommandQueue
import com.sheepieslab.journallauncher.data.repository.TransactionRunner
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.Callable

@RunWith(AndroidJUnit4::class)
class JournalEntryDaoTest {

    private lateinit var db: JournalLauncherDatabase
    private lateinit var queries: RoomJournalQueryRepository
    private lateinit var commandQueue: SingleThreadJournalCommandQueue

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, JournalLauncherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        queries = RoomJournalQueryRepository(db.journalReadDao())
        commandQueue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = db.journalWriteDao(),
                transactionRunner = object : TransactionRunner {
                    override fun <R> runInTransaction(block: () -> R): R =
                        db.runInTransaction(Callable { block() })
                },
                assertWriterThread = assertWriterThread
            )
        }
    }

    @After
    fun closeDb() {
        commandQueue.close()
        db.close()
    }

    @Test
    fun upsertSearchByAppLabelAndCascadeDelete() = runTest {
        val slack = LinkedApp(0L, "com.slack", "Main", 0L, "Slack", 0)
        val created = commandQueue.dispatch(
            JournalCommand.AddEntry(
                logDate = LocalDate.of(2026, 12, 22),
                type = BulletType.TASK,
                content = "Review architecture RFC",
                isPriority = true,
                linkedApps = listOf(slack)
            )
        )

        val dayResults = queries.observeEntriesForDate(LocalDate.of(2026, 12, 22)).first()
        assertEquals(1, dayResults.size)
        assertEquals("Slack", dayResults.single().linkedApps.single().cachedLabel)

        assertEquals(listOf(created.id), queries.searchEntries("Slack").first().map { it.id })
        assertEquals(listOf(created.id), queries.searchEntries("RFC").first().map { it.id })

        commandQueue.dispatch(JournalCommand.DeleteEntry(created.id))
        assertTrue(queries.observeEntriesForDate(LocalDate.of(2026, 12, 22)).first().isEmpty())
        assertTrue(queries.searchEntries("Slack").first().isEmpty())
    }

    @Test
    fun scopeQueriesIsolateDailyMonthlyAndFuturePlacements() = runTest {
        val d22 = LocalDate.of(2026, 12, 22)
        val dec = YearMonth.of(2026, 12)
        val daily = commandQueue.dispatch(
            JournalCommand.AddEntry(d22, BulletType.TASK, "Daily task", logScope = LogScope.DAILY, yearMonth = dec)
        )
        val monthly = commandQueue.dispatch(
            JournalCommand.AddEntry(
                d22,
                BulletType.EVENT,
                "Monthly milestone",
                logScope = LogScope.MONTHLY,
                yearMonth = dec,
                hasSpecificDay = true
            )
        )
        val future = commandQueue.dispatch(
            JournalCommand.AddEntry(
                d22,
                BulletType.TASK,
                "Future item",
                logScope = LogScope.FUTURE,
                yearMonth = dec,
                hasSpecificDay = false
            )
        )

        assertEquals(listOf(daily.id), queries.observeEntriesForDate(d22).first().map { it.id })
        assertEquals(listOf(monthly.id), queries.observeMonthlyEntries(dec).first().map { it.id })
        assertEquals(listOf(daily.id), queries.observeDailyEntriesForMonth(dec).first().map { it.id })
        assertEquals(listOf(future.id), queries.observeFutureEntries().first().map { it.id })
        assertEquals(listOf(future.id), queries.observeOpenFutureEntriesUpToMonth(dec).first().map { it.id })
    }

    @Test
    fun carryOverQueryReturnsOnlyActiveOpenDailyTasksBeforeToday() = runTest {
        val yesterday = LocalDate.of(2026, 12, 21)
        val today = LocalDate.of(2026, 12, 22)

        val openY = commandQueue.dispatch(
            JournalCommand.AddEntry(yesterday, BulletType.TASK, "Unfinished", logScope = LogScope.DAILY)
        )
        val movedY = commandQueue.dispatch(
            JournalCommand.AddEntry(yesterday, BulletType.TASK, "Already moved", logScope = LogScope.DAILY)
        )
        commandQueue.dispatch(
            JournalCommand.MoveEntry(movedY.id, MoveDestination.Daily(today), MoveMode.MIGRATE)
        )
        commandQueue.dispatch(
            JournalCommand.AddEntry(yesterday, BulletType.TASK, "Monthly", logScope = LogScope.MONTHLY)
        )
        val doneY = commandQueue.dispatch(
            JournalCommand.AddEntry(yesterday, BulletType.TASK, "Done", logScope = LogScope.DAILY)
        )
        commandQueue.dispatch(JournalCommand.ToggleTaskCompletion(doneY.id))

        val carryOver = queries.observeCarryOverTasks(today).first()
        assertEquals(listOf(openY.id), carryOver.map { it.id })
    }

    @Test
    fun crossScopeMoveReusesOneEntryUpdatesDetailsLiveAndSearchesOnce() = runTest {
        val jan = YearMonth.of(2027, 1)
        val d4 = LocalDate.of(2027, 1, 4)
        val slack = LinkedApp(0L, "com.slack", "com.slack.MainActivity", 0L, "Slack", 0)

        val created = commandQueue.dispatch(
            JournalCommand.AddEntry(
                logDate = jan.atDay(1),
                yearMonth = jan,
                logScope = LogScope.FUTURE,
                hasSpecificDay = false,
                type = BulletType.TASK,
                content = "Draft launch post",
                details = "- [ ] Outline\n- [ ] Publish",
                isPriority = true,
                linkedApps = listOf(slack)
            )
        )

        val r1 = commandQueue.dispatch(
            JournalCommand.MoveEntry(created.id, MoveDestination.MonthlyTask(jan), MoveMode.MIGRATE)
        )!!
        val r2 = commandQueue.dispatch(
            JournalCommand.MoveEntry(created.id, MoveDestination.Daily(d4), MoveMode.MIGRATE)
        )!!

        // Still strictly ONE canonical row in journal_entries!
        assertEquals(1, queries.getAllEntries().size)
        // Self-move returns null.
        assertNull(
            commandQueue.dispatch(
                JournalCommand.MoveEntry(created.id, MoveDestination.Daily(d4), MoveMode.MIGRATE)
            )
        )

        // Search returns ONLY 1 result (at active placement).
        val search = queries.searchEntries("Draft launch").first()
        assertEquals(1, search.size)
        assertEquals(r2.newActive.id, search.single().placementId)
        assertEquals(LogScope.DAILY, search.single().logScope)

        // Updating canonical details reflects on ALL 3 placements immediately.
        commandQueue.dispatch(JournalCommand.UpdateDetails(created.id, "- [x] Outline\n- [x] Publish"))
        assertEquals("- [x] Outline\n- [x] Publish", queries.getPlacementById(r1.previousActive.id)?.details)
        assertEquals("- [x] Outline\n- [x] Publish", queries.getPlacementById(r1.newActive.id)?.details)
        assertEquals("- [x] Outline\n- [x] Publish", queries.getPlacementById(r2.newActive.id)?.details)

        // Toggling completion updates lineage record canonical status for all placements.
        commandQueue.dispatch(JournalCommand.ToggleTaskCompletion(created.id))
        val records = queries.observeLineageRecords().first()
        assertEquals(3, records.size)
        assertTrue(records.all { it.entryId == created.id })
        assertTrue(records.all { it.canonicalStatus == TaskStatus.COMPLETED })
        assertFalse(records.first { it.placementId == r1.previousActive.id }.isActive)

        // Removing historical placement keeps active entry intact.
        assertNotNull(commandQueue.dispatch(JournalCommand.RemoveHistoricalPlacement(r1.previousActive.id)))
        assertEquals(1, queries.getAllEntries().size)
        assertEquals(2, queries.observeLineageRecords().first().size)
        // Active placement cannot be removed via removeHistoricalPlacement.
        assertNull(commandQueue.dispatch(JournalCommand.RemoveHistoricalPlacement(r2.newActive.id)))
    }

    @Test
    fun migrateOpenDailyTasksBeforeDateMovesOnlyOpenPastDailyTasksInOrder() = runTest {
        val dec20 = LocalDate.of(2026, 12, 20)
        val dec22 = LocalDate.of(2026, 12, 22)
        val dec23 = LocalDate.of(2026, 12, 23)
        val dec24 = LocalDate.of(2026, 12, 24)
        val decYm = YearMonth.of(2026, 12)
        val janYm = YearMonth.of(2027, 1)

        val oldOpen = commandQueue.dispatch(JournalCommand.AddEntry(dec20, BulletType.TASK, "Old open"))
        val prevOpen1 = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.TASK, "Prev open 1"))
        val prevOpen2 = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.TASK, "Prev open 2"))
        val done = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.TASK, "Done"))
        commandQueue.dispatch(JournalCommand.ToggleTaskCompletion(done.id))
        val cancelled = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.TASK, "Cancelled"))
        commandQueue.dispatch(JournalCommand.SetEntryStatus(cancelled.id, TaskStatus.CANCELLED))
        val event = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.EVENT, "Event"))
        val note = commandQueue.dispatch(JournalCommand.AddEntry(dec22, BulletType.NOTE, "Note"))
        val monthly = commandQueue.dispatch(
            JournalCommand.AddEntry(
                decYm.atDay(1), BulletType.TASK, "Monthly",
                logScope = LogScope.MONTHLY, yearMonth = decYm, hasSpecificDay = false
            )
        )
        val future = commandQueue.dispatch(
            JournalCommand.AddEntry(
                janYm.atDay(1), BulletType.TASK, "Future",
                logScope = LogScope.FUTURE, yearMonth = janYm, hasSpecificDay = false
            )
        )
        val futureDaily = commandQueue.dispatch(JournalCommand.AddEntry(dec24, BulletType.TASK, "Future daily"))

        val moved = commandQueue.dispatch(JournalCommand.MigrateOpenDailyTasksBeforeDate(dec23))
        assertEquals(listOf(oldOpen.id, prevOpen1.id, prevOpen2.id), moved.map { it.entryId })

        val dec23Entries = queries.observeEntriesForDate(dec23).first()
        assertEquals(listOf(oldOpen.id, prevOpen1.id, prevOpen2.id), dec23Entries.map { it.id })
        assertTrue(dec23Entries.all { it.isActivePlacement && it.canonicalStatus == TaskStatus.OPEN })

        assertEquals(dec22, queries.getEntryById(done.id)!!.logDate)
        assertEquals(dec22, queries.getEntryById(cancelled.id)!!.logDate)
        assertEquals(dec22, queries.getEntryById(event.id)!!.logDate)
        assertEquals(dec22, queries.getEntryById(note.id)!!.logDate)
        assertEquals(LogScope.MONTHLY, queries.getEntryById(monthly.id)!!.logScope)
        assertEquals(LogScope.FUTURE, queries.getEntryById(future.id)!!.logScope)
        assertEquals(dec24, queries.getEntryById(futureDaily.id)!!.logDate)

        // Idempotent second call.
        assertTrue(commandQueue.dispatch(JournalCommand.MigrateOpenDailyTasksBeforeDate(dec23)).isEmpty())
    }
}
