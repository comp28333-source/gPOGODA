package com.blik.gpogoda

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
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
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, cached, id))
        }
        refreshAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val cached = WeatherRepository.loadFromCache(context)
        appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context, cached, appWidgetId))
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
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, buildRemoteViews(context, fresh, id))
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
            ids.forEach { id -> mgr.updateAppWidget(id, buildRemoteViews(context, cached, id)) }

            if (fetchNetwork) {
                Thread {
                    val fresh = WeatherRepository.fetchAndCache(context)
                    ids.forEach { id -> mgr.updateAppWidget(id, buildRemoteViews(context, fresh, id)) }
                }.start()
            }
        }

        private fun dpToPx(context: Context, dp: Float): Int {
            return (dp * context.resources.displayMetrics.density).roundToInt()
        }

        private fun renderWeatherIcon(
            context: Context,
            style: String,
            code: Int,
            isDay: Int,
            dpWidth: Float,
            dpHeight: Float
        ): Bitmap {
            return when (style) {
                "sculpt3d" -> SculptedWeatherDrawer.drawIconBitmap(context, code, isDay, dpWidth, dpHeight)
                "realistic3d" -> RealisticWeatherDrawer.drawIconBitmap(context, code, isDay, dpWidth, dpHeight)
                else -> drawableToBitmap(context, WeatherRepository.wmoIconRes(code, isDay), dpWidth, dpHeight)
            }
        }

        private fun drawableToBitmap(context: Context, resId: Int, dpWidth: Float, dpHeight: Float): Bitmap {
            val deviceDensity = context.resources.displayMetrics.density
            val renderDensity = minOf(deviceDensity, 2.2f)
            val wPx = (dpWidth * renderDensity).roundToInt().coerceIn(32, 300)
            val hPx = (dpHeight * renderDensity).roundToInt().coerceIn(26, 240)
            val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            bmp.density = (160f * renderDensity).roundToInt()
            val canvas = Canvas(bmp)
            val drawable = ContextCompat.getDrawable(context, resId)
            if (drawable != null) {
                val side = minOf(wPx, hPx)
                val dx = (wPx - side) / 2
                val dy = (hPx - side) / 2
                drawable.setBounds(dx, dy, dx + side, dy + side)
                drawable.draw(canvas)
            }
            return bmp
        }

        private fun getAvailableWidgetHeightDp(context: Context, widgetId: Int): Float {
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return 0f
            return try {
                val opts = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
                val isPortrait = context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
                val h = if (isPortrait) {
                    opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                } else {
                    opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                }
                h.toFloat()
            } catch (_: Exception) {
                0f
            }
        }

        fun buildRemoteViews(
            context: Context,
            snap: WidgetSnapshot?,
            widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            val ws = AppStorage.getWidgetSettings(context)
            val city = AppStorage.getCity(context)

            val userScale = (ws.androidWidgetScale.coerceIn(60, 220) / 100f)

            var clockSp = (ws.clockSize.coerceIn(16, 100) * userScale).coerceIn(16f, 110f)
            var curTempSp = (ws.curTempSize.coerceIn(12, 80) * userScale).coerceIn(12f, 90f)
            var citySp = (ws.citySize.coerceIn(10, 40) * userScale).coerceIn(10f, 44f)
            var minMaxSp = (ws.minMaxSize.coerceIn(10, 36) * userScale).coerceIn(10f, 40f)
            var condSp = (ws.condSize.coerceIn(10, 40) * userScale).coerceIn(10f, 44f)
            var detailsSp = (ws.detailsSize.coerceIn(9, 34) * userScale).coerceIn(9f, 38f)
            var daysSp = (ws.daysTextSize.coerceIn(9, 32) * userScale).coerceIn(9f, 36f)
            var extraSp = (ws.extraSize.coerceIn(9, 32) * userScale).coerceIn(9f, 36f)

            var mainIconW = (ws.mainIconSize.coerceIn(36, 190) * userScale).coerceIn(36f, 210f)
            var mainIconH = mainIconW * 0.72f
            var miniIconW = (ws.miniIconSize.coerceIn(20, 110) * userScale).coerceIn(20f, 120f)
            var miniIconH = miniIconW * 0.68f

            var phDp = ws.padH.coerceIn(2, 28).toFloat()
            var pvDp = ws.padV.coerceIn(2, 24).toFloat()
            var hpvDp = ws.headerPadV.coerceIn(2, 20).toFloat()
            var dpvDp = ws.daysPadV.coerceIn(1, 20).toFloat()

            // Авто-подгонка при уменьшении размера виджета на рабочем столе (чтобы часы и строки не перекрывались!)
            val availH = getAvailableWidgetHeightDp(context, widgetId)
            if (availH > 40f) {
                val headerH = if (ws.showHeader) (hpvDp * 2f + maxOf(citySp, minMaxSp) * 1.25f + 4f) else 0f
                val leftColH = (if (ws.showDate) detailsSp * 1.2f else 0f) +
                    (if (ws.showClock) clockSp * 1.08f else 0f) +
                    (if (ws.showHumidity) detailsSp * 1.2f else 0f)
                val centerColH = mainIconH + (if (ws.showCurTemp) curTempSp * 1.15f else 0f)
                val rightColH = (if (ws.showCond) condSp * 1.25f else 0f) +
                    ((if (ws.showFeels) 1 else 0) + (if (ws.showPressure) 1 else 0) + (if (ws.showWind) 1 else 0)) * (detailsSp * 1.25f)
                val bodyH = maxOf(leftColH, centerColH, rightColH) + pvDp * 2f
                val daysH = if (ws.show5Days) (dpvDp * 2f + daysSp * 2.3f + miniIconH + 4f) else 0f
                val extraH = if (ws.showExtra) (extraSp * 1.3f + pvDp) else 0f
                val totalNeeded = headerH + bodyH + daysH + extraH

                if (totalNeeded > availH * 0.96f) {
                    val fit = ((availH * 0.96f) / totalNeeded).coerceIn(0.42f, 1.0f)
                    clockSp *= fit
                    curTempSp *= fit
                    citySp *= fit
                    minMaxSp *= fit
                    condSp *= fit
                    detailsSp *= fit
                    daysSp *= fit
                    extraSp *= fit
                    mainIconW *= fit
                    mainIconH *= fit
                    miniIconW *= fit
                    miniIconH *= fit
                    pvDp *= fit
                    hpvDp *= fit
                    dpvDp *= fit
                }
            }

            views.setTextViewTextSize(R.id.w_city_name, TypedValue.COMPLEX_UNIT_SP, citySp)
            views.setTextViewTextSize(R.id.w_head_minmax, TypedValue.COMPLEX_UNIT_SP, minMaxSp)
            views.setTextViewTextSize(R.id.w_date_str, TypedValue.COMPLEX_UNIT_SP, detailsSp)
            views.setTextViewTextSize(R.id.w_clock, TypedValue.COMPLEX_UNIT_SP, clockSp)
            views.setTextViewTextSize(R.id.w_clock_bold, TypedValue.COMPLEX_UNIT_SP, clockSp)
            views.setTextViewTextSize(R.id.w_humidity, TypedValue.COMPLEX_UNIT_SP, detailsSp)
            views.setTextViewTextSize(R.id.w_cur_temp, TypedValue.COMPLEX_UNIT_SP, curTempSp)
            views.setTextViewTextSize(R.id.w_cond, TypedValue.COMPLEX_UNIT_SP, condSp)
            views.setTextViewTextSize(R.id.w_feels, TypedValue.COMPLEX_UNIT_SP, detailsSp)
            views.setTextViewTextSize(R.id.w_pressure, TypedValue.COMPLEX_UNIT_SP, detailsSp)
            views.setTextViewTextSize(R.id.w_wind, TypedValue.COMPLEX_UNIT_SP, detailsSp)
            views.setTextViewTextSize(R.id.w_extra_line, TypedValue.COMPLEX_UNIT_SP, extraSp)

            val ph = dpToPx(context, phDp)
            val pv = dpToPx(context, pvDp)
            val hpv = dpToPx(context, hpvDp)
            val dpv = dpToPx(context, dpvDp)
            views.setViewPadding(R.id.w_header_inner, ph, hpv, ph, hpv)
            views.setViewPadding(R.id.w_body_row, ph, pv, ph, pv)
            views.setViewPadding(R.id.w_5days_row, (ph * 0.5f).roundToInt(), dpv, (ph * 0.5f).roundToInt(), dpv)
            views.setViewPadding(R.id.w_extra_line, ph, 0, ph, pv)

            val bgRes = resolveWidgetBg(ws.widgetBg, snap)
            views.setImageViewResource(R.id.w_bg_image, bgRes)
            val bgAlpha = (ws.widgetOpacity.coerceIn(0, 100) * 255 / 100).coerceIn(0, 255)
            views.setInt(R.id.w_bg_image, "setImageAlpha", bgAlpha)

            val headerAlpha = (ws.headerOpacity.coerceIn(0, 100) * 255 / 100).coerceIn(0, 255)
            views.setInt(R.id.w_header_bg, "setImageAlpha", headerAlpha)

            val isLightBg = ws.widgetBg == "frost" && ws.widgetOpacity > 45
            val defaultPrimary = if (isLightBg) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
            val defaultSecondary = if (isLightBg) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")

            val primaryColor = if (ws.textMode == "custom") {
                try { Color.parseColor(ws.textColor) } catch (_: Exception) { defaultPrimary }
            } else defaultPrimary

            val secondaryColor = if (ws.textMode == "custom") {
                try { Color.parseColor(ws.subTextColor) } catch (_: Exception) { defaultSecondary }
            } else defaultSecondary

            val dividerColor = if (isLightBg) Color.parseColor("#260F172A") else Color.parseColor("#33FFFFFF")

            views.setTextColor(R.id.w_city_name, primaryColor)
            views.setTextColor(R.id.w_head_minmax, primaryColor)
            views.setTextColor(R.id.w_clock, primaryColor)
            views.setTextColor(R.id.w_clock_bold, primaryColor)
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
                views.setCharSequence(R.id.w_clock_bold, "setFormat24Hour", fmt)
                views.setCharSequence(R.id.w_clock_bold, "setFormat12Hour", fmt)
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
                    renderWeatherIcon(context, ws.iconStyle, snap.weatherCode, snap.isDay, mainIconW, mainIconH)
                )

                val dayLblIds = intArrayOf(R.id.w_d0_lbl, R.id.w_d1_lbl, R.id.w_d2_lbl, R.id.w_d3_lbl, R.id.w_d4_lbl)
                val dayIconIds = intArrayOf(R.id.w_d0_icon, R.id.w_d1_icon, R.id.w_d2_icon, R.id.w_d3_icon, R.id.w_d4_icon)
                val dayTempIds = intArrayOf(R.id.w_d0_temp, R.id.w_d1_temp, R.id.w_d2_temp, R.id.w_d3_temp, R.id.w_d4_temp)

                for (i in 0 until 5) {
                    val item = snap.days.getOrNull(i)
                    views.setTextColor(dayLblIds[i], primaryColor)
                    views.setTextColor(dayTempIds[i], secondaryColor)
                    views.setTextViewTextSize(dayLblIds[i], TypedValue.COMPLEX_UNIT_SP, daysSp)
                    views.setTextViewTextSize(dayTempIds[i], TypedValue.COMPLEX_UNIT_SP, daysSp)
                    if (item != null) {
                        val dMax = WeatherRepository.convertTemp(item.maxTemp, tUnit)
                        val dMin = WeatherRepository.convertTemp(item.minTemp, tUnit)
                        views.setTextViewText(dayLblIds[i], item.label)
                        views.setImageViewBitmap(
                            dayIconIds[i],
                            renderWeatherIcon(context, ws.iconStyle, item.code, 1, miniIconW, miniIconH)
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
                    renderWeatherIcon(context, ws.iconStyle, 2, 1, mainIconW, mainIconH)
                )
            }

            views.setViewVisibility(R.id.w_header_bar, if (ws.showHeader) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_btn_refresh, if (ws.showRefreshBtn) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_head_minmax, if (ws.showHeaderMinMax) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_date_str, if (ws.showDate) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_clock, if (ws.showClock && !ws.clockBold) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_clock_bold, if (ws.showClock && ws.clockBold) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_humidity, if (ws.showHumidity) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_cur_temp, if (ws.showCurTemp) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_cond, if (ws.showCond) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_feels, if (ws.showFeels) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_pressure, if (ws.showPressure) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_wind, if (ws.showWind) View.VISIBLE else View.GONE)
            val anyRight = ws.showCond || ws.showFeels || ws.showPressure || ws.showWind
            views.setViewVisibility(R.id.w_details_right, if (anyRight) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.w_divider, if (ws.showDivider && ws.show5Days) View.VISIBLE else View.GONE)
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
