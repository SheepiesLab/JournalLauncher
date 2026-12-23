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

package com.sheepieslab.journallauncher.data.launcher

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.sheepieslab.journallauncher.domain.model.InstalledApp
import com.sheepieslab.journallauncher.domain.model.LinkedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class InstalledAppsRepository(
    context: Context
) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = appContext.getSystemService(UserManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val activityInfoCache = ConcurrentHashMap<String, LauncherActivityInfo>()
    private val iconCache = object : LruCache<String, ImageBitmap>(MAX_CACHED_ICONS) {}

    private val myUserHandle: UserHandle = Process.myUserHandle()
    private val selfPackageName: String = appContext.packageName

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            refreshAppsAsync(clearIconPrefix = "$packageName/")
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            refreshAppsAsync()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            refreshAppsAsync(clearIconPrefix = "$packageName/")
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) {
            refreshAppsAsync()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean
        ) {
            refreshAppsAsync()
        }
    }

    init {
        launcherApps.registerCallback(launcherCallback, Handler(Looper.getMainLooper()))
        refreshAppsAsync()
    }

    fun refreshAppsAsync(clearIconPrefix: String? = null) {
        scope.launch {
            if (clearIconPrefix != null) {
                iconCache.snapshot().keys
                    .filter { it.startsWith(clearIconPrefix) }
                    .forEach { iconCache.remove(it) }
            }
            val apps = queryAllApps()
            _installedApps.value = apps
        }
    }

    private fun queryAllApps(): List<InstalledApp> {
        val freshInfoMap = HashMap<String, LauncherActivityInfo>()
        val result = ArrayList<InstalledApp>()

        val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myUserHandle))
        for (userHandle in profiles) {
            val userSerial = userManager.getSerialNumberForUser(userHandle)
            val isWork = userHandle != myUserHandle
            val activities = runCatching {
                launcherApps.getActivityList(null, userHandle)
            }.getOrDefault(emptyList())

            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == selfPackageName) continue
                val activityName = info.name
                val label = info.label?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val app = InstalledApp(
                    packageName = pkg,
                    activityName = activityName,
                    userSerialNumber = userSerial,
                    label = label,
                    isWorkProfile = isWork
                )
                freshInfoMap[app.appKey] = info
                result.add(app)
            }
        }

        activityInfoCache.clear()
        activityInfoCache.putAll(freshInfoMap)

        return result.sortedWith(
            compareBy<InstalledApp> { it.isWorkProfile }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                .thenBy { it.packageName }
        )
    }

    fun getCachedIcon(appKey: String): ImageBitmap? = iconCache.get(appKey)

    suspend fun loadIcon(appKey: String): ImageBitmap? {
        iconCache.get(appKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(appKey)?.let { return@withContext it }
            val info = activityInfoCache[appKey] ?: return@withContext null
            val drawable = runCatching { info.getBadgedIcon(0) }.getOrNull() ?: return@withContext null
            val bitmap = drawableToBitmap(drawable).asImageBitmap()
            iconCache.put(appKey, bitmap)
            bitmap
        }
    }

    fun launchApp(
        packageName: String,
        activityName: String,
        userSerialNumber: Long
    ): Boolean {
        val userHandle = userManager.getUserForSerialNumber(userSerialNumber) ?: myUserHandle
        val component = ComponentName(packageName, activityName)
        return try {
            launcherApps.startMainActivity(component, userHandle, null, null)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun launchApp(app: InstalledApp): Boolean =
        launchApp(app.packageName, app.activityName, app.userSerialNumber)

    fun launchLinkedApp(app: LinkedApp): Boolean =
        launchApp(app.packageName, app.activityName, app.userSerialNumber)

    fun openAppInfo(app: InstalledApp): Boolean {
        val userHandle = userManager.getUserForSerialNumber(app.userSerialNumber) ?: myUserHandle
        val component = ComponentName(app.packageName, app.activityName)
        return try {
            launcherApps.startAppDetailsActivity(component, userHandle, null, null)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun unregister() {
        runCatching { launcherApps.unregisterCallback(launcherCallback) }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        val bitmap = createBitmap(ICON_SIZE_PX, ICON_SIZE_PX)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val MAX_CACHED_ICONS = 160
        private const val ICON_SIZE_PX = 128
    }
}
