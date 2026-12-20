package com.blik.gpogoda

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object AppStorage {
    private const val PREFS_NAME = "gpogoda_state"
    private const val KEY_PREFIX = "bs_"
    private const val KEY_WIDGET_CACHE = "widget_weather_cache"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRawState(context: Context, key: String): String {
        return prefs(context).getString(KEY_PREFIX + key, "") ?: ""
    }

    fun setRawState(context: Context, key: String, jsonValue: String) {
        prefs(context).edit().putString(KEY_PREFIX + key, jsonValue).apply()
    }

    fun getCity(context: Context): CityInfo {
        val raw = getRawState(context, "city")
        if (raw.isNotBlank()) {
            try {
                val obj = JSONObject(raw)
                return CityInfo(
                    name = obj.optString("name", "Киев"),
                    region = obj.optString("region", "г. Киев"),
                    lat = obj.optDouble("lat", 50.4501),
                    lon = obj.optDouble("lon", 30.5234)
                )
            } catch (_: Exception) {
            }
        }
        return CityInfo("Киев", "г. Киев", 50.4501, 30.5234)
    }

    fun getWidgetSettings(context: Context): WidgetSettings {
        val raw = getRawState(context, "settings_v2")
        if (raw.isNotBlank()) {
            try {
                val obj = JSONObject(raw)
                val vis = obj.optJSONObject("vis")
                val aw = obj.optJSONObject("aw")
                return WidgetSettings(
                    widgetBg = obj.optString("widgetBg", "stars"),
                    widgetOpacity = obj.optInt("widgetOpacity", 100),
                    iconStyle = obj.optString("iconStyle", "realistic3d"),
                    uiScale = obj.optInt("uiScale", 100),
                    androidWidgetScale = obj.optInt("androidWidgetScale", 125),
                    tempUnit = obj.optString("tempUnit", "C"),
                    windUnit = obj.optString("windUnit", "ms"),
                    pressureUnit = obj.optString("pressureUnit", "hpa"),
                    timeFormat = obj.optString("timeFormat", "24h"),

                    headerOpacity = aw?.optInt("headerOpacity", 70) ?: 70,
                    textMode = aw?.optString("textMode", "auto") ?: "auto",
                    textColor = aw?.optString("textColor", "#F8FAFC") ?: "#F8FAFC",
                    subTextColor = aw?.optString("subTextColor", "#CBD5E1") ?: "#CBD5E1",

                    clockSize = aw?.optInt("clockSize", 46) ?: obj.optInt("clockFontSize", 46),
                    clockBold = aw?.optBoolean("clockBold", false) ?: false,
                    curTempSize = aw?.optInt("curTempSize", 26) ?: 26,
                    mainIconSize = aw?.optInt("mainIconSize", obj.optInt("widgetIconSize", 86)) ?: 86,
                    miniIconSize = aw?.optInt("miniIconSize", obj.optInt("widgetMiniIconSize", 48)) ?: 48,
                    citySize = aw?.optInt("citySize", 18) ?: 18,
                    minMaxSize = aw?.optInt("minMaxSize", 15) ?: 15,
                    condSize = aw?.optInt("condSize", 17) ?: 17,
                    detailsSize = aw?.optInt("detailsSize", obj.optInt("baseFontSize", 14)) ?: 14,
                    daysTextSize = aw?.optInt("daysTextSize", 13) ?: 13,
                    extraSize = aw?.optInt("extraSize", 13) ?: 13,

                    padH = aw?.optInt("padH", 14) ?: 14,
                    padV = aw?.optInt("padV", 6) ?: 6,
                    headerPadV = aw?.optInt("headerPadV", 7) ?: 7,
                    daysPadV = aw?.optInt("daysPadV", 6) ?: 6,

                    showHeader = aw?.optBoolean("showHeader", vis?.optBoolean("widgetHeader", true) ?: true) ?: true,
                    showRefreshBtn = aw?.optBoolean("showRefreshBtn", true) ?: true,
                    showHeaderMinMax = aw?.optBoolean("showHeaderMinMax", true) ?: true,
                    showDate = aw?.optBoolean("showDate", vis?.optBoolean("widgetDate", true) ?: true) ?: true,
                    showClock = aw?.optBoolean("showClock", vis?.optBoolean("widgetClock", true) ?: true) ?: true,
                    showHumidity = aw?.optBoolean("showHumidity", vis?.optBoolean("widgetHumidity", true) ?: true) ?: true,
                    showCurTemp = aw?.optBoolean("showCurTemp", true) ?: true,
                    showCond = aw?.optBoolean("showCond", true) ?: true,
                    showFeels = aw?.optBoolean("showFeels", true) ?: true,
                    showPressure = aw?.optBoolean("showPressure", true) ?: true,
                    showWind = aw?.optBoolean("showWind", true) ?: true,
                    showDivider = aw?.optBoolean("showDivider", true) ?: true,
                    show5Days = aw?.optBoolean("show5Days", vis?.optBoolean("widget5Days", true) ?: true) ?: true,
                    showExtra = aw?.optBoolean("showExtra", vis?.optBoolean("widgetExtraStrip", true) ?: true) ?: true
                )
            } catch (_: Exception) {
            }
        }
        return WidgetSettings()
    }

    fun saveWidgetWeatherCache(context: Context, json: String) {
        prefs(context).edit().putString(KEY_WIDGET_CACHE, json).apply()
    }

    fun getWidgetWeatherCache(context: Context): String {
        return prefs(context).getString(KEY_WIDGET_CACHE, "") ?: ""
    }
}

data class CityInfo(
    val name: String,
    val region: String,
    val lat: Double,
    val lon: Double
)

data class WidgetSettings(
    val widgetBg: String = "stars",
    val widgetOpacity: Int = 100,
    val iconStyle: String = "realistic3d",
    val uiScale: Int = 100,
    val androidWidgetScale: Int = 125,
    val tempUnit: String = "C",
    val windUnit: String = "ms",
    val pressureUnit: String = "hpa",
    val timeFormat: String = "24h",

    val headerOpacity: Int = 70,
    val textMode: String = "auto",
    val textColor: String = "#F8FAFC",
    val subTextColor: String = "#CBD5E1",

    val clockSize: Int = 46,
    val clockBold: Boolean = false,
    val curTempSize: Int = 26,
    val mainIconSize: Int = 86,
    val miniIconSize: Int = 48,
    val citySize: Int = 18,
    val minMaxSize: Int = 15,
    val condSize: Int = 17,
    val detailsSize: Int = 14,
    val daysTextSize: Int = 13,
    val extraSize: Int = 13,

    val padH: Int = 14,
    val padV: Int = 6,
    val headerPadV: Int = 7,
    val daysPadV: Int = 6,

    val showHeader: Boolean = true,
    val showRefreshBtn: Boolean = true,
    val showHeaderMinMax: Boolean = true,
    val showDate: Boolean = true,
    val showClock: Boolean = true,
    val showHumidity: Boolean = true,
    val showCurTemp: Boolean = true,
    val showCond: Boolean = true,
    val showFeels: Boolean = true,
    val showPressure: Boolean = true,
    val showWind: Boolean = true,
    val showDivider: Boolean = true,
    val show5Days: Boolean = true,
    val showExtra: Boolean = true
)
