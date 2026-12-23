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

package com.sheepieslab.journallauncher.data.backup

import com.sheepieslab.journallauncher.domain.model.BulletEntry
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

object JsonBackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(
        entries: List<BulletEntry>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val backup = JournalLauncherBackup(
            schemaVersion = JournalLauncherBackup.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = exportedAtEpochMs,
            entries = entries.map(BackupEntry::fromDomain)
        )
        return json.encodeToString(backup)
    }

    fun decode(rawJson: String): Result<JournalLauncherBackup> = try {
        val backup = json.decodeFromString<JournalLauncherBackup>(rawJson)
        if (backup.schemaVersion > JournalLauncherBackup.CURRENT_SCHEMA_VERSION || backup.schemaVersion < 1) {
            Result.failure(
                IllegalArgumentException("Unsupported backup schema version: ${backup.schemaVersion}")
            )
        } else {
            // Validate canonical mapping (including v1/v2 collapse) before returning success.
            backup.toDomainEntries()
            Result.success(backup)
        }
    } catch (e: SerializationException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    }
}
