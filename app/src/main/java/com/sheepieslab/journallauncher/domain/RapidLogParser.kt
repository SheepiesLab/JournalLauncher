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

package com.sheepieslab.journallauncher.domain

import com.sheepieslab.journallauncher.domain.model.BulletType

data class ParsedRapidLog(
    val type: BulletType,
    val isPriority: Boolean,
    val isInspiration: Boolean,
    val content: String
)

data class PrefixDetection(
    val type: BulletType? = null,
    val isPriority: Boolean = false,
    val isInspiration: Boolean = false,
    val remainingText: String
)

object RapidLogParser {

    private val taskPrefixes = listOf("[] ", "• ", ". ")
    private val eventPrefixes = listOf("○ ", "o ", "O ")
    private val notePrefixes = listOf("– ", "- ")

    fun parse(
        rawInput: String,
        defaultType: BulletType = BulletType.TASK
    ): ParsedRapidLog {
        val detection = detectLeadingPrefix(rawInput)
        return ParsedRapidLog(
            type = detection.type ?: defaultType,
            isPriority = detection.isPriority,
            isInspiration = detection.isInspiration,
            content = detection.remainingText.trim()
        )
    }

    /**
     * Detects leading signifiers (`*`, `!`) and bullet prefixes (`. `, `o `, `- `, etc.)
     * in any order so typing shorthand in the composer updates the UI live.
     */
    fun detectLeadingPrefix(rawInput: String): PrefixDetection {
        var remaining = rawInput.trimStart()
        var detectedType: BulletType? = null
        var isPriority = false
        var isInspiration = false

        var progressed = true
        while (progressed && remaining.isNotEmpty()) {
            progressed = false

            // Consume leading signifiers (* or !) optionally followed by whitespace or another signifier.
            when {
                remaining.startsWith("*") -> {
                    val nextChar = remaining.getOrNull(1)
                    if (nextChar == null || nextChar.isWhitespace() || nextChar == '!' || nextChar == '*' || startsWithBulletPrefix(remaining.drop(1))) {
                        isPriority = true
                        remaining = remaining.drop(1).trimStart()
                        progressed = true
                    }
                }
                remaining.startsWith("!") -> {
                    val nextChar = remaining.getOrNull(1)
                    if (nextChar == null || nextChar.isWhitespace() || nextChar == '*' || nextChar == '!' || startsWithBulletPrefix(remaining.drop(1))) {
                        isInspiration = true
                        remaining = remaining.drop(1).trimStart()
                        progressed = true
                    }
                }
            }

            if (progressed) continue

            if (detectedType == null) {
                val matchedTask = taskPrefixes.firstOrNull { remaining.startsWith(it) }
                val matchedEvent = eventPrefixes.firstOrNull { remaining.startsWith(it) }
                val matchedNote = notePrefixes.firstOrNull { remaining.startsWith(it) }

                when {
                    matchedTask != null -> {
                        detectedType = BulletType.TASK
                        remaining = remaining.removePrefix(matchedTask).trimStart()
                        progressed = true
                    }
                    matchedEvent != null -> {
                        detectedType = BulletType.EVENT
                        remaining = remaining.removePrefix(matchedEvent).trimStart()
                        progressed = true
                    }
                    matchedNote != null -> {
                        detectedType = BulletType.NOTE
                        remaining = remaining.removePrefix(matchedNote).trimStart()
                        progressed = true
                    }
                }
            }
        }

        return PrefixDetection(
            type = detectedType,
            isPriority = isPriority,
            isInspiration = isInspiration,
            remainingText = remaining
        )
    }

    private fun startsWithBulletPrefix(text: String): Boolean {
        val trimmed = text.trimStart()
        return taskPrefixes.any { trimmed.startsWith(it) } ||
            eventPrefixes.any { trimmed.startsWith(it) } ||
            notePrefixes.any { trimmed.startsWith(it) }
    }
}
