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

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sheepieslab.journallauncher.R
import com.sheepieslab.journallauncher.ui.theme.JournalLauncherTheme
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LicenseAttributionDialog(
    appVersion: String,
    onDismiss: () -> Unit
) {
    val resources = LocalResources.current
    val isInspection = LocalInspectionMode.current
    var selectedLicense by remember { mutableStateOf<LicenseType?>(null) }
    var apache2Text by remember { mutableStateOf("") }

    LaunchedEffect(resources, isInspection) {
        if (!isInspection) {
            apache2Text = withContext(Dispatchers.IO) {
                runCatching {
                    resources
                        .openRawResource(R.raw.apache_2_0_license)
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                }.getOrDefault("")
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (selectedLicense != null) {
                selectedLicense = null
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        LicenseAttributionScaffold(
            appVersion = appVersion,
            selectedLicense = selectedLicense,
            apache2Text = apache2Text,
            onSelectLicense = { selectedLicense = it },
            onBackFromLicense = { selectedLicense = null },
            onClose = onDismiss
        )
    }
}

@Composable
internal fun LicenseAttributionScaffold(
    appVersion: String,
    selectedLicense: LicenseType?,
    apache2Text: String,
    onSelectLicense: (LicenseType) -> Unit,
    onBackFromLicense: () -> Unit,
    onClose: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val layoutDirection = LocalLayoutDirection.current
    val appItems = remember {
        LicenseAttributions.items.filter { it.category == AttributionCategory.APP }
    }
    val dataItems = remember {
        LicenseAttributions.items.filter { it.category == AttributionCategory.DATA_SOURCE }
    }
    val libraryItems = remember {
        LicenseAttributions.items.filter { it.category == AttributionCategory.OPEN_SOURCE_LIBRARY }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        if (selectedLicense == null) {
                            IconButton(onClick = onClose) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close licenses"
                                )
                            }
                        } else {
                            IconButton(onClick = onBackFromLicense) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to attributions"
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = selectedLicense?.displayName ?: "Licenses & Attribution",
                            maxLines = 1
                        )
                    },
                    actions = {
                        if (selectedLicense != null) {
                            IconButton(
                                onClick = { openUriSafely(uriHandler, selectedLicense.url) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open license webpage"
                                )
                            }
                        }
                    }
                )
                HorizontalDivider(thickness = WallpaperSurfaceDefaults.dividerThickness())
            }
        }
    ) { innerPadding ->
        if (selectedLicense == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "section-app") {
                    AttributionSectionHeader("Application")
                }
                items(items = appItems, key = { it.id }) { item ->
                    ApplicationAttributionCard(
                        item = item,
                        appVersion = appVersion,
                        onOpenLicense = { onSelectLicense(item.license) }
                    )
                }

                item(key = "section-data") {
                    Spacer(modifier = Modifier.height(6.dp))
                    AttributionSectionHeader("Data Attribution")
                }
                items(items = dataItems, key = { it.id }) { item ->
                    AttributionCard(
                        item = item,
                        onOpenLicense = { onSelectLicense(item.license) },
                        onOpenWebsite = item.url?.let { url ->
                            { openUriSafely(uriHandler, url) }
                        }
                    )
                }

                item(key = "section-libraries") {
                    Spacer(modifier = Modifier.height(6.dp))
                    AttributionSectionHeader("Open-Source Libraries")
                }
                items(items = libraryItems, key = { it.id }) { item ->
                    AttributionCard(
                        item = item,
                        onOpenLicense = { onSelectLicense(item.license) },
                        onOpenWebsite = item.url?.let { url ->
                            { openUriSafely(uriHandler, url) }
                        }
                    )
                }
            }
        } else {
            val text = remember(selectedLicense, apache2Text) {
                LicenseAttributions.licenseTextFor(selectedLicense, apache2Text)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = selectedLicense.url,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttributionSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun ApplicationAttributionCard(
    item: LicenseAttribution,
    appVersion: String,
    onOpenLicense: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = WallpaperSurfaceDefaults.cardBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = WallpaperSurfaceDefaults.chipBorder(selected = false),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "v$appVersion",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = item.author,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(2.dp))
            FilledTonalButton(onClick = onOpenLicense) {
                Text("Read ${item.license.displayName}")
            }
        }
    }
}

@Composable
private fun AttributionCard(
    item: LicenseAttribution,
    onOpenLicense: () -> Unit,
    onOpenWebsite: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = WallpaperSurfaceDefaults.cardBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = item.author,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            item.notice?.let { notice ->
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onOpenLicense,
                    shape = RoundedCornerShape(8.dp),
                    border = WallpaperSurfaceDefaults.chipBorder(selected = true),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = item.license.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (onOpenWebsite != null) {
                    TextButton(onClick = onOpenWebsite) {
                        Text("Website")
                    }
                }
            }
        }
    }
}

private fun openUriSafely(uriHandler: UriHandler, uri: String) {
    try {
        uriHandler.openUri(uri)
    } catch (_: RuntimeException) {
        // Ignore when no browser or handler is available on the device.
    }
}

internal fun resolveAppVersionName(context: Context): String {
    return runCatching {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
    }.getOrDefault("1.0")
}

@Preview(name = "Licenses (Light)", showSystemUi = true)
@Composable
private fun LicenseAttributionLightPreview() {
    JournalLauncherTheme(darkTheme = false, dynamicColor = false, eInkMode = false) {
        LicenseAttributionScaffold(
            appVersion = "1.0",
            selectedLicense = null,
            apache2Text = "",
            onSelectLicense = {},
            onBackFromLicense = {},
            onClose = {}
        )
    }
}

@Preview(name = "Licenses (E-ink)", showSystemUi = true)
@Composable
private fun LicenseAttributionEInkPreview() {
    JournalLauncherTheme(darkTheme = false, dynamicColor = false, eInkMode = true) {
        LicenseAttributionScaffold(
            appVersion = "1.0",
            selectedLicense = null,
            apache2Text = "",
            onSelectLicense = {},
            onBackFromLicense = {},
            onClose = {}
        )
    }
}
