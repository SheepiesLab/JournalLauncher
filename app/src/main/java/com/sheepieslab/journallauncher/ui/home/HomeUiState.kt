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

package com.sheepieslab.journallauncher.ui.home

import com.sheepieslab.journallauncher.data.prefs.LauncherSettings
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.JournalViewScope
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MonthlySubTab
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate
import java.time.YearMonth

enum class EntryFilter(val label: String) {
    ALL("All"),
    TASKS("Tasks •"),
    EVENTS("Events ○"),
    NOTES("Notes –"),
    PRIORITY("Priority *")
}

data class MonthlyCalendarDay(
    val date: LocalDate,
    val isToday: Boolean,
    val monthlyEntries: List<BulletEntry>,
    val dailyEvents: List<BulletEntry>,
    val dailyTasksTotal: Int,
    val dailyTasksCompleted: Int,
    val hasOpenDailyPriority: Boolean,
    val dailyNotesCount: Int
) {
    val hasAnyActivity: Boolean
        get() = monthlyEntries.isNotEmpty() ||
            dailyEvents.isNotEmpty() ||
            dailyTasksTotal > 0 ||
            dailyNotesCount > 0
}

data class FutureMonthBucket(
    val yearMonth: YearMonth,
    val entries: List<BulletEntry>,
    val isDueOrPast: Boolean,
    val isCurrentMonth: Boolean
) {
    val openCount: Int
        get() = entries.count { it.isActivePlacement && it.canonicalStatus == TaskStatus.OPEN }
}

data class MoveSheetRequest(
    val entry: BulletEntry,
    val initialMode: MoveMode
)

sealed interface ComposerState {
    data object Closed : ComposerState
    data class Creating(
        val scope: LogScope,
        val logDate: LocalDate,
        val yearMonth: YearMonth,
        val hasSpecificDay: Boolean,
        val preLinkedApp: LinkedApp? = null
    ) : ComposerState
    data class Editing(val entry: BulletEntry) : ComposerState
}

data class HomeUiState(
    val today: LocalDate = LocalDate.now(),
    val activeScope: JournalViewScope = JournalViewScope.DAILY,
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedMonth: YearMonth = YearMonth.from(LocalDate.now()),
    val monthlySubTab: MonthlySubTab = MonthlySubTab.CALENDAR,
    val monthlyCalendarOnlyActiveDays: Boolean = false,
    val entries: List<BulletEntry> = emptyList(),
    val allEntriesForDateCount: Int = 0,
    val dailyEntriesByDate: Map<LocalDate, List<BulletEntry>> = emptyMap(),
    val dailyTotalCountByDate: Map<LocalDate, Int> = emptyMap(),
    val carryOverTasks: List<BulletEntry> = emptyList(),
    val monthlyCalendarDays: List<MonthlyCalendarDay> = emptyList(),
    val monthlyTasks: List<BulletEntry> = emptyList(),
    val incomingFutureTasksForMonth: List<BulletEntry> = emptyList(),
    val carryOverMonthlyTasks: List<BulletEntry> = emptyList(),
    val currentMonthIncomingFutureCount: Int = 0,
    val futureHorizonMonths: Int = 6,
    val futureBuckets: List<FutureMonthBucket> = emptyList(),
    val lineageByPlacementId: Map<String, EntryLineageInfo> = emptyMap(),
    val highlightedPlacementId: String? = null,
    val activeFilter: EntryFilter = EntryFilter.ALL,
    val installedApps: List<InstalledApp> = emptyList(),
    val installedAppKeys: Set<String> = emptySet(),
    val pinnedApps: List<InstalledApp> = emptyList(),
    val dockSlots: List<InstalledApp?> = List(4) { null },
    val dockSlotPickerIndex: Int? = null,
    val showDockMultiPicker: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<BulletEntry> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    val isDefaultLauncher: Boolean = false,
    val composerState: ComposerState = ComposerState.Closed,
    val showAppDrawer: Boolean = false,
    val showSearch: Boolean = false,
    val showSettings: Boolean = false,
    val showDatePicker: Boolean = false,
    val showMonthPicker: Boolean = false,
    val showCarryOverSheet: Boolean = false,
    val showIncomingFutureSheet: Boolean = false,
    val showMonthlyCarryOverSheet: Boolean = false,
    val moveSheetRequest: MoveSheetRequest? = null,
    val linkAppTargetEntry: BulletEntry? = null,
    val historyPlacementId: String? = null
) {
    val isToday: Boolean
        get() = selectedDate == today

    val isCurrentMonth: Boolean
        get() = selectedMonth == YearMonth.from(today)

    val hasAnyOverlayOpen: Boolean
        get() = composerState !is ComposerState.Closed ||
            showAppDrawer ||
            dockSlotPickerIndex != null ||
            showDockMultiPicker ||
            showSearch ||
            showSettings ||
            showDatePicker ||
            showMonthPicker ||
            showCarryOverSheet ||
            showIncomingFutureSheet ||
            showMonthlyCarryOverSheet ||
            moveSheetRequest != null ||
            linkAppTargetEntry != null ||
            historyPlacementId != null
}

sealed interface HomeUiEvent {
    data class ShowMessage(
        val message: String,
        val actionLabel: String? = null,
        val undoId: Long? = null
    ) : HomeUiEvent
}
