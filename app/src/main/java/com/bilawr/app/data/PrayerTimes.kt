package com.bilawr.app.data

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** مواقيت الصلاة — حساب فلكي محلي بدون إنترنت (خوارزمية PrayTimes المعدَّلة). */

enum class CalcMethod(val label: String, val fajrAngle: Double, val ishaAngle: Double?, val ishaMinutes: Int?) {
    MWL("رابطة العالم الإسلامي", 18.0, 17.0, null),
    EGYPT("الهيئة المصرية العامة للمساحة", 19.5, 17.5, null),
    KARACHI("جامعة العلوم الإسلامية — كراتشي", 18.0, 18.0, null),
    UMM_AL_QURA("أم القرى — مكة", 18.5, null, 90),
    DUBAI("دبي", 18.2, 18.2, null),
    KUWAIT("الكويت", 18.0, 17.5, null),
    QATAR("قطر", 18.0, null, 90),
    MOONSIGHTING("الرؤية الشرعية", 18.0, 18.0, null),
    SINGAPORE("سنغافورة", 20.0, 18.0, null),
    TURKEY("ديانت — تركيا", 18.0, 17.0, null)
}

enum class AsrFactor(val label: String, val value: Double) {
    STANDARD("الجمهور", 1.0),
    HANAFI("الحنفية", 2.0)
}

data class PrayerTimes(
    /** بالدقائق من منتصف الليل المحلي */
    val fajr: Int,
    val sunrise: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int
) {
    companion object {
        val NAMES = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
        val PRAYER_NAMES = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")
    }
}

object PrayerCalculator {

    private const val DEG = Math.PI / 180.0
    private fun dsin(d: Double) = sin(d * DEG)
    private fun dcos(d: Double) = cos(d * DEG)
    private fun dtan(d: Double) = tan(d * DEG)
    private fun darcsin(x: Double) = asin(x) / DEG
    private fun darccos(x: Double) = kotlin.math.acos(x) / DEG
    private fun darccot(x: Double) = Math.atan(1.0 / x) / DEG
    private fun darctan2(y: Double, x: Double) = atan2(y, x) / DEG

    private fun fixAngle(a: Double): Double {
        var v = a % 360.0
        if (v < 0) v += 360.0
        return v
    }

    private fun fixHour(a: Double): Double {
        var v = a % 24.0
        if (v < 0) v += 24.0
        return v
    }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = kotlin.math.floor(y / 100.0)
        val b = 2 - a + kotlin.math.floor(a / 4.0)
        return kotlin.math.floor(365.25 * (y + 4716)) + kotlin.math.floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** [الميل، معادلة الزمن بالساعات] */
    private fun sunPosition(jd: Double): DoubleArray {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
        val decl = darcsin(dsin(e) * dsin(l))
        val eqt = q / 15.0 - ra
        return doubleArrayOf(decl, eqt)
    }

    fun compute(
        latitude: Double,
        longitude: Double,
        year: Int,
        month: Int,
        day: Int,
        method: CalcMethod,
        asrFactor: AsrFactor = AsrFactor.STANDARD
    ): PrayerTimes {
        val jd = julian(year, month, day) - longitude / (15.0 * 24.0)
        val pos = sunPosition(jd)
        val decl = pos[0]
        val eqt = pos[1]

        // الظهر الشمسي (بتوقيت UTC)، ثم يُحوَّل لتوقيت الجهاز
        val noonRaw = fixHour(12.0 - eqt)
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val shift = tz - longitude / 15.0

        fun angleTime(angle: Double, rise: Boolean): Double {
            val v = darccos(
                (-dsin(angle) - dsin(decl) * dsin(latitude)) / (dcos(decl) * dcos(latitude))
            ) / 15.0
            return noonRaw + (if (rise) -v else v)
        }

        val fajrH = angleTime(method.fajrAngle, rise = true)
        val sunriseH = angleTime(0.833, rise = true)
        val sunsetH = angleTime(0.833, rise = false)
        val ishaH = when {
            method.ishaMinutes != null -> sunsetH + method.ishaMinutes / 60.0
            else -> angleTime(method.ishaAngle ?: 17.0, rise = false)
        }
        // العصر: زاوية ظل العامل ثم أخذ قاطع الظل
        val asrAngle = -darccot(asrFactor.value + dtan(abs(decl - latitude)))
        val asrH = noonRaw + darccos(
            (-dsin(asrAngle) - dsin(decl) * dsin(latitude)) / (dcos(decl) * dcos(latitude))
        ) / 15.0

        fun toMinutes(h: Double): Int {
            val local = h + shift
            val m = Math.round(local * 60).toInt()
            return ((m % 1440) + 1440) % 1440
        }

        return PrayerTimes(
            fajr = toMinutes(fajrH),
            sunrise = toMinutes(sunriseH),
            dhuhr = toMinutes(noonRaw + 1.0 / 60.0),
            asr = toMinutes(asrH),
            maghrib = toMinutes(sunsetH + 1.0 / 60.0),
            isha = toMinutes(ishaH)
        )
    }

    fun computeToday(latitude: Double, longitude: Double, method: CalcMethod, asrFactor: AsrFactor = AsrFactor.STANDARD): PrayerTimes {
        val c = Calendar.getInstance()
        return compute(
            latitude, longitude,
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH),
            method, asrFactor
        )
    }

    /** الصلاة القادمة: (الاسم، الدقيقة من منتصف الليل، هل هي غداً). */
    fun next(times: PrayerTimes, nowMinutes: Int): Triple<String, Int, Boolean> {
        val list = listOf(
            Triple("الفجر", times.fajr, false),
            Triple("الظهر", times.dhuhr, false),
            Triple("العصر", times.asr, false),
            Triple("المغرب", times.maghrib, false),
            Triple("العشاء", times.isha, false)
        )
        list.firstOrNull { it.second > nowMinutes }?.let { return it }
        return Triple("الفجر", times.fajr + 1440, true)
    }

    /** تقدّم الصلاة بين الصلاتين 0..1 */
    fun progress(times: PrayerTimes, nowMinutes: Int): Float {
        val marks = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
        var start = 0
        var end = 1440
        if (nowMinutes >= times.isha) {
            start = times.isha
            end = times.fajr + 1440
        } else if (nowMinutes < times.fajr) {
            start = 0
            end = times.fajr
        } else {
            for (i in marks.indices) {
                if (nowMinutes >= marks[i]) start = marks[i]
                if (nowMinutes < marks[i]) { end = marks[i]; break }
            }
        }
        val span = (end - start).coerceAtLeast(1)
        return ((nowMinutes - start).toFloat() / span).coerceIn(0f, 1f)
    }
}
