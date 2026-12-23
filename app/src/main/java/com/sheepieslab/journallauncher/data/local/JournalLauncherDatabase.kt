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

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sheepieslab.journallauncher.data.local.dao.JournalReadDao
import com.sheepieslab.journallauncher.data.local.dao.JournalWriteDao
import com.sheepieslab.journallauncher.data.local.entity.EntryAppLinkEntity
import com.sheepieslab.journallauncher.data.local.entity.EntryPlacementEntity
import com.sheepieslab.journallauncher.data.local.entity.JournalEntryEntity

@Database(
    entities = [
        JournalEntryEntity::class,
        EntryPlacementEntity::class,
        EntryAppLinkEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class JournalLauncherDatabase : RoomDatabase() {
    abstract fun journalReadDao(): JournalReadDao
    abstract fun journalWriteDao(): JournalWriteDao

    companion object {
        private const val DATABASE_NAME = "journal_launcher.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `yearMonth` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `journal_entries` SET `yearMonth` = substr(`logDate`, 1, 7)")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `hasSpecificDay` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `originScope` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `originDate` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `targetEntryId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `targetScope` TEXT DEFAULT NULL")

                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_logScope_yearMonth` " +
                        "ON `journal_entries` (`logScope`, `yearMonth`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_logScope_logDate` " +
                        "ON `journal_entries` (`logScope`, `logDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_originEntryId` " +
                        "ON `journal_entries` (`originEntryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_targetEntryId` " +
                        "ON `journal_entries` (`targetEntryId`)"
                )

                db.execSQL(
                    """
                    UPDATE `journal_entries`
                    SET `originScope` = (
                            SELECT p.`logScope` FROM `journal_entries` AS p
                            WHERE p.`id` = `journal_entries`.`originEntryId`
                        ),
                        `originDate` = (
                            SELECT p.`logDate` FROM `journal_entries` AS p
                            WHERE p.`id` = `journal_entries`.`originEntryId`
                        )
                    WHERE `originEntryId` IS NOT NULL
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    UPDATE `journal_entries`
                    SET `targetEntryId` = (
                            SELECT c.`id` FROM `journal_entries` AS c
                            WHERE c.`originEntryId` = `journal_entries`.`id`
                            ORDER BY c.`createdAtEpochMs` DESC
                            LIMIT 1
                        ),
                        `targetScope` = (
                            SELECT c.`logScope` FROM `journal_entries` AS c
                            WHERE c.`originEntryId` = `journal_entries`.`id`
                            ORDER BY c.`createdAtEpochMs` DESC
                            LIMIT 1
                        )
                    WHERE `status` IN ('MIGRATED', 'SCHEDULED')
                    """.trimIndent()
                )
            }
        }

        private data class V2Row(
            val id: String,
            val logDate: String,
            val yearMonth: String,
            val logScope: String,
            val hasSpecificDay: Int,
            val collectionId: String?,
            val type: String,
            val status: String,
            val content: String,
            val details: String?,
            val eventTimeMinutes: Int?,
            val isPriority: Int,
            val isInspiration: Int,
            val sortOrder: Int,
            val originEntryId: String?,
            val targetEntryId: String?,
            val createdAtEpochMs: Long,
            val updatedAtEpochMs: Long
        )

        private data class V2AppLink(
            val entryId: String,
            val packageName: String,
            val activityName: String,
            val userSerialNumber: Long,
            val cachedLabel: String,
            val sortOrder: Int
        )

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Read all v2 entries and app links into memory before recreating tables.
                val v2Rows = mutableListOf<V2Row>()
                db.query(
                    """
                    SELECT id, logDate, yearMonth, logScope, hasSpecificDay, collectionId,
                           type, status, content, details, eventTimeMinutes,
                           isPriority, isInspiration, sortOrder,
                           originEntryId, targetEntryId, createdAtEpochMs, updatedAtEpochMs
                    FROM `journal_entries`
                    ORDER BY createdAtEpochMs ASC, id ASC
                    """.trimIndent()
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val logDate = cursor.getString(1)
                        val rawYm = cursor.getString(2)
                        v2Rows.add(
                            V2Row(
                                id = cursor.getString(0),
                                logDate = logDate,
                                yearMonth = if (rawYm.isNotBlank()) rawYm else logDate.take(7),
                                logScope = cursor.getString(3),
                                hasSpecificDay = cursor.getInt(4),
                                collectionId = if (cursor.isNull(5)) null else cursor.getString(5),
                                type = cursor.getString(6),
                                status = cursor.getString(7),
                                content = cursor.getString(8),
                                details = if (cursor.isNull(9)) null else cursor.getString(9),
                                eventTimeMinutes = if (cursor.isNull(10)) null else cursor.getInt(10),
                                isPriority = cursor.getInt(11),
                                isInspiration = cursor.getInt(12),
                                sortOrder = cursor.getInt(13),
                                originEntryId = if (cursor.isNull(14)) null else cursor.getString(14),
                                targetEntryId = if (cursor.isNull(15)) null else cursor.getString(15),
                                createdAtEpochMs = cursor.getLong(16),
                                updatedAtEpochMs = cursor.getLong(17)
                            )
                        )
                    }
                }

                val v2LinksByEntryId = mutableMapOf<String, MutableList<V2AppLink>>()
                db.query(
                    """
                    SELECT entryId, packageName, activityName, userSerialNumber, cachedLabel, sortOrder
                    FROM `entry_app_links`
                    ORDER BY sortOrder ASC, id ASC
                    """.trimIndent()
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val link = V2AppLink(
                            entryId = cursor.getString(0),
                            packageName = cursor.getString(1),
                            activityName = cursor.getString(2),
                            userSerialNumber = cursor.getLong(3),
                            cachedLabel = cursor.getString(4),
                            sortOrder = cursor.getInt(5)
                        )
                        v2LinksByEntryId.getOrPut(link.entryId) { mutableListOf() }.add(link)
                    }
                }

                // 2. Collapse v2 origin/target chains into canonical entries + ordered placements.
                val byId = v2Rows.associateBy { it.id }
                val childrenByOrigin = v2Rows
                    .filter { it.originEntryId != null }
                    .groupBy { it.originEntryId!! }
                val visited = mutableSetOf<String>()
                val chains = mutableListOf<List<V2Row>>()

                fun walkChain(startRoot: V2Row) {
                    val chain = mutableListOf<V2Row>()
                    var current: V2Row? = startRoot
                    while (current != null && visited.add(current.id)) {
                        chain.add(current)
                        val nextByTarget = current.targetEntryId?.let { byId[it] }
                            ?.takeIf { it.id !in visited }
                        val nextByOrigin = childrenByOrigin[current.id]
                            ?.firstOrNull { it.id !in visited }
                        current = nextByTarget ?: nextByOrigin
                    }
                    if (chain.isNotEmpty()) chains.add(chain)
                }

                v2Rows.forEach { row ->
                    if (row.id !in visited) {
                        val rootVisited = mutableSetOf(row.id)
                        var root = row
                        while (true) {
                            val parentId = root.originEntryId ?: break
                            if (parentId in visited || !rootVisited.add(parentId)) break
                            val parent = byId[parentId] ?: break
                            root = parent
                        }
                        walkChain(root)
                    }
                }
                v2Rows.forEach { row ->
                    if (row.id !in visited) {
                        chains.add(listOf(row))
                        visited.add(row.id)
                    }
                }

                // 3. Recreate tables with exact Room v3 DDL and indices.
                db.execSQL("DROP TABLE IF EXISTS `entry_app_links`")
                db.execSQL("DROP TABLE IF EXISTS `journal_entries`")

                db.execSQL(
                    """
                    CREATE TABLE `journal_entries` (
                        `id` TEXT NOT NULL,
                        `collectionId` TEXT,
                        `type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `details` TEXT,
                        `eventTimeMinutes` INTEGER,
                        `isPriority` INTEGER NOT NULL,
                        `isInspiration` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_collectionId` " +
                        "ON `journal_entries` (`collectionId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_journal_entries_status` " +
                        "ON `journal_entries` (`status`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE `entry_placements` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `logScope` TEXT NOT NULL,
                        `logDate` TEXT NOT NULL,
                        `yearMonth` TEXT NOT NULL,
                        `hasSpecificDay` INTEGER NOT NULL,
                        `placementStatus` TEXT NOT NULL,
                        `sequenceIndex` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`entryId`) REFERENCES `journal_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_entry_placements_entryId_sequenceIndex` " +
                        "ON `entry_placements` (`entryId`, `sequenceIndex`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_placements_entryId_isActive` " +
                        "ON `entry_placements` (`entryId`, `isActive`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_placements_logScope_logDate` " +
                        "ON `entry_placements` (`logScope`, `logDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_placements_logScope_yearMonth` " +
                        "ON `entry_placements` (`logScope`, `yearMonth`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_placements_isActive_logScope_logDate` " +
                        "ON `entry_placements` (`isActive`, `logScope`, `logDate`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE `entry_app_links` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `activityName` TEXT NOT NULL,
                        `userSerialNumber` INTEGER NOT NULL,
                        `cachedLabel` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        FOREIGN KEY(`entryId`) REFERENCES `journal_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_app_links_entryId` " +
                        "ON `entry_app_links` (`entryId`)"
                )

                // 4. Insert collapsed canonical entries, placements, and deduplicated app links.
                val insertEntrySql = """
                    INSERT INTO `journal_entries` (
                        `id`, `collectionId`, `type`, `status`, `content`, `details`,
                        `eventTimeMinutes`, `isPriority`, `isInspiration`,
                        `createdAtEpochMs`, `updatedAtEpochMs`
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()

                val insertPlacementSql = """
                    INSERT INTO `entry_placements` (
                        `id`, `entryId`, `logScope`, `logDate`, `yearMonth`,
                        `hasSpecificDay`, `placementStatus`, `sequenceIndex`,
                        `isActive`, `sortOrder`, `createdAtEpochMs`
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()

                val insertLinkSql = """
                    INSERT INTO `entry_app_links` (
                        `entryId`, `packageName`, `activityName`, `userSerialNumber`,
                        `cachedLabel`, `sortOrder`
                    ) VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()

                chains.forEach { chain ->
                    val terminal = chain.last()
                    val canonicalStatus = when (terminal.status) {
                        "MIGRATED", "SCHEDULED" -> "OPEN"
                        else -> terminal.status
                    }
                    val canonicalDetails = terminal.details
                        ?: chain.asReversed().firstNotNullOfOrNull { it.details }
                    val minCreated = chain.minOf { it.createdAtEpochMs }
                    val maxUpdated = chain.maxOf { it.updatedAtEpochMs }

                    db.execSQL(
                        insertEntrySql,
                        arrayOf<Any?>(
                            terminal.id,
                            terminal.collectionId,
                            terminal.type,
                            canonicalStatus,
                            terminal.content,
                            canonicalDetails,
                            terminal.eventTimeMinutes,
                            terminal.isPriority,
                            terminal.isInspiration,
                            minCreated,
                            maxUpdated
                        )
                    )

                    chain.forEachIndexed { idx, node ->
                        val isActive = idx == chain.lastIndex
                        val placementStatus = when {
                            isActive -> "OPEN"
                            node.status == "SCHEDULED" -> "SCHEDULED"
                            else -> "MIGRATED"
                        }
                        db.execSQL(
                            insertPlacementSql,
                            arrayOf<Any?>(
                                node.id,
                                terminal.id,
                                node.logScope,
                                node.logDate,
                                node.yearMonth,
                                node.hasSpecificDay,
                                placementStatus,
                                idx,
                                if (isActive) 1 else 0,
                                node.sortOrder,
                                node.createdAtEpochMs
                            )
                        )
                    }

                    val chosenLinks = chain.asReversed()
                        .firstOrNull { !v2LinksByEntryId[it.id].isNullOrEmpty() }
                        ?.let { v2LinksByEntryId[it.id].orEmpty() }
                        .orEmpty()
                    val dedupedLinks = chosenLinks.distinctBy {
                        "${it.packageName}/${it.activityName}/${it.userSerialNumber}"
                    }
                    dedupedLinks.forEachIndexed { idx, link ->
                        db.execSQL(
                            insertLinkSql,
                            arrayOf<Any?>(
                                terminal.id,
                                link.packageName,
                                link.activityName,
                                link.userSerialNumber,
                                link.cachedLabel,
                                idx
                            )
                        )
                    }
                }
            }
        }

        fun create(context: Context): JournalLauncherDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                JournalLauncherDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
