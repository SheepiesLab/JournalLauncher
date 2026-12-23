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

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sheepieslab.journallauncher.data.backup.JsonBackupCodec
import com.sheepieslab.journallauncher.data.backup.MarkdownExporter
import com.sheepieslab.journallauncher.data.prefs.LauncherPreferences
import com.sheepieslab.journallauncher.data.prefs.LauncherSettings
import com.sheepieslab.journallauncher.data.repository.JournalCommand
import com.sheepieslab.journallauncher.data.repository.JournalCommandDispatcher
import com.sheepieslab.journallauncher.data.repository.JournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.MoveEntrySpec
import com.sheepieslab.journallauncher.di.AppContainer
import com.sheepieslab.journallauncher.domain.LineageResolver
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.DrawerItem
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.JournalViewScope
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MonthlySubTab
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

interface SettingsGateway {
    val settings: Flow<LauncherSettings>
    suspend fun setWallpaperScrimAlpha(alpha: Float)
    suspend fun setHideCompletedTasks(hide: Boolean)
    suspend fun setEInkMode(enabled: Boolean)
    suspend fun togglePinnedApp(appKey: String)
    suspend fun setPinnedAppKeys(keys: List<String>)
    suspend fun setLastBackupEpochMs(epochMs: Long)
    suspend fun setLastAutoMigratedDate(date: LocalDate)
    suspend fun setDrawerLayout(profile: Int, cells: Map<Int, DrawerItem>, dockKeys: List<String>?)
}

interface InstalledAppsGateway {
    val installedApps: StateFlow<List<InstalledApp>>
    fun getCachedIcon(appKey: String): ImageBitmap?
    suspend fun loadIcon(appKey: String): ImageBitmap?
    fun launchApp(app: InstalledApp): Boolean
    fun launchLinkedApp(app: LinkedApp): Boolean
    fun openAppInfo(app: InstalledApp): Boolean
}

private data class NavState(
    val today: LocalDate,
    val activeScope: JournalViewScope,
    val selectedDate: LocalDate,
    val selectedMonth: YearMonth,
    val monthlySubTab: MonthlySubTab,
    val monthlyOnlyActiveDays: Boolean,
    val filter: EntryFilter,
    val futureHorizonMonths: Int
)

private data class OverlayState(
    val composerState: ComposerState = ComposerState.Closed,
    val showAppDrawer: Boolean = false,
    val dockSlotPickerIndex: Int? = null,
    val showDockMultiPicker: Boolean = false,
    val showSearch: Boolean = false,
    val showSettings: Boolean = false,
    val showDatePicker: Boolean = false,
    val showMonthPicker: Boolean = false,
    val showCarryOverSheet: Boolean = false,
    val showIncomingFutureSheet: Boolean = false,
    val showMonthlyCarryOverSheet: Boolean = false,
    val moveSheetRequest: MoveSheetRequest? = null,
    val linkAppTargetEntry: BulletEntry? = null,
    val historyPlacementId: String? = null,
    val highlightedPlacementId: String? = null,
    val isDefaultLauncher: Boolean = false
) {
    fun withAllOverlaysClosed(): OverlayState = OverlayState(
        highlightedPlacementId = highlightedPlacementId,
        isDefaultLauncher = isDefaultLauncher
    )
}

private data class DailyData(
    val entriesByDate: Map<LocalDate, List<BulletEntry>>,
    val carryOver: List<BulletEntry>
)

private data class MonthlyData(
    val monthlyEntries: List<BulletEntry>,
    val dailyEntriesForMonth: List<BulletEntry>,
    val incomingFuture: List<BulletEntry>,
    val carryOverMonthly: List<BulletEntry>,
    val currentMonthIncomingCount: Int
)

private data class AuxiliaryData(
    val apps: List<InstalledApp>,
    val searchQuery: String,
    val searchResults: List<BulletEntry>,
    val settings: LauncherSettings,
    val overlays: OverlayState
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val journalQueries: JournalQueryRepository,
    private val journalCommands: JournalCommandDispatcher,
    private val settingsGateway: SettingsGateway,
    private val appsGateway: InstalledAppsGateway,
    initialToday: LocalDate = LocalDate.now()
) : ViewModel() {

    private val todayFlow = MutableStateFlow(initialToday)
    private val activeScopeFlow = MutableStateFlow(JournalViewScope.DAILY)
    private val selectedDateFlow = MutableStateFlow(initialToday)
    private val selectedMonthFlow = MutableStateFlow(YearMonth.from(initialToday))
    private val monthlySubTabFlow = MutableStateFlow(MonthlySubTab.CALENDAR)
    private val monthlyOnlyActiveDaysFlow = MutableStateFlow(false)
    private val activeFilterFlow = MutableStateFlow(EntryFilter.ALL)
    private val futureHorizonFlow = MutableStateFlow(6)
    private val searchQueryFlow = MutableStateFlow("")
    private val overlayFlow = MutableStateFlow(OverlayState())

    private val _events = MutableSharedFlow<HomeUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeUiEvent> = _events.asSharedFlow()

    private val nextUndoId = AtomicLong(1L)
    private val undoActions = HashMap<Long, suspend () -> Unit>()
    private var highlightClearJob: Job? = null
    private val rolloverMutex = Mutex()

    init {
        viewModelScope.launch {
            handleDayRolloverIfNeeded(currentToday = initialToday)
        }
    }

    private val entriesForDailyWindow = selectedDateFlow.flatMapLatest { date ->
        journalQueries.observeEntriesForDateRange(
            startDate = date.minusDays(2),
            endDate = date.plusDays(2)
        ).map { entries -> entries.groupBy { it.logDate } }
    }

    private val carryOverTasks = todayFlow.flatMapLatest { today ->
        journalQueries.observeCarryOverTasks(today)
    }

    private val monthlyEntries = selectedMonthFlow.flatMapLatest { month ->
        journalQueries.observeMonthlyEntries(month)
    }

    private val dailyEntriesForMonth = selectedMonthFlow.flatMapLatest { month ->
        journalQueries.observeDailyEntriesForMonth(month)
    }

    private val futureEntriesFlow = journalQueries.observeFutureEntries()

    private val currentMonthIncomingFutureCountFlow = combine(
        todayFlow,
        futureEntriesFlow
    ) { today, futureEntries ->
        val currentYm = YearMonth.from(today)
        futureEntries.count {
            it.isActivePlacement && it.canonicalStatus == TaskStatus.OPEN && it.yearMonth <= currentYm
        }
    }

    private val incomingFutureForSelectedMonth = combine(
        todayFlow,
        selectedMonthFlow,
        futureEntriesFlow
    ) { today, selectedMonth, futureEntries ->
        val currentYm = YearMonth.from(today)
        futureEntries.filter { entry ->
            if (!entry.isActivePlacement || entry.canonicalStatus != TaskStatus.OPEN) {
                false
            } else if (selectedMonth == currentYm) {
                entry.yearMonth <= currentYm
            } else {
                entry.yearMonth == selectedMonth
            }
        }
    }

    private val carryOverMonthlyTasks = combine(
        todayFlow,
        selectedMonthFlow
    ) { today, selectedMonth ->
        today to selectedMonth
    }.flatMapLatest { (today, selectedMonth) ->
        val currentYm = YearMonth.from(today)
        if (selectedMonth == currentYm) {
            journalQueries.observeOpenMonthlyTasksBefore(currentYm)
        } else {
            flowOf(emptyList())
        }
    }

    private val lineageByPlacementIdFlow = journalQueries.observeLineageRecords().map { records ->
        LineageResolver.resolveAll(records)
    }

    private val searchResults = searchQueryFlow.flatMapLatest { query ->
        if (query.isBlank()) flowOf(emptyList()) else journalQueries.searchEntries(query)
    }

    private val navStateFlow = combine(
        combine(todayFlow, activeScopeFlow, selectedDateFlow, selectedMonthFlow) { t, s, d, m ->
            NavPrimary(t, s, d, m)
        },
        combine(monthlySubTabFlow, monthlyOnlyActiveDaysFlow, activeFilterFlow, futureHorizonFlow) { tab, onlyActive, filter, horizon ->
            NavSecondary(tab, onlyActive, filter, horizon)
        }
    ) { p, s ->
        NavState(
            today = p.today,
            activeScope = p.scope,
            selectedDate = p.selectedDate,
            selectedMonth = p.selectedMonth,
            monthlySubTab = s.monthlySubTab,
            monthlyOnlyActiveDays = s.monthlyOnlyActiveDays,
            filter = s.filter,
            futureHorizonMonths = s.futureHorizonMonths
        )
    }

    private val dailyDataFlow = combine(entriesForDailyWindow, carryOverTasks) { entriesByDate, carry ->
        DailyData(entriesByDate, carry)
    }

    private val monthlyDataFlow = combine(
        monthlyEntries,
        dailyEntriesForMonth,
        incomingFutureForSelectedMonth,
        carryOverMonthlyTasks,
        currentMonthIncomingFutureCountFlow
    ) { mEntries, dEntries, incoming, carryMonthly, currentIncomingCount ->
        MonthlyData(mEntries, dEntries, incoming, carryMonthly, currentIncomingCount)
    }

    private val auxDataFlow = combine(
        appsGateway.installedApps,
        searchQueryFlow,
        searchResults,
        settingsGateway.settings,
        overlayFlow
    ) { apps, query, results, settings, overlays ->
        AuxiliaryData(apps, query, results, settings, overlays)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        navStateFlow,
        dailyDataFlow,
        monthlyDataFlow,
        futureEntriesFlow,
        combine(lineageByPlacementIdFlow, auxDataFlow) { lineage, aux -> lineage to aux }
    ) { nav, daily, monthly, futureEntries, lineageAndAux ->
        val (lineageMap, aux) = lineageAndAux
        val settings = aux.settings
        val overlays = aux.overlays

        val entryPredicate: (BulletEntry) -> Boolean = { entry ->
            val passesHide = entry.isVisibleWhenHidingCompleted(settings.hideCompletedTasks)
            val passesFilter = when (nav.filter) {
                EntryFilter.ALL -> true
                EntryFilter.TASKS -> entry.type == BulletType.TASK
                EntryFilter.EVENTS -> entry.type == BulletType.EVENT
                EntryFilter.NOTES -> entry.type == BulletType.NOTE
                EntryFilter.PRIORITY -> entry.isPriority
            }
            passesHide && passesFilter
        }
        val filteredDailyByDate = daily.entriesByDate.mapValues { (_, list) ->
            sortEntriesWithResolvedAtBottom(list.filter(entryPredicate))
        }
        val dailyTotalCountByDate = daily.entriesByDate.mapValues { (_, list) -> list.size }
        val filteredDaily = filteredDailyByDate[nav.selectedDate].orEmpty()

        val monthlyCalendarDays = buildMonthlyCalendarDays(
            yearMonth = nav.selectedMonth,
            today = nav.today,
            monthlyEntries = monthly.monthlyEntries,
            dailyEntries = monthly.dailyEntriesForMonth
        )

        val monthlyTasks = sortEntriesWithResolvedAtBottom(
            monthly.monthlyEntries
                .filterNot { it.hasSpecificDay }
                .filter { it.isVisibleWhenHidingCompleted(settings.hideCompletedTasks) }
        )

        val futureBuckets = buildFutureBuckets(
            today = nav.today,
            horizonMonths = nav.futureHorizonMonths,
            futureEntries = futureEntries,
            hideCompleted = settings.hideCompletedTasks
        )

        val appMap = aux.apps.associateBy { it.appKey }
        val dockSlots = resolveDockSlots(
            installedApps = aux.apps,
            pinnedAppKeys = settings.pinnedAppKeys
        )
        val pinned = dockSlots.filterNotNull()

        HomeUiState(
            today = nav.today,
            activeScope = nav.activeScope,
            selectedDate = nav.selectedDate,
            selectedMonth = nav.selectedMonth,
            monthlySubTab = nav.monthlySubTab,
            monthlyCalendarOnlyActiveDays = nav.monthlyOnlyActiveDays,
            entries = filteredDaily,
            allEntriesForDateCount = dailyTotalCountByDate[nav.selectedDate] ?: 0,
            dailyEntriesByDate = filteredDailyByDate,
            dailyTotalCountByDate = dailyTotalCountByDate,
            carryOverTasks = daily.carryOver,
            monthlyCalendarDays = monthlyCalendarDays,
            monthlyTasks = monthlyTasks,
            incomingFutureTasksForMonth = monthly.incomingFuture,
            carryOverMonthlyTasks = monthly.carryOverMonthly,
            currentMonthIncomingFutureCount = monthly.currentMonthIncomingCount,
            futureHorizonMonths = nav.futureHorizonMonths,
            futureBuckets = futureBuckets,
            lineageByPlacementId = lineageMap,
            highlightedPlacementId = overlays.highlightedPlacementId,
            activeFilter = nav.filter,
            installedApps = aux.apps,
            installedAppKeys = appMap.keys,
            pinnedApps = pinned,
            dockSlots = dockSlots,
            dockSlotPickerIndex = overlays.dockSlotPickerIndex,
            showDockMultiPicker = overlays.showDockMultiPicker,
            searchQuery = aux.searchQuery,
            searchResults = aux.searchResults,
            settings = settings,
            isDefaultLauncher = overlays.isDefaultLauncher,
            composerState = overlays.composerState,
            showAppDrawer = overlays.showAppDrawer,
            showSearch = overlays.showSearch,
            showSettings = overlays.showSettings,
            showDatePicker = overlays.showDatePicker,
            showMonthPicker = overlays.showMonthPicker,
            showCarryOverSheet = overlays.showCarryOverSheet,
            showIncomingFutureSheet = overlays.showIncomingFutureSheet,
            showMonthlyCarryOverSheet = overlays.showMonthlyCarryOverSheet,
            moveSheetRequest = overlays.moveSheetRequest,
            linkAppTargetEntry = overlays.linkAppTargetEntry,
            historyPlacementId = overlays.historyPlacementId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            today = initialToday,
            selectedDate = initialToday,
            selectedMonth = YearMonth.from(initialToday)
        )
    )

    fun getCachedIcon(appKey: String): ImageBitmap? = appsGateway.getCachedIcon(appKey)
    suspend fun loadAppIcon(appKey: String): ImageBitmap? = appsGateway.loadIcon(appKey)

    fun setDefaultLauncherStatus(isDefault: Boolean) {
        overlayFlow.update { it.copy(isDefaultLauncher = isDefault) }
    }

    fun onSystemDateChanged(newToday: LocalDate) {
        val oldToday = todayFlow.value
        if (newToday != oldToday) {
            val oldMonth = YearMonth.from(oldToday)
            val newMonth = YearMonth.from(newToday)
            todayFlow.value = newToday
            if (selectedDateFlow.value == oldToday) {
                selectedDateFlow.value = newToday
            }
            if (selectedMonthFlow.value == oldMonth) {
                selectedMonthFlow.value = newMonth
            }
            overlayFlow.update { overlays ->
                val composer = overlays.composerState
                val updatedComposer = if (composer is ComposerState.Creating) {
                    when {
                        composer.scope == LogScope.DAILY && composer.logDate == oldToday ->
                            composer.copy(logDate = newToday, yearMonth = newMonth)
                        composer.scope == LogScope.MONTHLY &&
                            composer.yearMonth == oldMonth &&
                            newMonth != oldMonth &&
                            (!composer.hasSpecificDay || composer.logDate == oldToday) ->
                            composer.copy(
                                logDate = if (composer.hasSpecificDay) newToday else newMonth.atDay(1),
                                yearMonth = newMonth
                            )
                        else -> composer
                    }
                } else {
                    composer
                }
                if (updatedComposer === composer) overlays else overlays.copy(composerState = updatedComposer)
            }
            if (newToday.isAfter(oldToday)) {
                viewModelScope.launch {
                    handleDayRolloverIfNeeded(
                        currentToday = newToday,
                        forceFromPreviousDay = oldToday
                    )
                }
            }
        }
    }

    private suspend fun handleDayRolloverIfNeeded(
        currentToday: LocalDate,
        forceFromPreviousDay: LocalDate? = null
    ) {
        rolloverMutex.withLock {
            val persistedLastDate = settingsGateway.settings.first().lastAutoMigratedDate
            val effectiveLastDate = persistedLastDate ?: forceFromPreviousDay
            when {
                effectiveLastDate == null -> {
                    settingsGateway.setLastAutoMigratedDate(currentToday)
                }
                currentToday.isAfter(effectiveLastDate) -> {
                    val moved = journalCommands.dispatch(
                        JournalCommand.MigrateOpenDailyTasksBeforeDate(currentToday)
                    )
                    settingsGateway.setLastAutoMigratedDate(currentToday)
                    if (moved.isNotEmpty()) {
                        val label = if (moved.size == 1) "1 open task" else "${moved.size} open tasks"
                        emitUndo("Migrated $label to today") {
                            journalCommands.dispatch(JournalCommand.UndoMoves(moved))
                        }
                    }
                }
            }
        }
    }

    fun onHomePressed() {
        overlayFlow.update { it.withAllOverlaysClosed() }
        activeScopeFlow.value = JournalViewScope.DAILY
        selectedDateFlow.value = todayFlow.value
        selectedMonthFlow.value = YearMonth.from(todayFlow.value)
        activeFilterFlow.value = EntryFilter.ALL
    }

    fun dismissTopOverlay(): Boolean {
        val current = overlayFlow.value
        return when {
            current.linkAppTargetEntry != null -> {
                overlayFlow.update { it.copy(linkAppTargetEntry = null) }
                true
            }
            current.moveSheetRequest != null -> {
                overlayFlow.update { it.copy(moveSheetRequest = null) }
                true
            }
            current.historyPlacementId != null -> {
                overlayFlow.update { it.copy(historyPlacementId = null) }
                true
            }
            current.composerState !is ComposerState.Closed -> {
                overlayFlow.update { it.copy(composerState = ComposerState.Closed) }
                true
            }
            current.showDatePicker -> {
                overlayFlow.update { it.copy(showDatePicker = false) }
                true
            }
            current.showMonthPicker -> {
                overlayFlow.update { it.copy(showMonthPicker = false) }
                true
            }
            current.showCarryOverSheet -> {
                overlayFlow.update { it.copy(showCarryOverSheet = false) }
                true
            }
            current.showIncomingFutureSheet -> {
                overlayFlow.update { it.copy(showIncomingFutureSheet = false) }
                true
            }
            current.showMonthlyCarryOverSheet -> {
                overlayFlow.update { it.copy(showMonthlyCarryOverSheet = false) }
                true
            }
            current.dockSlotPickerIndex != null -> {
                overlayFlow.update { it.copy(dockSlotPickerIndex = null) }
                true
            }
            current.showDockMultiPicker -> {
                overlayFlow.update { it.copy(showDockMultiPicker = false) }
                true
            }
            current.showSearch -> {
                overlayFlow.update { it.copy(showSearch = false) }
                searchQueryFlow.value = ""
                true
            }
            current.showSettings -> {
                overlayFlow.update { it.copy(showSettings = false) }
                true
            }
            current.showAppDrawer -> {
                overlayFlow.update { it.copy(showAppDrawer = false) }
                true
            }
            activeScopeFlow.value != JournalViewScope.DAILY -> {
                activeScopeFlow.value = JournalViewScope.DAILY
                true
            }
            selectedDateFlow.value != todayFlow.value -> {
                selectedDateFlow.value = todayFlow.value
                true
            }
            else -> false
        }
    }

    fun setActiveScope(scope: JournalViewScope) {
        activeScopeFlow.value = scope
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
        selectedMonthFlow.value = YearMonth.from(date)
        activeScopeFlow.value = JournalViewScope.DAILY
        overlayFlow.update { it.copy(showDatePicker = false) }
    }

    fun previousDay() {
        selectedDateFlow.value = selectedDateFlow.value.minusDays(1)
    }

    fun nextDay() {
        selectedDateFlow.value = selectedDateFlow.value.plusDays(1)
    }

    fun jumpToToday() {
        selectedDateFlow.value = todayFlow.value
        activeScopeFlow.value = JournalViewScope.DAILY
    }

    fun selectMonth(yearMonth: YearMonth) {
        selectedMonthFlow.value = yearMonth
        activeScopeFlow.value = JournalViewScope.MONTHLY
        overlayFlow.update { it.copy(showMonthPicker = false) }
    }

    fun previousMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonthFlow.value = selectedMonthFlow.value.plusMonths(1)
    }

    fun jumpToCurrentMonth() {
        selectedMonthFlow.value = YearMonth.from(todayFlow.value)
    }

    fun setMonthlySubTab(tab: MonthlySubTab) {
        monthlySubTabFlow.value = tab
    }

    fun toggleMonthlyOnlyActiveDays() {
        monthlyOnlyActiveDaysFlow.value = !monthlyOnlyActiveDaysFlow.value
    }

    fun extendFutureHorizon() {
        futureHorizonFlow.value += 6
    }

    fun setFilter(filter: EntryFilter) {
        activeFilterFlow.value = filter
    }

    fun openNewEntryComposer(
        preLinkedApp: LinkedApp? = null,
        scopeOverride: LogScope? = null,
        dateOverride: LocalDate? = null,
        monthOverride: YearMonth? = null,
        hasSpecificDayOverride: Boolean? = null
    ) {
        val currentScope = activeScopeFlow.value
        val targetScope = scopeOverride ?: when (currentScope) {
            JournalViewScope.DAILY -> LogScope.DAILY
            JournalViewScope.MONTHLY -> LogScope.MONTHLY
            JournalViewScope.FUTURE -> LogScope.FUTURE
        }
        val today = todayFlow.value
        val targetMonth = monthOverride ?: when (targetScope) {
            LogScope.DAILY -> YearMonth.from(dateOverride ?: selectedDateFlow.value)
            LogScope.MONTHLY -> selectedMonthFlow.value
            LogScope.FUTURE -> YearMonth.from(today).plusMonths(1)
            LogScope.COLLECTION -> YearMonth.from(today)
        }
        val hasDay = hasSpecificDayOverride ?: when (targetScope) {
            LogScope.DAILY -> true
            LogScope.MONTHLY -> dateOverride != null || monthlySubTabFlow.value == MonthlySubTab.CALENDAR
            LogScope.FUTURE -> dateOverride != null
            LogScope.COLLECTION -> false
        }
        val targetDate = dateOverride ?: when (targetScope) {
            LogScope.DAILY -> selectedDateFlow.value
            LogScope.MONTHLY -> {
                if (targetMonth == YearMonth.from(today)) today else targetMonth.atDay(1)
            }
            LogScope.FUTURE -> targetMonth.atDay(1)
            LogScope.COLLECTION -> today
        }

        overlayFlow.update {
            it.copy(
                showAppDrawer = false,
                composerState = ComposerState.Creating(
                    scope = targetScope,
                    logDate = targetDate,
                    yearMonth = targetMonth,
                    hasSpecificDay = hasDay,
                    preLinkedApp = preLinkedApp
                )
            )
        }
    }

    fun openEditComposer(entry: BulletEntry) {
        overlayFlow.update { it.copy(composerState = ComposerState.Editing(entry)) }
    }

    fun closeComposer() {
        overlayFlow.update { it.copy(composerState = ComposerState.Closed) }
    }

    fun setAppDrawerVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showAppDrawer = visible) }
    }

    fun setSearchVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showSearch = visible) }
        if (!visible) searchQueryFlow.value = ""
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun openEntryFromSearch(entry: BulletEntry) {
        overlayFlow.update { it.copy(showSearch = false) }
        searchQueryFlow.value = ""
        focusEntry(entry)
    }

    fun navigateToPlacement(placementId: String) {
        viewModelScope.launch {
            val entry = journalQueries.getPlacementById(placementId) ?: run {
                _events.tryEmit(HomeUiEvent.ShowMessage("Linked placement is no longer available"))
                return@launch
            }
            overlayFlow.update {
                it.copy(
                    showSearch = false,
                    historyPlacementId = null
                )
            }
            searchQueryFlow.value = ""
            focusEntry(entry)
        }
    }

    fun openEntryById(entryId: String) {
        viewModelScope.launch {
            val entry = journalQueries.getEntryById(entryId) ?: run {
                _events.tryEmit(HomeUiEvent.ShowMessage("Entry is no longer available"))
                return@launch
            }
            dismissAllOverlaysForNavigation()
            focusEntry(entry)
        }
    }

    fun openDateFromIntent(date: LocalDate) {
        dismissAllOverlaysForNavigation()
        selectDate(date)
    }

    private fun dismissAllOverlaysForNavigation() {
        overlayFlow.update { it.withAllOverlaysClosed() }
        searchQueryFlow.value = ""
    }

    private fun focusEntry(entry: BulletEntry) {
        when (entry.logScope) {
            LogScope.DAILY, LogScope.COLLECTION -> {
                activeScopeFlow.value = JournalViewScope.DAILY
                selectedDateFlow.value = entry.logDate
                activeFilterFlow.value = EntryFilter.ALL
            }
            LogScope.MONTHLY -> {
                activeScopeFlow.value = JournalViewScope.MONTHLY
                selectedMonthFlow.value = entry.yearMonth
                monthlySubTabFlow.value = if (entry.hasSpecificDay) {
                    MonthlySubTab.CALENDAR
                } else {
                    MonthlySubTab.TASKS
                }
            }
            LogScope.FUTURE -> {
                activeScopeFlow.value = JournalViewScope.FUTURE
                val monthsAway = (entry.yearMonth.year - todayFlow.value.year) * 12 +
                    (entry.yearMonth.monthValue - todayFlow.value.monthValue) + 1
                if (monthsAway > futureHorizonFlow.value) {
                    futureHorizonFlow.value = monthsAway
                }
            }
        }
        highlightPlacementTemporarily(entry.placementId)
    }

    private fun highlightPlacementTemporarily(placementId: String) {
        highlightClearJob?.cancel()
        overlayFlow.update { it.copy(highlightedPlacementId = placementId) }
        highlightClearJob = viewModelScope.launch {
            delay(1_800L)
            overlayFlow.update {
                if (it.highlightedPlacementId == placementId) it.copy(highlightedPlacementId = null) else it
            }
        }
    }

    fun openEntryHistory(placementId: String) {
        overlayFlow.update { it.copy(historyPlacementId = placementId) }
    }

    fun dismissEntryHistory() {
        overlayFlow.update { it.copy(historyPlacementId = null) }
    }

    fun setSettingsVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showSettings = visible) }
    }

    fun setDatePickerVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showDatePicker = visible) }
    }

    fun setMonthPickerVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showMonthPicker = visible) }
    }

    fun setCarryOverSheetVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showCarryOverSheet = visible) }
    }

    fun setIncomingFutureSheetVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showIncomingFutureSheet = visible) }
    }

    fun setMonthlyCarryOverSheetVisible(visible: Boolean) {
        overlayFlow.update { it.copy(showMonthlyCarryOverSheet = visible) }
    }

    fun requestMove(entry: BulletEntry, initialMode: MoveMode) {
        overlayFlow.update { it.copy(moveSheetRequest = MoveSheetRequest(entry, initialMode)) }
    }

    fun dismissMove() {
        overlayFlow.update { it.copy(moveSheetRequest = null) }
    }

    fun requestLinkApps(entry: BulletEntry) {
        overlayFlow.update { it.copy(linkAppTargetEntry = entry) }
    }

    fun dismissLinkApps() {
        overlayFlow.update { it.copy(linkAppTargetEntry = null) }
    }

    fun saveComposerEntry(
        existingEntry: BulletEntry?,
        targetScope: LogScope,
        targetDate: LocalDate,
        targetYearMonth: YearMonth,
        hasSpecificDay: Boolean,
        type: BulletType,
        content: String,
        details: String?,
        eventTimeMinutes: Int?,
        isPriority: Boolean,
        isInspiration: Boolean,
        linkedApps: List<LinkedApp>
    ) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            if (existingEntry == null) {
                journalCommands.dispatch(
                    JournalCommand.AddEntry(
                        logDate = targetDate,
                        yearMonth = targetYearMonth,
                        logScope = targetScope,
                        hasSpecificDay = hasSpecificDay,
                        type = type,
                        content = cleaned,
                        details = details,
                        eventTimeMinutes = eventTimeMinutes,
                        isPriority = isPriority,
                        isInspiration = isInspiration,
                        linkedApps = linkedApps
                    )
                )
            } else {
                journalCommands.dispatch(
                    JournalCommand.UpdateEntry(
                        existingEntry.copy(
                            logDate = targetDate,
                            yearMonth = targetYearMonth,
                            logScope = targetScope,
                            hasSpecificDay = hasSpecificDay,
                            type = type,
                            content = cleaned,
                            details = details?.trimEnd()?.takeIf { it.isNotBlank() },
                            eventTimeMinutes = if (type == BulletType.EVENT) eventTimeMinutes else null,
                            isPriority = isPriority,
                            isInspiration = isInspiration,
                            linkedApps = linkedApps
                        )
                    )
                )
            }
            overlayFlow.update { it.copy(composerState = ComposerState.Closed) }
        }
    }

    fun autosaveEditingEntry(
        originalEntry: BulletEntry,
        targetScope: LogScope,
        targetDate: LocalDate,
        targetYearMonth: YearMonth,
        hasSpecificDay: Boolean,
        type: BulletType,
        content: String,
        details: String?,
        eventTimeMinutes: Int?,
        isPriority: Boolean,
        isInspiration: Boolean,
        linkedApps: List<LinkedApp>
    ) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            journalCommands.dispatch(
                JournalCommand.UpdateEntry(
                    originalEntry.copy(
                        logDate = targetDate,
                        yearMonth = targetYearMonth,
                        logScope = targetScope,
                        hasSpecificDay = hasSpecificDay,
                        type = type,
                        content = cleaned,
                        details = details?.trimEnd()?.takeIf { it.isNotBlank() },
                        eventTimeMinutes = if (type == BulletType.EVENT) eventTimeMinutes else null,
                        isPriority = isPriority,
                        isInspiration = isInspiration,
                        linkedApps = linkedApps
                    )
                )
            )
        }
    }

    fun revertEditingEntry(originalEntry: BulletEntry) {
        viewModelScope.launch {
            journalCommands.dispatch(JournalCommand.UpdateEntry(originalEntry))
        }
    }

    fun toggleComplete(entry: BulletEntry) {
        viewModelScope.launch {
            journalCommands.dispatch(JournalCommand.ToggleTaskCompletion(entry.id))
        }
    }

    fun toggleDetailsChecklistItem(entry: BulletEntry, lineIndex: Int) {
        viewModelScope.launch {
            val result = journalCommands.dispatch(
                JournalCommand.ToggleChecklistItem(entry.id, lineIndex)
            ) ?: return@launch
            if (result.changed &&
                result.entry.type == BulletType.TASK &&
                result.entry.canonicalStatus == TaskStatus.OPEN &&
                result.justCompletedAll
            ) {
                emitAction(
                    message = "All ${result.newSummary.total} checklist items done",
                    actionLabel = "Complete task"
                ) {
                    journalCommands.dispatch(
                        JournalCommand.SetEntryStatus(result.entry.id, TaskStatus.COMPLETED)
                    )
                }
            }
        }
    }

    fun removeHistoricalPlacement(entry: BulletEntry) {
        viewModelScope.launch {
            val removed = journalCommands.dispatch(
                JournalCommand.RemoveHistoricalPlacement(entry.placementId)
            ) ?: return@launch
            emitUndo("Removed from this log") {
                journalCommands.dispatch(JournalCommand.RestorePlacement(removed))
            }
        }
    }

    fun togglePriority(entry: BulletEntry) {
        viewModelScope.launch {
            journalCommands.dispatch(JournalCommand.TogglePriority(entry.id))
        }
    }

    fun toggleInspiration(entry: BulletEntry) {
        viewModelScope.launch {
            journalCommands.dispatch(JournalCommand.ToggleInspiration(entry.id))
        }
    }

    fun cancelOrRestoreEntry(entry: BulletEntry) {
        viewModelScope.launch {
            val targetStatus = if (entry.canonicalStatus == TaskStatus.CANCELLED) {
                TaskStatus.OPEN
            } else {
                TaskStatus.CANCELLED
            }
            val previous = journalCommands.dispatch(
                JournalCommand.SetEntryStatus(entry.id, targetStatus)
            ) ?: return@launch
            if (targetStatus == TaskStatus.CANCELLED) {
                emitUndo("Entry cancelled") {
                    journalCommands.dispatch(
                        JournalCommand.SetEntryStatus(entry.id, previous.canonicalStatus)
                    )
                }
            }
        }
    }

    fun deleteEntry(entry: BulletEntry) {
        viewModelScope.launch {
            val deleted = journalCommands.dispatch(JournalCommand.DeleteEntry(entry.id)) ?: return@launch
            emitUndo("Entry deleted") {
                journalCommands.dispatch(JournalCommand.RestoreEntry(deleted))
            }
        }
    }

    fun confirmMove(entry: BulletEntry, destination: MoveDestination, mode: MoveMode) {
        viewModelScope.launch {
            val result = journalCommands.dispatch(
                JournalCommand.MoveEntry(entry.id, destination, mode)
            )
            overlayFlow.update { it.copy(moveSheetRequest = null) }
            if (result == null) {
                _events.tryEmit(HomeUiEvent.ShowMessage("Already in this log"))
                return@launch
            }
            val verb = if (mode == MoveMode.MIGRATE) "Migrated" else "Scheduled"
            val label = formatDestinationLabel(destination)
            emitUndo("$verb to $label") {
                journalCommands.dispatch(JournalCommand.UndoMove(result))
            }
        }
    }

    fun migrateEntry(entry: BulletEntry, targetDate: LocalDate) {
        confirmMove(entry, MoveDestination.Daily(targetDate), MoveMode.MIGRATE)
    }

    fun migrateEntryToNextDay(entry: BulletEntry) {
        val targetDate = if (entry.logScope == LogScope.DAILY || entry.hasSpecificDay) {
            entry.logDate.plusDays(1)
        } else {
            todayFlow.value.plusDays(1)
        }
        migrateEntry(entry, targetDate)
    }

    fun pullFutureEntryToMonthly(entry: BulletEntry, targetMonthOverride: YearMonth? = null) {
        val month = targetMonthOverride ?: entry.yearMonth
        confirmMove(entry, futureToMonthlyDestination(entry, month), MoveMode.MIGRATE)
    }

    fun pullAllIncomingFutureToMonthly() {
        val items = uiState.value.incomingFutureTasksForMonth
        if (items.isEmpty()) return
        val targetMonth = selectedMonthFlow.value
        viewModelScope.launch {
            val moved = journalCommands.dispatch(
                JournalCommand.MoveEntries(
                    items.map { entry ->
                        MoveEntrySpec(
                            entryId = entry.id,
                            destination = futureToMonthlyDestination(entry, targetMonth),
                            mode = MoveMode.MIGRATE
                        )
                    }
                )
            )
            overlayFlow.update { it.copy(showIncomingFutureSheet = false) }
            if (moved.isNotEmpty()) {
                emitUndo("Pulled ${moved.size} item${if (moved.size == 1) "" else "s"} to Monthly") {
                    journalCommands.dispatch(JournalCommand.UndoMoves(moved))
                }
            }
        }
    }

    fun pullBucketFutureToMonthly(bucket: FutureMonthBucket) {
        val openEntries = bucket.entries.filter { it.isActivePlacement && it.canonicalStatus == TaskStatus.OPEN }
        if (openEntries.isEmpty()) return
        val targetMonth = if (bucket.isDueOrPast) YearMonth.from(todayFlow.value) else bucket.yearMonth
        viewModelScope.launch {
            val moved = journalCommands.dispatch(
                JournalCommand.MoveEntries(
                    openEntries.map { entry ->
                        MoveEntrySpec(
                            entryId = entry.id,
                            destination = futureToMonthlyDestination(entry, targetMonth),
                            mode = MoveMode.MIGRATE
                        )
                    }
                )
            )
            if (moved.isNotEmpty()) {
                emitUndo("Moved ${moved.size} item${if (moved.size == 1) "" else "s"} to Monthly") {
                    journalCommands.dispatch(JournalCommand.UndoMoves(moved))
                }
            }
        }
    }

    fun migrateAllCarryOverToToday() {
        val tasks = uiState.value.carryOverTasks
        if (tasks.isEmpty()) return
        val today = todayFlow.value
        viewModelScope.launch {
            val moved = journalCommands.dispatch(
                JournalCommand.MoveEntries(
                    tasks.map {
                        MoveEntrySpec(
                            entryId = it.id,
                            destination = MoveDestination.Daily(today),
                            mode = MoveMode.MIGRATE
                        )
                    }
                )
            )
            overlayFlow.update { it.copy(showCarryOverSheet = false) }
            if (moved.isNotEmpty()) {
                emitUndo("Migrated ${moved.size} task${if (moved.size == 1) "" else "s"} to today") {
                    journalCommands.dispatch(JournalCommand.UndoMoves(moved))
                }
            }
        }
    }

    fun migrateAllCarryOverMonthlyToCurrentMonth() {
        val tasks = uiState.value.carryOverMonthlyTasks
        if (tasks.isEmpty()) return
        val currentMonth = YearMonth.from(todayFlow.value)
        viewModelScope.launch {
            val moved = journalCommands.dispatch(
                JournalCommand.MoveEntries(
                    tasks.map {
                        MoveEntrySpec(
                            entryId = it.id,
                            destination = MoveDestination.MonthlyTask(currentMonth),
                            mode = MoveMode.MIGRATE
                        )
                    }
                )
            )
            overlayFlow.update { it.copy(showMonthlyCarryOverSheet = false) }
            if (moved.isNotEmpty()) {
                emitUndo("Migrated ${moved.size} monthly task${if (moved.size == 1) "" else "s"}") {
                    journalCommands.dispatch(JournalCommand.UndoMoves(moved))
                }
            }
        }
    }

    fun updateEntryLinkedApps(entry: BulletEntry, apps: List<LinkedApp>) {
        viewModelScope.launch {
            journalCommands.dispatch(JournalCommand.UpdateLinkedApps(entry.id, apps))
            overlayFlow.update { it.copy(linkAppTargetEntry = null) }
        }
    }

    fun undoLastAction(undoId: Long) {
        val action = undoActions.remove(undoId) ?: return
        viewModelScope.launch {
            action()
        }
    }

    fun launchApp(app: InstalledApp) {
        val launched = appsGateway.launchApp(app)
        if (!launched) {
            _events.tryEmit(HomeUiEvent.ShowMessage("Unable to open ${app.label}"))
        } else {
            overlayFlow.update { it.copy(showAppDrawer = false) }
        }
    }

    fun launchLinkedApp(app: LinkedApp) {
        val launched = appsGateway.launchLinkedApp(app)
        if (!launched) {
            _events.tryEmit(HomeUiEvent.ShowMessage("${app.cachedLabel} is not installed"))
        }
    }

    fun openAppInfo(app: InstalledApp) {
        appsGateway.openAppInfo(app)
    }

    fun openDockSlotPicker(slotIndex: Int) {
        if (slotIndex !in 0 until LauncherPreferences.MAX_PINNED_APPS) return
        overlayFlow.update { it.copy(dockSlotPickerIndex = slotIndex) }
    }

    fun dismissDockSlotPicker() {
        overlayFlow.update { it.copy(dockSlotPickerIndex = null) }
    }

    fun selectAppForDockSlot(slotIndex: Int, app: InstalledApp) {
        if (slotIndex !in 0 until LauncherPreferences.MAX_PINNED_APPS) return
        val updatedKeys = replaceDockSlotKey(
            currentSlotKeys = uiState.value.dockSlots.map { it?.appKey },
            slotIndex = slotIndex,
            newAppKey = app.appKey
        )
        overlayFlow.update { it.copy(dockSlotPickerIndex = null) }
        viewModelScope.launch {
            settingsGateway.setPinnedAppKeys(updatedKeys)
        }
    }

    fun dropAppOnDock(slotIndex: Int, app: InstalledApp) {
        if (slotIndex !in 0 until LauncherPreferences.MAX_PINNED_APPS) return
        val keys = replaceDockSlotKey(
            currentSlotKeys = uiState.value.dockSlots.map { it?.appKey },
            slotIndex = slotIndex,
            newAppKey = app.appKey,
        )
        viewModelScope.launch { settingsGateway.setPinnedAppKeys(keys) }
    }

    fun saveDrawerLayout(profile: Int, cells: Map<Int, DrawerItem>, undockedAppKey: String?) {
        val dockKeys = undockedAppKey?.let { key ->
            uiState.value.dockSlots.map { app -> app?.appKey?.takeUnless { it == key }.orEmpty() }
        }
        viewModelScope.launch { settingsGateway.setDrawerLayout(profile, cells, dockKeys) }
    }

    fun openDockMultiPicker() {
        overlayFlow.update { it.copy(showSettings = false, showDockMultiPicker = true) }
    }

    fun dismissDockMultiPicker() {
        overlayFlow.update { it.copy(showDockMultiPicker = false) }
    }

    fun saveDockApps(apps: List<LinkedApp>) {
        val keys = apps.map { it.appKey }.distinct().take(LauncherPreferences.MAX_PINNED_APPS)
        overlayFlow.update { it.copy(showDockMultiPicker = false) }
        viewModelScope.launch {
            settingsGateway.setPinnedAppKeys(keys)
        }
    }

    fun togglePinApp(app: InstalledApp) {
        viewModelScope.launch {
            val currentState = uiState.value
            if (currentState.settings.pinnedAppKeys.isEmpty()) {
                val baseKeys = currentState.dockSlots.mapNotNull { it?.appKey }.toMutableList()
                if (app.appKey in baseKeys) {
                    baseKeys.remove(app.appKey)
                } else {
                    if (baseKeys.size >= LauncherPreferences.MAX_PINNED_APPS) {
                        baseKeys[LauncherPreferences.MAX_PINNED_APPS - 1] = app.appKey
                    } else {
                        baseKeys.add(app.appKey)
                    }
                }
                settingsGateway.setPinnedAppKeys(baseKeys.distinct().take(LauncherPreferences.MAX_PINNED_APPS))
            } else {
                settingsGateway.togglePinnedApp(app.appKey)
            }
        }
    }

    fun setWallpaperScrimAlpha(alpha: Float) {
        viewModelScope.launch {
            settingsGateway.setWallpaperScrimAlpha(alpha)
        }
    }

    fun setHideCompletedTasks(hide: Boolean) {
        viewModelScope.launch {
            settingsGateway.setHideCompletedTasks(hide)
        }
    }

    fun setEInkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsGateway.setEInkMode(enabled)
        }
    }

    fun exportMarkdown(outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                val entries = journalQueries.getAllEntries()
                val markdown = MarkdownExporter.export(entries)
                outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(markdown) }
            }.onSuccess {
                _events.tryEmit(HomeUiEvent.ShowMessage("Exported Markdown journal"))
            }.onFailure {
                _events.tryEmit(HomeUiEvent.ShowMessage("Markdown export failed"))
            }
        }
    }

    fun exportJsonBackup(outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                val entries = journalQueries.getAllEntries()
                val now = System.currentTimeMillis()
                val encoded = JsonBackupCodec.encode(
                    entries = entries,
                    exportedAtEpochMs = now
                )
                outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(encoded) }
                settingsGateway.setLastBackupEpochMs(now)
            }.onSuccess {
                _events.tryEmit(HomeUiEvent.ShowMessage("JSON backup saved"))
            }.onFailure {
                _events.tryEmit(HomeUiEvent.ShowMessage("Backup failed"))
            }
        }
    }

    fun importJsonBackup(inputStream: InputStream, replaceExisting: Boolean) {
        viewModelScope.launch {
            val raw = runCatching {
                inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()

            if (raw == null) {
                _events.tryEmit(HomeUiEvent.ShowMessage("Could not read backup file"))
                return@launch
            }

            JsonBackupCodec.decode(raw)
                .onSuccess { backup ->
                    val domainEntries = backup.toDomainEntries()
                    journalCommands.dispatch(JournalCommand.RestoreBackup(domainEntries, replaceExisting))
                    val mode = if (replaceExisting) "Restored" else "Merged"
                    _events.tryEmit(
                        HomeUiEvent.ShowMessage("$mode ${domainEntries.size} entries")
                    )
                }
                .onFailure {
                    _events.tryEmit(HomeUiEvent.ShowMessage("Invalid backup file"))
                }
        }
    }

    private fun formatDestinationLabel(destination: MoveDestination): String {
        val locale = Locale.getDefault()
        return when (destination) {
            is MoveDestination.Daily -> "Daily · ${destination.date.format(DateTimeFormatter.ofPattern("MMM d", locale))}"
            is MoveDestination.MonthlyTask -> "Monthly · ${destination.yearMonth.format(DateTimeFormatter.ofPattern("MMM", locale))}"
            is MoveDestination.MonthlyCalendar -> "Monthly · ${destination.date.format(DateTimeFormatter.ofPattern("MMM d", locale))}"
            is MoveDestination.Future -> if (destination.specificDay != null) {
                "Future · ${destination.specificDay.format(DateTimeFormatter.ofPattern("MMM d", locale))}"
            } else {
                "Future · ${destination.yearMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", locale))}"
            }
        }
    }

    private fun emitUndo(message: String, undoAction: suspend () -> Unit) {
        emitAction(message = message, actionLabel = "Undo", action = undoAction)
    }

    private fun emitAction(
        message: String,
        actionLabel: String,
        action: suspend () -> Unit
    ) {
        val id = nextUndoId.getAndIncrement()
        undoActions[id] = action
        if (undoActions.size > 20) {
            undoActions.keys.minOrNull()?.let { undoActions.remove(it) }
        }
        _events.tryEmit(HomeUiEvent.ShowMessage(message = message, actionLabel = actionLabel, undoId = id))
    }

    private data class NavPrimary(
        val today: LocalDate,
        val scope: JournalViewScope,
        val selectedDate: LocalDate,
        val selectedMonth: YearMonth
    )

    private data class NavSecondary(
        val monthlySubTab: MonthlySubTab,
        val monthlyOnlyActiveDays: Boolean,
        val filter: EntryFilter,
        val futureHorizonMonths: Int
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val prefs = container.launcherPreferences
                    val appsRepo = container.installedAppsRepository

                    val settingsGateway = object : SettingsGateway {
                        override val settings: Flow<LauncherSettings> = prefs.settings
                        override suspend fun setWallpaperScrimAlpha(alpha: Float) =
                            prefs.setWallpaperScrimAlpha(alpha)
                        override suspend fun setHideCompletedTasks(hide: Boolean) =
                            prefs.setHideCompletedTasks(hide)
                        override suspend fun setEInkMode(enabled: Boolean) =
                            prefs.setEInkMode(enabled)
                        override suspend fun togglePinnedApp(appKey: String) =
                            prefs.togglePinnedApp(appKey)
                        override suspend fun setDrawerLayout(profile: Int, cells: Map<Int, DrawerItem>, dockKeys: List<String>?) =
                            prefs.setDrawerLayout(profile, cells, dockKeys)
                        override suspend fun setPinnedAppKeys(keys: List<String>) =
                            prefs.setPinnedAppKeys(keys)
                        override suspend fun setLastBackupEpochMs(epochMs: Long) =
                            prefs.setLastBackupEpochMs(epochMs)
                        override suspend fun setLastAutoMigratedDate(date: LocalDate) =
                            prefs.setLastAutoMigratedDate(date)
                    }

                    val appsGateway = object : InstalledAppsGateway {
                        override val installedApps: StateFlow<List<InstalledApp>> =
                            appsRepo.installedApps
                        override fun getCachedIcon(appKey: String): ImageBitmap? =
                            appsRepo.getCachedIcon(appKey)
                        override suspend fun loadIcon(appKey: String): ImageBitmap? =
                            appsRepo.loadIcon(appKey)
                        override fun launchApp(app: InstalledApp): Boolean =
                            appsRepo.launchApp(app)
                        override fun launchLinkedApp(app: LinkedApp): Boolean =
                            appsRepo.launchLinkedApp(app)
                        override fun openAppInfo(app: InstalledApp): Boolean =
                            appsRepo.openAppInfo(app)
                    }

                    return HomeViewModel(
                        journalQueries = container.journalQueries,
                        journalCommands = container.journalCommands,
                        settingsGateway = settingsGateway,
                        appsGateway = appsGateway
                    ) as T
                }
            }
    }
}
