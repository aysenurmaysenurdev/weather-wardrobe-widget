package com.weatherwardrobe.widget.artwork

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.weatherwardrobe.widget.model.ClothingItemType
import kotlin.math.min

/**
 * Renders the storybook-style clothing rail onto a crisp Bitmap:
 * - Deep teal closet backdrop with subtle vertical panel lines
 * - 3D metallic cylindrical rail with rounded end caps and soft underside shadow
 * - Big, colorful, hand-crafted illustrated garments hanging from hangers and hooks
 * - Soft drop shadows so every garment pops off the deep teal wall
 *
 * Strictly zero icons — every garment is a full multi-layered storybook illustration.
 */
object StorybookRailRenderer {

    private val TEAL_TOP = Color.parseColor("#145E53")
    private val TEAL_BOTTOM = Color.parseColor("#11544A")
    private val PANEL_LINE = Color.argb(22, 255, 255, 255)
    private val HANGER_LIGHT = Color.parseColor("#E1ECEA")
    private val HANGER_SHADE = Color.parseColor("#B5C9C6")
    private val SHADOW_COLOR = Color.argb(68, 4, 24, 20)

    /**
     * Renders the rail bitmap sized safely for Android RemoteViews Binder limits.
     * Uses RGB_565 when [compactForWidget] is true (since the backdrop is opaque deep teal),
     * keeping all three responsive RemoteViews sizes safely under Android's 1 MB Binder cap.
     */
    fun render(
        items: List<ClothingItemType>,
        widthPx: Int = 720,
        heightPx: Int = 252,
        compactForWidget: Boolean = false
    ): Bitmap {
        val safeW = widthPx.coerceIn(320, 760)
        val safeH = heightPx.coerceIn(140, 300)
        val config = if (compactForWidget) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val bitmap = Bitmap.createBitmap(safeW, safeH, config)
        val canvas = Canvas(bitmap)

        val w = safeW.toFloat()
        val h = safeH.toFloat()
        val displayItems = items.ifEmpty {
            listOf(
                ClothingItemType.RAIN_JACKET,
                ClothingItemType.SWEATER,
                ClothingItemType.JEANS,
                ClothingItemType.RAIN_BOOTS,
                ClothingItemType.UMBRELLA
            )
        }.take(5)

        val railY = h * 0.165f
        val railThickness = (h * 0.056f).coerceIn(10f, 18f)

        // 1. Deep teal backdrop + subtle vertical closet slat dividers
        drawClosetBackdrop(canvas, w, h, displayItems.size)

        // 2. Metallic cylindrical rail + rounded end caps
        drawMetallicRail(canvas, w, railY, railThickness)

        // 3. Draw each big, colorful storybook garment evenly spaced along the rail
        val sideInset = w * 0.045f
        val usableWidth = w - sideInset * 2f
        val slotWidth = usableWidth / displayItems.size.toFloat()
        val garmentTop = railY + railThickness * 0.55f
        val garmentBottom = h * 0.93f
        val garmentHeight = garmentBottom - garmentTop

        displayItems.forEachIndexed { index, item ->
            val centerX = sideInset + slotWidth * (index + 0.5f)
            val drawSize = min(slotWidth * 0.90f, garmentHeight * 0.98f)
            drawGarmentSlot(
                canvas = canvas,
                item = item,
                cx = centerX,
                railY = railY,
                railThickness = railThickness,
                topY = garmentTop,
                size = drawSize
            )
        }

        return bitmap
    }

    /**
     * Renders a big, bold single-garment storybook rail for the 1x1 Home Screen tile.
     */
    fun renderSingleFor1x1(
        item: ClothingItemType,
        widthPx: Int = 180,
        heightPx: Int = 152
    ): Bitmap {
        val safeW = widthPx.coerceIn(100, 240)
        val safeH = heightPx.coerceIn(90, 220)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)

        val w = safeW.toFloat()
        val h = safeH.toFloat()
        val railY = h * 0.16f
        val railThickness = (h * 0.075f).coerceIn(8f, 14f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h, TEAL_TOP, TEAL_BOTTOM, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PANEL_LINE
            strokeWidth = 1.5f
        }
        canvas.drawLine(w * 0.12f, 0f, w * 0.12f, h * 0.94f, linePaint)
        canvas.drawLine(w * 0.88f, 0f, w * 0.88f, h * 0.94f, linePaint)

        drawMetallicRail(canvas, w, railY, railThickness)

        val garmentTop = railY + railThickness * 0.45f
        val drawSize = min(w * 0.84f, (h - garmentTop) * 0.96f)
        drawGarmentSlot(
            canvas = canvas,
            item = item,
            cx = w * 0.5f,
            railY = railY,
            railThickness = railThickness,
            topY = garmentTop,
            size = drawSize
        )

        return bitmap
    }

    private fun drawClosetBackdrop(canvas: Canvas, w: Float, h: Float, slotCount: Int) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                TEAL_TOP, TEAL_BOTTOM,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle vertical wardrobe panel seams between clothing slots (like the reference image)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PANEL_LINE
            strokeWidth = (w * 0.0022f).coerceAtLeast(1.2f)
        }
        val divisions = slotCount.coerceAtLeast(4)
        val sideInset = w * 0.045f
        val usableWidth = w - sideInset * 2f
        val step = usableWidth / divisions.toFloat()
        for (i in 1 until divisions) {
            val x = sideInset + step * i
            canvas.drawLine(x, 0f, x, h * 0.94f, linePaint)
        }
        // Subtle outer vertical framing lines
        canvas.drawLine(sideInset, 0f, sideInset, h * 0.94f, linePaint)
        canvas.drawLine(w - sideInset, 0f, w - sideInset, h * 0.94f, linePaint)
    }

    private fun drawMetallicRail(canvas: Canvas, w: Float, railY: Float, thickness: Float) {
        val halfT = thickness / 2f

        // Soft cast shadow beneath the rail
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, railY + halfT,
                0f, railY + halfT + thickness * 1.15f,
                Color.argb(85, 5, 28, 24),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, railY + halfT, w, railY + halfT + thickness * 1.15f, shadowPaint)

        // Cylindrical metallic silver rod
        val rodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, railY - halfT,
                0f, railY + halfT,
                intArrayOf(
                    Color.parseColor("#B8CECB"),
                    Color.parseColor("#F5FAFA"),
                    Color.parseColor("#D5E5E3"),
                    Color.parseColor("#8FA9A5"),
                    Color.parseColor("#57736F")
                ),
                floatArrayOf(0f, 0.28f, 0.52f, 0.80f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, railY - halfT, w, railY + halfT, rodPaint)

        // Rounded metallic end caps peeking in on left & right edges
        val capRadius = thickness * 1.55f
        drawEndCap(canvas, -capRadius * 0.35f, railY, capRadius)
        drawEndCap(canvas, w + capRadius * 0.35f, railY, capRadius)
    }

    private fun drawEndCap(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(75, 4, 24, 20)
            maskFilter = BlurMaskFilter(radius * 0.35f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy + radius * 0.14f, radius * 0.96f, shadowPaint)

        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - radius * 0.2f,
                cy - radius * 0.25f,
                radius * 1.35f,
                intArrayOf(
                    Color.parseColor("#F4FAF9"),
                    Color.parseColor("#B6CBC8"),
                    Color.parseColor("#6E8884")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, capPaint)
    }

    private fun drawGarmentSlot(
        canvas: Canvas,
        item: ClothingItemType,
        cx: Float,
        railY: Float,
        railThickness: Float,
        topY: Float,
        size: Float
    ) {
        val usesCoatHanger = item in setOf(
            ClothingItemType.PUFFER_COAT,
            ClothingItemType.RAIN_JACKET,
            ClothingItemType.TRENCH_COAT,
            ClothingItemType.LIGHT_JACKET,
            ClothingItemType.HEAVY_SWEATER,
            ClothingItemType.SWEATER,
            ClothingItemType.HOODIE,
            ClothingItemType.LONG_SLEEVE,
            ClothingItemType.TSHIRT,
            ClothingItemType.TANK_TOP
        )
        val usesBarHanger = item in setOf(
            ClothingItemType.JEANS,
            ClothingItemType.THERMAL_PANTS,
            ClothingItemType.SHORTS,
            ClothingItemType.SCARF
        )

        // Draw hanger structure behind the garment
        when {
            usesCoatHanger -> drawCoatHanger(canvas, cx, railY, railThickness, topY, size)
            usesBarHanger -> drawBarHanger(canvas, cx, railY, railThickness, topY, size)
            else -> drawVerticalHook(canvas, cx, railY, railThickness, topY, size, item)
        }

        // Draw the big colorful storybook garment itself
        when (item) {
            ClothingItemType.RAIN_JACKET -> drawRainJacket(canvas, cx, topY, size, item)
            ClothingItemType.PUFFER_COAT -> drawPufferCoat(canvas, cx, topY, size, item)
            ClothingItemType.TRENCH_COAT -> drawTrenchCoat(canvas, cx, topY, size, item)
            ClothingItemType.LIGHT_JACKET -> drawLightJacket(canvas, cx, topY, size, item)
            ClothingItemType.HEAVY_SWEATER -> drawSweater(canvas, cx, topY, size, item, heavyKnit = true)
            ClothingItemType.SWEATER -> drawSweater(canvas, cx, topY, size, item, heavyKnit = false)
            ClothingItemType.HOODIE -> drawHoodie(canvas, cx, topY, size, item)
            ClothingItemType.LONG_SLEEVE -> drawLongSleeve(canvas, cx, topY, size, item)
            ClothingItemType.TSHIRT -> drawTShirt(canvas, cx, topY, size, item)
            ClothingItemType.TANK_TOP -> drawTankTop(canvas, cx, topY, size, item)
            ClothingItemType.JEANS -> drawPants(canvas, cx, topY, size, item, isThermal = false)
            ClothingItemType.THERMAL_PANTS -> drawPants(canvas, cx, topY, size, item, isThermal = true)
            ClothingItemType.SHORTS -> drawShorts(canvas, cx, topY, size, item)
            ClothingItemType.RAIN_BOOTS -> drawRainBoot(canvas, cx, topY, size, item)
            ClothingItemType.SNOW_BOOTS -> drawSnowBoot(canvas, cx, topY, size, item)
            ClothingItemType.SNEAKERS -> drawSneaker(canvas, cx, topY, size, item)
            ClothingItemType.SANDALS -> drawSandal(canvas, cx, topY, size, item)
            ClothingItemType.UMBRELLA -> drawUmbrella(canvas, cx, topY, size, item)
            ClothingItemType.BEANIE -> drawBeanie(canvas, cx, topY, size, item)
            ClothingItemType.SCARF -> drawScarf(canvas, cx, topY, size, item)
            ClothingItemType.GLOVES -> drawGloves(canvas, cx, topY, size, item)
            ClothingItemType.SUN_HAT -> drawSunHat(canvas, cx, topY, size, item)
        }

        // Draw the curved metallic hook tip wrapping over the top of the rail so it looks physically hooked!
        drawHookCrownOverRail(canvas, cx, railY, railThickness, size)
    }

    private fun drawHookCrownOverRail(
        canvas: Canvas,
        cx: Float,
        railY: Float,
        railThickness: Float,
        size: Float
    ) {
        val stroke = (size * 0.044f).coerceIn(3.5f, 6.5f)
        val hookR = railThickness * 0.62f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HANGER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        val oval = RectF(
            cx - hookR,
            railY - railThickness * 0.72f,
            cx + hookR,
            railY + railThickness * 0.45f
        )
        canvas.drawArc(oval, 195f, 165f, false, paint)
    }

    private fun drawCoatHanger(
        canvas: Canvas,
        cx: Float,
        railY: Float,
        railThickness: Float,
        topY: Float,
        size: Float
    ) {
        val stroke = (size * 0.044f).coerceIn(3.5f, 6.5f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HANGER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val neckY = topY + size * 0.09f
        val shoulderY = topY + size * 0.25f
        val halfW = size * 0.39f

        // Stem from rail down to neck
        canvas.drawLine(cx, railY + railThickness * 0.35f, cx, neckY, paint)

        // Triangular shoulder arms
        val arms = Path().apply {
            moveTo(cx - halfW, shoulderY)
            lineTo(cx, neckY)
            lineTo(cx + halfW, shoulderY)
        }
        canvas.drawPath(arms, paint)
    }

    private fun drawBarHanger(
        canvas: Canvas,
        cx: Float,
        railY: Float,
        railThickness: Float,
        topY: Float,
        size: Float
    ) {
        val stroke = (size * 0.044f).coerceIn(3.5f, 6.5f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HANGER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val neckY = topY + size * 0.09f
        val barY = topY + size * 0.23f
        val halfW = size * 0.38f

        canvas.drawLine(cx, railY + railThickness * 0.35f, cx, neckY, paint)
        val triangle = Path().apply {
            moveTo(cx - halfW, barY)
            lineTo(cx, neckY)
            lineTo(cx + halfW, barY)
            close()
        }
        canvas.drawPath(triangle, paint)
    }

    private fun drawVerticalHook(
        canvas: Canvas,
        cx: Float,
        railY: Float,
        railThickness: Float,
        topY: Float,
        size: Float,
        item: ClothingItemType
    ) {
        val stroke = (size * 0.042f).coerceIn(3.5f, 6.0f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HANGER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        val endY = when (item) {
            ClothingItemType.RAIN_BOOTS, ClothingItemType.SNOW_BOOTS -> topY + size * 0.42f
            ClothingItemType.UMBRELLA -> topY + size * 0.26f
            ClothingItemType.SNEAKERS, ClothingItemType.SANDALS -> topY + size * 0.44f
            else -> topY + size * 0.30f
        }
        canvas.drawLine(cx, railY + railThickness * 0.35f, cx, endY, paint)
    }

    // -------------------------------------------------------------------------
    // Helpers for soft storybook drop shadows, fills, and crisp seams
    // -------------------------------------------------------------------------

    private fun fillWithShadow(canvas: Canvas, path: Path, fillColor: Int, size: Float) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SHADOW_COLOR
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter((size * 0.045f).coerceAtLeast(3f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(0f, size * 0.032f)
        canvas.drawPath(path, shadowPaint)
        canvas.restore()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, fillPaint)
    }

    private fun detailStrokePaint(color: Int, size: Float, ratio: Float = 0.028f): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (size * ratio).coerceIn(2f, 5f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun lighten(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    // -------------------------------------------------------------------------
    // OUTERWEAR ILLUSTRATIONS
    // -------------------------------------------------------------------------

    private fun drawRainJacket(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.13f
        val body = Path().apply {
            // Hood / neck curve
            moveTo(cx - s * 0.15f, y0 + s * 0.02f)
            quadTo(cx, y0 - s * 0.05f, cx + s * 0.15f, y0 + s * 0.02f)
            // Right shoulder & sleeve
            lineTo(cx + s * 0.34f, y0 + s * 0.11f)
            lineTo(cx + s * 0.45f, y0 + s * 0.54f)
            lineTo(cx + s * 0.32f, y0 + s * 0.59f)
            lineTo(cx + s * 0.25f, y0 + s * 0.31f)
            // Right A-line torso
            lineTo(cx + s * 0.30f, y0 + s * 0.77f)
            // Bottom hem
            lineTo(cx - s * 0.30f, y0 + s * 0.77f)
            // Left A-line torso
            lineTo(cx - s * 0.25f, y0 + s * 0.31f)
            // Left sleeve
            lineTo(cx - s * 0.32f, y0 + s * 0.59f)
            lineTo(cx - s * 0.45f, y0 + s * 0.54f)
            lineTo(cx - s * 0.34f, y0 + s * 0.11f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        // Subtle warm highlight on left shoulder & hood
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lighten(item.primaryColor, 0.24f)
            style = Paint.Style.FILL
        }
        val hoodArc = Path().apply {
            moveTo(cx - s * 0.22f, y0 + s * 0.07f)
            quadTo(cx, y0 - s * 0.02f, cx + s * 0.22f, y0 + s * 0.07f)
            quadTo(cx, y0 + s * 0.24f, cx - s * 0.22f, y0 + s * 0.07f)
            close()
        }
        canvas.drawPath(hoodArc, highlight)

        // Curved hood neckline seam + center storm-flap seam
        val seam = detailStrokePaint(item.accentColor, s, 0.026f)
        val hoodSeam = Path().apply {
            moveTo(cx - s * 0.23f, y0 + s * 0.07f)
            quadTo(cx, y0 + s * 0.26f, cx + s * 0.23f, y0 + s * 0.07f)
        }
        canvas.drawPath(hoodSeam, seam)
        canvas.drawLine(cx, y0 + s * 0.18f, cx, y0 + s * 0.76f, seam)

        // Two angled rain-flap pockets
        val pocketSeam = detailStrokePaint(item.accentColor, s, 0.022f)
        canvas.drawLine(cx - s * 0.21f, y0 + s * 0.56f, cx - s * 0.09f, y0 + s * 0.56f, pocketSeam)
        canvas.drawLine(cx + s * 0.09f, y0 + s * 0.56f, cx + s * 0.21f, y0 + s * 0.56f, pocketSeam)
    }

    private fun drawPufferCoat(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.12f
        val body = Path().apply {
            moveTo(cx - s * 0.16f, y0)
            quadTo(cx, y0 - s * 0.04f, cx + s * 0.16f, y0)
            lineTo(cx + s * 0.36f, y0 + s * 0.11f)
            lineTo(cx + s * 0.45f, y0 + s * 0.55f)
            lineTo(cx + s * 0.31f, y0 + s * 0.59f)
            lineTo(cx + s * 0.26f, y0 + s * 0.32f)
            lineTo(cx + s * 0.29f, y0 + s * 0.78f)
            quadTo(cx, y0 + s * 0.81f, cx - s * 0.29f, y0 + s * 0.78f)
            lineTo(cx - s * 0.26f, y0 + s * 0.32f)
            lineTo(cx - s * 0.31f, y0 + s * 0.59f)
            lineTo(cx - s * 0.45f, y0 + s * 0.55f)
            lineTo(cx - s * 0.36f, y0 + s * 0.11f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        // Cozy high collar
        val collarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.accentColor
            style = Paint.Style.FILL
        }
        val collarRect = RectF(cx - s * 0.16f, y0 - s * 0.02f, cx + s * 0.16f, y0 + s * 0.11f)
        canvas.drawRoundRect(collarRect, s * 0.05f, s * 0.05f, collarPaint)

        // Horizontal quilted puffer baffles
        val quilt = detailStrokePaint(item.accentColor, s, 0.022f)
        for (i in 1..4) {
            val qy = y0 + s * (0.14f + i * 0.14f)
            canvas.drawLine(cx - s * 0.26f, qy, cx + s * 0.26f, qy, quilt)
        }
        // Center zipper
        canvas.drawLine(cx, y0 + s * 0.10f, cx, y0 + s * 0.79f, detailStrokePaint(darken(item.accentColor, 0.82f), s, 0.025f))
    }

    private fun drawTrenchCoat(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.12f
        val body = Path().apply {
            moveTo(cx - s * 0.14f, y0 + s * 0.02f)
            lineTo(cx + s * 0.14f, y0 + s * 0.02f)
            lineTo(cx + s * 0.34f, y0 + s * 0.12f)
            lineTo(cx + s * 0.43f, y0 + s * 0.56f)
            lineTo(cx + s * 0.31f, y0 + s * 0.59f)
            lineTo(cx + s * 0.24f, y0 + s * 0.31f)
            lineTo(cx + s * 0.31f, y0 + s * 0.82f)
            lineTo(cx - s * 0.31f, y0 + s * 0.82f)
            lineTo(cx - s * 0.24f, y0 + s * 0.31f)
            lineTo(cx - s * 0.31f, y0 + s * 0.59f)
            lineTo(cx - s * 0.43f, y0 + s * 0.56f)
            lineTo(cx - s * 0.34f, y0 + s * 0.12f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        // Open lapels
        val lapelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lighten(item.primaryColor, 0.22f)
        }
        val leftLapel = Path().apply {
            moveTo(cx - s * 0.14f, y0 + s * 0.02f)
            lineTo(cx, y0 + s * 0.28f)
            lineTo(cx - s * 0.17f, y0 + s * 0.22f)
            close()
        }
        val rightLapel = Path().apply {
            moveTo(cx + s * 0.14f, y0 + s * 0.02f)
            lineTo(cx, y0 + s * 0.28f)
            lineTo(cx + s * 0.17f, y0 + s * 0.22f)
            close()
        }
        canvas.drawPath(leftLapel, lapelPaint)
        canvas.drawPath(rightLapel, lapelPaint)

        // Waist belt & double-breasted buttons
        val beltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.accentColor }
        canvas.drawRoundRect(
            RectF(cx - s * 0.26f, y0 + s * 0.44f, cx + s * 0.26f, y0 + s * 0.50f),
            s * 0.02f, s * 0.02f, beltPaint
        )
        val btnR = s * 0.024f
        canvas.drawCircle(cx - s * 0.07f, y0 + s * 0.34f, btnR, beltPaint)
        canvas.drawCircle(cx + s * 0.07f, y0 + s * 0.34f, btnR, beltPaint)
        canvas.drawCircle(cx - s * 0.07f, y0 + s * 0.59f, btnR, beltPaint)
        canvas.drawCircle(cx + s * 0.07f, y0 + s * 0.59f, btnR, beltPaint)
    }

    private fun drawLightJacket(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.15f
        val body = Path().apply {
            moveTo(cx - s * 0.15f, y0 + s * 0.02f)
            quadTo(cx, y0 + s * 0.08f, cx + s * 0.15f, y0 + s * 0.02f)
            lineTo(cx + s * 0.34f, y0 + s * 0.11f)
            lineTo(cx + s * 0.44f, y0 + s * 0.54f)
            lineTo(cx + s * 0.32f, y0 + s * 0.58f)
            lineTo(cx + s * 0.25f, y0 + s * 0.30f)
            lineTo(cx + s * 0.27f, y0 + s * 0.72f)
            lineTo(cx - s * 0.27f, y0 + s * 0.72f)
            lineTo(cx - s * 0.25f, y0 + s * 0.30f)
            lineTo(cx - s * 0.32f, y0 + s * 0.58f)
            lineTo(cx - s * 0.44f, y0 + s * 0.54f)
            lineTo(cx - s * 0.34f, y0 + s * 0.11f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        val seam = detailStrokePaint(item.accentColor, s, 0.025f)
        // Collar wings
        canvas.drawLine(cx - s * 0.15f, y0 + s * 0.02f, cx - s * 0.04f, y0 + s * 0.16f, seam)
        canvas.drawLine(cx + s * 0.15f, y0 + s * 0.02f, cx + s * 0.04f, y0 + s * 0.16f, seam)
        canvas.drawLine(cx, y0 + s * 0.14f, cx, y0 + s * 0.71f, seam)

        // Chest pocket flaps & ribbed hem
        canvas.drawLine(cx - s * 0.25f, y0 + s * 0.65f, cx + s * 0.25f, y0 + s * 0.65f, seam)
        canvas.drawLine(cx - s * 0.19f, y0 + s * 0.46f, cx - s * 0.08f, y0 + s * 0.46f, seam)
        canvas.drawLine(cx + s * 0.08f, y0 + s * 0.46f, cx + s * 0.19f, y0 + s * 0.46f, seam)
    }

    // -------------------------------------------------------------------------
    // TOPS & MID-LAYERS
    // -------------------------------------------------------------------------

    private fun drawSweater(
        canvas: Canvas,
        cx: Float,
        topY: Float,
        s: Float,
        item: ClothingItemType,
        heavyKnit: Boolean
    ) {
        val y0 = topY + s * 0.16f
        val body = Path().apply {
            moveTo(cx - s * 0.15f, y0 + s * 0.02f)
            quadTo(cx, y0 + s * 0.10f, cx + s * 0.15f, y0 + s * 0.02f)
            lineTo(cx + s * 0.34f, y0 + s * 0.11f)
            lineTo(cx + s * 0.44f, y0 + s * 0.56f)
            lineTo(cx + s * 0.32f, y0 + s * 0.60f)
            lineTo(cx + s * 0.25f, y0 + s * 0.32f)
            lineTo(cx + s * 0.26f, y0 + s * 0.69f)
            lineTo(cx - s * 0.26f, y0 + s * 0.69f)
            lineTo(cx - s * 0.25f, y0 + s * 0.32f)
            lineTo(cx - s * 0.32f, y0 + s * 0.60f)
            lineTo(cx - s * 0.44f, y0 + s * 0.56f)
            lineTo(cx - s * 0.34f, y0 + s * 0.11f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        val rib = detailStrokePaint(item.accentColor, s, 0.026f)
        // Two signature vertical knit stitch seams on front (matches reference sweater!)
        canvas.drawLine(cx - s * 0.10f, y0 + s * 0.21f, cx - s * 0.10f, y0 + s * 0.49f, rib)
        canvas.drawLine(cx + s * 0.10f, y0 + s * 0.21f, cx + s * 0.10f, y0 + s * 0.49f, rib)
        if (heavyKnit) {
            canvas.drawLine(cx, y0 + s * 0.16f, cx, y0 + s * 0.54f, rib)
        }
        // Horizontal ribbed bottom waistband
        canvas.drawLine(cx - s * 0.25f, y0 + s * 0.61f, cx + s * 0.25f, y0 + s * 0.61f, rib)
        // Crew neck rim
        val neckPath = Path().apply {
            moveTo(cx - s * 0.15f, y0 + s * 0.02f)
            quadTo(cx, y0 + s * 0.12f, cx + s * 0.15f, y0 + s * 0.02f)
        }
        canvas.drawPath(neckPath, detailStrokePaint(item.accentColor, s, 0.022f))
    }

    private fun drawHoodie(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.14f
        val body = Path().apply {
            moveTo(cx - s * 0.17f, y0 + s * 0.01f)
            quadTo(cx, y0 - s * 0.05f, cx + s * 0.17f, y0 + s * 0.01f)
            lineTo(cx + s * 0.34f, y0 + s * 0.12f)
            lineTo(cx + s * 0.44f, y0 + s * 0.55f)
            lineTo(cx + s * 0.32f, y0 + s * 0.59f)
            lineTo(cx + s * 0.25f, y0 + s * 0.32f)
            lineTo(cx + s * 0.27f, y0 + s * 0.72f)
            lineTo(cx - s * 0.27f, y0 + s * 0.72f)
            lineTo(cx - s * 0.25f, y0 + s * 0.32f)
            lineTo(cx - s * 0.32f, y0 + s * 0.59f)
            lineTo(cx - s * 0.44f, y0 + s * 0.55f)
            lineTo(cx - s * 0.34f, y0 + s * 0.12f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        // Hood fold & drawstrings
        val seam = detailStrokePaint(item.accentColor, s, 0.024f)
        val hood = Path().apply {
            moveTo(cx - s * 0.18f, y0 + s * 0.05f)
            quadTo(cx, y0 + s * 0.22f, cx + s * 0.18f, y0 + s * 0.05f)
        }
        canvas.drawPath(hood, seam)

        val cord = detailStrokePaint(Color.parseColor("#FFF4E6"), s, 0.020f)
        canvas.drawLine(cx - s * 0.05f, y0 + s * 0.13f, cx - s * 0.06f, y0 + s * 0.30f, cord)
        canvas.drawLine(cx + s * 0.05f, y0 + s * 0.13f, cx + s * 0.06f, y0 + s * 0.30f, cord)

        // Kangaroo pocket
        val pocket = Path().apply {
            moveTo(cx - s * 0.15f, y0 + s * 0.47f)
            lineTo(cx + s * 0.15f, y0 + s * 0.47f)
            lineTo(cx + s * 0.18f, y0 + s * 0.60f)
            lineTo(cx - s * 0.18f, y0 + s * 0.60f)
            close()
        }
        canvas.drawPath(pocket, seam)
        canvas.drawLine(cx - s * 0.26f, y0 + s * 0.65f, cx + s * 0.26f, y0 + s * 0.65f, seam)
    }

    private fun drawLongSleeve(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.16f
        val body = Path().apply {
            moveTo(cx - s * 0.14f, y0 + s * 0.02f)
            quadTo(cx, y0 + s * 0.11f, cx + s * 0.14f, y0 + s * 0.02f)
            lineTo(cx + s * 0.33f, y0 + s * 0.11f)
            lineTo(cx + s * 0.43f, y0 + s * 0.54f)
            lineTo(cx + s * 0.32f, y0 + s * 0.58f)
            lineTo(cx + s * 0.24f, y0 + s * 0.30f)
            lineTo(cx + s * 0.25f, y0 + s * 0.68f)
            lineTo(cx - s * 0.25f, y0 + s * 0.68f)
            lineTo(cx - s * 0.24f, y0 + s * 0.30f)
            lineTo(cx - s * 0.32f, y0 + s * 0.58f)
            lineTo(cx - s * 0.43f, y0 + s * 0.54f)
            lineTo(cx - s * 0.33f, y0 + s * 0.11f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        // Horizontal storybook breton stripes
        val stripe = detailStrokePaint(item.accentColor, s, 0.022f)
        for (i in 0..2) {
            val sy = y0 + s * (0.28f + i * 0.13f)
            canvas.drawLine(cx - s * 0.23f, sy, cx + s * 0.23f, sy, stripe)
        }
    }

    private fun drawTShirt(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.17f
        val body = Path().apply {
            moveTo(cx - s * 0.14f, y0 + s * 0.01f)
            quadTo(cx, y0 + s * 0.11f, cx + s * 0.14f, y0 + s * 0.01f)
            lineTo(cx + s * 0.34f, y0 + s * 0.10f)
            lineTo(cx + s * 0.41f, y0 + s * 0.31f)
            lineTo(cx + s * 0.28f, y0 + s * 0.36f)
            lineTo(cx + s * 0.24f, y0 + s * 0.27f)
            lineTo(cx + s * 0.25f, y0 + s * 0.68f)
            lineTo(cx - s * 0.25f, y0 + s * 0.68f)
            lineTo(cx - s * 0.24f, y0 + s * 0.27f)
            lineTo(cx - s * 0.28f, y0 + s * 0.36f)
            lineTo(cx - s * 0.41f, y0 + s * 0.31f)
            lineTo(cx - s * 0.34f, y0 + s * 0.10f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        val seam = detailStrokePaint(item.accentColor, s, 0.022f)
        val neck = Path().apply {
            moveTo(cx - s * 0.14f, y0 + s * 0.01f)
            quadTo(cx, y0 + s * 0.12f, cx + s * 0.14f, y0 + s * 0.01f)
        }
        canvas.drawPath(neck, seam)
        // Little chest pocket
        canvas.drawRoundRect(
            RectF(cx + s * 0.05f, y0 + s * 0.24f, cx + s * 0.17f, y0 + s * 0.36f),
            s * 0.02f, s * 0.02f, seam
        )
        canvas.drawLine(cx - s * 0.24f, y0 + s * 0.62f, cx + s * 0.24f, y0 + s * 0.62f, seam)
    }

    private fun drawTankTop(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.17f
        val body = Path().apply {
            moveTo(cx - s * 0.20f, y0 + s * 0.04f)
            lineTo(cx - s * 0.12f, y0 + s * 0.04f)
            quadTo(cx, y0 + s * 0.22f, cx + s * 0.12f, y0 + s * 0.04f)
            lineTo(cx + s * 0.20f, y0 + s * 0.04f)
            quadTo(cx + s * 0.21f, y0 + s * 0.24f, cx + s * 0.25f, y0 + s * 0.32f)
            lineTo(cx + s * 0.26f, y0 + s * 0.69f)
            lineTo(cx - s * 0.26f, y0 + s * 0.69f)
            lineTo(cx - s * 0.25f, y0 + s * 0.32f)
            quadTo(cx - s * 0.21f, y0 + s * 0.24f, cx - s * 0.20f, y0 + s * 0.04f)
            close()
        }
        fillWithShadow(canvas, body, item.primaryColor, s)

        val seam = detailStrokePaint(item.accentColor, s, 0.022f)
        canvas.drawLine(cx - s * 0.24f, y0 + s * 0.62f, cx + s * 0.24f, y0 + s * 0.62f, seam)
    }

    // -------------------------------------------------------------------------
    // BOTTOMS
    // -------------------------------------------------------------------------

    private fun drawPants(
        canvas: Canvas,
        cx: Float,
        topY: Float,
        s: Float,
        item: ClothingItemType,
        isThermal: Boolean
    ) {
        val y0 = topY + s * 0.18f
        val pants = Path().apply {
            moveTo(cx - s * 0.24f, y0)
            lineTo(cx + s * 0.24f, y0)
            lineTo(cx + s * 0.29f, y0 + s * 0.77f)
            lineTo(cx + s * 0.07f, y0 + s * 0.77f)
            lineTo(cx + s * 0.01f, y0 + s * 0.25f)
            lineTo(cx - s * 0.01f, y0 + s * 0.25f)
            lineTo(cx - s * 0.07f, y0 + s * 0.77f)
            lineTo(cx - s * 0.29f, y0 + s * 0.77f)
            close()
        }
        fillWithShadow(canvas, pants, item.primaryColor, s)

        // Waistband stripe, fly seam, and pocket arcs (matches reference jeans!)
        val seam = detailStrokePaint(item.accentColor, s, 0.026f)
        canvas.drawLine(cx - s * 0.24f, y0 + s * 0.07f, cx + s * 0.24f, y0 + s * 0.07f, seam)
        canvas.drawLine(cx, y0 + s * 0.07f, cx, y0 + s * 0.21f, seam)

        val pocket = detailStrokePaint(item.accentColor, s, 0.020f)
        val leftPocket = Path().apply {
            moveTo(cx - s * 0.23f, y0 + s * 0.16f)
            quadTo(cx - s * 0.14f, y0 + s * 0.16f, cx - s * 0.12f, y0 + s * 0.08f)
        }
        val rightPocket = Path().apply {
            moveTo(cx + s * 0.23f, y0 + s * 0.16f)
            quadTo(cx + s * 0.14f, y0 + s * 0.16f, cx + s * 0.12f, y0 + s * 0.08f)
        }
        canvas.drawPath(leftPocket, pocket)
        canvas.drawPath(rightPocket, pocket)

        if (isThermal) {
            // Insulated knee panels
            canvas.drawLine(cx - s * 0.24f, y0 + s * 0.45f, cx - s * 0.07f, y0 + s * 0.45f, pocket)
            canvas.drawLine(cx + s * 0.07f, y0 + s * 0.45f, cx + s * 0.24f, y0 + s * 0.45f, pocket)
        }
    }

    private fun drawShorts(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.20f
        val shorts = Path().apply {
            moveTo(cx - s * 0.27f, y0)
            lineTo(cx + s * 0.27f, y0)
            lineTo(cx + s * 0.32f, y0 + s * 0.44f)
            lineTo(cx + s * 0.05f, y0 + s * 0.44f)
            lineTo(cx, y0 + s * 0.24f)
            lineTo(cx - s * 0.05f, y0 + s * 0.44f)
            lineTo(cx - s * 0.32f, y0 + s * 0.44f)
            close()
        }
        fillWithShadow(canvas, shorts, item.primaryColor, s)

        val seam = detailStrokePaint(item.accentColor, s, 0.025f)
        canvas.drawLine(cx - s * 0.27f, y0 + s * 0.07f, cx + s * 0.27f, y0 + s * 0.07f, seam)
        canvas.drawLine(cx, y0 + s * 0.07f, cx, y0 + s * 0.21f, seam)
        canvas.drawLine(cx - s * 0.31f, y0 + s * 0.38f, cx - s * 0.06f, y0 + s * 0.38f, seam)
        canvas.drawLine(cx + s * 0.06f, y0 + s * 0.38f, cx + s * 0.31f, y0 + s * 0.38f, seam)
    }

    // -------------------------------------------------------------------------
    // FOOTWEAR
    // -------------------------------------------------------------------------

    private fun drawRainBoot(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val left = cx - s * 0.34f
        val shaftTop = topY + s * 0.36f
        val bootBottom = topY + s * 0.87f

        val boot = Path().apply {
            moveTo(left, shaftTop)
            lineTo(left + s * 0.36f, shaftTop)
            lineTo(left + s * 0.36f, topY + s * 0.62f)
            // Curved instep to rounded toe box
            quadTo(left + s * 0.68f, topY + s * 0.65f, left + s * 0.72f, topY + s * 0.78f)
            lineTo(left + s * 0.72f, bootBottom)
            lineTo(left, bootBottom)
            close()
        }
        fillWithShadow(canvas, boot, item.primaryColor, s)

        // Subtle gloss highlight on shin
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lighten(item.primaryColor, 0.32f)
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.032f).coerceAtLeast(2.5f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(left + s * 0.09f, shaftTop + s * 0.13f, left + s * 0.09f, bootBottom - s * 0.13f, gloss)

        // Signature top cuff band & rubber sole stripe (matches reference rain boot!)
        val trim = detailStrokePaint(item.accentColor, s, 0.028f)
        canvas.drawLine(left + s * 0.02f, shaftTop + s * 0.075f, left + s * 0.34f, shaftTop + s * 0.075f, trim)
        canvas.drawLine(left + s * 0.01f, bootBottom - s * 0.065f, left + s * 0.71f, bootBottom - s * 0.065f, trim)
    }

    private fun drawSnowBoot(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val left = cx - s * 0.34f
        val shaftTop = topY + s * 0.36f
        val bootBottom = topY + s * 0.87f

        val boot = Path().apply {
            moveTo(left, shaftTop + s * 0.06f)
            lineTo(left + s * 0.37f, shaftTop + s * 0.06f)
            lineTo(left + s * 0.37f, topY + s * 0.60f)
            quadTo(left + s * 0.70f, topY + s * 0.64f, left + s * 0.73f, topY + s * 0.78f)
            lineTo(left + s * 0.73f, bootBottom)
            lineTo(left, bootBottom)
            close()
        }
        fillWithShadow(canvas, boot, item.primaryColor, s)

        // Fluffy cream shearling cuff at the top
        val fluffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFF4E2")
        }
        canvas.drawRoundRect(
            RectF(left - s * 0.03f, shaftTop - s * 0.02f, left + s * 0.40f, shaftTop + s * 0.12f),
            s * 0.06f, s * 0.06f, fluffPaint
        )

        // Dark winter sole & crisscross laces
        val sole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.accentColor }
        canvas.drawRoundRect(
            RectF(left, bootBottom - s * 0.08f, left + s * 0.73f, bootBottom),
            s * 0.03f, s * 0.03f, sole
        )
        val lace = detailStrokePaint(Color.parseColor("#FFF4E2"), s, 0.022f)
        canvas.drawLine(left + s * 0.28f, shaftTop + s * 0.19f, left + s * 0.37f, shaftTop + s * 0.24f, lace)
        canvas.drawLine(left + s * 0.28f, shaftTop + s * 0.28f, left + s * 0.37f, shaftTop + s * 0.33f, lace)
    }

    private fun drawSneaker(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val left = cx - s * 0.37f
        val top = topY + s * 0.42f
        val bottom = topY + s * 0.84f

        val shoe = Path().apply {
            moveTo(left + s * 0.04f, top + s * 0.04f)
            lineTo(left + s * 0.26f, top + s * 0.04f)
            quadTo(left + s * 0.38f, top + s * 0.18f, left + s * 0.56f, top + s * 0.19f)
            quadTo(left + s * 0.74f, top + s * 0.22f, left + s * 0.75f, bottom - s * 0.06f)
            lineTo(left + s * 0.75f, bottom)
            lineTo(left, bottom)
            lineTo(left, top + s * 0.12f)
            close()
        }
        fillWithShadow(canvas, shoe, item.primaryColor, s)

        // Coral storybook side stripe & sole line
        val accent = detailStrokePaint(item.accentColor, s, 0.032f)
        canvas.drawLine(left + s * 0.14f, bottom - s * 0.10f, left + s * 0.38f, top + s * 0.20f, accent)
        canvas.drawLine(left + s * 0.25f, bottom - s * 0.10f, left + s * 0.46f, top + s * 0.22f, accent)
        val sole = detailStrokePaint(Color.parseColor("#D5C9B6"), s, 0.028f)
        canvas.drawLine(left + s * 0.01f, bottom - s * 0.06f, left + s * 0.74f, bottom - s * 0.06f, sole)
    }

    private fun drawSandal(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val left = cx - s * 0.36f
        val y = topY + s * 0.52f
        val bottom = topY + s * 0.84f

        // Sole silhouette
        val solePath = Path().apply {
            addRoundRect(
                RectF(left, bottom - s * 0.11f, left + s * 0.72f, bottom),
                s * 0.06f, s * 0.06f,
                Path.Direction.CW
            )
        }
        fillWithShadow(canvas, solePath, item.accentColor, s)

        // Warm tan leather crossed straps
        val strap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.primaryColor
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.075f).coerceAtLeast(5f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(left + s * 0.14f, bottom - s * 0.09f, left + s * 0.34f, y + s * 0.04f, strap)
        canvas.drawLine(left + s * 0.44f, bottom - s * 0.09f, left + s * 0.26f, y + s * 0.04f, strap)
        canvas.drawLine(left + s * 0.56f, bottom - s * 0.09f, left + s * 0.46f, y + s * 0.12f, strap)
    }

    // -------------------------------------------------------------------------
    // ACCESSORIES
    // -------------------------------------------------------------------------

    private fun drawUmbrella(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val canopyTop = topY + s * 0.21f
        val canopyBottom = topY + s * 0.57f
        val halfW = s * 0.43f

        // White J-handle & silver center shaft (drawn first so canopy sits over top)
        val shaftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = HANGER_LIGHT
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.044f).coerceIn(3.5f, 6.0f)
            strokeCap = Paint.Cap.ROUND
        }
        val handleBottom = topY + s * 0.87f
        val jRadius = s * 0.085f
        val shaftPath = Path().apply {
            moveTo(cx, canopyTop - s * 0.04f)
            lineTo(cx, handleBottom - jRadius)
            arcTo(
                RectF(cx - jRadius * 2f, handleBottom - jRadius * 2f, cx, handleBottom),
                0f, 175f, false
            )
        }
        canvas.drawPath(shaftPath, shaftPaint)

        // Scalloped coral storybook umbrella dome (matches reference umbrella!)
        val dome = Path().apply {
            moveTo(cx - halfW, canopyBottom)
            quadTo(cx - halfW * 0.82f, canopyTop, cx, canopyTop)
            quadTo(cx + halfW * 0.82f, canopyTop, cx + halfW, canopyBottom)
            // 3 crisp scalloped bottom arches
            val archW = (halfW * 2f) / 3f
            quadTo(cx + halfW - archW * 0.5f, canopyBottom - s * 0.09f, cx + halfW - archW, canopyBottom)
            quadTo(cx, canopyBottom - s * 0.09f, cx - halfW + archW, canopyBottom)
            quadTo(cx - halfW + archW * 0.5f, canopyBottom - s * 0.09f, cx - halfW, canopyBottom)
            close()
        }
        fillWithShadow(canvas, dome, item.primaryColor, s)

        // Curved umbrella rib lines
        val rib = detailStrokePaint(item.accentColor, s, 0.022f)
        val leftRib = Path().apply {
            moveTo(cx, canopyTop)
            quadTo(cx - halfW * 0.34f, canopyTop + s * 0.14f, cx - halfW + (halfW * 2f / 3f), canopyBottom)
        }
        val rightRib = Path().apply {
            moveTo(cx, canopyTop)
            quadTo(cx + halfW * 0.34f, canopyTop + s * 0.14f, cx + halfW - (halfW * 2f / 3f), canopyBottom)
        }
        canvas.drawPath(leftRib, rib)
        canvas.drawPath(rightRib, rib)
    }

    private fun drawBeanie(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val top = topY + s * 0.28f
        val pomR = s * 0.09f

        // Yarn pom-pom
        val pomPath = Path().apply {
            addCircle(cx, top, pomR, Path.Direction.CW)
        }
        fillWithShadow(canvas, pomPath, lighten(item.primaryColor, 0.24f), s)

        // Knitted crown
        val crown = Path().apply {
            moveTo(cx - s * 0.31f, top + s * 0.38f)
            quadTo(cx - s * 0.30f, top + s * 0.04f, cx, top + s * 0.04f)
            quadTo(cx + s * 0.30f, top + s * 0.04f, cx + s * 0.31f, top + s * 0.38f)
            close()
        }
        fillWithShadow(canvas, crown, item.primaryColor, s)

        // Ribbed knit arcs
        val rib = detailStrokePaint(item.accentColor, s, 0.022f)
        canvas.drawLine(cx, top + s * 0.08f, cx, top + s * 0.36f, rib)
        canvas.drawLine(cx - s * 0.13f, top + s * 0.11f, cx - s * 0.16f, top + s * 0.36f, rib)
        canvas.drawLine(cx + s * 0.13f, top + s * 0.11f, cx + s * 0.16f, top + s * 0.36f, rib)

        // Folded cuff brim
        val cuff = Path().apply {
            addRoundRect(
                RectF(cx - s * 0.35f, top + s * 0.35f, cx + s * 0.35f, top + s * 0.52f),
                s * 0.06f, s * 0.06f, Path.Direction.CW
            )
        }
        fillWithShadow(canvas, cuff, darken(item.primaryColor, 0.90f), s)
    }

    private fun drawScarf(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.20f
        // Two draped ends hanging from the hanger bar
        val leftTail = Path().apply {
            addRoundRect(
                RectF(cx - s * 0.21f, y0, cx - s * 0.01f, y0 + s * 0.62f),
                s * 0.05f, s * 0.05f, Path.Direction.CW
            )
        }
        val rightTail = Path().apply {
            addRoundRect(
                RectF(cx + s * 0.01f, y0, cx + s * 0.22f, y0 + s * 0.54f),
                s * 0.05f, s * 0.05f, Path.Direction.CW
            )
        }
        fillWithShadow(canvas, rightTail, darken(item.primaryColor, 0.90f), s)
        fillWithShadow(canvas, leftTail, item.primaryColor, s)

        // Cream knit stripes
        val stripe = detailStrokePaint(Color.parseColor("#FFF0D8"), s, 0.030f)
        canvas.drawLine(cx - s * 0.20f, y0 + s * 0.24f, cx - s * 0.02f, y0 + s * 0.24f, stripe)
        canvas.drawLine(cx - s * 0.20f, y0 + s * 0.44f, cx - s * 0.02f, y0 + s * 0.44f, stripe)
        canvas.drawLine(cx + s * 0.02f, y0 + s * 0.32f, cx + s * 0.21f, y0 + s * 0.32f, stripe)

        // Fringe tassels
        val fringe = detailStrokePaint(item.accentColor, s, 0.020f)
        for (i in 0..3) {
            val fx = cx - s * 0.18f + i * s * 0.05f
            canvas.drawLine(fx, y0 + s * 0.62f, fx, y0 + s * 0.69f, fringe)
        }
    }

    private fun drawGloves(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val y0 = topY + s * 0.32f
        fun drawMitten(mx: Float, flip: Float) {
            val path = Path().apply {
                addRoundRect(
                    RectF(mx - s * 0.12f, y0 + s * 0.08f, mx + s * 0.12f, y0 + s * 0.46f),
                    s * 0.11f, s * 0.11f, Path.Direction.CW
                )
            }
            fillWithShadow(canvas, path, item.primaryColor, s)
            // Thumb
            val thumb = Path().apply {
                addRoundRect(
                    RectF(
                        mx + flip * s * 0.04f, y0 + s * 0.22f,
                        mx + flip * s * 0.19f, y0 + s * 0.34f
                    ),
                    s * 0.05f, s * 0.05f, Path.Direction.CW
                )
            }
            fillWithShadow(canvas, thumb, item.primaryColor, s)
            // Ribbed cuff
            val cuff = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.accentColor }
            canvas.drawRoundRect(
                RectF(mx - s * 0.13f, y0 + s * 0.05f, mx + s * 0.13f, y0 + s * 0.15f),
                s * 0.04f, s * 0.04f, cuff
            )
        }
        drawMitten(cx - s * 0.15f, -1f)
        drawMitten(cx + s * 0.15f, 1f)
    }

    private fun drawSunHat(canvas: Canvas, cx: Float, topY: Float, s: Float, item: ClothingItemType) {
        val cy = topY + s * 0.54f
        // Wide straw brim hanging vertically facing forward
        val brim = Path().apply {
            addOval(RectF(cx - s * 0.41f, cy - s * 0.28f, cx + s * 0.41f, cy + s * 0.28f), Path.Direction.CW)
        }
        fillWithShadow(canvas, brim, item.primaryColor, s)

        // Ribbon ring
        val ribbon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.accentColor
            style = Paint.Style.FILL
        }
        canvas.drawOval(RectF(cx - s * 0.23f, cy - s * 0.16f, cx + s * 0.23f, cy + s * 0.16f), ribbon)

        // Woven crown center
        val crown = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lighten(item.primaryColor, 0.14f)
            style = Paint.Style.FILL
        }
        canvas.drawOval(RectF(cx - s * 0.18f, cy - s * 0.12f, cx + s * 0.18f, cy + s * 0.12f), crown)
    }
}
