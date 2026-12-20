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

    fun drawIconBitmap(context: Context, code: Int, isDay: Int, dpSize: Float): Bitmap {
        val deviceDensity = context.resources.displayMetrics.density
        val renderDensity = minOf(deviceDensity, 2.2f)
        val size = (dpSize * renderDensity).roundToInt().coerceIn(36, 300)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.density = (160f * renderDensity).roundToInt()

        val c = Canvas(bmp)
        val s = size.toFloat()

        when (code) {
            0 -> {
                if (isDay == 1) drawSun(c, s * 0.50f, s * 0.50f, s * 0.27f, s)
                else drawMoon(c, s * 0.50f, s * 0.50f, s * 0.27f, s)
            }
            1, 2 -> {
                if (isDay == 1) drawSun(c, s * 0.54f, s * 0.36f, s * 0.23f, s)
                else drawMoon(c, s * 0.56f, s * 0.35f, s * 0.20f, s)
                drawCloud(c, s * 0.48f, s * 0.62f, 0.84f, dark = false, misty = false, s = s)
            }
            3 -> {
                drawCloud(c, s * 0.57f, s * 0.44f, 0.66f, dark = true, misty = false, s = s)
                drawCloud(c, s * 0.45f, s * 0.58f, 0.86f, dark = false, misty = false, s = s)
            }
            45, 48 -> {
                drawCloud(c, s * 0.50f, s * 0.48f, 0.86f, dark = false, misty = true, s = s)
                drawMistLines(c, s)
            }
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> {
                drawCloud(c, s * 0.50f, s * 0.44f, 0.84f, dark = true, misty = false, s = s)
                drawRainDrops(c, s, heavy = (code == 65 || code == 81 || code == 82))
            }
            71, 73, 75, 77, 85, 86 -> {
                drawCloud(c, s * 0.50f, s * 0.44f, 0.84f, dark = false, misty = false, s = s)
                drawSnowFlakes(c, s)
            }
            95, 96, 99 -> {
                drawCloud(c, s * 0.50f, s * 0.41f, 0.84f, dark = true, misty = false, s = s)
                drawLightning(c, s)
                drawRainDrops(c, s, heavy = false)
            }
            else -> {
                drawSun(c, s * 0.54f, s * 0.36f, s * 0.22f, s)
                drawCloud(c, s * 0.48f, s * 0.62f, 0.82f, dark = false, misty = false, s = s)
            }
        }
        return bmp
    }

    private fun drawSun(c: Canvas, cx: Float, cy: Float, r: Float, s: Float) {
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 2.0f,
                intArrayOf(
                    Color.argb(200, 255, 224, 102),
                    Color.argb(105, 245, 158, 11),
                    Color.argb(0, 245, 158, 11)
                ),
                floatArrayOf(0.22f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 2.0f, glowPaint)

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

    private fun drawMoon(c: Canvas, cx: Float, cy: Float, r: Float, s: Float) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.85f,
                intArrayOf(Color.argb(125, 254, 243, 199), Color.argb(0, 254, 243, 199)),
                floatArrayOf(0.2f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 1.85f, glow)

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
        c.drawCircle(cx + r * 0.85f, cy - r * 0.55f, s * 0.024f, starPaint)
        c.drawCircle(cx - r * 0.95f, cy + r * 0.65f, s * 0.018f, starPaint)
    }

    private fun drawCloud(
        c: Canvas,
        cx: Float,
        cy: Float,
        scale: Float,
        dark: Boolean,
        misty: Boolean,
        s: Float
    ) {
        val w = s * 0.82f * scale
        val h = s * 0.44f * scale
        val left = cx - w * 0.5f
        val bottom = cy + h * 0.44f

        if (!misty) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, 8, 12, 22)
                maskFilter = BlurMaskFilter((s * 0.042f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            c.drawOval(
                RectF(left + w * 0.08f, bottom - h * 0.14f, left + w * 0.92f, bottom + h * 0.18f),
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
                maskFilter = BlurMaskFilter((s * 0.048f).coerceAtLeast(3f), BlurMaskFilter.Blur.NORMAL)
            } else {
                maskFilter = BlurMaskFilter((s * 0.010f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
        }
        c.drawPath(cloudPath, bodyPaint)

        // Объёмные световые блики на верхних клубах
        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val hAlpha = if (dark) 115 else 210
            shader = RadialGradient(
                left + w * 0.44f, bottom - h * 0.56f, w * 0.30f,
                Color.argb(hAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
            if (misty) {
                maskFilter = BlurMaskFilter((s * 0.035f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
        }
        c.drawCircle(left + w * 0.44f, bottom - h * 0.42f, w * 0.26f, highlightPaint)
    }

    private fun drawMistLines(c: Canvas, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 226, 232, 240)
            strokeWidth = (s * 0.042f).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter((s * 0.025f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawLine(s * 0.18f, s * 0.68f, s * 0.82f, s * 0.68f, p)
        c.drawLine(s * 0.25f, s * 0.78f, s * 0.75f, s * 0.78f, p)
    }

    private fun drawRainDrops(c: Canvas, s: Float, heavy: Boolean) {
        val xs = if (heavy) floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f) else floatArrayOf(0.29f, 0.50f, 0.70f)
        val ys = if (heavy) floatArrayOf(0.69f, 0.76f, 0.69f, 0.76f) else floatArrayOf(0.71f, 0.77f, 0.71f)

        for (i in xs.indices) {
            val dx = s * xs[i]
            val dy = s * ys[i]
            val r = s * 0.042f
            val drop = Path().apply {
                moveTo(dx, dy - r * 1.9f)
                cubicTo(dx - r * 1.3f, dy, dx - r * 1.1f, dy + r * 1.35f, dx, dy + r * 1.4f)
                cubicTo(dx + r * 1.1f, dy + r * 1.35f, dx + r * 1.3f, dy, dx, dy - r * 1.9f)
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

    private fun drawSnowFlakes(c: Canvas, s: Float) {
        val pts = arrayOf(
            floatArrayOf(0.30f, 0.73f),
            floatArrayOf(0.50f, 0.79f),
            floatArrayOf(0.70f, 0.73f)
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0F2FE")
            strokeWidth = (s * 0.025f).coerceAtLeast(1.5f)
            strokeCap = Paint.Cap.ROUND
        }
        val r = s * 0.048f
        for (pt in pts) {
            val fx = s * pt[0]
            val fy = s * pt[1]
            for (k in 0 until 3) {
                val a = Math.toRadians(k * 60.0)
                val dx = (cos(a) * r).toFloat()
                val dy = (sin(a) * r).toFloat()
                c.drawLine(fx - dx, fy - dy, fx + dx, fy + dy, p)
            }
        }
    }

    private fun drawLightning(c: Canvas, s: Float) {
        val bolt = Path().apply {
            moveTo(s * 0.54f, s * 0.54f)
            lineTo(s * 0.40f, s * 0.73f)
            lineTo(s * 0.50f, s * 0.73f)
            lineTo(s * 0.44f, s * 0.90f)
            lineTo(s * 0.64f, s * 0.67f)
            lineTo(s * 0.53f, s * 0.67f)
            close()
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 250, 204, 21)
            maskFilter = BlurMaskFilter((s * 0.03f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(bolt, glow)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                s * 0.45f, s * 0.54f, s * 0.58f, s * 0.90f,
                Color.parseColor("#FEF9C3"),
                Color.parseColor("#F59E0B"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(bolt, fill)
    }
}
