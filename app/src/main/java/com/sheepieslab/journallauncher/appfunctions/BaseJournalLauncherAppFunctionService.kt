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

package com.sheepieslab.journallauncher.appfunctions

import android.app.PendingIntent
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.AppFunctionStringValueConstraint
import com.sheepieslab.journallauncher.JournalLauncherApplication
import com.sheepieslab.journallauncher.MainActivity
import com.sheepieslab.journallauncher.data.repository.JournalCommand
import com.sheepieslab.journallauncher.data.repository.JournalCommandDispatcher
import com.sheepieslab.journallauncher.data.repository.JournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.PatchEntryResult
import com.sheepieslab.journallauncher.data.repository.ToggleChecklistSelectorResult
import com.sheepieslab.journallauncher.domain.model.BulletEntry
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "JournalLauncherAppFunctionService",
    appFunctionXmlFileName = "journal_launcher_app_function_service",
)
abstract class BaseJournalLauncherAppFunctionService : AppFunctionService() {

    internal open fun resolveJournalQueries(): JournalQueryRepository =
        (applicationContext as JournalLauncherApplication).appContainer.journalQueries

    internal open fun resolveJournalCommands(): JournalCommandDispatcher =
        (applicationContext as JournalLauncherApplication).appContainer.journalCommands

    internal open fun resolveToday(): LocalDate = LocalDate.now()

    internal open fun createOpenJournalPendingIntent(
        entryId: String?,
        date: LocalDate?,
    ): PendingIntent {
        val intent = MainActivity.createOpenJournalIntent(this, entryId, date)
        val requestCode = (entryId ?: date?.toString() ?: "today").hashCode()
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    internal open fun invalidArgumentException(message: String): Exception =
        AppFunctionInvalidArgumentException(message)

    internal open fun elementNotFoundException(message: String): Exception =
        AppFunctionElementNotFoundException(message)

    internal open fun unknownAppException(message: String): Exception =
        AppFunctionAppUnknownException(message)

    internal open fun isAppFunctionError(throwable: Throwable): Boolean =
        throwable is AppFunctionException

    /**
     * Lists active journal entries matching optional filters.
     *
     * Returns summaries without full Markdown details, sorted by date descending (or ascending
     * when filtering to FUTURE scope) and journal order within each date. If no filters are
     * provided, returns the most recent active entries up to `limit`.
     *
     * @param startDate Optional inclusive start date filter on each entry's log date. Pass the
     *   same date for `startDate` and `endDate` to list a single day.
     * @param endDate Optional inclusive end date filter on each entry's log date. Must not
     *   precede `startDate`.
     * @param logScope Optional log section filter: "DAILY", "MONTHLY", or "FUTURE". If null,
     *   includes entries from all log scopes.
     * @param type Optional bullet type filter: "TASK", "EVENT", or "NOTE". If null, includes all
     *   entry types.
     * @param status Optional status filter: "OPEN", "COMPLETED", or "CANCELLED". If null,
     *   includes all statuses.
     * @param query Optional case-insensitive text search across entry content, Markdown details,
     *   and linked app names. Ignored if null or blank.
     * @param priorityOnly If true, returns only entries marked with the priority signifier.
     *   Defaults to false.
     * @param inspirationOnly If true, returns only entries marked with the inspiration signifier.
     *   Defaults to false.
     * @param limit Optional maximum number of entries to return, from 1 to 100. Defaults to 50
     *   if null.
     * @return Matching journal entry summaries, including each entry's canonical ID.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun listEntries(
        startDate: LocalDate? = null,
        endDate: LocalDate? = null,
        @AppFunctionStringValueConstraint(enumValues = ["DAILY", "MONTHLY", "FUTURE"])
        logScope: String? = null,
        @AppFunctionStringValueConstraint(enumValues = ["TASK", "EVENT", "NOTE"])
        type: String? = null,
        @AppFunctionStringValueConstraint(enumValues = ["OPEN", "COMPLETED", "CANCELLED"])
        status: String? = null,
        query: String? = null,
        priorityOnly: Boolean = false,
        inspirationOnly: Boolean = false,
        limit: Int? = null,
    ): List<JournalEntrySummary> = runAppFunction("Failed to list journal entries.") {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw invalidArgumentException("startDate must not be after endDate.")
        }

        val parsedScope = logScope?.let(::parseLogScope)
        val parsedType = type?.let(::parseBulletType)
        val parsedStatus = status?.let(::parseTaskStatus)
        val effectiveLimit = limit ?: DEFAULT_LIST_LIMIT
        if (effectiveLimit !in 1..MAX_LIST_LIMIT) {
            throw invalidArgumentException("limit must be between 1 and $MAX_LIST_LIMIT.")
        }

        val trimmedQuery = query?.trim()?.takeIf { it.isNotEmpty() }
        val filtered = resolveJournalQueries().getAllEntries()
            .asSequence()
            .filter { it.logScope != LogScope.COLLECTION }
            .filter { parsedScope == null || it.logScope == parsedScope }
            .filter { parsedType == null || it.type == parsedType }
            .filter { parsedStatus == null || it.canonicalStatus == parsedStatus }
            .filter { startDate == null || !it.logDate.isBefore(startDate) }
            .filter { endDate == null || !it.logDate.isAfter(endDate) }
            .filter { !priorityOnly || it.isPriority }
            .filter { !inspirationOnly || it.isInspiration }
            .filter { entry ->
                trimmedQuery == null ||
                    entry.content.contains(trimmedQuery, ignoreCase = true) ||
                    entry.details.orEmpty().contains(trimmedQuery, ignoreCase = true) ||
                    entry.linkedApps.any { it.cachedLabel.contains(trimmedQuery, ignoreCase = true) }
            }
            .toList()

        val comparator = if (parsedScope == LogScope.FUTURE) {
            compareBy<BulletEntry> { it.logDate }
                .thenBy { it.sortOrder }
                .thenBy { it.createdAtEpochMs }
        } else {
            compareByDescending<BulletEntry> { it.logDate }
                .thenBy { it.sortOrder }
                .thenBy { it.createdAtEpochMs }
        }

        filtered
            .sortedWith(comparator)
            .take(effectiveLimit)
            .map { it.toJournalEntrySummary() }
    }

    /**
     * Reads a single journal entry with its full Markdown details, linked app names, and
     * placement history.
     *
     * @param entryId The unique canonical identifier of the journal entry. Must not be blank.
     * @return The matching journal entry with complete details and placement history.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun readEntry(
        entryId: String,
    ): JournalEntry = runAppFunction("Failed to read journal entry.") {
        val trimmedId = entryId.trim()
        if (trimmedId.isEmpty()) {
            throw invalidArgumentException("entryId must not be blank.")
        }

        val entry = resolveJournalQueries().getEntryById(trimmedId)
            ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")

        entry.toJournalEntry()
    }

    /**
     * Adds a new task, event, or note entry to the journal.
     *
     * Defaults to creating an open TASK in the DAILY log for today when optional parameters are
     * omitted. For MONTHLY scope without `logDate`, defaults to a month-level entry for the
     * current month. For FUTURE scope without `logDate`, defaults to a month-level entry for
     * next month.
     *
     * @param content The primary text of the journal entry. Must not be blank.
     * @param type Optional bullet type: "TASK", "EVENT", or "NOTE". Defaults to "TASK" if null.
     * @param logScope Optional target log section: "DAILY", "MONTHLY", or "FUTURE". Defaults to
     *   "DAILY" if null.
     * @param logDate Optional calendar date for the entry. For month-level MONTHLY or FUTURE
     *   entries, any date within the target month selects that month.
     * @param hasSpecificDay Optional flag indicating whether a MONTHLY or FUTURE entry is
     *   anchored to a specific day rather than the whole month. If null, defaults to true for
     *   DAILY, and for MONTHLY or FUTURE defaults to true when `logDate` is provided and false
     *   otherwise. Cannot be false when `logScope` is "DAILY". When true for "FUTURE", `logDate`
     *   must be provided.
     * @param details Optional multi-line Markdown notes or checklist items (for example,
     *   "- [ ] Buy milk"). Blank strings are stored as null.
     * @param eventTime Optional local time of day for an EVENT entry. Only valid when `type` is
     *   "EVENT".
     * @param isPriority Whether to mark the entry with the priority signifier. Defaults to false.
     * @param isInspiration Whether to mark the entry with the inspiration signifier. Defaults to
     *   false.
     * @return The newly created journal entry, including its assigned canonical ID.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun addEntry(
        content: String,
        @AppFunctionStringValueConstraint(enumValues = ["TASK", "EVENT", "NOTE"])
        type: String? = null,
        @AppFunctionStringValueConstraint(enumValues = ["DAILY", "MONTHLY", "FUTURE"])
        logScope: String? = null,
        logDate: LocalDate? = null,
        hasSpecificDay: Boolean? = null,
        details: String? = null,
        eventTime: LocalTime? = null,
        isPriority: Boolean = false,
        isInspiration: Boolean = false,
    ): JournalEntry = runAppFunction("Failed to add journal entry.") {
        val cleanedContent = content.trim()
        if (cleanedContent.isEmpty()) {
            throw invalidArgumentException("content must not be blank.")
        }

        val resolvedType = type?.let(::parseBulletType) ?: BulletType.TASK
        val resolvedScope = logScope?.let(::parseLogScope) ?: LogScope.DAILY

        if (eventTime != null && resolvedType != BulletType.EVENT) {
            throw invalidArgumentException("eventTime can only be set when type is EVENT.")
        }
        if (resolvedScope == LogScope.DAILY && hasSpecificDay == false) {
            throw invalidArgumentException("hasSpecificDay cannot be false when logScope is DAILY.")
        }
        if (resolvedScope == LogScope.FUTURE && hasSpecificDay == true && logDate == null) {
            throw invalidArgumentException(
                "logDate is required when hasSpecificDay is true for FUTURE entries."
            )
        }

        val today = resolveToday()
        val effectiveDate: LocalDate
        val effectiveYearMonth: YearMonth
        val effectiveHasSpecificDay: Boolean

        when (resolvedScope) {
            LogScope.DAILY -> {
                effectiveDate = logDate ?: today
                effectiveYearMonth = YearMonth.from(effectiveDate)
                effectiveHasSpecificDay = true
            }
            LogScope.MONTHLY -> {
                effectiveHasSpecificDay = hasSpecificDay ?: (logDate != null)
                val baseDate = logDate ?: today
                effectiveYearMonth = YearMonth.from(baseDate)
                effectiveDate = if (effectiveHasSpecificDay) baseDate else effectiveYearMonth.atDay(1)
            }
            LogScope.FUTURE -> {
                effectiveHasSpecificDay = hasSpecificDay ?: (logDate != null)
                effectiveYearMonth = logDate?.let(YearMonth::from) ?: YearMonth.from(today).plusMonths(1)
                effectiveDate = if (effectiveHasSpecificDay) logDate!! else effectiveYearMonth.atDay(1)
            }
            LogScope.COLLECTION -> {
                throw invalidArgumentException("Invalid logScope 'COLLECTION'. Allowed values: DAILY, MONTHLY, FUTURE.")
            }
        }

        val created = resolveJournalCommands().dispatch(
            JournalCommand.AddEntry(
                logDate = effectiveDate,
                type = resolvedType,
                content = cleanedContent,
                details = details,
                eventTimeMinutes = eventTime?.toMinutesOfDay(),
                isPriority = isPriority,
                isInspiration = isInspiration,
                logScope = resolvedScope,
                yearMonth = effectiveYearMonth,
                hasSpecificDay = effectiveHasSpecificDay,
            )
        )

        created.toJournalEntry()
    }

    /**
     * Updates the canonical status of an existing journal entry.
     *
     * @param entryId The unique canonical identifier of the journal entry. Must not be blank.
     * @param status The new status: "OPEN", "COMPLETED", or "CANCELLED".
     * @return The updated journal entry with its current status and placement history.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateEntryStatus(
        entryId: String,
        @AppFunctionStringValueConstraint(enumValues = ["OPEN", "COMPLETED", "CANCELLED"])
        status: String,
    ): JournalEntry = runAppFunction("Failed to update journal entry status.") {
        val trimmedId = entryId.trim()
        if (trimmedId.isEmpty()) {
            throw invalidArgumentException("entryId must not be blank.")
        }
        val parsedStatus = parseTaskStatus(status)
        resolveJournalCommands().dispatch(JournalCommand.SetEntryStatus(trimmedId, parsedStatus))
            ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")

        resolveJournalQueries().getEntryById(trimmedId)?.toJournalEntry()
            ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")
    }

    /**
     * Moves an existing journal entry to another Daily, Monthly, or Future log placement
     * while preserving its historical lineage.
     *
     * If the entry is already at the exact target destination, returns the unchanged entry.
     * For MONTHLY scope without `targetDate`, defaults to a month-level placement in the current
     * month. For FUTURE scope without `targetDate`, defaults to a month-level placement next
     * month.
     *
     * @param entryId The unique canonical identifier of the journal entry. Must not be blank.
     * @param targetLogScope The destination log section: "DAILY", "MONTHLY", or "FUTURE".
     * @param targetDate Optional destination calendar date. Required when `targetLogScope` is
     *   "DAILY" or when `hasSpecificDay` is true for "FUTURE". For month-level MONTHLY or FUTURE
     *   moves, any date within the target month selects that month.
     * @param hasSpecificDay Optional flag indicating whether a MONTHLY or FUTURE destination is
     *   anchored to a specific day rather than the whole month. If null, defaults to true for
     *   DAILY, and for MONTHLY or FUTURE defaults to true when `targetDate` is provided and false
     *   otherwise. Cannot be false when `targetLogScope` is "DAILY".
     * @param mode Optional move marker recorded on the previous placement: "MIGRATE" or
     *   "SCHEDULE". Defaults to "MIGRATE" if null.
     * @return The updated journal entry including its new active placement and full history.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun migrateEntry(
        entryId: String,
        @AppFunctionStringValueConstraint(enumValues = ["DAILY", "MONTHLY", "FUTURE"])
        targetLogScope: String,
        targetDate: LocalDate? = null,
        hasSpecificDay: Boolean? = null,
        @AppFunctionStringValueConstraint(enumValues = ["MIGRATE", "SCHEDULE"])
        mode: String? = null,
    ): JournalEntry = runAppFunction("Failed to move journal entry.") {
        val trimmedId = entryId.trim()
        if (trimmedId.isEmpty()) {
            throw invalidArgumentException("entryId must not be blank.")
        }
        val resolvedScope = parseLogScope(targetLogScope)
        val resolvedMode = mode?.let(::parseMoveMode) ?: MoveMode.MIGRATE

        if (resolvedScope == LogScope.DAILY && targetDate == null) {
            throw invalidArgumentException("targetDate is required when targetLogScope is DAILY.")
        }
        if (resolvedScope == LogScope.DAILY && hasSpecificDay == false) {
            throw invalidArgumentException("hasSpecificDay cannot be false when targetLogScope is DAILY.")
        }
        if (resolvedScope == LogScope.FUTURE && hasSpecificDay == true && targetDate == null) {
            throw invalidArgumentException(
                "targetDate is required when hasSpecificDay is true for FUTURE entries."
            )
        }

        val today = resolveToday()
        val destination = when (resolvedScope) {
            LogScope.DAILY -> MoveDestination.Daily(targetDate!!)
            LogScope.MONTHLY -> {
                val effectiveHasSpecificDay = hasSpecificDay ?: (targetDate != null)
                val baseDate = targetDate ?: today
                val yearMonth = YearMonth.from(baseDate)
                if (effectiveHasSpecificDay) {
                    MoveDestination.MonthlyCalendar(baseDate)
                } else {
                    MoveDestination.MonthlyTask(yearMonth)
                }
            }
            LogScope.FUTURE -> {
                val effectiveHasSpecificDay = hasSpecificDay ?: (targetDate != null)
                val yearMonth = targetDate?.let(YearMonth::from) ?: YearMonth.from(today).plusMonths(1)
                MoveDestination.Future(
                    yearMonth = yearMonth,
                    specificDay = if (effectiveHasSpecificDay) targetDate!! else null,
                )
            }
            LogScope.COLLECTION -> {
                throw invalidArgumentException("Invalid logScope 'COLLECTION'. Allowed values: DAILY, MONTHLY, FUTURE.")
            }
        }

        val queries = resolveJournalQueries()
        queries.getEntryById(trimmedId)
            ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")

        resolveJournalCommands().dispatch(
            JournalCommand.MoveEntry(trimmedId, destination, resolvedMode)
        )

        queries.getEntryById(trimmedId)?.toJournalEntry()
            ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")
    }

    /**
     * Updates selected fields of an existing journal entry.
     *
     * Any omitted or null parameter is left unchanged. For clearable fields (`details` and
     * `eventTime`), pass a wrapper holding null to clear the existing value. At least one field
     * must be provided.
     *
     * @param entryId The unique canonical identifier of the journal entry. Must not be blank.
     * @param content Optional new primary text. When provided, must not be blank.
     * @param details Optional wrapper with new Markdown details or checklist items. A wrapper
     *   holding null or blank text clears existing details.
     * @param eventTime Optional wrapper with a new local time for an EVENT entry. A wrapper
     *   holding null clears the event time; a non-null time is only valid on EVENT entries.
     * @param isPriority Optional new value for the priority signifier.
     * @param isInspiration Optional new value for the inspiration signifier.
     * @return The updated journal entry with its full details and placement history.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateEntry(
        entryId: String,
        content: String? = null,
        details: SetNullableStringField? = null,
        eventTime: SetNullableLocalTimeField? = null,
        isPriority: Boolean? = null,
        isInspiration: Boolean? = null,
    ): JournalEntry = runAppFunction("Failed to update journal entry.") {
        val trimmedId = entryId.trim()
        if (trimmedId.isEmpty()) {
            throw invalidArgumentException("entryId must not be blank.")
        }
        if (content == null &&
            details == null &&
            eventTime == null &&
            isPriority == null &&
            isInspiration == null
        ) {
            throw invalidArgumentException("At least one field to update must be provided.")
        }
        if (content != null && content.trim().isEmpty()) {
            throw invalidArgumentException("content must not be blank.")
        }

        when (
            val result = resolveJournalCommands().dispatch(
                JournalCommand.PatchEntry(
                    entryId = trimmedId,
                    content = content,
                    updateDetails = details != null,
                    details = details?.value,
                    updateEventTime = eventTime != null,
                    eventTimeMinutes = eventTime?.value?.toMinutesOfDay(),
                    isPriority = isPriority,
                    isInspiration = isInspiration,
                )
            )
        ) {
            is PatchEntryResult.Updated -> result.entry.toJournalEntry()
            PatchEntryResult.NotFound ->
                throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")
            is PatchEntryResult.InvalidArgument ->
                throw invalidArgumentException(result.message)
        }
    }

    /**
     * Toggles or sets the checked state of a single Markdown checklist item in an entry's details.
     *
     * Matches the target item by 0-based `lineIndex` when provided, or otherwise by unique
     * case-insensitive exact or substring match against `itemText`.
     *
     * @param entryId The unique canonical identifier of the journal entry. Must not be blank.
     * @param lineIndex Optional 0-based line index of the checklist item within the entry's
     *   Markdown details. Must be non-negative when provided.
     * @param itemText Optional text identifying the checklist item when `lineIndex` is omitted.
     *   Must match exactly one checklist item.
     * @param checked Optional desired checked state. If null, toggles the item's current state.
     * @return The updated journal entry with its revised Markdown details.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun toggleChecklistItem(
        entryId: String,
        lineIndex: Int? = null,
        itemText: String? = null,
        checked: Boolean? = null,
    ): JournalEntry = runAppFunction("Failed to update checklist item.") {
        val trimmedId = entryId.trim()
        if (trimmedId.isEmpty()) {
            throw invalidArgumentException("entryId must not be blank.")
        }
        val trimmedText = itemText?.trim()?.takeIf { it.isNotEmpty() }
        if (lineIndex == null && trimmedText == null) {
            throw invalidArgumentException("Either lineIndex or non-blank itemText must be provided.")
        }
        if (lineIndex != null && lineIndex < 0) {
            throw invalidArgumentException("lineIndex must be non-negative.")
        }

        when (
            val result = resolveJournalCommands().dispatch(
                JournalCommand.ToggleChecklistBySelector(
                    entryId = trimmedId,
                    lineIndex = lineIndex,
                    itemText = trimmedText,
                    checked = checked,
                )
            )
        ) {
            is ToggleChecklistSelectorResult.Updated -> result.entry.toJournalEntry()
            is ToggleChecklistSelectorResult.NotFound ->
                throw elementNotFoundException(result.message)
            is ToggleChecklistSelectorResult.InvalidArgument ->
                throw invalidArgumentException(result.message)
        }
    }

    /**
     * Lists unfinished carry-over tasks from past Daily or Monthly logs and due Future log months.
     *
     * @param logScope Optional section filter: "DAILY" for open Daily tasks before `asOfDate`,
     *   "MONTHLY" for open month-level Monthly tasks before `asOfDate`'s month, or "FUTURE" for
     *   open Future entries up through `asOfDate`'s month. If null, combines all three sections.
     * @param asOfDate Optional reference date used to determine which items are overdue or due.
     *   Defaults to today if null.
     * @param limit Optional maximum number of entries to return, from 1 to 100. Defaults to 50
     *   if null.
     * @return Summaries of matching carry-over entries, including each entry's canonical ID.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun listCarryOverTasks(
        @AppFunctionStringValueConstraint(enumValues = ["DAILY", "MONTHLY", "FUTURE"])
        logScope: String? = null,
        asOfDate: LocalDate? = null,
        limit: Int? = null,
    ): List<JournalEntrySummary> = runAppFunction("Failed to list carry-over tasks.") {
        val parsedScope = logScope?.let(::parseLogScope)
        val effectiveLimit = limit ?: DEFAULT_LIST_LIMIT
        if (effectiveLimit !in 1..MAX_LIST_LIMIT) {
            throw invalidArgumentException("limit must be between 1 and $MAX_LIST_LIMIT.")
        }

        val effectiveDate = asOfDate ?: resolveToday()
        val effectiveMonth = YearMonth.from(effectiveDate)
        val repository = resolveJournalQueries()

        val entries = when (parsedScope) {
            LogScope.DAILY -> repository.observeCarryOverTasks(effectiveDate).first()
            LogScope.MONTHLY -> repository.observeOpenMonthlyTasksBefore(effectiveMonth).first()
            LogScope.FUTURE -> repository.observeOpenFutureEntriesUpToMonth(effectiveMonth).first()
            null -> {
                val daily = repository.observeCarryOverTasks(effectiveDate).first()
                val monthly = repository.observeOpenMonthlyTasksBefore(effectiveMonth).first()
                val future = repository.observeOpenFutureEntriesUpToMonth(effectiveMonth).first()
                (daily + monthly + future).distinctBy { it.id }
            }
            LogScope.COLLECTION -> {
                throw invalidArgumentException("Invalid logScope 'COLLECTION'. Allowed values: DAILY, MONTHLY, FUTURE.")
            }
        }

        entries
            .take(effectiveLimit)
            .map { it.toJournalEntrySummary() }
    }

    /**
     * Returns a PendingIntent that opens the Journal Launcher app to a specific entry or daily log.
     *
     * When `entryId` is provided, opens and highlights that entry's active placement. When
     * `entryId` is omitted, opens the Daily log for `date` (or today if `date` is also null).
     *
     * @param entryId Optional unique canonical identifier of the journal entry to open. Must not
     *   be blank when provided.
     * @param date Optional calendar date of the Daily log to open when `entryId` is null.
     *   Defaults to today if null.
     * @return An immutable PendingIntent targeting the Journal Launcher main screen.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun openJournalEntry(
        entryId: String? = null,
        date: LocalDate? = null,
    ): PendingIntent = runAppFunction("Failed to open journal entry.") {
        if (entryId != null) {
            val trimmedId = entryId.trim()
            if (trimmedId.isEmpty()) {
                throw invalidArgumentException("entryId must not be blank.")
            }
            resolveJournalQueries().getEntryById(trimmedId)
                ?: throw elementNotFoundException("No journal entry found with ID '$trimmedId'.")
            createOpenJournalPendingIntent(entryId = trimmedId, date = null)
        } else {
            createOpenJournalPendingIntent(entryId = null, date = date ?: resolveToday())
        }
    }

    private suspend fun <T> runAppFunction(
        fallbackMessage: String,
        block: suspend () -> T,
    ): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppFunctionError(e)) throw e
            throw unknownAppException(e.message ?: fallbackMessage)
        }
    }

    private fun parseLogScope(raw: String): LogScope =
        when (raw.trim().uppercase(Locale.ROOT)) {
            SCOPE_DAILY -> LogScope.DAILY
            SCOPE_MONTHLY -> LogScope.MONTHLY
            SCOPE_FUTURE -> LogScope.FUTURE
            else -> throw invalidArgumentException(
                "Invalid logScope '$raw'. Allowed values: $SCOPE_DAILY, $SCOPE_MONTHLY, $SCOPE_FUTURE."
            )
        }

    private fun parseBulletType(raw: String): BulletType =
        when (raw.trim().uppercase(Locale.ROOT)) {
            TYPE_TASK -> BulletType.TASK
            TYPE_EVENT -> BulletType.EVENT
            TYPE_NOTE -> BulletType.NOTE
            else -> throw invalidArgumentException(
                "Invalid type '$raw'. Allowed values: $TYPE_TASK, $TYPE_EVENT, $TYPE_NOTE."
            )
        }

    private fun parseTaskStatus(raw: String): TaskStatus =
        when (raw.trim().uppercase(Locale.ROOT)) {
            STATUS_OPEN -> TaskStatus.OPEN
            STATUS_COMPLETED -> TaskStatus.COMPLETED
            STATUS_CANCELLED -> TaskStatus.CANCELLED
            else -> throw invalidArgumentException(
                "Invalid status '$raw'. Allowed values: $STATUS_OPEN, $STATUS_COMPLETED, $STATUS_CANCELLED."
            )
        }

    private fun parseMoveMode(raw: String): MoveMode =
        when (raw.trim().uppercase(Locale.ROOT)) {
            MODE_MIGRATE -> MoveMode.MIGRATE
            MODE_SCHEDULE -> MoveMode.SCHEDULE
            else -> throw invalidArgumentException(
                "Invalid mode '$raw'. Allowed values: $MODE_MIGRATE, $MODE_SCHEDULE."
            )
        }

    companion object {
        internal const val DEFAULT_LIST_LIMIT = 50
        internal const val MAX_LIST_LIMIT = 100

        internal const val TYPE_TASK = "TASK"
        internal const val TYPE_EVENT = "EVENT"
        internal const val TYPE_NOTE = "NOTE"

        internal const val STATUS_OPEN = "OPEN"
        internal const val STATUS_COMPLETED = "COMPLETED"
        internal const val STATUS_CANCELLED = "CANCELLED"

        internal const val SCOPE_DAILY = "DAILY"
        internal const val SCOPE_MONTHLY = "MONTHLY"
        internal const val SCOPE_FUTURE = "FUTURE"

        internal const val MODE_MIGRATE = "MIGRATE"
        internal const val MODE_SCHEDULE = "SCHEDULE"
    }
}
