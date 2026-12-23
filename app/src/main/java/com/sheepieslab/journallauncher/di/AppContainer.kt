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

package com.sheepieslab.journallauncher.di

import android.content.Context
import com.sheepieslab.journallauncher.data.launcher.InstalledAppsRepository
import com.sheepieslab.journallauncher.data.local.JournalLauncherDatabase
import com.sheepieslab.journallauncher.data.prefs.LauncherPreferences
import com.sheepieslab.journallauncher.data.repository.JournalCommandDispatcher
import com.sheepieslab.journallauncher.data.repository.JournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.RoomJournalCommandHandler
import com.sheepieslab.journallauncher.data.repository.RoomJournalQueryRepository
import com.sheepieslab.journallauncher.data.repository.SingleThreadJournalCommandQueue
import com.sheepieslab.journallauncher.data.repository.TransactionRunner
import java.util.concurrent.Callable

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database: JournalLauncherDatabase by lazy {
        JournalLauncherDatabase.create(appContext)
    }

    val journalQueries: JournalQueryRepository by lazy {
        RoomJournalQueryRepository(database.journalReadDao())
    }

    private val commandQueue: SingleThreadJournalCommandQueue by lazy {
        SingleThreadJournalCommandQueue { assertWriterThread ->
            RoomJournalCommandHandler(
                dao = database.journalWriteDao(),
                transactionRunner = object : TransactionRunner {
                    override fun <R> runInTransaction(block: () -> R): R =
                        database.runInTransaction(Callable { block() })
                },
                assertWriterThread = assertWriterThread
            )
        }
    }

    val journalCommands: JournalCommandDispatcher
        get() = commandQueue

    val launcherPreferences: LauncherPreferences by lazy {
        LauncherPreferences(appContext)
    }

    val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(appContext)
    }
}
