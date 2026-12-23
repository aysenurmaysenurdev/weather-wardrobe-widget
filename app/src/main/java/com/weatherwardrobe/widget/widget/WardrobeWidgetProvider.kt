package com.weatherwardrobe.widget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.weatherwardrobe.widget.R
import com.weatherwardrobe.widget.artwork.StorybookRailRenderer
import com.weatherwardrobe.widget.artwork.TimelineBarRenderer
import com.weatherwardrobe.widget.data.WardrobePreferences
import com.weatherwardrobe.widget.engine.OutfitRecommendationEngine
import com.weatherwardrobe.widget.model.OutfitPlan
import com.weatherwardrobe.widget.ui.MainActivity

class WardrobeWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WeatherUpdateWorker.schedulePeriodic(context)
        WeatherUpdateWorker.enqueueImmediateRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
        WeatherUpdateWorker.enqueueImmediateRefresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOO_COLD -> {
                val prefs = WardrobePreferences(context)
                prefs.adjustComfort(-OutfitRecommendationEngine.COMFORT_STEP_F)
                updateAllWidgets(context)
            }
            ACTION_TOO_WARM -> {
                val prefs = WardrobePreferences(context)
                prefs.adjustComfort(+OutfitRecommendationEngine.COMFORT_STEP_F)
                updateAllWidgets(context)
            }
            ACTION_REFRESH -> {
                updateAllWidgets(context)
                WeatherUpdateWorker.enqueueImmediateRefresh(context)
            }
        }
    }

    companion object {
        const val ACTION_TOO_COLD = "com.weatherwardrobe.widget.ACTION_TOO_COLD"
        const val ACTION_TOO_WARM = "com.weatherwardrobe.widget.ACTION_TOO_WARM"
        const val ACTION_REFRESH = "com.weatherwardrobe.widget.ACTION_REFRESH"

        private val ROW_CONTAINER_IDS = intArrayOf(
            R.id.schedule_row_0,
            R.id.schedule_row_1,
            R.id.schedule_row_2,
            R.id.schedule_row_3,
            R.id.schedule_row_4
        )
        private val ROW_NAME_IDS = intArrayOf(
            R.id.schedule_name_0,
            R.id.schedule_name_1,
            R.id.schedule_name_2,
            R.id.schedule_name_3,
            R.id.schedule_name_4
        )
        private val ROW_BAR_IDS = intArrayOf(
            R.id.schedule_bar_0,
            R.id.schedule_bar_1,
            R.id.schedule_bar_2,
            R.id.schedule_bar_3,
            R.id.schedule_bar_4
        )
        private val ROW_TIME_IDS = intArrayOf(
            R.id.schedule_time_0,
            R.id.schedule_time_1,
            R.id.schedule_time_2,
            R.id.schedule_time_3,
            R.id.schedule_time_4
        )

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WardrobeWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            optionsOverride: Bundle? = null
        ) {
            val prefs = WardrobePreferences(context)
            val snapshot = prefs.loadSnapshot()
            val plan = OutfitRecommendationEngine.buildPlan(
                snapshot = snapshot,
                comfortOffsetF = prefs.comfortOffsetF,
                useCelsius = prefs.useCelsius
            )

            // Pre-render storybook rail (RGB_565 opaque teal) and timeline bars sized safely
            // so Android 12+ multi-size RemoteViews (1x1, Small, Medium, Large) stay well under 1 MB.
            val items = plan.recommendations.map { it.item }
            val heroItem = items.firstOrNull() ?: com.weatherwardrobe.widget.model.ClothingItemType.RAIN_JACKET
            val tile1x1Bitmap = StorybookRailRenderer.renderSingleFor1x1(
                item = heroItem,
                widthPx = 156,
                heightPx = 132
            )
            val railBitmap = StorybookRailRenderer.render(
                items = items,
                widthPx = 480,
                heightPx = 168,
                compactForWidget = true
            )
            val barBitmaps = plan.recommendations.map { rec ->
                TimelineBarRenderer.render(rec, widthPx = 168, heightPx = 16)
            }

            val remoteViews = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val tile1x1Views = build1x1RemoteViews(context, plan, tile1x1Bitmap)
                val smallViews = buildRemoteViews(
                    context = context,
                    layoutId = R.layout.widget_wardrobe_small,
                    plan = plan,
                    railBitmap = railBitmap,
                    barBitmaps = barBitmaps,
                    includeSchedule = false,
                    includeTuningButtons = false
                )
                val mediumViews = buildRemoteViews(
                    context = context,
                    layoutId = R.layout.widget_wardrobe_medium,
                    plan = plan,
                    railBitmap = railBitmap,
                    barBitmaps = barBitmaps,
                    includeSchedule = true,
                    includeTuningButtons = false
                )
                val largeViews = buildRemoteViews(
                    context = context,
                    layoutId = R.layout.widget_wardrobe_large,
                    plan = plan,
                    railBitmap = railBitmap,
                    barBitmaps = barBitmaps,
                    includeSchedule = true,
                    includeTuningButtons = true
                )
                RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to tile1x1Views,
                        SizeF(170f, 105f) to smallViews,
                        SizeF(250f, 220f) to mediumViews,
                        SizeF(280f, 320f) to largeViews
                    )
                )
            } else {
                val options = optionsOverride ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
                val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 320)
                when {
                    minWidthDp < 130 || minHeightDp < 100 -> build1x1RemoteViews(context, plan, tile1x1Bitmap)
                    minHeightDp < 200 -> buildRemoteViews(
                        context = context,
                        layoutId = R.layout.widget_wardrobe_small,
                        plan = plan,
                        railBitmap = railBitmap,
                        barBitmaps = barBitmaps,
                        includeSchedule = false,
                        includeTuningButtons = false
                    )
                    minHeightDp < 300 -> buildRemoteViews(
                        context = context,
                        layoutId = R.layout.widget_wardrobe_medium,
                        plan = plan,
                        railBitmap = railBitmap,
                        barBitmaps = barBitmaps,
                        includeSchedule = true,
                        includeTuningButtons = false
                    )
                    else -> buildRemoteViews(
                        context = context,
                        layoutId = R.layout.widget_wardrobe_large,
                        plan = plan,
                        railBitmap = railBitmap,
                        barBitmaps = barBitmaps,
                        includeSchedule = true,
                        includeTuningButtons = true
                    )
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, remoteViews)
        }

        private fun build1x1RemoteViews(
            context: Context,
            plan: OutfitPlan,
            tileBitmap: android.graphics.Bitmap
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_wardrobe_1x1)
            rv.setImageViewBitmap(R.id.iv_clothes_rail, tileBitmap)
            rv.setTextViewText(R.id.tv_temp_short, plan.currentTempShort)
            rv.setOnClickPendingIntent(R.id.iv_clothes_rail, createOpenAppPendingIntent(context))
            rv.setOnClickPendingIntent(R.id.tv_temp_short, createActionPendingIntent(context, ACTION_REFRESH, 100))
            return rv
        }

        private fun buildRemoteViews(
            context: Context,
            layoutId: Int,
            plan: OutfitPlan,
            railBitmap: android.graphics.Bitmap,
            barBitmaps: List<android.graphics.Bitmap>,
            includeSchedule: Boolean,
            includeTuningButtons: Boolean
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, layoutId)

            // Header typography
            rv.setTextViewText(R.id.tv_headline, plan.headline)
            rv.setTextViewText(R.id.tv_delta, plan.deltaSummary)
            rv.setTextViewText(R.id.tv_current, plan.currentSummary)
            rv.setTextViewText(R.id.tv_temp_range, plan.tempRangeLabel)

            // Big storybook clothes rail illustration
            rv.setImageViewBitmap(R.id.iv_clothes_rail, railBitmap)

            // Clicking the temperature area refreshes live weather; clicking the clothes rail opens setup/preview
            rv.setOnClickPendingIntent(
                R.id.header_temp_container,
                createActionPendingIntent(context, ACTION_REFRESH, 100)
            )
            rv.setOnClickPendingIntent(
                R.id.iv_clothes_rail,
                createOpenAppPendingIntent(context)
            )
            rv.setOnClickPendingIntent(
                R.id.header_left_container,
                createOpenAppPendingIntent(context)
            )

            // Schedule rows (Medium and Large sizes)
            if (includeSchedule) {
                for (i in ROW_CONTAINER_IDS.indices) {
                    val rec = plan.recommendations.getOrNull(i)
                    if (rec != null) {
                        rv.setViewVisibility(ROW_CONTAINER_IDS[i], View.VISIBLE)
                        rv.setTextViewText(ROW_NAME_IDS[i], rec.item.displayName)
                        rv.setImageViewBitmap(ROW_BAR_IDS[i], barBitmaps[i])
                        rv.setTextViewText(ROW_TIME_IDS[i], rec.formattedWindow())
                    } else {
                        rv.setViewVisibility(ROW_CONTAINER_IDS[i], View.GONE)
                    }
                }
            }

            // "Too cold" and "Too warm" tuning pills (Large size)
            if (includeTuningButtons) {
                rv.setOnClickPendingIntent(
                    R.id.btn_too_cold,
                    createActionPendingIntent(context, ACTION_TOO_COLD, 101)
                )
                rv.setOnClickPendingIntent(
                    R.id.btn_too_warm,
                    createActionPendingIntent(context, ACTION_TOO_WARM, 102)
                )
            }

            return rv
        }

        private fun createActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, WardrobeWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createOpenAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                103,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
