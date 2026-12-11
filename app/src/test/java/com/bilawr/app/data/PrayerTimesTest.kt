package com.bilawr.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerTimesTest {

    private val lat = 33.51   // دمشق
    private val lon = 36.29

    private fun today(method: CalcMethod = CalcMethod.MWL, asr: AsrFactor = AsrFactor.STANDARD) =
        PrayerCalculator.computeToday(lat, lon, method, asr)

    @Test
    fun dhuhr_isSolarNoon_inDeviceTimezone() {
        val day = today()
        val tzOffsetMin = TimeZone.getDefault().rawOffset / 60000
        val expected = 720 - (lon / 15.0 * 60.0).toInt() + tzOffsetMin
        // مع همعة الزمن (±16 دقيقة)
        assertTrue("dhuhr=${day.dhuhr} expected≈$expected", kotlin.math.abs(day.dhuhr - expected) <= 20)
    }

    @Test
    fun prayers_areInChronologicalOrder() {
        val day = today()
        assertTrue("fajr=${day.fajr} dhuhr=${day.dhuhr}", day.fajr < day.dhuhr)
        assertTrue("dhuhr < asr", day.dhuhr < day.asr)
        assertTrue("asr < maghrib", day.asr < day.maghrib)
        assertTrue("maghrib < isha", day.maghrib < day.isha)
        assertTrue("fajr < sunrise", day.fajr < day.sunrise)
        assertTrue("sunrise < dhuhr", day.sunrise < day.dhuhr)
    }

    @Test
    fun hanafi_asr_isLaterThan_standard() {
        val standard = today(asr = AsrFactor.STANDARD)
        val hanafi = today(asr = AsrFactor.HANAFI)
        assertTrue("hanafi=${hanafi.asr} standard=${standard.asr}", hanafi.asr > standard.asr)
    }

    @Test
    fun next_returnsUpcomingPrayerName() {
        val day = today()
        val now = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) * 60 +
            Calendar.getInstance().get(Calendar.MINUTE)
        val (name, minutes, tomorrow) = PrayerCalculator.next(day, now)
        assertTrue("name=$name", name.isNotBlank())
        // غداً يُعاد بـ +1440 دقيقة
        assertTrue("minutes=$minutes tomorrow=$tomorrow", minutes in 0..48 * 60)
        if (tomorrow) assertTrue("tomorrow offset", minutes > 1440)
    }

    @Test
    fun progress_isBetweenZeroAndOne() {
        val day = today()
        val now = 12 * 60
        val p = PrayerCalculator.progress(day, now)
        assertTrue("progress=$p", p in 0f..1f)
    }

    @Test
    fun summer_hasEarlierSunriseAndLaterSunset() {
        val summer = PrayerCalculator.compute(lat, lon, 2026, 6, 21, CalcMethod.MWL)
        val winter = PrayerCalculator.compute(lat, lon, 2026, 12, 21, CalcMethod.MWL)
        assertTrue("summer=${summer.sunrise} winter=${winter.sunrise}", summer.sunrise < winter.sunrise)
        assertTrue("summer=${summer.maghrib} winter=${winter.maghrib}", summer.maghrib > winter.maghrib)
    }

    @Test
    fun compute_isDeterministic() {
        val a = PrayerCalculator.compute(lat, lon, 2026, 3, 15, CalcMethod.MWL)
        val b = PrayerCalculator.compute(lat, lon, 2026, 3, 15, CalcMethod.MWL)
        assertEquals(a, b)
    }
}
