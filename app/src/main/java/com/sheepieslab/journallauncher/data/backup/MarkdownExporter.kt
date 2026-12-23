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

package com.sheepieslab.journallauncher.data.backup

import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object MarkdownExporter {

    private data class ExportRow(
        val entry: BulletEntry,
        val activeTarget: EntryPlacement?
    )

    fun export(
        entries: List<BulletEntry>,
        descendingDates: Boolean = true,
        locale: Locale = Locale.getDefault()
    ): String {
        if (entries.isEmpty()) {
            return "# Journal Launcher\n\n_No entries recorded yet._\n"
        }

        val expanded = expandToExportRows(entries)
        val hasMultiScope = expanded.any {
            it.entry.logScope == LogScope.FUTURE || it.entry.logScope == LogScope.MONTHLY
        }
        return if (!hasMultiScope) {
            exportDailyOnly(expanded, descendingDates, locale)
        } else {
            exportMultiScope(expanded, descendingDates, locale)
        }
    }

    private fun expandToExportRows(entries: List<BulletEntry>): List<ExportRow> =
        entries.flatMap { entry ->
            if (entry.placements.isEmpty()) {
                listOf(ExportRow(entry = entry, activeTarget = null))
            } else {
                val sorted = entry.placements.sortedBy { it.sequenceIndex }
                val active = sorted.lastOrNull { it.isActive } ?: sorted.last()
                sorted.map { placement ->
                    val effectiveStatus = if (placement.isActive) {
                        entry.canonicalStatus
                    } else {
                        placement.placementStatus
                    }
                    ExportRow(
                        entry = entry.copy(
                            placementId = placement.id,
                            isActivePlacement = placement.isActive,
                            logDate = placement.logDate,
                            yearMonth = placement.yearMonth,
                            logScope = placement.logScope,
                            hasSpecificDay = placement.hasSpecificDay,
                            status = effectiveStatus,
                            sortOrder = placement.sortOrder
                        ),
                        activeTarget = if (!placement.isActive) active else null
                    )
                }
            }
        }

    private fun exportDailyOnly(
        rows: List<ExportRow>,
        descendingDates: Boolean,
        locale: Locale
    ): String {
        val comparator = if (descendingDates) {
            compareByDescending<LocalDate> { it }
        } else {
            compareBy<LocalDate> { it }
        }
        val grouped = rows.groupBy { it.entry.logDate }.toSortedMap(comparator)

        return buildString {
            appendLine("# Journal Launcher")
            appendLine()
            grouped.forEach { (date, dayRows) ->
                val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                appendLine("## $date ($dayName)")
                appendLine()
                appendRows(dayRows)
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    private fun exportMultiScope(
        rows: List<ExportRow>,
        descendingDates: Boolean,
        locale: Locale
    ): String {
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
        val futureRows = rows.filter { it.entry.logScope == LogScope.FUTURE }
        val monthlyRows = rows.filter { it.entry.logScope == LogScope.MONTHLY }
        val dailyRows = rows.filter {
            it.entry.logScope != LogScope.FUTURE && it.entry.logScope != LogScope.MONTHLY
        }

        return buildString {
            appendLine("# Journal Launcher")
            appendLine()

            if (futureRows.isNotEmpty()) {
                appendLine("## Future Log")
                appendLine()
                futureRows
                    .groupBy { it.entry.yearMonth }
                    .toSortedMap(compareBy<YearMonth> { it })
                    .forEach { (ym, monthRows) ->
                        appendLine("### ${ym.format(monthFormatter)}")
                        appendLine()
                        appendRows(
                            monthRows.sortedWith(
                                compareByDescending<ExportRow> { it.entry.hasSpecificDay }
                                    .thenBy { it.entry.logDate }
                                    .thenBy { it.entry.sortOrder }
                                    .thenBy { it.entry.createdAtEpochMs }
                            ),
                            includeDayPrefix = true
                        )
                        appendLine()
                    }
            }

            if (monthlyRows.isNotEmpty()) {
                appendLine("## Monthly Logs")
                appendLine()
                val monthComparator = if (descendingDates) {
                    compareByDescending<YearMonth> { it }
                } else {
                    compareBy<YearMonth> { it }
                }
                monthlyRows
                    .groupBy { it.entry.yearMonth }
                    .toSortedMap(monthComparator)
                    .forEach { (ym, monthRows) ->
                        appendLine("### ${ym.format(monthFormatter)}")
                        appendLine()
                        val calendarItems = monthRows.filter { it.entry.hasSpecificDay }
                        val taskItems = monthRows.filterNot { it.entry.hasSpecificDay }
                        if (calendarItems.isNotEmpty()) {
                            appendLine("#### Calendar")
                            appendLine()
                            appendRows(
                                calendarItems.sortedWith(
                                    compareBy<ExportRow> { it.entry.logDate }
                                        .thenBy { it.entry.sortOrder }
                                        .thenBy { it.entry.createdAtEpochMs }
                                ),
                                includeDayPrefix = true
                            )
                            appendLine()
                        }
                        if (taskItems.isNotEmpty()) {
                            appendLine("#### Monthly Tasks")
                            appendLine()
                            appendRows(taskItems)
                            appendLine()
                        }
                    }
            }

            if (dailyRows.isNotEmpty()) {
                appendLine("## Daily Logs")
                appendLine()
                val dayComparator = if (descendingDates) {
                    compareByDescending<LocalDate> { it }
                } else {
                    compareBy<LocalDate> { it }
                }
                dailyRows
                    .groupBy { it.entry.logDate }
                    .toSortedMap(dayComparator)
                    .forEach { (date, dayRows) ->
                        val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                        appendLine("### $date ($dayName)")
                        appendLine()
                        appendRows(dayRows)
                        appendLine()
                    }
            }
        }.trimEnd() + "\n"
    }

    private fun StringBuilder.appendRows(
        rows: List<ExportRow>,
        includeDayPrefix: Boolean = false
    ) {
        rows
            .sortedWith(compareBy<ExportRow> { it.entry.sortOrder }.thenBy { it.entry.createdAtEpochMs })
            .forEach { row ->
                val entry = row.entry
                appendLine(formatEntryLine(entry, includeDayPrefix, row.activeTarget))
                if (entry.isActivePlacement) {
                    entry.details?.takeIf { it.isNotBlank() }?.let { details ->
                        details.lines().forEach { line ->
                            appendLine("  $line")
                        }
                    }
                }
            }
    }

    fun formatEntryLine(
        entry: BulletEntry,
        includeDayPrefix: Boolean = false,
        activeTarget: EntryPlacement? = null
    ): String {
        val signifiers = buildString {
            if (entry.isPriority) append("*")
            if (entry.isInspiration) append("!")
        }
        val glyph = when (entry.type) {
            BulletType.TASK -> when (entry.status) {
                TaskStatus.OPEN -> "•"
                TaskStatus.COMPLETED -> "×"
                TaskStatus.MIGRATED -> ">"
                TaskStatus.SCHEDULED -> "<"
                TaskStatus.CANCELLED -> "•"
            }
            BulletType.EVENT -> "○"
            BulletType.NOTE -> "–"
        }
        val prefix = if (signifiers.isNotEmpty()) "$signifiers $glyph" else glyph
        val dayPart = if (includeDayPrefix && entry.hasSpecificDay) {
            "[${entry.logDate}] "
        } else {
            ""
        }
        val timePart = entry.eventTimeMinutes?.let { minutes ->
            val h = minutes / 60
            val m = minutes % 60
            "%02d:%02d ".format(Locale.US, h, m)
        }.orEmpty()
        val body = "$dayPart$timePart${entry.content}"
        val targetSuffix = if (
            activeTarget != null &&
            (entry.status == TaskStatus.MIGRATED || entry.status == TaskStatus.SCHEDULED)
        ) {
            val formattedTarget = when (activeTarget.logScope) {
                LogScope.MONTHLY -> "Monthly · ${activeTarget.yearMonth}"
                LogScope.FUTURE -> "Future · ${activeTarget.yearMonth}"
                else -> activeTarget.logDate.toString()
            }
            " (→ $formattedTarget)"
        } else {
            ""
        }
        val appsSuffix = if (entry.linkedApps.isNotEmpty()) {
            " " + entry.linkedApps.joinToString(" ") { "[${it.cachedLabel}]" }
        } else {
            ""
        }

        val core = "$prefix $body$targetSuffix$appsSuffix"
        return if (entry.status == TaskStatus.CANCELLED) {
            "~~$core~~"
        } else {
            core
        }
    }

    fun formatEntry(
        entry: BulletEntry,
        locale: Locale = Locale.getDefault()
    ): String {
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
        val dayName = entry.logDate.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        val heading = when (entry.logScope) {
            LogScope.DAILY, LogScope.COLLECTION -> "## ${entry.logDate} ($dayName)"
            LogScope.MONTHLY -> if (entry.hasSpecificDay) {
                "## Monthly Log · ${entry.logDate} ($dayName)"
            } else {
                "## Monthly Log · ${entry.yearMonth.format(monthFormatter)}"
            }
            LogScope.FUTURE -> if (entry.hasSpecificDay) {
                "## Future Log · ${entry.logDate} ($dayName)"
            } else {
                "## Future Log · ${entry.yearMonth.format(monthFormatter)}"
            }
        }
        val line = formatEntryLine(entry, includeDayPrefix = false)
        val cleanedDetails = entry.details?.trimEnd()?.takeIf { it.isNotBlank() }

        return buildString {
            appendLine(heading)
            appendLine()
            append(line)
            if (cleanedDetails != null) {
                appendLine()
                appendLine()
                append(cleanedDetails)
            }
        }.trimEnd()
    }
}
