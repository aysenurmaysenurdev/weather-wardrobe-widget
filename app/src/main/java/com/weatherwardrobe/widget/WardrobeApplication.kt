package com.weatherwardrobe.widget

import android.app.Application
import com.weatherwardrobe.widget.widget.WeatherUpdateWorker

class WardrobeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WeatherUpdateWorker.schedulePeriodic(this)
    }
}
