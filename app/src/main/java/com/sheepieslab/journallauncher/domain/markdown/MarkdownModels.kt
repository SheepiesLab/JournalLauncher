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

package com.sheepieslab.journallauncher.domain.markdown

data class ChecklistSummary(
    val completed: Int,
    val total: Int
) {
    val hasItems: Boolean
        get() = total > 0

    val isAllCompleted: Boolean
        get() = total > 0 && completed == total
}

data class ChecklistItemRef(
    val lineIndex: Int,
    val indentLevel: Int,
    val checked: Boolean,
    val rawText: String,
    val inlines: List<MarkdownInline>
)

data class ChecklistToggleResult(
    val updatedMarkdown: String,
    val previousSummary: ChecklistSummary,
    val newSummary: ChecklistSummary,
    val justCompletedAll: Boolean
)

sealed interface MarkdownBlock {
    data class Heading(
        val level: Int,
        val inlines: List<MarkdownInline>
    ) : MarkdownBlock

    data class Paragraph(
        val inlines: List<MarkdownInline>
    ) : MarkdownBlock

    data class ChecklistItem(
        val item: ChecklistItemRef
    ) : MarkdownBlock

    data class BulletItem(
        val indentLevel: Int,
        val inlines: List<MarkdownInline>
    ) : MarkdownBlock

    data class OrderedItem(
        val indentLevel: Int,
        val number: Int,
        val inlines: List<MarkdownInline>
    ) : MarkdownBlock

    data class Blockquote(
        val inlines: List<MarkdownInline>
    ) : MarkdownBlock

    data class CodeBlock(
        val language: String?,
        val code: String
    ) : MarkdownBlock

    data object HorizontalRule : MarkdownBlock
}

sealed interface MarkdownInline {
    data class Text(val value: String) : MarkdownInline
    data class Bold(val children: List<MarkdownInline>) : MarkdownInline
    data class Italic(val children: List<MarkdownInline>) : MarkdownInline
    data class Strikethrough(val children: List<MarkdownInline>) : MarkdownInline
    data class Code(val value: String) : MarkdownInline
    data class Link(val label: String, val url: String) : MarkdownInline
}

data class MarkdownDocument(
    val blocks: List<MarkdownBlock> = emptyList(),
    val checklistItems: List<ChecklistItemRef> = emptyList(),
    val checklistSummary: ChecklistSummary = ChecklistSummary(0, 0),
    val plainTextPreview: String = "",
    val hasNonChecklistContent: Boolean = false
) {
    val isEmpty: Boolean
        get() = blocks.isEmpty()

    companion object {
        val EMPTY = MarkdownDocument()
    }
}
