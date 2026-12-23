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

package com.sheepieslab.journallauncher

import com.sheepieslab.journallauncher.domain.LineageResolver
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.PlacementLineageRecord
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class LineageResolverTest {

    @Test
    fun resolvesSingleEntryThreeHopPlacementsWithLiveCompletionReflection() {
        val jan = YearMonth.of(2027, 1)
        val d4 = LocalDate.of(2027, 1, 4)
        val d5 = LocalDate.of(2027, 1, 5)

        val records = listOf(
            PlacementLineageRecord(
                placementId = "p-f1",
                entryId = "entry-1",
                logScope = LogScope.FUTURE,
                logDate = jan.atDay(1),
                yearMonth = jan,
                hasSpecificDay = false,
                placementStatus = TaskStatus.MIGRATED,
                canonicalStatus = TaskStatus.COMPLETED,
                sequenceIndex = 0,
                isActive = false
            ),
            PlacementLineageRecord(
                placementId = "p-m1",
                entryId = "entry-1",
                logScope = LogScope.MONTHLY,
                logDate = jan.atDay(1),
                yearMonth = jan,
                hasSpecificDay = false,
                placementStatus = TaskStatus.MIGRATED,
                canonicalStatus = TaskStatus.COMPLETED,
                sequenceIndex = 1,
                isActive = false
            ),
            PlacementLineageRecord(
                placementId = "p-d1",
                entryId = "entry-1",
                logScope = LogScope.DAILY,
                logDate = d4,
                yearMonth = jan,
                hasSpecificDay = true,
                placementStatus = TaskStatus.MIGRATED,
                canonicalStatus = TaskStatus.COMPLETED,
                sequenceIndex = 2,
                isActive = false
            ),
            PlacementLineageRecord(
                placementId = "p-d2",
                entryId = "entry-1",
                logScope = LogScope.DAILY,
                logDate = d5,
                yearMonth = jan,
                hasSpecificDay = true,
                placementStatus = TaskStatus.OPEN,
                canonicalStatus = TaskStatus.COMPLETED,
                sequenceIndex = 3,
                isActive = true
            )
        )

        val resolved = LineageResolver.resolveAll(records, Locale.US)

        val f1 = resolved["p-f1"]!!
        assertNull(f1.originLabel)
        assertEquals("p-d2", f1.forwardTargetPlacementId)
        assertEquals(TaskStatus.COMPLETED, f1.forwardTerminalStatus)
        assertEquals("✓ Done · Daily · Jan 5", f1.forwardLabel)
        assertTrue(f1.isForwardNavigable)
        assertEquals(listOf("p-f1", "p-m1", "p-d1", "p-d2"), f1.chain.map { it.placementId })

        val m1 = resolved["p-m1"]!!
        assertEquals("From Future · Jan 2027", m1.originLabel)
        assertEquals("p-f1", m1.originPlacementId)
        assertTrue(m1.isOriginNavigable)
        assertEquals("✓ Done · Daily · Jan 5", m1.forwardLabel)

        val d2 = resolved["p-d2"]!!
        assertEquals("From Daily · Jan 4", d2.originLabel)
        assertEquals("p-d1", d2.originPlacementId)
        assertNull(d2.forwardLabel)
        assertEquals(listOf("p-f1", "p-m1", "p-d1", "p-d2"), d2.chain.map { it.placementId })
    }

    @Test
    fun handlesOpenAndCancelledCanonicalStatuses() {
        val dec = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 22)

        val openRecords = listOf(
            PlacementLineageRecord("p1", "e1", LogScope.MONTHLY, dec.atDay(1), dec, false, TaskStatus.MIGRATED, TaskStatus.OPEN, 0, false),
            PlacementLineageRecord("p2", "e1", LogScope.DAILY, today, dec, true, TaskStatus.OPEN, TaskStatus.OPEN, 1, true)
        )
        val openResolved = LineageResolver.resolveAll(openRecords, Locale.US)
        assertEquals("→ Daily · Dec 22", openResolved["p1"]!!.forwardLabel)

        val cancelledRecords = openRecords.map { it.copy(canonicalStatus = TaskStatus.CANCELLED) }
        val cancelledResolved = LineageResolver.resolveAll(cancelledRecords, Locale.US)
        assertEquals("Cancelled · Daily · Dec 22", cancelledResolved["p1"]!!.forwardLabel)
    }

    @Test
    fun singlePlacementHasNoOriginOrForwardPills() {
        val dec = YearMonth.of(2026, 12)
        val single = PlacementLineageRecord(
            placementId = "only",
            entryId = "e-single",
            logScope = LogScope.DAILY,
            logDate = dec.atDay(22),
            yearMonth = dec,
            hasSpecificDay = true,
            placementStatus = TaskStatus.OPEN,
            canonicalStatus = TaskStatus.OPEN,
            sequenceIndex = 0,
            isActive = true
        )
        val info = LineageResolver.resolveAll(listOf(single), Locale.US)["only"]!!
        assertNull(info.originLabel)
        assertNull(info.forwardLabel)
        assertEquals(1, info.chain.size)
    }
}
