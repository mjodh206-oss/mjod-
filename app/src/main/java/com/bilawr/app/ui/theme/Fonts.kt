package com.bilawr.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bilawr.app.R

/** ألوان الهوية البصرية السورية. */
object BilawrColors {
    const val InkLong = 0xFF07090A      // أسود فحمي
    const val NightLong = 0xFF04211A    // أخضر ليلي عميق
    const val EmeraldLong = 0xFF0B6B4F  // أخضر زمردي
    const val GoldLong = 0xFFD4AF6A     // ذهبي دافئ
    const val IvoryLong = 0xFFF4EEDC    // عاجي
}

/** أنماط الخط الحر المتاحة (بحسب الخطوط المرفقة). */
enum class Calligraphy(val arabicLabel: String) {
    THULTH("ثلث"),
    DIYWANI("ديواني"),
    RUQAA("رقعة"),
    KUFI("كوفي"),
    NASKH("نسخ"),
    FARSI("فارسي"),
    TAJAWAL("تجوال"),
    PLEX("IBM Plex")
}

/**
 * الخطوط المضمّنة — كلها مفتوحة الترخيص (OFL).
 * ملاحظة ترخيص: خطّا الثلث والديواني ليس لهما بديل OFL على Google Fonts،
 * لذلك يُستخدم أقرب خط (أميري للنسخ، نستعليق للتدوير) حتى يُرفَّق خط مرخّص.
 */
fun calligraphyFontFamily(style: Calligraphy): FontFamily = when (style) {
    Calligraphy.RUQAA -> FontFamily(
        Font(R.font.aref_ruqaa_regular, FontWeight.Normal),
        Font(R.font.aref_ruqaa_bold, FontWeight.Bold)
    )
    Calligraphy.KUFI -> FontFamily(
        Font(R.font.reem_kufi, FontWeight.Normal),
        Font(R.font.reem_kufi, FontWeight.Bold)
    )
    Calligraphy.NASKH, Calligraphy.THULTH, Calligraphy.DIYWANI -> FontFamily(
        Font(R.font.amiri_regular, FontWeight.Normal),
        Font(R.font.amiri_bold, FontWeight.Bold)
    )
    Calligraphy.FARSI -> FontFamily(
        Font(R.font.nastaliq_urdu, FontWeight.Normal),
        Font(R.font.nastaliq_urdu, FontWeight.Bold)
    )
    Calligraphy.TAJAWAL -> FontFamily(
        Font(R.font.tajawal_regular, FontWeight.Normal),
        Font(R.font.tajawal_bold, FontWeight.Bold)
    )
    Calligraphy.PLEX -> FontFamily(
        Font(R.font.plex_arabic, FontWeight.Normal),
        Font(R.font.plex_arabic_semibold, FontWeight.Bold)
    )
}

/** الخط الافتراضي للواجهة. */
val UI_FONT: FontFamily = calligraphyFontFamily(Calligraphy.TAJAWAL)

/** خط العناوين والشعار (.slot الثلث). */
val DISPLAY_FONT: FontFamily = calligraphyFontFamily(Calligraphy.NASKH)
