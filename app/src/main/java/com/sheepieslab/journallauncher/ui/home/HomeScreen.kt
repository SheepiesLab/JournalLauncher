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

import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.sheepieslab.journallauncher.data.launcher.DefaultLauncherHelper
import com.sheepieslab.journallauncher.data.prefs.LauncherPreferences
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
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.components.BulletEntryRow
import com.sheepieslab.journallauncher.ui.components.LineageHistorySheet
import com.sheepieslab.journallauncher.ui.components.MoveEntrySheet
import com.sheepieslab.journallauncher.ui.components.StatusBarProtection
import com.sheepieslab.journallauncher.ui.composer.RapidLogSheet
import com.sheepieslab.journallauncher.ui.drawer.APP_DRAWER_PEEK_HEIGHT
import com.sheepieslab.journallauncher.ui.drawer.PersistentAppDrawerSheet
import com.sheepieslab.journallauncher.ui.drawer.rememberAppDrawerSheetState
import com.sheepieslab.journallauncher.ui.drawer.rememberHomePullUpDrawerNestedScroll
import com.sheepieslab.journallauncher.ui.future.FutureLogContent
import com.sheepieslab.journallauncher.ui.monthly.MonthYearPickerDialog
import com.sheepieslab.journallauncher.ui.monthly.MonthlyLogContent
import com.sheepieslab.journallauncher.ui.picker.AppPickerSheet
import com.sheepieslab.journallauncher.ui.picker.SingleAppPickerSheet
import com.sheepieslab.journallauncher.ui.search.SearchSheet
import com.sheepieslab.journallauncher.ui.settings.RestoreModeDialog
import com.sheepieslab.journallauncher.ui.settings.SettingsSheet
import com.sheepieslab.journallauncher.ui.theme.JournalLauncherTheme
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onRequestDefaultLauncher: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { stream ->
                viewModel.exportMarkdown(stream)
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { stream ->
                viewModel.exportJsonBackup(stream)
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeUiEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        withDismissAction = event.actionLabel == null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoId != null) {
                        viewModel.undoLastAction(event.undoId)
                    }
                }
            }
        }
    }

    val shouldInterceptBack = state.hasAnyOverlayOpen ||
        state.activeScope != JournalViewScope.DAILY ||
        !state.isToday ||
        state.isDefaultLauncher
    val navigationState = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = navigationState,
        isBackEnabled = shouldInterceptBack,
        onBackCompleted = {
            viewModel.dismissTopOverlay()
        }
    )

    HomeScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        loadAppIcon = viewModel::loadAppIcon,
        cachedIconProvider = viewModel::getCachedIcon,
        onSelectScope = viewModel::setActiveScope,
        onJumpToToday = viewModel::jumpToToday,
        onOpenDatePicker = { viewModel.setDatePickerVisible(true) },
        onSelectDate = viewModel::selectDate,
        onDismissDatePicker = { viewModel.setDatePickerVisible(false) },
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onJumpToCurrentMonth = viewModel::jumpToCurrentMonth,
        onOpenMonthPicker = { viewModel.setMonthPickerVisible(true) },
        onSelectMonth = viewModel::selectMonth,
        onDismissMonthPicker = { viewModel.setMonthPickerVisible(false) },
        onSelectMonthlySubTab = viewModel::setMonthlySubTab,
        onToggleMonthlyOnlyActiveDays = viewModel::toggleMonthlyOnlyActiveDays,
        onExtendFutureHorizon = viewModel::extendFutureHorizon,
        onSelectFilter = viewModel::setFilter,
        onOpenComposer = { viewModel.openNewEntryComposer() },
        onOpenComposerForDate = { date ->
            viewModel.openNewEntryComposer(
                scopeOverride = LogScope.MONTHLY,
                dateOverride = date,
                monthOverride = YearMonth.from(date),
                hasSpecificDayOverride = true
            )
        },
        onOpenComposerForMonthlyTask = {
            viewModel.openNewEntryComposer(
                scopeOverride = LogScope.MONTHLY,
                monthOverride = state.selectedMonth,
                hasSpecificDayOverride = false
            )
        },
        onOpenComposerForFutureMonth = { ym ->
            viewModel.openNewEntryComposer(
                scopeOverride = LogScope.FUTURE,
                monthOverride = ym,
                hasSpecificDayOverride = false
            )
        },
        onNewTaskForApp = { app ->
            viewModel.openNewEntryComposer(preLinkedApp = app.toLinkedApp())
        },
        onEditEntry = viewModel::openEditComposer,
        onCloseComposer = viewModel::closeComposer,
        onSaveEntry = viewModel::saveComposerEntry,
        onAutosaveEntry = viewModel::autosaveEditingEntry,
        onRevertEntry = viewModel::revertEditingEntry,
        onToggleComplete = viewModel::toggleComplete,
        onToggleChecklistLine = viewModel::toggleDetailsChecklistItem,
        onTogglePriority = viewModel::togglePriority,
        onToggleInspiration = viewModel::toggleInspiration,
        onCancelEntry = viewModel::cancelOrRestoreEntry,
        onDeleteEntry = viewModel::deleteEntry,
        onRemoveHistoricalPlacement = viewModel::removeHistoricalPlacement,
        onRequestMigrate = { entry -> viewModel.requestMove(entry, MoveMode.MIGRATE) },
        onRequestSchedule = { entry -> viewModel.requestMove(entry, MoveMode.SCHEDULE) },
        onDismissMove = viewModel::dismissMove,
        onConfirmMove = viewModel::confirmMove,
        onSwipeMigrateToNextDay = viewModel::migrateEntryToNextDay,
        onQuickMoveToToday = { entry ->
            viewModel.migrateEntry(entry, state.today)
        },
        onPullFutureEntryToMonthly = { entry ->
            viewModel.pullFutureEntryToMonthly(entry)
        },
        onPullBucketFutureToMonthly = viewModel::pullBucketFutureToMonthly,
        onOpenIncomingFutureSheet = { viewModel.setIncomingFutureSheetVisible(true) },
        onDismissIncomingFutureSheet = { viewModel.setIncomingFutureSheetVisible(false) },
        onPullIncomingFutureOne = { entry ->
            viewModel.pullFutureEntryToMonthly(entry, targetMonthOverride = state.selectedMonth)
        },
        onPullAllIncomingFuture = viewModel::pullAllIncomingFutureToMonthly,
        onOpenMonthlyCarryOverSheet = { viewModel.setMonthlyCarryOverSheetVisible(true) },
        onDismissMonthlyCarryOverSheet = { viewModel.setMonthlyCarryOverSheetVisible(false) },
        onMigrateMonthlyCarryOverOne = { entry ->
            viewModel.confirmMove(entry, MoveDestination.MonthlyTask(YearMonth.from(state.today)), MoveMode.MIGRATE)
        },
        onMigrateAllMonthlyCarryOver = viewModel::migrateAllCarryOverMonthlyToCurrentMonth,
        onRequestLinkApps = viewModel::requestLinkApps,
        onDismissLinkApps = viewModel::dismissLinkApps,
        onConfirmLinkApps = viewModel::updateEntryLinkedApps,
        onOpenCarryOverSheet = { viewModel.setCarryOverSheetVisible(true) },
        onDismissCarryOverSheet = { viewModel.setCarryOverSheetVisible(false) },
        onMigrateCarryOverToToday = { entry ->
            viewModel.migrateEntry(entry, state.today)
        },
        onMigrateAllCarryOverToToday = viewModel::migrateAllCarryOverToToday,
        onNavigateToPlacement = viewModel::navigateToPlacement,
        onViewHistory = viewModel::openEntryHistory,
        onDismissHistory = viewModel::dismissEntryHistory,
        onLaunchApp = viewModel::launchApp,
        onLaunchLinkedApp = viewModel::launchLinkedApp,
        onTogglePinApp = viewModel::togglePinApp,
        onOpenAppInfo = viewModel::openAppInfo,
        onAppDrawerExpandedChange = viewModel::setAppDrawerVisible,
        onReplaceDockSlot = viewModel::openDockSlotPicker,
        onDropAppOnDock = viewModel::dropAppOnDock,
        onSaveDrawerLayout = viewModel::saveDrawerLayout,
        onDismissDockSlotPicker = viewModel::dismissDockSlotPicker,
        onSelectAppForDockSlot = viewModel::selectAppForDockSlot,
        onOpenDockMultiPicker = viewModel::openDockMultiPicker,
        onDismissDockMultiPicker = viewModel::dismissDockMultiPicker,
        onSaveDockApps = viewModel::saveDockApps,
        onOpenSearch = { viewModel.setSearchVisible(true) },
        onDismissSearch = { viewModel.setSearchVisible(false) },
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectSearchEntry = viewModel::openEntryFromSearch,
        onOpenSettings = {
            viewModel.setDefaultLauncherStatus(DefaultLauncherHelper.isDefaultHomeApp(context))
            viewModel.setSettingsVisible(true)
        },
        onDismissSettings = { viewModel.setSettingsVisible(false) },
        onRequestDefaultLauncher = onRequestDefaultLauncher,
        onScrimAlphaChange = viewModel::setWallpaperScrimAlpha,
        onHideCompletedChange = viewModel::setHideCompletedTasks,
        onEInkModeChange = viewModel::setEInkMode,
        onExportMarkdown = {
            exportMarkdownLauncher.launch("journal-launcher-${state.today}.md")
        },
        onExportJson = {
            exportJsonLauncher.launch("journal-launcher-backup-${state.today}.json")
        },
        onImportJson = {
            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
    )

    pendingRestoreUri?.let { uri ->
        RestoreModeDialog(
            onMerge = {
                pendingRestoreUri = null
                context.contentResolver.openInputStream(uri)?.let { stream ->
                    viewModel.importJsonBackup(stream, replaceExisting = false)
                }
            },
            onReplace = {
                pendingRestoreUri = null
                context.contentResolver.openInputStream(uri)?.let { stream ->
                    viewModel.importJsonBackup(stream, replaceExisting = true)
                }
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onSelectScope: (JournalViewScope) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onDismissDatePicker: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onDismissMonthPicker: () -> Unit,
    onSelectMonthlySubTab: (MonthlySubTab) -> Unit,
    onToggleMonthlyOnlyActiveDays: () -> Unit,
    onExtendFutureHorizon: () -> Unit,
    onSelectFilter: (EntryFilter) -> Unit,
    onOpenComposer: () -> Unit,
    onOpenComposerForDate: (LocalDate) -> Unit,
    onOpenComposerForMonthlyTask: () -> Unit,
    onOpenComposerForFutureMonth: (YearMonth) -> Unit,
    onNewTaskForApp: (InstalledApp) -> Unit,
    onEditEntry: (BulletEntry) -> Unit,
    onCloseComposer: () -> Unit,
    onSaveEntry: (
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
    ) -> Unit,
    onAutosaveEntry: (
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
    ) -> Unit,
    onRevertEntry: (BulletEntry) -> Unit,
    onToggleComplete: (BulletEntry) -> Unit,
    onToggleChecklistLine: (BulletEntry, Int) -> Unit,
    onTogglePriority: (BulletEntry) -> Unit,
    onToggleInspiration: (BulletEntry) -> Unit,
    onCancelEntry: (BulletEntry) -> Unit,
    onDeleteEntry: (BulletEntry) -> Unit,
    onRemoveHistoricalPlacement: (BulletEntry) -> Unit,
    onRequestMigrate: (BulletEntry) -> Unit,
    onRequestSchedule: (BulletEntry) -> Unit,
    onDismissMove: () -> Unit,
    onConfirmMove: (BulletEntry, MoveDestination, MoveMode) -> Unit,
    onSwipeMigrateToNextDay: (BulletEntry) -> Unit,
    onQuickMoveToToday: (BulletEntry) -> Unit,
    onPullFutureEntryToMonthly: (BulletEntry) -> Unit,
    onPullBucketFutureToMonthly: (FutureMonthBucket) -> Unit,
    onOpenIncomingFutureSheet: () -> Unit,
    onDismissIncomingFutureSheet: () -> Unit,
    onPullIncomingFutureOne: (BulletEntry) -> Unit,
    onPullAllIncomingFuture: () -> Unit,
    onOpenMonthlyCarryOverSheet: () -> Unit,
    onDismissMonthlyCarryOverSheet: () -> Unit,
    onMigrateMonthlyCarryOverOne: (BulletEntry) -> Unit,
    onMigrateAllMonthlyCarryOver: () -> Unit,
    onRequestLinkApps: (BulletEntry) -> Unit,
    onDismissLinkApps: () -> Unit,
    onConfirmLinkApps: (BulletEntry, List<LinkedApp>) -> Unit,
    onOpenCarryOverSheet: () -> Unit,
    onDismissCarryOverSheet: () -> Unit,
    onMigrateCarryOverToToday: (BulletEntry) -> Unit,
    onMigrateAllCarryOverToToday: () -> Unit,
    onNavigateToPlacement: (String) -> Unit,
    onViewHistory: (String) -> Unit,
    onDismissHistory: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLaunchLinkedApp: (LinkedApp) -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    onOpenAppInfo: (InstalledApp) -> Unit,
    onAppDrawerExpandedChange: (Boolean) -> Unit,
    onReplaceDockSlot: (Int) -> Unit,
    onDropAppOnDock: (Int, InstalledApp) -> Unit,
    onSaveDrawerLayout: (Int, Map<Int, DrawerItem>, String?) -> Unit,
    onDismissDockSlotPicker: () -> Unit,
    onSelectAppForDockSlot: (Int, InstalledApp) -> Unit,
    onOpenDockMultiPicker: () -> Unit,
    onDismissDockMultiPicker: () -> Unit,
    onSaveDockApps: (List<LinkedApp>) -> Unit,
    onOpenSearch: () -> Unit,
    onDismissSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchEntry: (BulletEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onScrimAlphaChange: (Float) -> Unit,
    onHideCompletedChange: (Boolean) -> Unit,
    onEInkModeChange: (Boolean) -> Unit,
    onExportMarkdown: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = remember { Locale.getDefault() }
    val dateSubtitleFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEE, MMM d", locale)
    }
    val dateTitleFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("MMM d", locale)
    }
    val monthTitleFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("MMM yyyy", locale)
    }

    val topTitle: String
    val topSubtitle: String
    val onTitleClick: (() -> Unit)?
    val titleClickLabel: String?
    when (state.activeScope) {
        JournalViewScope.DAILY -> {
            topTitle = when (state.selectedDate) {
                state.today -> "Today"
                state.today.minusDays(1) -> "Yesterday"
                state.today.plusDays(1) -> "Tomorrow"
                else -> state.selectedDate.format(dateTitleFormatter)
            }
            topSubtitle = state.selectedDate.format(dateSubtitleFormatter)
            onTitleClick = onOpenDatePicker
            titleClickLabel = "Pick date"
        }
        JournalViewScope.MONTHLY -> {
            topTitle = state.selectedMonth.format(monthTitleFormatter)
            topSubtitle = if (state.isCurrentMonth) "This month" else "Monthly log"
            onTitleClick = onOpenMonthPicker
            titleClickLabel = "Pick month"
        }
        JournalViewScope.FUTURE -> {
            topTitle = "Future Log"
            topSubtitle = "Next ${state.futureHorizonMonths} months"
            onTitleClick = null
            titleClickLabel = null
        }
    }

    val isEInk = LocalEInkMode.current
    val drawerState = rememberAppDrawerSheetState(
        initialExpanded = state.showAppDrawer,
        lowAnimation = isEInk
    )
    val pullUpDrawerNestedScroll = rememberHomePullUpDrawerNestedScroll(
        drawerState = drawerState,
        isExpanded = state.showAppDrawer,
        onExpandedChange = onAppDrawerExpandedChange
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WallpaperSurfaceDefaults.scrimColor(state.settings.wallpaperScrimAlpha))
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            },
            topBar = {
                Column(
                    modifier = if (isEInk) {
                        Modifier.background(MaterialTheme.colorScheme.surface)
                    } else {
                        Modifier
                    }
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (isEInk) MaterialTheme.colorScheme.surface else Color.Transparent,
                            scrolledContainerColor = if (isEInk) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            }
                        ),
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(
                                            if (onTitleClick != null) {
                                                Modifier.clickable(
                                                    onClickLabel = titleClickLabel,
                                                    onClick = onTitleClick
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = topTitle,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (onTitleClick != null) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDropDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = topSubtitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                        maxLines = 1
                                    )
                                }
                                if (state.activeScope == JournalViewScope.DAILY &&
                                    state.selectedDate in state.today..state.today.plusDays(7)
                                ) {
                                    JournalWeather(date = state.selectedDate, today = state.today)
                                }
                            }
                        },
                        actions = {
                            when (state.activeScope) {
                                JournalViewScope.DAILY -> Unit
                                JournalViewScope.MONTHLY -> {
                                    IconButton(onClick = onPreviousMonth) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                                    }
                                    IconButton(onClick = onNextMonth) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                                    }
                                }
                                JournalViewScope.FUTURE -> Unit
                            }
                            IconButton(onClick = onOpenSearch) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search journal")
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        }
                    )

                    ScopeSwitcherRow(
                        activeScope = state.activeScope,
                        showMonthlyBadge = state.currentMonthIncomingFutureCount > 0,
                        onSelectScope = onSelectScope,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp)
                    )
                    if (isEInk) {
                        HorizontalDivider(
                            thickness = WallpaperSurfaceDefaults.dividerThickness(),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onOpenComposer,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = APP_DRAWER_PEEK_HEIGHT)
                        .then(
                            if (isEInk) {
                                Modifier.border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = FloatingActionButtonDefaults.extendedFabShape
                                )
                            } else {
                                Modifier
                            }
                        ),
                    elevation = if (isEInk) {
                        FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp
                        )
                    } else {
                        FloatingActionButtonDefaults.elevation()
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Log") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottomListPadding = navBarBottom + APP_DRAWER_PEEK_HEIGHT + 92.dp
            val sharedContentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = bottomListPadding
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullUpDrawerNestedScroll)
            ) {
                when (state.activeScope) {
                JournalViewScope.DAILY -> {
                    val dailyPagerState = rememberPagerState(
                        initialPage = dateToDailyPage(state.selectedDate),
                        pageCount = { DAILY_PAGER_PAGE_COUNT }
                    )
                    val latestSelectedDate by rememberUpdatedState(state.selectedDate)
                    val currentOnSelectDate by rememberUpdatedState(onSelectDate)
                    var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }

                    LaunchedEffect(dailyPagerState) {
                        snapshotFlow { dailyPagerState.currentPage }
                            .distinctUntilChanged()
                            .collect { page ->
                                if (programmaticTargetPage != null) return@collect
                                val pageDate = dailyPageToDate(page)
                                if (pageDate != latestSelectedDate) {
                                    currentOnSelectDate(pageDate)
                                }
                            }
                    }

                    LaunchedEffect(state.selectedDate, isEInk) {
                        val targetPage = dateToDailyPage(state.selectedDate)
                        if (dailyPagerState.currentPage != targetPage) {
                            programmaticTargetPage = targetPage
                            try {
                                if (!isEInk && abs(targetPage - dailyPagerState.currentPage) <= 2) {
                                    dailyPagerState.animateScrollToPage(targetPage)
                                } else {
                                    dailyPagerState.scrollToPage(targetPage)
                                }
                            } finally {
                                if (programmaticTargetPage == targetPage) {
                                    programmaticTargetPage = null
                                }
                            }
                        }
                    }

                    val blockFilterHorizontalSpillover = remember {
                        object : NestedScrollConnection {
                            override fun onPostScroll(
                                consumed: Offset,
                                available: Offset,
                                source: NestedScrollSource
                            ): Offset = Offset(x = available.x, y = 0f)

                            override suspend fun onPostFling(
                                consumed: Velocity,
                                available: Velocity
                            ): Velocity = Velocity(x = available.x, y = 0f)
                        }
                    }

                    val density = LocalDensity.current
                    val basePagerFling = PagerDefaults.flingBehavior(
                        state = dailyPagerState,
                        snapPositionalThreshold = 1f / 3f
                    )
                    val minHorizontalFlickPx = with(density) { 180.dp.toPx() }
                    val composeSnapVelocityPx = with(density) { 450.dp.toPx() }
                    val dailyPagerFlingBehavior = remember(
                        basePagerFling,
                        minHorizontalFlickPx,
                        composeSnapVelocityPx
                    ) {
                        object : TargetedFlingBehavior {
                            override suspend fun ScrollScope.performFling(
                                initialVelocity: Float,
                                onRemainingDistanceUpdated: (Float) -> Unit
                            ): Float {
                                val effectiveVelocity = adjustHorizontalPagerFlingVelocity(
                                    initialVelocityPx = initialVelocity,
                                    minFlickVelocityPx = minHorizontalFlickPx,
                                    composeSnapVelocityPx = composeSnapVelocityPx
                                )
                                return with(basePagerFling) {
                                    performFling(effectiveVelocity, onRemainingDistanceUpdated)
                                }
                            }
                        }
                    }

                    HorizontalPager(
                        state = dailyPagerState,
                        flingBehavior = dailyPagerFlingBehavior,
                        beyondViewportPageCount = 1,
                        key = { it },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                            .consumeWindowInsets(innerPadding)
                    ) { page ->
                        val pageDate = dailyPageToDate(page)
                        val pageIsToday = pageDate == state.today
                        val pageEntries = state.dailyEntriesByDate[pageDate]
                            ?: if (pageDate == state.selectedDate) state.entries else emptyList()
                        val pageTotalCount = state.dailyTotalCountByDate[pageDate]
                            ?: if (pageDate == state.selectedDate) state.allEntriesForDateCount else 0
                        val pageListState = rememberLazyListState()

                        LaunchedEffect(state.highlightedPlacementId, pageDate, pageEntries, isEInk) {
                            if (pageDate == state.selectedDate && state.highlightedPlacementId != null) {
                                val idx = pageEntries.indexOfFirst { it.placementId == state.highlightedPlacementId }
                                if (idx >= 0) {
                                    val headerOffset = (if (isEInk || !pageIsToday) 1 else 0) +
                                        (if (pageIsToday && state.carryOverTasks.isNotEmpty()) 1 else 0) + 1
                                    if (isEInk) {
                                        pageListState.scrollToItem(headerOffset + idx)
                                    } else {
                                        pageListState.animateScrollToItem(headerOffset + idx)
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = bottomListPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isEInk) {
                                item(key = "eink_day_nav") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { onSelectDate(pageDate.minusDays(1)) },
                                            border = WallpaperSurfaceDefaults.chipBorder(),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronLeft,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text("Prev")
                                        }
                                        if (!pageIsToday) {
                                            OutlinedButton(
                                                onClick = onJumpToToday,
                                                border = WallpaperSurfaceDefaults.chipBorder(selected = true),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Today,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Today")
                                            }
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        OutlinedButton(
                                            onClick = { onSelectDate(pageDate.plusDays(1)) },
                                            border = WallpaperSurfaceDefaults.chipBorder(),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("Next")
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else if (!pageIsToday) {
                                item(key = "jump_today") {
                                    AssistChip(
                                        onClick = onJumpToToday,
                                        label = { Text("Back to Today") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Today,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        border = null
                                    )
                                }
                            }

                            if (pageIsToday && state.carryOverTasks.isNotEmpty()) {
                                item(key = "carry_over_banner") {
                                    CarryOverBanner(
                                        text = "${state.carryOverTasks.size} open task${if (state.carryOverTasks.size == 1) "" else "s"} from earlier",
                                        onClick = onOpenCarryOverSheet
                                    )
                                }
                            }

                            item(key = "filter_strip") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .nestedScroll(blockFilterHorizontalSpillover)
                                ) {
                                    items(EntryFilter.entries) { filter ->
                                        val selected = state.activeFilter == filter
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSelectFilter(filter) },
                                            label = { Text(filter.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = if (isEInk) {
                                                    MaterialTheme.colorScheme.surface
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                                                },
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                selectedContainerColor = if (isEInk) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
                                                },
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            border = WallpaperSurfaceDefaults.chipBorder(selected = selected)
                                        )
                                    }
                                }
                            }

                            if (pageEntries.isEmpty()) {
                                item(key = "empty_state") {
                                    DailyLogEmptyCard(
                                        isToday = pageIsToday,
                                        hasHiddenEntries = pageTotalCount > 0,
                                        hiddenByCompletedSettingOnly = pageTotalCount > 0 &&
                                            state.activeFilter == EntryFilter.ALL &&
                                            state.settings.hideCompletedTasks,
                                        onClearFilter = { onSelectFilter(EntryFilter.ALL) },
                                        onShowCompleted = { onHideCompletedChange(false) }
                                    )
                                }
                            } else {
                                items(
                                    items = pageEntries,
                                    key = { it.placementId }
                                ) { entry ->
                                    BulletEntryRow(
                                        entry = entry,
                                        installedAppKeys = state.installedAppKeys,
                                        loadAppIcon = loadAppIcon,
                                        cachedIconProvider = cachedIconProvider,
                                        modifier = if (isEInk) Modifier else Modifier.animateItem(),
                                        lineageInfo = state.lineageByPlacementId[entry.placementId],
                                        isHighlighted = entry.placementId == state.highlightedPlacementId,
                                        onToggleComplete = { onToggleComplete(entry) },
                                        onToggleChecklistLine = { lineIdx -> onToggleChecklistLine(entry, lineIdx) },
                                        onEdit = { onEditEntry(entry) },
                                        onLaunchApp = onLaunchLinkedApp,
                                        onLinkApps = { onRequestLinkApps(entry) },
                                        onTogglePriority = { onTogglePriority(entry) },
                                        onToggleInspiration = { onToggleInspiration(entry) },
                                        onMigrate = { onRequestMigrate(entry) },
                                        onSchedule = { onRequestSchedule(entry) },
                                        onCancel = { onCancelEntry(entry) },
                                        onDelete = { onDeleteEntry(entry) },
                                        onRemoveFromThisLog = if (!entry.isActivePlacement) {
                                            { onRemoveHistoricalPlacement(entry) }
                                        } else {
                                            null
                                        },
                                        onSwipeMigrate = { onSwipeMigrateToNextDay(entry) },
                                        onNavigateToPlacement = onNavigateToPlacement,
                                        onViewHistory = { onViewHistory(entry.placementId) }
                                    )
                                }
                            }
                        }
                    }
                }

                JournalViewScope.MONTHLY -> {
                    MonthlyLogContent(
                        selectedMonth = state.selectedMonth,
                        isCurrentMonth = state.isCurrentMonth,
                        monthlySubTab = state.monthlySubTab,
                        onlyActiveDays = state.monthlyCalendarOnlyActiveDays,
                        calendarDays = state.monthlyCalendarDays,
                        monthlyTasks = state.monthlyTasks,
                        incomingFutureCount = state.incomingFutureTasksForMonth.size,
                        carryOverMonthlyCount = state.carryOverMonthlyTasks.size,
                        lineageByPlacementId = state.lineageByPlacementId,
                        highlightedPlacementId = state.highlightedPlacementId,
                        installedAppKeys = state.installedAppKeys,
                        loadAppIcon = loadAppIcon,
                        cachedIconProvider = cachedIconProvider,
                        contentPadding = sharedContentPadding,
                        onJumpToCurrentMonth = onJumpToCurrentMonth,
                        onSelectSubTab = onSelectMonthlySubTab,
                        onToggleOnlyActiveDays = onToggleMonthlyOnlyActiveDays,
                        onOpenIncomingFuture = onOpenIncomingFutureSheet,
                        onOpenCarryOverMonthly = onOpenMonthlyCarryOverSheet,
                        onOpenDailyDate = onSelectDate,
                        onAddMilestoneForDate = onOpenComposerForDate,
                        onAddMonthlyTask = onOpenComposerForMonthlyTask,
                        onToggleComplete = onToggleComplete,
                        onToggleChecklistLine = onToggleChecklistLine,
                        onEditEntry = onEditEntry,
                        onLaunchApp = onLaunchLinkedApp,
                        onLinkApps = onRequestLinkApps,
                        onTogglePriority = onTogglePriority,
                        onToggleInspiration = onToggleInspiration,
                        onMigrate = onRequestMigrate,
                        onSchedule = onRequestSchedule,
                        onCancel = onCancelEntry,
                        onDelete = onDeleteEntry,
                        onRemoveHistoricalPlacement = onRemoveHistoricalPlacement,
                        onQuickMoveToToday = onQuickMoveToToday,
                        onNavigateToPlacement = onNavigateToPlacement,
                        onViewHistory = onViewHistory,
                        modifier = Modifier.consumeWindowInsets(innerPadding)
                    )
                }

                JournalViewScope.FUTURE -> {
                    FutureLogContent(
                        buckets = state.futureBuckets,
                        lineageByPlacementId = state.lineageByPlacementId,
                        highlightedPlacementId = state.highlightedPlacementId,
                        installedAppKeys = state.installedAppKeys,
                        loadAppIcon = loadAppIcon,
                        cachedIconProvider = cachedIconProvider,
                        contentPadding = sharedContentPadding,
                        onOpenMonthInMonthly = onSelectMonth,
                        onAddEntryToMonth = onOpenComposerForFutureMonth,
                        onPullBucketToMonthly = onPullBucketFutureToMonthly,
                        onPullEntryToMonthly = onPullFutureEntryToMonthly,
                        onExtendHorizon = onExtendFutureHorizon,
                        onToggleComplete = onToggleComplete,
                        onToggleChecklistLine = onToggleChecklistLine,
                        onEditEntry = onEditEntry,
                        onLaunchApp = onLaunchLinkedApp,
                        onLinkApps = onRequestLinkApps,
                        onTogglePriority = onTogglePriority,
                        onToggleInspiration = onToggleInspiration,
                        onMigrate = onRequestMigrate,
                        onSchedule = onRequestSchedule,
                        onCancel = onCancelEntry,
                        onDelete = onDeleteEntry,
                        onRemoveHistoricalPlacement = onRemoveHistoricalPlacement,
                        onQuickMoveToToday = onQuickMoveToToday,
                        onNavigateToPlacement = onNavigateToPlacement,
                        onViewHistory = onViewHistory,
                        modifier = Modifier.consumeWindowInsets(innerPadding)
                    )
                }
            }
            }
        }

        PersistentAppDrawerSheet(
            dockSlots = state.dockSlots,
            installedApps = state.installedApps,
            isExpanded = state.showAppDrawer,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onExpandedChange = onAppDrawerExpandedChange,
            onLaunchApp = onLaunchApp,
            onNewTaskForApp = onNewTaskForApp,
            onTogglePinApp = onTogglePinApp,
            onOpenAppInfo = onOpenAppInfo,
            onReplaceDockSlot = onReplaceDockSlot,
            drawerAppOrder = state.settings.drawerAppOrder,
            drawerLayouts = state.settings.drawerLayouts,
            onDropAppOnDock = onDropAppOnDock,
            onSaveDrawerLayout = onSaveDrawerLayout,
            onConfigureDockApps = onOpenDockMultiPicker,
            drawerState = drawerState
        )

        StatusBarProtection(modifier = Modifier.align(Alignment.TopCenter))
    }

    when (val composer = state.composerState) {
        ComposerState.Closed -> Unit
        is ComposerState.Creating -> {
            RapidLogSheet(
                existingEntry = null,
                initialScope = composer.scope,
                initialDate = composer.logDate,
                initialYearMonth = composer.yearMonth,
                initialHasSpecificDay = composer.hasSpecificDay,
                preLinkedApp = composer.preLinkedApp,
                installedApps = state.installedApps,
                installedAppKeys = state.installedAppKeys,
                loadAppIcon = loadAppIcon,
                cachedIconProvider = cachedIconProvider,
                onSave = { scope, date, ym, hasDay, type, content, details, time, priority, inspiration, apps ->
                    onSaveEntry(null, scope, date, ym, hasDay, type, content, details, time, priority, inspiration, apps)
                },
                onDismiss = onCloseComposer
            )
        }
        is ComposerState.Editing -> {
            RapidLogSheet(
                existingEntry = composer.entry,
                initialScope = composer.entry.logScope,
                initialDate = composer.entry.logDate,
                initialYearMonth = composer.entry.yearMonth,
                initialHasSpecificDay = composer.entry.hasSpecificDay,
                preLinkedApp = null,
                installedApps = state.installedApps,
                installedAppKeys = state.installedAppKeys,
                loadAppIcon = loadAppIcon,
                cachedIconProvider = cachedIconProvider,
                onSave = { _, _, _, _, _, _, _, _, _, _, _ -> },
                onAutosave = { scope, date, ym, hasDay, type, content, details, time, priority, inspiration, apps ->
                    onAutosaveEntry(composer.entry, scope, date, ym, hasDay, type, content, details, time, priority, inspiration, apps)
                },
                onRevert = onRevertEntry,
                onDismiss = onCloseComposer
            )
        }
    }

    state.dockSlotPickerIndex?.let { slotIndex ->
        SingleAppPickerSheet(
            installedApps = state.installedApps,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onSelect = { app -> onSelectAppForDockSlot(slotIndex, app) },
            onDismiss = onDismissDockSlotPicker,
            title = "Choose dock app ${slotIndex + 1}"
        )
    }

    if (state.showDockMultiPicker) {
        val initialDockLinked = remember(state.dockSlots) {
            state.dockSlots.filterNotNull().mapIndexed { index, app ->
                app.toLinkedApp(sortOrder = index)
            }
        }
        AppPickerSheet(
            installedApps = state.installedApps,
            initiallySelected = initialDockLinked,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onConfirm = onSaveDockApps,
            onDismiss = onDismissDockMultiPicker,
            title = "Choose 4 dock apps",
            maxSelection = LauncherPreferences.MAX_PINNED_APPS
        )
    }

    if (state.showSearch) {
        SearchSheet(
            query = state.searchQuery,
            results = state.searchResults,
            lineageByPlacementId = state.lineageByPlacementId,
            installedAppKeys = state.installedAppKeys,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onQueryChange = onSearchQueryChange,
            onSelectEntry = onSelectSearchEntry,
            onToggleComplete = onToggleComplete,
            onToggleChecklistLine = onToggleChecklistLine,
            onLaunchApp = onLaunchLinkedApp,
            onLinkApps = onRequestLinkApps,
            onTogglePriority = onTogglePriority,
            onToggleInspiration = onToggleInspiration,
            onMigrate = onRequestMigrate,
            onSchedule = onRequestSchedule,
            onCancel = onCancelEntry,
            onDelete = onDeleteEntry,
            onSwipeMigrateToNextDay = onSwipeMigrateToNextDay,
            onNavigateToPlacement = onNavigateToPlacement,
            onViewHistory = onViewHistory,
            onDismiss = onDismissSearch
        )
    }

    if (state.showSettings) {
        SettingsSheet(
            settings = state.settings,
            isDefaultLauncher = state.isDefaultLauncher,
            onRequestDefaultLauncher = onRequestDefaultLauncher,
            onScrimAlphaChange = onScrimAlphaChange,
            onHideCompletedChange = onHideCompletedChange,
            onEInkModeChange = onEInkModeChange,
            onExportMarkdown = onExportMarkdown,
            onExportJson = onExportJson,
            onImportJson = onImportJson,
            onDismiss = onDismissSettings
        )
    }

    if (state.showDatePicker) {
        JournalDatePickerDialog(
            initialDate = state.selectedDate,
            onConfirm = onSelectDate,
            onDismiss = onDismissDatePicker
        )
    }

    if (state.showMonthPicker) {
        MonthYearPickerDialog(
            initialMonth = state.selectedMonth,
            onConfirm = onSelectMonth,
            onDismiss = onDismissMonthPicker
        )
    }

    state.moveSheetRequest?.let { request ->
        MoveEntrySheet(
            entry = request.entry,
            today = state.today,
            initialMode = request.initialMode,
            onConfirm = { dest, mode -> onConfirmMove(request.entry, dest, mode) },
            onDismiss = onDismissMove
        )
    }

    state.historyPlacementId?.let { placementId ->
        val lineage = state.lineageByPlacementId[placementId]
        if (lineage != null) {
            val resolvedType = state.entries.firstOrNull { it.placementId == placementId }?.type
                ?: state.monthlyTasks.firstOrNull { it.placementId == placementId }?.type
                ?: state.futureBuckets.asSequence().flatMap { it.entries.asSequence() }
                    .firstOrNull { it.placementId == placementId }?.type
                ?: state.searchResults.firstOrNull { it.placementId == placementId }?.type
                ?: BulletType.TASK
            LineageHistorySheet(
                currentPlacementId = placementId,
                lineageInfo = lineage,
                entryType = resolvedType,
                onJumpToPlacement = onNavigateToPlacement,
                onDismiss = onDismissHistory
            )
        }
    }

    state.linkAppTargetEntry?.let { entry ->
        AppPickerSheet(
            installedApps = state.installedApps,
            initiallySelected = entry.linkedApps,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onConfirm = { picked -> onConfirmLinkApps(entry, picked) },
            onDismiss = onDismissLinkApps,
            title = "Link apps to entry"
        )
    }

    if (state.showCarryOverSheet) {
        ReviewTasksSheet(
            title = "Earlier open tasks",
            tasks = state.carryOverTasks,
            primaryActionLabel = "> Today",
            moveAllLabel = "Move all",
            onPrimaryAction = onMigrateCarryOverToToday,
            onCompleteOne = onToggleComplete,
            onCancelOne = onCancelEntry,
            onMoveAll = onMigrateAllCarryOverToToday,
            onDismiss = onDismissCarryOverSheet
        )
    }

    if (state.showIncomingFutureSheet) {
        val monthShort = state.selectedMonth.format(DateTimeFormatter.ofPattern("MMM", locale))
        ReviewTasksSheet(
            title = "Future Log → $monthShort",
            tasks = state.incomingFutureTasksForMonth,
            primaryActionLabel = "> Pull in",
            moveAllLabel = "Pull all",
            onPrimaryAction = onPullIncomingFutureOne,
            onCompleteOne = onToggleComplete,
            onCancelOne = onCancelEntry,
            onMoveAll = onPullAllIncomingFuture,
            onDismiss = onDismissIncomingFutureSheet
        )
    }

    if (state.showMonthlyCarryOverSheet) {
        ReviewTasksSheet(
            title = "Earlier monthly tasks",
            tasks = state.carryOverMonthlyTasks,
            primaryActionLabel = "> This month",
            moveAllLabel = "Move all",
            onPrimaryAction = onMigrateMonthlyCarryOverOne,
            onCompleteOne = onToggleComplete,
            onCancelOne = onCancelEntry,
            onMoveAll = onMigrateAllMonthlyCarryOver,
            onDismiss = onDismissMonthlyCarryOverSheet
        )
    }
}

@Composable
private fun ScopeSwitcherRow(
    activeScope: JournalViewScope,
    showMonthlyBadge: Boolean,
    onSelectScope: (JournalViewScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEInk = LocalEInkMode.current
    val scopes = listOf(JournalViewScope.DAILY, JournalViewScope.MONTHLY, JournalViewScope.FUTURE)
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        scopes.forEachIndexed { index, scope ->
            SegmentedButton(
                selected = activeScope == scope,
                onClick = { onSelectScope(scope) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = scopes.size
                ),
                border = SegmentedButtonDefaults.borderStroke(
                    color = MaterialTheme.colorScheme.outline,
                    width = if (isEInk) 2.dp else 1.dp
                ),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = if (isEInk) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f)
                    },
                    activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    inactiveContainerColor = if (isEInk) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                    },
                    inactiveContentColor = MaterialTheme.colorScheme.onSurface
                ),
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(scope.label, maxLines = 1)
                        if (scope == JournalViewScope.MONTHLY && showMonthlyBadge) {
                            Badge(
                                modifier = Modifier.size(8.dp),
                                containerColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun CarryOverBanner(
    text: String,
    onClick: () -> Unit
) {
    val isEInk = LocalEInkMode.current
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = WallpaperSurfaceDefaults.cardBorder(emphasized = true),
        elevation = WallpaperSurfaceDefaults.cardElevation(),
        colors = CardDefaults.cardColors(
            containerColor = if (isEInk) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f)
            },
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Review",
                    style = MaterialTheme.typography.labelLarge
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DailyLogEmptyCard(
    isToday: Boolean,
    hasHiddenEntries: Boolean,
    hiddenByCompletedSettingOnly: Boolean,
    onClearFilter: () -> Unit,
    onShowCompleted: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = WallpaperSurfaceDefaults.cardBorder(),
        elevation = WallpaperSurfaceDefaults.cardElevation(),
        colors = CardDefaults.cardColors(
            containerColor = WallpaperSurfaceDefaults.entryCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        if (hasHiddenEntries) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (hiddenByCompletedSettingOnly) {
                        "All entries completed"
                    } else {
                        "No entries match this filter"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (hiddenByCompletedSettingOnly) {
                        "Completed tasks are currently hidden in Settings."
                    } else {
                        "Switch back to All or unhide completed tasks in Settings."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = if (hiddenByCompletedSettingOnly) onShowCompleted else onClearFilter
                ) {
                    Text(if (hiddenByCompletedSettingOnly) "Show completed" else "Show all")
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isToday) "Nothing for today" else "Nothing for this day",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalDatePickerDialog(
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onConfirm(date)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewTasksSheet(
    title: String,
    tasks: List<BulletEntry>,
    primaryActionLabel: String,
    moveAllLabel: String,
    onPrimaryAction: (BulletEntry) -> Unit,
    onCompleteOne: (BulletEntry) -> Unit,
    onCancelOne: (BulletEntry) -> Unit,
    onMoveAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = remember { Locale.getDefault() }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }
    val monthFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }

    LaunchedEffect(tasks.isEmpty()) {
        if (tasks.isEmpty()) {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onMoveAll,
                    enabled = tasks.isNotEmpty()
                ) {
                    Text(moveAllLabel)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = tasks,
                    key = { it.placementId }
                ) { task ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = WallpaperSurfaceDefaults.cardBorder(),
                        elevation = WallpaperSurfaceDefaults.cardElevation(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = task.content,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = if (task.hasSpecificDay) {
                                    "From ${task.logDate.format(dayFmt)}"
                                } else {
                                    "From ${task.yearMonth.format(monthFmt)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { onPrimaryAction(task) }) {
                                    Text(primaryActionLabel)
                                }
                                TextButton(onClick = { onCompleteOne(task) }) {
                                    Text("× Done")
                                }
                                TextButton(onClick = { onCancelOne(task) }) {
                                    Text(
                                        text = "Cancel task",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun samplePreviewState(
    scope: JournalViewScope = JournalViewScope.DAILY,
    monthlySubTab: MonthlySubTab = MonthlySubTab.CALENDAR
): HomeUiState {
    val today = LocalDate.of(2026, 12, 22)
    val thisMonth = YearMonth.from(today)
    val nextMonth = thisMonth.plusMonths(1)
    val now = 1_798_000_000_000L
    val slack = LinkedApp(1, "com.slack", "Main", 0, "Slack", 0)
    val github = LinkedApp(2, "com.github.android", "Main", 0, "GitHub", 1)
    val meet = LinkedApp(3, "com.google.android.apps.tachyon", "Main", 0, "Meet", 0)

    val futureEntry = BulletEntry(
        id = "shared-1",
        placementId = "p-f1",
        isActivePlacement = false,
        logDate = nextMonth.atDay(1),
        yearMonth = nextMonth,
        logScope = LogScope.FUTURE,
        hasSpecificDay = false,
        type = BulletType.TASK,
        status = TaskStatus.MIGRATED,
        canonicalStatus = TaskStatus.OPEN,
        content = "Renew domain certificates",
        linkedApps = listOf(github),
        createdAtEpochMs = now,
        updatedAtEpochMs = now
    )
    val monthlyTask = BulletEntry(
        id = "shared-1",
        placementId = "p-m1",
        isActivePlacement = false,
        logDate = thisMonth.atDay(1),
        yearMonth = thisMonth,
        logScope = LogScope.MONTHLY,
        hasSpecificDay = false,
        type = BulletType.TASK,
        status = TaskStatus.MIGRATED,
        canonicalStatus = TaskStatus.OPEN,
        content = "Close Q4 roadmap reviews",
        isPriority = true,
        linkedApps = listOf(slack),
        createdAtEpochMs = now,
        updatedAtEpochMs = now
    )
    val dailyTask = BulletEntry(
        id = "shared-1",
        placementId = "p-d1",
        isActivePlacement = true,
        logDate = today,
        yearMonth = thisMonth,
        logScope = LogScope.DAILY,
        type = BulletType.TASK,
        status = TaskStatus.OPEN,
        canonicalStatus = TaskStatus.OPEN,
        content = "Review launcher PR and reply to comments",
        details = "Check **R8** release shrink rules:\n- [x] Verify `MIGRATION_2_3`\n- [ ] Reply to reviewer\n- [ ] Merge after CI",
        isPriority = true,
        linkedApps = listOf(github, slack),
        createdAtEpochMs = now,
        updatedAtEpochMs = now
    )
    val records = listOf(
        PlacementLineageRecord("p-f1", "shared-1", LogScope.FUTURE, nextMonth.atDay(1), nextMonth, false, TaskStatus.MIGRATED, TaskStatus.OPEN, 0, false),
        PlacementLineageRecord("p-m1", "shared-1", LogScope.MONTHLY, thisMonth.atDay(1), thisMonth, false, TaskStatus.MIGRATED, TaskStatus.OPEN, 1, false),
        PlacementLineageRecord("p-d1", "shared-1", LogScope.DAILY, today, thisMonth, true, TaskStatus.OPEN, TaskStatus.OPEN, 2, true)
    )
    val lineage = LineageResolver.resolveAll(records, Locale.US)

    val calendarDays = (20..25).map { d ->
        val date = thisMonth.atDay(d)
        MonthlyCalendarDay(
            date = date,
            isToday = date == today,
            monthlyEntries = if (d == 22) listOf(monthlyTask.copy(id = "cal-1", hasSpecificDay = true, logDate = date, content = "Release v2 milestone", type = BulletType.EVENT)) else emptyList(),
            dailyEvents = if (d == 22) listOf(BulletEntry(id = "ev-1", logDate = date, type = BulletType.EVENT, status = TaskStatus.OPEN, content = "Weekly sync", eventTimeMinutes = 630, createdAtEpochMs = now, updatedAtEpochMs = now)) else emptyList(),
            dailyTasksTotal = if (d == 22) 4 else 0,
            dailyTasksCompleted = if (d == 22) 2 else 0,
            hasOpenDailyPriority = d == 22,
            dailyNotesCount = if (d == 22) 1 else 0
        )
    }

    val sampleDockApps = listOf(
        InstalledApp("com.google.android.dialer", "DialtactsActivity", 0, "Phone", isWorkProfile = false),
        InstalledApp("com.google.android.apps.messaging", "MainActivity", 0, "Messages", isWorkProfile = false),
        InstalledApp("com.android.chrome", "Main", 0, "Chrome", isWorkProfile = false),
        InstalledApp("com.google.android.GoogleCamera", "CameraLauncher", 0, "Camera", isWorkProfile = false)
    )

    return HomeUiState(
        today = today,
        activeScope = scope,
        selectedDate = today,
        selectedMonth = thisMonth,
        monthlySubTab = monthlySubTab,
        allEntriesForDateCount = 4,
        installedApps = sampleDockApps,
        installedAppKeys = setOf(slack.appKey, github.appKey, meet.appKey),
        pinnedApps = sampleDockApps,
        dockSlots = sampleDockApps,
        currentMonthIncomingFutureCount = 2,
        incomingFutureTasksForMonth = listOf(futureEntry.copy(status = TaskStatus.OPEN)),
        monthlyCalendarDays = calendarDays,
        monthlyTasks = listOf(monthlyTask),
        futureBuckets = listOf(
            FutureMonthBucket(thisMonth, listOf(futureEntry.copy(id = "f-cur", yearMonth = thisMonth, logDate = thisMonth.atDay(1), status = TaskStatus.OPEN, content = "Audit launcher battery use")), isDueOrPast = true, isCurrentMonth = true),
            FutureMonthBucket(nextMonth, listOf(futureEntry), isDueOrPast = false, isCurrentMonth = false),
            FutureMonthBucket(nextMonth.plusMonths(1), listOf(futureEntry.copy(id = "f-feb", yearMonth = nextMonth.plusMonths(1), logDate = nextMonth.plusMonths(1).atDay(14), hasSpecificDay = true, status = TaskStatus.OPEN, type = BulletType.EVENT, content = "Architecture offsite")), isDueOrPast = false, isCurrentMonth = false)
        ),
        lineageByPlacementId = lineage,
        carryOverTasks = listOf(
            BulletEntry(
                id = "c1",
                logDate = today.minusDays(1),
                type = BulletType.TASK,
                status = TaskStatus.OPEN,
                content = "Follow up on API design doc",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        ),
        entries = listOf(
            dailyTask,
            BulletEntry(
                id = "2",
                logDate = today,
                type = BulletType.EVENT,
                status = TaskStatus.OPEN,
                content = "Weekly planning sync",
                eventTimeMinutes = 10 * 60 + 30,
                linkedApps = listOf(meet),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ),
            BulletEntry(
                id = "3",
                logDate = today,
                type = BulletType.NOTE,
                status = TaskStatus.OPEN,
                content = "Keep Room schema v2-ready for Monthly Log",
                isInspiration = true,
                details = "logScope + nullable collectionId already indexed",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
    )
}

@Composable
private fun PreviewBackdrop(content: @Composable () -> Unit) {
    JournalLauncherTheme(dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF4A6FA5),
                            Color(0xFF8AA8C7),
                            Color(0xFF3E5C76)
                        )
                    )
                )
        ) {
            content()
        }
    }
}

@Composable
private fun PreviewHomeScreen(state: HomeUiState) {
    HomeScreen(
        state = state,
        snackbarHostState = remember { SnackbarHostState() },
        loadAppIcon = { null },
        cachedIconProvider = { null },
        onSelectScope = {},
        onJumpToToday = {},
        onOpenDatePicker = {},
        onSelectDate = {},
        onDismissDatePicker = {},
        onPreviousMonth = {},
        onNextMonth = {},
        onJumpToCurrentMonth = {},
        onOpenMonthPicker = {},
        onSelectMonth = {},
        onDismissMonthPicker = {},
        onSelectMonthlySubTab = {},
        onToggleMonthlyOnlyActiveDays = {},
        onExtendFutureHorizon = {},
        onSelectFilter = {},
        onOpenComposer = {},
        onOpenComposerForDate = {},
        onOpenComposerForMonthlyTask = {},
        onOpenComposerForFutureMonth = {},
        onNewTaskForApp = {},
        onEditEntry = {},
        onCloseComposer = {},
        onSaveEntry = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
        onAutosaveEntry = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
        onRevertEntry = {},
        onToggleComplete = {},
        onToggleChecklistLine = { _, _ -> },
        onTogglePriority = {},
        onToggleInspiration = {},
        onCancelEntry = {},
        onDeleteEntry = {},
        onRemoveHistoricalPlacement = {},
        onRequestMigrate = {},
        onRequestSchedule = {},
        onDismissMove = {},
        onConfirmMove = { _, _, _ -> },
        onSwipeMigrateToNextDay = {},
        onQuickMoveToToday = {},
        onPullFutureEntryToMonthly = {},
        onPullBucketFutureToMonthly = {},
        onOpenIncomingFutureSheet = {},
        onDismissIncomingFutureSheet = {},
        onPullIncomingFutureOne = {},
        onPullAllIncomingFuture = {},
        onOpenMonthlyCarryOverSheet = {},
        onDismissMonthlyCarryOverSheet = {},
        onMigrateMonthlyCarryOverOne = {},
        onMigrateAllMonthlyCarryOver = {},
        onRequestLinkApps = {},
        onDismissLinkApps = {},
        onConfirmLinkApps = { _, _ -> },
        onOpenCarryOverSheet = {},
        onDismissCarryOverSheet = {},
        onMigrateCarryOverToToday = {},
        onMigrateAllCarryOverToToday = {},
        onNavigateToPlacement = {},
        onViewHistory = {},
        onDismissHistory = {},
        onLaunchApp = {},
        onLaunchLinkedApp = {},
        onTogglePinApp = {},
        onOpenAppInfo = {},
        onAppDrawerExpandedChange = {},
        onReplaceDockSlot = {},
        onDropAppOnDock = { _, _ -> },
        onSaveDrawerLayout = { _, _, _ -> },
        onDismissDockSlotPicker = {},
        onSelectAppForDockSlot = { _, _ -> },
        onOpenDockMultiPicker = {},
        onDismissDockMultiPicker = {},
        onSaveDockApps = {},
        onOpenSearch = {},
        onDismissSearch = {},
        onSearchQueryChange = {},
        onSelectSearchEntry = {},
        onOpenSettings = {},
        onDismissSettings = {},
        onRequestDefaultLauncher = {},
        onScrimAlphaChange = {},
        onHideCompletedChange = {},
        onEInkModeChange = {},
        onExportMarkdown = {},
        onExportJson = {},
        onImportJson = {}
    )
}

@Preview(name = "Daily Log (Light)", showSystemUi = true)
@Preview(name = "Daily Log (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showSystemUi = true)
@Composable
private fun HomeScreenPreview() {
    PreviewBackdrop { PreviewHomeScreen(samplePreviewState(JournalViewScope.DAILY)) }
}

@Preview(name = "Monthly Calendar (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showSystemUi = true)
@Composable
private fun MonthlyCalendarPreview() {
    PreviewBackdrop { PreviewHomeScreen(samplePreviewState(JournalViewScope.MONTHLY, MonthlySubTab.CALENDAR)) }
}

@Preview(name = "Future Log (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showSystemUi = true)
@Composable
private fun FutureLogPreview() {
    PreviewBackdrop { PreviewHomeScreen(samplePreviewState(JournalViewScope.FUTURE)) }
}

internal const val DAILY_PAGER_PAGE_COUNT = 100_000
internal const val DAILY_PAGER_ORIGIN_PAGE = 50_000
private val DAILY_PAGER_EPOCH: LocalDate = LocalDate.of(2000, 1, 1)

internal fun dateToDailyPage(date: LocalDate): Int =
    (DAILY_PAGER_ORIGIN_PAGE + ChronoUnit.DAYS.between(DAILY_PAGER_EPOCH, date).toInt())
        .coerceIn(0, DAILY_PAGER_PAGE_COUNT - 1)

internal fun dailyPageToDate(page: Int): LocalDate =
    DAILY_PAGER_EPOCH.plusDays((page - DAILY_PAGER_ORIGIN_PAGE).toLong())

internal fun adjustHorizontalPagerFlingVelocity(
    initialVelocityPx: Float,
    minFlickVelocityPx: Float,
    composeSnapVelocityPx: Float
): Float = when {
    abs(initialVelocityPx) >= composeSnapVelocityPx -> initialVelocityPx
    abs(initialVelocityPx) >= minFlickVelocityPx ->
        if (initialVelocityPx > 0f) composeSnapVelocityPx else -composeSnapVelocityPx
    else -> initialVelocityPx
}
