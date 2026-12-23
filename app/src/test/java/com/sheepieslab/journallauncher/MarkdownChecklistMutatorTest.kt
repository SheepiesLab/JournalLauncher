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

import com.sheepieslab.journallauncher.domain.markdown.ChecklistSummary
import com.sheepieslab.journallauncher.domain.markdown.MarkdownChecklistMutator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownChecklistMutatorTest {

    @Test
    fun toggleChecklistItemIsLosslessAndDetectsJustCompletedAll() {
        val original = "Header\n  * [x] First\n  - [ ] Second\nFooter"
        val r1 = MarkdownChecklistMutator.toggleChecklistItem(original, lineIndex = 2)
        assertEquals("Header\n  * [x] First\n  - [x] Second\nFooter", r1.updatedMarkdown)
        assertEquals(ChecklistSummary(1, 2), r1.previousSummary)
        assertEquals(ChecklistSummary(2, 2), r1.newSummary)
        assertTrue(r1.justCompletedAll)

        val r2 = MarkdownChecklistMutator.toggleChecklistItem(r1.updatedMarkdown, lineIndex = 1)
        assertEquals("Header\n  * [ ] First\n  - [x] Second\nFooter", r2.updatedMarkdown)
        assertFalse(r2.justCompletedAll)
    }

    @Test
    fun toggleOnAlreadyCompletedChecklistDoesNotRetriggerJustCompletedAll() {
        val md = "- [x] Done"
        val result = MarkdownChecklistMutator.toggleChecklistItem(md, lineIndex = 99)
        assertEquals(md, result.updatedMarkdown)
        assertFalse(result.justCompletedAll)
    }

    @Test
    fun moveCompletedToBottomKeepsNestedSubtreesAndSectionBoundaries() {
        val md = """
            ## Packing
            - [x] Bag
              - [ ] Tag
            - [ ] Passport
            - [x] Charger
            - [ ] Toothbrush

            ## Errands
            - [x] Bank
            - [ ] Pharmacy
        """.trimIndent()

        val moved = MarkdownChecklistMutator.moveCompletedToBottom(md)
        val expected = """
            ## Packing
            - [ ] Passport
            - [ ] Toothbrush
            - [x] Bag
              - [ ] Tag
            - [x] Charger

            ## Errands
            - [ ] Pharmacy
            - [x] Bank
        """.trimIndent()

        assertEquals(expected, moved)
    }

    @Test
    fun clearCompletedRemovesCheckedItemsAndReturnsNullWhenEmpty() {
        val md = "## Todo\n- [x] Done\n- [ ] Keep\n- [X] Also done"
        assertEquals("## Todo\n- [ ] Keep", MarkdownChecklistMutator.clearCompleted(md))
        assertNull(MarkdownChecklistMutator.clearCompleted("- [x] Only done"))
    }

    @Test
    fun appendChecklistItemHandlesBlankAndExistingContent() {
        assertEquals("- [ ] First", MarkdownChecklistMutator.appendChecklistItem("", " First "))
        assertEquals("Notes\n- [ ] Added", MarkdownChecklistMutator.appendChecklistItem("Notes\n", "Added"))
    }
}
