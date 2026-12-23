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

import androidx.compose.ui.graphics.ImageBitmap
import com.sheepieslab.journallauncher.data.prefs.LauncherSettings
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
import com.sheepieslab.journallauncher.domain.model.DrawerItem
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.JournalViewScope
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MonthlySubTab
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.MovePlacementResult
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.components.resolveDotSwipeOffset
import com.sheepieslab.journallauncher.ui.components.shouldTriggerDotMigrateOnRelease
import com.sheepieslab.journallauncher.ui.home.ComposerState
import com.sheepieslab.journallauncher.ui.home.EntryFilter
import com.sheepieslab.journallauncher.ui.home.HomeUiEvent
import com.sheepieslab.journallauncher.ui.home.HomeViewModel
import com.sheepieslab.journallauncher.ui.home.InstalledAppsGateway
import com.sheepieslab.journallauncher.ui.home.SettingsGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class JournalRepositoryAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val initialToday = LocalDate.of(2026, 12, 22)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun migrateEntryReusesSingleCanonicalEntryAcrossPlacementsAndUndoWorks() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val events = mutableListOf<HomeUiEvent.ShowMessage>()
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val eventCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { if (it is HomeUiEvent.ShowMessage) events.add(it) }
        }
        advanceUntilIdle()

        val slack = LinkedApp(0, "com.slack", "Main", 0, "Slack", 0)
        val created = repo.addEntry(
            logDate = initialToday,
            type = BulletType.TASK,
            content = "Follow up on PR",
            details = "- [ ] Check diff\n- [ ] Approve",
            isPriority = true,
            linkedApps = listOf(slack)
        )
        advanceUntilIdle()

        val tomorrow = initialToday.plusDays(1)
        vm.migrateEntry(created, tomorrow)
        advanceUntilIdle()

        // Strictly ONE canonical entry exists.
        assertEquals(1, repo.canonicalCount())
        val placements = repo.placementsFor(created.id)
        assertEquals(2, placements.size)
        assertEquals(TaskStatus.MIGRATED, placements[0].placementStatus)
        assertFalse(placements[0].isActive)
        assertEquals(tomorrow, placements[1].logDate)
        assertTrue(placements[1].isActive)

        // Editing details updates EVERY placement immediately.
        repo.updateDetails(created.id, "- [x] Check diff\n- [ ] Approve")
        advanceUntilIdle()
        assertEquals("- [x] Check diff\n- [ ] Approve", repo.getPlacementById(placements[0].id)?.details)
        assertEquals("- [x] Check diff\n- [ ] Approve", repo.getPlacementById(placements[1].id)?.details)

        // Undo reverts to single active placement on today.
        val undoId = events.last().undoId!!
        vm.undoLastAction(undoId)
        advanceUntilIdle()
        val restoredPlacements = repo.placementsFor(created.id)
        assertEquals(1, restoredPlacements.size)
        assertEquals(initialToday, restoredPlacements.single().logDate)
        assertTrue(restoredPlacements.single().isActive)

        collector.cancel()
        eventCollector.cancel()
    }

    @Test
    fun checklistToggleEmitsCompleteTaskPromptWhenLastItemChecked() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val events = mutableListOf<HomeUiEvent.ShowMessage>()
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val eventCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { if (it is HomeUiEvent.ShowMessage) events.add(it) }
        }
        advanceUntilIdle()

        val entry = repo.addEntry(
            logDate = initialToday,
            type = BulletType.TASK,
            content = "Pack bag",
            details = "- [x] Passport\n- [ ] Charger"
        )
        advanceUntilIdle()

        vm.toggleDetailsChecklistItem(entry, lineIndex = 1)
        advanceUntilIdle()

        val updated = repo.getEntryById(entry.id)!!
        assertEquals("- [x] Passport\n- [x] Charger", updated.details)
        assertEquals(TaskStatus.OPEN, updated.canonicalStatus)

        val prompt = events.last()
        assertEquals("All 2 checklist items done", prompt.message)
        assertEquals("Complete task", prompt.actionLabel)

        vm.undoLastAction(prompt.undoId!!)
        advanceUntilIdle()
        assertEquals(TaskStatus.COMPLETED, repo.getEntryById(entry.id)!!.canonicalStatus)

        collector.cancel()
        eventCollector.cancel()
    }

    @Test
    fun futureToMonthlyToDailyFlowReflectsCompletionAndNavigates() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val jan = YearMonth.of(2027, 1)
        val slack = LinkedApp(0, "com.slack", "Main", 0, "Slack", 0)
        val futureEntry = repo.addEntry(
            logDate = jan.atDay(1),
            yearMonth = jan,
            logScope = LogScope.FUTURE,
            hasSpecificDay = false,
            type = BulletType.TASK,
            content = "Renew cert",
            linkedApps = listOf(slack)
        )
        advanceUntilIdle()

        vm.pullFutureEntryToMonthly(futureEntry)
        advanceUntilIdle()
        assertEquals(1, repo.canonicalCount())

        val monthlyPlacement = repo.placementsFor(futureEntry.id).single { it.logScope == LogScope.MONTHLY }
        vm.confirmMove(repo.getPlacementById(monthlyPlacement.id)!!, MoveDestination.Daily(initialToday), MoveMode.MIGRATE)
        advanceUntilIdle()
        assertEquals(1, repo.canonicalCount())

        val dailyPlacement = repo.placementsFor(futureEntry.id).single { it.logScope == LogScope.DAILY }
        val dailyView = repo.getPlacementById(dailyPlacement.id)!!
        vm.toggleComplete(dailyView)
        advanceUntilIdle()

        val futureLineage = vm.uiState.value.lineageByPlacementId[futureEntry.placementId]!!
        assertEquals("✓ Done · Daily · Dec 22", futureLineage.forwardLabel)
        assertEquals(dailyPlacement.id, futureLineage.forwardTargetPlacementId)

        val monthlyLineage = vm.uiState.value.lineageByPlacementId[monthlyPlacement.id]!!
        assertEquals("From Future · Jan 2027", monthlyLineage.originLabel)
        assertEquals("✓ Done · Daily · Dec 22", monthlyLineage.forwardLabel)

        vm.navigateToPlacement(futureEntry.placementId)
        runCurrent()
        assertEquals(JournalViewScope.FUTURE, vm.uiState.value.activeScope)
        assertEquals(futureEntry.placementId, vm.uiState.value.highlightedPlacementId)
        advanceUntilIdle()
        assertNull(vm.uiState.value.highlightedPlacementId)

        // Removing historical placement keeps active canonical entry intact.
        vm.removeHistoricalPlacement(repo.getPlacementById(futureEntry.placementId)!!)
        advanceUntilIdle()
        assertEquals(1, repo.canonicalCount())
        assertEquals(2, repo.placementsFor(futureEntry.id).size)

        collector.cancel()
    }

    @Test
    fun monthlyCalendarAggregatesActiveDailyCountsAndMilestones() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val dec = YearMonth.of(2026, 12)
        val d22 = LocalDate.of(2026, 12, 22)
        repo.addEntry(d22, BulletType.EVENT, "Standup", eventTimeMinutes = 600, logScope = LogScope.DAILY, yearMonth = dec)
        val t1 = repo.addEntry(d22, BulletType.TASK, "Ship PR", isPriority = true, logScope = LogScope.DAILY, yearMonth = dec)
        val t2 = repo.addEntry(d22, BulletType.TASK, "Write docs", logScope = LogScope.DAILY, yearMonth = dec)
        repo.toggleTaskCompletion(t2.id)
        repo.addEntry(d22, BulletType.NOTE, "Note", logScope = LogScope.DAILY, yearMonth = dec)
        repo.addEntry(d22, BulletType.EVENT, "Milestone", logScope = LogScope.MONTHLY, yearMonth = dec, hasSpecificDay = true)
        advanceUntilIdle()

        // Migrating t1 away should decrement Dec 22 active Daily task total cleanly.
        vm.migrateEntry(t1, d22.plusDays(1))
        advanceUntilIdle()

        val day22 = vm.uiState.value.monthlyCalendarDays.first { it.date == d22 }
        assertEquals(1, day22.monthlyEntries.size)
        assertEquals(1, day22.dailyEvents.size)
        assertEquals(1, day22.dailyTasksTotal)
        assertEquals(1, day22.dailyTasksCompleted)
        assertFalse(day22.hasOpenDailyPriority)
        assertEquals(1, day22.dailyNotesCount)

        collector.cancel()
    }

    @Test
    fun dismissTopOverlayStepsFromFutureToDailyToToday() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.selectDate(initialToday.minusDays(2))
        vm.setActiveScope(JournalViewScope.FUTURE)
        advanceUntilIdle()
        assertEquals(JournalViewScope.FUTURE, vm.uiState.value.activeScope)

        assertTrue(vm.dismissTopOverlay())
        advanceUntilIdle()
        assertEquals(JournalViewScope.DAILY, vm.uiState.value.activeScope)
        assertEquals(initialToday.minusDays(2), vm.uiState.value.selectedDate)

        assertTrue(vm.dismissTopOverlay())
        advanceUntilIdle()
        assertEquals(initialToday, vm.uiState.value.selectedDate)

        assertFalse(vm.dismissTopOverlay())

        collector.cancel()
    }

    @Test
    fun filterAndHideCompletedUpdateUiState() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val t = repo.addEntry(initialToday, BulletType.TASK, "Task A", isPriority = true)
        repo.addEntry(initialToday, BulletType.NOTE, "Note B")
        repo.toggleTaskCompletion(t.id)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.entries.size)
        vm.setHideCompletedTasks(true)
        advanceUntilIdle()
        assertEquals(listOf("Note B"), vm.uiState.value.entries.map { it.content })

        vm.setHideCompletedTasks(false)
        vm.setFilter(EntryFilter.PRIORITY)
        advanceUntilIdle()
        assertEquals(listOf("Task A"), vm.uiState.value.entries.map { it.content })

        vm.setMonthlySubTab(MonthlySubTab.TASKS)
        advanceUntilIdle()
        assertEquals(MonthlySubTab.TASKS, vm.uiState.value.monthlySubTab)

        assertEquals(false, vm.uiState.value.settings.eInkMode)
        vm.setEInkMode(true)
        advanceUntilIdle()
        assertEquals(true, vm.uiState.value.settings.eInkMode)
        vm.setEInkMode(false)
        advanceUntilIdle()
        assertEquals(false, vm.uiState.value.settings.eInkMode)

        collector.cancel()
    }

    @Test
    fun dailyWindowPreloadsAdjacentDaysAndAppliesFiltersAcrossDates() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val yesterday = initialToday.minusDays(1)
        val tomorrow = initialToday.plusDays(1)
        val threeDaysAhead = initialToday.plusDays(3)

        val yTask = repo.addEntry(yesterday, BulletType.TASK, "Yesterday open")
        val yDone = repo.addEntry(yesterday, BulletType.TASK, "Yesterday done")
        repo.toggleTaskCompletion(yDone.id)
        val tNote = repo.addEntry(initialToday, BulletType.NOTE, "Today note")
        val tmTask = repo.addEntry(tomorrow, BulletType.TASK, "Tomorrow open")
        repo.addEntry(threeDaysAhead, BulletType.TASK, "Outside window")
        advanceUntilIdle()

        assertEquals(listOf(yTask.id, yDone.id), vm.uiState.value.dailyEntriesByDate[yesterday]?.map { it.id })
        assertEquals(2, vm.uiState.value.dailyTotalCountByDate[yesterday])
        assertEquals(listOf(tNote.id), vm.uiState.value.dailyEntriesByDate[initialToday]?.map { it.id })
        assertEquals(listOf(tmTask.id), vm.uiState.value.dailyEntriesByDate[tomorrow]?.map { it.id })
        assertNull(vm.uiState.value.dailyEntriesByDate[threeDaysAhead])

        vm.setFilter(EntryFilter.TASKS)
        advanceUntilIdle()
        assertEquals(listOf(yTask.id, yDone.id), vm.uiState.value.dailyEntriesByDate[yesterday]?.map { it.id })
        assertTrue(vm.uiState.value.dailyEntriesByDate[initialToday].isNullOrEmpty())
        assertEquals(1, vm.uiState.value.dailyTotalCountByDate[initialToday])
        assertEquals(listOf(tmTask.id), vm.uiState.value.dailyEntriesByDate[tomorrow]?.map { it.id })

        settings.setHideCompletedTasks(true)
        advanceUntilIdle()
        assertEquals(listOf(yTask.id), vm.uiState.value.dailyEntriesByDate[yesterday]?.map { it.id })
        assertEquals(2, vm.uiState.value.dailyTotalCountByDate[yesterday])
        assertEquals(listOf(tmTask.id), vm.uiState.value.dailyEntriesByDate[tomorrow]?.map { it.id })

        collector.cancel()
    }

    @Test
    fun dockSlotConfigurationUpdatesAndPersistsFourSlots() = runTest {
        val phone = InstalledApp("com.google.android.dialer", "Main", 0, "Phone", isWorkProfile = false)
        val messages = InstalledApp("com.google.android.apps.messaging", "Main", 0, "Messages", isWorkProfile = false)
        val chrome = InstalledApp("com.android.chrome", "Main", 0, "Chrome", isWorkProfile = false)
        val camera = InstalledApp("com.google.android.GoogleCamera", "Main", 0, "Camera", isWorkProfile = false)
        val slack = InstalledApp("com.slack", "Main", 0, "Slack", isWorkProfile = false)

        val appsGateway = FakeAppsGateway(listOf(phone, messages, chrome, camera, slack))
        val settingsGateway = FakeSettingsGateway()
        val store = FakeJournalStore()
        val vm = HomeViewModel(store, store, settingsGateway, appsGateway, initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf(phone, messages, chrome, camera), vm.uiState.value.dockSlots)

        vm.selectAppForDockSlot(slotIndex = 2, app = slack)
        advanceUntilIdle()
        assertEquals(listOf(phone, messages, slack, camera), vm.uiState.value.dockSlots)

        vm.saveDockApps(listOf(slack.toLinkedApp(0), phone.toLinkedApp(1)))
        advanceUntilIdle()
        assertEquals(listOf(slack, phone, null, null), vm.uiState.value.dockSlots)

        collector.cancel()
    }

    @Test
    fun openEntryByIdAndOpenDateFromIntentDismissOverlaysAndFocusTarget() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val futureDate = LocalDate.of(2027, 2, 14)
        val entry = repo.addEntry(
            logDate = futureDate,
            type = BulletType.TASK,
            content = "Plan Valentine dinner",
            logScope = LogScope.FUTURE,
            yearMonth = YearMonth.of(2027, 2),
            hasSpecificDay = true
        )
        advanceUntilIdle()

        vm.setSearchVisible(true)
        vm.setSettingsVisible(true)
        vm.openEntryById(entry.id)
        runCurrent()

        assertFalse(vm.uiState.value.showSearch)
        assertFalse(vm.uiState.value.showSettings)
        assertEquals(JournalViewScope.FUTURE, vm.uiState.value.activeScope)
        assertEquals(entry.placementId, vm.uiState.value.highlightedPlacementId)
        advanceUntilIdle()
        assertNull(vm.uiState.value.highlightedPlacementId)

        val targetDate = initialToday.plusDays(3)
        vm.setAppDrawerVisible(true)
        vm.openDateFromIntent(targetDate)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showAppDrawer)
        assertEquals(JournalViewScope.DAILY, vm.uiState.value.activeScope)
        assertEquals(targetDate, vm.uiState.value.selectedDate)

        collector.cancel()
    }

    @Test
    fun completedMigratedAndScheduledEntriesMoveToBottomPreservingRelativeOrder() = runTest {
        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Daily log: mix of open, completed, migrated, scheduled, event, and note.
        val doneTask = repo.addEntry(initialToday, BulletType.TASK, "Done task")
        val doneTask2 = repo.addEntry(initialToday, BulletType.TASK, "Done task 2")
        repo.addEntry(initialToday, BulletType.TASK, "Open task")
        val migratedTask = repo.addEntry(initialToday, BulletType.TASK, "Migrated task")
        val scheduledTask = repo.addEntry(initialToday, BulletType.TASK, "Scheduled task")
        repo.addEntry(initialToday, BulletType.EVENT, "Open event")
        repo.addEntry(initialToday, BulletType.NOTE, "Open note")
        repo.toggleTaskCompletion(doneTask.id)
        repo.toggleTaskCompletion(doneTask2.id)
        vm.confirmMove(migratedTask, MoveDestination.Daily(initialToday.plusDays(1)), MoveMode.MIGRATE)
        vm.confirmMove(scheduledTask, MoveDestination.Daily(initialToday.plusDays(5)), MoveMode.SCHEDULE)
        advanceUntilIdle()

        assertEquals(
            listOf(
                "Open task",
                "Open event",
                "Open note",
                "Scheduled task",
                "Migrated task",
                "Done task",
                "Done task 2"
            ),
            vm.uiState.value.entries.map { it.content }
        )

        // Reopening restores original relative position ahead of openTask.
        repo.toggleTaskCompletion(doneTask.id)
        advanceUntilIdle()
        assertEquals(
            listOf(
                "Done task",
                "Open task",
                "Open event",
                "Open note",
                "Scheduled task",
                "Migrated task",
                "Done task 2"
            ),
            vm.uiState.value.entries.map { it.content }
        )

        // Monthly tasks: scheduled -> migrated -> finished below open.
        val dec = YearMonth.of(2026, 12)
        val mDone = repo.addEntry(dec.atDay(1), BulletType.TASK, "M done", logScope = LogScope.MONTHLY, yearMonth = dec, hasSpecificDay = false)
        val mOpen = repo.addEntry(dec.atDay(1), BulletType.TASK, "M open", logScope = LogScope.MONTHLY, yearMonth = dec, hasSpecificDay = false)
        val mMigrated = repo.addEntry(dec.atDay(1), BulletType.TASK, "M migrated", logScope = LogScope.MONTHLY, yearMonth = dec, hasSpecificDay = false)
        val mScheduled = repo.addEntry(dec.atDay(1), BulletType.TASK, "M scheduled", logScope = LogScope.MONTHLY, yearMonth = dec, hasSpecificDay = false)
        repo.toggleTaskCompletion(mDone.id)
        vm.confirmMove(mMigrated, MoveDestination.Daily(initialToday.plusDays(2)), MoveMode.MIGRATE)
        vm.confirmMove(mScheduled, MoveDestination.Daily(initialToday.plusDays(4)), MoveMode.SCHEDULE)
        advanceUntilIdle()

        assertEquals(
            listOf(mOpen.content, mScheduled.content, mMigrated.content, mDone.content),
            vm.uiState.value.monthlyTasks.map { it.content }
        )

        // Future log bucket: scheduled -> migrated -> finished below open.
        val jan = YearMonth.of(2027, 1)
        val fDone = repo.addEntry(jan.atDay(1), BulletType.TASK, "F done", logScope = LogScope.FUTURE, yearMonth = jan, hasSpecificDay = false)
        val fMigrated = repo.addEntry(jan.atDay(1), BulletType.TASK, "F migrated", logScope = LogScope.FUTURE, yearMonth = jan, hasSpecificDay = false)
        val fScheduled = repo.addEntry(jan.atDay(1), BulletType.TASK, "F scheduled", logScope = LogScope.FUTURE, yearMonth = jan, hasSpecificDay = false)
        val fOpen = repo.addEntry(jan.atDay(1), BulletType.TASK, "F open", logScope = LogScope.FUTURE, yearMonth = jan, hasSpecificDay = false)
        repo.toggleTaskCompletion(fDone.id)
        vm.confirmMove(fMigrated, MoveDestination.MonthlyTask(jan), MoveMode.MIGRATE)
        vm.confirmMove(fScheduled, MoveDestination.MonthlyTask(jan), MoveMode.SCHEDULE)
        advanceUntilIdle()

        val janBucket = vm.uiState.value.futureBuckets.first { it.yearMonth == jan }
        assertEquals(
            listOf(fOpen.content, fScheduled.content, fMigrated.content, fDone.content),
            janBucket.entries.map { it.content }
        )

        collector.cancel()
    }

    @Test
    fun cancelRestoreAndUndoRemainTransitiveAndPreserveHistory() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val events = mutableListOf<HomeUiEvent>()
        val eventCollector = backgroundScope.launch { vm.events.collect { events.add(it) } }
        advanceUntilIdle()

        val entry = repo.addEntry(initialToday, BulletType.TASK, "Ship fix")
        val tomorrow = initialToday.plusDays(1)
        vm.migrateEntry(entry, tomorrow)
        advanceUntilIdle()

        val historicalOnToday = vm.uiState.value.entries.single { it.id == entry.id }
        assertEquals(false, historicalOnToday.isActivePlacement)
        assertEquals(TaskStatus.MIGRATED, historicalOnToday.status)
        assertEquals(TaskStatus.OPEN, historicalOnToday.canonicalStatus)

        // Cancel from the historical placement and undo: must keep both placements intact.
        vm.cancelOrRestoreEntry(historicalOnToday)
        advanceUntilIdle()

        val cancelledHistorical = vm.uiState.value.entries.single { it.id == entry.id }
        assertEquals(TaskStatus.MIGRATED, cancelledHistorical.status)
        assertEquals(TaskStatus.CANCELLED, cancelledHistorical.canonicalStatus)

        val undoId = (events.last() as HomeUiEvent.ShowMessage).undoId!!
        vm.undoLastAction(undoId)
        advanceUntilIdle()

        val afterUndo = vm.uiState.value.entries.single { it.id == entry.id }
        assertEquals(TaskStatus.MIGRATED, afterUndo.status)
        assertEquals(TaskStatus.OPEN, afterUndo.canonicalStatus)
        assertEquals(2, repo.getEntryById(entry.id)?.placements?.size)

        // Cancel again and restore directly from the historical placement.
        vm.cancelOrRestoreEntry(afterUndo)
        advanceUntilIdle()
        val cancelledAgain = vm.uiState.value.entries.single { it.id == entry.id }
        assertEquals(TaskStatus.CANCELLED, cancelledAgain.canonicalStatus)

        vm.cancelOrRestoreEntry(cancelledAgain)
        advanceUntilIdle()

        val restoredHistorical = vm.uiState.value.entries.single { it.id == entry.id }
        assertEquals(TaskStatus.MIGRATED, restoredHistorical.status)
        assertEquals(TaskStatus.OPEN, restoredHistorical.canonicalStatus)
        assertEquals(TaskStatus.OPEN, repo.getEntryById(entry.id)?.canonicalStatus)
        assertEquals(2, repo.getEntryById(entry.id)?.placements?.size)

        eventCollector.cancel()
        collector.cancel()
    }

    @Test
    fun systemDateChangedAdvancesTodaySelectionMonthAndOpenComposer() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val dec31 = LocalDate.of(2026, 12, 31)
        val jan1 = LocalDate.of(2027, 1, 1)
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = dec31)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.openNewEntryComposer()
        advanceUntilIdle()
        val initialComposer = vm.uiState.value.composerState as ComposerState.Creating
        assertEquals(dec31, initialComposer.logDate)

        vm.onSystemDateChanged(jan1)
        advanceUntilIdle()

        assertEquals(jan1, vm.uiState.value.today)
        assertEquals(jan1, vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2027, 1), vm.uiState.value.selectedMonth)
        val rolledComposer = vm.uiState.value.composerState as ComposerState.Creating
        assertEquals(jan1, rolledComposer.logDate)
        assertEquals(YearMonth.of(2027, 1), rolledComposer.yearMonth)

        // A composer targeting a manually selected non-today date stays untouched.
        val futureDay = LocalDate.of(2027, 1, 10)
        vm.openNewEntryComposer(dateOverride = futureDay, monthOverride = YearMonth.of(2027, 1))
        advanceUntilIdle()
        vm.onSystemDateChanged(LocalDate.of(2027, 1, 2))
        advanceUntilIdle()
        val manualComposer = vm.uiState.value.composerState as ComposerState.Creating
        assertEquals(futureDay, manualComposer.logDate)

        collector.cancel()
    }

    @Test
    fun jsonExportAndImportOnlyAffectEntriesAndKeepSettingsAndDrawerLocal() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        settings.setEInkMode(true)
        settings.setHideCompletedTasks(true)
        settings.setWallpaperScrimAlpha(0.72f)
        val localDock = listOf("com.local/Main/0", "com.notes/Main/0")
        settings.setPinnedAppKeys(localDock)
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        repo.addEntry(initialToday, BulletType.TASK, "Original local entry")
        advanceUntilIdle()

        val exportStream = java.io.ByteArrayOutputStream()
        vm.exportJsonBackup(exportStream)
        advanceUntilIdle()
        val exportedJson = exportStream.toString(Charsets.UTF_8.name())
        assertTrue(exportedJson.contains("Original local entry"))
        assertFalse(exportedJson.contains("\"settings\""))
        assertFalse(exportedJson.contains("pinnedAppKeys"))

        val incomingLegacyJson = """
            {
              "schemaVersion": 3,
              "exportedAtEpochMs": 9999,
              "entries": [
                {
                  "id": "remote-1",
                  "logDate": "2026-12-22",
                  "yearMonth": "2026-12",
                  "logScope": "DAILY",
                  "hasSpecificDay": true,
                  "type": "TASK",
                  "status": "OPEN",
                  "content": "Restored remote entry",
                  "placements": [
                    {
                      "id": "rp-1",
                      "entryId": "remote-1",
                      "logScope": "DAILY",
                      "logDate": "2026-12-22",
                      "yearMonth": "2026-12",
                      "hasSpecificDay": true,
                      "placementStatus": "OPEN",
                      "sequenceIndex": 0,
                      "isActive": true,
                      "sortOrder": 0,
                      "createdAtEpochMs": 100
                    }
                  ],
                  "createdAtEpochMs": 100,
                  "updatedAtEpochMs": 200
                }
              ],
              "settings": {
                "wallpaperScrimAlpha": 0.1,
                "hideCompletedTasks": false,
                "eInkMode": false,
                "pinnedAppKeys": ["com.remote/Main/0"]
              }
            }
        """.trimIndent()

        vm.importJsonBackup(
            java.io.ByteArrayInputStream(incomingLegacyJson.toByteArray(Charsets.UTF_8)),
            replaceExisting = true
        )
        advanceUntilIdle()

        assertEquals(listOf("Restored remote entry"), repo.getAllEntries().map { it.content })
        assertEquals(true, vm.uiState.value.settings.eInkMode)
        assertEquals(true, vm.uiState.value.settings.hideCompletedTasks)
        assertEquals(0.72f, vm.uiState.value.settings.wallpaperScrimAlpha)
        assertEquals(localDock, vm.uiState.value.settings.pinnedAppKeys)

        collector.cancel()
    }

    @Test
    fun dayCrossingAutoMigratesOpenDailyTasksOnlyAndSupportsUndo() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val dec22 = LocalDate.of(2026, 12, 22)
        val dec23 = LocalDate.of(2026, 12, 23)
        val dec24 = LocalDate.of(2026, 12, 24)
        val decYm = YearMonth.of(2026, 12)
        val janYm = YearMonth.of(2027, 1)

        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = dec22)
        val events = mutableListOf<HomeUiEvent.ShowMessage>()
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val eventCollector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { if (it is HomeUiEvent.ShowMessage) events.add(it) }
        }
        advanceUntilIdle()

        val openTask1 = repo.addEntry(dec22, BulletType.TASK, "Open task 1")
        val openTask2 = repo.addEntry(dec22, BulletType.TASK, "Open task 2")
        val doneTask = repo.addEntry(dec22, BulletType.TASK, "Done task")
        repo.toggleTaskCompletion(doneTask.id)
        val cancelledTask = repo.addEntry(dec22, BulletType.TASK, "Cancelled task")
        repo.dispatch(JournalCommand.SetEntryStatus(cancelledTask.id, TaskStatus.CANCELLED))
        val eventEntry = repo.addEntry(dec22, BulletType.EVENT, "Dentist")
        val noteEntry = repo.addEntry(dec22, BulletType.NOTE, "Idea")
        val monthlyTask = repo.addEntry(
            decYm.atDay(1), BulletType.TASK, "Monthly task",
            logScope = LogScope.MONTHLY, yearMonth = decYm, hasSpecificDay = false
        )
        val futureTask = repo.addEntry(
            janYm.atDay(1), BulletType.TASK, "Future task",
            logScope = LogScope.FUTURE, yearMonth = janYm, hasSpecificDay = false
        )
        val alreadyScheduledFutureDaily = repo.addEntry(dec24, BulletType.TASK, "Future daily")
        advanceUntilIdle()

        // Live forward day crossing migrates only the 2 open Daily tasks.
        vm.onSystemDateChanged(dec23)
        advanceUntilIdle()

        assertEquals(dec23, vm.uiState.value.today)
        assertEquals(dec23, vm.uiState.value.settings.lastAutoMigratedDate)
        assertEquals(
            listOf(openTask1.id, openTask2.id),
            repo.placementsFor(openTask1.id).filter { it.isActive }.map { it.entryId } +
                repo.placementsFor(openTask2.id).filter { it.isActive }.map { it.entryId }
        )
        assertEquals(dec23, repo.getEntryById(openTask1.id)!!.logDate)
        assertEquals(dec23, repo.getEntryById(openTask2.id)!!.logDate)
        assertEquals(TaskStatus.MIGRATED, repo.placementsFor(openTask1.id).first().placementStatus)
        assertEquals(dec22, repo.getEntryById(doneTask.id)!!.logDate)
        assertEquals(dec22, repo.getEntryById(cancelledTask.id)!!.logDate)
        assertEquals(dec22, repo.getEntryById(eventEntry.id)!!.logDate)
        assertEquals(dec22, repo.getEntryById(noteEntry.id)!!.logDate)
        assertEquals(LogScope.MONTHLY, repo.getEntryById(monthlyTask.id)!!.logScope)
        assertEquals(LogScope.FUTURE, repo.getEntryById(futureTask.id)!!.logScope)
        assertEquals(dec24, repo.getEntryById(alreadyScheduledFutureDaily.id)!!.logDate)

        // Same-day repeated call is a no-op.
        val countAfterRollover = repo.placementsFor(openTask1.id).size
        vm.onSystemDateChanged(dec23)
        advanceUntilIdle()
        assertEquals(countAfterRollover, repo.placementsFor(openTask1.id).size)

        // Undo reverts migrated tasks back to dec22 without re-migrating.
        val undoEvent = events.last()
        assertEquals("Migrated 2 open tasks to today", undoEvent.message)
        vm.undoLastAction(undoEvent.undoId!!)
        advanceUntilIdle()
        assertEquals(dec22, repo.getEntryById(openTask1.id)!!.logDate)
        assertEquals(dec22, repo.getEntryById(openTask2.id)!!.logDate)
        assertEquals(1, repo.placementsFor(openTask1.id).size)
        assertEquals(dec23, vm.uiState.value.settings.lastAutoMigratedDate)

        // Backward clock shift is a safe no-op.
        vm.onSystemDateChanged(dec22)
        advanceUntilIdle()
        assertEquals(dec23, vm.uiState.value.settings.lastAutoMigratedDate)
        assertEquals(1, repo.placementsFor(openTask1.id).size)

        eventCollector.cancel()
        collector.cancel()
    }

    @Test
    fun coldStartOnNewDayAutoMigratesOpenDailyTasksFromPreviousDay() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val dec20 = LocalDate.of(2026, 12, 20)
        val dec22 = LocalDate.of(2026, 12, 22)
        val dec24 = LocalDate.of(2026, 12, 24)

        settings.setLastAutoMigratedDate(dec22)
        val older = repo.addEntry(dec20, BulletType.TASK, "Older open")
        val lastActive = repo.addEntry(dec22, BulletType.TASK, "Last day open")
        val done = repo.addEntry(dec22, BulletType.TASK, "Done")
        repo.toggleTaskCompletion(done.id)

        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = dec24)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(dec24, vm.uiState.value.settings.lastAutoMigratedDate)
        assertEquals(dec24, repo.getEntryById(older.id)!!.logDate)
        assertEquals(dec24, repo.getEntryById(lastActive.id)!!.logDate)
        assertEquals(2, repo.placementsFor(older.id).size)
        assertEquals(2, repo.placementsFor(lastActive.id).size)
        assertEquals(dec22, repo.getEntryById(done.id)!!.logDate)

        collector.cancel()
    }

    @Test
    fun migrateEntryToNextDayMovesRelativeToEntryDateAcrossPastTodayAndFutureDays() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val pastDate = LocalDate.of(2026, 12, 20)
        val tomorrowDate = initialToday.plusDays(1) // 2026-12-23
        val futureDate = LocalDate.of(2026, 12, 28)
        val decYm = YearMonth.of(2026, 12)

        val pastTask = repo.addEntry(pastDate, BulletType.TASK, "Past task")
        val todayTask = repo.addEntry(initialToday, BulletType.TASK, "Today task")
        val tomorrowTask = repo.addEntry(tomorrowDate, BulletType.TASK, "Tomorrow task")
        val futureTask = repo.addEntry(futureDate, BulletType.TASK, "Future task")
        val monthlyTask = repo.addEntry(
            decYm.atDay(1),
            BulletType.TASK,
            "Monthly task",
            logScope = LogScope.MONTHLY,
            yearMonth = decYm,
            hasSpecificDay = false
        )
        advanceUntilIdle()

        vm.migrateEntryToNextDay(pastTask)
        vm.migrateEntryToNextDay(todayTask)
        vm.migrateEntryToNextDay(tomorrowTask)
        vm.migrateEntryToNextDay(futureTask)
        vm.migrateEntryToNextDay(monthlyTask)
        advanceUntilIdle()

        assertEquals(pastDate.plusDays(1), repo.getEntryById(pastTask.id)!!.logDate)
        assertEquals(tomorrowDate, repo.getEntryById(todayTask.id)!!.logDate)
        assertEquals(tomorrowDate.plusDays(1), repo.getEntryById(tomorrowTask.id)!!.logDate)
        assertEquals(futureDate.plusDays(1), repo.getEntryById(futureTask.id)!!.logDate)
        assertEquals(LogScope.DAILY, repo.getEntryById(monthlyTask.id)!!.logScope)
        assertEquals(tomorrowDate, repo.getEntryById(monthlyTask.id)!!.logDate)

        collector.cancel()
    }

    @Test
    fun autosaveEditingEntryPersistsWithoutClosingComposerAndRevertRestoresInitialSnapshot() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val slack = LinkedApp(0L, "com.slack", "Main", 0L, "Slack", 0)
        val github = LinkedApp(0L, "com.github", "Main", 0L, "GitHub", 0)
        val created = repo.addEntry(
            logDate = initialToday,
            type = BulletType.EVENT,
            content = "Design review",
            details = "- [ ] Prepare slides",
            eventTimeMinutes = 600,
            isPriority = true,
            isInspiration = false,
            linkedApps = listOf(slack)
        )
        advanceUntilIdle()

        vm.openEditComposer(created)
        advanceUntilIdle()
        assertEquals(ComposerState.Editing(created), vm.uiState.value.composerState)

        // Autosave updates persisted entry without closing the edit composer.
        val nextDay = initialToday.plusDays(1)
        vm.autosaveEditingEntry(
            originalEntry = created,
            targetScope = LogScope.DAILY,
            targetDate = nextDay,
            targetYearMonth = YearMonth.from(nextDay),
            hasSpecificDay = true,
            type = BulletType.TASK,
            content = "  Updated design follow-up  ",
            details = "- [x] Prepare slides\n- [ ] Share notes  ",
            eventTimeMinutes = 750,
            isPriority = false,
            isInspiration = true,
            linkedApps = listOf(github)
        )
        advanceUntilIdle()

        assertEquals(ComposerState.Editing(created), vm.uiState.value.composerState)
        val saved = repo.getEntryById(created.id)!!
        assertEquals(BulletType.TASK, saved.type)
        assertEquals("Updated design follow-up", saved.content)
        assertEquals("- [x] Prepare slides\n- [ ] Share notes", saved.details)
        assertNull(saved.eventTimeMinutes)
        assertFalse(saved.isPriority)
        assertTrue(saved.isInspiration)
        assertEquals(listOf(github), saved.linkedApps)

        // Blank title is ignored so stored content is never wiped.
        vm.autosaveEditingEntry(
            originalEntry = created,
            targetScope = LogScope.DAILY,
            targetDate = nextDay,
            targetYearMonth = YearMonth.from(nextDay),
            hasSpecificDay = true,
            type = BulletType.TASK,
            content = "   ",
            details = null,
            eventTimeMinutes = null,
            isPriority = false,
            isInspiration = false,
            linkedApps = emptyList()
        )
        advanceUntilIdle()
        assertEquals("Updated design follow-up", repo.getEntryById(created.id)!!.content)

        // Revert restores every field back to the opening snapshot while staying in edit mode.
        vm.revertEditingEntry(created)
        advanceUntilIdle()

        assertEquals(ComposerState.Editing(created), vm.uiState.value.composerState)
        val reverted = repo.getEntryById(created.id)!!
        assertEquals(BulletType.EVENT, reverted.type)
        assertEquals("Design review", reverted.content)
        assertEquals("- [ ] Prepare slides", reverted.details)
        assertEquals(600, reverted.eventTimeMinutes)
        assertTrue(reverted.isPriority)
        assertFalse(reverted.isInspiration)
        assertEquals(listOf(slack), reverted.linkedApps)

        collector.cancel()
    }

    @Test
    fun editShortcutsFlushAutosaveBeforeToggleCompleteAndMove() = runTest {
        val repo = FakeJournalStore()
        val settings = FakeSettingsGateway()
        val vm = HomeViewModel(repo, repo, settings, FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val first = repo.addEntry(
            logDate = initialToday,
            type = BulletType.TASK,
            content = "Original task",
            details = "Initial notes"
        )
        val second = repo.addEntry(
            logDate = initialToday,
            type = BulletType.TASK,
            content = "Move me"
        )
        advanceUntilIdle()

        // Done shortcut: autosave flush immediately followed by toggleComplete preserves both.
        vm.autosaveEditingEntry(
            originalEntry = first,
            targetScope = LogScope.DAILY,
            targetDate = initialToday,
            targetYearMonth = YearMonth.from(initialToday),
            hasSpecificDay = true,
            type = BulletType.TASK,
            content = "Updated task before done",
            details = "Final notes",
            eventTimeMinutes = null,
            isPriority = false,
            isInspiration = false,
            linkedApps = emptyList()
        )
        vm.toggleComplete(first)
        advanceUntilIdle()

        val savedFirst = repo.getEntryById(first.id)!!
        assertEquals("Updated task before done", savedFirst.content)
        assertEquals("Final notes", savedFirst.details)
        assertEquals(TaskStatus.COMPLETED, savedFirst.status)

        // Migrate shortcut: autosave flush immediately followed by confirmMove preserves both.
        val tomorrow = initialToday.plusDays(1)
        vm.autosaveEditingEntry(
            originalEntry = second,
            targetScope = LogScope.DAILY,
            targetDate = initialToday,
            targetYearMonth = YearMonth.from(initialToday),
            hasSpecificDay = true,
            type = BulletType.TASK,
            content = "Updated task before migrate",
            details = null,
            eventTimeMinutes = null,
            isPriority = false,
            isInspiration = false,
            linkedApps = emptyList()
        )
        vm.confirmMove(second, MoveDestination.Daily(tomorrow), MoveMode.MIGRATE)
        advanceUntilIdle()

        val savedSecond = repo.getEntryById(second.id)!!
        assertEquals("Updated task before migrate", savedSecond.content)
        assertEquals(tomorrow, savedSecond.logDate)
        val secondPlacements = repo.placementsFor(second.id)
        assertEquals(2, secondPlacements.size)
        assertEquals(TaskStatus.MIGRATED, secondPlacements.first().placementStatus)

        collector.cancel()
    }

    @Test
    fun dotSwipeOffsetAndReleaseThresholdLogicAndNonTaskToggleComplete() = runTest {
        assertEquals(0f, resolveDotSwipeOffset(totalDxPx = -20f, touchSlopPx = 12f, maxOffsetPx = 200f))
        assertEquals(0f, resolveDotSwipeOffset(totalDxPx = 12f, touchSlopPx = 12f, maxOffsetPx = 200f))
        assertEquals(88f, resolveDotSwipeOffset(totalDxPx = 100f, touchSlopPx = 12f, maxOffsetPx = 200f))
        assertEquals(200f, resolveDotSwipeOffset(totalDxPx = 400f, touchSlopPx = 12f, maxOffsetPx = 200f))

        assertFalse(shouldTriggerDotMigrateOnRelease(dragOffsetPx = 119f, thresholdPx = 120f))
        assertTrue(shouldTriggerDotMigrateOnRelease(dragOffsetPx = 120f, thresholdPx = 120f))
        assertTrue(shouldTriggerDotMigrateOnRelease(dragOffsetPx = 180f, thresholdPx = 120f))

        val repo = FakeJournalStore()
        val vm = HomeViewModel(repo, repo, FakeSettingsGateway(), FakeAppsGateway(), initialToday = initialToday)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val event = repo.addEntry(initialToday, BulletType.EVENT, "Standup")
        val note = repo.addEntry(initialToday, BulletType.NOTE, "Design thought")
        advanceUntilIdle()

        vm.toggleComplete(event)
        vm.toggleComplete(note)
        advanceUntilIdle()
        assertEquals(TaskStatus.COMPLETED, repo.getEntryById(event.id)!!.status)
        assertEquals(TaskStatus.COMPLETED, repo.getEntryById(note.id)!!.status)

        vm.toggleComplete(event)
        vm.toggleComplete(note)
        advanceUntilIdle()
        assertEquals(TaskStatus.OPEN, repo.getEntryById(event.id)!!.status)
        assertEquals(TaskStatus.OPEN, repo.getEntryById(note.id)!!.status)

        collector.cancel()
    }

    private class FakeSettingsGateway : SettingsGateway {
        private val flow = MutableStateFlow(LauncherSettings())
        override val settings: Flow<LauncherSettings> = flow
        override suspend fun setWallpaperScrimAlpha(alpha: Float) {
            flow.value = flow.value.copy(wallpaperScrimAlpha = alpha)
        }
        override suspend fun setHideCompletedTasks(hide: Boolean) {
            flow.value = flow.value.copy(hideCompletedTasks = hide)
        }
        override suspend fun setEInkMode(enabled: Boolean) {
            flow.value = flow.value.copy(eInkMode = enabled)
        }
        override suspend fun togglePinnedApp(appKey: String) {
            val current = flow.value.pinnedAppKeys
            flow.value = flow.value.copy(
                pinnedAppKeys = if (appKey in current) current - appKey else (current + appKey).take(4),
                hasConfiguredDock = true
            )
        }
        override suspend fun setPinnedAppKeys(keys: List<String>) {
            flow.value = flow.value.copy(
                pinnedAppKeys = keys.distinct().take(4),
                hasConfiguredDock = true
            )
        }
        override suspend fun setDrawerLayout(profile: Int, cells: Map<Int, DrawerItem>, dockKeys: List<String>?) {
            flow.value = flow.value.copy(
                drawerLayouts = flow.value.drawerLayouts + (profile to cells),
                pinnedAppKeys = dockKeys ?: flow.value.pinnedAppKeys,
            )
        }
        override suspend fun setLastBackupEpochMs(epochMs: Long) {
            flow.value = flow.value.copy(lastBackupEpochMs = epochMs)
        }
        override suspend fun setLastAutoMigratedDate(date: LocalDate) {
            flow.value = flow.value.copy(lastAutoMigratedDate = date)
        }
    }

    private class FakeAppsGateway(
        initialApps: List<InstalledApp> = emptyList()
    ) : InstalledAppsGateway {
        private val apps = MutableStateFlow(initialApps)
        override val installedApps: StateFlow<List<InstalledApp>> = apps.asStateFlow()
        override fun getCachedIcon(appKey: String): ImageBitmap? = null
        override suspend fun loadIcon(appKey: String): ImageBitmap? = null
        override fun launchApp(app: InstalledApp): Boolean = true
        override fun launchLinkedApp(app: LinkedApp): Boolean = true
        override fun openAppInfo(app: InstalledApp): Boolean = true
    }

    private class FakeJournalStore : JournalQueryRepository, JournalCommandDispatcher {
        private val counter = AtomicInteger(1)
        private val canonical = MutableStateFlow<Map<String, BulletEntry>>(emptyMap())
        private val placements = MutableStateFlow<Map<String, EntryPlacement>>(emptyMap())

        fun canonicalCount(): Int = canonical.value.size
        fun placementsFor(entryId: String): List<EntryPlacement> =
            placements.value.values.filter { it.entryId == entryId }.sortedBy { it.sequenceIndex }

        private fun project(placement: EntryPlacement): BulletEntry? {
            val entry = canonical.value[placement.entryId] ?: return null
            return entry.copy(
                placementId = placement.id,
                isActivePlacement = placement.isActive,
                logDate = placement.logDate,
                yearMonth = placement.yearMonth,
                logScope = placement.logScope,
                hasSpecificDay = placement.hasSpecificDay,
                status = if (placement.isActive) entry.canonicalStatus else placement.placementStatus,
                sortOrder = placement.sortOrder
            )
        }

        private fun allViews(): Flow<List<BulletEntry>> = combine(placements, canonical) { pMap, cMap ->
            pMap.values.mapNotNull { p ->
                val entry = cMap[p.entryId] ?: return@mapNotNull null
                entry.copy(
                    placementId = p.id,
                    isActivePlacement = p.isActive,
                    logDate = p.logDate,
                    yearMonth = p.yearMonth,
                    logScope = p.logScope,
                    hasSpecificDay = p.hasSpecificDay,
                    status = if (p.isActive) entry.canonicalStatus else p.placementStatus,
                    sortOrder = p.sortOrder
                )
            }
        }

        override fun observeEntriesForDate(date: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.DAILY && it.logDate == date } }

        override fun observeEntriesForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter {
                    it.logScope == LogScope.DAILY &&
                        !it.logDate.isBefore(startDate) &&
                        !it.logDate.isAfter(endDate)
                }.sortedWith(compareBy({ it.logDate }, { it.sortOrder }, { it.createdAtEpochMs }))
            }

        override fun observeCarryOverTasks(today: LocalDate): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter { it.isActivePlacement && it.logScope == LogScope.DAILY && it.type == BulletType.TASK && it.canonicalStatus == TaskStatus.OPEN && it.logDate < today }
            }

        override fun observeMonthlyEntries(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.MONTHLY && it.yearMonth == yearMonth } }

        override fun observeDailyEntriesForMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.DAILY && it.yearMonth == yearMonth } }

        override fun observeFutureEntries(): Flow<List<BulletEntry>> =
            allViews().map { list -> list.filter { it.logScope == LogScope.FUTURE } }

        override fun observeOpenFutureEntriesUpToMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter { it.isActivePlacement && it.logScope == LogScope.FUTURE && it.canonicalStatus == TaskStatus.OPEN && it.yearMonth <= yearMonth }
            }

        override fun observeOpenMonthlyTasksBefore(yearMonth: YearMonth): Flow<List<BulletEntry>> =
            allViews().map { list ->
                list.filter { it.isActivePlacement && it.logScope == LogScope.MONTHLY && !it.hasSpecificDay && it.type == BulletType.TASK && it.canonicalStatus == TaskStatus.OPEN && it.yearMonth < yearMonth }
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
                        isActive = p.isActive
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
            is JournalCommand.UpdateEntry -> {
                canonical.value = canonical.value + (command.entry.id to command.entry)
            }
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
            collectionId: String? = null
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
                collectionId = collectionId
            )
        )

        suspend fun updateDetails(entryId: String, details: String?): BulletEntry? =
            dispatch(JournalCommand.UpdateDetails(entryId, details))

        suspend fun toggleTaskCompletion(entryId: String): BulletEntry? =
            dispatch(JournalCommand.ToggleTaskCompletion(entryId))

        private fun addEntryInternal(cmd: JournalCommand.AddEntry): BulletEntry {
            val id = "e-${counter.getAndIncrement()}"
            val pid = "p-${counter.getAndIncrement()}"
            val placement = EntryPlacement(
                pid,
                id,
                cmd.logScope,
                cmd.logDate,
                cmd.yearMonth,
                cmd.hasSpecificDay,
                TaskStatus.OPEN,
                0,
                true,
                0,
                1L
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
                content = cmd.content,
                details = cmd.details,
                eventTimeMinutes = cmd.eventTimeMinutes,
                isPriority = cmd.isPriority,
                isInspiration = cmd.isInspiration,
                linkedApps = cmd.linkedApps,
                placements = listOf(placement),
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L
            )
            canonical.value = canonical.value + (id to entry)
            placements.value = placements.value + (pid to placement)
            return entry
        }

        private fun patchEntryInternal(cmd: JournalCommand.PatchEntry): PatchEntryResult {
            val existing = canonical.value[cmd.entryId] ?: return PatchEntryResult.NotFound
            if (cmd.content != null && cmd.content.trim().isEmpty()) {
                return PatchEntryResult.InvalidArgument("content must not be blank.")
            }
            if (cmd.updateEventTime && cmd.eventTimeMinutes != null && existing.type != BulletType.EVENT) {
                return PatchEntryResult.InvalidArgument("eventTime can only be set on EVENT entries.")
            }
            val updated = existing.copy(
                content = cmd.content?.trim() ?: existing.content,
                details = if (cmd.updateDetails) cmd.details?.trimEnd()?.takeIf { it.isNotBlank() } else existing.details,
                eventTimeMinutes = if (cmd.updateEventTime) cmd.eventTimeMinutes else existing.eventTimeMinutes,
                isPriority = cmd.isPriority ?: existing.isPriority,
                isInspiration = cmd.isInspiration ?: existing.isInspiration
            )
            canonical.value = canonical.value + (cmd.entryId to updated)
            return PatchEntryResult.Updated(updated.copy(placements = placementsFor(cmd.entryId)))
        }

        private fun updateDetailsInternal(entryId: String, details: String?): BulletEntry? {
            val existing = canonical.value[entryId] ?: return null
            val updated = existing.copy(details = details?.trimEnd()?.takeIf { it.isNotBlank() })
            canonical.value = canonical.value + (entryId to updated)
            val allPlacements = placementsFor(entryId)
            val active = allPlacements.lastOrNull { it.isActive } ?: allPlacements.lastOrNull() ?: return null
            return project(active)?.copy(placements = allPlacements)
        }

        private fun toggleChecklistItemInternal(
            cmd: JournalCommand.ToggleChecklistItem
        ): ChecklistToggleResult? {
            val existing = canonical.value[cmd.entryId] ?: return null
            val currentDetails = existing.details.orEmpty()
            val result = MarkdownChecklistMutator.toggleChecklistItem(currentDetails, cmd.lineIndex)
            val changed = result.updatedMarkdown != currentDetails
            val updated = if (changed) {
                existing.copy(details = result.updatedMarkdown.trimEnd().takeIf { it.isNotBlank() }).also {
                    canonical.value = canonical.value + (cmd.entryId to it)
                }
            } else {
                existing
            }
            return ChecklistToggleResult(
                entry = updated,
                changed = changed,
                justCompletedAll = changed && result.justCompletedAll,
                newSummary = result.newSummary
            )
        }

        private fun toggleChecklistBySelectorInternal(
            cmd: JournalCommand.ToggleChecklistBySelector
        ): ToggleChecklistSelectorResult {
            val existing = canonical.value[cmd.entryId]
                ?: return ToggleChecklistSelectorResult.NotFound("Missing entry")
            val details = existing.details.orEmpty()
            val items = MarkdownParser.parse(details).checklistItems
            if (items.isEmpty()) return ToggleChecklistSelectorResult.NotFound("No checklist")
            val target = if (cmd.lineIndex != null) {
                items.firstOrNull { it.lineIndex == cmd.lineIndex }
                    ?: return ToggleChecklistSelectorResult.InvalidArgument("Bad line index")
            } else {
                val query = cmd.itemText?.trim().orEmpty()
                val exact = items.filter { it.rawText.trim().equals(query, ignoreCase = true) }
                val candidates = exact.ifEmpty { items.filter { it.rawText.contains(query, ignoreCase = true) } }
                when (candidates.size) {
                    0 -> return ToggleChecklistSelectorResult.NotFound("No match")
                    1 -> candidates.single()
                    else -> return ToggleChecklistSelectorResult.InvalidArgument("Ambiguous")
                }
            }
            val updated = if (cmd.checked == null || target.checked != cmd.checked) {
                val next = MarkdownChecklistMutator.toggleChecklistItem(details, target.lineIndex).updatedMarkdown
                existing.copy(details = next.trimEnd().takeIf { it.isNotBlank() }).also {
                    canonical.value = canonical.value + (cmd.entryId to it)
                }
            } else existing
            return ToggleChecklistSelectorResult.Updated(updated.copy(placements = placementsFor(cmd.entryId)))
        }

        private fun restoreEntryInternal(entry: BulletEntry) {
            canonical.value = canonical.value + (entry.id to entry)
            val restored = placements.value.filterValues { it.entryId != entry.id }.toMutableMap()
            val placementsToRestore = if (entry.placements.isNotEmpty()) {
                entry.placements
            } else {
                listOf(
                    EntryPlacement(
                        id = entry.placementId,
                        entryId = entry.id,
                        logScope = entry.logScope,
                        logDate = entry.logDate,
                        yearMonth = entry.yearMonth,
                        hasSpecificDay = entry.hasSpecificDay,
                        placementStatus = if (entry.isActivePlacement) TaskStatus.OPEN else entry.status,
                        sequenceIndex = 0,
                        isActive = entry.isActivePlacement,
                        sortOrder = entry.sortOrder,
                        createdAtEpochMs = entry.createdAtEpochMs
                    )
                )
            }
            placementsToRestore.forEach { restored[it.id] = it }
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
            canonical.value = canonical.value + (entryId to existing.copy(status = status, canonicalStatus = status))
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

        private fun moveEntryInternal(entryId: String, destination: MoveDestination, mode: MoveMode): MovePlacementResult? {
            val active = placementsFor(entryId).lastOrNull { it.isActive } ?: return null
            if (active.logScope == destination.scope &&
                active.logDate == destination.logDate &&
                active.yearMonth == destination.yearMonth &&
                active.hasSpecificDay == destination.hasSpecificDay
            ) return null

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
                createdAtEpochMs = 2L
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

        override suspend fun getEntryById(entryId: String): BulletEntry? {
            val allPlacements = placementsFor(entryId)
            val active = allPlacements.lastOrNull { it.isActive } ?: allPlacements.lastOrNull() ?: return null
            return project(active)?.copy(placements = allPlacements)
        }

        override suspend fun getAllEntries(): List<BulletEntry> =
            canonical.value.values.map { it.copy(placements = placementsFor(it.id)) }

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
