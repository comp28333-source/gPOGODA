package com.blik.gpogoda

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val cached = WeatherRepository.loadFromCache(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, cached))
        }
        refreshAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, WeatherWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                refreshAsync(context, mgr, ids)
            }
        }
    }

    private fun refreshAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        Thread {
            try {
                val fresh = WeatherRepository.fetchAndCache(context)
                val views = buildRemoteViews(context, fresh)
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.blik.gpogoda.ACTION_REFRESH_WIDGET"

        fun triggerUpdate(context: Context, fetchNetwork: Boolean = false) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val cached = WeatherRepository.loadFromCache(context)
            val views = buildRemoteViews(context, cached)
            ids.forEach { id -> mgr.updateAppWidget(id, views) }

            if (fetchNetwork) {
                Thread {
                    val fresh = WeatherRepository.fetchAndCache(context)
                    val freshViews = buildRemoteViews(context, fresh)
                    ids.forEach { id -> mgr.updateAppWidget(id, freshViews) }
                }.start()
            }
        }

        private fun drawableToBitmap(context: Context, resId: Int, dpSize: Float): Bitmap {
            val deviceDensity = context.resources.displayMetrics.density
            val renderDensity = minOf(deviceDensity, 2.2f)
            val px = (dpSize * renderDensity).roundToInt().coerceIn(28, 280)
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            bmp.density = (160f * renderDensity).roundToInt()
            val canvas = Canvas(bmp)
            val drawable = ContextCompat.getDrawable(context, resId)
            if (drawable != null) {
                drawable.setBounds(0, 0, px, px)
                drawable.draw(canvas)
            }
            return bmp
        }

        fun buildRemoteViews(context: Context, snap: WidgetSnapshot?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            val ws = AppStorage.getWidgetSettings(context)
            val city = AppStorage.getCity(context)

            val scale = (ws.uiScale.coerceIn(70, 150) / 100f) * (ws.androidWidgetScale.coerceIn(70, 220) / 100f)
            val baseSp = ws.baseFontSize.coerceIn(11, 28).toFloat()
            val clockSp = (ws.clockFontSize.coerceIn(24, 96) * 0.90f * scale).coerceIn(22f, 96f)
            val curTempSp = (ws.tempFontSize.coerceIn(22, 92) * 0.58f * scale).coerceIn(18f, 72f)
            val headerSp = (baseSp * 1.12f * scale).coerceIn(13f, 34f)
            val minMaxSp = (baseSp * 0.98f * scale).coerceIn(12f, 30f)
            val infoSp = (baseSp * 0.92f * scale).coerceIn(11f, 28f)
            val condSp = (baseSp * 1.08f * scale).coerceIn(13f, 34f)
            val miniSp = (baseSp * 0.85f * scale).coerceIn(10f, 26f)

            val mainIconDp = (ws.widgetIconSize.coerceIn(48, 170) * 0.90f * scale).coerceIn(42f, 170f)
            val miniIconDp = (ws.widgetMiniIconSize.coerceIn(28, 96) * 0.88f * scale).coerceIn(24f, 92f)

            views.setTextViewTextSize(R.id.w_city_name, TypedValue.COMPLEX_UNIT_SP, headerSp)
            views.setTextViewTextSize(R.id.w_head_minmax, TypedValue.COMPLEX_UNIT_SP, minMaxSp)
            views.setTextViewTextSize(R.id.w_date_str, TypedValue.COMPLEX_UNIT_SP, infoSp)
            views.setTextViewTextSize(R.id.w_clock, TypedValue.COMPLEX_UNIT_SP, clockSp)
            views.setTextViewTextSize(R.id.w_humidity, TypedValue.COMPLEX_UNIT_SP, infoSp)
            views.setTextViewTextSize(R.id.w_cur_temp, TypedValue.COMPLEX_UNIT_SP, curTempSp)
            views.setTextViewTextSize(R.id.w_cond, TypedValue.COMPLEX_UNIT_SP, condSp)
            views.setTextViewTextSize(R.id.w_feels, TypedValue.COMPLEX_UNIT_SP, infoSp)
            views.setTextViewTextSize(R.id.w_pressure, TypedValue.COMPLEX_UNIT_SP, infoSp)
            views.setTextViewTextSize(R.id.w_wind, TypedValue.COMPLEX_UNIT_SP, infoSp)
            views.setTextViewTextSize(R.id.w_extra_line, TypedValue.COMPLEX_UNIT_SP, miniSp)

            val bgRes = resolveWidgetBg(ws.widgetBg, snap)
            views.setImageViewResource(R.id.w_bg_image, bgRes)
            val alpha = (ws.widgetOpacity.coerceIn(15, 100) * 255 / 100).coerceIn(38, 255)
            views.setInt(R.id.w_bg_image, "setImageAlpha", alpha)

            val isLightBg = ws.widgetBg == "frost"
            val primaryColor = if (isLightBg) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
            val secondaryColor = if (isLightBg) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")
            val dividerColor = if (isLightBg) Color.parseColor("#260F172A") else Color.parseColor("#33FFFFFF")

            views.setTextColor(R.id.w_city_name, primaryColor)
            views.setTextColor(R.id.w_head_minmax, primaryColor)
            views.setTextColor(R.id.w_clock, primaryColor)
            views.setTextColor(R.id.w_cur_temp, primaryColor)
            views.setTextColor(R.id.w_cond, primaryColor)
            views.setTextColor(R.id.w_date_str, secondaryColor)
            views.setTextColor(R.id.w_humidity, secondaryColor)
            views.setTextColor(R.id.w_feels, secondaryColor)
            views.setTextColor(R.id.w_pressure, secondaryColor)
            views.setTextColor(R.id.w_wind, secondaryColor)
            views.setTextColor(R.id.w_extra_line, secondaryColor)
            views.setInt(R.id.w_divider, "setBackgroundColor", dividerColor)

            try {
                val fmt = if (ws.timeFormat == "12h") "h:mm a" else "HH:mm"
                views.setCharSequence(R.id.w_clock, "setFormat24Hour", fmt)
                views.setCharSequence(R.id.w_clock, "setFormat12Hour", fmt)
            } catch (_: Exception) {
            }

            views.setTextViewText(R.id.w_date_str, WeatherRepository.formatKyivDateNow())
            views.setTextViewText(R.id.w_city_name, snap?.cityName ?: city.name)

            if (snap != null) {
                val tUnit = ws.tempUnit
                val curT = WeatherRepository.convertTemp(snap.curTemp, tUnit)
                val feelsT = WeatherRepository.convertTemp(snap.feelsLike, tUnit)
                val maxT = WeatherRepository.convertTemp(snap.todayMax, tUnit)
                val minT = WeatherRepository.convertTemp(snap.todayMin, tUnit)

                views.setTextViewText(R.id.w_head_minmax, "$maxT/$minT°$tUnit")
                views.setTextViewText(R.id.w_cur_temp, "$curT°$tUnit")
                views.setTextViewText(R.id.w_humidity, "Влажность: ${snap.humidity}%")
                views.setTextViewText(R.id.w_cond, WeatherRepository.wmoText(snap.weatherCode))
                views.setTextViewText(R.id.w_feels, "Ощущается: $feelsT°$tUnit")
                views.setTextViewText(
                    R.id.w_pressure,
                    "Давление: ${WeatherRepository.formatPressure(snap.pressureHpa, ws.pressureUnit)}"
                )
                views.setTextViewText(
                    R.id.w_wind,
                    "Ветер: ${WeatherRepository.formatWind(snap.windSpeedMs, ws.windUnit)} ${WeatherRepository.formatWindDir(snap.windDirDeg)}"
                )
                views.setImageViewBitmap(
                    R.id.w_main_icon,
                    drawableToBitmap(context, WeatherRepository.wmoIconRes(snap.weatherCode, snap.isDay), mainIconDp)
                )

                val dayLblIds = intArrayOf(R.id.w_d0_lbl, R.id.w_d1_lbl, R.id.w_d2_lbl, R.id.w_d3_lbl, R.id.w_d4_lbl)
                val dayIconIds = intArrayOf(R.id.w_d0_icon, R.id.w_d1_icon, R.id.w_d2_icon, R.id.w_d3_icon, R.id.w_d4_icon)
                val dayTempIds = intArrayOf(R.id.w_d0_temp, R.id.w_d1_temp, R.id.w_d2_temp, R.id.w_d3_temp, R.id.w_d4_temp)

                for (i in 0 until 5) {
                    val item = snap.days.getOrNull(i)
                    views.setTextColor(dayLblIds[i], primaryColor)
                    views.setTextColor(dayTempIds[i], secondaryColor)
                    views.setTextViewTextSize(dayLblIds[i], TypedValue.COMPLEX_UNIT_SP, miniSp)
                    views.setTextViewTextSize(dayTempIds[i], TypedValue.COMPLEX_UNIT_SP, miniSp)
                    if (item != null) {
                        val dMax = WeatherRepository.convertTemp(item.maxTemp, tUnit)
                        val dMin = WeatherRepository.convertTemp(item.minTemp, tUnit)
                        views.setTextViewText(dayLblIds[i], item.label)
                        views.setImageViewBitmap(
                            dayIconIds[i],
                            drawableToBitmap(context, WeatherRepository.wmoIconRes(item.code, 1), miniIconDp)
                        )
                        views.setTextViewText(dayTempIds[i], "$dMax/$dMin°")
                    }
                }

                val sr = WeatherRepository.formatIsoClock(snap.sunriseIso, ws.timeFormat)
                val ss = WeatherRepository.formatIsoClock(snap.sunsetIso, ws.timeFormat)
                views.setTextViewText(
                    R.id.w_extra_line,
                    "💧 Осадки: ${snap.precipProb}%  •  🌅 $sr  •  🌇 $ss"
                )
            } else {
                views.setTextViewText(R.id.w_cond, "Нажмите ↻ для загрузки")
                views.setImageViewBitmap(
                    R.id.w_main_icon,
                    drawableToBitmap(context, R.drawable.ic_w_partly, mainIconDp)
                )
            }

            views.setViewVisibility(R.id.w_header_bar, if (ws.showHeader) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_date_str, if (ws.showDate) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_clock, if (ws.showClock) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_humidity, if (ws.showHumidity) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_details_right, if (ws.showDetailsRight) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_divider, if (ws.show5Days) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_5days_row, if (ws.show5Days) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_extra_line, if (ws.showExtra) View.VISIBLE else View.GONE)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 100, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)

            val refreshIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, 101, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_btn_refresh, refreshPi)

            return views
        }

        private fun resolveWidgetBg(widgetBg: String, snap: WidgetSnapshot?): Int {
            return when (widgetBg) {
                "aurora" -> R.drawable.widget_bg_aurora
                "sunset" -> R.drawable.widget_bg_sunset
                "ocean" -> R.drawable.widget_bg_ocean
                "cyber" -> R.drawable.widget_bg_cyber
                "emerald" -> R.drawable.widget_bg_emerald
                "graphite", "solid", "theme" -> R.drawable.widget_bg_graphite
                "frost" -> R.drawable.widget_bg_frost
                "weather" -> {
                    val code = snap?.weatherCode ?: 1
                    val isDay = snap?.isDay ?: 1
                    when {
                        isDay == 0 && code <= 2 -> R.drawable.widget_bg_stars
                        code in listOf(0, 1) -> R.drawable.widget_bg_clear
                        code in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82) -> R.drawable.widget_bg_ocean
                        code >= 95 -> R.drawable.widget_bg_cyber
                        else -> R.drawable.widget_bg_graphite
                    }
                }
                else -> R.drawable.widget_bg_stars
            }
        }
    }
}
