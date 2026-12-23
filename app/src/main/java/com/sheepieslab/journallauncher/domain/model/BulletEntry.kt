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

package com.sheepieslab.journallauncher.domain.model

import java.time.LocalDate
import java.time.YearMonth

enum class BulletType {
    TASK,
    EVENT,
    NOTE
}

enum class TaskStatus {
    OPEN,
    COMPLETED,
    MIGRATED,
    SCHEDULED,
    CANCELLED
}

enum class LogScope {
    DAILY,
    MONTHLY,
    FUTURE,
    COLLECTION
}

data class LinkedApp(
    val id: Long = 0L,
    val packageName: String,
    val activityName: String,
    val userSerialNumber: Long,
    val cachedLabel: String,
    val sortOrder: Int = 0
) {
    val appKey: String
        get() = formatAppKey(packageName, activityName, userSerialNumber)

    companion object {
        fun formatAppKey(
            packageName: String,
            activityName: String,
            userSerialNumber: Long
        ): String = "$packageName/$activityName/$userSerialNumber"
    }
}

data class EntryPlacement(
    val id: String,
    val entryId: String,
    val logScope: LogScope,
    val logDate: LocalDate,
    val yearMonth: YearMonth = YearMonth.from(logDate),
    val hasSpecificDay: Boolean = true,
    val placementStatus: TaskStatus = TaskStatus.OPEN,
    val sequenceIndex: Int = 0,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = 0L
)

data class BulletEntry(
    val id: String,
    val placementId: String = id,
    val isActivePlacement: Boolean = true,
    val logDate: LocalDate,
    val yearMonth: YearMonth = YearMonth.from(logDate),
    val logScope: LogScope = LogScope.DAILY,
    val hasSpecificDay: Boolean = true,
    val collectionId: String? = null,
    val type: BulletType,
    val status: TaskStatus,
    val canonicalStatus: TaskStatus = status,
    val content: String,
    val details: String? = null,
    val eventTimeMinutes: Int? = null,
    val isPriority: Boolean = false,
    val isInspiration: Boolean = false,
    val sortOrder: Int = 0,
    val linkedApps: List<LinkedApp> = emptyList(),
    val placements: List<EntryPlacement> = emptyList(),
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    val isActionableOpenTask: Boolean
        get() = type == BulletType.TASK &&
            isActivePlacement &&
            canonicalStatus == TaskStatus.OPEN
}
