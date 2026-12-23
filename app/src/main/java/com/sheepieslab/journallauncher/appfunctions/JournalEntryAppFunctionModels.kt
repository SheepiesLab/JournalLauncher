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

package com.sheepieslab.journallauncher.appfunctions

import androidx.appfunctions.AppFunctionSerializable
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Wrapper specifying a new nullable text value during an entry update. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class SetNullableStringField(
    /** The new text value, or null to clear the existing value. */
    val value: String? = null,
)

/** Wrapper specifying a new nullable local time value during an entry update. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class SetNullableLocalTimeField(
    /** The new local time, or null to clear the existing event time. */
    val value: LocalTime? = null,
)

/** Summary of a journal entry without full Markdown details. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class JournalEntrySummary(
    /** The unique canonical identifier of the journal entry. */
    val id: String,
    /** The bullet type of the entry: "TASK", "EVENT", or "NOTE". */
    val type: String,
    /** The canonical status of the entry: "OPEN", "COMPLETED", or "CANCELLED". */
    val status: String,
    /** The active log section containing the entry: "DAILY", "MONTHLY", or "FUTURE". */
    val logScope: String,
    /** The calendar date associated with the entry, or the first day of the month for month-level entries. */
    val logDate: LocalDate,
    /** Whether the entry is anchored to a specific day rather than a whole month. */
    val hasSpecificDay: Boolean,
    /** The primary single-line text of the entry. */
    val content: String,
    /** The local time of day for an EVENT entry, or null if unset or not an event. */
    val eventTime: LocalTime?,
    /** Whether the entry is marked with the priority signifier. */
    val isPriority: Boolean,
    /** Whether the entry is marked with the inspiration signifier. */
    val isInspiration: Boolean,
    /** Whether the entry includes additional multi-line Markdown details. */
    val hasDetails: Boolean,
)

/** One placement hop in a journal entry's migration or scheduling history. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class JournalEntryPlacement(
    /** The log section of this placement: "DAILY", "MONTHLY", or "FUTURE". */
    val logScope: String,
    /** The calendar date of this placement, or the first day of the month for month-level placements. */
    val logDate: LocalDate,
    /** Whether this placement is anchored to a specific day rather than a whole month. */
    val hasSpecificDay: Boolean,
    /** The status at this placement: "OPEN", "COMPLETED", "CANCELLED", "MIGRATED", or "SCHEDULED". */
    val status: String,
    /** Whether this placement is the entry's current active location. */
    val isActive: Boolean,
)

/** A journal entry with its full Markdown details, linked apps, and placement history. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class JournalEntry(
    /** The unique canonical identifier of the journal entry. */
    val id: String,
    /** The bullet type of the entry: "TASK", "EVENT", or "NOTE". */
    val type: String,
    /** The canonical status of the entry: "OPEN", "COMPLETED", or "CANCELLED". */
    val status: String,
    /** The active log section containing the entry: "DAILY", "MONTHLY", or "FUTURE". */
    val logScope: String,
    /** The calendar date associated with the entry, or the first day of the month for month-level entries. */
    val logDate: LocalDate,
    /** Whether the entry is anchored to a specific day rather than a whole month. */
    val hasSpecificDay: Boolean,
    /** The primary single-line text of the entry. */
    val content: String,
    /** Optional multi-line Markdown notes or checklists, or null if none are recorded. */
    val details: String?,
    /** The local time of day for an EVENT entry, or null if unset or not an event. */
    val eventTime: LocalTime?,
    /** Whether the entry is marked with the priority signifier. */
    val isPriority: Boolean,
    /** Whether the entry is marked with the inspiration signifier. */
    val isInspiration: Boolean,
    /** Display names of apps linked to the entry. */
    val linkedAppNames: List<String>,
    /** Chronological history from the origin placement to the current active placement. */
    val placements: List<JournalEntryPlacement>,
    /** The timestamp when the entry was created. */
    val createdAt: Instant,
    /** The timestamp when the entry was last updated. */
    val updatedAt: Instant,
)

internal fun Int.toEventLocalTimeOrNull(): LocalTime? =
    if (this in 0 until 1440) LocalTime.of(this / 60, this % 60) else null

internal fun LocalTime.toMinutesOfDay(): Int = hour * 60 + minute

internal fun BulletEntry.toJournalEntrySummary(): JournalEntrySummary = JournalEntrySummary(
    id = id,
    type = type.name,
    status = canonicalStatus.name,
    logScope = logScope.name,
    logDate = logDate,
    hasSpecificDay = hasSpecificDay,
    content = content,
    eventTime = if (type == BulletType.EVENT) eventTimeMinutes?.toEventLocalTimeOrNull() else null,
    isPriority = isPriority,
    isInspiration = isInspiration,
    hasDetails = !details.isNullOrBlank(),
)

internal fun BulletEntry.toJournalEntry(): JournalEntry {
    val mappedPlacements = if (placements.isNotEmpty()) {
        placements.map { placement ->
            JournalEntryPlacement(
                logScope = placement.logScope.name,
                logDate = placement.logDate,
                hasSpecificDay = placement.hasSpecificDay,
                status = if (placement.isActive) canonicalStatus.name else placement.placementStatus.name,
                isActive = placement.isActive,
            )
        }
    } else {
        listOf(
            JournalEntryPlacement(
                logScope = logScope.name,
                logDate = logDate,
                hasSpecificDay = hasSpecificDay,
                status = if (isActivePlacement) canonicalStatus.name else status.name,
                isActive = isActivePlacement,
            )
        )
    }

    return JournalEntry(
        id = id,
        type = type.name,
        status = canonicalStatus.name,
        logScope = logScope.name,
        logDate = logDate,
        hasSpecificDay = hasSpecificDay,
        content = content,
        details = details,
        eventTime = if (type == BulletType.EVENT) eventTimeMinutes?.toEventLocalTimeOrNull() else null,
        isPriority = isPriority,
        isInspiration = isInspiration,
        linkedAppNames = linkedApps.map { it.cachedLabel },
        placements = mappedPlacements,
        createdAt = Instant.ofEpochMilli(createdAtEpochMs),
        updatedAt = Instant.ofEpochMilli(updatedAtEpochMs),
    )
}
