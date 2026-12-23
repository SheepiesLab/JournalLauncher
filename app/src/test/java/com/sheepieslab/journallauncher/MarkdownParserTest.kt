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
import com.sheepieslab.journallauncher.domain.markdown.MarkdownBlock
import com.sheepieslab.journallauncher.domain.markdown.MarkdownInline
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun parsesBlocksNestedChecklistsAndSummary() {
        val md = """
            # Release Checklist
            Prep **release** *notes* and ~~old drafts~~ with `gradle`.
            - [x] Back up keystore
            - [ ] Smoke test Pixel
              - [X] Verify migration
              - [ ] Check [docs](https://example.com/docs)
            * Bullet item
            1. First step
            > Ship cleanly.
            ---
            ```kotlin
            val ok = true
            ```
        """.trimIndent()

        val doc = MarkdownParser.parse(md)
        assertEquals(ChecklistSummary(completed = 2, total = 4), doc.checklistSummary)
        assertTrue(doc.hasNonChecklistContent)
        assertEquals(4, doc.checklistItems.size)
        assertEquals(0, doc.checklistItems[0].indentLevel)
        assertTrue(doc.checklistItems[0].checked)
        assertEquals(1, doc.checklistItems[2].indentLevel)
        assertTrue(doc.checklistItems[2].checked)
        assertEquals(1, doc.checklistItems[3].indentLevel)
        assertFalse(doc.checklistItems[3].checked)

        assertTrue(doc.blocks.any { it is MarkdownBlock.Heading && it.level == 1 })
        assertTrue(doc.blocks.any { it is MarkdownBlock.Paragraph })
        assertTrue(doc.blocks.any { it is MarkdownBlock.BulletItem })
        assertTrue(doc.blocks.any { it is MarkdownBlock.OrderedItem && it.number == 1 })
        assertTrue(doc.blocks.any { it is MarkdownBlock.Blockquote })
        assertTrue(doc.blocks.any { it is MarkdownBlock.HorizontalRule })
        val code = doc.blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
        assertEquals("kotlin", code.language)
        assertEquals("val ok = true", code.code)
        assertTrue(doc.plainTextPreview.contains("Release Checklist"))
        assertFalse(doc.plainTextPreview.contains("**"))
        assertFalse(doc.plainTextPreview.contains("- [ ]"))
    }

    @Test
    fun checklistOnlyPreviewReturnsFirstUncheckedItem() {
        val doc = MarkdownParser.parse("- [x] Done item\n- [ ] Next **action**\n- [ ] Later")
        assertFalse(doc.hasNonChecklistContent)
        assertEquals(ChecklistSummary(1, 3), doc.checklistSummary)
        assertEquals("Next action", doc.plainTextPreview)
    }

    @Test
    fun filtersUnsafeLinkSchemesAndSupportsBareUrls() {
        val unsafe = MarkdownParser.parseInlines("Click [bad](javascript:alert(1)) now")
        assertTrue(unsafe.none { it is MarkdownInline.Link })

        val safe = MarkdownParser.parseInlines("Visit https://example.com/path. Or [mail](mailto:a@b.com)")
        val links = safe.filterIsInstance<MarkdownInline.Link>()
        assertEquals(2, links.size)
        assertEquals("https://example.com/path", links[0].url)
        assertEquals("mailto:a@b.com", links[1].url)
    }

    @Test
    fun avoidsUnderscoreItalicInsideSnakeCaseWords() {
        val spans = MarkdownParser.parseInlines("Keep foo_bar_baz intact and _this_ italic")
        val italics = spans.filterIsInstance<MarkdownInline.Italic>()
        assertEquals(1, italics.size)
        assertEquals("this", MarkdownParser.flattenInlines(italics.single().children))
    }

    @Test
    fun ignoresChecklistSyntaxInsideFencedCodeBlocks() {
        val md = """
            ```md
            - [ ] Not a real checklist item
            ```
            - [ ] Real item
        """.trimIndent()
        val doc = MarkdownParser.parse(md)
        assertEquals(ChecklistSummary(0, 1), doc.checklistSummary)
        assertEquals("Real item", doc.checklistItems.single().rawText)
    }
}
