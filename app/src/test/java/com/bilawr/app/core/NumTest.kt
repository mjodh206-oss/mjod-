package com.bilawr.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NumTest {

    @Test
    fun stringToArabicDigits_convertsAllDigits() {
        assertEquals("٠١٢٣٤٥٦٧٨٩", "0123456789".toArabicDigits())
        assertEquals("١٢:٣٠", "12:30".toArabicDigits())
        assertEquals("", "".toArabicDigits())
    }

    @Test
    fun intToArabicDigits_handlesNegative() {
        assertEquals("٧", 7.toArabicDigits())
        assertEquals("؜-٣", (-3).toArabicDigits())
    }

    @Test
    fun formatClock_12h_wrapsMidnightAndMidday() {
        assertEquals("١٢:٠٠", formatClock(0, 0, use24 = false, arabicDigits = true))
        assertEquals("١٢:٠٠", formatClock(12, 0, use24 = false, arabicDigits = true))
        assertEquals("١:٠٥", formatClock(1, 5, use24 = false, arabicDigits = true))
        assertEquals("١١:٥٩", formatClock(23, 59, use24 = false, arabicDigits = true))
        assertEquals("11:59", formatClock(23, 59, use24 = false, arabicDigits = false))
    }

    @Test
    fun formatClock_24h_usesArabicDigits() {
        assertEquals("٠٠:٣٠", formatClock(0, 30, use24 = true, arabicDigits = true))
        assertEquals("١٣:٠٠", formatClock(13, 0, use24 = true, arabicDigits = true))
        assertEquals("23:45", formatClock(23, 45, use24 = true, arabicDigits = false))
    }

    @Test
    fun clockSuffix_marksAmPm() {
        assertEquals("ص", clockSuffix(9, use24 = false, arabic = true))
        assertEquals("م", clockSuffix(15, use24 = false, arabic = true))
        assertEquals("", clockSuffix(15, use24 = true, arabic = true))
        assertEquals("AM", clockSuffix(9, use24 = false, arabic = false))
    }

    @Test
    fun formatDigits_respectsFlag() {
        assertEquals("٤٢", (42).formatDigits(arabic = true))
        assertEquals("42", (42).formatDigits(arabic = false))
        assertEquals("٣.٥", (3.5).formatDigits(arabic = true))
    }
}
