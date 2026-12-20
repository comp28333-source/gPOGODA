package com.blik.gpogoda

import android.content.Context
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object RealisticWeatherDrawer {

    fun drawIconBitmap(
        context: Context,
        code: Int,
        isDay: Int,
        dpWidth: Float,
        dpHeight: Float = dpWidth * 0.72f
    ): Bitmap {
        val deviceDensity = context.resources.displayMetrics.density
        val renderDensity = minOf(deviceDensity, 2.2f)
        val wPx = (dpWidth * renderDensity).roundToInt().coerceIn(36, 300)
        val hPx = (dpHeight * renderDensity).roundToInt().coerceIn(28, 240)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        bmp.density = (160f * renderDensity).roundToInt()

        val c = Canvas(bmp)
        val w = wPx.toFloat()
        val h = hPx.toFloat()

        when (code) {
            0 -> {
                if (isDay == 1) drawSun(c, w * 0.50f, h * 0.50f, h * 0.35f)
                else drawMoon(c, w * 0.50f, h * 0.50f, h * 0.35f, h)
            }
            1, 2 -> {
                if (isDay == 1) drawSun(c, w * 0.55f, h * 0.36f, h * 0.27f)
                else drawMoon(c, w * 0.56f, h * 0.35f, h * 0.24f, h)
                drawCloud(c, w * 0.48f, h * 0.56f, w * 0.78f, h * 0.62f, dark = false, misty = false)
            }
            3 -> {
                drawCloud(c, w * 0.56f, h * 0.42f, w * 0.62f, h * 0.52f, dark = true, misty = false)
                drawCloud(c, w * 0.45f, h * 0.56f, w * 0.80f, h * 0.66f, dark = false, misty = false)
            }
            45, 48 -> {
                drawCloud(c, w * 0.50f, h * 0.44f, w * 0.82f, h * 0.58f, dark = false, misty = true)
                drawMistLines(c, w, h)
            }
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> {
                drawCloud(c, w * 0.50f, h * 0.38f, w * 0.80f, h * 0.56f, dark = true, misty = false)
                drawRainDrops(c, w, h, heavy = (code == 65 || code == 81 || code == 82))
            }
            71, 73, 75, 77, 85, 86 -> {
                drawCloud(c, w * 0.50f, h * 0.38f, w * 0.80f, h * 0.56f, dark = false, misty = false)
                drawSnowFlakes(c, w, h)
            }
            95, 96, 99 -> {
                drawCloud(c, w * 0.50f, h * 0.36f, w * 0.80f, h * 0.54f, dark = true, misty = false)
                drawLightning(c, w, h)
                drawRainDrops(c, w, h, heavy = false)
            }
            else -> {
                drawSun(c, w * 0.55f, h * 0.36f, h * 0.26f)
                drawCloud(c, w * 0.48f, h * 0.56f, w * 0.76f, h * 0.62f, dark = false, misty = false)
            }
        }
        return bmp
    }

    private fun drawSun(c: Canvas, cx: Float, cy: Float, r: Float) {
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.85f,
                intArrayOf(
                    Color.argb(200, 255, 224, 102),
                    Color.argb(105, 245, 158, 11),
                    Color.argb(0, 245, 158, 11)
                ),
                floatArrayOf(0.22f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 1.85f, glowPaint)

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.26f, cy - r * 0.26f, r * 1.25f,
                intArrayOf(
                    Color.parseColor("#FFFBEB"),
                    Color.parseColor("#FDE047"),
                    Color.parseColor("#F59E0B"),
                    Color.parseColor("#D97706")
                ),
                floatArrayOf(0f, 0.34f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r, sunPaint)

        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy - r, cx, cy + r * 0.08f,
                Color.argb(145, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        c.drawOval(
            RectF(cx - r * 0.66f, cy - r * 0.84f, cx + r * 0.66f, cy - r * 0.06f),
            glossPaint
        )
    }

    private fun drawMoon(c: Canvas, cx: Float, cy: Float, r: Float, h: Float) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.8f,
                intArrayOf(Color.argb(125, 254, 243, 199), Color.argb(0, 254, 243, 199)),
                floatArrayOf(0.2f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 1.8f, glow)

        val moonLayer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val cutLayer = Path().apply { addCircle(cx + r * 0.42f, cy - r * 0.25f, r * 0.86f, Path.Direction.CW) }
        moonLayer.op(cutLayer, Path.Op.DIFFERENCE)

        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#FEF9C3"),
                Color.parseColor("#EAB308"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(moonLayer, moonPaint)

        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF9C3") }
        c.drawCircle(cx + r * 0.85f, cy - r * 0.55f, h * 0.028f, starPaint)
        c.drawCircle(cx - r * 0.95f, cy + r * 0.65f, h * 0.022f, starPaint)
    }

    private fun drawCloud(
        c: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        dark: Boolean,
        misty: Boolean
    ) {
        val left = cx - w * 0.5f
        val bottom = cy + h * 0.42f

        if (!misty) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(105, 8, 12, 22)
                maskFilter = BlurMaskFilter((h * 0.06f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            c.drawOval(
                RectF(left + w * 0.08f, bottom - h * 0.14f, left + w * 0.92f, bottom + h * 0.14f),
                shadowPaint
            )
        }

        val topColor = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#FFFFFF")
        val midColor = if (dark) Color.parseColor("#64748B") else Color.parseColor("#E2E8F0")
        val botColor = if (dark) Color.parseColor("#334155") else Color.parseColor("#94A3B8")

        val puffs = arrayOf(
            floatArrayOf(0.24f, -0.22f, 0.20f),
            floatArrayOf(0.46f, -0.38f, 0.27f),
            floatArrayOf(0.69f, -0.24f, 0.22f),
            floatArrayOf(0.83f, -0.07f, 0.15f),
            floatArrayOf(0.15f, -0.06f, 0.15f)
        )

        val cloudPath = Path()
        for (p in puffs) {
            cloudPath.addCircle(left + w * p[0], bottom + h * p[1], w * p[2], Path.Direction.CW)
        }
        cloudPath.addRoundRect(
            RectF(left + w * 0.06f, bottom - h * 0.34f, left + w * 0.94f, bottom + h * 0.04f),
            h * 0.24f, h * 0.24f, Path.Direction.CW
        )

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, bottom - h * 0.92f, cx, bottom + h * 0.06f,
                intArrayOf(topColor, midColor, botColor),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            if (misty) {
                alpha = 215
                maskFilter = BlurMaskFilter((h * 0.07f).coerceAtLeast(2.5f), BlurMaskFilter.Blur.NORMAL)
            } else {
                maskFilter = BlurMaskFilter((h * 0.015f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
        }
        c.drawPath(cloudPath, bodyPaint)

        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val hAlpha = if (dark) 115 else 210
            shader = RadialGradient(
                left + w * 0.44f, bottom - h * 0.54f, w * 0.30f,
                Color.argb(hAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
            if (misty) {
                maskFilter = BlurMaskFilter((h * 0.05f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
        }
        c.drawCircle(left + w * 0.44f, bottom - h * 0.40f, w * 0.25f, highlightPaint)
    }

    private fun drawMistLines(c: Canvas, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 226, 232, 240)
            strokeWidth = (h * 0.055f).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter((h * 0.03f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawLine(w * 0.18f, h * 0.76f, w * 0.82f, h * 0.76f, p)
        c.drawLine(w * 0.25f, h * 0.88f, w * 0.75f, h * 0.88f, p)
    }

    private fun drawRainDrops(c: Canvas, w: Float, h: Float, heavy: Boolean) {
        val xs = if (heavy) floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f) else floatArrayOf(0.29f, 0.50f, 0.70f)
        val ys = if (heavy) floatArrayOf(0.75f, 0.83f, 0.75f, 0.83f) else floatArrayOf(0.77f, 0.84f, 0.77f)

        for (i in xs.indices) {
            val dx = w * xs[i]
            val dy = h * ys[i]
            val r = h * 0.052f
            val drop = Path().apply {
                moveTo(dx, dy - r * 1.8f)
                cubicTo(dx - r * 1.3f, dy, dx - r * 1.1f, dy + r * 1.3f, dx, dy + r * 1.35f)
                cubicTo(dx + r * 1.1f, dy + r * 1.3f, dx + r * 1.3f, dy, dx, dy - r * 1.8f)
                close()
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    dx - r, dy - r, dx + r, dy + r,
                    Color.parseColor("#BAE6FD"),
                    Color.parseColor("#2563EB"),
                    Shader.TileMode.CLAMP
                )
            }
            c.drawPath(drop, p)
        }
    }

    private fun drawSnowFlakes(c: Canvas, w: Float, h: Float) {
        val pts = arrayOf(
            floatArrayOf(0.30f, 0.78f),
            floatArrayOf(0.50f, 0.85f),
            floatArrayOf(0.70f, 0.78f)
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            strokeWidth = (h * 0.032f).coerceAtLeast(1.5f)
            strokeCap = Paint.Cap.ROUND
        }
        val r = h * 0.058f
        for (pt in pts) {
            val fx = w * pt[0]
            val fy = h * pt[1]
            for (k in 0 until 3) {
                val a = Math.toRadians(k * 60.0)
                val dx = (cos(a) * r).toFloat()
                val dy = (sin(a) * r).toFloat()
                c.drawLine(fx - dx, fy - dy, fx + dx, fy + dy, p)
            }
        }
    }

    private fun drawLightning(c: Canvas, w: Float, h: Float) {
        val bolt = Path().apply {
            moveTo(w * 0.54f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.76f)
            lineTo(w * 0.50f, h * 0.76f)
            lineTo(w * 0.44f, h * 0.96f)
            lineTo(w * 0.64f, h * 0.69f)
            lineTo(w * 0.53f, h * 0.69f)
            close()
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 250, 204, 21)
            maskFilter = BlurMaskFilter((h * 0.035f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(bolt, glow)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                w * 0.45f, h * 0.54f, w * 0.58f, h * 0.96f,
                Color.parseColor("#FEF9C3"),
                Color.parseColor("#F59E0B"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(bolt, fill)
    }
}
