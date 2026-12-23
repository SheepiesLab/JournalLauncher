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

package com.sheepieslab.journallauncher.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.ui.components.BulletEntryRow
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    query: String,
    results: List<BulletEntry>,
    lineageByPlacementId: Map<String, EntryLineageInfo>,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onSelectEntry: (BulletEntry) -> Unit,
    onToggleComplete: (BulletEntry) -> Unit,
    onToggleChecklistLine: (BulletEntry, Int) -> Unit,
    onLaunchApp: (LinkedApp) -> Unit,
    onLinkApps: (BulletEntry) -> Unit,
    onTogglePriority: (BulletEntry) -> Unit,
    onToggleInspiration: (BulletEntry) -> Unit,
    onMigrate: (BulletEntry) -> Unit,
    onSchedule: (BulletEntry) -> Unit,
    onCancel: (BulletEntry) -> Unit,
    onDelete: (BulletEntry) -> Unit,
    onSwipeMigrateToNextDay: (BulletEntry) -> Unit,
    onNavigateToPlacement: (String) -> Unit,
    onViewHistory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val locale = remember { Locale.getDefault() }
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }
    val monthFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM", locale) }
    val monthYearFmt = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Search journal",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Search tasks, notes, or linked apps") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
            )

            Spacer(modifier = Modifier.height(10.dp))

            when {
                query.isBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Type a keyword or app name to search all logs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                results.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No entries matching \"${query.trim()}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    Text(
                        text = "${results.size} ${if (results.size == 1) "match" else "matches"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 180.dp, max = 520.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = results,
                            key = { it.placementId }
                        ) { entry ->
                            val scopeBadge = when (entry.logScope) {
                                LogScope.FUTURE -> if (entry.hasSpecificDay) {
                                    "Future · ${entry.logDate.format(dayFmt)}"
                                } else {
                                    "Future · ${entry.yearMonth.format(monthYearFmt)}"
                                }
                                LogScope.MONTHLY -> if (entry.hasSpecificDay) {
                                    "Monthly · ${entry.logDate.format(dayFmt)}"
                                } else {
                                    "Monthly · ${entry.yearMonth.format(monthFmt)}"
                                }
                                LogScope.DAILY -> "Daily · ${entry.logDate.format(dayFmt)}"
                                LogScope.COLLECTION -> "Collection · ${entry.logDate.format(dayFmt)}"
                            }
                            BulletEntryRow(
                                entry = entry,
                                installedAppKeys = installedAppKeys,
                                loadAppIcon = loadAppIcon,
                                cachedIconProvider = cachedIconProvider,
                                dateBadgeOverride = scopeBadge,
                                lineageInfo = lineageByPlacementId[entry.placementId],
                                onToggleComplete = { onToggleComplete(entry) },
                                onToggleChecklistLine = { lineIdx -> onToggleChecklistLine(entry, lineIdx) },
                                onEdit = { onSelectEntry(entry) },
                                onLaunchApp = onLaunchApp,
                                onLinkApps = { onLinkApps(entry) },
                                onTogglePriority = { onTogglePriority(entry) },
                                onToggleInspiration = { onToggleInspiration(entry) },
                                onMigrate = { onMigrate(entry) },
                                onSchedule = { onSchedule(entry) },
                                onCancel = { onCancel(entry) },
                                onDelete = { onDelete(entry) },
                                onSwipeMigrate = { onSwipeMigrateToNextDay(entry) },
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
