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

enum class JournalViewScope(val label: String) {
    FUTURE("Future"),
    MONTHLY("Monthly"),
    DAILY("Daily")
}

enum class MonthlySubTab(val label: String) {
    CALENDAR("Calendar"),
    TASKS("Tasks")
}

enum class MoveMode(val symbol: String, val label: String) {
    MIGRATE(">", "Migrate"),
    SCHEDULE("<", "Schedule");

    fun toSourceStatus(): TaskStatus = when (this) {
        MIGRATE -> TaskStatus.MIGRATED
        SCHEDULE -> TaskStatus.SCHEDULED
    }
}

sealed interface MoveDestination {
    val scope: LogScope
    val logDate: LocalDate
    val yearMonth: YearMonth
    val hasSpecificDay: Boolean

    data class Daily(val date: LocalDate) : MoveDestination {
        override val scope: LogScope = LogScope.DAILY
        override val logDate: LocalDate = date
        override val yearMonth: YearMonth = YearMonth.from(date)
        override val hasSpecificDay: Boolean = true
    }

    data class MonthlyTask(override val yearMonth: YearMonth) : MoveDestination {
        override val scope: LogScope = LogScope.MONTHLY
        override val logDate: LocalDate = yearMonth.atDay(1)
        override val hasSpecificDay: Boolean = false
    }

    data class MonthlyCalendar(val date: LocalDate) : MoveDestination {
        override val scope: LogScope = LogScope.MONTHLY
        override val logDate: LocalDate = date
        override val yearMonth: YearMonth = YearMonth.from(date)
        override val hasSpecificDay: Boolean = true
    }

    data class Future(
        override val yearMonth: YearMonth,
        val specificDay: LocalDate? = null
    ) : MoveDestination {
        override val scope: LogScope = LogScope.FUTURE
        override val logDate: LocalDate = specificDay ?: yearMonth.atDay(1)
        override val hasSpecificDay: Boolean = specificDay != null
    }
}

data class MovePlacementResult(
    val entryId: String,
    val previousActive: EntryPlacement,
    val newActive: EntryPlacement
)

data class PlacementLineageRecord(
    val placementId: String,
    val entryId: String,
    val logScope: LogScope,
    val logDate: LocalDate,
    val yearMonth: YearMonth,
    val hasSpecificDay: Boolean,
    val placementStatus: TaskStatus,
    val canonicalStatus: TaskStatus,
    val sequenceIndex: Int,
    val isActive: Boolean
)

data class LineageHop(
    val placementId: String,
    val entryId: String,
    val scope: LogScope,
    val date: LocalDate,
    val yearMonth: YearMonth,
    val hasSpecificDay: Boolean,
    val status: TaskStatus,
    val isActive: Boolean
)

data class EntryLineageInfo(
    val entryId: String,
    val originPlacementId: String?,
    val originLabel: String?,
    val isOriginNavigable: Boolean,
    val forwardTargetPlacementId: String?,
    val forwardLabel: String?,
    val forwardTerminalStatus: TaskStatus?,
    val isForwardNavigable: Boolean,
    val chain: List<LineageHop>
)
