package com.bilawr.app.data

import android.content.Context
import com.bilawr.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** المدينة للطقس والصلاة. */
data class City(val id: String, val name: String, val lat: Double, val lon: Double)

object Cities {
    val all = listOf(
        City("damascus", "دمشق", 33.5138, 36.2765),
        City("aleppo", "حلب", 36.2021, 37.1343),
        City("homs", "حمص", 34.7369, 36.7131),
        City("hama", "حماة", 35.1318, 36.7578),
        City("lattakia", "اللاذقية", 35.5317, 35.7901),
        City("tartus", "طرطوس", 34.8959, 35.8867),
        City("raqqa", "الرقة", 35.9506, 39.0092),
        City("deirezzor", "دير الزور", 35.3359, 40.1408),
        City("hasakah", "الحسكة", 36.5025, 40.7477),
        City("daraa", "درعا", 32.6180, 36.1021),
        City("sweida", "السويداء", 32.7094, 36.5695),
        City("idlib", "إدلب", 35.9306, 36.6339),
        City("baghdad", "بغداد", 33.3152, 44.3661),
        City("beirut", "بيروت", 33.8935, 35.5018),
        City("amman", "عمّان", 31.9454, 35.9284),
        City("cairo", "القاهرة", 30.0444, 31.2357),
        City("riyadh", "الرياض", 24.7136, 46.6753),
        City("jeddah", "جدة", 21.4858, 39.1925),
        City("dubai", "دبي", 25.2048, 55.2708),
        City("doha", "الدوحة", 25.2854, 51.5310),
        City("kuwait", "الكويت", 29.3759, 47.9774),
        City("istanbul", "إسطنبول", 41.0082, 28.9784),
        City("gaziantep", "غازي عنتاب", 37.0662, 37.3833),
        City("kayseri", "قيصري", 38.7314, 35.4784),
        City("ankara", "أنقرة", 39.9334, 32.8597),
        City("hannover", "هانوفر", 52.3759, 9.7320)
    )

    fun byId(id: String): City = all.firstOrNull { it.id == id } ?: all.first()
}

/** حالة الطقس الحالية + خمسة أيام. */
data class WeatherBundle(
    val cityId: String,
    val temp: Double,
    val feels: Double,
    val code: Int,
    val humidity: Int,
    val wind: Double,
    val isDay: Boolean,
    val days: List<Day>,
    val fetchedAt: Long
) {
    data class Day(val date: String, val code: Int, val min: Double, val max: Double)

    fun encode(): String = JSONObject().apply {
        put("cityId", cityId); put("temp", temp); put("feels", feels); put("code", code)
        put("humidity", humidity); put("wind", wind); put("isDay", isDay); put("fetchedAt", fetchedAt)
        put("days", org.json.JSONArray().apply {
            days.forEach { put(JSONObject().apply {
                put("date", it.date); put("code", it.code); put("min", it.min); put("max", it.max)
            }) }
        })
    }.toString()

    companion object {
        fun decode(raw: String?): WeatherBundle? = runCatching {
            if (raw.isNullOrEmpty()) return null
            val o = JSONObject(raw)
            WeatherBundle(
                cityId = o.getString("cityId"),
                temp = o.getDouble("temp"),
                feels = o.getDouble("feels"),
                code = o.getInt("code"),
                humidity = o.getInt("humidity"),
                wind = o.getDouble("wind"),
                isDay = o.optBoolean("isDay", true),
                days = o.getJSONArray("days").let { arr ->
                    (0 until arr.length()).map {
                        val d = arr.getJSONObject(it)
                        Day(d.getString("date"), d.getInt("code"), d.getDouble("min"), d.getDouble("max"))
                    }
                },
                fetchedAt = o.getLong("fetchedAt")
            )
        }.getOrNull()
    }
}

/** أكواد الطقس WMO → وصف عربي + أيقونة. */
object WeatherCodes {
    data class Info(val label: String, val icon: Int)

    fun info(code: Int, isDay: Boolean = true): Info = when (code) {
        0 -> Info(if (isDay) "صافٍ" else "صافٍ ليلاً", if (isDay) R.drawable.ic_w_clear else R.drawable.ic_w_moon)
        1, 2 -> Info("غائم جزئياً", R.drawable.ic_w_partly)
        3 -> Info("غائم", R.drawable.ic_w_cloud)
        45, 48 -> Info("ضباب", R.drawable.ic_w_fog)
        in 51..57 -> Info("رذاذ", R.drawable.ic_w_rain)
        in 61..67 -> Info("مطر", R.drawable.ic_w_rain)
        in 71..77 -> Info("ثلج", R.drawable.ic_w_snow)
        in 80..82 -> Info("زخات مطر", R.drawable.ic_w_rain)
        in 85..86 -> Info("زخات ثلج", R.drawable.ic_w_snow)
        in 95..99 -> Info("عاصفة رعدية", R.drawable.ic_w_storm)
        else -> Info("غائم", R.drawable.ic_w_cloud)
    }

    fun shortLabel(code: Int): String = when (code) {
        0 -> "صافي"
        1, 2 -> "جزئي"
        3 -> "غائم"
        45, 48 -> "ضباب"
        in 51..67, in 80..82 -> "مطر"
        in 71..77, in 85..86 -> "ثلج"
        in 95..99 -> "رعد"
        else -> "غائم"
    }
}

/**
 * جلب الطقس من Open-Meteo (واجهة مجانية) مع تخزين مؤقت 30 دقيقة
 * وعرض آخر قراءة عند انقطاع الإنترنت.
 */
object WeatherRepo {

    const val CACHE_MS = 30 * 60 * 1000L

    fun cached(context: Context, cityId: String): WeatherBundle? {
        val store = WidgetStore(context)
        return WeatherBundle.decode(store.weather(cityId))
    }

    fun isFresh(context: Context, cityId: String): Boolean {
        val store = WidgetStore(context)
        return System.currentTimeMillis() - store.weatherTs(cityId) < CACHE_MS
    }

    /** يجلب ويحدّث الكاش. يعيد null عند الفشل (مع بقاء القراءة القديمة كما هي). */
    suspend fun refresh(context: Context, city: City): WeatherBundle? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${city.lat}&longitude=${city.lon}" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=5"
            )
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            try {
                val text = conn.inputStream.bufferedReader().readText()
                val o = JSONObject(text)
                val cur = o.getJSONObject("current")
                val daily = o.getJSONObject("daily")
                val dates = daily.getJSONArray("time")
                val codes = daily.getJSONArray("weather_code")
                val mins = daily.getJSONArray("temperature_2m_min")
                val maxs = daily.getJSONArray("temperature_2m_max")
                val bundle = WeatherBundle(
                    cityId = city.id,
                    temp = cur.getDouble("temperature_2m"),
                    feels = cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m")),
                    code = cur.getInt("weather_code"),
                    humidity = cur.optInt("relative_humidity_2m", 0),
                    wind = cur.optDouble("wind_speed_10m", 0.0),
                    isDay = cur.optInt("is_day", 1) == 1,
                    days = (0 until dates.length()).map {
                        WeatherBundle.Day(
                            date = dates.getString(it),
                            code = codes.getInt(it),
                            min = mins.getDouble(it),
                            max = maxs.getDouble(it)
                        )
                    },
                    fetchedAt = System.currentTimeMillis()
                )
                WidgetStore(context).saveWeather(city.id, bundle.encode())
                bundle
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
