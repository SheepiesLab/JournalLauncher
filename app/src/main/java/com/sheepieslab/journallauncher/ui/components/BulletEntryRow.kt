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

package com.sheepieslab.journallauncher.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.data.backup.MarkdownExporter
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.markdown.ChecklistProgressPill
import com.sheepieslab.journallauncher.ui.markdown.InlineCardChecklist
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulletEntryRow(
    entry: BulletEntry,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onLaunchApp: (LinkedApp) -> Unit,
    onLinkApps: () -> Unit,
    onTogglePriority: () -> Unit,
    onToggleInspiration: () -> Unit,
    onMigrate: () -> Unit,
    onSchedule: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onSwipeMigrate: () -> Unit,
    modifier: Modifier = Modifier,
    showDateBadge: Boolean = false,
    dateBadgeOverride: String? = null,
    lineageInfo: EntryLineageInfo? = null,
    isHighlighted: Boolean = false,
    onToggleChecklistLine: (Int) -> Unit = {},
    onRemoveFromThisLog: (() -> Unit)? = null,
    onNavigateToPlacement: (String) -> Unit = {},
    onViewHistory: (() -> Unit)? = null,
    onQuickMoveToToday: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    migrateMenuLabel: String = "Migrate (>)",
    swipeEndLabel: String = "Next day",
    enableSwipeToDismiss: Boolean = true
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isEInk = LocalEInkMode.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmation by rememberSaveable(entry.placementId) { mutableStateOf(false) }
    var checklistExpanded by rememberSaveable(entry.placementId) { mutableStateOf(false) }
    val parsedDetails = remember(entry.details) { MarkdownParser.parse(entry.details) }

    val toggleCompleteWithHaptic = {
        haptics.performHapticFeedback(
            if (entry.status == TaskStatus.COMPLETED) {
                HapticFeedbackType.ToggleOff
            } else {
                HapticFeedbackType.ToggleOn
            }
        )
        onToggleComplete()
    }

    val cardContent: @Composable () -> Unit = {
        val isDimmed = entry.status == TaskStatus.COMPLETED ||
            entry.status == TaskStatus.CANCELLED ||
            entry.status == TaskStatus.MIGRATED ||
            entry.status == TaskStatus.SCHEDULED
        val isStrikethrough = entry.status == TaskStatus.COMPLETED ||
            entry.status == TaskStatus.CANCELLED

        val borderStroke = WallpaperSurfaceDefaults.cardBorder(highlighted = isHighlighted)

        Card(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = borderStroke,
            elevation = WallpaperSurfaceDefaults.cardElevation(),
            colors = CardDefaults.cardColors(
                containerColor = WallpaperSurfaceDefaults.entryCardColor(),
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                BulletGlyphButton(
                    type = entry.type,
                    status = entry.status,
                    onClick = {
                        if (entry.type == BulletType.TASK && entry.isActivePlacement) {
                            toggleCompleteWithHaptic()
                        } else {
                            onEdit()
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp, bottom = 6.dp, end = 4.dp)
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val tertiaryColor = MaterialTheme.colorScheme.tertiary
                    val textColor = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (isDimmed) {
                            if (isEInk) 0.9f else 0.72f
                        } else {
                            1f
                        }
                    )
                    val headlineText = remember(
                        entry.isPriority,
                        entry.isInspiration,
                        entry.content,
                        primaryColor,
                        tertiaryColor,
                        textColor
                    ) {
                        buildAnnotatedString {
                            if (entry.isPriority) {
                                withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)) {
                                    append("* ")
                                }
                            }
                            if (entry.isInspiration) {
                                withStyle(SpanStyle(color = tertiaryColor, fontWeight = FontWeight.Bold)) {
                                    append("! ")
                                }
                            }
                            withStyle(SpanStyle(color = textColor)) {
                                append(entry.content)
                            }
                        }
                    }
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = if (isStrikethrough) TextDecoration.LineThrough else TextDecoration.None
                        )
                    )

                    val shortDateFormatter = remember {
                        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                    }
                    val metaParts = buildList {
                        when {
                            dateBadgeOverride != null -> add(dateBadgeOverride)
                            showDateBadge -> add(entry.logDate.format(shortDateFormatter))
                        }
                        entry.eventTimeMinutes?.let { minutes ->
                            add(formatMinutesOfDay(minutes))
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val showPlainSnippet = parsedDetails.plainTextPreview.isNotBlank() &&
                        (parsedDetails.hasNonChecklistContent || !checklistExpanded)
                    if (showPlainSnippet) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = parsedDetails.plainTextPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = if (isEInk) 1f else if (isDimmed) 0.72f else 0.92f
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val hasChecklist = parsedDetails.checklistSummary.hasItems
                    val hasLineagePills = lineageInfo?.originLabel != null || lineageInfo?.forwardLabel != null
                    if (hasChecklist || hasLineagePills) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (hasChecklist) {
                                ChecklistProgressPill(
                                    summary = parsedDetails.checklistSummary,
                                    expanded = checklistExpanded,
                                    onClick = { checklistExpanded = !checklistExpanded }
                                )
                            }
                            lineageInfo?.originLabel?.let { originLabel ->
                                LineagePill(
                                    text = "← $originLabel",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    enabled = lineageInfo.isOriginNavigable && lineageInfo.originPlacementId != null,
                                    onClick = {
                                        lineageInfo.originPlacementId?.let(onNavigateToPlacement)
                                    }
                                )
                            }
                            lineageInfo?.forwardLabel?.let { forwardLabel ->
                                val (bg, fg) = when (lineageInfo.forwardTerminalStatus) {
                                    TaskStatus.COMPLETED ->
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f) to
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                    TaskStatus.CANCELLED ->
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f) to
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                    null ->
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f) to
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                    else ->
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f) to
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                }
                                LineagePill(
                                    text = forwardLabel,
                                    containerColor = bg,
                                    contentColor = fg,
                                    enabled = lineageInfo.isForwardNavigable && lineageInfo.forwardTargetPlacementId != null,
                                    onClick = {
                                        lineageInfo.forwardTargetPlacementId?.let(onNavigateToPlacement)
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasChecklist && checklistExpanded,
                        enter = if (isEInk) EnterTransition.None else fadeIn() + expandVertically(),
                        exit = if (isEInk) ExitTransition.None else fadeOut() + shrinkVertically()
                    ) {
                        InlineCardChecklist(
                            items = parsedDetails.checklistItems,
                            onToggleLine = onToggleChecklistLine,
                            onOpenEditor = onEdit,
                            dimmed = isDimmed,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    if (entry.linkedApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            entry.linkedApps.forEach { app ->
                                val isInstalled = app.appKey in installedAppKeys
                                AssistChip(
                                    onClick = { onLaunchApp(app) },
                                    modifier = Modifier
                                        .alpha(if (isInstalled) 1f else 0.6f)
                                        .semantics {
                                            contentDescription = "Open ${app.cachedLabel} for ${entry.content}"
                                        },
                                    label = {
                                        Text(
                                            text = app.cachedLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        AppIconImage(
                                            appKey = app.appKey,
                                            contentDescription = null,
                                            loadIcon = loadAppIcon,
                                            cachedIconProvider = cachedIconProvider,
                                            isInstalled = isInstalled,
                                            size = 18.dp
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (isEInk) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                        },
                                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    border = WallpaperSurfaceDefaults.chipBorder()
                                )
                            }
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options for ${entry.content}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Link apps") },
                            leadingIcon = { Icon(Icons.Rounded.AddLink, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onLinkApps()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (entry.isPriority) "Remove priority (*)" else "Mark priority (*)") },
                            leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onTogglePriority()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (entry.isInspiration) "Remove inspiration (!)" else "Mark inspiration (!)") },
                            leadingIcon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleInspiration()
                            }
                        )
                        HorizontalDivider()
                        if (entry.isActivePlacement) {
                            if (onQuickMoveToToday != null) {
                                DropdownMenuItem(
                                    text = { Text("Move to Today (>)") },
                                    leadingIcon = { Icon(Icons.Rounded.Today, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onQuickMoveToToday()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(migrateMenuLabel) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMigrate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Schedule (<)") },
                                leadingIcon = { Icon(Icons.Rounded.Event, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSchedule()
                                }
                            )
                        }
                        if (onViewHistory != null && (lineageInfo?.chain?.size ?: 0) >= 2) {
                            DropdownMenuItem(
                                text = { Text("View history") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onViewHistory()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (entry.canonicalStatus == TaskStatus.CANCELLED) "Restore entry" else "Cancel entry"
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Cancel, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onCancel()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                if (onShare != null) {
                                    onShare()
                                } else {
                                    shareEntryAsMarkdown(context, entry)
                                }
                            }
                        )
                        if (!entry.isActivePlacement && onRemoveFromThisLog != null) {
                            DropdownMenuItem(
                                text = { Text("Remove from this log") },
                                leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRemoveFromThisLog()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Delete entry everywhere",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirmation = true
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Delete",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirmation = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        val isDeleteEverywhere = !entry.isActivePlacement && onRemoveFromThisLog != null
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = {
                Text(if (isDeleteEverywhere) "Delete entry everywhere?" else "Delete entry?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = entry.content,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDeleteEverywhere) {
                            "This will permanently delete this entry and its migration history from all logs."
                        } else {
                            "This entry will be permanently deleted."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (!enableSwipeToDismiss) {
        Box(modifier = modifier.fillMaxWidth()) {
            cardContent()
        }
        return
    }

    val canSwipeEndToStart = entry.isActionableOpenTask
    val dismissState = rememberSwipeToDismissBoxState()
    val latestEntry by rememberUpdatedState(entry)
    val latestOnToggleComplete by rememberUpdatedState(toggleCompleteWithHaptic)
    val latestOnEdit by rememberUpdatedState(onEdit)
    val latestOnSwipeMigrate by rememberUpdatedState(onSwipeMigrate)
    val latestHaptics by rememberUpdatedState(haptics)

    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
            latestHaptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }

    LaunchedEffect(dismissState.settledValue) {
        when (dismissState.settledValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                if (latestEntry.type == BulletType.TASK && latestEntry.isActivePlacement) {
                    latestOnToggleComplete()
                } else {
                    latestOnEdit()
                }
                dismissState.reset()
            }
            SwipeToDismissBoxValue.EndToStart -> {
                if (latestEntry.isActionableOpenTask) {
                    latestHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    latestOnSwipeMigrate()
                }
                dismissState.reset()
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromEndToStart = canSwipeEndToStart,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val targetBgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                SwipeToDismissBoxValue.EndToStart -> if (entry.isActionableOpenTask) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    Color.Transparent
                }
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val bgColor = if (isEInk) {
                targetBgColor
            } else {
                animateColorAsState(targetValue = targetBgColor, label = "swipeBg").value
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgColor)
                    .then(
                        if (isEInk && direction != SwipeToDismissBoxValue.Settled) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        val isActiveTask = entry.type == BulletType.TASK && entry.isActivePlacement
                        val startLabel = when {
                            isActiveTask && entry.status == TaskStatus.COMPLETED -> "Reopen"
                            isActiveTask -> "Done"
                            else -> "Edit"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isActiveTask) Icons.Rounded.Check else Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = startLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (entry.isActionableOpenTask) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = swipeEndLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        }
    ) {
        cardContent()
    }
}

@Composable
private fun LineagePill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = WallpaperSurfaceDefaults.chipBorder(),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

fun formatMinutesOfDay(minutesOfDay: Int): String {
    val clamped = minutesOfDay.coerceIn(0, 23 * 60 + 59)
    val hour = clamped / 60
    val minute = clamped % 60
    return "%02d:%02d".format(Locale.US, hour, minute)
}

private fun shareEntryAsMarkdown(context: Context, entry: BulletEntry) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, entry.content)
        putExtra(Intent.EXTRA_TEXT, MarkdownExporter.formatEntry(entry))
    }
    val chooser = Intent.createChooser(sendIntent, "Share entry").apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching { context.startActivity(chooser) }
}
