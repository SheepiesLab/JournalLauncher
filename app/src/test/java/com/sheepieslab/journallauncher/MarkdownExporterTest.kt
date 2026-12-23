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

import com.sheepieslab.journallauncher.data.backup.MarkdownExporter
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
import java.util.Locale

class MarkdownExporterTest {

    @Test
    fun exportsEmptyMessageWhenNoEntries() {
        val md = MarkdownExporter.export(emptyList(), locale = Locale.US)
        assertTrue(md.contains("# Journal Launcher"))
        assertTrue(md.contains("No entries recorded yet"))
    }

    @Test
    fun formatsAllEntryTypesStatusesSignifiersAndLinks() {
        val day = LocalDate.of(2026, 12, 22)
        val slack = LinkedApp(1, "com.slack", "Main", 0, "Slack", 0)
        val github = LinkedApp(2, "com.github", "Main", 0, "GitHub", 1)

        val entries = listOf(
            BulletEntry(
                id = "1",
                logDate = day,
                type = BulletType.TASK,
                status = TaskStatus.OPEN,
                content = "Review Q4 PR",
                isPriority = true,
                isInspiration = true,
                linkedApps = listOf(github, slack),
                sortOrder = 0,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L
            ),
            BulletEntry(
                id = "2",
                logDate = day,
                type = BulletType.TASK,
                status = TaskStatus.COMPLETED,
                content = "Write tests",
                sortOrder = 1,
                createdAtEpochMs = 2L,
                updatedAtEpochMs = 2L
            ),
            BulletEntry(
                id = "3",
                logDate = day,
                type = BulletType.TASK,
                status = TaskStatus.OPEN,
                canonicalStatus = TaskStatus.OPEN,
                content = "Clean desk",
                placements = listOf(
                    EntryPlacement("p3a", "3", LogScope.DAILY, day, YearMonth.from(day), true, TaskStatus.MIGRATED, 0, false, 2, 3L),
                    EntryPlacement("p3b", "3", LogScope.DAILY, day.plusDays(1), YearMonth.from(day), true, TaskStatus.OPEN, 1, true, 0, 4L)
                ),
                createdAtEpochMs = 3L,
                updatedAtEpochMs = 4L
            ),
            BulletEntry(
                id = "4",
                logDate = day,
                type = BulletType.TASK,
                status = TaskStatus.OPEN,
                canonicalStatus = TaskStatus.OPEN,
                content = "Renew license",
                placements = listOf(
                    EntryPlacement("p4a", "4", LogScope.DAILY, day, YearMonth.from(day), true, TaskStatus.SCHEDULED, 0, false, 3, 5L),
                    EntryPlacement("p4b", "4", LogScope.DAILY, LocalDate.of(2027, 1, 5), YearMonth.of(2027, 1), true, TaskStatus.OPEN, 1, true, 0, 6L)
                ),
                createdAtEpochMs = 5L,
                updatedAtEpochMs = 6L
            ),
            BulletEntry(
                id = "5",
                logDate = day,
                type = BulletType.TASK,
                status = TaskStatus.CANCELLED,
                content = "Old meeting",
                sortOrder = 4,
                createdAtEpochMs = 7L,
                updatedAtEpochMs = 7L
            ),
            BulletEntry(
                id = "6",
                logDate = day,
                type = BulletType.EVENT,
                status = TaskStatus.OPEN,
                content = "Standup",
                eventTimeMinutes = 9 * 60 + 30,
                sortOrder = 5,
                createdAtEpochMs = 8L,
                updatedAtEpochMs = 8L
            ),
            BulletEntry(
                id = "7",
                logDate = day,
                type = BulletType.NOTE,
                status = TaskStatus.OPEN,
                content = "Schema note",
                details = "Keep collectionId nullable",
                sortOrder = 6,
                createdAtEpochMs = 9L,
                updatedAtEpochMs = 9L
            )
        )

        val md = MarkdownExporter.export(entries, locale = Locale.US)
        assertTrue(md.contains("## 2026-12-22 (Tuesday)"))
        assertTrue(md.contains("*! • Review Q4 PR [GitHub] [Slack]"))
        assertTrue(md.contains("× Write tests"))
        assertTrue(md.contains("> Clean desk (→ 2026-12-23)"))
        assertTrue(md.contains("< Renew license (→ 2027-01-05)"))
        assertTrue(md.contains("~~• Old meeting~~"))
        assertTrue(md.contains("○ 09:30 Standup"))
        assertTrue(md.contains("– Schema note\n  Keep collectionId nullable"))
    }

    @Test
    fun groupsMultipleDatesDescendingByDefault() {
        val older = BulletEntry(
            id = "a",
            logDate = LocalDate.of(2026, 12, 20),
            type = BulletType.NOTE,
            status = TaskStatus.OPEN,
            content = "Older note",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        val newer = BulletEntry(
            id = "b",
            logDate = LocalDate.of(2026, 12, 22),
            type = BulletType.NOTE,
            status = TaskStatus.OPEN,
            content = "Newer note",
            createdAtEpochMs = 2L,
            updatedAtEpochMs = 2L
        )
        val md = MarkdownExporter.export(listOf(older, newer), locale = Locale.US)
        val newerIndex = md.indexOf("2026-12-22")
        val olderIndex = md.indexOf("2026-12-20")
        assertTrue(newerIndex in 0 until olderIndex)
        assertEquals(0, md.indexOf("# Journal Launcher"))
    }

    @Test
    fun exportsMultiScopePlacementsAndEmitsDetailsOnlyOnActivePlacement() {
        val jan = YearMonth.of(2027, 1)
        val shared = BulletEntry(
            id = "shared-1",
            logDate = LocalDate.of(2027, 1, 10),
            yearMonth = jan,
            logScope = LogScope.DAILY,
            type = BulletType.TASK,
            status = TaskStatus.OPEN,
            canonicalStatus = TaskStatus.OPEN,
            content = "Renew domain",
            details = "- [x] Check registrar\n- [ ] Pay invoice",
            placements = listOf(
                EntryPlacement("p-f", "shared-1", LogScope.FUTURE, jan.atDay(1), jan, false, TaskStatus.MIGRATED, 0, false, 0, 1L),
                EntryPlacement("p-m", "shared-1", LogScope.MONTHLY, jan.atDay(1), jan, false, TaskStatus.MIGRATED, 1, false, 0, 2L),
                EntryPlacement("p-d", "shared-1", LogScope.DAILY, LocalDate.of(2027, 1, 10), jan, true, TaskStatus.OPEN, 2, true, 0, 3L)
            ),
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 3L
        )

        val md = MarkdownExporter.export(listOf(shared), locale = Locale.US)
        assertTrue(md.contains("## Future Log"))
        assertTrue(md.contains("> Renew domain (→ 2027-01-10)"))
        assertTrue(md.contains("## Monthly Logs"))
        assertTrue(md.contains("#### Monthly Tasks"))
        assertTrue(md.contains("## Daily Logs"))
        assertTrue(md.contains("• Renew domain\n  - [x] Check registrar\n  - [ ] Pay invoice"))

        // Checklist details must appear ONCE (under active placement only).
        assertEquals(1, Regex("Check registrar").findAll(md).count())
    }

    @Test
    fun formatsSingleEntryWithDetailsSignifiersAndLinkedApps() {
        val day = LocalDate.of(2026, 12, 22)
        val entry = BulletEntry(
            id = "single-1",
            logDate = day,
            yearMonth = YearMonth.from(day),
            logScope = LogScope.DAILY,
            type = BulletType.TASK,
            status = TaskStatus.OPEN,
            content = "Prepare presentation",
            details = "### Agenda\n- [ ] Intro\n- [x] Demo\n",
            isPriority = true,
            isInspiration = true,
            linkedApps = listOf(LinkedApp(1, "com.slack", "Main", 0, "Slack", 0)),
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )

        val expected = """
            ## 2026-12-22 (Tuesday)

            *! • Prepare presentation [Slack]

            ### Agenda
            - [ ] Intro
            - [x] Demo
        """.trimIndent()
        assertEquals(expected, MarkdownExporter.formatEntry(entry, locale = Locale.US))
    }

    @Test
    fun formatsSingleEventCancelledTaskAndMonthlyFutureHeadings() {
        val day = LocalDate.of(2026, 12, 22)
        val event = BulletEntry(
            id = "e1",
            logDate = day,
            type = BulletType.EVENT,
            status = TaskStatus.OPEN,
            content = "Team sync",
            eventTimeMinutes = (9 * 60) + 5,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        assertEquals(
            "## 2026-12-22 (Tuesday)\n\n○ 09:05 Team sync",
            MarkdownExporter.formatEntry(event, locale = Locale.US)
        )

        val cancelled = BulletEntry(
            id = "c1",
            logDate = day,
            type = BulletType.TASK,
            status = TaskStatus.CANCELLED,
            content = "Old errand",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        assertEquals(
            "## 2026-12-22 (Tuesday)\n\n~~• Old errand~~",
            MarkdownExporter.formatEntry(cancelled, locale = Locale.US)
        )

        val monthlyDay = BulletEntry(
            id = "m1",
            logDate = LocalDate.of(2027, 1, 15),
            yearMonth = YearMonth.of(2027, 1),
            logScope = LogScope.MONTHLY,
            hasSpecificDay = true,
            type = BulletType.EVENT,
            status = TaskStatus.OPEN,
            content = "Launch",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L
        )
        assertEquals(
            "## Monthly Log · 2027-01-15 (Friday)\n\n○ Launch",
            MarkdownExporter.formatEntry(monthlyDay, locale = Locale.US)
        )

        val monthlyTask = monthlyDay.copy(
            id = "m2",
            logDate = LocalDate.of(2027, 1, 1),
            hasSpecificDay = false,
            type = BulletType.TASK,
            content = "Review budget"
        )
        assertEquals(
            "## Monthly Log · January 2027\n\n• Review budget",
            MarkdownExporter.formatEntry(monthlyTask, locale = Locale.US)
        )

        val futureDay = monthlyDay.copy(
            id = "f1",
            logDate = LocalDate.of(2027, 3, 10),
            yearMonth = YearMonth.of(2027, 3),
            logScope = LogScope.FUTURE,
            hasSpecificDay = true,
            content = "Conference"
        )
        assertEquals(
            "## Future Log · 2027-03-10 (Wednesday)\n\n○ Conference",
            MarkdownExporter.formatEntry(futureDay, locale = Locale.US)
        )

        val futureMonth = futureDay.copy(
            id = "f2",
            logDate = LocalDate.of(2027, 3, 1),
            hasSpecificDay = false,
            type = BulletType.TASK,
            content = "Renew passport"
        )
        assertEquals(
            "## Future Log · March 2027\n\n• Renew passport",
            MarkdownExporter.formatEntry(futureMonth, locale = Locale.US)
        )
    }
}
