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

object MarkdownParser {

    internal val FENCE_REGEX = Regex("""^\s*```(\S*)\s*$""")
    private val HR_REGEX = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+?)\s*$""")
    internal val CHECKLIST_REGEX = Regex("""^([ \t]*)([-*+])\s+\[([ xX])\]\s*(.*)$""")
    private val BULLET_REGEX = Regex("""^([ \t]*)[-*+]\s+(.+)$""")
    private val ORDERED_REGEX = Regex("""^([ \t]*)(\d+)\.\s+(.+)$""")
    private val BLOCKQUOTE_REGEX = Regex("""^\s*>\s?(.*)$""")

    private val BARE_URL_REGEX = Regex("""^https?://[^\s<>()]+""")
    private val SAFE_SCHEMES = listOf("http://", "https://", "mailto:", "tel:")

    fun parse(raw: String?): MarkdownDocument {
        if (raw.isNullOrBlank()) return MarkdownDocument.EMPTY

        val lines = raw.split('\n').map { it.removeSuffix("\r") }
        val blocks = mutableListOf<MarkdownBlock>()
        val checklistItems = mutableListOf<ChecklistItemRef>()
        val paragraphBuffer = mutableListOf<String>()
        val quoteBuffer = mutableListOf<String>()

        var inCodeBlock = false
        var codeLanguage: String? = null
        val codeBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                val joined = paragraphBuffer.joinToString("\n")
                blocks.add(MarkdownBlock.Paragraph(parseInlines(joined)))
                paragraphBuffer.clear()
            }
        }

        fun flushQuote() {
            if (quoteBuffer.isNotEmpty()) {
                val joined = quoteBuffer.joinToString("\n")
                blocks.add(MarkdownBlock.Blockquote(parseInlines(joined)))
                quoteBuffer.clear()
            }
        }

        fun flushCodeBlock() {
            blocks.add(MarkdownBlock.CodeBlock(codeLanguage, codeBuffer.joinToString("\n")))
            inCodeBlock = false
            codeLanguage = null
            codeBuffer.clear()
        }

        lines.forEachIndexed { lineIndex, line ->
            val fenceMatch = FENCE_REGEX.matchEntire(line)
            if (fenceMatch != null) {
                if (inCodeBlock) {
                    flushCodeBlock()
                } else {
                    flushParagraph()
                    flushQuote()
                    inCodeBlock = true
                    codeLanguage = fenceMatch.groupValues[1].takeIf { it.isNotBlank() }
                }
                return@forEachIndexed
            }

            if (inCodeBlock) {
                codeBuffer.add(line)
                return@forEachIndexed
            }

            if (line.isBlank()) {
                flushParagraph()
                flushQuote()
                return@forEachIndexed
            }

            val quoteMatch = BLOCKQUOTE_REGEX.matchEntire(line)
            if (quoteMatch != null) {
                flushParagraph()
                quoteBuffer.add(quoteMatch.groupValues[1])
                return@forEachIndexed
            } else {
                flushQuote()
            }

            if (HR_REGEX.matches(line)) {
                flushParagraph()
                blocks.add(MarkdownBlock.HorizontalRule)
                return@forEachIndexed
            }

            val headingMatch = HEADING_REGEX.matchEntire(line)
            if (headingMatch != null) {
                flushParagraph()
                val level = headingMatch.groupValues[1].length
                blocks.add(MarkdownBlock.Heading(level, parseInlines(headingMatch.groupValues[2])))
                return@forEachIndexed
            }

            val checklistMatch = CHECKLIST_REGEX.matchEntire(line)
            if (checklistMatch != null) {
                flushParagraph()
                val indentLevel = computeIndentLevel(checklistMatch.groupValues[1])
                val checked = checklistMatch.groupValues[3].equals("x", ignoreCase = true)
                val body = checklistMatch.groupValues[4]
                val ref = ChecklistItemRef(
                    lineIndex = lineIndex,
                    indentLevel = indentLevel,
                    checked = checked,
                    rawText = body,
                    inlines = parseInlines(body)
                )
                checklistItems.add(ref)
                blocks.add(MarkdownBlock.ChecklistItem(ref))
                return@forEachIndexed
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                val indentLevel = computeIndentLevel(bulletMatch.groupValues[1])
                blocks.add(MarkdownBlock.BulletItem(indentLevel, parseInlines(bulletMatch.groupValues[2])))
                return@forEachIndexed
            }

            val orderedMatch = ORDERED_REGEX.matchEntire(line)
            if (orderedMatch != null) {
                flushParagraph()
                val indentLevel = computeIndentLevel(orderedMatch.groupValues[1])
                val number = orderedMatch.groupValues[2].toIntOrNull() ?: 1
                blocks.add(MarkdownBlock.OrderedItem(indentLevel, number, parseInlines(orderedMatch.groupValues[3])))
                return@forEachIndexed
            }

            paragraphBuffer.add(line)
        }

        if (inCodeBlock) flushCodeBlock()
        flushParagraph()
        flushQuote()

        val completedCount = checklistItems.count { it.checked }
        val summary = ChecklistSummary(completed = completedCount, total = checklistItems.size)

        val nonChecklistPreviewLines = blocks.mapNotNull { block ->
            when (block) {
                is MarkdownBlock.Heading -> flattenInlines(block.inlines)
                is MarkdownBlock.Paragraph -> flattenInlines(block.inlines)
                is MarkdownBlock.BulletItem -> flattenInlines(block.inlines)
                is MarkdownBlock.OrderedItem -> "${block.number}. ${flattenInlines(block.inlines)}"
                is MarkdownBlock.Blockquote -> flattenInlines(block.inlines)
                is MarkdownBlock.CodeBlock -> block.code.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
                is MarkdownBlock.ChecklistItem, MarkdownBlock.HorizontalRule -> null
            }?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
        }

        val hasNonChecklistContent = nonChecklistPreviewLines.isNotEmpty()
        val plainPreview = if (hasNonChecklistContent) {
            nonChecklistPreviewLines.joinToString(" · ")
        } else {
            val sampleItem = checklistItems.firstOrNull { !it.checked } ?: checklistItems.firstOrNull()
            sampleItem?.let { flattenInlines(it.inlines).trim() }.orEmpty()
        }

        return MarkdownDocument(
            blocks = blocks,
            checklistItems = checklistItems,
            checklistSummary = summary,
            plainTextPreview = plainPreview,
            hasNonChecklistContent = hasNonChecklistContent
        )
    }

    internal fun computeIndentLevel(whitespace: String): Int {
        var spaces = 0
        whitespace.forEach { ch ->
            spaces += if (ch == '\t') 2 else 1
        }
        return (spaces / 2).coerceAtMost(4)
    }

    internal fun computeRawIndentSpaces(whitespace: String): Int {
        var spaces = 0
        whitespace.forEach { ch ->
            spaces += if (ch == '\t') 2 else 1
        }
        return spaces
    }

    fun isSafeUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return SAFE_SCHEMES.any { trimmed.startsWith(it) }
    }

    fun parseInlines(input: String): List<MarkdownInline> {
        if (input.isEmpty()) return emptyList()
        val result = mutableListOf<MarkdownInline>()
        val textBuffer = StringBuilder()
        var i = 0

        fun flushText() {
            if (textBuffer.isNotEmpty()) {
                result.add(MarkdownInline.Text(textBuffer.toString()))
                textBuffer.setLength(0)
            }
        }

        while (i < input.length) {
            val ch = input[i]

            // 1. Inline code: `code`
            if (ch == '`') {
                val close = input.indexOf('`', i + 1)
                if (close > i + 1) {
                    flushText()
                    result.add(MarkdownInline.Code(input.substring(i + 1, close)))
                    i = close + 1
                    continue
                }
            }

            // 2. Markdown link: [label](url)
            if (ch == '[') {
                val parsedLink = tryParseLink(input, i)
                if (parsedLink != null) {
                    flushText()
                    result.add(parsedLink.first)
                    i = parsedLink.second
                    continue
                }
            }

            // 3. Bare URL: https://...
            if (ch == 'h' && (input.startsWith("https://", i) || input.startsWith("http://", i))) {
                val urlMatch = BARE_URL_REGEX.find(input.substring(i))
                if (urlMatch != null) {
                    var url = urlMatch.value
                    while (url.isNotEmpty() && url.last() in charArrayOf('.', ',', ';', ':', '!', '?')) {
                        url = url.dropLast(1)
                    }
                    if (isSafeUrl(url)) {
                        flushText()
                        result.add(MarkdownInline.Link(label = url, url = url))
                        i += url.length
                        continue
                    }
                }
            }

            // 4. Bold: **text** or __text__
            if (input.startsWith("**", i) || input.startsWith("__", i)) {
                val delim = input.substring(i, i + 2)
                val close = input.indexOf(delim, i + 2)
                if (close > i + 2 && (delim != "__" || isWordBoundaryBefore(input, i) && isWordBoundaryAfter(input, close + 2))) {
                    flushText()
                    result.add(MarkdownInline.Bold(parseInlines(input.substring(i + 2, close))))
                    i = close + 2
                    continue
                }
            }

            // 5. Strikethrough: ~~text~~
            if (input.startsWith("~~", i)) {
                val close = input.indexOf("~~", i + 2)
                if (close > i + 2) {
                    flushText()
                    result.add(MarkdownInline.Strikethrough(parseInlines(input.substring(i + 2, close))))
                    i = close + 2
                    continue
                }
            }

            // 6. Italic: *text* or _text_
            if (ch == '*' || (ch == '_' && isWordBoundaryBefore(input, i))) {
                val close = findClosingSingleDelim(input, i + 1, ch)
                if (close > i + 1 && (ch != '_' || isWordBoundaryAfter(input, close + 1))) {
                    flushText()
                    result.add(MarkdownInline.Italic(parseInlines(input.substring(i + 1, close))))
                    i = close + 1
                    continue
                }
            }

            textBuffer.append(ch)
            i++
        }

        flushText()
        return result
    }

    private fun tryParseLink(input: String, start: Int): Pair<MarkdownInline, Int>? {
        val labelEnd = input.indexOf(']', start + 1)
        if (labelEnd <= start + 1 || labelEnd + 1 >= input.length || input[labelEnd + 1] != '(') {
            return null
        }
        val urlStart = labelEnd + 2
        var depth = 1
        var j = urlStart
        while (j < input.length && depth > 0) {
            when (input[j]) {
                '(' -> depth++
                ')' -> depth--
            }
            if (depth > 0) j++
        }
        if (depth != 0) return null
        val label = input.substring(start + 1, labelEnd)
        val url = input.substring(urlStart, j).trim()
        val inline = if (isSafeUrl(url)) {
            MarkdownInline.Link(label = label, url = url)
        } else {
            MarkdownInline.Text(input.substring(start, j + 1))
        }
        return inline to (j + 1)
    }

    private fun findClosingSingleDelim(input: String, start: Int, delim: Char): Int {
        var i = start
        while (i < input.length) {
            if (input[i] == '`') {
                val codeEnd = input.indexOf('`', i + 1)
                if (codeEnd > i) {
                    i = codeEnd + 1
                    continue
                }
            }
            if (input[i] == delim) {
                val nextIsSame = i + 1 < input.length && input[i + 1] == delim
                val prevIsSame = i > start && input[i - 1] == delim
                if (!nextIsSame && !prevIsSame) return i
            }
            i++
        }
        return -1
    }

    private fun isWordBoundaryBefore(input: String, index: Int): Boolean =
        index == 0 || !input[index - 1].isLetterOrDigit()

    private fun isWordBoundaryAfter(input: String, index: Int): Boolean =
        index >= input.length || !input[index].isLetterOrDigit()

    fun flattenInlines(inlines: List<MarkdownInline>): String = buildString {
        inlines.forEach { span ->
            when (span) {
                is MarkdownInline.Text -> append(span.value)
                is MarkdownInline.Bold -> append(flattenInlines(span.children))
                is MarkdownInline.Italic -> append(flattenInlines(span.children))
                is MarkdownInline.Strikethrough -> append(flattenInlines(span.children))
                is MarkdownInline.Code -> append(span.value)
                is MarkdownInline.Link -> append(span.label)
            }
        }
    }
}
