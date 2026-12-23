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

import com.sheepieslab.journallauncher.domain.RapidLogParser
import com.sheepieslab.journallauncher.domain.model.BulletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RapidLogParserTest {

    @Test
    fun parseTaskPrefix() {
        val parsed = RapidLogParser.parse(". Review pull request")
        assertEquals(BulletType.TASK, parsed.type)
        assertEquals("Review pull request", parsed.content)
        assertFalse(parsed.isPriority)
        assertFalse(parsed.isInspiration)
    }

    @Test
    fun parseUnicodePrefixes() {
        val task = RapidLogParser.parse("• Ship v1")
        assertEquals(BulletType.TASK, task.type)
        assertEquals("Ship v1", task.content)

        val event = RapidLogParser.parse("○ Design review")
        assertEquals(BulletType.EVENT, event.type)
        assertEquals("Design review", event.content)

        val note = RapidLogParser.parse("– Keep local first")
        assertEquals(BulletType.NOTE, note.type)
        assertEquals("Keep local first", note.content)
    }

    @Test
    fun parseEventAndNoteAsciiPrefixes() {
        val event = RapidLogParser.parse("o Team standup")
        assertEquals(BulletType.EVENT, event.type)
        assertEquals("Team standup", event.content)

        val eventUpper = RapidLogParser.parse("O Board meeting")
        assertEquals(BulletType.EVENT, eventUpper.type)
        assertEquals("Board meeting", eventUpper.content)

        val note = RapidLogParser.parse("- Decided to use Room")
        assertEquals(BulletType.NOTE, note.type)
        assertEquals("Decided to use Room", note.content)
    }

    @Test
    fun parseSignifiersInAnyOrderWithPrefix() {
        val first = RapidLogParser.parse("*! . Ship launcher MVP")
        assertEquals(BulletType.TASK, first.type)
        assertTrue(first.isPriority)
        assertTrue(first.isInspiration)
        assertEquals("Ship launcher MVP", first.content)

        val second = RapidLogParser.parse("! * o 1:1 with Sarah")
        assertEquals(BulletType.EVENT, second.type)
        assertTrue(second.isPriority)
        assertTrue(second.isInspiration)
        assertEquals("1:1 with Sarah", second.content)
    }

    @Test
    fun parsePlainTextUsesDefaultType() {
        val parsed = RapidLogParser.parse("  Buy coffee  ", defaultType = BulletType.NOTE)
        assertEquals(BulletType.NOTE, parsed.type)
        assertEquals("Buy coffee", parsed.content)
        assertFalse(parsed.isPriority)
        assertFalse(parsed.isInspiration)
    }

    @Test
    fun parseDoesNotStripNonWhitespaceSignifierInWord() {
        val parsed = RapidLogParser.parse("*bold* reminder")
        assertEquals(BulletType.TASK, parsed.type)
        assertFalse(parsed.isPriority)
        assertEquals("*bold* reminder", parsed.content)
    }
}
