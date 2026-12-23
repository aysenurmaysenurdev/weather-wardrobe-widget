package com.weatherwardrobe.widget.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.weatherwardrobe.widget.engine.OutfitRecommendationEngine
import com.weatherwardrobe.widget.model.ClothingRecommendation

/**
 * Renders crisp, pixel-accurate rounded timeline pill bars mapping 7AM..9PM
 * so each clothing item's schedule bar aligns seamlessly under "7AM  2PM  9PM"
 * in its exact matching garment color.
 */
object TimelineBarRenderer {

    private val TRACK_COLOR = Color.parseColor("#326E64")

    fun render(
        recommendation: ClothingRecommendation,
        widthPx: Int = 280,
        heightPx: Int = 28
    ): Bitmap {
        val w = widthPx.coerceIn(120, 360)
        val h = heightPx.coerceIn(16, 40)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val radius = h / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TRACK_COLOR
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, trackPaint)

        val dayStart = OutfitRecommendationEngine.DAY_START_HOUR.toFloat() // 7
        val dayEnd = OutfitRecommendationEngine.DAY_END_HOUR.toFloat()     // 21
        val totalHours = (dayEnd - dayStart).coerceAtLeast(1f)

        val startFrac: Float
        val endFrac: Float
        if (recommendation.allDay || (recommendation.startHour <= 7 && recommendation.endHour >= 21)) {
            startFrac = 0f
            endFrac = 1f
        } else {
            val s = ((recommendation.startHour - dayStart) / totalHours).coerceIn(0f, 0.90f)
            val e = ((recommendation.endHour - dayStart) / totalHours).coerceIn(s + 0.14f, 1f)
            startFrac = s
            endFrac = e
        }

        val left = w * startFrac
        val right = (w * endFrac).coerceAtLeast(left + h.toFloat()).coerceAtMost(w.toFloat())

        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = recommendation.item.primaryColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(left, 0f, right, h.toFloat()), radius, radius, activePaint)

        return bitmap
    }
}
