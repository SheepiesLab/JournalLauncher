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
import androidx.room.Query
import androidx.room.Transaction
import com.sheepieslab.journallauncher.data.local.entity.CanonicalEntryAggregate
import com.sheepieslab.journallauncher.data.local.entity.PlacementLineageTuple
import com.sheepieslab.journallauncher.data.local.entity.PlacementWithEntryAndApps
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalReadDao {

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        WHERE p.logScope = 'DAILY' AND p.logDate = :date
        ORDER BY p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeEntriesForDate(date: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        WHERE p.logScope = 'DAILY' AND p.logDate BETWEEN :startDate AND :endDate
        ORDER BY p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeEntriesForDateRange(
        startDate: String,
        endDate: String
    ): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        WHERE p.isActive = 1
          AND p.logScope = 'DAILY'
          AND p.logDate < :date
          AND e.type = 'TASK'
          AND e.status = 'OPEN'
        ORDER BY p.logDate DESC, e.isPriority DESC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeOpenTasksBeforeDate(date: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        WHERE p.logScope = 'MONTHLY' AND p.yearMonth = :yearMonth
        ORDER BY p.hasSpecificDay DESC, p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeMonthlyEntries(yearMonth: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        WHERE p.logScope = 'DAILY' AND p.yearMonth = :yearMonth
        ORDER BY p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeDailyEntriesForMonth(yearMonth: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        WHERE p.logScope = 'FUTURE'
        ORDER BY p.yearMonth ASC, p.hasSpecificDay DESC, p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeFutureEntries(): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        WHERE p.isActive = 1
          AND p.logScope = 'FUTURE'
          AND e.status = 'OPEN'
          AND p.yearMonth <= :yearMonth
        ORDER BY p.yearMonth ASC, p.hasSpecificDay DESC, p.logDate ASC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeOpenFutureEntriesUpToMonth(yearMonth: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        WHERE p.isActive = 1
          AND p.logScope = 'MONTHLY'
          AND p.hasSpecificDay = 0
          AND e.type = 'TASK'
          AND e.status = 'OPEN'
          AND p.yearMonth < :yearMonth
        ORDER BY p.yearMonth DESC, e.isPriority DESC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun observeOpenMonthlyTasksBefore(yearMonth: String): Flow<List<PlacementWithEntryAndApps>>

    @Query(
        """
        SELECT p.id AS placementId,
               p.entryId AS entryId,
               p.logScope AS logScope,
               p.logDate AS logDate,
               p.yearMonth AS yearMonth,
               p.hasSpecificDay AS hasSpecificDay,
               p.placementStatus AS placementStatus,
               e.status AS canonicalStatus,
               p.sequenceIndex AS sequenceIndex,
               p.isActive AS isActive
        FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        """
    )
    fun observeLineageRecords(): Flow<List<PlacementLineageTuple>>

    @Transaction
    @Query(
        """
        SELECT p.* FROM entry_placements AS p
        INNER JOIN journal_entries AS e ON e.id = p.entryId
        WHERE p.isActive = 1
          AND (
              e.content LIKE '%' || :query || '%'
              OR COALESCE(e.details, '') LIKE '%' || :query || '%'
              OR EXISTS (
                  SELECT 1 FROM entry_app_links
                  WHERE entry_app_links.entryId = e.id
                    AND entry_app_links.cachedLabel LIKE '%' || :query || '%'
              )
          )
        ORDER BY p.logDate DESC, p.sortOrder ASC, p.createdAtEpochMs ASC
        """
    )
    fun searchEntries(query: String): Flow<List<PlacementWithEntryAndApps>>

    @Transaction
    @Query("SELECT * FROM entry_placements WHERE id = :placementId LIMIT 1")
    suspend fun getPlacementWithEntryById(placementId: String): PlacementWithEntryAndApps?

    @Transaction
    @Query("SELECT * FROM journal_entries WHERE id = :entryId LIMIT 1")
    suspend fun getCanonicalAggregateById(entryId: String): CanonicalEntryAggregate?

    @Transaction
    @Query("SELECT * FROM journal_entries ORDER BY createdAtEpochMs DESC")
    suspend fun getAllCanonicalAggregates(): List<CanonicalEntryAggregate>
}
