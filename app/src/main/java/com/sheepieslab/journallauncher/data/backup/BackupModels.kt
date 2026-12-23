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
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

@Serializable
data class JournalLauncherBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val entries: List<BackupEntry>
) {
    fun toDomainEntries(): List<BulletEntry> {
        if (entries.isEmpty()) return emptyList()
        val hasPlacements = schemaVersion >= 3 || entries.any { it.placements.isNotEmpty() }
        return if (hasPlacements) {
            entries.map { it.toCanonicalDomain() }
        } else {
            collapseLegacyEntriesToCanonical(entries)
        }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 3

        private fun collapseLegacyEntriesToCanonical(rawEntries: List<BackupEntry>): List<BulletEntry> {
            val ordered = rawEntries.sortedWith(compareBy<BackupEntry> { it.createdAtEpochMs }.thenBy { it.id })
            val byId = ordered.associateBy { it.id }
            val childrenByOrigin = ordered
                .filter { it.originEntryId != null }
                .groupBy { it.originEntryId!! }
            val visited = mutableSetOf<String>()
            val chains = mutableListOf<List<BackupEntry>>()

            fun walkChain(root: BackupEntry) {
                val chain = mutableListOf<BackupEntry>()
                var current: BackupEntry? = root
                while (current != null && visited.add(current.id)) {
                    chain.add(current)
                    val nextByTarget = current.targetEntryId?.let { byId[it] }
                        ?.takeIf { it.id !in visited }
                    val nextByOrigin = childrenByOrigin[current.id]
                        ?.firstOrNull { it.id !in visited }
                    current = nextByTarget ?: nextByOrigin
                }
                if (chain.isNotEmpty()) chains.add(chain)
            }

            ordered.forEach { row ->
                if (row.id !in visited) {
                    val rootVisited = mutableSetOf(row.id)
                    var root = row
                    while (true) {
                        val parentId = root.originEntryId ?: break
                        if (parentId in visited || !rootVisited.add(parentId)) break
                        val parent = byId[parentId] ?: break
                        root = parent
                    }
                    walkChain(root)
                }
            }
            ordered.forEach { row ->
                if (row.id !in visited) {
                    chains.add(listOf(row))
                    visited.add(row.id)
                }
            }

            return chains.map { chain ->
                val terminal = chain.last()
                val rawStatus = TaskStatus.valueOf(terminal.status)
                val canonicalStatus = when (rawStatus) {
                    TaskStatus.MIGRATED, TaskStatus.SCHEDULED -> TaskStatus.OPEN
                    else -> rawStatus
                }
                val placements = chain.mapIndexed { idx, node ->
                    val date = LocalDate.parse(node.logDate)
                    val ym = node.yearMonth?.takeIf { it.isNotBlank() }?.let(YearMonth::parse)
                        ?: YearMonth.from(date)
                    val scope = runCatching { LogScope.valueOf(node.logScope) }.getOrDefault(LogScope.DAILY)
                    val isActive = idx == chain.lastIndex
                    val nodeStatus = TaskStatus.valueOf(node.status)
                    val placementStatus = when {
                        isActive -> TaskStatus.OPEN
                        nodeStatus == TaskStatus.SCHEDULED -> TaskStatus.SCHEDULED
                        else -> TaskStatus.MIGRATED
                    }
                    EntryPlacement(
                        id = node.id,
                        entryId = terminal.id,
                        logScope = scope,
                        logDate = date,
                        yearMonth = ym,
                        hasSpecificDay = node.hasSpecificDay,
                        placementStatus = placementStatus,
                        sequenceIndex = idx,
                        isActive = isActive,
                        sortOrder = node.sortOrder,
                        createdAtEpochMs = node.createdAtEpochMs
                    )
                }
                val activePlacement = placements.last()
                val canonicalDetails = terminal.details
                    ?: chain.asReversed().firstNotNullOfOrNull { it.details }
                val chosenLinks = chain.asReversed()
                    .firstOrNull { it.linkedApps.isNotEmpty() }
                    ?.linkedApps
                    .orEmpty()
                    .distinctBy { "${it.packageName}/${it.activityName}/${it.userSerialNumber}" }
                    .mapIndexed { index, app ->
                        LinkedApp(
                            packageName = app.packageName,
                            activityName = app.activityName,
                            userSerialNumber = app.userSerialNumber,
                            cachedLabel = app.cachedLabel,
                            sortOrder = index
                        )
                    }

                BulletEntry(
                    id = terminal.id,
                    placementId = activePlacement.id,
                    isActivePlacement = true,
                    logDate = activePlacement.logDate,
                    yearMonth = activePlacement.yearMonth,
                    logScope = activePlacement.logScope,
                    hasSpecificDay = activePlacement.hasSpecificDay,
                    collectionId = terminal.collectionId,
                    type = BulletType.valueOf(terminal.type),
                    status = canonicalStatus,
                    canonicalStatus = canonicalStatus,
                    content = terminal.content,
                    details = canonicalDetails,
                    eventTimeMinutes = terminal.eventTimeMinutes,
                    isPriority = terminal.isPriority,
                    isInspiration = terminal.isInspiration,
                    sortOrder = activePlacement.sortOrder,
                    linkedApps = chosenLinks,
                    placements = placements,
                    createdAtEpochMs = chain.minOf { it.createdAtEpochMs },
                    updatedAtEpochMs = chain.maxOf { it.updatedAtEpochMs }
                )
            }
        }
    }
}

@Serializable
data class BackupPlacement(
    val id: String,
    val logScope: String = LogScope.DAILY.name,
    val logDate: String,
    val yearMonth: String,
    val hasSpecificDay: Boolean = true,
    val placementStatus: String = TaskStatus.OPEN.name,
    val sequenceIndex: Int = 0,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L
) {
    fun toDomain(entryId: String): EntryPlacement {
        val date = LocalDate.parse(logDate)
        val ym = yearMonth.takeIf { it.isNotBlank() }?.let(YearMonth::parse) ?: YearMonth.from(date)
        return EntryPlacement(
            id = id,
            entryId = entryId,
            logScope = runCatching { LogScope.valueOf(logScope) }.getOrDefault(LogScope.DAILY),
            logDate = date,
            yearMonth = ym,
            hasSpecificDay = hasSpecificDay,
            placementStatus = runCatching { TaskStatus.valueOf(placementStatus) }.getOrDefault(TaskStatus.OPEN),
            sequenceIndex = sequenceIndex,
            isActive = isActive,
            sortOrder = sortOrder,
            createdAtEpochMs = createdAtEpochMs
        )
    }

    companion object {
        fun fromDomain(placement: EntryPlacement): BackupPlacement = BackupPlacement(
            id = placement.id,
            logScope = placement.logScope.name,
            logDate = placement.logDate.toString(),
            yearMonth = placement.yearMonth.toString(),
            hasSpecificDay = placement.hasSpecificDay,
            placementStatus = placement.placementStatus.name,
            sequenceIndex = placement.sequenceIndex,
            isActive = placement.isActive,
            sortOrder = placement.sortOrder,
            createdAtEpochMs = placement.createdAtEpochMs
        )
    }
}

@Serializable
data class BackupEntry(
    val id: String,
    val logDate: String,
    val yearMonth: String? = null,
    val logScope: String = LogScope.DAILY.name,
    val hasSpecificDay: Boolean = true,
    val collectionId: String? = null,
    val type: String,
    val status: String,
    val content: String,
    val details: String? = null,
    val eventTimeMinutes: Int? = null,
    val isPriority: Boolean = false,
    val isInspiration: Boolean = false,
    val sortOrder: Int = 0,
    val originEntryId: String? = null,
    val originScope: String? = null,
    val originDate: String? = null,
    val targetEntryId: String? = null,
    val targetScope: String? = null,
    val targetDate: String? = null,
    val linkedApps: List<BackupLinkedApp> = emptyList(),
    val placements: List<BackupPlacement> = emptyList(),
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain(): BulletEntry = toCanonicalDomain()

    fun toCanonicalDomain(): BulletEntry {
        val domainPlacements = if (placements.isNotEmpty()) {
            placements.map { it.toDomain(id) }
                .sortedWith(compareBy<EntryPlacement> { it.sequenceIndex }.thenBy { it.createdAtEpochMs })
        } else {
            val date = LocalDate.parse(logDate)
            val ym = yearMonth?.takeIf { it.isNotBlank() }?.let(YearMonth::parse) ?: YearMonth.from(date)
            listOf(
                EntryPlacement(
                    id = id,
                    entryId = id,
                    logScope = runCatching { LogScope.valueOf(logScope) }.getOrDefault(LogScope.DAILY),
                    logDate = date,
                    yearMonth = ym,
                    hasSpecificDay = hasSpecificDay,
                    placementStatus = TaskStatus.OPEN,
                    sequenceIndex = 0,
                    isActive = true,
                    sortOrder = sortOrder,
                    createdAtEpochMs = createdAtEpochMs
                )
            )
        }
        val active = domainPlacements.lastOrNull { it.isActive } ?: domainPlacements.last()
        val parsedStatus = TaskStatus.valueOf(status)
        val canonicalStatus = when (parsedStatus) {
            TaskStatus.MIGRATED, TaskStatus.SCHEDULED -> TaskStatus.OPEN
            else -> parsedStatus
        }

        return BulletEntry(
            id = id,
            placementId = active.id,
            isActivePlacement = true,
            logDate = active.logDate,
            yearMonth = active.yearMonth,
            logScope = active.logScope,
            hasSpecificDay = active.hasSpecificDay,
            collectionId = collectionId,
            type = BulletType.valueOf(type),
            status = canonicalStatus,
            canonicalStatus = canonicalStatus,
            content = content,
            details = details,
            eventTimeMinutes = eventTimeMinutes,
            isPriority = isPriority,
            isInspiration = isInspiration,
            sortOrder = active.sortOrder,
            linkedApps = linkedApps.distinctBy {
                "${it.packageName}/${it.activityName}/${it.userSerialNumber}"
            }.mapIndexed { index, app ->
                LinkedApp(
                    packageName = app.packageName,
                    activityName = app.activityName,
                    userSerialNumber = app.userSerialNumber,
                    cachedLabel = app.cachedLabel,
                    sortOrder = index
                )
            },
            placements = domainPlacements,
            createdAtEpochMs = createdAtEpochMs,
            updatedAtEpochMs = updatedAtEpochMs
        )
    }

    companion object {
        fun fromDomain(entry: BulletEntry): BackupEntry {
            val domainPlacements = if (entry.placements.isNotEmpty()) {
                entry.placements
            } else {
                listOf(
                    EntryPlacement(
                        id = entry.placementId,
                        entryId = entry.id,
                        logScope = entry.logScope,
                        logDate = entry.logDate,
                        yearMonth = entry.yearMonth,
                        hasSpecificDay = entry.hasSpecificDay,
                        placementStatus = if (entry.isActivePlacement) TaskStatus.OPEN else entry.status,
                        sequenceIndex = 0,
                        isActive = entry.isActivePlacement,
                        sortOrder = entry.sortOrder,
                        createdAtEpochMs = entry.createdAtEpochMs
                    )
                )
            }
            val active = domainPlacements.lastOrNull { it.isActive } ?: domainPlacements.last()
            return BackupEntry(
                id = entry.id,
                logDate = active.logDate.toString(),
                yearMonth = active.yearMonth.toString(),
                logScope = active.logScope.name,
                hasSpecificDay = active.hasSpecificDay,
                collectionId = entry.collectionId,
                type = entry.type.name,
                status = entry.canonicalStatus.name,
                content = entry.content,
                details = entry.details,
                eventTimeMinutes = entry.eventTimeMinutes,
                isPriority = entry.isPriority,
                isInspiration = entry.isInspiration,
                sortOrder = active.sortOrder,
                linkedApps = entry.linkedApps.map { app ->
                    BackupLinkedApp(
                        packageName = app.packageName,
                        activityName = app.activityName,
                        userSerialNumber = app.userSerialNumber,
                        cachedLabel = app.cachedLabel
                    )
                },
                placements = domainPlacements.map(BackupPlacement::fromDomain),
                createdAtEpochMs = entry.createdAtEpochMs,
                updatedAtEpochMs = entry.updatedAtEpochMs
            )
        }
    }
}

@Serializable
data class BackupLinkedApp(
    val packageName: String,
    val activityName: String,
    val userSerialNumber: Long,
    val cachedLabel: String
)
