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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.sheepieslab.journallauncher.data.launcher.DefaultLauncherHelper
import com.sheepieslab.journallauncher.ui.home.HomeRoute
import com.sheepieslab.journallauncher.ui.home.HomeViewModel
import com.sheepieslab.journallauncher.ui.theme.JournalLauncherTheme
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels {
        val app = application as JournalLauncherApplication
        HomeViewModel.factory(app.appContainer)
    }

    private val dateChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            homeViewModel.onSystemDateChanged(LocalDate.now())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            dateChangedReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        homeViewModel.setDefaultLauncherStatus(DefaultLauncherHelper.isDefaultHomeApp(this))
        if (savedInstanceState == null) {
            handleNavigationIntent(intent)
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val eInkMode = uiState.settings.eInkMode
            val darkTheme = isSystemInDarkTheme()

            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        val now = ZonedDateTime.now()
                        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                        val millisUntilMidnight = Duration.between(now, nextMidnight)
                            .toMillis()
                            .coerceAtLeast(1_000L)
                        delay((millisUntilMidnight + 250L).milliseconds)
                        homeViewModel.onSystemDateChanged(LocalDate.now())
                    }
                }
            }

            DisposableEffect(eInkMode, darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                window.isNavigationBarContrastEnforced = false
                onDispose {}
            }

            JournalLauncherTheme(
                darkTheme = darkTheme,
                eInkMode = eInkMode,
            ) {
                HomeRoute(
                    viewModel = homeViewModel,
                    onRequestDefaultLauncher = {
                        runCatching {
                            startActivity(DefaultLauncherHelper.createDefaultHomeIntent(this))
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeViewModel.onSystemDateChanged(LocalDate.now())
        homeViewModel.setDefaultLauncherStatus(DefaultLauncherHelper.isDefaultHomeApp(this))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homeViewModel.onSystemDateChanged(LocalDate.now())
        if (!handleNavigationIntent(intent) &&
            (intent.hasCategory(Intent.CATEGORY_HOME) || intent.action == Intent.ACTION_MAIN)
        ) {
            homeViewModel.onHomePressed()
        }
    }

    private fun handleNavigationIntent(intent: Intent?): Boolean {
        if (intent?.action != ACTION_OPEN_JOURNAL) return false
        val entryId = intent.getStringExtra(EXTRA_ENTRY_ID)?.trim().orEmpty()
        if (entryId.isNotEmpty()) {
            homeViewModel.openEntryById(entryId)
            return true
        }
        val rawDate = intent.getStringExtra(EXTRA_LOG_DATE)
        val parsedDate = rawDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        homeViewModel.openDateFromIntent(parsedDate ?: LocalDate.now())
        return true
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dateChangedReceiver) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_OPEN_JOURNAL = "com.sheepieslab.journallauncher.action.OPEN_JOURNAL"
        const val EXTRA_ENTRY_ID = "com.sheepieslab.journallauncher.extra.ENTRY_ID"
        const val EXTRA_LOG_DATE = "com.sheepieslab.journallauncher.extra.LOG_DATE"

        fun createOpenJournalIntent(
            context: Context,
            entryId: String? = null,
            date: LocalDate? = null,
        ): Intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_JOURNAL
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!entryId.isNullOrBlank()) {
                putExtra(EXTRA_ENTRY_ID, entryId)
            } else if (date != null) {
                putExtra(EXTRA_LOG_DATE, date.toString())
            }
        }
    }
}
