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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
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
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulletEntryRow(
    entry: BulletEntry,
    installedAppKeys: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    cachedIconProvider: (String) -> ImageBitmap?,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onLaunchApp: (LinkedApp) -> Unit,
    onMigrate: () -> Unit,
    onSchedule: () -> Unit,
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
    onMigrateToNextDay: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    migrateMenuLabel: String = "Migrate (>)"
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isEInk = LocalEInkMode.current
    var menuExpanded by remember { mutableStateOf(false) }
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

    val canSwipeMigrate = entry.isActivePlacement && onMigrateToNextDay != null
    val latestOnMigrateToNextDay by rememberUpdatedState(onMigrateToNextDay)
    val thresholdPx = with(density) { DOT_SWIPE_MIGRATE_THRESHOLD_DP.dp.toPx() }
    val maxOffsetPx = with(density) { DOT_SWIPE_MIGRATE_MAX_OFFSET_DP.dp.toPx() }
    var isDraggingFromDot by remember(entry.placementId) { mutableStateOf(false) }
    var dragOffsetPx by remember(entry.placementId) { mutableFloatStateOf(0f) }
    var snapNextReset by remember(entry.placementId) { mutableStateOf(false) }
    val visualOffsetPx by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = if (isEInk || isDraggingFromDot || snapNextReset) {
            snap()
        } else {
            spring(stiffness = Spring.StiffnessMediumLow)
        },
        finishedListener = { snapNextReset = false },
        label = "dotSwipeMigrateOffset"
    )
    val reachedThreshold = isDraggingFromDot && shouldTriggerDotMigrateOnRelease(dragOffsetPx, thresholdPx)
    val dotInteractionSource = remember(entry.placementId) { MutableInteractionSource() }

    val dotSwipeModifier = if (canSwipeMigrate) {
        Modifier.pointerInput(entry.placementId, thresholdPx, maxOffsetPx) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var lockedRightDrag = false
                var crossedThreshold = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (lockedRightDrag && !change.isConsumed) {
                                change.consume()
                                val releaseOffset = resolveDotSwipeOffset(
                                    totalDxPx = change.position.x - down.position.x,
                                    touchSlopPx = touchSlop,
                                    maxOffsetPx = maxOffsetPx
                                )
                                if (shouldTriggerDotMigrateOnRelease(releaseOffset, thresholdPx)) {
                                    snapNextReset = true
                                    haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                    latestOnMigrateToNextDay?.invoke()
                                }
                            }
                            break
                        }

                        val totalDx = change.position.x - down.position.x
                        val totalDy = change.position.y - down.position.y
                        if (!lockedRightDrag) {
                            if (change.isConsumed) break
                            if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                if (totalDx > touchSlop && abs(totalDx) > abs(totalDy)) {
                                    lockedRightDrag = true
                                    isDraggingFromDot = true
                                    snapNextReset = false
                                    change.consume()
                                    val nextOffset = resolveDotSwipeOffset(totalDx, touchSlop, maxOffsetPx)
                                    dragOffsetPx = nextOffset
                                    val nowCrossed = shouldTriggerDotMigrateOnRelease(nextOffset, thresholdPx)
                                    if (nowCrossed) {
                                        crossedThreshold = true
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else {
                                    // Leave leftward swipes and vertical drags unconsumed for pager/list scrolling.
                                    break
                                }
                            }
                        } else {
                            change.consume()
                            val nextOffset = resolveDotSwipeOffset(totalDx, touchSlop, maxOffsetPx)
                            dragOffsetPx = nextOffset
                            val nowCrossed = shouldTriggerDotMigrateOnRelease(nextOffset, thresholdPx)
                            if (nowCrossed && !crossedThreshold) {
                                crossedThreshold = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (!nowCrossed) {
                                crossedThreshold = false
                            }
                        }
                    }
                } finally {
                    isDraggingFromDot = false
                    dragOffsetPx = 0f
                }
            }
        }
    } else {
        Modifier
    }

    val isDimmed = entry.status == TaskStatus.COMPLETED ||
        entry.status == TaskStatus.CANCELLED ||
        entry.status == TaskStatus.MIGRATED ||
        entry.status == TaskStatus.SCHEDULED
    val isStrikethrough = entry.status == TaskStatus.COMPLETED ||
        entry.status == TaskStatus.CANCELLED

    val borderStroke = WallpaperSurfaceDefaults.cardBorder(highlighted = isHighlighted)

    Card(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = borderStroke,
        elevation = WallpaperSurfaceDefaults.cardElevation(),
        colors = CardDefaults.cardColors(
            containerColor = WallpaperSurfaceDefaults.entryCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (visualOffsetPx > 0.5f) {
                val revealContainerColor = when {
                    reachedThreshold -> MaterialTheme.colorScheme.tertiaryContainer
                    isEInk -> MaterialTheme.colorScheme.surface
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val revealContentColor = if (reachedThreshold) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithContent {
                            clipRect(
                                left = 0f,
                                top = 0f,
                                right = visualOffsetPx,
                                bottom = size.height
                            ) {
                                drawRect(color = revealContainerColor)
                                this@drawWithContent.drawContent()
                            }
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = revealContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Next day",
                            style = MaterialTheme.typography.labelLarge,
                            color = revealContentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = visualOffsetPx }
                    .padding(start = 2.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BulletGlyph(
                        type = if (reachedThreshold) BulletType.TASK else entry.type,
                        status = if (reachedThreshold) TaskStatus.MIGRATED else entry.status,
                        size = 20.dp
                    )
                }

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
                        val showHistory = onViewHistory != null && (lineageInfo?.chain?.size ?: 0) >= 2
                        val hasTopSection = entry.isActivePlacement || showHistory
                        if (entry.isActivePlacement) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (entry.status == TaskStatus.COMPLETED) "Reopen" else "Done")
                                },
                                leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    toggleCompleteWithHaptic()
                                }
                            )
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
                        if (showHistory) {
                            DropdownMenuItem(
                                text = { Text("View history") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onViewHistory()
                                }
                            )
                        }
                        if (hasTopSection) {
                            HorizontalDivider()
                        }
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
                        }
                    }
                }
            }

            // Keep the dot gesture target stationary outside the translated Row so pointer deltas stay stable.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 2.dp, top = 6.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics {
                        contentDescription = bulletGlyphContentDescription(entry.type, entry.status)
                        if (canSwipeMigrate) {
                            customActions = listOf(
                                CustomAccessibilityAction("Migrate to next day") {
                                    latestOnMigrateToNextDay?.invoke()
                                    true
                                }
                            )
                        }
                    }
                    .clickable(
                        interactionSource = dotInteractionSource,
                        indication = ripple(bounded = false, radius = 24.dp),
                        role = Role.Button,
                        onClick = {
                            if (entry.isActivePlacement) {
                                toggleCompleteWithHaptic()
                            } else {
                                onEdit()
                            }
                        }
                    )
                    .then(dotSwipeModifier)
            )
        }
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

internal const val DOT_SWIPE_MIGRATE_THRESHOLD_DP = 68f
internal const val DOT_SWIPE_MIGRATE_MAX_OFFSET_DP = 124f

internal fun resolveDotSwipeOffset(
    totalDxPx: Float,
    touchSlopPx: Float,
    maxOffsetPx: Float
): Float = (totalDxPx - touchSlopPx).coerceIn(0f, maxOffsetPx)

internal fun shouldTriggerDotMigrateOnRelease(
    dragOffsetPx: Float,
    thresholdPx: Float
): Boolean = dragOffsetPx >= thresholdPx
