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

package com.sheepieslab.journallauncher.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sheepieslab.journallauncher.data.weather.JournalWeatherRepository
import com.sheepieslab.journallauncher.data.weather.WeatherCity
import com.sheepieslab.journallauncher.data.weather.WeatherConditions
import com.sheepieslab.journallauncher.data.weather.WeatherReport
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException
import java.io.IOException
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun JournalWeather(date: LocalDate, today: LocalDate) {
    val context = LocalContext.current
    val repository = remember(context) { JournalWeatherRepository(context.applicationContext) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val preview = LocalInspectionMode.current
    var city by remember { mutableStateOf(repository.selectedCity()) }
    var weather by remember(city) { mutableStateOf<WeatherReport?>(null) }
    var unavailable by remember(city) { mutableStateOf(false) }
    var chooseCity by remember { mutableStateOf(false) }
    val useFahrenheit = LocalLocale.current.platformLocale.country == "US"

    LaunchedEffect(lifecycle, city, preview, today) {
        val selected = city ?: return@LaunchedEffect
        if (preview) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val report = weatherRequest { repository.weatherReport(selected) }
                weather = report
                unavailable = report == null
                delay(JournalWeatherRepository.RefreshMillis)
            }
        }
    }

    val forecast = date != today
    val report = if (forecast) weather?.daily?.get(date) else weather?.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClickLabel = if (city == null) "Set weather city" else "Open weather app",
                onLongClickLabel = "Weather settings",
                onClick = {
                    if (city == null) {
                        chooseCity = true
                    } else {
                        context.openWeatherApp()
                    }
                },
                onLongClick = { chooseCity = true },
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = report?.conditionIcon() ?: Icons.Rounded.Cloud,
            contentDescription = report?.condition(),
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = report?.temperature(useFahrenheit) ?: "Weather",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
            if (report == null) {
                Text(
                    text = when {
                        city == null -> "Tap to set city"
                        unavailable || weather != null -> "Unavailable"
                        else -> "Loading…"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }

    if (chooseCity) {
        WeatherCityDialog(
            repository = repository,
            selectedCity = city?.label,
            onDismiss = { chooseCity = false },
            onClear = if (city == null) null else {
                {
                    repository.clearCity()
                    city = null
                    chooseCity = false
                }
            },
            onSelect = {
                repository.selectCity(it)
                city = it
                chooseCity = false
            },
        )
    }
}

private fun Context.openWeatherApp() {
    val candidates = listOfNotNull(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_WEATHER)
        } else {
            null
        },
        packageManager.getLaunchIntentForPackage("com.google.android.apps.weather"),
        Intent(Intent.ACTION_VIEW, "https://open-meteo.com/".toUri()),
    )
    for (intent in candidates) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Some devices have no handler for the weather category.
        }
    }
}

@Composable
private fun WeatherCityDialog(
    repository: JournalWeatherRepository,
    selectedCity: String?,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)?,
    onSelect: (WeatherCity) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<WeatherCity>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }

    val triggerSearch: () -> Unit = {
        val trimmed = query.trim()
        if (trimmed.length >= 2 && !searching) {
            searching = true
            matches = emptyList()
            status = null
            scope.launch {
                val result = weatherRequest { repository.searchCities(trimmed) }
                matches = result.orEmpty()
                status = when {
                    result == null -> "Search unavailable. Try again."
                    result.isEmpty() -> "No matching cities."
                    else -> null
                }
                searching = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Weather settings") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                selectedCity?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Weather data by Open-Meteo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("City") },
                    singleLine = true,
                    enabled = !searching,
                    trailingIcon = if (query.isNotEmpty() && !searching) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear city search")
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                )
                if (searching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                status?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onClear != null && !searching) {
                    TextButton(onClick = onClear) { Text("Clear city") }
                }
                matches.forEach { match ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(match) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = match.label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = query.trim().length >= 2 && !searching,
                onClick = triggerSearch,
            ) { Text("Search") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private suspend fun <T> weatherRequest(request: suspend () -> T): T? = try {
    request()
} catch (_: IOException) {
    null
} catch (_: JSONException) {
    null
}

private fun WeatherConditions.temperature(fahrenheit: Boolean): String {
    fun degrees(celsius: Double) =
        (if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()

    val units = if (fahrenheit) "°F" else "°C"
    val low = lowCelsius ?: return "${degrees(celsius)} $units"
    return "${degrees(celsius)}° / ${degrees(low)} $units"
}

private fun WeatherConditions.conditionIcon() = when (condition()) {
    "Sunny" -> Icons.Rounded.WbSunny
    "Clear" -> Icons.Rounded.NightsStay
    "Windy" -> Icons.Rounded.Air
    "Drizzle", "Rain" -> Icons.Rounded.Umbrella
    "Snow" -> Icons.Rounded.AcUnit
    "Thunderstorms" -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}

private fun WeatherConditions.condition(): String = when (code) {
    0 -> if (windKph >= 30) "Windy" else if (isDay) "Sunny" else "Clear"
    1, 2 -> if (windKph >= 30) "Windy" else "Partly cloudy"
    3 -> if (windKph >= 30) "Windy" else "Cloudy"
    45, 48 -> "Foggy"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
    71, 73, 75, 77, 85, 86 -> "Snow"
    95, 96, 99 -> "Thunderstorms"
    else -> "Unknown"
}
