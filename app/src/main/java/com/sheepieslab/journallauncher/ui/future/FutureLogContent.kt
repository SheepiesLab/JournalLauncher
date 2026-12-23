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

package com.sheepieslab.journallauncher.ui.future

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.ui.components.BulletEntryRow
import com.sheepieslab.journallauncher.ui.home.FutureMonthBucket
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FutureLogContent(
    buckets: List<FutureMonthBucket>,
    lineageByPlacementId: Map<String, EntryLineageInfo>,
    highlightedPlacementId: String?,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    contentPadding: PaddingValues,
    onOpenMonthInMonthly: (YearMonth) -> Unit,
    onAddEntryToMonth: (YearMonth) -> Unit,
    onPullBucketToMonthly: (FutureMonthBucket) -> Unit,
    onPullEntryToMonthly: (BulletEntry) -> Unit,
    onExtendHorizon: () -> Unit,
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
    val monthTitleFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val dayBadgeFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }
    val listState = rememberLazyListState()
    val isEInk = LocalEInkMode.current

    LaunchedEffect(highlightedPlacementId, buckets, isEInk) {
        if (highlightedPlacementId != null) {
            val idx = buckets.indexOfFirst { bucket ->
                bucket.entries.any { it.placementId == highlightedPlacementId }
            }
            if (idx >= 0) {
                if (isEInk) {
                    listState.scrollToItem(idx)
                } else {
                    listState.animateScrollToItem(idx)
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = buckets,
            key = { it.yearMonth.toString() }
        ) { bucket ->
            FutureMonthCard(
                bucket = bucket,
                monthTitle = bucket.yearMonth.format(monthTitleFormatter),
                dayBadgeFormatter = dayBadgeFormatter,
                lineageByPlacementId = lineageByPlacementId,
                highlightedPlacementId = highlightedPlacementId,
                installedAppKeys = installedAppKeys,
                loadAppIcon = loadAppIcon,
                cachedIconProvider = cachedIconProvider,
                onOpenMonth = { onOpenMonthInMonthly(bucket.yearMonth) },
                onAddToMonth = { onAddEntryToMonth(bucket.yearMonth) },
                onPullBucket = { onPullBucketToMonthly(bucket) },
                onPullEntry = onPullEntryToMonthly,
                onToggleComplete = onToggleComplete,
                onToggleChecklistLine = onToggleChecklistLine,
                onEditEntry = onEditEntry,
                onLaunchApp = onLaunchApp,
                onLinkApps = onLinkApps,
                onTogglePriority = onTogglePriority,
                onToggleInspiration = onToggleInspiration,
                onMigrate = onMigrate,
                onSchedule = onSchedule,
                onCancel = onCancel,
                onDelete = onDelete,
                onRemoveHistoricalPlacement = onRemoveHistoricalPlacement,
                onQuickMoveToToday = onQuickMoveToToday,
                onNavigateToPlacement = onNavigateToPlacement,
                onViewHistory = onViewHistory
            )
        }

        item(key = "extend_horizon") {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                FilledTonalButton(onClick = onExtendHorizon) {
                    Text("Show 6 more months")
                }
            }
        }
    }
}

@Composable
private fun FutureMonthCard(
    bucket: FutureMonthBucket,
    monthTitle: String,
    dayBadgeFormatter: DateTimeFormatter,
    lineageByPlacementId: Map<String, EntryLineageInfo>,
    highlightedPlacementId: String?,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onOpenMonth: () -> Unit,
    onAddToMonth: () -> Unit,
    onPullBucket: () -> Unit,
    onPullEntry: (BulletEntry) -> Unit,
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
    onViewHistory: (String) -> Unit
) {
    val openCount = bucket.openCount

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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenMonth)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (bucket.isDueOrPast && openCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = WallpaperSurfaceDefaults.chipBorder(),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) {
                            Text(
                                text = "Ready for Monthly",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (openCount > 0) {
                        Text(
                            text = "$openCount open",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (bucket.isDueOrPast && openCount > 0) {
                        TextButton(
                            onClick = onPullBucket,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Pull")
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onAddToMonth,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add entry to $monthTitle"
                        )
                    }
                }
            }

            if (bucket.entries.isEmpty()) {
                Text(
                    text = "Nothing scheduled yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bucket.entries.forEach { entry ->
                        val dateBadge = if (entry.hasSpecificDay) {
                            entry.logDate.format(dayBadgeFormatter)
                        } else {
                            null
                        }
                        BulletEntryRow(
                            entry = entry,
                            installedAppKeys = installedAppKeys,
                            loadAppIcon = loadAppIcon,
                            cachedIconProvider = cachedIconProvider,
                            dateBadgeOverride = dateBadge,
                            lineageInfo = lineageByPlacementId[entry.placementId],
                            isHighlighted = entry.placementId == highlightedPlacementId,
                            migrateMenuLabel = "Move to Monthly (>)",
                            swipeEndLabel = "Monthly",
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
                            onSwipeMigrate = { onPullEntry(entry) },
                            onQuickMoveToToday = { onQuickMoveToToday(entry) },
                            onNavigateToPlacement = onNavigateToPlacement,
                            onViewHistory = { onViewHistory(entry.placementId) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
