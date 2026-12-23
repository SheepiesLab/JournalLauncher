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

package com.sheepieslab.journallauncher.ui.monthly

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.MonthlySubTab
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.components.AppIconImage
import com.sheepieslab.journallauncher.ui.components.BulletEntryRow
import com.sheepieslab.journallauncher.ui.components.BulletGlyph
import com.sheepieslab.journallauncher.ui.components.formatMinutesOfDay
import com.sheepieslab.journallauncher.ui.home.MonthlyCalendarDay
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthlyLogContent(
    selectedMonth: YearMonth,
    isCurrentMonth: Boolean,
    monthlySubTab: MonthlySubTab,
    onlyActiveDays: Boolean,
    calendarDays: List<MonthlyCalendarDay>,
    monthlyTasks: List<BulletEntry>,
    incomingFutureCount: Int,
    carryOverMonthlyCount: Int,
    lineageByPlacementId: Map<String, EntryLineageInfo>,
    highlightedPlacementId: String?,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    contentPadding: PaddingValues,
    onJumpToCurrentMonth: () -> Unit,
    onSelectSubTab: (MonthlySubTab) -> Unit,
    onToggleOnlyActiveDays: () -> Unit,
    onOpenIncomingFuture: () -> Unit,
    onOpenCarryOverMonthly: () -> Unit,
    onOpenDailyDate: (LocalDate) -> Unit,
    onAddMilestoneForDate: (LocalDate) -> Unit,
    onAddMonthlyTask: () -> Unit,
    onToggleComplete: (BulletEntry) -> Unit,
    onToggleChecklistLine: (BulletEntry, Int) -> Unit,
    onEditEntry: (BulletEntry) -> Unit,
    onLaunchApp: (LinkedApp) -> Unit,
    onLinkApps: (BulletEntry) -> Unit,
    onTogglePriority: (BulletEntry) -> Unit,
    onToggleInspiration: (BulletEntry) -> Unit,
    onMigrate: (BulletEntry) -> Unit,
    onSchedule: (BulletEntry) -> Unit,
    onCancel: (BulletEntry) -> Unit,
    onDelete: (BulletEntry) -> Unit,
    onRemoveHistoricalPlacement: (BulletEntry) -> Unit,
    onQuickMoveToToday: (BulletEntry) -> Unit,
    onNavigateToPlacement: (String) -> Unit,
    onViewHistory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = remember { Locale.getDefault() }
    val monthName = remember(selectedMonth, locale) {
        selectedMonth.month.getDisplayName(TextStyle.FULL, locale)
    }

    val isEInk = LocalEInkMode.current
    val calendarListState = rememberLazyListState()
    val visibleDays = remember(calendarDays, onlyActiveDays) {
        if (onlyActiveDays) calendarDays.filter { it.hasAnyActivity || it.isToday } else calendarDays
    }

    LaunchedEffect(selectedMonth, monthlySubTab, onlyActiveDays, highlightedPlacementId, isEInk) {
        if (monthlySubTab == MonthlySubTab.CALENDAR) {
            if (highlightedPlacementId != null) {
                val idx = visibleDays.indexOfFirst { day ->
                    day.monthlyEntries.any { it.placementId == highlightedPlacementId }
                }
                if (idx >= 0) {
                    if (isEInk) {
                        calendarListState.scrollToItem(idx)
                    } else {
                        calendarListState.animateScrollToItem(idx)
                    }
                }
            } else if (isCurrentMonth && !onlyActiveDays) {
                val todayIdx = visibleDays.indexOfFirst { it.isToday }
                if (todayIdx > 0) {
                    calendarListState.scrollToItem((todayIdx - 1).coerceAtLeast(0))
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isCurrentMonth) {
                AssistChip(
                    onClick = onJumpToCurrentMonth,
                    label = { Text("Back to This Month") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isEInk) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                        },
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = WallpaperSurfaceDefaults.chipBorder(selected = true)
                )
            }

            if (incomingFutureCount > 0) {
                Card(
                    onClick = onOpenIncomingFuture,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = WallpaperSurfaceDefaults.cardBorder(emphasized = true),
                    elevation = WallpaperSurfaceDefaults.cardElevation(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEInk) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f)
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
                            text = "$incomingFutureCount Future Log item${if (incomingFutureCount == 1) "" else "s"} for $monthName",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Review", style = MaterialTheme.typography.labelLarge)
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (isCurrentMonth && carryOverMonthlyCount > 0 && monthlySubTab == MonthlySubTab.TASKS) {
                Card(
                    onClick = onOpenCarryOverMonthly,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = WallpaperSurfaceDefaults.cardBorder(emphasized = true),
                    elevation = WallpaperSurfaceDefaults.cardElevation(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEInk) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
                        },
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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
                            text = "$carryOverMonthlyCount open task${if (carryOverMonthlyCount == 1) "" else "s"} from earlier months",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Review", style = MaterialTheme.typography.labelLarge)
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                border = WallpaperSurfaceDefaults.cardBorder(),
                color = WallpaperSurfaceDefaults.entryCardColor(),
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                PrimaryTabRow(
                    selectedTabIndex = monthlySubTab.ordinal,
                    containerColor = WallpaperSurfaceDefaults.entryCardColor(),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = monthlySubTab == MonthlySubTab.CALENDAR,
                        onClick = { onSelectSubTab(MonthlySubTab.CALENDAR) },
                        text = { Text("Calendar") }
                    )
                    Tab(
                        selected = monthlySubTab == MonthlySubTab.TASKS,
                        onClick = { onSelectSubTab(MonthlySubTab.TASKS) },
                        text = { Text("Tasks (${monthlyTasks.count { it.status == TaskStatus.OPEN }})") }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (monthlySubTab) {
            MonthlySubTab.CALENDAR -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !onlyActiveDays,
                        onClick = { if (onlyActiveDays) onToggleOnlyActiveDays() },
                        label = { Text("All days") },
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
                        border = WallpaperSurfaceDefaults.chipBorder(selected = !onlyActiveDays)
                    )
                    FilterChip(
                        selected = onlyActiveDays,
                        onClick = { if (!onlyActiveDays) onToggleOnlyActiveDays() },
                        label = { Text("Active days") },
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
                        border = WallpaperSurfaceDefaults.chipBorder(selected = onlyActiveDays)
                    )
                }

                LazyColumn(
                    state = calendarListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = contentPadding.calculateBottomPadding()
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = visibleDays,
                        key = { it.date.toString() }
                    ) { day ->
                        MonthlyCalendarDayCard(
                            day = day,
                            locale = locale,
                            lineageByPlacementId = lineageByPlacementId,
                            highlightedPlacementId = highlightedPlacementId,
                            installedAppKeys = installedAppKeys,
                            loadAppIcon = loadAppIcon,
                            cachedIconProvider = cachedIconProvider,
                            onOpenDay = { onOpenDailyDate(day.date) },
                            onAddMilestone = { onAddMilestoneForDate(day.date) },
                            onEditEntry = onEditEntry,
                            onLaunchApp = onLaunchApp,
                            onNavigateToPlacement = onNavigateToPlacement
                        )
                    }
                }
            }

            MonthlySubTab.TASKS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = contentPadding.calculateBottomPadding()
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (monthlyTasks.isEmpty()) {
                        item(key = "monthly_tasks_empty") {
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
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "No monthly tasks for $monthName",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Capture unscheduled goals for this month, then pull them into Daily Log when ready.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = onAddMonthlyTask) {
                                        Text("Add monthly task")
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            items = monthlyTasks,
                            key = { it.placementId }
                        ) { entry ->
                            BulletEntryRow(
                                entry = entry,
                                installedAppKeys = installedAppKeys,
                                loadAppIcon = loadAppIcon,
                                cachedIconProvider = cachedIconProvider,
                                modifier = if (isEInk) Modifier else Modifier.animateItem(),
                                lineageInfo = lineageByPlacementId[entry.placementId],
                                isHighlighted = entry.placementId == highlightedPlacementId,
                                migrateMenuLabel = "Migrate to date (>)",
                                onToggleComplete = { onToggleComplete(entry) },
                                onToggleChecklistLine = { lineIdx -> onToggleChecklistLine(entry, lineIdx) },
                                onEdit = { onEditEntry(entry) },
                                onLaunchApp = onLaunchApp,
                                onLinkApps = { onLinkApps(entry) },
                                onTogglePriority = { onTogglePriority(entry) },
                                onToggleInspiration = { onToggleInspiration(entry) },
                                onMigrate = { onMigrate(entry) },
                                onSchedule = { onSchedule(entry) },
                                onCancel = { onCancel(entry) },
                                onDelete = { onDelete(entry) },
                                onRemoveFromThisLog = if (!entry.isActivePlacement) {
                                    { onRemoveHistoricalPlacement(entry) }
                                } else {
                                    null
                                },
                                onSwipeMigrate = { onQuickMoveToToday(entry) },
                                onQuickMoveToToday = { onQuickMoveToToday(entry) },
                                swipeEndLabel = "Today",
                                onNavigateToPlacement = onNavigateToPlacement,
                                onViewHistory = { onViewHistory(entry.placementId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyCalendarDayCard(
    day: MonthlyCalendarDay,
    locale: Locale,
    lineageByPlacementId: Map<String, EntryLineageInfo>,
    highlightedPlacementId: String?,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onOpenDay: () -> Unit,
    onAddMilestone: () -> Unit,
    onEditEntry: (BulletEntry) -> Unit,
    onLaunchApp: (LinkedApp) -> Unit,
    onNavigateToPlacement: (String) -> Unit
) {
    val isMilestoneHighlighted = day.monthlyEntries.any { it.placementId == highlightedPlacementId }
    val dayOfWeekShort = remember(day.date, locale) {
        day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    }

    Card(
        onClick = onOpenDay,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = WallpaperSurfaceDefaults.cardBorder(
            highlighted = isMilestoneHighlighted,
            emphasized = day.isToday
        ),
        elevation = WallpaperSurfaceDefaults.cardElevation(),
        colors = CardDefaults.cardColors(
            containerColor = WallpaperSurfaceDefaults.entryCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.width(44.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = day.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = dayOfWeekShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                day.monthlyEntries.forEach { entry ->
                    val lineage = lineageByPlacementId[entry.placementId]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onEditEntry(entry) }
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BulletGlyph(type = entry.type, status = entry.status, size = 14.dp)
                            val timePrefix = entry.eventTimeMinutes?.let { "${formatMinutesOfDay(it)} " }.orEmpty()
                            Text(
                                text = "$timePrefix${entry.content}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (entry.status == TaskStatus.COMPLETED || entry.status == TaskStatus.CANCELLED) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    }
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (lineage?.originLabel != null || lineage?.forwardLabel != null || entry.linkedApps.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(start = 20.dp)
                            ) {
                                lineage?.originLabel?.let { label ->
                                    Text(
                                        text = "← $label",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable(enabled = lineage.isOriginNavigable) {
                                            lineage.originPlacementId?.let(onNavigateToPlacement)
                                        }
                                    )
                                }
                                lineage?.forwardLabel?.let { label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (lineage.forwardTerminalStatus == TaskStatus.COMPLETED) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        },
                                        modifier = Modifier.clickable(enabled = lineage.isForwardNavigable) {
                                            lineage.forwardTargetPlacementId?.let(onNavigateToPlacement)
                                        }
                                    )
                                }
                                entry.linkedApps.forEach { app ->
                                    AssistChip(
                                        onClick = { onLaunchApp(app) },
                                        label = {
                                            Text(
                                                app.cachedLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        leadingIcon = {
                                            AppIconImage(
                                                appKey = app.appKey,
                                                contentDescription = null,
                                                loadIcon = loadAppIcon,
                                                cachedIconProvider = cachedIconProvider,
                                                isInstalled = app.appKey in installedAppKeys,
                                                size = 14.dp
                                            )
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        border = null
                                    )
                                }
                            }
                        }
                    }
                }

                day.dailyEvents.forEach { event ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BulletGlyph(type = BulletType.EVENT, status = event.status, size = 14.dp)
                        val timePrefix = event.eventTimeMinutes?.let { "${formatMinutesOfDay(it)} " }.orEmpty()
                        Text(
                            text = "$timePrefix${event.content}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (day.dailyTasksTotal > 0 || day.dailyNotesCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (day.dailyTasksTotal > 0) {
                            val priorityMark = if (day.hasOpenDailyPriority) " *" else ""
                            Text(
                                text = "${day.dailyTasksCompleted}/${day.dailyTasksTotal} •$priorityMark",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day.hasOpenDailyPriority) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (day.dailyNotesCount > 0) {
                            Text(
                                text = "${day.dailyNotesCount} note${if (day.dailyNotesCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onAddMilestone,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add milestone for ${day.date}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onConfirm: (YearMonth) -> Unit,
    onDismiss: () -> Unit
) {
    var displayYear by remember(initialMonth) { mutableIntStateOf(initialMonth.year) }
    val locale = remember { Locale.getDefault() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { displayYear -= 1 }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous year")
                }
                Text(displayYear.toString())
                IconButton(onClick = { displayYear += 1 }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next year")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Month.entries.chunked(3).forEach { rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEach { month ->
                            val ym = YearMonth.of(displayYear, month)
                            val label = month.getDisplayName(TextStyle.SHORT, locale)
                            val selected = ym == initialMonth
                            if (selected) {
                                Button(
                                    onClick = { onConfirm(ym) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Text(label)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onConfirm(ym) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
