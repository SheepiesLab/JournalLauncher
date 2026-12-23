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

package com.sheepieslab.journallauncher.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate
import java.time.YearMonth

data class JournalEntryWithApps(
    @Embedded
    val entry: JournalEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val appLinks: List<EntryAppLinkEntity>
)

data class PlacementWithEntryAndApps(
    @Embedded
    val placement: EntryPlacementEntity,
    @Relation(
        entity = JournalEntryEntity::class,
        parentColumn = "entryId",
        entityColumn = "id"
    )
    val entryWithApps: JournalEntryWithApps
) {
    fun toDomain(): BulletEntry {
        val entry = entryWithApps.entry
        val date = LocalDate.parse(placement.logDate)
        val ym = placement.yearMonth.takeIf { it.isNotBlank() }?.let(YearMonth::parse)
            ?: YearMonth.from(date)
        val effectiveStatus = if (placement.isActive) {
            entry.status
        } else {
            placement.placementStatus
        }
        return BulletEntry(
            id = entry.id,
            placementId = placement.id,
            isActivePlacement = placement.isActive,
            logDate = date,
            yearMonth = ym,
            logScope = placement.logScope,
            hasSpecificDay = placement.hasSpecificDay,
            collectionId = entry.collectionId,
            type = entry.type,
            status = effectiveStatus,
            canonicalStatus = entry.status,
            content = entry.content,
            details = entry.details,
            eventTimeMinutes = entry.eventTimeMinutes,
            isPriority = entry.isPriority,
            isInspiration = entry.isInspiration,
            sortOrder = placement.sortOrder,
            linkedApps = entryWithApps.appLinks
                .sortedBy { it.sortOrder }
                .map { link ->
                    LinkedApp(
                        id = link.id,
                        packageName = link.packageName,
                        activityName = link.activityName,
                        userSerialNumber = link.userSerialNumber,
                        cachedLabel = link.cachedLabel,
                        sortOrder = link.sortOrder
                    )
                },
            createdAtEpochMs = entry.createdAtEpochMs,
            updatedAtEpochMs = entry.updatedAtEpochMs
        )
    }
}

data class CanonicalEntryAggregate(
    @Embedded
    val entry: JournalEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val appLinks: List<EntryAppLinkEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val placements: List<EntryPlacementEntity>
) {
    fun toDomain(): BulletEntry {
        val sortedPlacements = placements
            .sortedWith(compareBy<EntryPlacementEntity> { it.sequenceIndex }.thenBy { it.createdAtEpochMs })
            .map { it.toDomain() }
        val activePlacement = sortedPlacements.lastOrNull { it.isActive } ?: sortedPlacements.lastOrNull()
        val fallbackDate = LocalDate.ofEpochDay(0)
        val logDate = activePlacement?.logDate ?: fallbackDate
        val yearMonth = activePlacement?.yearMonth ?: YearMonth.from(logDate)
        return BulletEntry(
            id = entry.id,
            placementId = activePlacement?.id ?: entry.id,
            isActivePlacement = activePlacement?.isActive ?: true,
            logDate = logDate,
            yearMonth = yearMonth,
            logScope = activePlacement?.logScope ?: LogScope.DAILY,
            hasSpecificDay = activePlacement?.hasSpecificDay ?: true,
            collectionId = entry.collectionId,
            type = entry.type,
            status = entry.status,
            canonicalStatus = entry.status,
            content = entry.content,
            details = entry.details,
            eventTimeMinutes = entry.eventTimeMinutes,
            isPriority = entry.isPriority,
            isInspiration = entry.isInspiration,
            sortOrder = activePlacement?.sortOrder ?: 0,
            linkedApps = appLinks
                .sortedBy { it.sortOrder }
                .map { link ->
                    LinkedApp(
                        id = link.id,
                        packageName = link.packageName,
                        activityName = link.activityName,
                        userSerialNumber = link.userSerialNumber,
                        cachedLabel = link.cachedLabel,
                        sortOrder = link.sortOrder
                    )
                },
            placements = sortedPlacements,
            createdAtEpochMs = entry.createdAtEpochMs,
            updatedAtEpochMs = entry.updatedAtEpochMs
        )
    }
}

data class PlacementLineageTuple(
    val placementId: String,
    val entryId: String,
    val logScope: LogScope,
    val logDate: String,
    val yearMonth: String,
    val hasSpecificDay: Boolean,
    val placementStatus: TaskStatus,
    val canonicalStatus: TaskStatus,
    val sequenceIndex: Int,
    val isActive: Boolean
) {
    fun toDomain(): PlacementLineageRecord {
        val date = LocalDate.parse(logDate)
        val ym = yearMonth.takeIf { it.isNotBlank() }?.let(YearMonth::parse) ?: YearMonth.from(date)
        return PlacementLineageRecord(
            placementId = placementId,
            entryId = entryId,
            logScope = logScope,
            logDate = date,
            yearMonth = ym,
            hasSpecificDay = hasSpecificDay,
            placementStatus = placementStatus,
            canonicalStatus = canonicalStatus,
            sequenceIndex = sequenceIndex,
            isActive = isActive
        )
    }
}

fun EntryPlacementEntity.toDomain(): EntryPlacement {
    val date = LocalDate.parse(logDate)
    val ym = yearMonth.takeIf { it.isNotBlank() }?.let(YearMonth::parse) ?: YearMonth.from(date)
    return EntryPlacement(
        id = id,
        entryId = entryId,
        logScope = logScope,
        logDate = date,
        yearMonth = ym,
        hasSpecificDay = hasSpecificDay,
        placementStatus = placementStatus,
        sequenceIndex = sequenceIndex,
        isActive = isActive,
        sortOrder = sortOrder,
        createdAtEpochMs = createdAtEpochMs
    )
}

fun EntryPlacement.toEntity(): EntryPlacementEntity = EntryPlacementEntity(
    id = id,
    entryId = entryId,
    logScope = logScope,
    logDate = logDate.toString(),
    yearMonth = yearMonth.toString(),
    hasSpecificDay = hasSpecificDay,
    placementStatus = placementStatus,
    sequenceIndex = sequenceIndex,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs
)

fun BulletEntry.toCanonicalEntity(): JournalEntryEntity = JournalEntryEntity(
    id = id,
    collectionId = collectionId,
    type = type,
    status = canonicalStatus,
    content = content,
    details = details,
    eventTimeMinutes = eventTimeMinutes,
    isPriority = isPriority,
    isInspiration = isInspiration,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun BulletEntry.toAppLinkEntities(): List<EntryAppLinkEntity> =
    linkedApps.distinctBy { it.appKey }.mapIndexed { index, app ->
        EntryAppLinkEntity(
            id = 0L,
            entryId = id,
            packageName = app.packageName,
            activityName = app.activityName,
            userSerialNumber = app.userSerialNumber,
            cachedLabel = app.cachedLabel,
            sortOrder = index
        )
    }
