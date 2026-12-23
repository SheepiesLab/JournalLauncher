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

package com.sheepieslab.journallauncher.data.weather

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDate

internal data class WeatherCity(val label: String, val latitude: Double, val longitude: Double)

internal data class WeatherConditions(
    val celsius: Double,
    val code: Int,
    val windKph: Double,
    val isDay: Boolean,
    val lowCelsius: Double? = null,
)

internal data class WeatherReport(
    val current: WeatherConditions,
    val daily: Map<LocalDate, WeatherConditions>,
)

internal class JournalWeatherRepository(context: Context) {
    private val preferences = context.getSharedPreferences("journal_weather", Context.MODE_PRIVATE)
    private var cached: Pair<WeatherCity, WeatherReport>? = null
    private var fetchedAt = 0L
    private var fetchedDate: LocalDate? = null

    fun selectedCity(): WeatherCity? {
        val label = preferences.getString("label", null) ?: return null
        val latitude = preferences.getString("latitude", null)?.toDoubleOrNull() ?: return null
        val longitude = preferences.getString("longitude", null)?.toDoubleOrNull() ?: return null
        return WeatherCity(label, latitude, longitude)
    }

    fun selectCity(city: WeatherCity) {
        cached = null
        fetchedDate = null
        preferences.edit {
            putString("label", city.label)
            putString("latitude", city.latitude.toString())
            putString("longitude", city.longitude.toString())
        }
    }

    fun clearCity() {
        cached = null
        fetchedDate = null
        preferences.edit {
            remove("label")
            remove("latitude")
            remove("longitude")
        }
    }

    // Searches only when the user submits a public city name in the weather dialog.
    suspend fun searchCities(query: String): List<WeatherCity> = withContext(Dispatchers.IO) {
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=6&name=" + Uri.encode(query)
        val results = request(url).optJSONArray("results") ?: return@withContext emptyList()
        List(results.length()) { index ->
            val result = results.getJSONObject(index)
            val label = listOf("name", "admin1", "country")
                .map(result::optString)
                .filter(String::isNotBlank)
                .distinct()
                .joinToString(", ")
            WeatherCity(label, result.getDouble("latitude"), result.getDouble("longitude"))
        }
    }

    suspend fun weatherReport(city: WeatherCity): WeatherReport = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        cached?.takeIf {
            it.first == city &&
                fetchedDate == today &&
                SystemClock.elapsedRealtime() - fetchedAt < RefreshMillis
        }?.let { return@withContext it.second }
        // These are public city coordinates returned by search, never device coordinates.
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.latitude}" +
            "&longitude=${city.longitude}&current=temperature_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code,wind_speed_10m_max" +
            "&timezone=auto&forecast_days=9"
        val response = request(url)
        val current = response.getJSONObject("current")
        val daily = response.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val highs = daily.getJSONArray("temperature_2m_max")
        val lows = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")
        val winds = daily.getJSONArray("wind_speed_10m_max")

        WeatherReport(
            current = WeatherConditions(
                celsius = current.getDouble("temperature_2m"),
                code = current.getInt("weather_code"),
                windKph = current.getDouble("wind_speed_10m"),
                isDay = current.getInt("is_day") == 1,
            ),
            daily = buildMap {
                for (index in 0 until dates.length()) {
                    if (highs.isNull(index) || codes.isNull(index) || winds.isNull(index)) continue
                    put(
                        LocalDate.parse(dates.getString(index)),
                        WeatherConditions(
                            celsius = highs.getDouble(index),
                            lowCelsius = lows.optDouble(index).takeIf(Double::isFinite),
                            code = codes.getInt(index),
                            windKph = winds.getDouble(index),
                            isDay = true,
                        ),
                    )
                }
            },
        ).also {
            cached = city to it
            fetchedAt = SystemClock.elapsedRealtime()
            fetchedDate = today
        }
    }

    private fun request(url: String): JSONObject {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        return try {
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val RefreshMillis = 20 * 60 * 1000L
    }
}
