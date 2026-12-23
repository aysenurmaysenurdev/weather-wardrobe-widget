package com.weatherwardrobe.widget.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.weatherwardrobe.widget.R
import com.weatherwardrobe.widget.artwork.StorybookRailRenderer
import com.weatherwardrobe.widget.artwork.TimelineBarRenderer
import com.weatherwardrobe.widget.data.LocationHelper
import com.weatherwardrobe.widget.data.WardrobePreferences
import com.weatherwardrobe.widget.data.WeatherRepository
import com.weatherwardrobe.widget.engine.OutfitRecommendationEngine
import com.weatherwardrobe.widget.model.WeatherSnapshot
import com.weatherwardrobe.widget.widget.WardrobeWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var prefs: WardrobePreferences
    private lateinit var repository: WeatherRepository
    private lateinit var locationHelper: LocationHelper

    private var previewOverride: WeatherSnapshot? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (granted) {
            prefs.useCurrentLocation = true
            previewOverride = null
            refreshLiveWeather()
        } else {
            setStatus("Location not granted — enter a city below or try again")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = WardrobePreferences(this)
        repository = WeatherRepository(this)
        locationHelper = LocationHelper(this)

        bindControls()
        renderPreview()

        if (locationHelper.hasLocationPermission() || prefs.getManualLocation() != null) {
            refreshLiveWeather()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        uiScope.cancel()
    }

    private fun bindControls() {
        val previewRoot = findViewById<View>(R.id.widget_preview)

        // Interactive tuning directly on the live widget preview
        previewRoot.findViewById<View>(R.id.btn_too_cold).setOnClickListener {
            prefs.adjustComfort(-OutfitRecommendationEngine.COMFORT_STEP_F)
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this)
        }
        previewRoot.findViewById<View>(R.id.btn_too_warm).setOnClickListener {
            prefs.adjustComfort(+OutfitRecommendationEngine.COMFORT_STEP_F)
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this)
        }
        previewRoot.findViewById<View>(R.id.header_temp_container).setOnClickListener {
            previewOverride = null
            refreshLiveWeather()
        }

        // Pin widget to Home Screen
        findViewById<View>(R.id.btn_pin_widget).setOnClickListener {
            requestPinWidget()
        }

        // Current location button
        findViewById<View>(R.id.btn_use_location).setOnClickListener {
            if (locationHelper.hasLocationPermission()) {
                prefs.useCurrentLocation = true
                previewOverride = null
                refreshLiveWeather()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            }
        }

        // Temperature unit toggle (°F / °C)
        findViewById<View>(R.id.btn_toggle_unit).setOnClickListener {
            prefs.useCelsius = !prefs.useCelsius
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this)
        }

        // Reset personal comfort tuning
        findViewById<View>(R.id.btn_reset_tuning).setOnClickListener {
            prefs.comfortOffsetF = 0
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this)
        }

        // Manual city search
        val cityInput = findViewById<EditText>(R.id.et_city_query)
        findViewById<View>(R.id.btn_search_city).setOnClickListener {
            val query = cityInput.text.toString().trim()
            if (query.length < 2) {
                Toast.makeText(this, "Enter a city name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            searchAndSelectCity(query)
        }

        // Scenario preview chips
        findViewById<View>(R.id.chip_live).setOnClickListener {
            previewOverride = null
            renderPreview()
        }
        findViewById<View>(R.id.chip_rainy).setOnClickListener {
            previewOverride = OutfitRecommendationEngine.createPreviewScenario(
                OutfitRecommendationEngine.PreviewScenario.RAIN_GEAR
            )
            renderPreview()
        }
        findViewById<View>(R.id.chip_snowy).setOnClickListener {
            previewOverride = OutfitRecommendationEngine.createPreviewScenario(
                OutfitRecommendationEngine.PreviewScenario.SNOW_DAY
            )
            renderPreview()
        }
        findViewById<View>(R.id.chip_cool).setOnClickListener {
            previewOverride = OutfitRecommendationEngine.createPreviewScenario(
                OutfitRecommendationEngine.PreviewScenario.COOL_LAYERS
            )
            renderPreview()
        }
        findViewById<View>(R.id.chip_sunny).setOnClickListener {
            previewOverride = OutfitRecommendationEngine.createPreviewScenario(
                OutfitRecommendationEngine.PreviewScenario.SUNNY_WARM
            )
            renderPreview()
        }
    }

    private fun refreshLiveWeather() {
        setStatus("Updating local weather...")
        uiScope.launch {
            val snapshot = repository.refreshWeather()
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this@MainActivity)
            if (snapshot.isFallback) {
                setStatus("Showing sample forecast — grant location or enter a city")
            } else {
                setStatus("Live weather for ${snapshot.locationName}")
            }
        }
    }

    private fun searchAndSelectCity(query: String) {
        setStatus("Searching for \"$query\"...")
        uiScope.launch {
            val matches = repository.searchCities(query)
            val first = matches.firstOrNull()
            if (first == null) {
                setStatus("No city found for \"$query\"")
                return@launch
            }
            prefs.setManualLocation(first.name, first.latitude, first.longitude)
            previewOverride = null
            val snapshot = repository.fetchForCoordinates(first.latitude, first.longitude, first.name)
            renderPreview()
            WardrobeWidgetProvider.updateAllWidgets(this@MainActivity)
            setStatus(
                if (snapshot != null) "Live weather for ${first.displayLabel()}"
                else "Saved ${first.name}, waiting for network"
            )
        }
    }

    private fun renderPreview() {
        val snapshot = previewOverride ?: prefs.loadSnapshot()
        val plan = OutfitRecommendationEngine.buildPlan(
            snapshot = snapshot,
            comfortOffsetF = prefs.comfortOffsetF,
            useCelsius = prefs.useCelsius
        )

        val previewRoot = findViewById<View>(R.id.widget_preview)
        previewRoot.findViewById<TextView>(R.id.tv_headline).text = plan.headline
        previewRoot.findViewById<TextView>(R.id.tv_delta).text = plan.deltaSummary
        previewRoot.findViewById<TextView>(R.id.tv_current).text = plan.currentSummary
        previewRoot.findViewById<TextView>(R.id.tv_temp_range).text = plan.tempRangeLabel

        val railBitmap = StorybookRailRenderer.render(
            items = plan.recommendations.map { it.item },
            widthPx = 720,
            heightPx = 252
        )
        previewRoot.findViewById<ImageView>(R.id.iv_clothes_rail).setImageBitmap(railBitmap)

        val rowIds = intArrayOf(
            R.id.schedule_row_0, R.id.schedule_row_1, R.id.schedule_row_2,
            R.id.schedule_row_3, R.id.schedule_row_4
        )
        val nameIds = intArrayOf(
            R.id.schedule_name_0, R.id.schedule_name_1, R.id.schedule_name_2,
            R.id.schedule_name_3, R.id.schedule_name_4
        )
        val barIds = intArrayOf(
            R.id.schedule_bar_0, R.id.schedule_bar_1, R.id.schedule_bar_2,
            R.id.schedule_bar_3, R.id.schedule_bar_4
        )
        val timeIds = intArrayOf(
            R.id.schedule_time_0, R.id.schedule_time_1, R.id.schedule_time_2,
            R.id.schedule_time_3, R.id.schedule_time_4
        )

        for (i in rowIds.indices) {
            val row = previewRoot.findViewById<View>(rowIds[i])
            val rec = plan.recommendations.getOrNull(i)
            if (rec != null) {
                row.visibility = View.VISIBLE
                previewRoot.findViewById<TextView>(nameIds[i]).text = rec.item.displayName
                previewRoot.findViewById<ImageView>(barIds[i]).setImageBitmap(
                    TimelineBarRenderer.render(rec, widthPx = 280, heightPx = 26)
                )
                previewRoot.findViewById<TextView>(timeIds[i]).text = rec.formattedWindow()
            } else {
                row.visibility = View.GONE
            }
        }

        findViewById<TextView>(R.id.btn_toggle_unit).text =
            if (prefs.useCelsius) "Unit: \u00B0C" else "Unit: \u00B0F"

        val offset = prefs.comfortOffsetF
        val tuningLabel = when {
            offset < 0 -> "Comfort tuning: Warmer outfits (${abs(offset)}\u00B0F)"
            offset > 0 -> "Comfort tuning: Lighter outfits (+${offset}\u00B0F)"
            else -> "Comfort tuning: Balanced (0\u00B0)"
        }
        findViewById<TextView>(R.id.tv_tuning_status).text = tuningLabel
    }

    private fun requestPinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, WardrobeWidgetProvider::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                this,
                "Long-press your Home Screen and select Widgets → Weather Wardrobe",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setStatus(text: String) {
        findViewById<TextView>(R.id.tv_status).text = text
    }
}
