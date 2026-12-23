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

package com.sheepieslab.journallauncher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sheepieslab.journallauncher.domain.model.DrawerItem
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.LocalDate

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "launcher_preferences"
)

data class LauncherSettings(
    val wallpaperScrimAlpha: Float = WallpaperSurfaceDefaults.DefaultScrimAlpha,
    val hideCompletedTasks: Boolean = false,
    val eInkMode: Boolean = false,
    val pinnedAppKeys: List<String> = emptyList(),
    val hasConfiguredDock: Boolean = false,
    val lastBackupEpochMs: Long? = null,
    val lastAutoMigratedDate: LocalDate? = null,
    val drawerAppOrder: List<String> = emptyList(),
    val drawerLayouts: Map<Int, Map<Int, DrawerItem>> = emptyMap()
)

class LauncherPreferences(
    private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val WALLPAPER_SCRIM_ALPHA = floatPreferencesKey("wallpaper_scrim_alpha")
        val HIDE_COMPLETED_TASKS = booleanPreferencesKey("hide_completed_tasks")
        val E_INK_MODE = booleanPreferencesKey("e_ink_mode")
        val PINNED_APP_KEYS = stringPreferencesKey("pinned_app_keys")
        val DRAWER_LAYOUTS = stringPreferencesKey("drawer_layouts")
        val DRAWER_APP_ORDER = stringPreferencesKey("drawer_app_order")
        val LAST_BACKUP_EPOCH_MS = longPreferencesKey("last_backup_epoch_ms")
        val LAST_AUTO_MIGRATED_DATE = stringPreferencesKey("last_auto_migrated_date")
    }

    val settings: Flow<LauncherSettings> = context.launcherDataStore.data.map { prefs ->
        val rawPinned = prefs[Keys.PINNED_APP_KEYS]
        val pinned = if (rawPinned.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<String>>(rawPinned) }.getOrDefault(emptyList())
        }
        LauncherSettings(
            wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM_ALPHA]
                ?: WallpaperSurfaceDefaults.DefaultScrimAlpha)
                .coerceIn(WallpaperSurfaceDefaults.MinScrimAlpha, WallpaperSurfaceDefaults.MaxScrimAlpha),
            hideCompletedTasks = prefs[Keys.HIDE_COMPLETED_TASKS] ?: false,
            eInkMode = prefs[Keys.E_INK_MODE] ?: false,
            pinnedAppKeys = pinned.take(MAX_PINNED_APPS),
            hasConfiguredDock = Keys.PINNED_APP_KEYS in prefs,
            lastBackupEpochMs = prefs[Keys.LAST_BACKUP_EPOCH_MS],
            lastAutoMigratedDate = prefs[Keys.LAST_AUTO_MIGRATED_DATE]?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            },
            drawerLayouts = readDrawerLayouts(prefs),
            drawerAppOrder = prefs[Keys.DRAWER_APP_ORDER]?.let {
                runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
            }.orEmpty()
        )
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(
            WallpaperSurfaceDefaults.MinScrimAlpha,
            WallpaperSurfaceDefaults.MaxScrimAlpha
        )
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_SCRIM_ALPHA] = clamped
        }
    }

    suspend fun setHideCompletedTasks(hide: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.HIDE_COMPLETED_TASKS] = hide
        }
    }

    suspend fun setEInkMode(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.E_INK_MODE] = enabled
        }
    }

    suspend fun togglePinnedApp(appKey: String, maxPinned: Int = MAX_PINNED_APPS) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_APP_KEYS]
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
                .orEmpty()
                .toMutableList()
            if ("" in current) {
                val existing = current.indexOf(appKey)
                val emptySlot = current.indexOf("")
                current[if (existing >= 0) existing else emptySlot] =
                    if (existing >= 0) "" else appKey
            } else if (appKey in current) {
                current.remove(appKey)
            } else {
                if (current.size >= maxPinned) {
                    current.removeAt(0)
                }
                current.add(appKey)
            }
            prefs[Keys.PINNED_APP_KEYS] = json.encodeToString(current)
        }
    }

    suspend fun setPinnedAppKeys(keys: List<String>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PINNED_APP_KEYS] = json.encodeToString(
                keys.filterIndexed { index, key -> key.isEmpty() || keys.indexOf(key) == index }
                    .take(MAX_PINNED_APPS)
            )
        }
    }

    private fun readDrawerLayouts(prefs: Preferences): Map<Int, Map<Int, DrawerItem>> =
        prefs[Keys.DRAWER_LAYOUTS]?.let {
            runCatching { json.decodeFromString<Map<Int, Map<Int, DrawerItem>>>(it) }.getOrNull()
        }.orEmpty()

    suspend fun setDrawerLayout(profile: Int, cells: Map<Int, DrawerItem>, dockKeys: List<String>?) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.DRAWER_LAYOUTS] = json.encodeToString(readDrawerLayouts(prefs) + (profile to cells))
            if (dockKeys != null) prefs[Keys.PINNED_APP_KEYS] = json.encodeToString(dockKeys)
        }
    }

    suspend fun setLastBackupEpochMs(epochMs: Long) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_EPOCH_MS] = epochMs
        }
    }

    suspend fun setLastAutoMigratedDate(date: LocalDate) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_MIGRATED_DATE] = date.toString()
        }
    }

    companion object {
        const val MAX_PINNED_APPS = 4
    }
}
