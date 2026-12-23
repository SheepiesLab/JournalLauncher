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
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.TaskStatus

@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["collectionId"]),
        Index(value = ["status"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey
    val id: String,
    val collectionId: String? = null,
    val type: BulletType,
    val status: TaskStatus,
    val content: String,
    val details: String? = null,
    val eventTimeMinutes: Int? = null,
    val isPriority: Boolean = false,
    val isInspiration: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
