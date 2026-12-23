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

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sheepieslab.journallauncher.data.local.JournalLauncherDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        JournalLauncherDatabase::class.java
    )

    @Test
    fun migrate1To2To3CollapsesChainIntoCanonicalEntryAndPlacements() {
        val dbName = "migration-1-to-3-db"
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """
                INSERT INTO journal_entries (
                    id, logDate, logScope, collectionId, type, status, content, details,
                    eventTimeMinutes, isPriority, isInspiration, sortOrder,
                    originEntryId, targetDate, createdAtEpochMs, updatedAtEpochMs
                ) VALUES (
                    'parent-1', '2026-12-21', 'DAILY', NULL, 'TASK', 'MIGRATED', 'Old task', '- [ ] Step 1',
                    NULL, 1, 0, 0, NULL, '2026-12-22', 100, 100
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO journal_entries (
                    id, logDate, logScope, collectionId, type, status, content, details,
                    eventTimeMinutes, isPriority, isInspiration, sortOrder,
                    originEntryId, targetDate, createdAtEpochMs, updatedAtEpochMs
                ) VALUES (
                    'child-1', '2026-12-22', 'DAILY', NULL, 'TASK', 'OPEN', 'Old task', '- [x] Step 1',
                    NULL, 1, 0, 0, 'parent-1', NULL, 200, 200
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO entry_app_links (
                    entryId, packageName, activityName, userSerialNumber, cachedLabel, sortOrder
                ) VALUES ('child-1', 'com.slack', 'Main', 0, 'Slack', 0)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            JournalLauncherDatabase.MIGRATION_1_2,
            JournalLauncherDatabase.MIGRATION_2_3
        )

        migrated.query("SELECT id, status, details FROM journal_entries").use { cursor ->
            assertEquals(1, cursor.count)
            assertEquals(true, cursor.moveToFirst())
            assertEquals("child-1", cursor.getString(0))
            assertEquals("OPEN", cursor.getString(1))
            assertEquals("- [x] Step 1", cursor.getString(2))
        }

        migrated.query(
            "SELECT id, entryId, sequenceIndex, isActive, placementStatus FROM entry_placements ORDER BY sequenceIndex ASC"
        ).use { cursor ->
            assertEquals(2, cursor.count)
            assertEquals(true, cursor.moveToFirst())
            assertEquals("parent-1", cursor.getString(0))
            assertEquals("child-1", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
            assertEquals(0, cursor.getInt(3))
            assertEquals("MIGRATED", cursor.getString(4))

            assertEquals(true, cursor.moveToNext())
            assertEquals("child-1", cursor.getString(0))
            assertEquals("child-1", cursor.getString(1))
            assertEquals(1, cursor.getInt(2))
            assertEquals(1, cursor.getInt(3))
            assertEquals("OPEN", cursor.getString(4))
        }

        migrated.query("SELECT entryId, cachedLabel FROM entry_app_links").use { cursor ->
            assertEquals(1, cursor.count)
            assertEquals(true, cursor.moveToFirst())
            assertEquals("child-1", cursor.getString(0))
            assertEquals("Slack", cursor.getString(1))
        }
        migrated.close()
    }

    @Test
    fun migrate2To3CollapsesThreeHopChainAndRescuesAncestorLinks() {
        val dbName = "migration-2-to-3-db"
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                """
                INSERT INTO journal_entries (
                    id, logDate, yearMonth, logScope, hasSpecificDay, collectionId, type, status, content, details,
                    eventTimeMinutes, isPriority, isInspiration, sortOrder,
                    originEntryId, originScope, originDate, targetEntryId, targetScope, targetDate,
                    createdAtEpochMs, updatedAtEpochMs
                ) VALUES (
                    'f-1', '2027-01-01', '2027-01', 'FUTURE', 0, NULL, 'TASK', 'MIGRATED', 'Ship v3', '- [ ] Docs',
                    NULL, 1, 0, 0, NULL, NULL, NULL, 'm-1', 'MONTHLY', '2027-01-01', 10, 10
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO journal_entries (
                    id, logDate, yearMonth, logScope, hasSpecificDay, collectionId, type, status, content, details,
                    eventTimeMinutes, isPriority, isInspiration, sortOrder,
                    originEntryId, originScope, originDate, targetEntryId, targetScope, targetDate,
                    createdAtEpochMs, updatedAtEpochMs
                ) VALUES (
                    'm-1', '2027-01-01', '2027-01', 'MONTHLY', 0, NULL, 'TASK', 'MIGRATED', 'Ship v3', NULL,
                    NULL, 1, 0, 0, 'f-1', 'FUTURE', '2027-01-01', 'd-1', 'DAILY', '2027-01-04', 20, 20
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO journal_entries (
                    id, logDate, yearMonth, logScope, hasSpecificDay, collectionId, type, status, content, details,
                    eventTimeMinutes, isPriority, isInspiration, sortOrder,
                    originEntryId, originScope, originDate, targetEntryId, targetScope, targetDate,
                    createdAtEpochMs, updatedAtEpochMs
                ) VALUES (
                    'd-1', '2027-01-04', '2027-01', 'DAILY', 1, NULL, 'TASK', 'COMPLETED', 'Ship v3', NULL,
                    NULL, 1, 0, 0, 'm-1', 'MONTHLY', '2027-01-01', NULL, NULL, NULL, 30, 40
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO entry_app_links (
                    entryId, packageName, activityName, userSerialNumber, cachedLabel, sortOrder
                ) VALUES ('f-1', 'com.github', 'Main', 0, 'GitHub', 0)
                """.trimIndent()
            )
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            JournalLauncherDatabase.MIGRATION_2_3
        )

        migrated.query("SELECT id, status, details FROM journal_entries").use { cursor ->
            assertEquals(1, cursor.count)
            assertEquals(true, cursor.moveToFirst())
            assertEquals("d-1", cursor.getString(0))
            assertEquals("COMPLETED", cursor.getString(1))
            assertEquals("- [ ] Docs", cursor.getString(2))
        }

        migrated.query("SELECT COUNT(*) FROM entry_placements WHERE entryId = 'd-1'").use { cursor ->
            assertEquals(true, cursor.moveToFirst())
            assertEquals(3, cursor.getInt(0))
        }

        migrated.query("SELECT entryId, cachedLabel FROM entry_app_links").use { cursor ->
            assertEquals(1, cursor.count)
            assertEquals(true, cursor.moveToFirst())
            assertEquals("d-1", cursor.getString(0))
            assertEquals("GitHub", cursor.getString(1))
        }
        migrated.close()
    }
}
