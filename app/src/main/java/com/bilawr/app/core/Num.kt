package com.bilawr.app.core

/** أرقام عربية-هندية ومساعدات تنسيق. */

private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

fun Int.toArabicDigits(): String {
    val abs = kotlin.math.abs(this)
    val s = abs.toString().map { c -> if (c in '0'..'9') ARABIC_DIGITS[c - '0'] else c }.joinToString("")
    return (if (this < 0) "؜-" else "") + s
}

fun String.toArabicDigits(): String =
    map { c -> if (c in '0'..'9') ARABIC_DIGITS[c - '0'] else c }.joinToString("")

/** يحوّل الأرقام إلى اللاتينية أو العربية-الهندية حسب الإعداد. */
fun Number.formatDigits(arabic: Boolean): String {
    val s = when (this) {
        is Double -> if (this % 1.0 == 0.0) this.toLong().toString() else "%.1f".format(this)
        else -> toString()
    }
    return if (arabic) s.toArabicDigits() else s
}

/** ساعة ودقيقة بصيغة 12 أو 24 وأرقام عربية أو لاتينية. */
fun formatClock(hour: Int, minute: Int, use24: Boolean, arabicDigits: Boolean, withSeconds: Boolean = false, second: Int = 0): String {
    val h24 = ((hour % 24) + 24) % 24
    val h = if (use24) h24 else when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val base = if (use24) String.format("%02d:%02d", h24, minute) else String.format("%d:%02d", h, minute)
    val withSec = if (withSeconds) "$base:${String.format("%02d", second)}" else base
    return if (arabicDigits) withSec.toArabicDigits() else withSec
}

/** ١٢:٣٤ ص / م — بدون صيغة 24. */
fun clockSuffix(hour: Int, use24: Boolean, arabic: Boolean): String = when {
    use24 -> ""
    hour < 12 -> if (arabic) "ص" else "AM"
    else -> if (arabic) "م" else "PM"
}

fun Long.toTimeMillis(h: Int, m: Int, s: Int = 0): Long {
    val cal = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, h)
        set(java.util.Calendar.MINUTE, m)
        set(java.util.Calendar.SECOND, s)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
