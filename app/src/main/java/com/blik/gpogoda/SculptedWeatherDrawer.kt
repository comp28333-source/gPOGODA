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

object SculptedWeatherDrawer {

    fun drawIconBitmap(
        context: Context,
        code: Int,
        isDay: Int,
        dpWidth: Float,
        dpHeight: Float = dpWidth * 0.72f
    ): Bitmap {
        val deviceDensity = context.resources.displayMetrics.density
        val renderDensity = minOf(deviceDensity, 2.2f)
        val wPx = (dpWidth * renderDensity).roundToInt().coerceIn(40, 320)
        val hPx = (dpHeight * renderDensity).roundToInt().coerceIn(32, 260)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        bmp.density = (160f * renderDensity).roundToInt()

        val c = Canvas(bmp)
        val w = wPx.toFloat()
        val h = hPx.toFloat()

        when (code) {
            0 -> {
                if (isDay == 1) drawRealSun(c, w * 0.50f, h * 0.50f, h * 0.30f)
                else drawSculptedMoon(c, w * 0.50f, h * 0.50f, h * 0.33f, h)
            }
            1, 2 -> {
                if (isDay == 1) drawRealSun(c, w * 0.32f, h * 0.32f, h * 0.21f)
                else drawSculptedMoon(c, w * 0.32f, h * 0.32f, h * 0.22f, h)
                drawBumpyCloud(c, w * 0.54f, h * 0.58f, w * 0.76f, h * 0.62f, dark = false, misty = false)
            }
            3 -> {
                drawBumpyCloud(c, w * 0.58f, h * 0.42f, w * 0.62f, h * 0.50f, dark = true, misty = false)
                drawBumpyCloud(c, w * 0.44f, h * 0.58f, w * 0.78f, h * 0.64f, dark = true, misty = false)
            }
            45, 48 -> {
                drawBumpyCloud(c, w * 0.50f, h * 0.44f, w * 0.80f, h * 0.56f, dark = false, misty = true)
                drawMistBanks(c, w, h)
            }
            51, 53, 55 -> {
                drawBumpyCloud(c, w * 0.50f, h * 0.38f, w * 0.78f, h * 0.56f, dark = true, misty = false)
                drawGlassyDrops(c, w, h, count = 2)
            }
            56, 57, 66, 67 -> {
                drawBumpyCloud(c, w * 0.46f, h * 0.38f, w * 0.74f, h * 0.54f, dark = true, misty = false)
                drawSculptedSnowflake(c, w * 0.72f, h * 0.72f, h * 0.17f)
                drawGlassyDrops(c, w * 0.85f, h, count = 2)
            }
            61, 63, 65, 80, 81, 82 -> {
                val heavy = (code == 65 || code == 81 || code == 82)
                drawBumpyCloud(c, w * 0.50f, h * 0.37f, w * 0.80f, h * 0.55f, dark = true, misty = false)
                drawGlassyDrops(c, w, h, count = if (heavy) 4 else 3)
            }
            71, 73, 75, 77, 85, 86 -> {
                val heavy = (code == 75 || code == 86)
                drawBumpyCloud(c, w * 0.50f, h * 0.38f, w * 0.80f, h * 0.56f, dark = false, misty = false)
                drawSculptedSnowflake(c, w * 0.30f, h * 0.76f, h * 0.14f)
                drawSculptedSnowflake(c, w * 0.52f, h * 0.81f, h * 0.16f)
                drawSculptedSnowflake(c, w * 0.73f, h * 0.75f, h * 0.14f)
                if (heavy) drawSculptedSnowflake(c, w * 0.65f, h * 0.58f, h * 0.11f)
            }
            95, 96, 99 -> {
                drawBumpyCloud(c, w * 0.48f, h * 0.37f, w * 0.78f, h * 0.55f, dark = true, misty = false)
                drawSculptedBolt(c, w * 0.66f, h * 0.56f, h * 0.40f)
                drawGlassyDrops(c, w * 0.82f, h, count = 3)
            }
            else -> {
                drawRealSun(c, w * 0.32f, h * 0.32f, h * 0.21f)
                drawBumpyCloud(c, w * 0.54f, h * 0.58f, w * 0.76f, h * 0.62f, dark = false, misty = false)
            }
        }
        return bmp
    }

    /**
     * Реальное сияющее Солнце:
     * мягкая солнечная корона, естественные лучи и фотосфера с потемнением к краю
     */
    private fun drawRealSun(c: Canvas, cx: Float, cy: Float, r: Float) {
        // Внешняя тёплая корона
        val corona = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 2.15f,
                intArrayOf(
                    Color.argb(215, 255, 243, 176),
                    Color.argb(120, 251, 191, 36),
                    Color.argb(45, 234, 88, 12),
                    Color.argb(0, 234, 88, 12)
                ),
                floatArrayOf(0.18f, 0.45f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 2.15f, corona)

        // Естественные тонкие лучи сияния
        val rayCount = 12
        for (i in 0 until rayCount) {
            val ang = Math.toRadians(i * (360.0 / rayCount) - 15.0)
            val cosA = cos(ang).toFloat()
            val sinA = sin(ang).toFloat()
            val perpX = -sinA
            val perpY = cosA
            val len = if (i % 2 == 0) r * 1.62f else r * 1.38f
            val baseW = r * 0.12f

            val rayPath = Path().apply {
                moveTo(cx + cosA * r * 0.75f + perpX * baseW, cy + sinA * r * 0.75f + perpY * baseW)
                lineTo(cx + cosA * len, cy + sinA * len)
                lineTo(cx + cosA * r * 0.75f - perpX * baseW, cy + sinA * r * 0.75f - perpY * baseW)
                close()
            }
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx + cosA * r * 0.8f, cy + sinA * r * 0.8f,
                    cx + cosA * len, cy + sinA * len,
                    Color.argb(210, 253, 224, 71),
                    Color.argb(0, 245, 158, 11),
                    Shader.TileMode.CLAMP
                )
            }
            c.drawPath(rayPath, rayPaint)
        }

        // Реальный диск Солнца (бело-золотое ядро -> янтарь -> оранжевый край)
        val photosphere = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.15f, cy - r * 0.15f, r * 1.05f,
                intArrayOf(
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#FEF08A"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#EA580C")
                ),
                floatArrayOf(0f, 0.34f, 0.76f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r, photosphere)

        // Внутренняя вспышка света
        val bloom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.22f, cy - r * 0.22f, r * 0.65f,
                Color.argb(175, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx - r * 0.12f, cy - r * 0.12f, r * 0.65f, bloom)
    }

    private fun drawSculptedMoon(c: Canvas, cx: Float, cy: Float, r: Float, h: Float) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.85f,
                intArrayOf(Color.argb(120, 254, 243, 199), Color.argb(0, 254, 243, 199)),
                floatArrayOf(0.2f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(cx, cy, r * 1.85f, glow)

        val moonLayer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val cutLayer = Path().apply { addCircle(cx + r * 0.42f, cy - r * 0.24f, r * 0.85f, Path.Direction.CW) }
        moonLayer.op(cutLayer, Path.Op.DIFFERENCE)

        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.35f, cy - r * 0.3f, r * 1.4f,
                intArrayOf(Color.parseColor("#FFFBEB"), Color.parseColor("#FDE047"), Color.parseColor("#B45309")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(moonLayer, moonPaint)

        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF9C3") }
        c.drawCircle(cx + r * 0.85f, cy - r * 0.55f, h * 0.025f, starPaint)
        c.drawCircle(cx - r * 0.90f, cy + r * 0.60f, h * 0.020f, starPaint)
    }

    /**
     * Рельефное 3D-облако из множества перекрывающихся объёмных клубов
     */
    private fun drawBumpyCloud(
        c: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        dark: Boolean,
        misty: Boolean
    ) {
        val left = cx - w * 0.5f
        val baseY = cy + h * 0.34f

        if (!misty) {
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 10, 15, 24)
                maskFilter = BlurMaskFilter((h * 0.08f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
            }
            c.drawOval(RectF(left + w * 0.08f, baseY - h * 0.08f, left + w * 0.92f, baseY + h * 0.16f), shadow)
        }

        // Набор клубов: (относительный X, относительный Y от baseY, относительный радиус)
        val puffs = arrayOf(
            // Задний слой темнее (глубина)
            floatArrayOf(0.28f, -0.32f, 0.19f, 0f),
            floatArrayOf(0.56f, -0.40f, 0.23f, 0f),
            floatArrayOf(0.76f, -0.22f, 0.18f, 0f),
            // Нижний тёмный край облака
            floatArrayOf(0.16f, -0.10f, 0.14f, 1f),
            floatArrayOf(0.32f, -0.06f, 0.15f, 1f),
            floatArrayOf(0.49f, -0.05f, 0.17f, 1f),
            floatArrayOf(0.66f, -0.07f, 0.16f, 1f),
            floatArrayOf(0.84f, -0.10f, 0.13f, 1f),
            // Передние пушистые вершины
            floatArrayOf(0.22f, -0.22f, 0.16f, 2f),
            floatArrayOf(0.41f, -0.34f, 0.21f, 2f),
            floatArrayOf(0.63f, -0.26f, 0.18f, 2f),
            floatArrayOf(0.48f, -0.18f, 0.16f, 2f),
            floatArrayOf(0.33f, -0.16f, 0.14f, 2f),
            floatArrayOf(0.74f, -0.14f, 0.14f, 2f)
        )

        for (p in puffs) {
            val px = left + w * p[0]
            val py = baseY + h * p[1]
            val pr = w * p[2]
            val layer = p[3].toInt()

            val cHi: Int
            val cMid: Int
            val cLo: Int
            if (dark) {
                when (layer) {
                    0 -> { cHi = Color.parseColor("#64748B"); cMid = Color.parseColor("#475569"); cLo = Color.parseColor("#1E293B") }
                    1 -> { cHi = Color.parseColor("#64748B"); cMid = Color.parseColor("#334155"); cLo = Color.parseColor("#0F172A") }
                    else -> { cHi = Color.parseColor("#CBD5E1"); cMid = Color.parseColor("#64748B"); cLo = Color.parseColor("#334155") }
                }
            } else {
                when (layer) {
                    0 -> { cHi = Color.parseColor("#E2E8F0"); cMid = Color.parseColor("#94A3B8"); cLo = Color.parseColor("#475569") }
                    1 -> { cHi = Color.parseColor("#CBD5E1"); cMid = Color.parseColor("#64748B"); cLo = Color.parseColor("#334155") }
                    else -> { cHi = Color.parseColor("#FFFFFF"); cMid = Color.parseColor("#E2E8F0"); cLo = Color.parseColor("#94A3B8") }
                }
            }

            val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    px - pr * 0.28f, py - pr * 0.34f, pr * 1.35f,
                    intArrayOf(cHi, cMid, cLo),
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
                if (misty) {
                    alpha = 210
                    maskFilter = BlurMaskFilter((h * 0.08f).coerceAtLeast(2.5f), BlurMaskFilter.Blur.NORMAL)
                } else {
                    maskFilter = BlurMaskFilter((h * 0.018f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            }
            c.drawCircle(px, py, pr, puffPaint)
        }
    }

    private fun drawMistBanks(c: Canvas, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 226, 232, 240)
            strokeWidth = (h * 0.06f).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter((h * 0.035f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawLine(w * 0.16f, h * 0.74f, w * 0.84f, h * 0.74f, p)
        c.drawLine(w * 0.24f, h * 0.86f, w * 0.76f, h * 0.86f, p)
    }

    /**
     * Стеклянные капли воды с преломлением и белым бликом
     */
    private fun drawGlassyDrops(c: Canvas, w: Float, h: Float, count: Int) {
        val positions = when (count) {
            2 -> arrayOf(floatArrayOf(0.36f, 0.76f), floatArrayOf(0.58f, 0.82f))
            4 -> arrayOf(floatArrayOf(0.24f, 0.74f), floatArrayOf(0.41f, 0.84f), floatArrayOf(0.57f, 0.74f), floatArrayOf(0.73f, 0.83f))
            else -> arrayOf(floatArrayOf(0.30f, 0.76f), floatArrayOf(0.48f, 0.85f), floatArrayOf(0.66f, 0.76f))
        }
        val r = h * 0.062f
        for (pt in positions) {
            val dx = w * pt[0]
            val dy = h * pt[1]
            val drop = Path().apply {
                moveTo(dx, dy - r * 1.95f)
                cubicTo(dx - r * 1.25f, dy - r * 0.05f, dx - r * 1.1f, dy + r * 1.3f, dx, dy + r * 1.35f)
                cubicTo(dx + r * 1.1f, dy + r * 1.3f, dx + r * 1.25f, dy - r * 0.05f, dx, dy - r * 1.95f)
                close()
            }
            // Внешнее преломление (тёмно-синяя стеклянная кромка)
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    dx - r * 0.15f, dy + r * 0.25f, r * 1.6f,
                    intArrayOf(
                        Color.argb(215, 224, 242, 254),
                        Color.argb(230, 96, 165, 250),
                        Color.argb(245, 30, 58, 138)
                    ),
                    floatArrayOf(0.15f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            c.drawPath(drop, glassPaint)

            // Яркий стеклянный блик слева
            val spec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 255, 255, 255)
            }
            c.drawOval(
                RectF(dx - r * 0.58f, dy - r * 0.10f, dx - r * 0.18f, dy + r * 0.72f),
                spec
            )
        }
    }

    /**
     * Ледяная 3D-снежинка с разветвлениями
     */
    private fun drawSculptedSnowflake(c: Canvas, cx: Float, cy: Float, r: Float) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 15, 23, 42)
            strokeWidth = (r * 0.22f).coerceAtLeast(1.8f)
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter((r * 0.16f).coerceAtLeast(1.2f), BlurMaskFilter.Blur.NORMAL)
        }
        val ice = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#60A5FA"),
                Shader.TileMode.CLAMP
            )
            strokeWidth = (r * 0.20f).coerceAtLeast(1.6f)
            strokeCap = Paint.Cap.ROUND
        }

        for (pass in 0..1) {
            val p = if (pass == 0) shadow else ice
            val ox = if (pass == 0) r * 0.08f else 0f
            val oy = if (pass == 0) r * 0.10f else 0f
            for (k in 0 until 6) {
                val a = Math.toRadians(k * 60.0)
                val cosA = cos(a).toFloat()
                val sinA = sin(a).toFloat()
                c.drawLine(cx + ox, cy + oy, cx + ox + cosA * r, cy + oy + sinA * r, p)

                // Боковые веточки
                val bx = cx + ox + cosA * r * 0.56f
                val by = cy + oy + sinA * r * 0.56f
                val bLen = r * 0.34f
                for (sign in intArrayOf(-1, 1)) {
                    val ba = a + Math.toRadians(sign * 42.0)
                    c.drawLine(bx, by, bx + cos(ba).toFloat() * bLen, by + sin(ba).toFloat() * bLen, p)
                }
            }
        }
    }

    /**
     * Гранёная 3D-золотая молния
     */
    private fun drawSculptedBolt(c: Canvas, cx: Float, topY: Float, size: Float) {
        val leftFace = Path().apply {
            moveTo(cx, topY)
            lineTo(cx - size * 0.42f, topY + size * 0.56f)
            lineTo(cx - size * 0.04f, topY + size * 0.56f)
            lineTo(cx - size * 0.24f, topY + size * 1.05f)
            lineTo(cx + size * 0.02f, topY + size * 0.48f)
            lineTo(cx - size * 0.18f, topY + size * 0.48f)
            close()
        }
        val rightFace = Path().apply {
            moveTo(cx, topY)
            lineTo(cx - size * 0.18f, topY + size * 0.48f)
            lineTo(cx + size * 0.02f, topY + size * 0.48f)
            lineTo(cx - size * 0.24f, topY + size * 1.05f)
            lineTo(cx + size * 0.38f, topY + size * 0.42f)
            lineTo(cx + size * 0.06f, topY + size * 0.42f)
            close()
        }

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(155, 250, 204, 21)
            maskFilter = BlurMaskFilter((size * 0.14f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(leftFace, glow)
        c.drawPath(rightFace, glow)

        val brightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, topY, cx, topY + size,
                Color.parseColor("#FFFBEB"),
                Color.parseColor("#FACC15"),
                Shader.TileMode.CLAMP
            )
        }
        val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, topY, cx, topY + size,
                Color.parseColor("#F59E0B"),
                Color.parseColor("#92400E"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(rightFace, shadePaint)
        c.drawPath(leftFace, brightPaint)
    }
}
