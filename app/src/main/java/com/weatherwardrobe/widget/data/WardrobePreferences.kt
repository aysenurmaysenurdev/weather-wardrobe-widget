package com.weatherwardrobe.widget.data

import android.content.Context
import com.weatherwardrobe.widget.engine.OutfitRecommendationEngine
import com.weatherwardrobe.widget.model.HourlyForecast
import com.weatherwardrobe.widget.model.WeatherSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class WardrobePreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var comfortOffsetF: Int
        get() = prefs.getInt(KEY_COMFORT_OFFSET_F, 0)
            .coerceIn(
                OutfitRecommendationEngine.MIN_COMFORT_OFFSET_F,
                OutfitRecommendationEngine.MAX_COMFORT_OFFSET_F
            )
        set(value) {
            val clamped = value.coerceIn(
                OutfitRecommendationEngine.MIN_COMFORT_OFFSET_F,
                OutfitRecommendationEngine.MAX_COMFORT_OFFSET_F
            )
            prefs.edit().putInt(KEY_COMFORT_OFFSET_F, clamped).apply()
        }

    var useCelsius: Boolean
        get() {
            if (!prefs.contains(KEY_USE_CELSIUS)) {
                val country = Locale.getDefault().country.uppercase(Locale.US)
                return country !in setOf("US", "LR", "MM")
            }
            return prefs.getBoolean(KEY_USE_CELSIUS, false)
        }
        set(value) {
            prefs.edit().putBoolean(KEY_USE_CELSIUS, value).apply()
        }

    var useCurrentLocation: Boolean
        get() = prefs.getBoolean(KEY_USE_CURRENT_LOCATION, true)
        set(value) {
            prefs.edit().putBoolean(KEY_USE_CURRENT_LOCATION, value).apply()
        }

    fun setManualLocation(cityName: String, latitude: Double, longitude: Double) {
        prefs.edit()
            .putString(KEY_MANUAL_CITY, cityName)
            .putString(KEY_MANUAL_LAT, latitude.toString())
            .putString(KEY_MANUAL_LON, longitude.toString())
            .putBoolean(KEY_USE_CURRENT_LOCATION, false)
            .apply()
    }

    fun getManualLocation(): Triple<String, Double, Double>? {
        val city = prefs.getString(KEY_MANUAL_CITY, null) ?: return null
        val lat = prefs.getString(KEY_MANUAL_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_MANUAL_LON, null)?.toDoubleOrNull() ?: return null
        return Triple(city, lat, lon)
    }

    fun adjustComfort(deltaF: Int): Int {
        val next = (comfortOffsetF + deltaF).coerceIn(
            OutfitRecommendationEngine.MIN_COMFORT_OFFSET_F,
            OutfitRecommendationEngine.MAX_COMFORT_OFFSET_F
        )
        comfortOffsetF = next
        return next
    }

    fun saveSnapshot(snapshot: WeatherSnapshot) {
        val root = JSONObject().apply {
            put("locationName", snapshot.locationName)
            put("currentFeelsLikeF", snapshot.currentFeelsLikeF)
            put("dayMinFeelsLikeF", snapshot.dayMinFeelsLikeF)
            put("dayMaxFeelsLikeF", snapshot.dayMaxFeelsLikeF)
            if (snapshot.yesterdayAvgFeelsLikeF != null) {
                put("yesterdayAvgFeelsLikeF", snapshot.yesterdayAvgFeelsLikeF)
            }
            put("fetchedAtMillis", snapshot.fetchedAtMillis)
            put("isFallback", snapshot.isFallback)
            val arr = JSONArray()
            for (h in snapshot.hourly) {
                arr.put(JSONObject().apply {
                    put("hour", h.hour)
                    put("feelsLikeF", h.feelsLikeF)
                    put("tempF", h.tempF)
                    put("precipProb", h.precipProb)
                    put("precipMm", h.precipMm)
                    put("snowCm", h.snowCm)
                    put("windMph", h.windMph)
                    put("uvIndex", h.uvIndex)
                    put("weatherCode", h.weatherCode)
                })
            }
            put("hourly", arr)
        }
        prefs.edit().putString(KEY_CACHED_SNAPSHOT, root.toString()).apply()
    }

    fun loadSnapshot(): WeatherSnapshot {
        val raw = prefs.getString(KEY_CACHED_SNAPSHOT, null)
            ?: return OutfitRecommendationEngine.createDefaultSanFranciscoSnapshot()
        return runCatching {
            val root = JSONObject(raw)
            val hourlyArr = root.optJSONArray("hourly") ?: JSONArray()
            val hourly = mutableListOf<HourlyForecast>()
            for (i in 0 until hourlyArr.length()) {
                val obj = hourlyArr.getJSONObject(i)
                hourly.add(
                    HourlyForecast(
                        hour = obj.getInt("hour"),
                        feelsLikeF = obj.getDouble("feelsLikeF"),
                        tempF = obj.getDouble("tempF"),
                        precipProb = obj.getInt("precipProb"),
                        precipMm = obj.getDouble("precipMm"),
                        snowCm = obj.getDouble("snowCm"),
                        windMph = obj.getDouble("windMph"),
                        uvIndex = obj.getDouble("uvIndex"),
                        weatherCode = obj.getInt("weatherCode")
                    )
                )
            }
            WeatherSnapshot(
                locationName = root.optString("locationName", "San Francisco"),
                currentFeelsLikeF = root.getDouble("currentFeelsLikeF"),
                dayMinFeelsLikeF = root.getDouble("dayMinFeelsLikeF"),
                dayMaxFeelsLikeF = root.getDouble("dayMaxFeelsLikeF"),
                yesterdayAvgFeelsLikeF = if (root.has("yesterdayAvgFeelsLikeF")) {
                    root.getDouble("yesterdayAvgFeelsLikeF")
                } else null,
                hourly = hourly,
                fetchedAtMillis = root.optLong("fetchedAtMillis", System.currentTimeMillis()),
                isFallback = root.optBoolean("isFallback", false)
            )
        }.getOrElse {
            OutfitRecommendationEngine.createDefaultSanFranciscoSnapshot()
        }
    }

    companion object {
        private const val PREFS_NAME = "weather_wardrobe_prefs"
        private const val KEY_COMFORT_OFFSET_F = "comfort_offset_f"
        private const val KEY_USE_CELSIUS = "use_celsius"
        private const val KEY_USE_CURRENT_LOCATION = "use_current_location"
        private const val KEY_MANUAL_CITY = "manual_city"
        private const val KEY_MANUAL_LAT = "manual_lat"
        private const val KEY_MANUAL_LON = "manual_lon"
        private const val KEY_CACHED_SNAPSHOT = "cached_snapshot_json"
    }
}
