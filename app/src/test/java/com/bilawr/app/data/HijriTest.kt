package com.bilawr.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HijriTest {

    @Test
    fun julianDay_ofKnownEpoch() {
        // 2000-01-01 = JD2451545 (epoch of J2000.0)
        assertEquals(2451545, HijriCalendar.julianDay(2000, 1, 1))
    }

    @Test
    fun julianDay_ofUnixEpoch() {
        // 1970-01-01 = JD2440588
        assertEquals(2440588, HijriCalendar.julianDay(1970, 1, 1))
    }

    @Test
    fun fromGregorian_keepsConsecutiveDaysClose() {
        val a = HijriCalendar.fromGregorian(2026, 12, 11, 0)
        val b = HijriCalendar.fromGregorian(2026, 12, 12, 0)
        val diff = (b.year - a.year) * 354 + (b.month - a.month) * 30 + (b.day - a.day)
        assertTrue("diff=$diff", diff in -1..2)
    }

    @Test
    fun today_isInValidRange() {
        val h = HijriCalendar.today(0)
        assertTrue("year=${h.year}", h.year in 1400..1600)
        assertTrue("month=${h.month}", h.month in 1..12)
        assertTrue("day=${h.day}", h.day in 1..30)
        assertTrue("monthName=${h.monthName}", h.monthName.isNotBlank())
    }

    @Test
    fun nextOccurrence_returnsUpcomingDate() {
        val cal = HijriCalendar.nextOccurrence(9, 1, 0) // رأس السنة الهجرية
        assertNotNull("cal", cal)
        val now = java.util.Calendar.getInstance()
        assertTrue("must be within a year from now", cal!!.timeInMillis >= now.timeInMillis - 2 * 86400000L)
        assertTrue("must not be far future", cal.timeInMillis <= now.timeInMillis + 370 * 86400000L)
    }

    @Test
    fun adjustShiftsTheDate() {
        val base = HijriCalendar.fromGregorian(2026, 12, 11, 0)
        val plus = HijriCalendar.fromGregorian(2026, 12, 11, 1)
        val diff = (plus.year - base.year) * 354 + (plus.month - base.month) * 30 + (plus.day - base.day)
        assertTrue("diff=$diff", diff in 0..2)
    }
}
