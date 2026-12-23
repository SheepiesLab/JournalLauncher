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

package com.sheepieslab.journallauncher.data.repository

import com.sheepieslab.journallauncher.data.local.dao.JournalReadDao
import com.sheepieslab.journallauncher.data.local.entity.toDomain
import com.sheepieslab.journallauncher.domain.markdown.ChecklistSummary
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.MovePlacementResult
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

/**
 * Read-only CQRS query surface for journal entries and placement lineage.
 * Callers cannot perform mutations through this interface.
 */
interface JournalQueryRepository {
    fun observeEntriesForDate(date: LocalDate): Flow<List<BulletEntry>>
    fun observeEntriesForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<BulletEntry>>
    fun observeCarryOverTasks(today: LocalDate): Flow<List<BulletEntry>>
    fun observeMonthlyEntries(yearMonth: YearMonth): Flow<List<BulletEntry>>
    fun observeDailyEntriesForMonth(yearMonth: YearMonth): Flow<List<BulletEntry>>
    fun observeFutureEntries(): Flow<List<BulletEntry>>
    fun observeOpenFutureEntriesUpToMonth(yearMonth: YearMonth): Flow<List<BulletEntry>>
    fun observeOpenMonthlyTasksBefore(yearMonth: YearMonth): Flow<List<BulletEntry>>
    fun observeLineageRecords(): Flow<List<PlacementLineageRecord>>
    fun searchEntries(query: String): Flow<List<BulletEntry>>

    suspend fun getPlacementById(placementId: String): BulletEntry?
    suspend fun getEntryById(entryId: String): BulletEntry?
    suspend fun getAllEntries(): List<BulletEntry>
}

class RoomJournalQueryRepository(
    private val dao: JournalReadDao
) : JournalQueryRepository {

    override fun observeEntriesForDate(date: LocalDate): Flow<List<BulletEntry>> =
        dao.observeEntriesForDate(date.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeEntriesForDateRange(startDate: LocalDate, endDate: LocalDate): Flow<List<BulletEntry>> =
        dao.observeEntriesForDateRange(startDate.toString(), endDate.toString())
            .map { list -> list.map { it.toDomain() } }

    override fun observeCarryOverTasks(today: LocalDate): Flow<List<BulletEntry>> =
        dao.observeOpenTasksBeforeDate(today.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeMonthlyEntries(yearMonth: YearMonth): Flow<List<BulletEntry>> =
        dao.observeMonthlyEntries(yearMonth.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeDailyEntriesForMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
        dao.observeDailyEntriesForMonth(yearMonth.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeFutureEntries(): Flow<List<BulletEntry>> =
        dao.observeFutureEntries().map { list -> list.map { it.toDomain() } }

    override fun observeOpenFutureEntriesUpToMonth(yearMonth: YearMonth): Flow<List<BulletEntry>> =
        dao.observeOpenFutureEntriesUpToMonth(yearMonth.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeOpenMonthlyTasksBefore(yearMonth: YearMonth): Flow<List<BulletEntry>> =
        dao.observeOpenMonthlyTasksBefore(yearMonth.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeLineageRecords(): Flow<List<PlacementLineageRecord>> =
        dao.observeLineageRecords().map { list -> list.map { it.toDomain() } }

    override fun searchEntries(query: String): Flow<List<BulletEntry>> =
        dao.searchEntries(query.trim()).map { list -> list.map { it.toDomain() } }

    override suspend fun getPlacementById(placementId: String): BulletEntry? =
        dao.getPlacementWithEntryById(placementId)?.toDomain()

    override suspend fun getEntryById(entryId: String): BulletEntry? =
        dao.getCanonicalAggregateById(entryId)
            ?.takeIf { it.placements.isNotEmpty() }
            ?.toDomain()

    override suspend fun getAllEntries(): List<BulletEntry> =
        dao.getAllCanonicalAggregates().map { it.toDomain() }
}

data class MoveEntrySpec(
    val entryId: String,
    val destination: MoveDestination,
    val mode: MoveMode
)

data class ChecklistToggleResult(
    val entry: BulletEntry,
    val changed: Boolean,
    val justCompletedAll: Boolean,
    val newSummary: ChecklistSummary
)

sealed interface PatchEntryResult {
    data class Updated(val entry: BulletEntry) : PatchEntryResult
    data object NotFound : PatchEntryResult
    data class InvalidArgument(val message: String) : PatchEntryResult
}

sealed interface ToggleChecklistSelectorResult {
    data class Updated(val entry: BulletEntry) : ToggleChecklistSelectorResult
    data class NotFound(val message: String) : ToggleChecklistSelectorResult
    data class InvalidArgument(val message: String) : ToggleChecklistSelectorResult
}

/**
 * Exhaustive set of state-mutating journal commands routed through the single writer thread.
 */
sealed interface JournalCommand<R> {
    data class AddEntry(
        val logDate: LocalDate,
        val type: BulletType,
        val content: String,
        val details: String? = null,
        val eventTimeMinutes: Int? = null,
        val isPriority: Boolean = false,
        val isInspiration: Boolean = false,
        val linkedApps: List<LinkedApp> = emptyList(),
        val logScope: LogScope = LogScope.DAILY,
        val yearMonth: YearMonth = YearMonth.from(logDate),
        val hasSpecificDay: Boolean = true,
        val collectionId: String? = null
    ) : JournalCommand<BulletEntry>

    data class UpdateEntry(val entry: BulletEntry) : JournalCommand<Unit>

    data class PatchEntry(
        val entryId: String,
        val content: String? = null,
        val updateDetails: Boolean = false,
        val details: String? = null,
        val updateEventTime: Boolean = false,
        val eventTimeMinutes: Int? = null,
        val isPriority: Boolean? = null,
        val isInspiration: Boolean? = null
    ) : JournalCommand<PatchEntryResult>

    data class UpdateDetails(
        val entryId: String,
        val details: String?
    ) : JournalCommand<BulletEntry?>

    data class ToggleChecklistItem(
        val entryId: String,
        val lineIndex: Int
    ) : JournalCommand<ChecklistToggleResult?>

    data class ToggleChecklistBySelector(
        val entryId: String,
        val lineIndex: Int? = null,
        val itemText: String? = null,
        val checked: Boolean? = null
    ) : JournalCommand<ToggleChecklistSelectorResult>

    data class ToggleTaskCompletion(val entryId: String) : JournalCommand<BulletEntry?>

    data class SetEntryStatus(
        val entryId: String,
        val status: TaskStatus
    ) : JournalCommand<BulletEntry?>

    data class TogglePriority(val entryId: String) : JournalCommand<BulletEntry?>

    data class ToggleInspiration(val entryId: String) : JournalCommand<BulletEntry?>

    data class MoveEntry(
        val entryId: String,
        val destination: MoveDestination,
        val mode: MoveMode
    ) : JournalCommand<MovePlacementResult?>

    data class MoveEntries(val moves: List<MoveEntrySpec>) : JournalCommand<List<MovePlacementResult>>

    data class MigrateOpenDailyTasksBeforeDate(
        val targetDate: LocalDate
    ) : JournalCommand<List<MovePlacementResult>>

    data class UndoMove(val result: MovePlacementResult) : JournalCommand<Unit>

    data class UndoMoves(val results: List<MovePlacementResult>) : JournalCommand<Unit>

    data class UpdateLinkedApps(
        val entryId: String,
        val apps: List<LinkedApp>
    ) : JournalCommand<Unit>

    data class DeleteEntry(val entryId: String) : JournalCommand<BulletEntry?>

    data class RestoreEntry(val entry: BulletEntry) : JournalCommand<Unit>

    data class RemoveHistoricalPlacement(val placementId: String) : JournalCommand<EntryPlacement?>

    data class RestorePlacement(val placement: EntryPlacement) : JournalCommand<Unit>

    data class RestoreBackup(
        val entries: List<BulletEntry>,
        val replaceExisting: Boolean
    ) : JournalCommand<Unit>
}

/**
 * Write-only CQRS command surface. All mutations must be dispatched through this interface.
 */
interface JournalCommandDispatcher {
    suspend fun <R> dispatch(command: JournalCommand<R>): R
}
