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

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val userSerialNumber: Long,
    val label: String,
    val isWorkProfile: Boolean
) {
    val appKey: String
        get() = LinkedApp.formatAppKey(packageName, activityName, userSerialNumber)

    fun toLinkedApp(sortOrder: Int = 0): LinkedApp = LinkedApp(
        packageName = packageName,
        activityName = activityName,
        userSerialNumber = userSerialNumber,
        cachedLabel = label,
        sortOrder = sortOrder
    )
}
