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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode

internal fun bulletGlyphContentDescription(
    type: BulletType,
    status: TaskStatus
): String = when (type) {
    BulletType.TASK -> when (status) {
        TaskStatus.OPEN -> "Open task"
        TaskStatus.COMPLETED -> "Completed task"
        TaskStatus.MIGRATED -> "Migrated task"
        TaskStatus.SCHEDULED -> "Scheduled task"
        TaskStatus.CANCELLED -> "Cancelled task"
    }
    BulletType.EVENT -> when (status) {
        TaskStatus.COMPLETED -> "Completed event"
        TaskStatus.MIGRATED -> "Migrated event"
        TaskStatus.SCHEDULED -> "Scheduled event"
        TaskStatus.CANCELLED -> "Cancelled event"
        TaskStatus.OPEN -> "Event"
    }
    BulletType.NOTE -> when (status) {
        TaskStatus.COMPLETED -> "Completed note"
        TaskStatus.MIGRATED -> "Migrated note"
        TaskStatus.SCHEDULED -> "Scheduled note"
        TaskStatus.CANCELLED -> "Cancelled note"
        TaskStatus.OPEN -> "Note"
    }
}

@Composable
fun BulletGlyphButton(
    type: BulletType,
    status: TaskStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 20.dp
) {
    val description = bulletGlyphContentDescription(type, status)

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = description }
    ) {
        BulletGlyph(
            type = type,
            status = status,
            size = glyphSize
        )
    }
}

@Composable
fun BulletGlyph(
    type: BulletType,
    status: TaskStatus,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = defaultGlyphTint(type, status)
) {
    val isEInk = LocalEInkMode.current
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = if (isEInk) {
                (this.size.minDimension * 0.16f).coerceAtLeast(3.2f)
            } else {
                (this.size.minDimension * 0.12f).coerceAtLeast(2.2f)
            }
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension * 0.28f

            when (type) {
                BulletType.TASK -> when (status) {
                    TaskStatus.OPEN -> {
                        drawCircle(
                            color = tint,
                            radius = this.size.minDimension * 0.17f,
                            center = center
                        )
                    }
                    TaskStatus.COMPLETED -> {
                        val half = this.size.minDimension * 0.25f
                        drawLine(
                            color = tint,
                            start = Offset(center.x - half, center.y - half),
                            end = Offset(center.x + half, center.y + half),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = tint,
                            start = Offset(center.x + half, center.y - half),
                            end = Offset(center.x - half, center.y + half),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                    }
                    TaskStatus.MIGRATED -> {
                        val half = this.size.minDimension * 0.24f
                        drawLine(
                            color = tint,
                            start = Offset(center.x - half * 0.6f, center.y - half),
                            end = Offset(center.x + half * 0.8f, center.y),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = tint,
                            start = Offset(center.x + half * 0.8f, center.y),
                            end = Offset(center.x - half * 0.6f, center.y + half),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                    }
                    TaskStatus.SCHEDULED -> {
                        val half = this.size.minDimension * 0.24f
                        drawLine(
                            color = tint,
                            start = Offset(center.x + half * 0.6f, center.y - half),
                            end = Offset(center.x - half * 0.8f, center.y),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = tint,
                            start = Offset(center.x - half * 0.8f, center.y),
                            end = Offset(center.x + half * 0.6f, center.y + half),
                            strokeWidth = strokePx,
                            cap = StrokeCap.Round
                        )
                    }
                    TaskStatus.CANCELLED -> {
                        drawCircle(
                            color = tint,
                            radius = this.size.minDimension * 0.14f,
                            center = center
                        )
                    }
                }
                BulletType.EVENT -> {
                    drawCircle(
                        color = tint,
                        radius = radius,
                        center = center,
                        style = Stroke(width = strokePx)
                    )
                }
                BulletType.NOTE -> {
                    val half = this.size.minDimension * 0.26f
                    drawLine(
                        color = tint,
                        start = Offset(center.x - half, center.y),
                        end = Offset(center.x + half, center.y),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun defaultGlyphTint(type: BulletType, status: TaskStatus): Color {
    val isEInk = LocalEInkMode.current
    return when {
        status == TaskStatus.COMPLETED -> if (isEInk) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        }
        status == TaskStatus.CANCELLED -> if (isEInk) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        }
        status == TaskStatus.MIGRATED || status == TaskStatus.SCHEDULED ->
            MaterialTheme.colorScheme.tertiary
        type == BulletType.EVENT -> MaterialTheme.colorScheme.secondary
        type == BulletType.NOTE -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
}
