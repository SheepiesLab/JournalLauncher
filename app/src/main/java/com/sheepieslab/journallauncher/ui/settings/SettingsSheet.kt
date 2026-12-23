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

package com.sheepieslab.journallauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.data.prefs.LauncherSettings
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: LauncherSettings,
    isDefaultLauncher: Boolean,
    onRequestDefaultLauncher: () -> Unit,
    onScrimAlphaChange: (Float) -> Unit,
    onHideCompletedChange: (Boolean) -> Unit,
    onEInkModeChange: (Boolean) -> Unit,
    onExportMarkdown: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val versionName = remember(context, isInspection) {
        if (isInspection) "1.0" else resolveAppVersionName(context)
    }
    var showLicensesDialog by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Home, contentDescription = null) },
                headlineContent = { Text("Home launcher") },
                supportingContent = {
                    Text(
                        if (isDefaultLauncher) {
                            "Journal Launcher is your active Home app"
                        } else {
                            "Not set as your default Home app"
                        }
                    )
                },
                trailingContent = {
                    FilledTonalButton(onClick = onRequestDefaultLauncher) {
                        Text(if (isDefaultLauncher) "Manage" else "Set default")
                    }
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                thickness = WallpaperSurfaceDefaults.dividerThickness()
            )

            ListItem(
                modifier = Modifier.toggleable(
                    value = settings.eInkMode,
                    role = Role.Switch,
                    onValueChange = onEInkModeChange
                ),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Contrast, contentDescription = null) },
                headlineContent = { Text("E-ink mode") },
                supportingContent = {
                    Text("High contrast, thick borders, and reduced motion for color e-ink screens")
                },
                trailingContent = {
                    Switch(
                        checked = settings.eInkMode,
                        onCheckedChange = null
                    )
                }
            )

            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .alpha(if (settings.eInkMode) 0.55f else 1f)
            ) {
                val pct = (settings.wallpaperScrimAlpha * 100).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Wallpaper dim",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (settings.eInkMode) "Off" else "$pct%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (settings.eInkMode) {
                        "Solid paper background active in E-ink mode"
                    } else {
                        "Adjust contrast over your home wallpaper"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.wallpaperScrimAlpha,
                    onValueChange = onScrimAlphaChange,
                    enabled = !settings.eInkMode,
                    valueRange = WallpaperSurfaceDefaults.MinScrimAlpha..WallpaperSurfaceDefaults.MaxScrimAlpha,
                    modifier = Modifier.semantics {
                        contentDescription = "Wallpaper dim, $pct percent"
                    }
                )
            }

            ListItem(
                modifier = Modifier.toggleable(
                    value = settings.hideCompletedTasks,
                    role = Role.Switch,
                    onValueChange = onHideCompletedChange
                ),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text("Hide completed tasks") },
                supportingContent = { Text("Keep Daily logs focused on open items") },
                trailingContent = {
                    Switch(
                        checked = settings.hideCompletedTasks,
                        onCheckedChange = null
                    )
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                thickness = WallpaperSurfaceDefaults.dividerThickness()
            )

            Text(
                text = "Backup & Export",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
            )

            settings.lastBackupEpochMs?.let { epochMs ->
                val formatter = remember {
                    DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.getDefault())
                }
                val formatted = Instant.ofEpochMilli(epochMs)
                    .atZone(ZoneId.systemDefault())
                    .format(formatter)
                Text(
                    text = "Last JSON backup: $formatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }

            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                headlineContent = { Text("Export Markdown (.md)") },
                supportingContent = { Text("Readable archive with journal symbols and app links") },
                trailingContent = {
                    FilledTonalButton(onClick = onExportMarkdown) {
                        Text("Export")
                    }
                }
            )

            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Backup, contentDescription = null) },
                headlineContent = { Text("Backup to JSON (.json)") },
                supportingContent = { Text("Journal entries only; app drawer & settings stay local") },
                trailingContent = {
                    FilledTonalButton(onClick = onExportJson) {
                        Text("Backup")
                    }
                }
            )

            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                headlineContent = { Text("Restore from JSON (.json)") },
                supportingContent = { Text("Merge or replace journal entries only") },
                trailingContent = {
                    FilledTonalButton(onClick = onImportJson) {
                        Text("Restore")
                    }
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                thickness = WallpaperSurfaceDefaults.dividerThickness()
            )

            Text(
                text = "About",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
            )

            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
                headlineContent = { Text("Licenses & attribution") },
                supportingContent = {
                    Text("Journal Launcher v$versionName · Apache 2.0, open-source & Open-Meteo")
                },
                trailingContent = {
                    FilledTonalButton(onClick = { showLicensesDialog = true }) {
                        Text("View")
                    }
                }
            )
        }
    }

    if (showLicensesDialog) {
        LicenseAttributionDialog(
            appVersion = versionName,
            onDismiss = { showLicensesDialog = false }
        )
    }
}

@Composable
fun RestoreModeDialog(
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Choose how to apply this backup to your current journal.")
                Button(
                    onClick = onMerge,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Merge with existing entries")
                }
                OutlinedButton(
                    onClick = onReplace,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Replace entire journal")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
