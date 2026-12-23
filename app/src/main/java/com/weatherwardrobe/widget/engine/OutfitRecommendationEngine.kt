package com.weatherwardrobe.widget.engine

import com.weatherwardrobe.widget.model.ClothingItemType
import com.weatherwardrobe.widget.model.ClothingRecommendation
import com.weatherwardrobe.widget.model.HourlyForecast
import com.weatherwardrobe.widget.model.OutfitPlan
import com.weatherwardrobe.widget.model.WeatherSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Deterministic weather-to-wardrobe recommendation engine.
 *
 * Comfort tuning:
 * - Tapping "Too cold" decreases [comfortOffsetF] (e.g. -3°F), making the engine treat weather
 *   as colder and add heavier/warmer layers.
 * - Tapping "Too warm" increases [comfortOffsetF] (e.g. +3°F), making the engine treat weather
 *   as warmer and choose lighter clothing.
 */
object OutfitRecommendationEngine {

    const val DAY_START_HOUR = 7
    const val DAY_END_HOUR = 21
    const val MAX_ITEMS = 5
    const val MIN_COMFORT_OFFSET_F = -15
    const val MAX_COMFORT_OFFSET_F = 15
    const val COMFORT_STEP_F = 3

    fun buildPlan(
        snapshot: WeatherSnapshot,
        comfortOffsetF: Int = 0,
        useCelsius: Boolean = false
    ): OutfitPlan {
        val clampedOffset = comfortOffsetF.coerceIn(MIN_COMFORT_OFFSET_F, MAX_COMFORT_OFFSET_F)
        val dayHours = snapshot.hourly
            .filter { it.hour in DAY_START_HOUR..DAY_END_HOUR }
            .sortedBy { it.hour }
            .ifEmpty { createDefaultSanFranciscoSnapshot().hourly }

        // Map each candidate clothing item to the list of hours it is needed
        val itemHours = linkedMapOf<ClothingItemType, MutableList<Int>>()
        fun add(item: ClothingItemType, hour: Int) {
            itemHours.getOrPut(item) { mutableListOf() }.add(hour)
        }

        val dayAvgEff = dayHours.map { it.feelsLikeF + clampedOffset }.average()
        val dayMinEff = dayHours.minOf { it.feelsLikeF + clampedOffset }
        val dayMaxEff = dayHours.maxOf { it.feelsLikeF + clampedOffset }
        val anySnow = dayHours.any { isSnowHour(it) }
        val heavyRainHours = dayHours.filter { isHeavyRainHour(it) }
        val anyRainHours = dayHours.filter { isRainHour(it) }
        val rainPersistent = anyRainHours.size >= 5 || heavyRainHours.size >= 3

        for (slot in dayHours) {
            val eff = slot.feelsLikeF + clampedOffset
            val rain = isRainHour(slot)
            val heavyRain = isHeavyRainHour(slot)
            val snow = isSnowHour(slot)
            val windy = slot.windMph >= 16.0
            val sunnyUv = slot.uvIndex >= 6.0 && !rain && !snow

            // 1. Outerwear
            when {
                snow || eff < 38.0 -> add(ClothingItemType.PUFFER_COAT, slot.hour)
                rain || (rainPersistent && eff < 68.0) -> add(ClothingItemType.RAIN_JACKET, slot.hour)
                eff < 57.0 || (eff < 62.0 && windy) -> add(ClothingItemType.LIGHT_JACKET, slot.hour)
            }

            // 2. Top / Mid-layer
            when {
                eff < 42.0 -> add(ClothingItemType.HEAVY_SWEATER, slot.hour)
                eff < 60.0 -> add(ClothingItemType.SWEATER, slot.hour)
                eff < 67.0 -> {
                    if (windy) add(ClothingItemType.HOODIE, slot.hour)
                    else add(ClothingItemType.LONG_SLEEVE, slot.hour)
                }
                eff < 83.0 -> add(ClothingItemType.TSHIRT, slot.hour)
                else -> add(ClothingItemType.TANK_TOP, slot.hour)
            }

            // 3. Bottoms
            when {
                eff < 30.0 -> add(ClothingItemType.THERMAL_PANTS, slot.hour)
                eff < 74.0 || rain || snow -> add(ClothingItemType.JEANS, slot.hour)
                else -> add(ClothingItemType.SHORTS, slot.hour)
            }

            // 4. Footwear
            when {
                snow || (eff < 32.0 && rain) -> add(ClothingItemType.SNOW_BOOTS, slot.hour)
                heavyRain -> add(ClothingItemType.RAIN_BOOTS, slot.hour)
                eff >= 80.0 && !rain -> add(ClothingItemType.SANDALS, slot.hour)
                else -> add(ClothingItemType.SNEAKERS, slot.hour)
            }

            // 5. Accessories
            if (heavyRain) {
                add(ClothingItemType.UMBRELLA, slot.hour)
            }
            if (eff < 36.0) {
                add(ClothingItemType.BEANIE, slot.hour)
            }
            if (eff < 34.0) {
                add(ClothingItemType.SCARF, slot.hour)
            }
            if (eff < 28.0) {
                add(ClothingItemType.GLOVES, slot.hour)
            }
            if (sunnyUv && eff >= 68.0) {
                add(ClothingItemType.SUN_HAT, slot.hour)
            }
        }

        // Consolidate mutually exclusive primary layers cleanly so the rail never shows
        // both "Jeans" and "Shorts" or both "Sweater" and "Heavy sweater" awkwardly.
        val consolidated = consolidateByCategory(itemHours, dayHours)
        val recommendations = consolidated
            .sortedWith(compareBy<ClothingRecommendation> { it.item.category.railOrder }
                .thenBy { it.item.tieBreaker })
            .take(MAX_ITEMS)

        val headline = buildHeadline(
            recommendations = recommendations,
            dayMinEff = dayMinEff,
            dayMaxEff = dayMaxEff,
            dayAvgEff = dayAvgEff,
            anySnow = anySnow,
            hasRain = anyRainHours.isNotEmpty() || heavyRainHours.isNotEmpty(),
            maxWind = dayHours.maxOf { it.windMph }
        )

        val deltaSummary = buildDeltaSummary(snapshot, clampedOffset, useCelsius)
        val currentTempText = formatTemp(snapshot.currentFeelsLikeF, useCelsius)
        val currentSummary = "Feels $currentTempText now in ${snapshot.locationName}"
        val tempRangeLabel = formatRange(snapshot.dayMinFeelsLikeF, snapshot.dayMaxFeelsLikeF, useCelsius)

        return OutfitPlan(
            headline = headline,
            deltaSummary = deltaSummary,
            currentSummary = currentSummary,
            currentTempShort = currentTempText,
            tempRangeLabel = tempRangeLabel,
            recommendations = recommendations,
            comfortOffsetF = clampedOffset,
            useCelsius = useCelsius
        )
    }

    private fun consolidateByCategory(
        itemHours: Map<ClothingItemType, List<Int>>,
        dayHours: List<HourlyForecast>
    ): List<ClothingRecommendation> {
        val totalSpan = dayHours.size.coerceAtLeast(1)
        val results = mutableListOf<ClothingRecommendation>()

        // Pick dominant outerwear (at most 1)
        pickBestInCategory(
            itemHours = itemHours,
            candidates = listOf(
                ClothingItemType.PUFFER_COAT,
                ClothingItemType.RAIN_JACKET,
                ClothingItemType.TRENCH_COAT,
                ClothingItemType.LIGHT_JACKET
            ),
            priorityBoost = mapOf(
                ClothingItemType.PUFFER_COAT to 3,
                ClothingItemType.RAIN_JACKET to 2
            ),
            totalSpan = totalSpan,
            expandRainOuterwearIfMostlyDay = true
        )?.let { results.add(it) }

        // Pick dominant base top (at most 1; spans all day as base layer)
        pickBestInCategory(
            itemHours = itemHours,
            candidates = listOf(
                ClothingItemType.HEAVY_SWEATER,
                ClothingItemType.SWEATER,
                ClothingItemType.HOODIE,
                ClothingItemType.LONG_SLEEVE,
                ClothingItemType.TSHIRT,
                ClothingItemType.TANK_TOP
            ),
            priorityBoost = emptyMap(),
            totalSpan = totalSpan,
            forceAllDay = true
        )?.let { results.add(it) }

        // Pick dominant bottom (at most 1; spans all day)
        pickBestInCategory(
            itemHours = itemHours,
            candidates = listOf(
                ClothingItemType.THERMAL_PANTS,
                ClothingItemType.JEANS,
                ClothingItemType.SHORTS
            ),
            priorityBoost = mapOf(ClothingItemType.JEANS to 1),
            totalSpan = totalSpan,
            forceAllDay = true
        )?.let { results.add(it) }

        // Pick footwear: prefer specialized boots (snow/rain) when needed, otherwise sneakers/sandals
        val snowBootHours = itemHours[ClothingItemType.SNOW_BOOTS].orEmpty()
        val rainBootHours = itemHours[ClothingItemType.RAIN_BOOTS].orEmpty()
        val footwearRec = when {
            snowBootHours.isNotEmpty() -> toRecommendation(ClothingItemType.SNOW_BOOTS, snowBootHours, totalSpan)
            rainBootHours.isNotEmpty() -> toRecommendation(ClothingItemType.RAIN_BOOTS, rainBootHours, totalSpan)
            else -> pickBestInCategory(
                itemHours = itemHours,
                candidates = listOf(ClothingItemType.SNEAKERS, ClothingItemType.SANDALS),
                priorityBoost = emptyMap(),
                totalSpan = totalSpan,
                forceAllDay = true
            )
        }
        footwearRec?.let { results.add(it) }

        // Pick accessories (umbrella has highest priority on wet days, else winter/sun accessories)
        val accessoryPriority = listOf(
            ClothingItemType.UMBRELLA,
            ClothingItemType.BEANIE,
            ClothingItemType.SCARF,
            ClothingItemType.SUN_HAT,
            ClothingItemType.GLOVES
        )
        for (acc in accessoryPriority) {
            if (results.size >= MAX_ITEMS) break
            val hours = itemHours[acc].orEmpty()
            if (hours.isNotEmpty()) {
                results.add(toRecommendation(acc, hours, totalSpan))
            }
        }

        return results
    }

    private fun pickBestInCategory(
        itemHours: Map<ClothingItemType, List<Int>>,
        candidates: List<ClothingItemType>,
        priorityBoost: Map<ClothingItemType, Int>,
        totalSpan: Int,
        forceAllDay: Boolean = false,
        expandRainOuterwearIfMostlyDay: Boolean = false
    ): ClothingRecommendation? {
        val best = candidates
            .mapNotNull { item ->
                val hours = itemHours[item]
                if (hours.isNullOrEmpty()) null
                else item to hours
            }
            .maxByOrNull { (item, hours) -> hours.size + (priorityBoost[item] ?: 0) }
            ?: return null

        val (item, hours) = best
        val isAllDay = forceAllDay ||
            hours.size >= (totalSpan - 2).coerceAtLeast(1) ||
            (expandRainOuterwearIfMostlyDay && item == ClothingItemType.RAIN_JACKET && hours.size >= 8)

        return if (isAllDay) {
            ClothingRecommendation(
                item = item,
                startHour = DAY_START_HOUR,
                endHour = DAY_END_HOUR,
                allDay = true
            )
        } else {
            toRecommendation(item, hours, totalSpan)
        }
    }

    private fun toRecommendation(
        item: ClothingItemType,
        hours: List<Int>,
        totalSpan: Int
    ): ClothingRecommendation {
        val sorted = hours.distinct().sorted()
        val start = sorted.first().coerceIn(DAY_START_HOUR, DAY_END_HOUR)
        val end = sorted.last().coerceIn(start, DAY_END_HOUR)
        val allDay = (start <= DAY_START_HOUR && end >= DAY_END_HOUR) ||
            (sorted.size >= (totalSpan - 1).coerceAtLeast(1))
        return ClothingRecommendation(
            item = item,
            startHour = if (allDay) DAY_START_HOUR else start,
            endHour = if (allDay) DAY_END_HOUR else end,
            allDay = allDay
        )
    }

    private fun buildHeadline(
        recommendations: List<ClothingRecommendation>,
        dayMinEff: Double,
        dayMaxEff: Double,
        dayAvgEff: Double,
        anySnow: Boolean,
        hasRain: Boolean,
        maxWind: Double
    ): String {
        val types = recommendations.map { it.item }.toSet()
        return when {
            anySnow -> "Snow layers"
            ClothingItemType.RAIN_JACKET in types &&
                (ClothingItemType.UMBRELLA in types || ClothingItemType.RAIN_BOOTS in types) -> "Rain gear"
            hasRain && ClothingItemType.RAIN_JACKET in types -> "Rain ready"
            dayMinEff < 32.0 -> "Bundle up"
            dayAvgEff < 48.0 -> "Cozy layers"
            dayMaxEff - dayMinEff >= 16.0 -> "Light layers"
            maxWind >= 20.0 && dayAvgEff < 68.0 -> "Windy layers"
            dayAvgEff < 64.0 -> "Cool & comfy"
            dayAvgEff < 76.0 -> "Easy layers"
            ClothingItemType.SUN_HAT in types -> "Sun ready"
            else -> "Light & breezy"
        }
    }

    private fun buildDeltaSummary(
        snapshot: WeatherSnapshot,
        comfortOffsetF: Int,
        useCelsius: Boolean
    ): String {
        val todayAvg = if (snapshot.hourly.isNotEmpty()) {
            snapshot.hourly.filter { it.hour in DAY_START_HOUR..DAY_END_HOUR }
                .map { it.feelsLikeF }
                .ifEmpty { listOf(snapshot.currentFeelsLikeF) }
                .average()
        } else {
            snapshot.currentFeelsLikeF
        }

        val yesterday = snapshot.yesterdayAvgFeelsLikeF
        val baseDelta = if (yesterday != null) {
            val diffF = todayAvg - yesterday
            val diffDisplay = if (useCelsius) (diffF * 5.0 / 9.0).roundToInt() else diffF.roundToInt()
            when {
                diffDisplay <= -2 -> "Today, ${abs(diffDisplay)}\u00B0 colder"
                diffDisplay >= 2 -> "Today, ${abs(diffDisplay)}\u00B0 warmer"
                else -> "Today, similar to yesterday"
            }
        } else {
            "Today\u2019s outfit"
        }

        return if (comfortOffsetF == 0) {
            baseDelta
        } else {
            val tunedSteps = abs(comfortOffsetF) / COMFORT_STEP_F
            val dir = if (comfortOffsetF < 0) "warmer" else "cooler"
            "$baseDelta \u00B7 Tuned $dir${if (tunedSteps > 1) " x$tunedSteps" else ""}"
        }
    }

    private fun isSnowHour(slot: HourlyForecast): Boolean {
        return slot.snowCm >= 0.05 || slot.weatherCode in setOf(71, 73, 75, 77, 85, 86)
    }

    private fun isRainHour(slot: HourlyForecast): Boolean {
        return slot.precipProb >= 35 ||
            slot.precipMm >= 0.25 ||
            slot.weatherCode in setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
    }

    private fun isHeavyRainHour(slot: HourlyForecast): Boolean {
        return slot.precipProb >= 55 ||
            slot.precipMm >= 0.9 ||
            slot.weatherCode in setOf(61, 63, 65, 80, 81, 82, 95, 96, 99)
    }

    fun formatTemp(tempF: Double, useCelsius: Boolean): String {
        val value = if (useCelsius) ((tempF - 32.0) * 5.0 / 9.0).roundToInt() else tempF.roundToInt()
        val unit = if (useCelsius) "\u00B0C" else "\u00B0F"
        return "$value$unit"
    }

    fun formatRange(minF: Double, maxF: Double, useCelsius: Boolean): String {
        val low = if (useCelsius) ((minF - 32.0) * 5.0 / 9.0).roundToInt() else minF.roundToInt()
        val high = if (useCelsius) ((maxF - 32.0) * 5.0 / 9.0).roundToInt() else maxF.roundToInt()
        val unit = if (useCelsius) "\u00B0C" else "\u00B0F"
        return "$low\u2013$high$unit"
    }

    /**
     * Built-in San Francisco rainy-day forecast matching the reference storybook aesthetic
     * before the first live location/network update finishes.
     */
    fun createDefaultSanFranciscoSnapshot(): WeatherSnapshot {
        val hourly = (7..21).map { hour ->
            val feels = when {
                hour < 10 -> 43.0 + (hour - 7) * 1.2
                hour < 15 -> 47.0 + (hour - 10) * 1.2
                else -> 53.0 - (hour - 15) * 1.3
            }
            val afternoonRain = hour >= 13
            HourlyForecast(
                hour = hour,
                feelsLikeF = feels,
                tempF = feels + 2.0,
                precipProb = if (afternoonRain) 75 else 40,
                precipMm = if (afternoonRain) 2.2 else 0.35,
                snowCm = 0.0,
                windMph = 11.0,
                uvIndex = 2.0,
                weatherCode = if (afternoonRain) 63 else 51
            )
        }
        return WeatherSnapshot(
            locationName = "San Francisco",
            currentFeelsLikeF = 44.0,
            dayMinFeelsLikeF = 43.0,
            dayMaxFeelsLikeF = 53.0,
            yesterdayAvgFeelsLikeF = 54.0, // ~6° colder today
            hourly = hourly,
            fetchedAtMillis = System.currentTimeMillis(),
            isFallback = true
        )
    }

    /**
     * Extra preview scenarios for the companion app so the user can test all storybook clothes.
     */
    fun createPreviewScenario(scenario: PreviewScenario): WeatherSnapshot {
        return when (scenario) {
            PreviewScenario.RAIN_GEAR -> createDefaultSanFranciscoSnapshot()
            PreviewScenario.SNOW_DAY -> WeatherSnapshot(
                locationName = "Denver",
                currentFeelsLikeF = 24.0,
                dayMinFeelsLikeF = 19.0,
                dayMaxFeelsLikeF = 31.0,
                yesterdayAvgFeelsLikeF = 33.0,
                hourly = (7..21).map { h ->
                    val temp = 20.0 + (if (h <= 14) (h - 7) * 1.5 else (21 - h) * 1.5)
                    HourlyForecast(
                        hour = h,
                        feelsLikeF = temp,
                        tempF = temp + 4.0,
                        precipProb = if (h in 9..17) 70 else 20,
                        precipMm = if (h in 9..17) 1.4 else 0.0,
                        snowCm = if (h in 9..17) 1.2 else 0.0,
                        windMph = 14.0,
                        uvIndex = 1.5,
                        weatherCode = if (h in 9..17) 73 else 3
                    )
                },
                fetchedAtMillis = System.currentTimeMillis(),
                isFallback = true
            )
            PreviewScenario.COOL_LAYERS -> WeatherSnapshot(
                locationName = "Seattle",
                currentFeelsLikeF = 52.0,
                dayMinFeelsLikeF = 47.0,
                dayMaxFeelsLikeF = 63.0,
                yesterdayAvgFeelsLikeF = 50.0,
                hourly = (7..21).map { h ->
                    val temp = when {
                        h <= 11 -> 47.0 + (h - 7) * 2.5
                        h <= 16 -> 60.0 + (16 - abs(14 - h)) * 0.6
                        else -> 58.0 - (h - 16) * 2.0
                    }
                    HourlyForecast(
                        hour = h,
                        feelsLikeF = temp,
                        tempF = temp + 1.0,
                        precipProb = 10,
                        precipMm = 0.0,
                        snowCm = 0.0,
                        windMph = 9.0,
                        uvIndex = 4.0,
                        weatherCode = 2
                    )
                },
                fetchedAtMillis = System.currentTimeMillis(),
                isFallback = true
            )
            PreviewScenario.SUNNY_WARM -> WeatherSnapshot(
                locationName = "Austin",
                currentFeelsLikeF = 82.0,
                dayMinFeelsLikeF = 74.0,
                dayMaxFeelsLikeF = 89.0,
                yesterdayAvgFeelsLikeF = 81.0,
                hourly = (7..21).map { h ->
                    val temp = 74.0 + (if (h <= 15) (h - 7) * 1.9 else (21 - h) * 2.2)
                    HourlyForecast(
                        hour = h,
                        feelsLikeF = temp,
                        tempF = temp - 1.0,
                        precipProb = 5,
                        precipMm = 0.0,
                        snowCm = 0.0,
                        windMph = 7.0,
                        uvIndex = if (h in 11..16) 8.5 else 3.0,
                        weatherCode = 0
                    )
                },
                fetchedAtMillis = System.currentTimeMillis(),
                isFallback = true
            )
        }
    }

    enum class PreviewScenario(val label: String) {
        RAIN_GEAR("Rainy"),
        SNOW_DAY("Snowy"),
        COOL_LAYERS("Cool"),
        SUNNY_WARM("Sunny")
    }
}
