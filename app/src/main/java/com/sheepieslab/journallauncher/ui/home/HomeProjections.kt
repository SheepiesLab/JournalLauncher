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

package com.sheepieslab.journallauncher.ui.home

import com.sheepieslab.journallauncher.data.prefs.LauncherPreferences
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

internal fun BulletEntry.isVisibleWhenHidingCompleted(hideCompleted: Boolean): Boolean =
    !hideCompleted || (status != TaskStatus.COMPLETED && status != TaskStatus.CANCELLED)

internal fun futureToMonthlyDestination(
    entry: BulletEntry,
    targetMonth: YearMonth
): MoveDestination = if (entry.hasSpecificDay) {
    val destDate = if (entry.yearMonth == targetMonth) {
        entry.logDate
    } else {
        targetMonth.atDay(entry.logDate.dayOfMonth.coerceAtMost(targetMonth.lengthOfMonth()))
    }
    MoveDestination.MonthlyCalendar(destDate)
} else {
    MoveDestination.MonthlyTask(targetMonth)
}

internal fun buildMonthlyCalendarDays(
    yearMonth: YearMonth,
    today: LocalDate,
    monthlyEntries: List<BulletEntry>,
    dailyEntries: List<BulletEntry>
): List<MonthlyCalendarDay> {
    val monthlyByDate = monthlyEntries.filter { it.hasSpecificDay }.groupBy { it.logDate }
    val dailyByDate = dailyEntries.groupBy { it.logDate }
    return (1..yearMonth.lengthOfMonth()).map { day ->
        val date = yearMonth.atDay(day)
        val dailyForDay = dailyByDate[date].orEmpty()
        val dailyTasks = dailyForDay.filter { it.type == BulletType.TASK && it.isActivePlacement }
        MonthlyCalendarDay(
            date = date,
            isToday = date == today,
            monthlyEntries = sortEntriesWithResolvedAtBottom(monthlyByDate[date].orEmpty()),
            dailyEvents = dailyForDay.filter { it.type == BulletType.EVENT && it.isActivePlacement },
            dailyTasksTotal = dailyTasks.size,
            dailyTasksCompleted = dailyTasks.count { it.canonicalStatus == TaskStatus.COMPLETED },
            hasOpenDailyPriority = dailyTasks.any {
                it.canonicalStatus == TaskStatus.OPEN && it.isPriority
            },
            dailyNotesCount = dailyForDay.count { it.type == BulletType.NOTE && it.isActivePlacement }
        )
    }
}

internal fun buildFutureBuckets(
    today: LocalDate,
    horizonMonths: Int,
    futureEntries: List<BulletEntry>,
    hideCompleted: Boolean
): List<FutureMonthBucket> {
    val currentMonth = YearMonth.from(today)
    val filteredEntries = futureEntries.filter { it.isVisibleWhenHidingCompleted(hideCompleted) }
    val byMonth = filteredEntries.groupBy { it.yearMonth }

    val months = sortedSetOf<YearMonth>()
    byMonth.keys.filter { it <= currentMonth }.forEach { months.add(it) }
    for (offset in 0 until horizonMonths) {
        months.add(currentMonth.plusMonths(offset.toLong()))
    }
    byMonth.keys.filter { it > currentMonth }.forEach { months.add(it) }

    return months.map { ym ->
        FutureMonthBucket(
            yearMonth = ym,
            entries = sortEntriesWithResolvedAtBottom(byMonth[ym].orEmpty()),
            isDueOrPast = ym <= currentMonth,
            isCurrentMonth = ym == currentMonth
        )
    }
}

internal fun sortEntriesWithResolvedAtBottom(entries: List<BulletEntry>): List<BulletEntry> =
    entries.sortedBy { entry ->
        when (entry.status) {
            TaskStatus.SCHEDULED -> 1
            TaskStatus.MIGRATED -> 2
            TaskStatus.COMPLETED -> 3
            else -> 0
        }
    }

internal fun resolveDockSlots(
    installedApps: List<InstalledApp>,
    pinnedAppKeys: List<String>,
    slotCount: Int = LauncherPreferences.MAX_PINNED_APPS
): List<InstalledApp?> {
    if (slotCount <= 0) return emptyList()
    val appMap = installedApps.associateBy { it.appKey }
    if ("" in pinnedAppKeys) {
        return List(slotCount) { appMap[pinnedAppKeys.getOrNull(it)] }
    }
    val resolved: List<InstalledApp> = if (pinnedAppKeys.isNotEmpty()) {
        val matched = pinnedAppKeys
            .distinct()
            .take(slotCount)
            .mapNotNull { appMap[it] }
        matched.ifEmpty { pickDefaultDockApps(installedApps, slotCount) }
    } else {
        pickDefaultDockApps(installedApps, slotCount)
    }
    return List(slotCount) { idx -> resolved.getOrNull(idx) }
}

private fun pickDefaultDockApps(
    installedApps: List<InstalledApp>,
    slotCount: Int
): List<InstalledApp> {
    val personalApps = installedApps.filterNot { it.isWorkProfile }
    val chosen = mutableListOf<InstalledApp>()
    val chosenKeys = mutableSetOf<String>()

    val priorityGroups: List<(InstalledApp) -> Boolean> = listOf(
        { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val label = app.label.lowercase(Locale.ROOT)
            pkg.contains("dialer") || pkg.contains("phone") || label == "phone"
        },
        { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val label = app.label.lowercase(Locale.ROOT)
            pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms") || label == "messages"
        },
        { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val label = app.label.lowercase(Locale.ROOT)
            pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("firefox") || label == "chrome"
        },
        { app ->
            val pkg = app.packageName.lowercase(Locale.ROOT)
            val label = app.label.lowercase(Locale.ROOT)
            pkg.contains("camera") || label == "camera"
        }
    )

    for (matcher in priorityGroups) {
        if (chosen.size >= slotCount) break
        val match = personalApps.firstOrNull { it.appKey !in chosenKeys && matcher(it) }
        if (match != null) {
            chosen.add(match)
            chosenKeys.add(match.appKey)
        }
    }

    for (app in personalApps) {
        if (chosen.size >= slotCount) break
        if (chosenKeys.add(app.appKey)) chosen.add(app)
    }

    for (app in installedApps) {
        if (chosen.size >= slotCount) break
        if (chosenKeys.add(app.appKey)) chosen.add(app)
    }

    return chosen
}

internal fun replaceDockSlotKey(
    currentSlotKeys: List<String?>,
    slotIndex: Int,
    newAppKey: String,
    slotCount: Int = LauncherPreferences.MAX_PINNED_APPS
): List<String> {
    val slots = MutableList<String?>(slotCount) { idx -> currentSlotKeys.getOrNull(idx) }
    if (slotIndex in 0 until slotCount) {
        val existingIdx = slots.indexOf(newAppKey)
        if (existingIdx >= 0 && existingIdx != slotIndex) {
            val previous = slots[slotIndex]
            slots[slotIndex] = newAppKey
            slots[existingIdx] = previous
        } else {
            slots[slotIndex] = newAppKey
        }
    }
    return slots.map { it.orEmpty() }.dropLastWhile { it.isEmpty() }
}
