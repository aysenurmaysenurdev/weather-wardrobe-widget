package com.weatherwardrobe.widget.engine

import com.weatherwardrobe.widget.model.ClothingItemType
import com.weatherwardrobe.widget.model.HourlyForecast
import com.weatherwardrobe.widget.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfitRecommendationEngineTest {

    @Test
    fun sanFranciscoRainDay_matchesReferenceGearAndSchedule() {
        val snapshot = OutfitRecommendationEngine.createDefaultSanFranciscoSnapshot()
        val plan = OutfitRecommendationEngine.buildPlan(snapshot, comfortOffsetF = 0, useCelsius = false)

        assertEquals("Rain gear", plan.headline)
        assertTrue(plan.deltaSummary.contains("colder"))
        assertEquals("43\u201353\u00B0F", plan.tempRangeLabel)

        val items = plan.recommendations.map { it.item }
        assertEquals(
            listOf(
                ClothingItemType.RAIN_JACKET,
                ClothingItemType.SWEATER,
                ClothingItemType.JEANS,
                ClothingItemType.RAIN_BOOTS,
                ClothingItemType.UMBRELLA
            ),
            items
        )

        val boots = plan.recommendations.first { it.item == ClothingItemType.RAIN_BOOTS }
        assertEquals("1PM\u20139PM", boots.formattedWindow())

        val jacket = plan.recommendations.first { it.item == ClothingItemType.RAIN_JACKET }
        assertEquals("All day", jacket.formattedWindow())
    }

    @Test
    fun tooColdAndTooWarmTuning_shiftsRecommendedLayers() {
        val coolDay = WeatherSnapshot(
            locationName = "Portland",
            currentFeelsLikeF = 58.0,
            dayMinFeelsLikeF = 55.0,
            dayMaxFeelsLikeF = 62.0,
            yesterdayAvgFeelsLikeF = 58.0,
            hourly = (7..21).map { h ->
                HourlyForecast(
                    hour = h,
                    feelsLikeF = 58.0,
                    tempF = 59.0,
                    precipProb = 0,
                    precipMm = 0.0,
                    snowCm = 0.0,
                    windMph = 6.0,
                    uvIndex = 3.0,
                    weatherCode = 1
                )
            },
            fetchedAtMillis = 0L
        )

        val warmerTuning = OutfitRecommendationEngine.buildPlan(coolDay, comfortOffsetF = -12)
        val coolerTuning = OutfitRecommendationEngine.buildPlan(coolDay, comfortOffsetF = +12)

        assertTrue(
            "Too cold tuning should recommend outerwear",
            warmerTuning.recommendations.any {
                it.item == ClothingItemType.LIGHT_JACKET || it.item == ClothingItemType.PUFFER_COAT
            }
        )
        assertTrue(
            "Too warm tuning should shift to T-shirt",
            coolerTuning.recommendations.any { it.item == ClothingItemType.TSHIRT }
        )
    }

    @Test
    fun snowScenario_recommendsWinterBundle() {
        val snow = OutfitRecommendationEngine.createPreviewScenario(
            OutfitRecommendationEngine.PreviewScenario.SNOW_DAY
        )
        val plan = OutfitRecommendationEngine.buildPlan(snow)

        assertEquals("Snow layers", plan.headline)
        val items = plan.recommendations.map { it.item }
        assertTrue(ClothingItemType.PUFFER_COAT in items)
        assertTrue(ClothingItemType.SNOW_BOOTS in items)
    }

    @Test
    fun celsiusFormatting_convertsCleanly() {
        val snapshot = OutfitRecommendationEngine.createDefaultSanFranciscoSnapshot()
        val plan = OutfitRecommendationEngine.buildPlan(snapshot, useCelsius = true)

        assertEquals("6\u201312\u00B0C", plan.tempRangeLabel)
        assertTrue(plan.currentSummary.contains("\u00B0C"))
    }
}
