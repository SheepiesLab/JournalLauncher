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

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

object MarkdownEditorController {

    private val CHECKLIST_PREFIX_REGEX = Regex("""^([ \t]*)([-*+])(\s+\[[ xX]\]\s*)(.*)$""")
    private val BULLET_PREFIX_REGEX = Regex("""^([ \t]*)([-*+])(\s+)(.*)$""")
    private val ORDERED_PREFIX_REGEX = Regex("""^([ \t]*)(\d+)\.(\s+)(.*)$""")
    private val QUOTE_PREFIX_REGEX = Regex("""^([ \t]*>)(\s?)(.*)$""")
    private val HEADING_PREFIX_REGEX = Regex("""^(#{1,3})\s+(.*)$""")

    fun onTextChanged(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
        // Guard strictly to single-character newline insertion at a collapsed cursor so
        // IME composition, autocorrect, and multi-char paste are never disturbed.
        val isSingleNewlineInsert = old.selection.collapsed &&
            new.selection.collapsed &&
            new.text.length == old.text.length + 1 &&
            new.selection.start == old.selection.start + 1 &&
            old.selection.start <= old.text.length &&
            new.text[old.selection.start] == '\n'

        if (!isSingleNewlineInsert) return new

        val insertPos = old.selection.start
        val lineStart = old.text.lastIndexOf('\n', insertPos - 1).let { if (it < 0) 0 else it + 1 }
        val prevLine = old.text.substring(lineStart, insertPos)

        // 1. Checklist continuation / exit
        CHECKLIST_PREFIX_REGEX.matchEntire(prevLine)?.let { match ->
            val indent = match.groupValues[1]
            val marker = match.groupValues[2]
            val body = match.groupValues[4]
            return if (body.isBlank()) {
                val updated = old.text.removeRange(lineStart, insertPos)
                TextFieldValue(text = updated, selection = TextRange(lineStart))
            } else {
                val prefix = "$indent$marker [ ] "
                val updated = new.text.substring(0, insertPos + 1) + prefix + new.text.substring(insertPos + 1)
                TextFieldValue(text = updated, selection = TextRange(insertPos + 1 + prefix.length))
            }
        }

        // 2. Unordered bullet continuation / exit
        BULLET_PREFIX_REGEX.matchEntire(prevLine)?.let { match ->
            val indent = match.groupValues[1]
            val marker = match.groupValues[2]
            val body = match.groupValues[4]
            return if (body.isBlank()) {
                val updated = old.text.removeRange(lineStart, insertPos)
                TextFieldValue(text = updated, selection = TextRange(lineStart))
            } else {
                val prefix = "$indent$marker "
                val updated = new.text.substring(0, insertPos + 1) + prefix + new.text.substring(insertPos + 1)
                TextFieldValue(text = updated, selection = TextRange(insertPos + 1 + prefix.length))
            }
        }

        // 3. Ordered list continuation / exit
        ORDERED_PREFIX_REGEX.matchEntire(prevLine)?.let { match ->
            val indent = match.groupValues[1]
            val number = match.groupValues[2].toIntOrNull() ?: 1
            val body = match.groupValues[4]
            return if (body.isBlank()) {
                val updated = old.text.removeRange(lineStart, insertPos)
                TextFieldValue(text = updated, selection = TextRange(lineStart))
            } else {
                val prefix = "$indent${number + 1}. "
                val updated = new.text.substring(0, insertPos + 1) + prefix + new.text.substring(insertPos + 1)
                TextFieldValue(text = updated, selection = TextRange(insertPos + 1 + prefix.length))
            }
        }

        // 4. Blockquote continuation / exit
        QUOTE_PREFIX_REGEX.matchEntire(prevLine)?.let { match ->
            val marker = match.groupValues[1]
            val body = match.groupValues[3]
            return if (body.isBlank()) {
                val updated = old.text.removeRange(lineStart, insertPos)
                TextFieldValue(text = updated, selection = TextRange(lineStart))
            } else {
                val prefix = "$marker "
                val updated = new.text.substring(0, insertPos + 1) + prefix + new.text.substring(insertPos + 1)
                TextFieldValue(text = updated, selection = TextRange(insertPos + 1 + prefix.length))
            }
        }

        return new
    }

    fun toggleChecklist(value: TextFieldValue): TextFieldValue =
        transformSelectedLines(value) { lines ->
            val allChecklist = lines.isNotEmpty() && lines.all { CHECKLIST_PREFIX_REGEX.matches(it) }
            lines.map { line ->
                if (allChecklist) {
                    val m = CHECKLIST_PREFIX_REGEX.matchEntire(line)!!
                    "${m.groupValues[1]}${m.groupValues[4]}"
                } else {
                    when {
                        CHECKLIST_PREFIX_REGEX.matches(line) -> line
                        BULLET_PREFIX_REGEX.matches(line) -> {
                            val m = BULLET_PREFIX_REGEX.matchEntire(line)!!
                            "${m.groupValues[1]}- [ ] ${m.groupValues[4]}"
                        }
                        ORDERED_PREFIX_REGEX.matches(line) -> {
                            val m = ORDERED_PREFIX_REGEX.matchEntire(line)!!
                            "${m.groupValues[1]}- [ ] ${m.groupValues[4]}"
                        }
                        else -> {
                            val leading = line.takeWhile { it == ' ' || it == '\t' }
                            "$leading- [ ] ${line.drop(leading.length)}"
                        }
                    }
                }
            }
        }

    fun toggleBullet(value: TextFieldValue): TextFieldValue =
        transformSelectedLines(value) { lines ->
            val allBullets = lines.isNotEmpty() && lines.all {
                BULLET_PREFIX_REGEX.matches(it) && !CHECKLIST_PREFIX_REGEX.matches(it)
            }
            lines.map { line ->
                if (allBullets) {
                    val m = BULLET_PREFIX_REGEX.matchEntire(line)!!
                    "${m.groupValues[1]}${m.groupValues[4]}"
                } else {
                    when {
                        CHECKLIST_PREFIX_REGEX.matches(line) -> {
                            val m = CHECKLIST_PREFIX_REGEX.matchEntire(line)!!
                            "${m.groupValues[1]}- ${m.groupValues[4]}"
                        }
                        BULLET_PREFIX_REGEX.matches(line) -> line
                        ORDERED_PREFIX_REGEX.matches(line) -> {
                            val m = ORDERED_PREFIX_REGEX.matchEntire(line)!!
                            "${m.groupValues[1]}- ${m.groupValues[4]}"
                        }
                        else -> {
                            val leading = line.takeWhile { it == ' ' || it == '\t' }
                            "$leading- ${line.drop(leading.length)}"
                        }
                    }
                }
            }
        }

    fun cycleHeading(value: TextFieldValue): TextFieldValue =
        transformSelectedLines(value) { lines ->
            lines.map { line ->
                val match = HEADING_PREFIX_REGEX.matchEntire(line)
                if (match == null) {
                    "# $line"
                } else {
                    val level = match.groupValues[1].length
                    val body = match.groupValues[2]
                    when (level) {
                        1 -> "## $body"
                        2 -> "### $body"
                        else -> body
                    }
                }
            }
        }

    fun indentLines(value: TextFieldValue): TextFieldValue =
        transformSelectedLines(value) { lines ->
            lines.map { "  $it" }
        }

    fun outdentLines(value: TextFieldValue): TextFieldValue =
        transformSelectedLines(value) { lines ->
            lines.map { line ->
                when {
                    line.startsWith("  ") -> line.drop(2)
                    line.startsWith("\t") || line.startsWith(" ") -> line.drop(1)
                    else -> line
                }
            }
        }

    fun wrapInline(
        value: TextFieldValue,
        prefix: String,
        suffix: String = prefix,
        placeholder: String = "text"
    ): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(start, text.length)
        val selected = text.substring(start, end)

        // Unwrap if surrounding text already has prefix/suffix.
        if (start >= prefix.length &&
            end + suffix.length <= text.length &&
            text.substring(start - prefix.length, start) == prefix &&
            text.substring(end, end + suffix.length) == suffix
        ) {
            val updated = text.substring(0, start - prefix.length) +
                selected +
                text.substring(end + suffix.length)
            return TextFieldValue(
                text = updated,
                selection = TextRange(start - prefix.length, end - prefix.length)
            )
        }

        // Unwrap if selected text itself contains prefix...suffix.
        if (selected.length >= prefix.length + suffix.length &&
            selected.startsWith(prefix) &&
            selected.endsWith(suffix)
        ) {
            val inner = selected.substring(prefix.length, selected.length - suffix.length)
            val updated = text.substring(0, start) + inner + text.substring(end)
            return TextFieldValue(
                text = updated,
                selection = TextRange(start, start + inner.length)
            )
        }

        val inner = selected.ifEmpty { placeholder }
        val replacement = "$prefix$inner$suffix"
        val updated = text.substring(0, start) + replacement + text.substring(end)
        val innerStart = start + prefix.length
        return TextFieldValue(
            text = updated,
            selection = TextRange(innerStart, innerStart + inner.length)
        )
    }

    fun insertLink(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(start, text.length)
        val selected = text.substring(start, end)

        return if (selected.startsWith("http://", ignoreCase = true) ||
            selected.startsWith("https://", ignoreCase = true)
        ) {
            val replacement = "[link]($selected)"
            val updated = text.substring(0, start) + replacement + text.substring(end)
            TextFieldValue(updated, TextRange(start + 1, start + 5))
        } else {
            val label = selected.ifEmpty { "link" }
            val replacement = "[$label](https://)"
            val updated = text.substring(0, start) + replacement + text.substring(end)
            val urlStart = start + label.length + 3
            TextFieldValue(updated, TextRange(urlStart, urlStart + "https://".length))
        }
    }

    private fun transformSelectedLines(
        value: TextFieldValue,
        transform: (List<String>) -> List<String>
    ): TextFieldValue {
        val text = value.text
        val selStart = value.selection.min.coerceIn(0, text.length)
        val selEnd = value.selection.max.coerceIn(selStart, text.length)

        val blockStart = if (selStart == 0) 0 else text.lastIndexOf('\n', selStart - 1).let { if (it < 0) 0 else it + 1 }
        val blockEnd = text.indexOf('\n', selEnd).let { if (it < 0) text.length else it }

        val segment = text.substring(blockStart, blockEnd)
        val oldLines = segment.split('\n')
        val newLines = transform(oldLines)
        val newSegment = newLines.joinToString("\n")
        val updatedText = text.substring(0, blockStart) + newSegment + text.substring(blockEnd)

        val newSelection = if (oldLines.size == 1 && value.selection.collapsed) {
            val delta = newSegment.length - segment.length
            val cursor = (selStart + delta).coerceIn(blockStart, blockStart + newSegment.length)
            TextRange(cursor)
        } else {
            TextRange(blockStart, blockStart + newSegment.length)
        }
        return TextFieldValue(text = updatedText, selection = newSelection)
    }
}
