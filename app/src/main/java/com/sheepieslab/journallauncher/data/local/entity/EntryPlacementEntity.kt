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

package com.sheepieslab.journallauncher.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus

@Entity(
    tableName = "entry_placements",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["entryId", "sequenceIndex"], unique = true),
        Index(value = ["entryId", "isActive"]),
        Index(value = ["logScope", "logDate"]),
        Index(value = ["logScope", "yearMonth"]),
        Index(value = ["isActive", "logScope", "logDate"])
    ]
)
data class EntryPlacementEntity(
    @PrimaryKey
    val id: String,
    val entryId: String,
    val logScope: LogScope,
    val logDate: String,
    val yearMonth: String,
    val hasSpecificDay: Boolean,
    val placementStatus: TaskStatus,
    val sequenceIndex: Int,
    val isActive: Boolean,
    val sortOrder: Int,
    val createdAtEpochMs: Long
)
