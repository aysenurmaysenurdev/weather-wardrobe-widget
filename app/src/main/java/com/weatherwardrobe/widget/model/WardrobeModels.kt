package com.weatherwardrobe.widget.model

data class HourlyForecast(
    val hour: Int,               // 0..23 local hour
    val feelsLikeF: Double,
    val tempF: Double,
    val precipProb: Int,         // 0..100
    val precipMm: Double,
    val snowCm: Double,
    val windMph: Double,
    val uvIndex: Double,
    val weatherCode: Int
)

data class WeatherSnapshot(
    val locationName: String,
    val currentFeelsLikeF: Double,
    val dayMinFeelsLikeF: Double,
    val dayMaxFeelsLikeF: Double,
    val yesterdayAvgFeelsLikeF: Double?,
    val hourly: List<HourlyForecast>,
    val fetchedAtMillis: Long,
    val isFallback: Boolean = false
)

data class ClothingRecommendation(
    val item: ClothingItemType,
    val startHour: Int,          // Inclusive, clamped to 7..21
    val endHour: Int,            // Inclusive, clamped to 7..21
    val allDay: Boolean
) {
    fun formattedWindow(): String {
        if (allDay || (startHour <= 7 && endHour >= 21)) return "All day"
        return "${formatHourCompact(startHour)}\u2013${formatHourCompact(endHour)}"
    }

    companion object {
        fun formatHourCompact(hour24: Int): String {
            val h = hour24.coerceIn(0, 23)
            return when {
                h == 0 -> "12AM"
                h < 12 -> "${h}AM"
                h == 12 -> "12PM"
                else -> "${h - 12}PM"
            }
        }
    }
}

data class OutfitPlan(
    val headline: String,
    val deltaSummary: String,
    val currentSummary: String,
    val currentTempShort: String,
    val tempRangeLabel: String,
    val recommendations: List<ClothingRecommendation>,
    val comfortOffsetF: Int,
    val useCelsius: Boolean
)

data class CitySearchResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double
) {
    fun displayLabel(): String {
        val parts = listOfNotNull(
            name.takeIf { it.isNotBlank() },
            admin1?.takeIf { it.isNotBlank() && it != name },
            country?.takeIf { it.isNotBlank() }
        )
        return parts.joinToString(", ")
    }
}
