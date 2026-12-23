package com.weatherwardrobe.widget.data

import android.content.Context
import com.weatherwardrobe.widget.engine.OutfitRecommendationEngine
import com.weatherwardrobe.widget.model.CitySearchResult
import com.weatherwardrobe.widget.model.HourlyForecast
import com.weatherwardrobe.widget.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Fetches live hourly & daily weather (plus yesterday's baseline for "6° colder" comparisons)
 * from the free Open-Meteo Forecast API (no API key required).
 */
class WeatherRepository(private val context: Context) {

    private val prefs = WardrobePreferences(context)
    private val locationHelper = LocationHelper(context)

    suspend fun refreshWeather(): WeatherSnapshot = withContext(Dispatchers.IO) {
        val target: ResolvedLocation? = if (prefs.useCurrentLocation) {
            locationHelper.getCurrentLocation() ?: prefs.getManualLocation()?.let {
                ResolvedLocation(it.second, it.third, it.first)
            }
        } else {
            prefs.getManualLocation()?.let {
                ResolvedLocation(it.second, it.third, it.first)
            } ?: locationHelper.getCurrentLocation()
        }

        if (target == null) {
            return@withContext prefs.loadSnapshot()
        }

        val fetched = runCatching {
            fetchOpenMeteo(target.latitude, target.longitude, target.cityName)
        }.getOrNull()

        if (fetched != null) {
            prefs.saveSnapshot(fetched)
            fetched
        } else {
            prefs.loadSnapshot()
        }
    }

    suspend fun fetchForCoordinates(
        latitude: Double,
        longitude: Double,
        cityName: String
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val fetched = runCatching {
            fetchOpenMeteo(latitude, longitude, cityName)
        }.getOrNull()
        if (fetched != null) {
            prefs.saveSnapshot(fetched)
        }
        fetched
    }

    suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json"
        val jsonText = httpGet(url) ?: return@withContext emptyList()

        runCatching {
            val root = JSONObject(jsonText)
            val results = root.optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.getJSONObject(i)
                    add(
                        CitySearchResult(
                            name = item.optString("name", ""),
                            admin1 = item.optString("admin1", "").takeIf { it.isNotBlank() },
                            country = item.optString("country", "").takeIf { it.isNotBlank() },
                            latitude = item.getDouble("latitude"),
                            longitude = item.getDouble("longitude")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchOpenMeteo(
        latitude: Double,
        longitude: Double,
        locationName: String
    ): WeatherSnapshot {
        val latStr = String.format(Locale.US, "%.4f", latitude)
        val lonStr = String.format(Locale.US, "%.4f", longitude)
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latStr&longitude=$lonStr" +
            "&current=temperature_2m,apparent_temperature,weather_code" +
            "&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,snowfall,wind_speed_10m,uv_index,weather_code" +
            "&temperature_unit=fahrenheit&wind_speed_unit=mph&past_days=1&forecast_days=2&timezone=auto"

        val body = httpGet(url) ?: error("Empty response from Open-Meteo")
        val root = JSONObject(body)

        val currentObj = root.getJSONObject("current")
        val currentFeelsLikeF = currentObj.optDouble(
            "apparent_temperature",
            currentObj.optDouble("temperature_2m", 60.0)
        )
        val currentTimeIso = currentObj.optString("time", "")
        val todayDatePrefix = currentTimeIso.take(10) // YYYY-MM-DD

        val hourlyObj = root.getJSONObject("hourly")
        val times = hourlyObj.getJSONArray("time")
        val temps = hourlyObj.getJSONArray("temperature_2m")
        val feels = hourlyObj.getJSONArray("apparent_temperature")
        val precipProb = hourlyObj.optJSONArray("precipitation_probability")
        val precipMm = hourlyObj.optJSONArray("precipitation")
        val snowfall = hourlyObj.optJSONArray("snowfall")
        val windMph = hourlyObj.optJSONArray("wind_speed_10m")
        val uvIndex = hourlyObj.optJSONArray("uv_index")
        val weatherCodes = hourlyObj.optJSONArray("weather_code")

        val todayHourly = mutableListOf<HourlyForecast>()
        val yesterdayDaytimeFeels = mutableListOf<Double>()

        for (i in 0 until times.length()) {
            val iso = times.getString(i) // e.g., 2026-12-23T14:00
            if (iso.length < 13) continue
            val datePart = iso.substring(0, 10)
            val hour = iso.substring(11, 13).toIntOrNull() ?: continue
            val feelsVal = feels.optDouble(i, temps.optDouble(i, currentFeelsLikeF))

            if (todayDatePrefix.isNotEmpty() && datePart == todayDatePrefix) {
                todayHourly.add(
                    HourlyForecast(
                        hour = hour,
                        feelsLikeF = feelsVal,
                        tempF = temps.optDouble(i, feelsVal),
                        precipProb = precipProb?.optInt(i, 0) ?: 0,
                        precipMm = precipMm?.optDouble(i, 0.0) ?: 0.0,
                        snowCm = snowfall?.optDouble(i, 0.0) ?: 0.0,
                        windMph = windMph?.optDouble(i, 0.0) ?: 0.0,
                        uvIndex = uvIndex?.optDouble(i, 0.0) ?: 0.0,
                        weatherCode = weatherCodes?.optInt(i, 0) ?: 0
                    )
                )
            } else if (todayDatePrefix.isNotEmpty() && datePart < todayDatePrefix &&
                hour in OutfitRecommendationEngine.DAY_START_HOUR..OutfitRecommendationEngine.DAY_END_HOUR
            ) {
                yesterdayDaytimeFeels.add(feelsVal)
            }
        }

        val activeDay = todayHourly.filter {
            it.hour in OutfitRecommendationEngine.DAY_START_HOUR..OutfitRecommendationEngine.DAY_END_HOUR
        }.ifEmpty { todayHourly }

        val minFeels = activeDay.minOfOrNull { it.feelsLikeF } ?: currentFeelsLikeF
        val maxFeels = activeDay.maxOfOrNull { it.feelsLikeF } ?: currentFeelsLikeF
        val yesterdayAvg = yesterdayDaytimeFeels.takeIf { it.isNotEmpty() }?.average()

        return WeatherSnapshot(
            locationName = locationName,
            currentFeelsLikeF = currentFeelsLikeF,
            dayMinFeelsLikeF = minFeels,
            dayMaxFeelsLikeF = maxFeels,
            yesterdayAvgFeelsLikeF = yesterdayAvg,
            hourly = todayHourly,
            fetchedAtMillis = System.currentTimeMillis(),
            isFallback = false
        )
    }

    private fun httpGet(urlString: String): String? {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "WeatherWardrobeWidget-Android/1.0")
        }
        return try {
            if (connection.responseCode in 200..299) {
                BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                    reader.readText()
                }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    }
}
