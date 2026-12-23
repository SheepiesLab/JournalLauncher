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

package com.sheepieslab.journallauncher.data.local

import androidx.room.TypeConverter
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromBulletType(value: BulletType): String = value.name

    @TypeConverter
    fun toBulletType(value: String): BulletType = BulletType.valueOf(value)

    @TypeConverter
    fun fromTaskStatus(value: TaskStatus): String = value.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus = TaskStatus.valueOf(value)

    @TypeConverter
    fun fromLogScope(value: LogScope): String = value.name

    @TypeConverter
    fun toLogScope(value: String): LogScope = LogScope.valueOf(value)
}
