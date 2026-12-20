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
                return WidgetSettings(
                    widgetBg = obj.optString("widgetBg", "stars"),
                    widgetOpacity = obj.optInt("widgetOpacity", 100),
                    widgetIconSize = obj.optInt("widgetIconSize", 78),
                    widgetMiniIconSize = obj.optInt("widgetMiniIconSize", 44),
                    uiScale = obj.optInt("uiScale", 100),
                    androidWidgetScale = obj.optInt("androidWidgetScale", 125),
                    baseFontSize = obj.optInt("baseFontSize", 14),
                    tempFontSize = obj.optInt("tempFontSize", 46),
                    clockFontSize = obj.optInt("clockFontSize", 46),
                    tempUnit = obj.optString("tempUnit", "C"),
                    windUnit = obj.optString("windUnit", "ms"),
                    pressureUnit = obj.optString("pressureUnit", "hpa"),
                    timeFormat = obj.optString("timeFormat", "24h"),
                    showHeader = vis?.optBoolean("widgetHeader", true) ?: true,
                    showDate = vis?.optBoolean("widgetDate", true) ?: true,
                    showClock = vis?.optBoolean("widgetClock", true) ?: true,
                    showHumidity = vis?.optBoolean("widgetHumidity", true) ?: true,
                    showDetailsRight = vis?.optBoolean("widgetDetailsRight", true) ?: true,
                    show5Days = vis?.optBoolean("widget5Days", true) ?: true,
                    showExtra = vis?.optBoolean("widgetExtraStrip", true) ?: true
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
    val widgetIconSize: Int = 78,
    val widgetMiniIconSize: Int = 44,
    val uiScale: Int = 100,
    val androidWidgetScale: Int = 125,
    val baseFontSize: Int = 14,
    val tempFontSize: Int = 46,
    val clockFontSize: Int = 46,
    val tempUnit: String = "C",
    val windUnit: String = "ms",
    val pressureUnit: String = "hpa",
    val timeFormat: String = "24h",
    val showHeader: Boolean = true,
    val showDate: Boolean = true,
    val showClock: Boolean = true,
    val showHumidity: Boolean = true,
    val showDetailsRight: Boolean = true,
    val show5Days: Boolean = true,
    val showExtra: Boolean = true
)
