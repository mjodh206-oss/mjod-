package com.bilawr.app.data

/** التاريخ الهجري — حساب تабوري (مع تعديل يدوي ±2 يوم من الإعدادات). */

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    val monthName: String get() = MONTHS[month.coerceIn(1, 12) - 1]

    companion object {
        val MONTHS = listOf(
            "محرّم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوّال", "ذو القعدة", "ذو الحجّة"
        )
    }
}

object HijriCalendar {

    fun julianDay(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    /** تحويل ميلادي → هجري (خوارزمية الكويتية/التاريخ المدني الهجري). */
    fun fromGregorian(year: Int, month: Int, day: Int, adjustDays: Int = 0): HijriDate {
        var jd = julianDay(year, month, day) + adjustDays
        var l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val monthH = (24 * l) / 709
        val dayH = l - (709 * monthH) / 24
        val yearH = 30 * n + j - 30
        return HijriDate(yearH, monthH.coerceIn(1, 12), dayH.coerceIn(1, 30))
    }

    fun today(adjustDays: Int = 0): HijriDate {
        val c = java.util.Calendar.getInstance()
        return fromGregorian(
            c.get(java.util.Calendar.YEAR),
            c.get(java.util.Calendar.MONTH) + 1,
            c.get(java.util.Calendar.DAY_OF_MONTH),
            adjustDays
        )
    }

    /** أول يوم هجري لشهر/يوم معيّن يأتٍ خلال السنة القادمة (لحساب المناسبات). */
    fun nextOccurrence(month: Int, day: Int, adjustDays: Int = 0): java.util.Calendar? {
        val start = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        for (i in 0 until 400) {
            val c = (start.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, i) }
            val h = fromGregorian(
                c.get(java.util.Calendar.YEAR),
                c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH),
                adjustDays
            )
            if (h.month == month && h.day == day) return c
        }
        return null
    }
}
