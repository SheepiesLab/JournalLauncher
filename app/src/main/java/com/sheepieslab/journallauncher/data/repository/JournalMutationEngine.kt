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

import com.sheepieslab.journallauncher.data.local.dao.JournalWriteDao
import com.sheepieslab.journallauncher.data.local.entity.EntryAppLinkEntity
import com.sheepieslab.journallauncher.data.local.entity.EntryPlacementEntity
import com.sheepieslab.journallauncher.data.local.entity.JournalEntryEntity
import com.sheepieslab.journallauncher.data.local.entity.toAppLinkEntities
import com.sheepieslab.journallauncher.data.local.entity.toCanonicalEntity
import com.sheepieslab.journallauncher.data.local.entity.toDomain
import com.sheepieslab.journallauncher.data.local.entity.toEntity
import com.sheepieslab.journallauncher.domain.markdown.MarkdownChecklistMutator
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.MovePlacementResult
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.CompletableDeferred
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

interface TransactionRunner {
    fun <R> runInTransaction(block: () -> R): R
}

interface JournalCommandHandler {
    fun <R> execute(command: JournalCommand<R>): R
}

/**
 * Serializes all [JournalCommand] executions onto a single dedicated daemon OS thread backed
 * by an unbounded FIFO [LinkedBlockingQueue].
 */
class SingleThreadJournalCommandQueue(
    private val threadName: String = DEFAULT_THREAD_NAME,
    handlerFactory: (assertWriterThread: () -> Unit) -> JournalCommandHandler
) : JournalCommandDispatcher, AutoCloseable {

    private sealed interface QueueItem {
        class Task<R>(
            val command: JournalCommand<R>,
            val deferred: CompletableDeferred<R>
        ) : QueueItem

        data object PoisonPill : QueueItem
    }

    private val queue = LinkedBlockingQueue<QueueItem>()
    private val closed = AtomicBoolean(false)
    private val closeLock = Any()

    private val writerThread = Thread(::runLoop, threadName).apply {
        isDaemon = true
    }

    private val handler: JournalCommandHandler = handlerFactory(::assertWriterThread)

    init {
        writerThread.start()
    }

    @Suppress("DEPRECATION")
    val writerThreadId: Long
        get() = writerThread.id

    val isWriterThread: Boolean
        get() = Thread.currentThread() === writerThread

    internal fun assertWriterThread() {
        check(Thread.currentThread() === writerThread) {
            "Journal mutation attempted off dedicated writer thread '$threadName' " +
                "(actual='${Thread.currentThread().name}')."
        }
    }

    override suspend fun <R> dispatch(command: JournalCommand<R>): R {
        val deferred = CompletableDeferred<R>()
        val task = QueueItem.Task(command, deferred)
        synchronized(closeLock) {
            if (closed.get()) {
                throw IllegalStateException("Journal command queue '$threadName' is closed.")
            }
            queue.offer(task)
        }
        return deferred.await()
    }

    private fun runLoop() {
        while (true) {
            val item = try {
                queue.take()
            } catch (_: InterruptedException) {
                if (closed.get()) break else continue
            }
            when (item) {
                QueueItem.PoisonPill -> break
                is QueueItem.Task<*> -> executeTask(item)
            }
        }
    }

    private fun <R> executeTask(task: QueueItem.Task<R>) {
        if (task.deferred.isCancelled) return
        try {
            val result = handler.execute(task.command)
            task.deferred.complete(result)
        } catch (t: Throwable) {
            task.deferred.completeExceptionally(t)
        }
    }

    override fun close() {
        synchronized(closeLock) {
            if (!closed.compareAndSet(false, true)) return
            queue.offer(QueueItem.PoisonPill)
        }
        if (Thread.currentThread() !== writerThread) {
            writerThread.join()
        }
    }

    companion object {
        const val DEFAULT_THREAD_NAME = "journal-mutation-writer"
    }
}

/**
 * Executes journal mutations synchronously on the dedicated writer thread inside atomic SQLite
 * transactions. Every entry point enforces [assertWriterThread].
 */
class RoomJournalCommandHandler(
    private val dao: JournalWriteDao,
    private val transactionRunner: TransactionRunner,
    private val assertWriterThread: () -> Unit,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : JournalCommandHandler {

    @Suppress("UNCHECKED_CAST")
    override fun <R> execute(command: JournalCommand<R>): R {
        assertWriterThread()
        return transactionRunner.runInTransaction {
            when (command) {
                is JournalCommand.AddEntry -> handleAddEntry(command)
                is JournalCommand.UpdateEntry -> handleUpdateEntry(command)
                is JournalCommand.PatchEntry -> handlePatchEntry(command)
                is JournalCommand.UpdateDetails -> handleUpdateDetails(command)
                is JournalCommand.ToggleChecklistItem -> handleToggleChecklistItem(command)
                is JournalCommand.ToggleChecklistBySelector -> handleToggleChecklistBySelector(command)
                is JournalCommand.ToggleTaskCompletion -> handleToggleTaskCompletion(command)
                is JournalCommand.SetEntryStatus -> handleSetEntryStatus(command)
                is JournalCommand.TogglePriority -> handleTogglePriority(command)
                is JournalCommand.ToggleInspiration -> handleToggleInspiration(command)
                is JournalCommand.MoveEntry -> moveEntryInternal(
                    entryId = command.entryId,
                    destination = command.destination,
                    mode = command.mode
                )
                is JournalCommand.MoveEntries -> command.moves.mapNotNull { spec ->
                    moveEntryInternal(
                        entryId = spec.entryId,
                        destination = spec.destination,
                        mode = spec.mode
                    )
                }
                is JournalCommand.MigrateOpenDailyTasksBeforeDate ->
                    handleMigrateOpenDailyTasksBeforeDate(command)
                is JournalCommand.UndoMove -> undoMoveInternal(command.result)
                is JournalCommand.UndoMoves -> command.results.asReversed().forEach(::undoMoveInternal)
                is JournalCommand.UpdateLinkedApps -> handleUpdateLinkedApps(command)
                is JournalCommand.DeleteEntry -> handleDeleteEntry(command)
                is JournalCommand.RestoreEntry -> handleRestoreEntry(command)
                is JournalCommand.RemoveHistoricalPlacement -> handleRemoveHistoricalPlacement(command)
                is JournalCommand.RestorePlacement -> dao.upsertPlacement(command.placement.toEntity())
                is JournalCommand.RestoreBackup -> handleRestoreBackup(command)
            } as R
        }
    }

    private fun handleAddEntry(command: JournalCommand.AddEntry): BulletEntry {
        val now = clockMs()
        val entryId = idGenerator()
        val placementId = idGenerator()
        val nextSortOrder = dao.getNextSortOrderSync(
            scope = command.logScope,
            yearMonth = command.yearMonth.toString(),
            date = command.logDate.toString()
        )
        val cleanedDetails = command.details?.trimEnd()?.takeIf { it.isNotBlank() }
        val effectiveApps = command.linkedApps.distinctBy { it.appKey }.mapIndexed { idx, app ->
            app.copy(sortOrder = idx)
        }
        val placement = EntryPlacement(
            id = placementId,
            entryId = entryId,
            logScope = command.logScope,
            logDate = command.logDate,
            yearMonth = command.yearMonth,
            hasSpecificDay = command.hasSpecificDay,
            placementStatus = TaskStatus.OPEN,
            sequenceIndex = 0,
            isActive = true,
            sortOrder = nextSortOrder,
            createdAtEpochMs = now
        )
        val entry = BulletEntry(
            id = entryId,
            placementId = placementId,
            isActivePlacement = true,
            logDate = command.logDate,
            yearMonth = command.yearMonth,
            logScope = command.logScope,
            hasSpecificDay = command.hasSpecificDay,
            collectionId = command.collectionId,
            type = command.type,
            status = TaskStatus.OPEN,
            canonicalStatus = TaskStatus.OPEN,
            content = command.content.trim(),
            details = cleanedDetails,
            eventTimeMinutes = if (command.type == BulletType.EVENT) command.eventTimeMinutes else null,
            isPriority = command.isPriority,
            isInspiration = command.isInspiration,
            sortOrder = nextSortOrder,
            linkedApps = effectiveApps,
            placements = listOf(placement),
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        dao.upsertCanonicalAggregate(
            entry = entry.toCanonicalEntity(),
            placements = listOf(placement.toEntity()),
            links = entry.toAppLinkEntities()
        )
        return entry
    }

    private fun handleUpdateEntry(command: JournalCommand.UpdateEntry) {
        updateEntryInternal(command.entry)
    }

    private fun updateEntryInternal(entry: BulletEntry) {
        val now = clockMs()
        val existingCanonical = dao.getCanonicalAggregateByIdSync(entry.id)?.entry
        val updatedCanonical = JournalEntryEntity(
            id = entry.id,
            collectionId = entry.collectionId,
            type = entry.type,
            status = normalizeCanonicalStatus(entry.canonicalStatus),
            content = entry.content.trim(),
            details = entry.details?.trimEnd()?.takeIf { it.isNotBlank() },
            eventTimeMinutes = if (entry.type == BulletType.EVENT) entry.eventTimeMinutes else null,
            isPriority = entry.isPriority,
            isInspiration = entry.isInspiration,
            createdAtEpochMs = existingCanonical?.createdAtEpochMs ?: entry.createdAtEpochMs,
            updatedAtEpochMs = now
        )
        val existingPlacement = dao.getPlacementEntityByIdSync(entry.placementId)
        if (existingPlacement != null) {
            val updatedPlacement = existingPlacement.copy(
                logScope = entry.logScope,
                logDate = entry.logDate.toString(),
                yearMonth = entry.yearMonth.toString(),
                hasSpecificDay = entry.hasSpecificDay
            )
            dao.updateCanonicalEntryAndPlacement(
                entry = updatedCanonical,
                placement = updatedPlacement,
                links = entry.toAppLinkEntities()
            )
        } else {
            val active = dao.getActivePlacementWithEntrySync(entry.id)?.placement
            if (active != null) {
                dao.updateCanonicalEntryAndPlacement(
                    entry = updatedCanonical,
                    placement = active,
                    links = entry.toAppLinkEntities()
                )
            }
        }
    }

    private fun handlePatchEntry(command: JournalCommand.PatchEntry): PatchEntryResult {
        val trimmedId = command.entryId.trim()
        if (command.content != null && command.content.trim().isEmpty()) {
            return PatchEntryResult.InvalidArgument("content must not be blank.")
        }
        val existing = dao.getCanonicalAggregateByIdSync(trimmedId)
            ?.takeIf { it.placements.isNotEmpty() }
            ?.toDomain()
            ?: return PatchEntryResult.NotFound

        if (command.updateEventTime && command.eventTimeMinutes != null && existing.type != BulletType.EVENT) {
            return PatchEntryResult.InvalidArgument("eventTime can only be set on EVENT entries.")
        }

        val updated = existing.copy(
            content = command.content?.trim() ?: existing.content,
            details = if (command.updateDetails) {
                command.details?.trimEnd()?.takeIf { it.isNotBlank() }
            } else {
                existing.details
            },
            eventTimeMinutes = if (command.updateEventTime) {
                command.eventTimeMinutes
            } else {
                existing.eventTimeMinutes
            },
            isPriority = command.isPriority ?: existing.isPriority,
            isInspiration = command.isInspiration ?: existing.isInspiration
        )
        updateEntryInternal(updated)
        val refreshed = dao.getCanonicalAggregateByIdSync(trimmedId)
            ?.takeIf { it.placements.isNotEmpty() }
            ?.toDomain()
            ?: return PatchEntryResult.NotFound
        return PatchEntryResult.Updated(refreshed)
    }

    private fun handleUpdateDetails(command: JournalCommand.UpdateDetails): BulletEntry? {
        val cleaned = command.details?.trimEnd()?.takeIf { it.isNotBlank() }
        dao.updateEntryDetails(command.entryId, cleaned, clockMs())
        return dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain()
    }

    private fun handleToggleChecklistItem(
        command: JournalCommand.ToggleChecklistItem
    ): ChecklistToggleResult? {
        val current = dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain() ?: return null
        val currentDetails = current.details.orEmpty()
        val result = MarkdownChecklistMutator.toggleChecklistItem(currentDetails, command.lineIndex)
        val changed = result.updatedMarkdown != currentDetails
        val entry = if (changed) {
            val cleaned = result.updatedMarkdown.trimEnd().takeIf { it.isNotBlank() }
            dao.updateEntryDetails(current.id, cleaned, clockMs())
            dao.getActivePlacementWithEntrySync(current.id)?.toDomain() ?: current
        } else {
            current
        }
        return ChecklistToggleResult(
            entry = entry,
            changed = changed,
            justCompletedAll = changed && result.justCompletedAll,
            newSummary = result.newSummary
        )
    }

    private fun handleToggleChecklistBySelector(
        command: JournalCommand.ToggleChecklistBySelector
    ): ToggleChecklistSelectorResult {
        val trimmedId = command.entryId.trim()
        val existing = dao.getCanonicalAggregateByIdSync(trimmedId)
            ?.takeIf { it.placements.isNotEmpty() }
            ?.toDomain()
            ?: return ToggleChecklistSelectorResult.NotFound("No journal entry found with ID '$trimmedId'.")

        val details = existing.details.orEmpty()
        val items = MarkdownParser.parse(details).checklistItems
        if (items.isEmpty()) {
            return ToggleChecklistSelectorResult.NotFound(
                "Journal entry '$trimmedId' does not have any checklist items."
            )
        }

        val target = if (command.lineIndex != null) {
            items.firstOrNull { it.lineIndex == command.lineIndex }
                ?: return ToggleChecklistSelectorResult.InvalidArgument(
                    "Line index ${command.lineIndex} is not a checklist item in entry '$trimmedId'."
                )
        } else {
            val query = command.itemText?.trim()?.takeIf { it.isNotEmpty() }
                ?: return ToggleChecklistSelectorResult.InvalidArgument(
                    "Either lineIndex or non-blank itemText must be provided."
                )
            val exactMatches = items.filter { it.rawText.trim().equals(query, ignoreCase = true) }
            val candidates = if (exactMatches.isNotEmpty()) {
                exactMatches
            } else {
                items.filter { it.rawText.contains(query, ignoreCase = true) }
            }
            when (candidates.size) {
                0 -> return ToggleChecklistSelectorResult.NotFound(
                    "No checklist item matching '$query' found in entry '$trimmedId'."
                )
                1 -> candidates.single()
                else -> return ToggleChecklistSelectorResult.InvalidArgument(
                    "Multiple checklist items match '$query'; specify lineIndex to disambiguate."
                )
            }
        }

        val updatedEntry = if (command.checked == null || target.checked != command.checked) {
            val updatedMarkdown = MarkdownChecklistMutator
                .toggleChecklistItem(details, target.lineIndex)
                .updatedMarkdown
            val cleaned = updatedMarkdown.trimEnd().takeIf { it.isNotBlank() }
            dao.updateEntryDetails(trimmedId, cleaned, clockMs())
            dao.getCanonicalAggregateByIdSync(trimmedId)
                ?.takeIf { it.placements.isNotEmpty() }
                ?.toDomain()
                ?: return ToggleChecklistSelectorResult.NotFound(
                    "No journal entry found with ID '$trimmedId'."
                )
        } else {
            existing
        }
        return ToggleChecklistSelectorResult.Updated(updatedEntry)
    }

    private fun handleToggleTaskCompletion(command: JournalCommand.ToggleTaskCompletion): BulletEntry? {
        val existing = dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain() ?: return null
        val newStatus = when (existing.canonicalStatus) {
            TaskStatus.COMPLETED, TaskStatus.CANCELLED -> TaskStatus.OPEN
            else -> TaskStatus.COMPLETED
        }
        dao.updateEntryStatus(command.entryId, newStatus, clockMs())
        return existing
    }

    private fun handleSetEntryStatus(command: JournalCommand.SetEntryStatus): BulletEntry? {
        val existing = dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain() ?: return null
        dao.updateEntryStatus(command.entryId, normalizeCanonicalStatus(command.status), clockMs())
        return existing
    }

    private fun handleTogglePriority(command: JournalCommand.TogglePriority): BulletEntry? {
        val existing = dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain() ?: return null
        dao.updateEntryPriority(command.entryId, !existing.isPriority, clockMs())
        return existing
    }

    private fun handleToggleInspiration(command: JournalCommand.ToggleInspiration): BulletEntry? {
        val existing = dao.getActivePlacementWithEntrySync(command.entryId)?.toDomain() ?: return null
        dao.updateEntryInspiration(command.entryId, !existing.isInspiration, clockMs())
        return existing
    }

    private fun moveEntryInternal(
        entryId: String,
        destination: MoveDestination,
        mode: MoveMode
    ): MovePlacementResult? {
        val activeEntity = dao.getActivePlacementWithEntrySync(entryId)?.placement ?: return null
        val destDateStr = destination.logDate.toString()
        val destYmStr = destination.yearMonth.toString()
        if (activeEntity.logScope == destination.scope &&
            activeEntity.logDate == destDateStr &&
            activeEntity.yearMonth == destYmStr &&
            activeEntity.hasSpecificDay == destination.hasSpecificDay
        ) {
            return null
        }

        val now = clockMs()
        val maxSeq = dao.getMaxSequenceIndexSync(entryId) ?: activeEntity.sequenceIndex
        val nextSort = dao.getNextSortOrderSync(destination.scope, destYmStr, destDateStr)

        val previousUpdated = activeEntity.copy(
            isActive = false,
            placementStatus = mode.toSourceStatus()
        )
        val newPlacement = EntryPlacementEntity(
            id = idGenerator(),
            entryId = entryId,
            logScope = destination.scope,
            logDate = destDateStr,
            yearMonth = destYmStr,
            hasSpecificDay = destination.hasSpecificDay,
            placementStatus = TaskStatus.OPEN,
            sequenceIndex = maxSeq + 1,
            isActive = true,
            sortOrder = nextSort,
            createdAtEpochMs = now
        )
        dao.movePlacementTransaction(
            previousUpdated = previousUpdated,
            newPlacement = newPlacement,
            entryId = entryId,
            updatedAtEpochMs = now
        )
        return MovePlacementResult(
            entryId = entryId,
            previousActive = activeEntity.toDomain(),
            newActive = newPlacement.toDomain()
        )
    }

    private fun handleMigrateOpenDailyTasksBeforeDate(
        command: JournalCommand.MigrateOpenDailyTasksBeforeDate
    ): List<MovePlacementResult> {
        val openPlacements = dao.getOpenDailyTaskPlacementsBeforeDateSync(command.targetDate.toString())
        val destination = MoveDestination.Daily(command.targetDate)
        return openPlacements.mapNotNull { placement ->
            moveEntryInternal(
                entryId = placement.entryId,
                destination = destination,
                mode = MoveMode.MIGRATE
            )
        }
    }

    private fun undoMoveInternal(result: MovePlacementResult) {
        dao.undoMovePlacementTransaction(
            newPlacementId = result.newActive.id,
            restoredPrevious = result.previousActive.copy(
                isActive = true,
                placementStatus = TaskStatus.OPEN
            ).toEntity(),
            entryId = result.entryId,
            updatedAtEpochMs = clockMs()
        )
    }

    private fun handleUpdateLinkedApps(command: JournalCommand.UpdateLinkedApps) {
        val distinct = command.apps.distinctBy { it.appKey }
        val linkEntities = distinct.mapIndexed { index, app ->
            EntryAppLinkEntity(
                id = 0L,
                entryId = command.entryId,
                packageName = app.packageName,
                activityName = app.activityName,
                userSerialNumber = app.userSerialNumber,
                cachedLabel = app.cachedLabel,
                sortOrder = index
            )
        }
        dao.replaceAppLinksForEntry(command.entryId, linkEntities, clockMs())
    }

    private fun handleDeleteEntry(command: JournalCommand.DeleteEntry): BulletEntry? {
        val snapshot = dao.getCanonicalAggregateByIdSync(command.entryId)?.toDomain() ?: return null
        dao.deleteEntryById(command.entryId)
        return snapshot
    }

    private fun handleRestoreEntry(command: JournalCommand.RestoreEntry) {
        val entry = command.entry
        dao.upsertCanonicalAggregate(
            entry = entry.copy(canonicalStatus = normalizeCanonicalStatus(entry.canonicalStatus)).toCanonicalEntity(),
            placements = entry.toPlacementEntitiesForRestore(preserveHistoricalStatus = true),
            links = entry.toAppLinkEntities()
        )
    }

    private fun handleRemoveHistoricalPlacement(
        command: JournalCommand.RemoveHistoricalPlacement
    ): EntryPlacement? {
        val entity = dao.getPlacementEntityByIdSync(command.placementId) ?: return null
        if (entity.isActive) return null
        dao.deletePlacementById(command.placementId)
        return entity.toDomain()
    }

    private fun handleRestoreBackup(command: JournalCommand.RestoreBackup) {
        val entries = command.entries
        val canonicalEntities = entries.map {
            it.copy(canonicalStatus = normalizeCanonicalStatus(it.canonicalStatus)).toCanonicalEntity()
        }
        val placementsByEntryId = entries.associate { entry ->
            entry.id to entry.toPlacementEntitiesForRestore(preserveHistoricalStatus = false)
        }
        val linksByEntryId = entries.associate { it.id to it.toAppLinkEntities() }
        if (command.replaceExisting) {
            dao.replaceAllCanonical(canonicalEntities, placementsByEntryId, linksByEntryId)
        } else {
            dao.mergeAllCanonical(canonicalEntities, placementsByEntryId, linksByEntryId)
        }
    }

    private fun BulletEntry.toPlacementEntitiesForRestore(
        preserveHistoricalStatus: Boolean
    ): List<EntryPlacementEntity> = if (placements.isNotEmpty()) {
        placements.map { it.toEntity() }
    } else {
        val active = if (preserveHistoricalStatus) isActivePlacement else true
        listOf(
            EntryPlacementEntity(
                id = placementId,
                entryId = id,
                logScope = logScope,
                logDate = logDate.toString(),
                yearMonth = yearMonth.toString(),
                hasSpecificDay = hasSpecificDay,
                placementStatus = if (active) TaskStatus.OPEN else status,
                sequenceIndex = 0,
                isActive = active,
                sortOrder = sortOrder,
                createdAtEpochMs = createdAtEpochMs
            )
        )
    }

    private fun normalizeCanonicalStatus(status: TaskStatus): TaskStatus = when (status) {
        TaskStatus.MIGRATED, TaskStatus.SCHEDULED -> TaskStatus.OPEN
        else -> status
    }
}
