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

package com.sheepieslab.journallauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoveEntrySheet(
    entry: BulletEntry,
    today: LocalDate,
    initialMode: MoveMode,
    onConfirm: (MoveDestination, MoveMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = remember { Locale.getDefault() }
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val shortMonthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM", locale) }
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", locale) }

    val currentMonth = remember(today) { YearMonth.from(today) }
    val nextMonth = remember(currentMonth) { currentMonth.plusMonths(1) }

    var mode by remember(entry, initialMode) { mutableStateOf(initialMode) }
    var targetScope by remember(entry, initialMode) {
        mutableStateOf(
            when {
                entry.logScope == LogScope.FUTURE -> LogScope.MONTHLY
                initialMode == MoveMode.SCHEDULE && entry.logScope == LogScope.MONTHLY -> LogScope.FUTURE
                else -> LogScope.DAILY
            }
        )
    }
    var selectedDailyDate by remember(entry, today) {
        mutableStateOf(
            when {
                entry.logScope == LogScope.DAILY -> maxOf(today, entry.logDate.plusDays(1))
                entry.hasSpecificDay && entry.logDate >= today -> entry.logDate
                else -> today
            }
        )
    }
    var selectedMonth by remember(entry, currentMonth) {
        mutableStateOf(
            when (entry.logScope) {
                LogScope.FUTURE -> maxOf(currentMonth, entry.yearMonth)
                LogScope.MONTHLY -> entry.yearMonth.plusMonths(1)
                else -> currentMonth
            }
        )
    }
    var monthlyHasSpecificDay by remember(entry) { mutableStateOf(entry.hasSpecificDay && entry.logScope == LogScope.FUTURE) }
    var selectedMonthlyDay by remember(entry, today) {
        mutableStateOf(
            if (entry.hasSpecificDay) entry.logDate else today
        )
    }
    var selectedFutureMonth by remember(entry, nextMonth) {
        mutableStateOf(
            if (entry.logScope == LogScope.FUTURE) entry.yearMonth.plusMonths(1) else nextMonth
        )
    }
    var futureHasSpecificDay by remember(entry) { mutableStateOf(false) }
    var selectedFutureDay by remember(entry, nextMonth) {
        mutableStateOf(nextMonth.atDay(1))
    }

    var activeDatePickerTarget by remember { mutableStateOf<LogScope?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (mode == MoveMode.MIGRATE) "Migrate entry (>)" else "Schedule entry (<)",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BulletGlyph(type = entry.type, status = entry.status, size = 18.dp)
                    Text(
                        text = entry.content,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                MoveMode.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = mode == item,
                        onClick = { mode = item },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = MoveMode.entries.size
                        ),
                        label = { Text("${item.symbol} ${item.label}") }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick targets",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!(entry.logScope == LogScope.DAILY && entry.logDate == today)) {
                        AssistChip(
                            onClick = { onConfirm(MoveDestination.Daily(today), MoveMode.MIGRATE) },
                            label = { Text("Today") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    if (!(entry.logScope == LogScope.DAILY && entry.logDate == today.plusDays(1))) {
                        AssistChip(
                            onClick = { onConfirm(MoveDestination.Daily(today.plusDays(1)), MoveMode.MIGRATE) },
                            label = { Text("Tomorrow") }
                        )
                    }
                    if (!(entry.logScope == LogScope.MONTHLY && !entry.hasSpecificDay && entry.yearMonth == currentMonth)) {
                        AssistChip(
                            onClick = { onConfirm(MoveDestination.MonthlyTask(currentMonth), MoveMode.MIGRATE) },
                            label = { Text("${currentMonth.format(shortMonthFormatter)} tasks") }
                        )
                    }
                    if (!(entry.logScope == LogScope.MONTHLY && !entry.hasSpecificDay && entry.yearMonth == nextMonth)) {
                        AssistChip(
                            onClick = { onConfirm(MoveDestination.MonthlyTask(nextMonth), MoveMode.SCHEDULE) },
                            label = { Text("${nextMonth.format(shortMonthFormatter)} tasks") }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose destination",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val scopes = listOf(
                    LogScope.DAILY to "Daily",
                    LogScope.MONTHLY to "Monthly",
                    LogScope.FUTURE to "Future"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    scopes.forEachIndexed { index, pair ->
                        val scope = pair.first
                        val label = pair.second
                        SegmentedButton(
                            selected = targetScope == scope,
                            onClick = { targetScope = scope },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = scopes.size
                            ),
                            label = { Text(label) }
                        )
                    }
                }

                when (targetScope) {
                    LogScope.DAILY, LogScope.COLLECTION -> {
                        AssistChip(
                            onClick = { activeDatePickerTarget = LogScope.DAILY },
                            label = { Text(selectedDailyDate.format(dayFormatter)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Event,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    LogScope.MONTHLY -> {
                        MonthStepperRow(
                            yearMonth = selectedMonth,
                            formatter = monthFormatter,
                            onPrevious = {
                                selectedMonth = selectedMonth.minusMonths(1)
                                selectedMonthlyDay = selectedMonth.atDay(
                                    selectedMonthlyDay.dayOfMonth.coerceAtMost(selectedMonth.lengthOfMonth())
                                )
                            },
                            onNext = {
                                selectedMonth = selectedMonth.plusMonths(1)
                                selectedMonthlyDay = selectedMonth.atDay(
                                    selectedMonthlyDay.dayOfMonth.coerceAtMost(selectedMonth.lengthOfMonth())
                                )
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !monthlyHasSpecificDay,
                                onClick = { monthlyHasSpecificDay = false },
                                label = { Text("Monthly task list") }
                            )
                            FilterChip(
                                selected = monthlyHasSpecificDay,
                                onClick = {
                                    monthlyHasSpecificDay = true
                                    if (YearMonth.from(selectedMonthlyDay) != selectedMonth) {
                                        selectedMonthlyDay = selectedMonth.atDay(1)
                                    }
                                },
                                label = { Text("Calendar day") }
                            )
                        }
                        if (monthlyHasSpecificDay) {
                            AssistChip(
                                onClick = { activeDatePickerTarget = LogScope.MONTHLY },
                                label = { Text(selectedMonthlyDay.format(dayFormatter)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }
                    LogScope.FUTURE -> {
                        MonthStepperRow(
                            yearMonth = selectedFutureMonth,
                            formatter = monthFormatter,
                            onPrevious = {
                                selectedFutureMonth = selectedFutureMonth.minusMonths(1)
                                selectedFutureDay = selectedFutureMonth.atDay(
                                    selectedFutureDay.dayOfMonth.coerceAtMost(selectedFutureMonth.lengthOfMonth())
                                )
                            },
                            onNext = {
                                selectedFutureMonth = selectedFutureMonth.plusMonths(1)
                                selectedFutureDay = selectedFutureMonth.atDay(
                                    selectedFutureDay.dayOfMonth.coerceAtMost(selectedFutureMonth.lengthOfMonth())
                                )
                            }
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = futureHasSpecificDay,
                                onClick = {
                                    futureHasSpecificDay = !futureHasSpecificDay
                                    if (futureHasSpecificDay && YearMonth.from(selectedFutureDay) != selectedFutureMonth) {
                                        selectedFutureDay = selectedFutureMonth.atDay(1)
                                    }
                                },
                                label = { Text("Pin specific day") }
                            )
                            if (futureHasSpecificDay) {
                                AssistChip(
                                    onClick = { activeDatePickerTarget = LogScope.FUTURE },
                                    label = { Text(selectedFutureDay.format(dayFormatter)) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val dest = when (targetScope) {
                            LogScope.DAILY, LogScope.COLLECTION -> MoveDestination.Daily(selectedDailyDate)
                            LogScope.MONTHLY -> if (monthlyHasSpecificDay) {
                                MoveDestination.MonthlyCalendar(selectedMonthlyDay)
                            } else {
                                MoveDestination.MonthlyTask(selectedMonth)
                            }
                            LogScope.FUTURE -> MoveDestination.Future(
                                yearMonth = selectedFutureMonth,
                                specificDay = if (futureHasSpecificDay) selectedFutureDay else null
                            )
                        }
                        onConfirm(dest, mode)
                    }
                ) {
                    Text(mode.label)
                }
            }
        }
    }

    activeDatePickerTarget?.let { pickerScope ->
        val initialDate = when (pickerScope) {
            LogScope.MONTHLY -> selectedMonthlyDay
            LogScope.FUTURE -> selectedFutureDay
            else -> selectedDailyDate
        }
        val initialMillis = remember(initialDate) {
            initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { activeDatePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            when (pickerScope) {
                                LogScope.MONTHLY -> {
                                    selectedMonthlyDay = picked
                                    selectedMonth = YearMonth.from(picked)
                                }
                                LogScope.FUTURE -> {
                                    selectedFutureDay = picked
                                    selectedFutureMonth = YearMonth.from(picked)
                                    futureHasSpecificDay = true
                                }
                                else -> selectedDailyDate = picked
                            }
                        }
                        activeDatePickerTarget = null
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerTarget = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun MonthStepperRow(
    yearMonth: YearMonth,
    formatter: DateTimeFormatter,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
        }
        Text(
            text = yearMonth.format(formatter),
            style = MaterialTheme.typography.titleMedium
        )
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
        }
    }
}
