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

object MarkdownChecklistMutator {

    private val CHECKLIST_CAPTURE_REGEX = Regex("""^([ \t]*[-*+]\s+\[)([ xX])(\].*)$""")

    fun toggleChecklistItem(markdown: String, lineIndex: Int): ChecklistToggleResult {
        val previousSummary = MarkdownParser.parse(markdown).checklistSummary
        val lines = markdown.split('\n').toMutableList()
        if (lineIndex !in lines.indices) {
            return ChecklistToggleResult(
                updatedMarkdown = markdown,
                previousSummary = previousSummary,
                newSummary = previousSummary,
                justCompletedAll = false
            )
        }

        val originalLine = lines[lineIndex]
        val hasCr = originalLine.endsWith('\r')
        val cleanLine = if (hasCr) originalLine.dropLast(1) else originalLine
        val match = CHECKLIST_CAPTURE_REGEX.matchEntire(cleanLine)
            ?: return ChecklistToggleResult(
                updatedMarkdown = markdown,
                previousSummary = previousSummary,
                newSummary = previousSummary,
                justCompletedAll = false
            )

        val currentMark = match.groupValues[2]
        val nextMark = if (currentMark.equals("x", ignoreCase = true)) " " else "x"
        val updatedLine = "${match.groupValues[1]}$nextMark${match.groupValues[3]}" + if (hasCr) "\r" else ""
        lines[lineIndex] = updatedLine

        val updatedMarkdown = lines.joinToString("\n")
        val newSummary = MarkdownParser.parse(updatedMarkdown).checklistSummary
        val justCompletedAll = !previousSummary.isAllCompleted && newSummary.isAllCompleted

        return ChecklistToggleResult(
            updatedMarkdown = updatedMarkdown,
            previousSummary = previousSummary,
            newSummary = newSummary,
            justCompletedAll = justCompletedAll
        )
    }

    fun moveCompletedToBottom(markdown: String): String {
        if (markdown.isBlank()) return markdown
        val rawLines = markdown.split('\n')
        val output = mutableListOf<String>()

        var inCodeBlock = false
        var i = 0
        while (i < rawLines.size) {
            val clean = rawLines[i].removeSuffix("\r")
            if (MarkdownParser.FENCE_REGEX.matches(clean)) {
                inCodeBlock = !inCodeBlock
                output.add(rawLines[i])
                i++
                continue
            }
            if (inCodeBlock || !MarkdownParser.CHECKLIST_REGEX.matches(clean)) {
                output.add(rawLines[i])
                i++
                continue
            }

            // Collect contiguous checklist region.
            val regionStart = i
            while (i < rawLines.size) {
                val c = rawLines[i].removeSuffix("\r")
                if (MarkdownParser.FENCE_REGEX.matches(c) || !MarkdownParser.CHECKLIST_REGEX.matches(c)) {
                    break
                }
                i++
            }
            val region = rawLines.subList(regionStart, i)
            output.addAll(sortChecklistRegion(region))
        }

        return output.joinToString("\n")
    }

    private fun sortChecklistRegion(region: List<String>): List<String> {
        data class Group(val isChecked: Boolean, val lines: List<String>)

        val parsed = region.map { raw ->
            val match = MarkdownParser.CHECKLIST_REGEX.matchEntire(raw.removeSuffix("\r"))!!
            val indent = MarkdownParser.computeRawIndentSpaces(match.groupValues[1])
            val checked = match.groupValues[3].equals("x", ignoreCase = true)
            Triple(raw, indent, checked)
        }
        val baseIndent = parsed.minOf { it.second }

        val groups = mutableListOf<Group>()
        var idx = 0
        while (idx < parsed.size) {
            val root = parsed[idx]
            val groupLines = mutableListOf(root.first)
            idx++
            while (idx < parsed.size && parsed[idx].second > baseIndent) {
                groupLines.add(parsed[idx].first)
                idx++
            }
            groups.add(Group(isChecked = root.third, lines = groupLines))
        }

        val unchecked = groups.filterNot { it.isChecked }
        val checked = groups.filter { it.isChecked }
        return (unchecked + checked).flatMap { it.lines }
    }

    fun clearCompleted(markdown: String): String? {
        if (markdown.isBlank()) return null
        val rawLines = markdown.split('\n')
        val kept = mutableListOf<String>()
        var inCodeBlock = false

        rawLines.forEach { raw ->
            val clean = raw.removeSuffix("\r")
            if (MarkdownParser.FENCE_REGEX.matches(clean)) {
                inCodeBlock = !inCodeBlock
                kept.add(raw)
                return@forEach
            }
            if (!inCodeBlock) {
                val match = MarkdownParser.CHECKLIST_REGEX.matchEntire(clean)
                if (match != null && match.groupValues[3].equals("x", ignoreCase = true)) {
                    return@forEach
                }
            }
            kept.add(raw)
        }

        // Collapse multiple consecutive blank lines to a single blank line.
        val collapsed = mutableListOf<String>()
        var lastWasBlank = false
        kept.forEach { line ->
            val isBlank = line.isBlank()
            if (isBlank && lastWasBlank) return@forEach
            collapsed.add(line)
            lastWasBlank = isBlank
        }

        val result = collapsed.joinToString("\n").trim('\n', '\r')
        return result.takeIf { it.isNotBlank() }
    }

    fun appendChecklistItem(markdown: String, text: String): String {
        val cleanedItem = text.trim()
        if (cleanedItem.isEmpty()) return markdown
        return if (markdown.isBlank()) {
            "- [ ] $cleanedItem"
        } else {
            "${markdown.trimEnd('\n', '\r')}\n- [ ] $cleanedItem"
        }
    }
}
