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

import com.sheepieslab.journallauncher.data.backup.JsonBackupCodec
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.EntryPlacement
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class JsonBackupCodecTest {

    @Test
    fun roundTripV3PreservesCanonicalEntryAndPlacements() {
        val jan = YearMonth.of(2027, 1)
        val p0 = EntryPlacement("p0", "entry-1", LogScope.FUTURE, jan.atDay(1), jan, false, TaskStatus.MIGRATED, 0, false, 0, 1000L)
        val p1 = EntryPlacement("p1", "entry-1", LogScope.MONTHLY, jan.atDay(1), jan, false, TaskStatus.MIGRATED, 1, false, 0, 1500L)
        val p2 = EntryPlacement("p2", "entry-1", LogScope.DAILY, LocalDate.of(2027, 1, 4), jan, true, TaskStatus.OPEN, 2, true, 1, 2000L)

        val entry = BulletEntry(
            id = "entry-1",
            placementId = "p2",
            isActivePlacement = true,
            logDate = LocalDate.of(2027, 1, 4),
            yearMonth = jan,
            logScope = LogScope.DAILY,
            hasSpecificDay = true,
            type = BulletType.TASK,
            status = TaskStatus.OPEN,
            canonicalStatus = TaskStatus.OPEN,
            content = "Ship Journal Launcher v3",
            details = "- [x] Schema v3\n- [ ] Markdown editor",
            isPriority = true,
            isInspiration = true,
            sortOrder = 1,
            linkedApps = listOf(
                LinkedApp(0L, "com.slack", "com.slack.MainActivity", 0L, "Slack", 0),
                LinkedApp(0L, "com.github", "com.github.Main", 10L, "GitHub", 1)
            ),
            placements = listOf(p0, p1, p2),
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 2000L
        )
        val encoded = JsonBackupCodec.encode(
            entries = listOf(entry),
            exportedAtEpochMs = 3000L
        )
        assertTrue(!encoded.contains("\"settings\""))
        assertTrue(!encoded.contains("pinnedAppKeys"))
        val decodedResult = JsonBackupCodec.decode(encoded)
        assertTrue(decodedResult.isSuccess)
        val backup = decodedResult.getOrThrow()
        assertEquals(3, backup.schemaVersion)
        assertEquals(3000L, backup.exportedAtEpochMs)
        val domainEntries = backup.toDomainEntries()
        assertEquals(1, domainEntries.size)
        val roundTripped = domainEntries.single()
        assertEquals(entry, roundTripped)
        assertEquals(3, roundTripped.placements.size)
    }

    @Test
    fun decodesLegacyBackupContainingSettingsByIgnoringSettings() {
        val legacyJson = """
            {
              "schemaVersion": 3,
              "exportedAtEpochMs": 4200,
              "entries": [
                {
                  "id": "entry-legacy-settings",
                  "logDate": "2026-12-22",
                  "yearMonth": "2026-12",
                  "logScope": "DAILY",
                  "hasSpecificDay": true,
                  "type": "TASK",
                  "status": "OPEN",
                  "content": "Keep local drawer",
                  "placements": [
                    {
                      "id": "p-1",
                      "entryId": "entry-legacy-settings",
                      "logScope": "DAILY",
                      "logDate": "2026-12-22",
                      "yearMonth": "2026-12",
                      "hasSpecificDay": true,
                      "placementStatus": "OPEN",
                      "sequenceIndex": 0,
                      "isActive": true,
                      "sortOrder": 0,
                      "createdAtEpochMs": 100
                    }
                  ],
                  "createdAtEpochMs": 100,
                  "updatedAtEpochMs": 200
                }
              ],
              "settings": {
                "wallpaperScrimAlpha": 0.9,
                "hideCompletedTasks": true,
                "eInkMode": true,
                "pinnedAppKeys": ["com.other/Main/0"]
              }
            }
        """.trimIndent()

        val result = JsonBackupCodec.decode(legacyJson)
        assertTrue(result.isSuccess)
        val domainEntries = result.getOrThrow().toDomainEntries()
        assertEquals(1, domainEntries.size)
        assertEquals("Keep local drawer", domainEntries.single().content)
    }

    @Test
    fun decodesLegacyV2ChainAndCollapsesIntoSingleCanonicalEntry() {
        val v2Json = """
            {
              "schemaVersion": 2,
              "exportedAtEpochMs": 5000,
              "entries": [
                {
                  "id": "f1",
                  "logDate": "2027-01-01",
                  "yearMonth": "2027-01",
                  "logScope": "FUTURE",
                  "hasSpecificDay": false,
                  "type": "TASK",
                  "status": "MIGRATED",
                  "content": "Renew cert",
                  "targetEntryId": "m1",
                  "targetScope": "MONTHLY",
                  "targetDate": "2027-01-01",
                  "linkedApps": [
                    { "packageName": "com.slack", "activityName": "Main", "userSerialNumber": 0, "cachedLabel": "Slack" }
                  ],
                  "createdAtEpochMs": 100,
                  "updatedAtEpochMs": 150
                },
                {
                  "id": "m1",
                  "logDate": "2027-01-01",
                  "yearMonth": "2027-01",
                  "logScope": "MONTHLY",
                  "hasSpecificDay": false,
                  "type": "TASK",
                  "status": "COMPLETED",
                  "content": "Renew cert",
                  "details": "- [x] Done",
                  "originEntryId": "f1",
                  "originScope": "FUTURE",
                  "originDate": "2027-01-01",
                  "createdAtEpochMs": 200,
                  "updatedAtEpochMs": 300
                }
              ]
            }
        """.trimIndent()

        val result = JsonBackupCodec.decode(v2Json)
        assertTrue(result.isSuccess)
        val collapsed = result.getOrThrow().toDomainEntries()
        assertEquals(1, collapsed.size)
        val canonical = collapsed.single()
        assertEquals("m1", canonical.id)
        assertEquals(TaskStatus.COMPLETED, canonical.canonicalStatus)
        assertEquals("- [x] Done", canonical.details)
        assertEquals(listOf("Slack"), canonical.linkedApps.map { it.cachedLabel })
        assertEquals(2, canonical.placements.size)
        assertEquals(LogScope.FUTURE, canonical.placements[0].logScope)
        assertEquals(TaskStatus.MIGRATED, canonical.placements[0].placementStatus)
        assertEquals(LogScope.MONTHLY, canonical.placements[1].logScope)
        assertTrue(canonical.placements[1].isActive)
    }

    @Test
    fun decodesLegacyV1BackupCleanly() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1234,
              "entries": [
                {
                  "id": "v1-entry",
                  "logDate": "2026-12-22",
                  "logScope": "DAILY",
                  "type": "TASK",
                  "status": "OPEN",
                  "content": "Legacy task",
                  "createdAtEpochMs": 100,
                  "updatedAtEpochMs": 200
                }
              ]
            }
        """.trimIndent()

        val result = JsonBackupCodec.decode(v1Json)
        assertTrue(result.isSuccess)
        val domain = result.getOrThrow().toDomainEntries().single()
        assertEquals(YearMonth.of(2026, 12), domain.yearMonth)
        assertTrue(domain.hasSpecificDay)
        assertEquals(LogScope.DAILY, domain.logScope)
        assertEquals("Legacy task", domain.content)
        assertEquals(1, domain.placements.size)
    }

    @Test
    fun rejectsUnsupportedSchemaVersion() {
        val futureJson = """
            {
              "schemaVersion": 99,
              "exportedAtEpochMs": 1234,
              "entries": []
            }
        """.trimIndent()
        val result = JsonBackupCodec.decode(futureJson)
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsMalformedJson() {
        val result = JsonBackupCodec.decode("{ not valid json")
        assertTrue(result.isFailure)
    }
}
