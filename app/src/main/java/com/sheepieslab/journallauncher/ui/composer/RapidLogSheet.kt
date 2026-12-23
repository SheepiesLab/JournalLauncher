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

package com.sheepieslab.journallauncher.ui.composer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.RapidLogParser
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.components.AppIconImage
import com.sheepieslab.journallauncher.ui.components.formatMinutesOfDay
import com.sheepieslab.journallauncher.ui.markdown.MarkdownDetailsEditor
import com.sheepieslab.journallauncher.ui.monthly.MonthYearPickerDialog
import com.sheepieslab.journallauncher.ui.picker.AppPickerSheet
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RapidLogSheet(
    existingEntry: BulletEntry?,
    initialScope: LogScope,
    initialDate: LocalDate,
    initialYearMonth: YearMonth,
    initialHasSpecificDay: Boolean,
    preLinkedApp: LinkedApp?,
    installedApps: List<InstalledApp>,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onSave: (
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
    onDismiss: () -> Unit,
    onAutosave: (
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onRevert: (BulletEntry) -> Unit = {},
    onToggleComplete: () -> Unit = {},
    onMigrate: (BulletEntry) -> Unit = {},
    onSchedule: (BulletEntry) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val locale = remember { Locale.getDefault() }
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM yyyy", locale) }
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM d, yyyy", locale) }

    val isEditing = existingEntry != null
    val initialEntrySnapshot = remember(existingEntry?.id, existingEntry?.placementId) { existingEntry }
    val entryKey = initialEntrySnapshot?.id
    val placementKey = initialEntrySnapshot?.placementId

    val targetScope = initialEntrySnapshot?.logScope ?: initialScope
    var targetYearMonth by remember(entryKey, placementKey, initialYearMonth) {
        mutableStateOf(initialEntrySnapshot?.yearMonth ?: initialYearMonth)
    }
    var targetDate by remember(entryKey, placementKey, initialDate) {
        mutableStateOf(initialEntrySnapshot?.logDate ?: initialDate)
    }
    var hasSpecificDay by remember(entryKey, placementKey, initialHasSpecificDay) {
        mutableStateOf(initialEntrySnapshot?.hasSpecificDay ?: initialHasSpecificDay)
    }

    var selectedType by remember(entryKey, placementKey) {
        mutableStateOf(initialEntrySnapshot?.type ?: BulletType.TASK)
    }
    var content by remember(entryKey, placementKey) {
        mutableStateOf(initialEntrySnapshot?.content.orEmpty())
    }
    var detailsValue by remember(entryKey, placementKey) {
        val initial = initialEntrySnapshot?.details.orEmpty()
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    var showDetailsField by remember(entryKey, placementKey) {
        mutableStateOf(!initialEntrySnapshot?.details.isNullOrBlank())
    }
    val detailsFocusRequester = remember { FocusRequester() }
    var focusDetailsTrigger by remember { mutableIntStateOf(0) }
    var isPriority by remember(entryKey, placementKey) {
        mutableStateOf(initialEntrySnapshot?.isPriority ?: false)
    }
    var isInspiration by remember(entryKey, placementKey) {
        mutableStateOf(initialEntrySnapshot?.isInspiration ?: false)
    }
    var eventTimeMinutes by remember(entryKey, placementKey) {
        mutableStateOf(initialEntrySnapshot?.eventTimeMinutes)
    }
    var linkedApps by remember(entryKey, placementKey, preLinkedApp) {
        mutableStateOf(
            when {
                initialEntrySnapshot != null -> initialEntrySnapshot.linkedApps
                preLinkedApp != null -> listOf(preLinkedApp)
                else -> emptyList()
            }
        )
    }
    var showAppPicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showDayPicker by remember { mutableStateOf(false) }

    val initialDraft = remember(entryKey, placementKey) {
        initialEntrySnapshot?.toEditableDraft()
    }
    var lastPersistedDraft by remember(entryKey, placementKey) {
        mutableStateOf(initialDraft)
    }
    val currentDraft = if (isEditing) {
        EditableDraft(
            scope = targetScope,
            logDate = if (hasSpecificDay) targetDate else targetYearMonth.atDay(1),
            yearMonth = targetYearMonth,
            hasSpecificDay = hasSpecificDay,
            type = selectedType,
            content = content.trim(),
            details = detailsValue.text.trimEnd().takeIf { it.isNotBlank() },
            eventTimeMinutes = if (selectedType == BulletType.EVENT) eventTimeMinutes else null,
            isPriority = isPriority,
            isInspiration = isInspiration,
            linkedAppKeys = linkedApps.map { it.appKey }
        )
    } else {
        null
    }
    val hasChangesFromInitial = isEditing && currentDraft != initialDraft

    val latestCurrentDraft by rememberUpdatedState(currentDraft)
    val latestLinkedApps by rememberUpdatedState(linkedApps)
    val latestOnAutosave by rememberUpdatedState(onAutosave)

    fun persistDraft(draft: EditableDraft, apps: List<LinkedApp>) {
        lastPersistedDraft = draft
        latestOnAutosave(
            draft.scope,
            draft.logDate,
            draft.yearMonth,
            draft.hasSpecificDay,
            draft.type,
            draft.content,
            draft.details,
            draft.eventTimeMinutes,
            draft.isPriority,
            draft.isInspiration,
            apps
        )
    }

    fun flushPendingAutosave() {
        if (!isEditing) return
        val draft = latestCurrentDraft ?: return
        if (draft != lastPersistedDraft && draft.content.isNotEmpty()) {
            persistDraft(draft, latestLinkedApps)
        }
    }

    fun buildCurrentEntryForAction(): BulletEntry? {
        val snapshot = initialEntrySnapshot ?: return null
        val draft = currentDraft?.takeIf { it.content.isNotEmpty() }
            ?: lastPersistedDraft
            ?: return snapshot
        val apps = if (draft == currentDraft) linkedApps else snapshot.linkedApps
        return snapshot.copy(
            logScope = draft.scope,
            logDate = draft.logDate,
            yearMonth = draft.yearMonth,
            hasSpecificDay = draft.hasSpecificDay,
            type = draft.type,
            content = draft.content,
            details = draft.details,
            eventTimeMinutes = draft.eventTimeMinutes,
            isPriority = draft.isPriority,
            isInspiration = draft.isInspiration,
            linkedApps = apps
        )
    }

    fun revertToInitial() {
        val snapshot = initialEntrySnapshot ?: return
        val snapshotDraft = initialDraft ?: return
        val needsDbRevert = lastPersistedDraft != snapshotDraft
        targetYearMonth = snapshot.yearMonth
        targetDate = snapshot.logDate
        hasSpecificDay = snapshot.hasSpecificDay
        selectedType = snapshot.type
        content = snapshot.content
        val initialDetails = snapshot.details.orEmpty()
        detailsValue = TextFieldValue(initialDetails, TextRange(initialDetails.length))
        showDetailsField = initialDetails.isNotBlank()
        isPriority = snapshot.isPriority
        isInspiration = snapshot.isInspiration
        eventTimeMinutes = snapshot.eventTimeMinutes
        linkedApps = snapshot.linkedApps
        lastPersistedDraft = snapshotDraft
        if (needsDbRevert) {
            onRevert(snapshot)
        }
    }

    if (!isEditing) {
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
    } else {
        LaunchedEffect(currentDraft) {
            val draft = currentDraft ?: return@LaunchedEffect
            if (draft != lastPersistedDraft && draft.content.isNotEmpty()) {
                delay(AUTOSAVE_DEBOUNCE_MS)
                persistDraft(draft, latestLinkedApps)
            }
        }
        DisposableEffect(entryKey, placementKey) {
            onDispose { flushPendingAutosave() }
        }
    }

    LaunchedEffect(focusDetailsTrigger) {
        if (focusDetailsTrigger > 0) {
            runCatching { detailsFocusRequester.requestFocus() }
        }
    }

    val saveIfValid = {
        val parsed = RapidLogParser.parse(content, defaultType = selectedType)
        val finalContent = parsed.content
        if (finalContent.isNotEmpty()) {
            val effectiveDate = if (hasSpecificDay) targetDate else targetYearMonth.atDay(1)
            onSave(
                targetScope,
                effectiveDate,
                targetYearMonth,
                hasSpecificDay,
                parsed.type,
                finalContent,
                detailsValue.text.trimEnd().takeIf { it.isNotBlank() },
                if (parsed.type == BulletType.EVENT) eventTimeMinutes else null,
                isPriority || parsed.isPriority,
                isInspiration || parsed.isInspiration,
                linkedApps
            )
        }
    }

    val sheetTitle = when {
        isEditing -> "Edit entry"
        targetScope == LogScope.FUTURE -> "Log to Future Log"
        targetScope == LogScope.MONTHLY && hasSpecificDay -> "Monthly Milestone"
        targetScope == LogScope.MONTHLY -> "Monthly Task"
        else -> "Rapid Log"
    }

    ModalBottomSheet(
        onDismissRequest = {
            flushPendingAutosave()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(
                        onClick = {
                            flushPendingAutosave()
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close"
                        )
                    }
                }
            } else {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (isEditing && initialEntrySnapshot?.isActivePlacement == true) {
                val isCompleted = initialEntrySnapshot.status == TaskStatus.COMPLETED
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = {
                            haptics.performHapticFeedback(
                                if (isCompleted) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                            )
                            flushPendingAutosave()
                            onToggleComplete()
                        },
                        label = { Text(if (isCompleted) "Reopen" else "Done") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = WallpaperSurfaceDefaults.chipBorder(selected = true)
                    )
                    AssistChip(
                        onClick = {
                            flushPendingAutosave()
                            buildCurrentEntryForAction()?.let(onMigrate)
                        },
                        label = { Text("Migrate") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        border = WallpaperSurfaceDefaults.chipBorder()
                            ?: AssistChipDefaults.assistChipBorder(enabled = true)
                    )
                    AssistChip(
                        onClick = {
                            flushPendingAutosave()
                            buildCurrentEntryForAction()?.let(onSchedule)
                        },
                        label = { Text("Schedule") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        border = WallpaperSurfaceDefaults.chipBorder()
                            ?: AssistChipDefaults.assistChipBorder(enabled = true)
                    )
                }
            }

            if (targetScope == LogScope.FUTURE || targetScope == LogScope.MONTHLY) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = { showMonthPicker = true },
                        label = { Text(targetYearMonth.format(monthFormatter)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    if (targetScope == LogScope.MONTHLY) {
                        FilterChip(
                            selected = !hasSpecificDay,
                            onClick = { hasSpecificDay = false },
                            label = { Text("Task list") }
                        )
                        FilterChip(
                            selected = hasSpecificDay,
                            onClick = {
                                hasSpecificDay = true
                                if (YearMonth.from(targetDate) != targetYearMonth) {
                                    targetDate = targetYearMonth.atDay(1)
                                }
                            },
                            label = { Text("Calendar day") }
                        )
                    } else {
                        FilterChip(
                            selected = hasSpecificDay,
                            onClick = {
                                hasSpecificDay = !hasSpecificDay
                                if (hasSpecificDay && YearMonth.from(targetDate) != targetYearMonth) {
                                    targetDate = targetYearMonth.atDay(1)
                                }
                            },
                            label = { Text("Specific day") }
                        )
                    }
                    if (hasSpecificDay) {
                        AssistChip(
                            onClick = { showDayPicker = true },
                            label = { Text(targetDate.format(dayFormatter)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Event,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    BulletType.TASK to "• Task",
                    BulletType.EVENT to "○ Event",
                    BulletType.NOTE to "– Note"
                )
                options.forEachIndexed { index, pair ->
                    val type = pair.first
                    val label = pair.second
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = options.size
                        ),
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { updated ->
                    val hasCompletedPrefixToken =
                        updated.startsWith(". ") ||
                            updated.startsWith("• ") ||
                            updated.startsWith("[] ") ||
                            updated.startsWith("o ") ||
                            updated.startsWith("O ") ||
                            updated.startsWith("○ ") ||
                            updated.startsWith("- ") ||
                            updated.startsWith("– ") ||
                            updated.startsWith("* ") ||
                            updated.startsWith("! ")
                    if (hasCompletedPrefixToken) {
                        val detection = RapidLogParser.detectLeadingPrefix(updated)
                        detection.type?.let { selectedType = it }
                        if (detection.isPriority) isPriority = true
                        if (detection.isInspiration) isInspiration = true
                        content = detection.remainingText
                    } else {
                        content = updated
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                label = {
                    Text(
                        when (selectedType) {
                            BulletType.TASK -> "What needs doing?"
                            BulletType.EVENT -> "What's happening?"
                            BulletType.NOTE -> "Write a note"
                        }
                    )
                },
                placeholder = { Text("Try \". \", \"o \", \"- \", \"* \", or \"! \"") },
                isError = isEditing && content.isBlank(),
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (isEditing) {
                            flushPendingAutosave()
                            focusManager.clearFocus()
                        } else {
                            saveIfValid()
                        }
                    }
                )
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = isPriority,
                    onClick = { isPriority = !isPriority },
                    label = { Text("* Priority") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = isInspiration,
                    onClick = { isInspiration = !isInspiration },
                    label = { Text("! Idea") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                if (selectedType == BulletType.EVENT) {
                    FilterChip(
                        selected = eventTimeMinutes != null,
                        onClick = { showTimePicker = true },
                        label = {
                            Text(eventTimeMinutes?.let(::formatMinutesOfDay) ?: "Set time")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
                if (!showDetailsField) {
                    AssistChip(
                        onClick = {
                            showDetailsField = true
                            focusDetailsTrigger++
                        },
                        label = { Text("+ Details") }
                    )
                    AssistChip(
                        onClick = {
                            if (detailsValue.text.isBlank()) {
                                detailsValue = TextFieldValue("- [ ] ", TextRange(6))
                            }
                            showDetailsField = true
                            focusDetailsTrigger++
                        },
                        label = { Text("+ Checklist") }
                    )
                }
            }

            val isEInk = LocalEInkMode.current
            AnimatedVisibility(
                visible = showDetailsField,
                enter = if (isEInk) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (isEInk) ExitTransition.None else fadeOut() + shrinkVertically()
            ) {
                MarkdownDetailsEditor(
                    value = detailsValue,
                    onValueChange = { detailsValue = it },
                    focusRequester = detailsFocusRequester
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Linked apps",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    linkedApps.forEach { app ->
                        InputChip(
                            selected = false,
                            onClick = {
                                linkedApps = linkedApps.filterNot { it.appKey == app.appKey }
                            },
                            label = { Text(app.cachedLabel) },
                            leadingIcon = {
                                AppIconImage(
                                    appKey = app.appKey,
                                    contentDescription = null,
                                    loadIcon = loadAppIcon,
                                    cachedIconProvider = cachedIconProvider,
                                    isInstalled = app.appKey in installedAppKeys,
                                    size = 18.dp
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${app.cachedLabel}",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    AssistChip(
                        onClick = { showAppPicker = true },
                        label = { Text("Link app") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AddLink,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (content.isBlank()) "Title required" else "Changes auto-save",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (content.isBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    OutlinedButton(
                        onClick = ::revertToInitial,
                        enabled = hasChangesFromInitial
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Undo")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = saveIfValid,
                        enabled = content.isNotBlank()
                    ) {
                        Text("Log entry")
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerSheet(
            installedApps = installedApps,
            initiallySelected = linkedApps,
            loadAppIcon = loadAppIcon,
            cachedIconProvider = cachedIconProvider,
            onConfirm = { picked ->
                linkedApps = picked
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonth = targetYearMonth,
            onConfirm = { picked ->
                targetYearMonth = picked
                targetDate = picked.atDay(targetDate.dayOfMonth.coerceAtMost(picked.lengthOfMonth()))
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false }
        )
    }

    if (showDayPicker) {
        val initialMillis = remember(targetDate) {
            targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDayPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            targetDate = picked
                            targetYearMonth = YearMonth.from(picked)
                        }
                        showDayPicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDayPicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val now = remember { LocalTime.now() }
        val initialHour = eventTimeMinutes?.div(60) ?: now.hour
        val initialMinute = eventTimeMinutes?.rem(60) ?: now.minute
        val timeState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Event time") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        eventTimeMinutes = timeState.hour * 60 + timeState.minute
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                Row {
                    if (eventTimeMinutes != null) {
                        TextButton(
                            onClick = {
                                eventTimeMinutes = null
                                showTimePicker = false
                            }
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showTimePicker = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

private const val AUTOSAVE_DEBOUNCE_MS = 300L

private data class EditableDraft(
    val scope: LogScope,
    val logDate: LocalDate,
    val yearMonth: YearMonth,
    val hasSpecificDay: Boolean,
    val type: BulletType,
    val content: String,
    val details: String?,
    val eventTimeMinutes: Int?,
    val isPriority: Boolean,
    val isInspiration: Boolean,
    val linkedAppKeys: List<String>
)

private fun BulletEntry.toEditableDraft(): EditableDraft = EditableDraft(
    scope = logScope,
    logDate = if (hasSpecificDay) logDate else yearMonth.atDay(1),
    yearMonth = yearMonth,
    hasSpecificDay = hasSpecificDay,
    type = type,
    content = content.trim(),
    details = details?.trimEnd()?.takeIf { it.isNotBlank() },
    eventTimeMinutes = if (type == BulletType.EVENT) eventTimeMinutes else null,
    isPriority = isPriority,
    isInspiration = isInspiration,
    linkedAppKeys = linkedApps.map { it.appKey }
)
