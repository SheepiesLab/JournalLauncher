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

import android.app.PendingIntent
import android.os.CancellationSignal
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import com.sheepieslab.journallauncher.appfunctions.BaseJournalLauncherAppFunctionService
import com.sheepieslab.journallauncher.appfunctions.SetNullableLocalTimeField
import com.sheepieslab.journallauncher.appfunctions.SetNullableStringField
import com.sheepieslab.journallauncher.data.repository.ChecklistToggleResult
import com.sheepieslab.journallauncher.data.repository.JournalCommand
import com.sheepieslab.journallauncher.data.repository.JournalCommandDispatcher
import com.sheepieslab.journallauncher.data.repository.JournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.PatchEntryResult
import com.sheepieslab.journallauncher.data.repository.ToggleChecklistSelectorResult
import com.sheepieslab.journallauncher.domain.markdown.MarkdownChecklistMutator
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.MovePlacementResult
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Consumer

class JournalLauncherAppFunctionServiceTest {

    private val fixedToday = LocalDate.of(2026, 12, 22)
    private lateinit var repository: InMemoryJournalStore
    private lateinit var service: TestJournalLauncherAppFunctionService

    @Before
    fun setUp() {
        repository = InMemoryJournalStore()
        service = TestJournalLauncherAppFunctionService(repository, repository, fixedToday)
    }

    @Test
    fun addEntryUsesDailyTaskDefaultsForToday() = runTest {
        val created = service.addEntry(content = "  Buy groceries  ")

        assertEquals("Buy groceries", created.content)
        assertEquals("TASK", created.type)
        assertEquals("OPEN", created.status)
        assertEquals("DAILY", created.logScope)
        assertEquals(fixedToday, created.logDate)
        assertTrue(created.hasSpecificDay)
        assertNull(created.details)
        assertNull(created.eventTime)
        assertFalse(created.isPriority)
        assertFalse(created.isInspiration)
        assertTrue(created.linkedAppNames.isEmpty())
        assertEquals(1, created.placements.size)
        assertTrue(created.placements.single().isActive)
        assertEquals("OPEN", created.placements.single().status)
    }

    @Test
    fun addEntryCreatesEventWithRoundTrippedLocalTime() = runTest {
        val meetingTime = LocalTime.of(14, 35)
        val date = LocalDate.of(2026, 12, 24)
        val created = service.addEntry(
            content = "Dentist appointment",
            type = "EVENT",
            logDate = date,
            eventTime = meetingTime,
            details = "Bring insurance card",
        )

        assertEquals("EVENT", created.type)
        assertEquals(date, created.logDate)
        assertEquals(meetingTime, created.eventTime)
        assertEquals("Bring insurance card", created.details)
    }

    @Test
    fun addEntryCreatesNoteWithDetailsAndSignifiers() = runTest {
        val created = service.addEntry(
            content = "Architecture idea",
            type = " note ",
            logScope = " daily ",
            details = "- [ ] Draft RFC\n- [x] Check schema",
            isPriority = true,
            isInspiration = true,
        )

        assertEquals("NOTE", created.type)
        assertEquals("DAILY", created.logScope)
        assertEquals("- [ ] Draft RFC\n- [x] Check schema", created.details)
        assertTrue(created.isPriority)
        assertTrue(created.isInspiration)

        val withBlankDetails = service.addEntry(
            content = "Plain note",
            type = "NOTE",
            details = "   \n  ",
        )
        assertNull(withBlankDetails.details)
    }

    @Test
    fun addEntryHandlesMonthlyAndFutureScopeDefaultsAndSpecificDays() = runTest {
        val monthlyDefault = service.addEntry(
            content = "Monthly review",
            logScope = "MONTHLY",
        )
        assertEquals("MONTHLY", monthlyDefault.logScope)
        assertEquals(LocalDate.of(2026, 12, 1), monthlyDefault.logDate)
        assertFalse(monthlyDefault.hasSpecificDay)

        val monthlyMonthLevelWithDate = service.addEntry(
            content = "Plan February",
            logScope = "MONTHLY",
            logDate = LocalDate.of(2027, 2, 19),
            hasSpecificDay = false,
        )
        assertEquals("MONTHLY", monthlyMonthLevelWithDate.logScope)
        assertEquals(LocalDate.of(2027, 2, 1), monthlyMonthLevelWithDate.logDate)
        assertFalse(monthlyMonthLevelWithDate.hasSpecificDay)

        val monthlyCalendarDefault = service.addEntry(
            content = "Project kickoff",
            logScope = "MONTHLY",
            logDate = LocalDate.of(2027, 1, 15),
        )
        assertEquals("MONTHLY", monthlyCalendarDefault.logScope)
        assertEquals(LocalDate.of(2027, 1, 15), monthlyCalendarDefault.logDate)
        assertTrue(monthlyCalendarDefault.hasSpecificDay)

        val futureDefault = service.addEntry(
            content = "Renew passport",
            logScope = "FUTURE",
        )
        assertEquals("FUTURE", futureDefault.logScope)
        assertEquals(LocalDate.of(2027, 1, 1), futureDefault.logDate)
        assertFalse(futureDefault.hasSpecificDay)

        val futureDated = service.addEntry(
            content = "Annual conference",
            logScope = "FUTURE",
            logDate = LocalDate.of(2027, 5, 10),
        )
        assertEquals("FUTURE", futureDated.logScope)
        assertEquals(LocalDate.of(2027, 5, 10), futureDated.logDate)
        assertTrue(futureDated.hasSpecificDay)

        val futureMonthLevel = service.addEntry(
            content = "Spring cleaning",
            logScope = "FUTURE",
            logDate = LocalDate.of(2027, 3, 20),
            hasSpecificDay = false,
        )
        assertEquals("FUTURE", futureMonthLevel.logScope)
        assertEquals(LocalDate.of(2027, 3, 1), futureMonthLevel.logDate)
        assertFalse(futureMonthLevel.hasSpecificDay)
    }

    @Test
    fun addEntryRejectsInvalidArguments() = runTest {
        assertThrowsInvalidArgument { service.addEntry(content = "   ") }
        assertThrowsInvalidArgument { service.addEntry(content = "Test", type = "REMINDER") }
        assertThrowsInvalidArgument { service.addEntry(content = "Test", logScope = "COLLECTION") }
        assertThrowsInvalidArgument { service.addEntry(content = "Test", logScope = "WEEKLY") }
        assertThrowsInvalidArgument {
            service.addEntry(content = "Task with time", type = "TASK", eventTime = LocalTime.of(9, 0))
        }
        assertThrowsInvalidArgument {
            service.addEntry(content = "Note with time", type = "NOTE", eventTime = LocalTime.of(9, 0))
        }
        assertThrowsInvalidArgument {
            service.addEntry(content = "Daily without day", logScope = "DAILY", hasSpecificDay = false)
        }
        assertThrowsInvalidArgument {
            service.addEntry(content = "Future day without date", logScope = "FUTURE", hasSpecificDay = true)
        }
    }

    @Test
    fun readEntryReturnsFullDetailsLinkedAppNamesAndChronologicalPlacements() = runTest {
        val slack = LinkedApp(1L, "com.slack", "Main", 0L, "Slack", 0)
        val created = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.EVENT,
            content = "Design sync",
            details = "- [x] Share mockups\n- [ ] Confirm scope",
            eventTimeMinutes = (10 * 60) + 15,
            isPriority = true,
            linkedApps = listOf(slack),
        )
        repository.migrateEntry(created.id, fixedToday.plusDays(1))
        repository.setEntryStatus(created.id, TaskStatus.COMPLETED)

        val read = service.readEntry(created.id)

        assertEquals(created.id, read.id)
        assertEquals("EVENT", read.type)
        assertEquals("COMPLETED", read.status)
        assertEquals("DAILY", read.logScope)
        assertEquals(fixedToday.plusDays(1), read.logDate)
        assertEquals(LocalTime.of(10, 15), read.eventTime)
        assertEquals("- [x] Share mockups\n- [ ] Confirm scope", read.details)
        assertTrue(read.isPriority)
        assertEquals(listOf("Slack"), read.linkedAppNames)
        assertEquals(2, read.placements.size)
        assertEquals(fixedToday, read.placements[0].logDate)
        assertEquals("MIGRATED", read.placements[0].status)
        assertFalse(read.placements[0].isActive)
        assertEquals(fixedToday.plusDays(1), read.placements[1].logDate)
        assertEquals("COMPLETED", read.placements[1].status)
        assertTrue(read.placements[1].isActive)
    }

    @Test
    fun readEntryRejectsBlankAndMissingIds() = runTest {
        assertThrowsInvalidArgument { service.readEntry("   ") }
        assertThrowsNotFound { service.readEntry("missing-id") }
    }

    @Test
    fun listEntriesFiltersSortsAndExcludesCollections() = runTest {
        val slack = LinkedApp(1L, "com.slack", "Main", 0L, "Slack", 0)
        val todayTask = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Ship release",
            details = "Verify release checklist",
            isPriority = true,
            linkedApps = listOf(slack),
        )
        val yesterdayEvent = repository.addEntry(
            logDate = fixedToday.minusDays(1),
            type = BulletType.EVENT,
            content = "Team lunch",
            eventTimeMinutes = (12 * 60) + 30,
            isInspiration = true,
        )
        val doneTask = repository.addEntry(
            logDate = fixedToday.minusDays(2),
            type = BulletType.TASK,
            content = "Update docs",
        )
        repository.setEntryStatus(doneTask.id, TaskStatus.COMPLETED)

        val futureLate = repository.addEntry(
            logDate = LocalDate.of(2027, 4, 1),
            type = BulletType.NOTE,
            content = "Q2 idea",
            logScope = LogScope.FUTURE,
            hasSpecificDay = false,
        )
        val futureEarly = repository.addEntry(
            logDate = LocalDate.of(2027, 2, 1),
            type = BulletType.TASK,
            content = "Book flights",
            logScope = LogScope.FUTURE,
            hasSpecificDay = false,
        )
        repository.addEntry(
            logDate = fixedToday,
            type = BulletType.NOTE,
            content = "Hidden collection item",
            logScope = LogScope.COLLECTION,
            collectionId = "col-1",
        )

        // Unfiltered excludes COLLECTION and sorts date DESC.
        val all = service.listEntries()
        assertEquals(
            listOf(futureLate.id, futureEarly.id, todayTask.id, yesterdayEvent.id, doneTask.id),
            all.map { it.id },
        )
        assertTrue(all.first { it.id == todayTask.id }.hasDetails)
        assertEquals(LocalTime.of(12, 30), all.first { it.id == yesterdayEvent.id }.eventTime)

        // Single-day filter (startDate == endDate).
        val singleDay = service.listEntries(startDate = fixedToday, endDate = fixedToday)
        assertEquals(listOf(todayTask.id), singleDay.map { it.id })

        // Date range filter.
        val range = service.listEntries(
            startDate = fixedToday.minusDays(2),
            endDate = fixedToday.minusDays(1),
        )
        assertEquals(listOf(yesterdayEvent.id, doneTask.id), range.map { it.id })

        // FUTURE scope sorts date ASC.
        val futureOnly = service.listEntries(logScope = "FUTURE")
        assertEquals(listOf(futureEarly.id, futureLate.id), futureOnly.map { it.id })

        // Type, status, priorityOnly, and inspirationOnly filters.
        assertEquals(listOf(doneTask.id), service.listEntries(status = "completed").map { it.id })
        assertEquals(listOf(yesterdayEvent.id), service.listEntries(type = "EVENT").map { it.id })
        assertEquals(listOf(todayTask.id), service.listEntries(priorityOnly = true).map { it.id })
        assertEquals(listOf(yesterdayEvent.id), service.listEntries(inspirationOnly = true).map { it.id })

        // Query matches content, details, and linked app label case-insensitively.
        assertEquals(listOf(futureEarly.id), service.listEntries(query = "FLIGHTS").map { it.id })
        assertEquals(listOf(todayTask.id), service.listEntries(query = "checklist").map { it.id })
        assertEquals(listOf(todayTask.id), service.listEntries(query = "sLaCk").map { it.id })
        assertEquals(5, service.listEntries(query = "   ").size)
    }

    @Test
    fun listEntriesEnforcesLimitsAndRejectsInvalidArguments() = runTest {
        repeat(60) { index ->
            repository.addEntry(
                logDate = fixedToday,
                type = BulletType.TASK,
                content = "Task $index",
            )
        }

        assertEquals(50, service.listEntries().size)
        assertEquals(5, service.listEntries(limit = 5).size)
        assertEquals(60, service.listEntries(limit = 100).size)

        assertThrowsInvalidArgument { service.listEntries(limit = 0) }
        assertThrowsInvalidArgument { service.listEntries(limit = -1) }
        assertThrowsInvalidArgument { service.listEntries(limit = 101) }
        assertThrowsInvalidArgument {
            service.listEntries(
                startDate = fixedToday.plusDays(1),
                endDate = fixedToday,
            )
        }
        assertThrowsInvalidArgument { service.listEntries(logScope = "COLLECTION") }
        assertThrowsInvalidArgument { service.listEntries(type = "CHECKLIST") }
        assertThrowsInvalidArgument { service.listEntries(status = "MIGRATED") }
    }

    @Test
    fun updateEntryStatusTransitionsAndValidates() = runTest {
        val created = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Submit report",
        )

        val completed = service.updateEntryStatus(created.id, "completed")
        assertEquals("COMPLETED", completed.status)
        assertEquals("COMPLETED", completed.placements.single().status)

        val cancelled = service.updateEntryStatus(created.id, "CANCELLED")
        assertEquals("CANCELLED", cancelled.status)

        val reopened = service.updateEntryStatus(created.id, "OPEN")
        assertEquals("OPEN", reopened.status)

        assertThrowsInvalidArgument { service.updateEntryStatus("  ", "COMPLETED") }
        assertThrowsInvalidArgument { service.updateEntryStatus(created.id, "MIGRATED") }
        assertThrowsNotFound { service.updateEntryStatus("missing", "COMPLETED") }
    }

    @Test
    fun migrateEntryPreservesLineageIsIdempotentAndValidates() = runTest {
        val created = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Follow up on PR",
        )

        val tomorrow = fixedToday.plusDays(1)
        val migrated = service.migrateEntry(
            entryId = created.id,
            targetLogScope = "DAILY",
            targetDate = tomorrow,
            mode = "MIGRATE",
        )
        assertEquals("DAILY", migrated.logScope)
        assertEquals(tomorrow, migrated.logDate)
        assertEquals(2, migrated.placements.size)
        assertEquals("MIGRATED", migrated.placements[0].status)
        assertFalse(migrated.placements[0].isActive)
        assertEquals("OPEN", migrated.placements[1].status)
        assertTrue(migrated.placements[1].isActive)

        // Same destination is idempotent (no extra placement added).
        val unchanged = service.migrateEntry(
            entryId = created.id,
            targetLogScope = "DAILY",
            targetDate = tomorrow,
        )
        assertEquals(2, unchanged.placements.size)

        // Move to Monthly month-level (defaults to current month without date).
        val monthly = service.migrateEntry(
            entryId = created.id,
            targetLogScope = "MONTHLY",
            mode = "schedule",
        )
        assertEquals("MONTHLY", monthly.logScope)
        assertEquals(LocalDate.of(2026, 12, 1), monthly.logDate)
        assertFalse(monthly.hasSpecificDay)
        assertEquals(3, monthly.placements.size)
        assertEquals("SCHEDULED", monthly.placements[1].status)

        // Move to Future month-level (defaults to next month without date).
        val futureDefault = service.migrateEntry(
            entryId = created.id,
            targetLogScope = "FUTURE",
        )
        assertEquals("FUTURE", futureDefault.logScope)
        assertEquals(LocalDate.of(2027, 1, 1), futureDefault.logDate)
        assertFalse(futureDefault.hasSpecificDay)

        // Move to Future specific day.
        val futureDate = LocalDate.of(2027, 3, 18)
        val futureSpecific = service.migrateEntry(
            entryId = created.id,
            targetLogScope = "FUTURE",
            targetDate = futureDate,
            hasSpecificDay = true,
        )
        assertEquals("FUTURE", futureSpecific.logScope)
        assertEquals(futureDate, futureSpecific.logDate)
        assertTrue(futureSpecific.hasSpecificDay)

        assertThrowsInvalidArgument { service.migrateEntry(" ", "DAILY", tomorrow) }
        assertThrowsInvalidArgument { service.migrateEntry(created.id, "DAILY") }
        assertThrowsInvalidArgument { service.migrateEntry(created.id, "DAILY", tomorrow, hasSpecificDay = false) }
        assertThrowsInvalidArgument { service.migrateEntry(created.id, "FUTURE", hasSpecificDay = true) }
        assertThrowsInvalidArgument { service.migrateEntry(created.id, "COLLECTION", tomorrow) }
        assertThrowsInvalidArgument { service.migrateEntry(created.id, "DAILY", tomorrow, mode = "COPY") }
        assertThrowsNotFound { service.migrateEntry("missing", "DAILY", tomorrow) }
    }

    @Test
    fun updateEntryDistinguishesOmittedFromExplicitNullAndValidates() = runTest {
        val event = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.EVENT,
            content = "Dentist",
            details = "Room 3",
            eventTimeMinutes = (14 * 60),
        )

        // Update only content & priority; details and eventTime remain unchanged.
        val partial = service.updateEntry(
            entryId = event.id,
            content = "  Dentist checkup  ",
            isPriority = true,
        )
        assertEquals("Dentist checkup", partial.content)
        assertEquals("Room 3", partial.details)
        assertEquals(LocalTime.of(14, 0), partial.eventTime)
        assertTrue(partial.isPriority)
        assertFalse(partial.isInspiration)

        // Update eventTime and inspiration explicitly.
        val retimed = service.updateEntry(
            entryId = event.id,
            eventTime = SetNullableLocalTimeField(LocalTime.of(15, 30)),
            isInspiration = true,
        )
        assertEquals(LocalTime.of(15, 30), retimed.eventTime)
        assertTrue(retimed.isInspiration)

        // Explicit wrapper holding null clears details and eventTime.
        val cleared = service.updateEntry(
            entryId = event.id,
            details = SetNullableStringField(null),
            eventTime = SetNullableLocalTimeField(null),
        )
        assertNull(cleared.details)
        assertNull(cleared.eventTime)

        // Setting non-null eventTime on a TASK is rejected.
        val task = repository.addEntry(logDate = fixedToday, type = BulletType.TASK, content = "Laundry")
        assertThrowsInvalidArgument {
            service.updateEntry(entryId = task.id, eventTime = SetNullableLocalTimeField(LocalTime.of(9, 0)))
        }
        // Clearing eventTime (SetNullableLocalTimeField(null)) on a TASK is allowed.
        val clearedTask = service.updateEntry(entryId = task.id, eventTime = SetNullableLocalTimeField(null))
        assertNull(clearedTask.eventTime)

        assertThrowsInvalidArgument { service.updateEntry(entryId = "  ", content = "X") }
        assertThrowsInvalidArgument { service.updateEntry(entryId = event.id) }
        assertThrowsInvalidArgument { service.updateEntry(entryId = event.id, content = "   ") }
        assertThrowsNotFound { service.updateEntry(entryId = "missing", content = "X") }
    }

    @Test
    fun toggleChecklistItemSupportsLineIndexTextMatchingAndExplicitState() = runTest {
        val entry = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Pack bag",
            details = "Trip prep\n- [ ] Passport\n- [x] Charger\n- [ ] Extra socks\n- [ ] Extra shirt",
        )

        // Toggle by exact itemText (case-insensitive).
        val checkedPassport = service.toggleChecklistItem(entry.id, itemText = "passport")
        assertEquals(
            "Trip prep\n- [x] Passport\n- [x] Charger\n- [ ] Extra socks\n- [ ] Extra shirt",
            checkedPassport.details,
        )

        // Setting explicit checked=true on an already-checked item is a no-op.
        val stillChecked = service.toggleChecklistItem(entry.id, lineIndex = 1, checked = true)
        assertEquals(checkedPassport.details, stillChecked.details)

        // Uncheck by lineIndex with explicit checked=false.
        val uncheckedCharger = service.toggleChecklistItem(entry.id, lineIndex = 2, checked = false)
        assertEquals(
            "Trip prep\n- [x] Passport\n- [ ] Charger\n- [ ] Extra socks\n- [ ] Extra shirt",
            uncheckedCharger.details,
        )

        // Unique substring match works.
        val checkedSocks = service.toggleChecklistItem(entry.id, itemText = "socks")
        assertTrue(checkedSocks.details!!.contains("- [x] Extra socks"))

        // Ambiguous substring fails with invalid argument.
        assertThrowsInvalidArgument { service.toggleChecklistItem(entry.id, itemText = "Extra") }

        // Invalid line index & missing inputs.
        assertThrowsInvalidArgument { service.toggleChecklistItem(entry.id, lineIndex = 0) }
        assertThrowsInvalidArgument { service.toggleChecklistItem(entry.id, lineIndex = -1) }
        assertThrowsInvalidArgument { service.toggleChecklistItem(entry.id) }
        assertThrowsInvalidArgument { service.toggleChecklistItem("  ", lineIndex = 1) }

        // Missing checklist item or entry without checklist.
        assertThrowsNotFound { service.toggleChecklistItem(entry.id, itemText = "Toothbrush") }
        val plain = repository.addEntry(logDate = fixedToday, type = BulletType.NOTE, content = "Plain")
        assertThrowsNotFound { service.toggleChecklistItem(plain.id, lineIndex = 0) }
        assertThrowsNotFound { service.toggleChecklistItem("missing", lineIndex = 0) }
    }

    @Test
    fun listCarryOverTasksCombinesScopesAndRespectsFilters() = runTest {
        val pastDaily = repository.addEntry(
            logDate = fixedToday.minusDays(2),
            type = BulletType.TASK,
            content = "Overdue daily",
        )
        val completedPastDaily = repository.addEntry(
            logDate = fixedToday.minusDays(3),
            type = BulletType.TASK,
            content = "Done daily",
        )
        repository.setEntryStatus(completedPastDaily.id, TaskStatus.COMPLETED)
        repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Today daily",
        )

        val pastMonthly = repository.addEntry(
            logDate = LocalDate.of(2026, 11, 1),
            type = BulletType.TASK,
            content = "Overdue monthly",
            logScope = LogScope.MONTHLY,
            yearMonth = YearMonth.of(2026, 11),
            hasSpecificDay = false,
        )
        repository.addEntry(
            logDate = LocalDate.of(2026, 12, 1),
            type = BulletType.TASK,
            content = "Current monthly",
            logScope = LogScope.MONTHLY,
            yearMonth = YearMonth.of(2026, 12),
            hasSpecificDay = false,
        )

        val dueFuture = repository.addEntry(
            logDate = LocalDate.of(2026, 12, 1),
            type = BulletType.TASK,
            content = "Due future",
            logScope = LogScope.FUTURE,
            yearMonth = YearMonth.of(2026, 12),
            hasSpecificDay = false,
        )
        repository.addEntry(
            logDate = LocalDate.of(2027, 2, 1),
            type = BulletType.TASK,
            content = "Later future",
            logScope = LogScope.FUTURE,
            yearMonth = YearMonth.of(2027, 2),
            hasSpecificDay = false,
        )

        assertEquals(listOf(pastDaily.id), service.listCarryOverTasks(logScope = "DAILY").map { it.id })
        assertEquals(listOf(pastMonthly.id), service.listCarryOverTasks(logScope = "MONTHLY").map { it.id })
        assertEquals(listOf(dueFuture.id), service.listCarryOverTasks(logScope = "FUTURE").map { it.id })
        assertEquals(
            listOf(pastDaily.id, pastMonthly.id, dueFuture.id),
            service.listCarryOverTasks().map { it.id },
        )
        assertEquals(2, service.listCarryOverTasks(limit = 2).size)

        assertThrowsInvalidArgument { service.listCarryOverTasks(logScope = "COLLECTION") }
        assertThrowsInvalidArgument { service.listCarryOverTasks(limit = 0) }
        assertThrowsInvalidArgument { service.listCarryOverTasks(limit = 101) }
    }

    @Test
    fun openJournalEntryTargetsEntryOrDateAndValidates() = runTest {
        val created = repository.addEntry(
            logDate = fixedToday,
            type = BulletType.TASK,
            content = "Open me",
        )

        try {
            service.openJournalEntry(entryId = created.id)
            fail("Expected TestPendingIntentCreated")
        } catch (e: TestPendingIntentCreated) {
            assertEquals(created.id, e.entryId)
            assertNull(e.date)
        }

        val customDate = LocalDate.of(2026, 12, 25)
        try {
            service.openJournalEntry(date = customDate)
            fail("Expected TestPendingIntentCreated")
        } catch (e: TestPendingIntentCreated) {
            assertNull(e.entryId)
            assertEquals(customDate, e.date)
        }

        try {
            service.openJournalEntry()
            fail("Expected TestPendingIntentCreated")
        } catch (e: TestPendingIntentCreated) {
            assertNull(e.entryId)
            assertEquals(fixedToday, e.date)
        }

        assertThrowsInvalidArgument { service.openJournalEntry(entryId = "   ") }
        assertThrowsNotFound { service.openJournalEntry(entryId = "missing") }
    }

    @Test
    fun unexpectedRepositoryErrorIsWrappedViaUnknownAppException() = runTest {
        val failingRepository = object : InMemoryJournalStore() {
            override suspend fun getEntryById(entryId: String): BulletEntry? {
                throw IllegalStateException("Database unavailable")
            }
        }
        val failingService = TestJournalLauncherAppFunctionService(failingRepository, failingRepository, fixedToday)

        try {
            failingService.readEntry("entry-1")
            fail("Expected TestUnknownAppException")
        } catch (e: TestUnknownAppException) {
            assertEquals("Database unavailable", e.message)
        }
    }

    private suspend fun assertThrowsInvalidArgument(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected TestInvalidArgumentException")
        } catch (e: TestInvalidArgumentException) {
            assertTrue(e.message.orEmpty().isNotBlank())
        }
    }

    private suspend fun assertThrowsNotFound(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected TestElementNotFoundException")
        } catch (e: TestElementNotFoundException) {
            assertTrue(e.message.orEmpty().isNotBlank())
        }
    }

    private sealed class TestAppFunctionError(message: String) : Exception(message)
    private class TestInvalidArgumentException(message: String) : TestAppFunctionError(message)
    private class TestElementNotFoundException(message: String) : TestAppFunctionError(message)
    private class TestUnknownAppException(message: String) : TestAppFunctionError(message)
    private class TestPendingIntentCreated(
        val entryId: String?,
        val date: LocalDate?,
    ) : TestAppFunctionError("PendingIntent created")

    private class TestJournalLauncherAppFunctionService(
        private val queries: JournalQueryRepository,
        private val commands: JournalCommandDispatcher,
        private val today: LocalDate,
    ) : BaseJournalLauncherAppFunctionService() {
        override fun resolveJournalQueries(): JournalQueryRepository = queries
        override fun resolveJournalCommands(): JournalCommandDispatcher = commands
        override fun resolveToday(): LocalDate = today

        override fun createOpenJournalPendingIntent(
            entryId: String?,
            date: LocalDate?,
        ): PendingIntent {
            throw TestPendingIntentCreated(entryId = entryId, date = date)
        }

        override fun invalidArgumentException(message: String): Exception =
            TestInvalidArgumentException(message)

        override fun elementNotFoundException(message: String): Exception =
            TestElementNotFoundException(message)

        override fun unknownAppException(message: String): Exception =
            TestUnknownAppException(message)

        override fun isAppFunctionError(throwable: Throwable): Boolean =
            throwable is TestAppFunctionError

        override fun onExecuteFunction(
            request: ExecuteAppFunctionRequest,
            metadata: AppFunctionMetadata,
            cancellationSignal: CancellationSignal,
            callback: Consumer<ExecuteAppFunctionResponse>,
        ) {
            throw UnsupportedOperationException("Not used in direct unit tests")
        }
    }

    private open class InMemoryJournalStore : JournalQueryRepository, JournalCommandDispatcher {
        private val counter = AtomicInteger(1)
        private val clock = AtomicLong(1_700_000_000_000L)
        private val canonical = MutableStateFlow<Map<String, BulletEntry>>(emptyMap())
        private val placements = MutableStateFlow<Map<String, EntryPlacement>>(emptyMap())

        private fun placementsFor(entryId: String): List<EntryPlacement> =
            placements.value.values
                .filter { it.entryId == entryId }
                .sortedWith(compareBy<EntryPlacement> { it.sequenceIndex }.thenBy { it.createdAtEpochMs })

        private fun project(placement: EntryPlacement): BulletEntry? {
            val base = canonical.value[placement.entryId] ?: return null
            val effectiveStatus = if (placement.isActive) base.canonicalStatus else placement.placementStatus
            return base.copy(
                placementId = placement.id,
                isActivePlacement = placement.isActive,
                logScope = placement.logScope,
                logDate = placement.logDate,
                yearMonth = placement.yearMonth,
                hasSpecificDay = placement.hasSpecificDay,
                status = effectiveStatus,
                sortOrder = placement.sortOrder,
                placements = placementsFor(placement.entryId),
            )
        }

        private fun allViews(): Flow<List<BulletEntry>> =
            combine(placements, canonical) { pMap, _ ->
                pMap.values.mapNotNull(::project)
            }

        override fun observeEntriesForDate(date: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.DAILY && it.logDate == date } }

        override fun observeEntriesForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter { it.logScope == LogScope.DAILY && it.logDate in startDate..endDate }
            }

        override fun observeCarryOverTasks(today: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter {
                    it.isActivePlacement &&
                        it.logScope == LogScope.DAILY &&
                        it.logDate < today &&
                        it.type == BulletType.TASK &&
                        it.canonicalStatus == TaskStatus.OPEN
                }
            }

        override fun observeMonthlyEntries(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.MONTHLY && it.yearMonth == yearMonth } }

        override fun observeDailyEntriesForMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.DAILY && it.yearMonth == yearMonth } }

        override fun observeFutureEntries(): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.FUTURE } }

        override fun observeOpenFutureEntriesUpToMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter {
                    it.isActivePlacement &&
                        it.logScope == LogScope.FUTURE &&
                        it.canonicalStatus == TaskStatus.OPEN &&
                        it.yearMonth <= yearMonth
                }
            }

        override fun observeOpenMonthlyTasksBefore(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter {
                    it.isActivePlacement &&
                        it.logScope == LogScope.MONTHLY &&
                        !it.hasSpecificDay &&
                        it.type == BulletType.TASK &&
                        it.canonicalStatus == TaskStatus.OPEN &&
                        it.yearMonth < yearMonth
                }
            }

        override fun observeLineageRecords(): Flow<List<PlacementLineageRecord>> =
            combine(placements, canonical) { pMap, cMap ->
                pMap.values.mapNotNull { p ->
                    val entry = cMap[p.entryId] ?: return@mapNotNull null
                    PlacementLineageRecord(
                        placementId = p.id,
                        entryId = p.entryId,
                        logScope = p.logScope,
                        logDate = p.logDate,
                        yearMonth = p.yearMonth,
                        hasSpecificDay = p.hasSpecificDay,
                        placementStatus = p.placementStatus,
                        canonicalStatus = entry.canonicalStatus,
                        sequenceIndex = p.sequenceIndex,
                        isActive = p.isActive,
                    )
                }
            }

        override fun searchEntries(query: String): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter {
                    it.isActivePlacement &&
                        (it.content.contains(query, ignoreCase = true) ||
                            it.details.orEmpty().contains(query, ignoreCase = true))
                }
            }

        @Suppress("UNCHECKED_CAST")
        override suspend fun <R> dispatch(command: JournalCommand<R>): R = when (command) {
            is JournalCommand.AddEntry -> addEntryInternal(command)
            is JournalCommand.UpdateEntry -> updateEntryInternal(command.entry)
            is JournalCommand.PatchEntry -> patchEntryInternal(command)
            is JournalCommand.UpdateDetails -> updateDetailsInternal(command.entryId, command.details)
            is JournalCommand.ToggleChecklistItem -> toggleChecklistItemInternal(command)
            is JournalCommand.ToggleChecklistBySelector -> toggleChecklistBySelectorInternal(command)
            is JournalCommand.ToggleTaskCompletion -> toggleTaskCompletionInternal(command.entryId)
            is JournalCommand.SetEntryStatus -> setEntryStatusInternal(command.entryId, command.status)
            is JournalCommand.TogglePriority -> togglePriorityInternal(command.entryId)
            is JournalCommand.ToggleInspiration -> toggleInspirationInternal(command.entryId)
            is JournalCommand.MoveEntry -> moveEntryInternal(command.entryId, command.destination, command.mode)
            is JournalCommand.MoveEntries -> command.moves.mapNotNull {
                moveEntryInternal(it.entryId, it.destination, it.mode)
            }
            is JournalCommand.MigrateOpenDailyTasksBeforeDate -> {
                val eligible = placements.value.values
                    .filter { p ->
                        val entry = canonical.value[p.entryId]
                        p.isActive &&
                            p.logScope == LogScope.DAILY &&
                            p.logDate < command.targetDate &&
                            entry != null &&
                            entry.type == BulletType.TASK &&
                            entry.canonicalStatus == TaskStatus.OPEN
                    }
                    .sortedWith(compareBy<EntryPlacement>({ it.logDate }, { it.sortOrder }, { it.createdAtEpochMs }))
                val destination = MoveDestination.Daily(command.targetDate)
                eligible.mapNotNull { moveEntryInternal(it.entryId, destination, MoveMode.MIGRATE) }
            }
            is JournalCommand.UndoMove -> undoMoveInternal(command.result)
            is JournalCommand.UndoMoves -> command.results.asReversed().forEach(::undoMoveInternal)
            is JournalCommand.UpdateLinkedApps -> {
                val existing = canonical.value[command.entryId]
                if (existing != null) {
                    canonical.value = canonical.value + (command.entryId to existing.copy(linkedApps = command.apps))
                }
                Unit
            }
            is JournalCommand.DeleteEntry -> deleteEntryInternal(command.entryId)
            is JournalCommand.RestoreEntry -> restoreEntryInternal(command.entry)
            is JournalCommand.RemoveHistoricalPlacement -> removeHistoricalPlacementInternal(command.placementId)
            is JournalCommand.RestorePlacement -> {
                placements.value = placements.value + (command.placement.id to command.placement)
            }
            is JournalCommand.RestoreBackup -> restoreBackupInternal(command.entries, command.replaceExisting)
        } as R

        suspend fun addEntry(
            logDate: LocalDate,
            type: BulletType,
            content: String,
            details: String? = null,
            eventTimeMinutes: Int? = null,
            isPriority: Boolean = false,
            isInspiration: Boolean = false,
            linkedApps: List<LinkedApp> = emptyList(),
            logScope: LogScope = LogScope.DAILY,
            yearMonth: YearMonth = YearMonth.from(logDate),
            hasSpecificDay: Boolean = true,
            collectionId: String? = null,
        ): BulletEntry = dispatch(
            JournalCommand.AddEntry(
                logDate = logDate,
                type = type,
                content = content,
                details = details,
                eventTimeMinutes = eventTimeMinutes,
                isPriority = isPriority,
                isInspiration = isInspiration,
                linkedApps = linkedApps,
                logScope = logScope,
                yearMonth = yearMonth,
                hasSpecificDay = hasSpecificDay,
                collectionId = collectionId,
            )
        )

        suspend fun setEntryStatus(entryId: String, status: TaskStatus): BulletEntry? =
            dispatch(JournalCommand.SetEntryStatus(entryId, status))

        suspend fun migrateEntry(entryId: String, targetDate: LocalDate): MovePlacementResult? =
            dispatch(JournalCommand.MoveEntry(entryId, MoveDestination.Daily(targetDate), MoveMode.MIGRATE))

        private fun addEntryInternal(cmd: JournalCommand.AddEntry): BulletEntry {
            val id = "e-${counter.getAndIncrement()}"
            val pid = "p-${counter.getAndIncrement()}"
            val now = clock.incrementAndGet()
            val nextSort = placements.value.values
                .filter { it.logScope == cmd.logScope && it.yearMonth == cmd.yearMonth && it.logDate == cmd.logDate }
                .maxOfOrNull { it.sortOrder + 1 } ?: 0
            val cleanedDetails = cmd.details?.trimEnd()?.takeIf { it.isNotBlank() }
            val placement = EntryPlacement(
                id = pid,
                entryId = id,
                logScope = cmd.logScope,
                logDate = cmd.logDate,
                yearMonth = cmd.yearMonth,
                hasSpecificDay = cmd.hasSpecificDay,
                placementStatus = TaskStatus.OPEN,
                sequenceIndex = 0,
                isActive = true,
                sortOrder = nextSort,
                createdAtEpochMs = now,
            )
            val entry = BulletEntry(
                id = id,
                placementId = pid,
                isActivePlacement = true,
                logDate = cmd.logDate,
                yearMonth = cmd.yearMonth,
                logScope = cmd.logScope,
                hasSpecificDay = cmd.hasSpecificDay,
                collectionId = cmd.collectionId,
                type = cmd.type,
                status = TaskStatus.OPEN,
                canonicalStatus = TaskStatus.OPEN,
                content = cmd.content.trim(),
                details = cleanedDetails,
                eventTimeMinutes = if (cmd.type == BulletType.EVENT) cmd.eventTimeMinutes else null,
                isPriority = cmd.isPriority,
                isInspiration = cmd.isInspiration,
                sortOrder = nextSort,
                linkedApps = cmd.linkedApps,
                placements = listOf(placement),
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            canonical.value = canonical.value + (id to entry)
            placements.value = placements.value + (pid to placement)
            return entry
        }

        private fun updateEntryInternal(entry: BulletEntry) {
            val updated = entry.copy(
                content = entry.content.trim(),
                details = entry.details?.trimEnd()?.takeIf { it.isNotBlank() },
                eventTimeMinutes = if (entry.type == BulletType.EVENT) entry.eventTimeMinutes else null,
                updatedAtEpochMs = clock.incrementAndGet(),
            )
            canonical.value = canonical.value + (entry.id to updated)
        }

        private fun patchEntryInternal(cmd: JournalCommand.PatchEntry): PatchEntryResult {
            val trimmedId = cmd.entryId.trim()
            if (cmd.content != null && cmd.content.trim().isEmpty()) {
                return PatchEntryResult.InvalidArgument("content must not be blank.")
            }
            val existing = placementsFor(trimmedId).lastOrNull { it.isActive }?.let(::project)
                ?: return PatchEntryResult.NotFound
            if (cmd.updateEventTime && cmd.eventTimeMinutes != null && existing.type != BulletType.EVENT) {
                return PatchEntryResult.InvalidArgument("eventTime can only be set on EVENT entries.")
            }
            val updated = existing.copy(
                content = cmd.content?.trim() ?: existing.content,
                details = if (cmd.updateDetails) {
                    cmd.details?.trimEnd()?.takeIf { it.isNotBlank() }
                } else {
                    existing.details
                },
                eventTimeMinutes = if (cmd.updateEventTime) {
                    cmd.eventTimeMinutes
                } else {
                    existing.eventTimeMinutes
                },
                isPriority = cmd.isPriority ?: existing.isPriority,
                isInspiration = cmd.isInspiration ?: existing.isInspiration,
                updatedAtEpochMs = clock.incrementAndGet(),
            )
            canonical.value = canonical.value + (trimmedId to updated)
            val refreshed = placementsFor(trimmedId).lastOrNull { it.isActive }?.let(::project)
                ?: return PatchEntryResult.NotFound
            return PatchEntryResult.Updated(refreshed)
        }

        private fun updateDetailsInternal(entryId: String, details: String?): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            val updated = existing.copy(
                details = details?.trimEnd()?.takeIf { it.isNotBlank() },
                updatedAtEpochMs = clock.incrementAndGet(),
            )
            canonical.value = canonical.value + (entryId to updated)
            return placementsFor(entryId).lastOrNull { it.isActive }?.let(::project)
        }

        private fun toggleChecklistItemInternal(
            cmd: JournalCommand.ToggleChecklistItem
        ): ChecklistToggleResult? {
            val existing = placementsFor(cmd.entryId).lastOrNull { it.isActive }?.let(::project) ?: return null
            val currentDetails = existing.details.orEmpty()
            val result = MarkdownChecklistMutator.toggleChecklistItem(currentDetails, cmd.lineIndex)
            val changed = result.updatedMarkdown != currentDetails
            val updated = if (changed) {
                val base = canonical.value.getValue(cmd.entryId)
                canonical.value = canonical.value + (
                    cmd.entryId to base.copy(
                        details = result.updatedMarkdown.trimEnd().takeIf { it.isNotBlank() },
                        updatedAtEpochMs = clock.incrementAndGet(),
                    )
                    )
                placementsFor(cmd.entryId).lastOrNull { it.isActive }?.let(::project) ?: existing
            } else {
                existing
            }
            return ChecklistToggleResult(
                entry = updated,
                changed = changed,
                justCompletedAll = changed && result.justCompletedAll,
                newSummary = result.newSummary,
            )
        }

        private fun toggleChecklistBySelectorInternal(
            cmd: JournalCommand.ToggleChecklistBySelector
        ): ToggleChecklistSelectorResult {
            val trimmedId = cmd.entryId.trim()
            val existing = placementsFor(trimmedId).lastOrNull { it.isActive }?.let(::project)
                ?: return ToggleChecklistSelectorResult.NotFound("No journal entry found with ID '$trimmedId'.")
            val details = existing.details.orEmpty()
            val items = MarkdownParser.parse(details).checklistItems
            if (items.isEmpty()) {
                return ToggleChecklistSelectorResult.NotFound(
                    "Journal entry '$trimmedId' does not have any checklist items."
                )
            }
            val target = if (cmd.lineIndex != null) {
                items.firstOrNull { it.lineIndex == cmd.lineIndex }
                    ?: return ToggleChecklistSelectorResult.InvalidArgument(
                        "Line index ${cmd.lineIndex} is not a checklist item in entry '$trimmedId'."
                    )
            } else {
                val query = cmd.itemText?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return ToggleChecklistSelectorResult.InvalidArgument(
                        "Either lineIndex or non-blank itemText must be provided."
                    )
                val exactMatches = items.filter { it.rawText.trim().equals(query, ignoreCase = true) }
                val candidates = exactMatches.ifEmpty {
                    items.filter { it.rawText.contains(query, ignoreCase = true) }
                }
                when (candidates.size) {
                    0 -> return ToggleChecklistSelectorResult.NotFound(
                        "No checklist item matching '$query' found in entry '$trimmedId'."
                    )
                    1 -> candidates.single()
                    else -> return ToggleChecklistSelectorResult.InvalidArgument(
                        "Multiple checklist items match '$query'; specify lineIndex to disambiguate."
                    )
                }
            }
            val refreshed = if (cmd.checked == null || target.checked != cmd.checked) {
                val updatedMarkdown = MarkdownChecklistMutator
                    .toggleChecklistItem(details, target.lineIndex)
                    .updatedMarkdown
                val base = canonical.value.getValue(trimmedId)
                canonical.value = canonical.value + (
                    trimmedId to base.copy(
                        details = updatedMarkdown.trimEnd().takeIf { it.isNotBlank() },
                        updatedAtEpochMs = clock.incrementAndGet(),
                    )
                    )
                placementsFor(trimmedId).lastOrNull { it.isActive }?.let(::project)
                    ?: return ToggleChecklistSelectorResult.NotFound(
                        "No journal entry found with ID '$trimmedId'."
                    )
            } else {
                existing
            }
            return ToggleChecklistSelectorResult.Updated(refreshed)
        }

        private fun restoreEntryInternal(entry: BulletEntry) {
            canonical.value = canonical.value + (entry.id to entry)
            val restored = placements.value.toMutableMap()
            entry.placements.forEach { restored[it.id] = it }
            placements.value = restored
        }

        private fun deleteEntryInternal(entryId: String): BulletEntry? {
            val entry = canonical.value[entryId] ?: return null
            val snapshot = entry.copy(placements = placementsFor(entryId))
            canonical.value = canonical.value - entryId
            placements.value = placements.value.filterValues { it.entryId != entryId }
            return snapshot
        }

        private fun removeHistoricalPlacementInternal(placementId: String): EntryPlacement? {
            val p = placements.value[placementId] ?: return null
            if (p.isActive) return null
            placements.value = placements.value - placementId
            return p
        }

        private fun toggleTaskCompletionInternal(entryId: String): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            val next = if (existing.canonicalStatus == TaskStatus.COMPLETED) TaskStatus.OPEN else TaskStatus.COMPLETED
            canonical.value = canonical.value + (entryId to existing.copy(status = next, canonicalStatus = next))
            return existing
        }

        private fun setEntryStatusInternal(entryId: String, status: TaskStatus): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            canonical.value = canonical.value + (
                entryId to existing.copy(
                    status = status,
                    canonicalStatus = status,
                    updatedAtEpochMs = clock.incrementAndGet(),
                )
                )
            return existing
        }

        private fun togglePriorityInternal(entryId: String): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            canonical.value = canonical.value + (entryId to existing.copy(isPriority = !existing.isPriority))
            return existing
        }

        private fun toggleInspirationInternal(entryId: String): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            canonical.value = canonical.value + (entryId to existing.copy(isInspiration = !existing.isInspiration))
            return existing
        }

        private fun moveEntryInternal(
            entryId: String,
            destination: MoveDestination,
            mode: MoveMode,
        ): MovePlacementResult? {
            val active = placementsFor(entryId).lastOrNull { it.isActive } ?: return null
            if (active.logScope == destination.scope &&
                active.logDate == destination.logDate &&
                active.yearMonth == destination.yearMonth &&
                active.hasSpecificDay == destination.hasSpecificDay
            ) {
                return null
            }

            val maxSeq = placementsFor(entryId).maxOf { it.sequenceIndex }
            val updatedPrev = active.copy(isActive = false, placementStatus = mode.toSourceStatus())
            val newP = EntryPlacement(
                id = "p-${counter.getAndIncrement()}",
                entryId = entryId,
                logScope = destination.scope,
                logDate = destination.logDate,
                yearMonth = destination.yearMonth,
                hasSpecificDay = destination.hasSpecificDay,
                placementStatus = TaskStatus.OPEN,
                sequenceIndex = maxSeq + 1,
                isActive = true,
                sortOrder = 0,
                createdAtEpochMs = clock.incrementAndGet(),
            )
            placements.value = placements.value + (active.id to updatedPrev) + (newP.id to newP)
            return MovePlacementResult(entryId, active, newP)
        }

        private fun undoMoveInternal(result: MovePlacementResult) {
            val restored = result.previousActive.copy(isActive = true, placementStatus = TaskStatus.OPEN)
            placements.value = (placements.value - result.newActive.id) + (restored.id to restored)
        }

        override suspend fun getPlacementById(placementId: String): BulletEntry? =
            placements.value[placementId]?.let(::project)

        override suspend fun getEntryById(entryId: String): BulletEntry? =
            placementsFor(entryId).lastOrNull { it.isActive }?.let(::project)

        override suspend fun getAllEntries(): List<BulletEntry> =
            canonical.value.keys.mapNotNull { entryId ->
                placementsFor(entryId).lastOrNull { it.isActive }?.let(::project)
            }

        private fun restoreBackupInternal(entries: List<BulletEntry>, replaceExisting: Boolean) {
            val cMap = if (replaceExisting) mutableMapOf() else canonical.value.toMutableMap()
            val pMap = if (replaceExisting) mutableMapOf() else placements.value.toMutableMap()
            entries.forEach { entry ->
                cMap[entry.id] = entry
                entry.placements.forEach { pMap[it.id] = it }
            }
            canonical.value = cMap
            placements.value = pMap
        }
    }
}
