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

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.sheepieslab.journallauncher.domain.markdown.MarkdownEditorController
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownEditorControllerTest {

    @Test
    fun smartEnterContinuesChecklistPreservingIndentAndMarker() {
        val old = TextFieldValue("  * [x] First", TextRange(13))
        val new = TextFieldValue("  * [x] First\n", TextRange(14))
        val result = MarkdownEditorController.onTextChanged(old, new)
        assertEquals("  * [x] First\n  * [ ] ", result.text)
        assertEquals(TextRange(result.text.length), result.selection)
    }

    @Test
    fun smartEnterOnEmptyChecklistExitsListMode() {
        val old = TextFieldValue("Item\n- [ ] ", TextRange(11))
        val new = TextFieldValue("Item\n- [ ] \n", TextRange(12))
        val result = MarkdownEditorController.onTextChanged(old, new)
        assertEquals("Item\n", result.text)
        assertEquals(TextRange(5), result.selection)
    }

    @Test
    fun smartEnterIncrementsOrderedListAndContinuesBulletAndQuote() {
        val orderedOld = TextFieldValue("2. Second", TextRange(9))
        val orderedNew = TextFieldValue("2. Second\n", TextRange(10))
        assertEquals("2. Second\n3. ", MarkdownEditorController.onTextChanged(orderedOld, orderedNew).text)

        val bulletOld = TextFieldValue("- Item", TextRange(6))
        val bulletNew = TextFieldValue("- Item\n", TextRange(7))
        assertEquals("- Item\n- ", MarkdownEditorController.onTextChanged(bulletOld, bulletNew).text)

        val quoteOld = TextFieldValue("> Quote", TextRange(7))
        val quoteNew = TextFieldValue("> Quote\n", TextRange(8))
        assertEquals("> Quote\n> ", MarkdownEditorController.onTextChanged(quoteOld, quoteNew).text)
    }

    @Test
    fun multiCharacterPasteDoesNotTriggerContinuation() {
        val old = TextFieldValue("- [ ] First", TextRange(11))
        val pasted = TextFieldValue("- [ ] First\n- [ ] Second", TextRange(24))
        assertEquals(pasted, MarkdownEditorController.onTextChanged(old, pasted))
    }

    @Test
    fun indentOutdentAndToolbarCommandsPreserveSelection() {
        val line = TextFieldValue("- [ ] Subtask", TextRange(13))
        val indented = MarkdownEditorController.indentLines(line)
        assertEquals("  - [ ] Subtask", indented.text)
        val outdented = MarkdownEditorController.outdentLines(indented)
        assertEquals("- [ ] Subtask", outdented.text)

        val plain = TextFieldValue("hello world", TextRange(6, 11))
        val bold = MarkdownEditorController.wrapInline(plain, "**", "**", "bold")
        assertEquals("hello **world**", bold.text)
        assertEquals("world", bold.text.substring(bold.selection.min, bold.selection.max))
        val unwrapped = MarkdownEditorController.wrapInline(bold, "**", "**", "bold")
        assertEquals("hello world", unwrapped.text)

        val urlSelected = TextFieldValue("https://example.com", TextRange(0, 19))
        val linked = MarkdownEditorController.insertLink(urlSelected)
        assertEquals("[link](https://example.com)", linked.text)
        assertEquals("link", linked.text.substring(linked.selection.min, linked.selection.max))
    }

    @Test
    fun toggleChecklistAndCycleHeadingWorkAsExpected() {
        val start = TextFieldValue("Alpha\nBeta", TextRange(0, 10))
        val checklist = MarkdownEditorController.toggleChecklist(start)
        assertEquals("- [ ] Alpha\n- [ ] Beta", checklist.text)
        val backToPlain = MarkdownEditorController.toggleChecklist(checklist)
        assertEquals("Alpha\nBeta", backToPlain.text)

        val h0 = TextFieldValue("Title", TextRange(5))
        val h1 = MarkdownEditorController.cycleHeading(h0)
        assertEquals("# Title", h1.text)
        val h2 = MarkdownEditorController.cycleHeading(h1)
        assertEquals("## Title", h2.text)
        val h3 = MarkdownEditorController.cycleHeading(h2)
        assertEquals("### Title", h3.text)
        val hNone = MarkdownEditorController.cycleHeading(h3)
        assertEquals("Title", hNone.text)
    }
}
