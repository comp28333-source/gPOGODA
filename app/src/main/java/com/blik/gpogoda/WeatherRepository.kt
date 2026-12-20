package com.blik.gpogoda

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class WidgetDayItem(
    val label: String,
    val code: Int,
    val maxTemp: Double,
    val minTemp: Double
)

data class WidgetSnapshot(
    val cityName: String,
    val curTemp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val pressureHpa: Double,
    val windSpeedMs: Double,
    val windDirDeg: Double,
    val weatherCode: Int,
    val isDay: Int,
    val todayMax: Double,
    val todayMin: Double,
    val precipProb: Int,
    val sunriseIso: String,
    val sunsetIso: String,
    val days: List<WidgetDayItem>
)

object WeatherRepository {

    fun fetchAndCache(context: Context): WidgetSnapshot? {
        val city = AppStorage.getCity(context)
        val urlStr =
            "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max" +
                "&wind_speed_unit=ms&timezone=Europe%2FKyiv&forecast_days=5"

        val jsonText = httpGet(urlStr)
        if (jsonText != null) {
            val parsed = parseOpenMeteo(city.name, jsonText)
            if (parsed != null) {
                val wrapped = JSONObject().apply {
                    put("cityName", city.name)
                    put("raw", JSONObject(jsonText))
                }
                AppStorage.saveWidgetWeatherCache(context, wrapped.toString())
                return parsed
            }
        }
        return loadFromCache(context)
    }

    fun loadFromCache(context: Context): WidgetSnapshot? {
        val raw = AppStorage.getWidgetWeatherCache(context)
        if (raw.isBlank()) return null
        return try {
            val wrap = JSONObject(raw)
            val cityName = wrap.optString("cityName", AppStorage.getCity(context).name)
            val data = wrap.optJSONObject("raw") ?: return null
            parseOpenMeteo(cityName, data.toString())
        } catch (_: Exception) {
            null
        }
    }

    private fun parseOpenMeteo(cityName: String, jsonText: String): WidgetSnapshot? {
        return try {
            val root = JSONObject(jsonText)
            val cur = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")

            val times = daily.getJSONArray("time")
            val codes = daily.getJSONArray("weather_code")
            val maxs = daily.getJSONArray("temperature_2m_max")
            val mins = daily.getJSONArray("temperature_2m_min")
            val sunrises = daily.getJSONArray("sunrise")
            val sunsets = daily.getJSONArray("sunset")
            val probs = daily.optJSONArray("precipitation_probability_max")

            val daysList = mutableListOf<WidgetDayItem>()
            val count = minOf(5, times.length())
            for (i in 0 until count) {
                daysList.add(
                    WidgetDayItem(
                        label = weekdayShortUpper(times.getString(i)),
                        code = codes.getInt(i),
                        maxTemp = maxs.getDouble(i),
                        minTemp = mins.getDouble(i)
                    )
                )
            }

            WidgetSnapshot(
                cityName = cityName,
                curTemp = cur.getDouble("temperature_2m"),
                feelsLike = cur.getDouble("apparent_temperature"),
                humidity = cur.getInt("relative_humidity_2m"),
                pressureHpa = cur.getDouble("pressure_msl"),
                windSpeedMs = cur.getDouble("wind_speed_10m"),
                windDirDeg = cur.getDouble("wind_direction_10m"),
                weatherCode = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1),
                todayMax = if (maxs.length() > 0) maxs.getDouble(0) else cur.getDouble("temperature_2m"),
                todayMin = if (mins.length() > 0) mins.getDouble(0) else cur.getDouble("temperature_2m"),
                precipProb = if (probs != null && probs.length() > 0 && !probs.isNull(0)) probs.getInt(0) else 0,
                sunriseIso = if (sunrises.length() > 0) sunrises.getString(0) else "",
                sunsetIso = if (sunsets.length() > 0) sunsets.getString(0) else "",
                days = daysList
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "gPOGODA-Android/1.0")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun formatKyivDateNow(): String {
        val tz = TimeZone.getTimeZone("Europe/Kyiv")
        val months = arrayOf("янв.", "фев.", "мар.", "апр.", "май", "июн.", "июл.", "авг.", "сен.", "окт.", "ноя.", "дек.")
        val wds = arrayOf("вс", "пн", "вт", "ср", "чт", "пт", "сб")
        val cal = java.util.Calendar.getInstance(tz)
        val m = cal.get(java.util.Calendar.MONTH)
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val y = cal.get(java.util.Calendar.YEAR)
        val wd = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1
        return "${months[m]} ${d.toString().padStart(2, '0')}, $y - ${wds[wd]}"
    }

    private fun weekdayShortUpper(dateStr: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val dt: Date = sdf.parse(dateStr) ?: return "--"
            val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = dt }
            val wds = arrayOf("ВС", "ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")
            wds[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
        } catch (_: Exception) {
            "--"
        }
    }

    fun convertTemp(c: Double, unit: String): Int {
        return if (unit == "F") (c * 9.0 / 5.0 + 32.0).roundToInt() else c.roundToInt()
    }

    fun formatWind(ms: Double, unit: String): String {
        return when (unit) {
            "kmh" -> "${(ms * 3.6).roundToInt()} км/ч"
            "kn" -> "${String.format(Locale.US, "%.1f", ms * 1.94384).replace(".0", "")} узл"
            else -> "${String.format(Locale.US, "%.1f", ms).replace(".0", "")} м/с"
        }
    }

    fun formatWindDir(deg: Double): String {
        val dirs = arrayOf("С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ")
        val idx = ((((deg % 360.0) + 360.0) % 360.0) / 45.0).roundToInt() % 8
        return dirs[idx]
    }

    fun formatPressure(hpa: Double, unit: String): String {
        return if (unit == "mm") "${(hpa * 0.750062).roundToInt()} мм"
        else "${hpa.roundToInt()} гПа"
    }

    fun formatIsoClock(iso: String, timeFormat: String): String {
        if (iso.length < 16) return "--:--"
        if (timeFormat != "12h") return iso.substring(11, 16)
        val h = iso.substring(11, 13).toIntOrNull() ?: return iso.substring(11, 16)
        val m = iso.substring(14, 16)
        val ampm = if (h >= 12) "PM" else "AM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12:$m $ampm"
    }

    fun wmoText(code: Int): String = when (code) {
        0 -> "Ясно"
        1 -> "Малооблачно"
        2 -> "Перем. облачность"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        51, 53, 55 -> "Морось"
        56, 57, 66, 67 -> "Ледяной дождь"
        61 -> "Небольшой дождь"
        63 -> "Умеренный дождь"
        65, 81, 82 -> "Сильный дождь"
        71, 73, 77, 85 -> "Снег"
        75, 86 -> "Сильный снег"
        80 -> "Ливень"
        95, 96, 99 -> "Гроза"
        else -> "Переменная погода"
    }

    fun wmoIconRes(code: Int, isDay: Int): Int = when (code) {
        0 -> if (isDay == 1) R.drawable.ic_w_clear_day else R.drawable.ic_w_clear_night
        1, 2 -> R.drawable.ic_w_partly
        3 -> R.drawable.ic_w_cloudy
        45, 48 -> R.drawable.ic_w_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_w_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.ic_w_snow
        95, 96, 99 -> R.drawable.ic_w_thunder
        else -> R.drawable.ic_w_partly
    }
}
