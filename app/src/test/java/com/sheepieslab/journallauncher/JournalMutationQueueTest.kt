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

package com.sheepieslab.journallauncher

import com.sheepieslab.journallauncher.data.local.dao.JournalWriteDao
import com.sheepieslab.journallauncher.data.local.entity.CanonicalEntryAggregate
import com.sheepieslab.journallauncher.data.local.entity.EntryAppLinkEntity
import com.sheepieslab.journallauncher.data.local.entity.EntryPlacementEntity
import com.sheepieslab.journallauncher.data.local.entity.JournalEntryEntity
import com.sheepieslab.journallauncher.data.local.entity.JournalEntryWithApps
import com.sheepieslab.journallauncher.data.local.entity.PlacementWithEntryAndApps
import com.sheepieslab.journallauncher.data.repository.JournalCommand
import com.sheepieslab.journallauncher.data.repository.JournalCommandHandler
import com.sheepieslab.journallauncher.data.repository.RoomJournalCommandHandler
import com.sheepieslab.journallauncher.data.repository.SingleThreadJournalCommandQueue
import com.sheepieslab.journallauncher.data.repository.TransactionRunner
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import com.sheepieslab.journallauncher.domain.model.BulletType
import com.sheepieslab.journallauncher.domain.model.LogScope
import com.sheepieslab.journallauncher.domain.model.MoveDestination
import com.sheepieslab.journallauncher.domain.model.MoveMode
import com.sheepieslab.journallauncher.domain.model.TaskStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class JournalMutationQueueTest {

    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun allCommandsExecuteExclusivelyOnDedicatedWriterThread() = runBlocking {
        val observedThreadIds = Collections.synchronizedSet(mutableSetOf<Long>())
        val observedThreadNames = Collections.synchronizedSet(mutableSetOf<String>())
        val dao = FakeJournalWriteDao(
            onMutation = {
                @Suppress("DEPRECATION")
                observedThreadIds.add(Thread.currentThread().id)
                observedThreadNames.add(Thread.currentThread().name)
            }
        )
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = NoOpTransactionRunner,
                assertWriterThread = assertWriterThread
            )
        }
        try {
            @Suppress("DEPRECATION")
            val callerThreadId = Thread.currentThread().id
            val created = (1..25).map { idx ->
                async(Dispatchers.Default) {
                    queue.dispatch(
                        JournalCommand.AddEntry(
                            logDate = today,
                            type = BulletType.TASK,
                            content = "Task $idx"
                        )
                    )
                }
            }.awaitAll()

            assertEquals(25, created.size)
            assertEquals(25, dao.entries.size)
            assertEquals(setOf(queue.writerThreadId), observedThreadIds)
            assertEquals(setOf(SingleThreadJournalCommandQueue.DEFAULT_THREAD_NAME), observedThreadNames)
            assertNotEquals(callerThreadId, queue.writerThreadId)
        } finally {
            queue.close()
        }
    }

    @Test
    fun commandsExecuteInStrictFifoOrder() = runBlocking {
        val gate = CountDownLatch(1)
        val firstStarted = CountDownLatch(1)
        val executionOrder = Collections.synchronizedList(mutableListOf<String>())
        val dao = FakeJournalWriteDao()
        val queue = SingleThreadJournalCommandQueue { _ ->
            object : JournalCommandHandler {
                override fun <R> execute(command: JournalCommand<R>): R {
                    val content = (command as JournalCommand.AddEntry).content
                    executionOrder.add(content)
                    if (content == "seq-0") {
                        firstStarted.countDown()
                        check(gate.await(5, TimeUnit.SECONDS)) { "Timed out waiting on gate" }
                    }
                    @Suppress("UNCHECKED_CAST")
                    return dao.entries.values.firstOrNull() as R
                }
            }
        }
        try {
            val jobs = (0..19).map { idx ->
                async(Dispatchers.Unconfined) {
                    queue.dispatch(
                        JournalCommand.AddEntry(logDate = today, type = BulletType.TASK, content = "seq-$idx")
                    )
                }
            }
            assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
            gate.countDown()
            jobs.awaitAll()
            assertEquals((0..19).map { "seq-$it" }, executionOrder.toList())
        } finally {
            queue.close()
        }
    }

    @Test
    fun directMutationOffWriterThreadIsRejected() = runBlocking {
        val dao = FakeJournalWriteDao()
        var capturedGuard: (() -> Unit)? = null
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            capturedGuard = assertWriterThread
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = NoOpTransactionRunner,
                assertWriterThread = assertWriterThread
            )
        }
        try {
            val rogueHandler = RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = NoOpTransactionRunner,
                assertWriterThread = capturedGuard!!
            )
            try {
                rogueHandler.execute(
                    JournalCommand.AddEntry(
                        logDate = today,
                        type = BulletType.TASK,
                        content = "Should fail"
                    )
                )
                fail("Expected IllegalStateException when mutating off writer thread")
            } catch (e: IllegalStateException) {
                assertTrue(e.message.orEmpty().contains("dedicated writer thread"))
            }
            assertTrue(dao.entries.isEmpty())
        } finally {
            queue.close()
        }
    }

    @Test
    fun commandFailureDoesNotTerminateWriterThread() = runBlocking {
        val dao = FakeJournalWriteDao()
        val seenThreads = Collections.synchronizedSet(mutableSetOf<Long>())
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = object : TransactionRunner {
                    override fun <R> runInTransaction(block: () -> R): R {
                        @Suppress("DEPRECATION")
                        seenThreads.add(Thread.currentThread().id)
                        return block()
                    }
                },
                assertWriterThread = assertWriterThread
            )
        }
        try {
            dao.failOnContent = "explode"
            try {
                queue.dispatch(
                    JournalCommand.AddEntry(logDate = today, type = BulletType.TASK, content = "explode")
                )
                fail("Expected IllegalStateException")
            } catch (e: IllegalStateException) {
                assertEquals("Simulated write failure", e.message)
            }

            dao.failOnContent = null
            val recovered = queue.dispatch(
                JournalCommand.AddEntry(logDate = today, type = BulletType.TASK, content = "Recovered task")
            )
            assertEquals("Recovered task", recovered.content)
            assertEquals(1, dao.entries.size)
            assertEquals(setOf(queue.writerThreadId), seenThreads)
        } finally {
            queue.close()
        }
    }

    @Test
    fun concurrentChecklistTogglesAndMovesPreserveIntegrity() = runBlocking {
        val dao = FakeJournalWriteDao()
        val idCounter = AtomicInteger(1)
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = NoOpTransactionRunner,
                assertWriterThread = assertWriterThread,
                idGenerator = { "id-${idCounter.getAndIncrement()}" }
            )
        }
        try {
            val checklistMarkdown = (0 until 10).joinToString("\n") { "- [ ] Item $it" }
            val created = queue.dispatch(
                JournalCommand.AddEntry(
                    logDate = today,
                    type = BulletType.TASK,
                    content = "Concurrent checklist",
                    details = checklistMarkdown
                )
            )

            val toggleJobs = (0 until 10).map { lineIndex ->
                async(Dispatchers.Default) {
                    queue.dispatch(JournalCommand.ToggleChecklistItem(created.id, lineIndex))
                }
            }
            val moveJob1 = async(Dispatchers.Default) {
                queue.dispatch(
                    JournalCommand.MoveEntry(
                        entryId = created.id,
                        destination = MoveDestination.Daily(today.plusDays(1)),
                        mode = MoveMode.MIGRATE
                    )
                )
            }
            val moveJob2 = async(Dispatchers.Default) {
                queue.dispatch(
                    JournalCommand.MoveEntry(
                        entryId = created.id,
                        destination = MoveDestination.Daily(today.plusDays(2)),
                        mode = MoveMode.SCHEDULE
                    )
                )
            }
            val priorityJob = async(Dispatchers.Default) {
                queue.dispatch(JournalCommand.TogglePriority(created.id))
            }

            toggleJobs.awaitAll()
            moveJob1.await()
            moveJob2.await()
            priorityJob.await()

            val finalEntry = dao.entries.getValue(created.id)
            val parsed = MarkdownParser.parse(finalEntry.details.orEmpty())
            assertEquals(10, parsed.checklistSummary.total)
            assertEquals(10, parsed.checklistSummary.completed)
            assertTrue(finalEntry.isPriority)

            val entryPlacements = dao.placements.values.filter { it.entryId == created.id }
            assertEquals(3, entryPlacements.size)
            assertEquals(1, entryPlacements.count { it.isActive })
            assertEquals(2, entryPlacements.count { !it.isActive })
        } finally {
            queue.close()
        }
    }

    @Test
    fun closeStopsWriterThreadAndRejectsFurtherCommands() = runBlocking {
        val dao = FakeJournalWriteDao()
        val gate = CountDownLatch(1)
        val started = CountDownLatch(1)
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = object : TransactionRunner {
                    override fun <R> runInTransaction(block: () -> R): R {
                        started.countDown()
                        check(gate.await(5, TimeUnit.SECONDS)) { "Timed out waiting on gate" }
                        return block()
                    }
                },
                assertWriterThread = assertWriterThread
            )
        }
        val inFlight = async(Dispatchers.Default) {
            queue.dispatch(
                JournalCommand.AddEntry(logDate = today, type = BulletType.TASK, content = "In-flight before close")
            )
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))

        val closer = Thread { queue.close() }.apply { start() }
        // Give closer a brief moment to enqueue PoisonPill behind in-flight task, then release gate.
        Thread.sleep(50)
        gate.countDown()
        closer.join(5_000)

        val completed = inFlight.await()
        assertEquals("In-flight before close", completed.content)
        assertEquals(1, dao.entries.size)

        try {
            queue.dispatch(
                JournalCommand.AddEntry(logDate = today, type = BulletType.TASK, content = "After close")
            )
            fail("Expected IllegalStateException after close()")
        } catch (e: IllegalStateException) {
            assertTrue(e.message.orEmpty().contains("closed"))
        }
    }

    @Test
    fun migrateOpenDailyTasksBeforeDateMigratesOnlyOpenPastDailyTasksAtomically() = runBlocking {
        val dao = FakeJournalWriteDao()
        val seenThreads = Collections.synchronizedSet(mutableSetOf<Long>())
        val queue = SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = dao,
                transactionRunner = object : TransactionRunner {
                    override fun <R> runInTransaction(block: () -> R): R {
                        @Suppress("DEPRECATION")
                        seenThreads.add(Thread.currentThread().id)
                        return block()
                    }
                },
                assertWriterThread = assertWriterThread
            )
        }
        try {
            val dec19 = LocalDate.of(2026, 12, 19)
            val dec21 = LocalDate.of(2026, 12, 21)
            val dec22 = LocalDate.of(2026, 12, 22)
            val dec23 = LocalDate.of(2026, 12, 23)
            val decYm = YearMonth.of(2026, 12)
            val janYm = YearMonth.of(2027, 1)

            val oldOpen = queue.dispatch(JournalCommand.AddEntry(dec19, BulletType.TASK, "Old open"))
            val yOpen1 = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.TASK, "Yesterday open 1"))
            val yOpen2 = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.TASK, "Yesterday open 2"))
            val done = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.TASK, "Done"))
            queue.dispatch(JournalCommand.ToggleTaskCompletion(done.id))
            val cancelled = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.TASK, "Cancelled"))
            queue.dispatch(JournalCommand.SetEntryStatus(cancelled.id, TaskStatus.CANCELLED))
            val event = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.EVENT, "Event"))
            val note = queue.dispatch(JournalCommand.AddEntry(dec21, BulletType.NOTE, "Note"))
            val monthly = queue.dispatch(
                JournalCommand.AddEntry(
                    decYm.atDay(1), BulletType.TASK, "Monthly",
                    logScope = LogScope.MONTHLY, yearMonth = decYm, hasSpecificDay = false
                )
            )
            val future = queue.dispatch(
                JournalCommand.AddEntry(
                    janYm.atDay(1), BulletType.TASK, "Future",
                    logScope = LogScope.FUTURE, yearMonth = janYm, hasSpecificDay = false
                )
            )
            val futureDaily = queue.dispatch(JournalCommand.AddEntry(dec23, BulletType.TASK, "Future daily"))

            val moved = queue.dispatch(JournalCommand.MigrateOpenDailyTasksBeforeDate(dec22))
            assertEquals(listOf(oldOpen.id, yOpen1.id, yOpen2.id), moved.map { it.entryId })
            assertEquals(setOf(queue.writerThreadId), seenThreads)

            assertEquals(dec22.toString(), dao.getActivePlacementWithEntrySync(oldOpen.id)!!.placement.logDate)
            assertEquals(dec22.toString(), dao.getActivePlacementWithEntrySync(yOpen1.id)!!.placement.logDate)
            assertEquals(dec22.toString(), dao.getActivePlacementWithEntrySync(yOpen2.id)!!.placement.logDate)
            assertEquals(dec21.toString(), dao.getActivePlacementWithEntrySync(done.id)!!.placement.logDate)
            assertEquals(dec21.toString(), dao.getActivePlacementWithEntrySync(cancelled.id)!!.placement.logDate)
            assertEquals(dec21.toString(), dao.getActivePlacementWithEntrySync(event.id)!!.placement.logDate)
            assertEquals(dec21.toString(), dao.getActivePlacementWithEntrySync(note.id)!!.placement.logDate)
            assertEquals(LogScope.MONTHLY, dao.getActivePlacementWithEntrySync(monthly.id)!!.placement.logScope)
            assertEquals(LogScope.FUTURE, dao.getActivePlacementWithEntrySync(future.id)!!.placement.logScope)
            assertEquals(dec23.toString(), dao.getActivePlacementWithEntrySync(futureDaily.id)!!.placement.logDate)

            // Idempotent second call.
            assertTrue(queue.dispatch(JournalCommand.MigrateOpenDailyTasksBeforeDate(dec22)).isEmpty())
        } finally {
            queue.close()
        }
    }

    private object NoOpTransactionRunner : TransactionRunner {
        override fun <R> runInTransaction(block: () -> R): R = block()
    }

    private class FakeJournalWriteDao(
        private val onMutation: () -> Unit = {},
        private val onUpsertEntry: (JournalEntryEntity) -> Unit = {}
    ) : JournalWriteDao {
        val entries = LinkedHashMap<String, JournalEntryEntity>()
        val placements = LinkedHashMap<String, EntryPlacementEntity>()
        val appLinks = LinkedHashMap<String, MutableList<EntryAppLinkEntity>>()
        var failOnContent: String? = null

        override fun getActivePlacementWithEntrySync(entryId: String): PlacementWithEntryAndApps? {
            val placement = placements.values
                .filter { it.entryId == entryId }
                .sortedWith(compareByDescending<EntryPlacementEntity> { it.isActive }.thenByDescending { it.sequenceIndex })
                .firstOrNull() ?: return null
            val entry = entries[entryId] ?: return null
            return PlacementWithEntryAndApps(
                placement = placement,
                entryWithApps = JournalEntryWithApps(
                    entry = entry,
                    appLinks = appLinks[entryId].orEmpty()
                )
            )
        }

        override fun getPlacementEntityByIdSync(placementId: String): EntryPlacementEntity? =
            placements[placementId]

        override fun getCanonicalAggregateByIdSync(entryId: String): CanonicalEntryAggregate? {
            val entry = entries[entryId] ?: return null
            return CanonicalEntryAggregate(
                entry = entry,
                placements = placements.values.filter { it.entryId == entryId },
                appLinks = appLinks[entryId].orEmpty()
            )
        }

        override fun getNextSortOrderSync(scope: LogScope, yearMonth: String, date: String): Int =
            placements.values
                .filter { it.logScope == scope && it.yearMonth == yearMonth && it.logDate == date }
                .maxOfOrNull { it.sortOrder + 1 } ?: 0

        override fun getMaxSequenceIndexSync(entryId: String): Int? =
            placements.values.filter { it.entryId == entryId }.maxOfOrNull { it.sequenceIndex }

        override fun getOpenDailyTaskPlacementsBeforeDateSync(targetDate: String): List<EntryPlacementEntity> =
            placements.values
                .filter { placement ->
                    val entry = entries[placement.entryId]
                    placement.isActive &&
                        placement.logScope == LogScope.DAILY &&
                        placement.logDate < targetDate &&
                        entry != null &&
                        entry.type == BulletType.TASK &&
                        entry.status == TaskStatus.OPEN
                }
                .sortedWith(
                    compareBy<EntryPlacementEntity>({ it.logDate }, { it.sortOrder }, { it.createdAtEpochMs })
                )

        override fun upsertEntry(entry: JournalEntryEntity) {
            onMutation()
            if (failOnContent != null && entry.content == failOnContent) {
                throw IllegalStateException("Simulated write failure")
            }
            onUpsertEntry(entry)
            entries[entry.id] = entry
        }

        override fun upsertPlacement(placement: EntryPlacementEntity) {
            onMutation()
            placements[placement.id] = placement
        }

        override fun insertPlacements(placements: List<EntryPlacementEntity>) {
            onMutation()
            placements.forEach { this.placements[it.id] = it }
        }

        override fun insertAppLinks(links: List<EntryAppLinkEntity>) {
            onMutation()
            links.forEach { link ->
                appLinks.getOrPut(link.entryId) { mutableListOf() }.add(link)
            }
        }

        override fun updateEntryDetails(entryId: String, details: String?, updatedAtEpochMs: Long) {
            onMutation()
            entries[entryId]?.let { entries[entryId] = it.copy(details = details, updatedAtEpochMs = updatedAtEpochMs) }
        }

        override fun updateEntryStatus(entryId: String, status: com.sheepieslab.journallauncher.domain.model.TaskStatus, updatedAtEpochMs: Long) {
            onMutation()
            entries[entryId]?.let { entries[entryId] = it.copy(status = status, updatedAtEpochMs = updatedAtEpochMs) }
        }

        override fun updateEntryPriority(entryId: String, isPriority: Boolean, updatedAtEpochMs: Long) {
            onMutation()
            entries[entryId]?.let { entries[entryId] = it.copy(isPriority = isPriority, updatedAtEpochMs = updatedAtEpochMs) }
        }

        override fun updateEntryInspiration(entryId: String, isInspiration: Boolean, updatedAtEpochMs: Long) {
            onMutation()
            entries[entryId]?.let { entries[entryId] = it.copy(isInspiration = isInspiration, updatedAtEpochMs = updatedAtEpochMs) }
        }

        override fun touchEntry(entryId: String, updatedAtEpochMs: Long) {
            onMutation()
            entries[entryId]?.let { entries[entryId] = it.copy(updatedAtEpochMs = updatedAtEpochMs) }
        }

        override fun deleteAppLinksForEntry(entryId: String) {
            onMutation()
            appLinks.remove(entryId)
        }

        override fun deletePlacementsForEntry(entryId: String) {
            onMutation()
            placements.entries.removeAll { it.value.entryId == entryId }
        }

        override fun deletePlacementById(placementId: String) {
            onMutation()
            placements.remove(placementId)
        }

        override fun deleteEntryById(id: String) {
            onMutation()
            entries.remove(id)
            deletePlacementsForEntry(id)
            deleteAppLinksForEntry(id)
        }

        override fun deleteAllEntries() {
            onMutation()
            entries.clear()
            placements.clear()
            appLinks.clear()
        }
    }
}
