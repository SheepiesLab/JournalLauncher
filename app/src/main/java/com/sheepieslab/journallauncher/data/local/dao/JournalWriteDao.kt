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

package com.sheepieslab.journallauncher.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.sheepieslab.journallauncher.data.local.entity.CanonicalEntryAggregate
import com.sheepieslab.journallauncher.data.local.entity.EntryAppLinkEntity
import com.sheepieslab.journallauncher.data.local.entity.EntryPlacementEntity
import com.sheepieslab.journallauncher.data.local.entity.JournalEntryEntity
import com.sheepieslab.journallauncher.data.local.entity.PlacementWithEntryAndApps
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus

/**
 * Synchronous-only DAO reserved strictly for the dedicated journal mutation writer thread.
 * Methods are intentionally non-suspend so Room executes them directly on the caller thread
 * inside `JournalLauncherDatabase.runInTransaction` without hopping to Room's executors.
 */
@Dao
interface JournalWriteDao {

    @Transaction
    @Query(
        """
        SELECT * FROM entry_placements
        WHERE entryId = :entryId
        ORDER BY isActive DESC, sequenceIndex DESC
        LIMIT 1
        """
    )
    fun getActivePlacementWithEntrySync(entryId: String): PlacementWithEntryAndApps?

    @Query("SELECT * FROM entry_placements WHERE id = :placementId LIMIT 1")
    fun getPlacementEntityByIdSync(placementId: String): EntryPlacementEntity?

    @Transaction
    @Query("SELECT * FROM journal_entries WHERE id = :entryId LIMIT 1")
    fun getCanonicalAggregateByIdSync(entryId: String): CanonicalEntryAggregate?

    @Query(
        """
        SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM entry_placements
        WHERE logScope = :scope AND yearMonth = :yearMonth AND logDate = :date
        """
    )
    fun getNextSortOrderSync(scope: LogScope, yearMonth: String, date: String): Int

    @Query("SELECT MAX(sequenceIndex) FROM entry_placements WHERE entryId = :entryId")
    fun getMaxSequenceIndexSync(entryId: String): Int?

    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        WHERE p.isActive = 1
          AND p.logScope = 'DAILY'
          AND p.logDate < :targetDate
          AND e.type = 'TASK'
          AND e.status = 'OPEN'
        ORDER BY p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun getOpenDailyTaskPlacementsBeforeDateSync(targetDate: String): List<EntryPlacementEntity>

    @Upsert
    fun upsertEntry(entry: JournalEntryEntity)

    @Upsert
    fun upsertPlacement(placement: EntryPlacementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertPlacements(placements: List<EntryPlacementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAppLinks(links: List<EntryAppLinkEntity>)

    @Query("UPDATE journal_entries SET details = :details, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :entryId")
    fun updateEntryDetails(entryId: String, details: String?, updatedAtEpochMs: Long)

    @Query("UPDATE journal_entries SET status = :status, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :entryId")
    fun updateEntryStatus(entryId: String, status: TaskStatus, updatedAtEpochMs: Long)

    @Query("UPDATE journal_entries SET isPriority = :isPriority, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :entryId")
    fun updateEntryPriority(entryId: String, isPriority: Boolean, updatedAtEpochMs: Long)

    @Query("UPDATE journal_entries SET isInspiration = :isInspiration, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :entryId")
    fun updateEntryInspiration(entryId: String, isInspiration: Boolean, updatedAtEpochMs: Long)

    @Query("UPDATE journal_entries SET updatedAtEpochMs = :updatedAtEpochMs WHERE id = :entryId")
    fun touchEntry(entryId: String, updatedAtEpochMs: Long)

    @Query("DELETE FROM entry_app_links WHERE entryId = :entryId")
    fun deleteAppLinksForEntry(entryId: String)

    @Query("DELETE FROM entry_placements WHERE entryId = :entryId")
    fun deletePlacementsForEntry(entryId: String)

    @Query("DELETE FROM entry_placements WHERE id = :placementId")
    fun deletePlacementById(placementId: String)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    fun deleteEntryById(id: String)

    @Query("DELETE FROM journal_entries")
    fun deleteAllEntries()

    @Transaction
    fun upsertCanonicalAggregate(
        entry: JournalEntryEntity,
        placements: List<EntryPlacementEntity>,
        links: List<EntryAppLinkEntity>
    ) {
        upsertEntry(entry)
        deletePlacementsForEntry(entry.id)
        if (placements.isNotEmpty()) {
            insertPlacements(placements)
        }
        deleteAppLinksForEntry(entry.id)
        if (links.isNotEmpty()) {
            insertAppLinks(links)
        }
    }

    @Transaction
    fun updateCanonicalEntryAndPlacement(
        entry: JournalEntryEntity,
        placement: EntryPlacementEntity,
        links: List<EntryAppLinkEntity>
    ) {
        upsertEntry(entry)
        upsertPlacement(placement)
        deleteAppLinksForEntry(entry.id)
        if (links.isNotEmpty()) {
            insertAppLinks(links)
        }
    }

    @Transaction
    fun movePlacementTransaction(
        previousUpdated: EntryPlacementEntity,
        newPlacement: EntryPlacementEntity,
        entryId: String,
        updatedAtEpochMs: Long
    ) {
        upsertPlacement(previousUpdated)
        upsertPlacement(newPlacement)
        touchEntry(entryId, updatedAtEpochMs)
    }

    @Transaction
    fun undoMovePlacementTransaction(
        newPlacementId: String,
        restoredPrevious: EntryPlacementEntity,
        entryId: String,
        updatedAtEpochMs: Long
    ) {
        deletePlacementById(newPlacementId)
        upsertPlacement(restoredPrevious)
        touchEntry(entryId, updatedAtEpochMs)
    }

    @Transaction
    fun replaceAppLinksForEntry(
        entryId: String,
        links: List<EntryAppLinkEntity>,
        updatedAtEpochMs: Long
    ) {
        touchEntry(entryId, updatedAtEpochMs)
        deleteAppLinksForEntry(entryId)
        if (links.isNotEmpty()) {
            insertAppLinks(links)
        }
    }

    @Transaction
    fun replaceAllCanonical(
        entries: List<JournalEntryEntity>,
        placementsByEntryId: Map<String, List<EntryPlacementEntity>>,
        linksByEntryId: Map<String, List<EntryAppLinkEntity>>
    ) {
        deleteAllEntries()
        mergeAllCanonical(entries, placementsByEntryId, linksByEntryId)
    }

    @Transaction
    fun mergeAllCanonical(
        entries: List<JournalEntryEntity>,
        placementsByEntryId: Map<String, List<EntryPlacementEntity>>,
        linksByEntryId: Map<String, List<EntryAppLinkEntity>>
    ) {
        entries.forEach { entry ->
            upsertCanonicalAggregate(
                entry = entry,
                placements = placementsByEntryId[entry.id].orEmpty(),
                links = linksByEntryId[entry.id].orEmpty()
            )
        }
    }
}
