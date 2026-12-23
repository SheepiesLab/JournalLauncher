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

package com.sheepieslab.journallauncher.domain

import com.sheepieslab.journallauncher.domain.model.EntryLineageInfo
import com.sheepieslab.journallauncher.domain.model.LineageHop
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object LineageResolver {

    fun resolveAll(
        records: List<PlacementLineageRecord>,
        locale: Locale = Locale.getDefault()
    ): Map<String, EntryLineageInfo> {
        if (records.isEmpty()) return emptyMap()
        val dayFormatter = DateTimeFormatter.ofPattern("MMM d", locale)
        val monthFormatter = DateTimeFormatter.ofPattern("MMM", locale)
        val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", locale)

        val result = LinkedHashMap<String, EntryLineageInfo>(records.size)
        val byEntry = records.groupBy { it.entryId }

        byEntry.forEach { (entryId, entryRecords) ->
            val sorted = entryRecords.sortedWith(
                compareBy<PlacementLineageRecord> { it.sequenceIndex }
                    .thenBy { it.logDate }
                    .thenBy { it.placementId }
            )
            val activeRecord = sorted.lastOrNull { it.isActive } ?: sorted.last()
            val activeLocation = formatLocation(
                scope = activeRecord.logScope,
                date = activeRecord.logDate,
                yearMonth = activeRecord.yearMonth,
                hasSpecificDay = activeRecord.hasSpecificDay,
                dayFormatter = dayFormatter,
                monthFormatter = monthFormatter,
                monthYearFormatter = monthYearFormatter
            )

            val chain = sorted.map { rec ->
                LineageHop(
                    placementId = rec.placementId,
                    entryId = rec.entryId,
                    scope = rec.logScope,
                    date = rec.logDate,
                    yearMonth = rec.yearMonth,
                    hasSpecificDay = rec.hasSpecificDay,
                    status = if (rec.isActive) rec.canonicalStatus else rec.placementStatus,
                    isActive = rec.isActive
                )
            }

            sorted.forEachIndexed { index, record ->
                val previous = if (index > 0) sorted[index - 1] else null
                val originLabel = previous?.let {
                    "From ${
                        formatLocation(
                            scope = it.logScope,
                            date = it.logDate,
                            yearMonth = it.yearMonth,
                            hasSpecificDay = it.hasSpecificDay,
                            dayFormatter = dayFormatter,
                            monthFormatter = monthFormatter,
                            monthYearFormatter = monthYearFormatter
                        )
                    }"
                }

                val hasForward = !record.isActive && activeRecord.placementId != record.placementId
                val forwardLabel = if (hasForward) {
                    when (record.canonicalStatus) {
                        TaskStatus.COMPLETED -> "✓ Done · $activeLocation"
                        TaskStatus.CANCELLED -> "Cancelled · $activeLocation"
                        else -> "→ $activeLocation"
                    }
                } else {
                    null
                }

                result[record.placementId] = EntryLineageInfo(
                    entryId = entryId,
                    originPlacementId = previous?.placementId,
                    originLabel = originLabel,
                    isOriginNavigable = previous != null,
                    forwardTargetPlacementId = if (hasForward) activeRecord.placementId else null,
                    forwardLabel = forwardLabel,
                    forwardTerminalStatus = if (hasForward) record.canonicalStatus else null,
                    isForwardNavigable = hasForward,
                    chain = chain
                )
            }
        }

        return result
    }

    fun formatHopLocation(
        hop: LineageHop,
        locale: Locale = Locale.getDefault()
    ): String {
        val dayFormatter = DateTimeFormatter.ofPattern("MMM d", locale)
        val monthFormatter = DateTimeFormatter.ofPattern("MMM", locale)
        val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", locale)
        return formatLocation(
            scope = hop.scope,
            date = hop.date,
            yearMonth = hop.yearMonth,
            hasSpecificDay = hop.hasSpecificDay,
            dayFormatter = dayFormatter,
            monthFormatter = monthFormatter,
            monthYearFormatter = monthYearFormatter
        )
    }

    private fun formatLocation(
        scope: LogScope,
        date: LocalDate,
        yearMonth: YearMonth,
        hasSpecificDay: Boolean,
        dayFormatter: DateTimeFormatter,
        monthFormatter: DateTimeFormatter,
        monthYearFormatter: DateTimeFormatter
    ): String = when (scope) {
        LogScope.FUTURE -> if (hasSpecificDay) {
            "Future · ${date.format(dayFormatter)}"
        } else {
            "Future · ${yearMonth.format(monthYearFormatter)}"
        }
        LogScope.MONTHLY -> if (hasSpecificDay) {
            "Monthly · ${date.format(dayFormatter)}"
        } else {
            "Monthly · ${yearMonth.format(monthFormatter)}"
        }
        LogScope.DAILY -> "Daily · ${date.format(dayFormatter)}"
        LogScope.COLLECTION -> "Collection · ${date.format(dayFormatter)}"
    }
}
