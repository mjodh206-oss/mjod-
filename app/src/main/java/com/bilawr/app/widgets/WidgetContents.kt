package com.bilawr.app.widgets

import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import com.bilawr.app.R
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.core.WidgetType
import com.bilawr.app.core.formatClock
import com.bilawr.app.core.toArabicDigits
import com.bilawr.app.data.Content
import com.bilawr.app.data.Settings
import com.bilawr.app.data.WeatherCodes
import com.bilawr.app.data.PrayerCalculator
import com.bilawr.app.data.PrayerTimes

/** محتوى الودجت داخل Glance — مرآة للمعاينة الحيّة في التطبيق. */
@androidx.compose.runtime.Composable
internal fun WidgetBody(type: WidgetType, design: WidgetDesign, snap: Snapshot, settings: Settings) {
    GlanceCardBox(design) {
        when (type) {
            WidgetType.CLOCK ->
                if (design.analog && !(design.faceB && snap.faceB)) AnalogFaceBody(design, snap)
                else DigitalBody(design, snap, settings, flip = design.faceB)

            WidgetType.DATE -> DateBody(design, snap, settings)
            WidgetType.PRAYER -> PrayerBody(design, snap, settings)
            WidgetType.WEATHER -> WeatherBody(design, snap, settings)
            WidgetType.QUOTE -> QuoteBody(design, snap)
            WidgetType.DHIKR -> DhikrBody(design, snap)
            WidgetType.BATTERY -> BatteryBody(design, snap)
            WidgetType.OCCASION -> OccasionBody(design, snap)
            WidgetType.SHORTCUT -> ShortcutBody(design)
        }
    }
}

// ── مساعدات ──

private fun digits(v: Int, settings: Settings): String =
    if (settings.arabicDigits) v.toArabicDigits() else v.toString()

private fun timeStr(settings: Settings, h: Int, m: Int, s: Int = 0, showSec: Boolean = false): String =
    formatClock(h, m, settings.time24, settings.arabicDigits, showSec, s)

private fun remainStr(remainMin: Int, settings: Settings): String {
    val h = remainMin / 60
    val m = remainMin % 60
    return if (h > 0) "${digits(h, settings)} س ${digits(m, settings)} د"
    else "${digits(m, settings)} د"
}

private val GREG_MONTHS = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)
private val WEEK_DAYS = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

// ── الساعة التناظرية ──

@androidx.compose.runtime.Composable
private fun AnalogFaceBody(design: WidgetDesign, snap: Snapshot) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val wPx = (size.width.value * density).toInt()
    val hPx = (size.height.value * density).toInt()
    val face = Bitmaps.clockFace(
        context, design, wPx, hPx,
        snap.now.get(java.util.Calendar.HOUR_OF_DAY),
        snap.now.get(java.util.Calendar.MINUTE),
        snap.now.get(java.util.Calendar.SECOND),
        design.showSeconds
    )
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(provider = ImageProvider(face), contentDescription = "ساعة", modifier = GlanceModifier.fillMaxSize())
        GText(
            text = "بلّور", design = design, sizeSp = 9f, color = design.accent,
            maxLines = 1,
            modifier = GlanceModifier.padding(top = (size.height.value * 0.72f).dp)
        )
    }
}

// ── الساعة الرقمية ──

@androidx.compose.runtime.Composable
private fun DigitalBody(design: WidgetDesign, snap: Snapshot, settings: Settings, flip: Boolean) {
    val now = snap.now
    val time = timeStr(
        settings,
        now.get(java.util.Calendar.HOUR_OF_DAY),
        now.get(java.util.Calendar.MINUTE),
        now.get(java.util.Calendar.SECOND),
        design.showSeconds
    )
    val dateParts = mutableListOf<String>()
    if (design.showWeekday) dateParts += WEEK_DAYS[now.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    if (design.showGregorian) dateParts += "${digits(now.get(java.util.Calendar.DAY_OF_MONTH), settings)} ${GREG_MONTHS[now.get(java.util.Calendar.MONTH)]}"
    if (design.showHijri) dateParts += "${digits(snap.hijri.day, settings)} ${snap.hijri.monthName} ${digits(snap.hijri.year, settings)} هـ"

    val flipModifier = if (flip) GlanceModifier.clickable(actionRunCallback<FlipFaceAction>()) else GlanceModifier
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        GText(time, design, 34f * design.fontScale, design.fg, maxLines = 1)
        if (dateParts.isNotEmpty()) {
            GText(dateParts.joinToString("  ·  "), design, 11f * design.fontScale, design.accent, maxLines = 1, modifier = flipModifier)
        }
    }
}

// ── التاريخ ──

@androidx.compose.runtime.Composable
private fun DateBody(design: WidgetDesign, snap: Snapshot, settings: Settings) {
    val now = snap.now
    val flipModifier = if (design.faceB) GlanceModifier.clickable(actionRunCallback<FlipFaceAction>()) else GlanceModifier

    if (design.variant == "strip") {
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            GText(WEEK_DAYS[now.get(java.util.Calendar.DAY_OF_WEEK) - 1], design, 11f, design.accent, maxLines = 1, maxWidthDp = 60f)
            GText(
                "${digits(now.get(java.util.Calendar.DAY_OF_MONTH), settings)} ${GREG_MONTHS[now.get(java.util.Calendar.MONTH)]}",
                design, 13f * design.fontScale, design.fg, maxLines = 1, maxWidthDp = 90f
            )
            if (design.showHijri) {
                GText(
                    "${digits(snap.hijri.day, settings)} ${snap.hijri.monthName}",
                    design, 11f, design.accent, maxLines = 1, maxWidthDp = 80f, modifier = flipModifier
                )
            }
        }
        return
    }

    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        GText(
            digits(now.get(java.util.Calendar.DAY_OF_MONTH), settings),
            design, 42f * design.fontScale, design.fg, maxLines = 1
        )
        GText(
            "${WEEK_DAYS[now.get(java.util.Calendar.DAY_OF_WEEK) - 1]} · ${GREG_MONTHS[now.get(java.util.Calendar.MONTH)]}",
            design, 11.5f, design.fg, maxLines = 1
        )
        if (design.showHijri) {
            GText(
                "${digits(snap.hijri.day, settings)} ${snap.hijri.monthName} ${digits(snap.hijri.year, settings)} هـ",
                design, 12.5f * design.fontScale, design.accent, maxLines = 1, modifier = flipModifier
            )
        }
    }
}

// ── الصلاة ──

@androidx.compose.runtime.Composable
private fun PrayerBody(design: WidgetDesign, snap: Snapshot, settings: Settings) {
    val times = snap.prayers
    if (times == null) {
        GText("مواقيت الصلاة", design, 13f, design.fg, maxLines = 1)
        return
    }
    val nowMin = snap.now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + snap.now.get(java.util.Calendar.MINUTE)
    val (nextName, nextMin, tomorrow) = PrayerCalculator.next(times, nowMin)

    when (design.variant) {
        "next" -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            GText("الصلاة القادمة", design, 11f, design.accent, maxLines = 1)
            GText(nextName, design, 30f * design.fontScale, design.fg, maxLines = 1)
            GText("متبقي ${remainStr(nextMin - nowMin, settings)}", design, 12.5f, design.accent, maxLines = 1)
            if (design.showCity) {
                GText(com.bilawr.app.data.Cities.byId(settings.cityId).name, design, 10f, design.fg, maxLines = 1)
            }
        }
        "progress" -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            GText(
                "$nextName · ${timeStr(settings, nextMin / 60, nextMin % 60)}",
                design, 13f, design.fg, maxLines = 1
            )
            val p = PrayerCalculator.progress(times, nowMin)
            val context = LocalContext.current
            val density = context.resources.displayMetrics.density
            val size = LocalSize.current
            val wPx = ((size.width.value - 20f) * density).toInt()
            val bar = Bitmaps.progressBar(context, p, wPx, (7 * density).toInt(), design.accent, design.fg or 0x30000000L)
            Image(
                provider = ImageProvider(bar),
                contentDescription = "تقدّم الصلاة",
                modifier = GlanceModifier.fillMaxWidth().height(7.dp)
            )
            GText(
                "${timeStr(settings, times.fajr / 60, times.fajr % 60)} ← ${timeStr(settings, times.isha / 60, times.isha % 60)}",
                design, 10f, design.fg, maxLines = 1
            )
        }
        "dual" -> {
            val cellW = (LocalSize.current.width.value - 16f) / 2f
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
            Column(modifier = GlanceModifier.width(cellW.dp), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                GText("الشروق", design, 11f, design.accent, maxLines = 1, maxWidthDp = cellW - 6f)
                GText(
                    timeStr(settings, times.sunrise / 60, times.sunrise % 60),
                    design, 20f * design.fontScale, design.fg, maxLines = 1, maxWidthDp = 80f
                )
            }
            Column(modifier = GlanceModifier.width(cellW.dp), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                GText(if (tomorrow) "الفجر غداً" else nextName, design, 11f, design.accent, maxLines = 1, maxWidthDp = cellW - 6f)
                GText(
                    timeStr(settings, nextMin / 60, nextMin % 60),
                    design, 20f * design.fontScale, design.fg, maxLines = 1, maxWidthDp = cellW - 6f
                )
            }
            }
        }
        else -> {
            val sz = LocalSize.current
            if (sz.width.value < 150f) {
                // عرض صغير: الصلاة القادمة فقط
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    GText(nextName, design, 24f * design.fontScale, design.fg, maxLines = 1)
                    GText(timeStr(settings, nextMin / 60, nextMin % 60), design, 16f, design.accent, maxLines = 1)
                }
            } else {
            val cellW = (sz.width.value - 12f) / 5f
            Row(
                modifier = GlanceModifier.fillMaxSize().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
            val mins = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            PrayerTimes.PRAYER_NAMES.forEachIndexed { i, name ->
                val isNext = name == nextName && !tomorrow
                Column(modifier = GlanceModifier.width(cellW.dp), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    GText(
                        name, design, 10f,
                        if (isNext) design.accent else design.fg,
                        maxLines = 1, maxWidthDp = cellW - 4f
                    )
                    GText(
                        timeStr(settings, mins[i] / 60, mins[i] % 60), design, 11.5f,
                        if (isNext) design.accent else design.fg,
                        maxLines = 1, maxWidthDp = cellW - 4f
                    )
                }
            }
            }
            }
        }
    }
}

// ── الطقس ──

@androidx.compose.runtime.Composable
private fun WeatherBody(design: WidgetDesign, snap: Snapshot, settings: Settings) {
    val weather = snap.weather
    val imperial = settings.units == "imperial"
    fun t(c: Double): Int = (if (imperial) c * 9 / 5 + 32 else c).toInt()
    val city = com.bilawr.app.data.Cities.byId(settings.cityId)

    if (weather == null) {
        Column(
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Image(provider = ImageProvider(R.drawable.ic_w_cloud), contentDescription = null, modifier = GlanceModifier.size(34.dp))
            GText("الطقس", design, 12f, design.fg, maxLines = 1)
        }
        return
    }

    if (design.variant == "fiveday") {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {
            val headW = LocalSize.current.width.value - 16f
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                GText(
                    "${digits(t(weather.temp), settings)}° · ${WeatherCodes.info(weather.code, weather.isDay).label}",
                    design, 12f, design.fg, maxLines = 1, maxWidthDp = headW * 0.64f
                )
                if (design.showCity) GText(city.name, design, 10f, design.accent, maxLines = 1, maxWidthDp = headW * 0.34f)
            }
            val cellW = (LocalSize.current.width.value - 16f) / 5f
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                weather.days.take(5).forEach { day ->
                    Column(modifier = GlanceModifier.width(cellW.dp), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                        GText(day.date.takeLast(5).replace("-", "/").toArabicDigits(), design, 9f, design.fg, maxLines = 1, maxWidthDp = cellW - 3f)
                        Image(provider = ImageProvider(WeatherCodes.info(day.code).icon), contentDescription = null, modifier = GlanceModifier.size(18.dp))
                        GText("${digits(t(day.max), settings)}°", design, 10f, design.fg, maxLines = 1, maxWidthDp = cellW - 3f)
                        GText("${digits(t(day.min), settings)}°", design, 9f, design.fg, maxLines = 1, maxWidthDp = cellW - 3f)
                    }
                }
            }
        }
        return
    }

    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            modifier = GlanceModifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                GText("${digits(t(weather.temp), settings)}°", design, 38f * design.fontScale, design.fg, maxLines = 1, maxWidthDp = 110f)
                GText(WeatherCodes.info(weather.code, weather.isDay).label, design, 11f, design.accent, maxLines = 1, maxWidthDp = 110f)
                if (design.showCity) GText(city.name, design, 10f, design.fg, maxLines = 1, maxWidthDp = 110f)
            }
            Image(
                provider = ImageProvider(WeatherCodes.info(weather.code, weather.isDay).icon),
                contentDescription = WeatherCodes.info(weather.code, weather.isDay).label,
                modifier = GlanceModifier.size(44.dp)
            )
        }
    }
}

// ── الاقتباسات ──

@androidx.compose.runtime.Composable
private fun QuoteBody(design: WidgetDesign, snap: Snapshot) {
    val item = snap.quote
    val flipModifier = GlanceModifier.clickable(actionRunCallback<NextQuoteAction>())
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        GText(item.text, design, 13f * design.fontScale, design.fg, maxLines = 6, modifier = flipModifier)
        GText(item.source, design, 10f, design.accent, maxLines = 1)
    }
}

// ── الأذكار ──

@androidx.compose.runtime.Composable
private fun DhikrBody(design: WidgetDesign, snap: Snapshot) {
    if (design.variant == "counter") {
        val tasbih = Content.tasbih[0]
        val tap = GlanceModifier.clickable(actionRunCallback<DhikrTapAction>())
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            GText(tasbih.text, design, 14f * design.fontScale, design.fg, maxLines = 1, modifier = tap)
            GText(
                "${digits(snap.dhikrCount, settings = Settings())} / ${tasbih.count.toArabicDigits()}",
                design, 22f * design.fontScale, design.accent, maxLines = 1, modifier = tap
            )
        }
        return
    }
    val items = Content.dhikrFor(design.variant)
    val current = items[snap.quoteIndex % items.size]
    val tap = GlanceModifier.clickable(actionRunCallback<NextQuoteAction>())
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 9.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        GText(current.text, design, 11.5f * design.fontScale, design.fg, maxLines = 7, modifier = tap)
        GText("${current.source} · ١/${items.size.toArabicDigits()}", design, 9.5f, design.accent, maxLines = 1)
    }
}

// ── البطارية ──

@androidx.compose.runtime.Composable
private fun BatteryBody(design: WidgetDesign, snap: Snapshot) {
    val pct = snap.battery.coerceIn(0, 100)
    val color = when {
        pct <= 15 -> 0xFFE57373L
        pct <= 35 -> 0xFFFFB74DL
        else -> design.accent
    }
    val pctText = if (pct == 100) "١٠٠٪" else "${pct.toArabicDigits()}٪"

    when (design.variant) {
        "bar" -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                GText("البطارية", design, 11f, design.fg, maxLines = 1, maxWidthDp = 70f)
                GText(pctText, design, 13f, color, maxLines = 1, maxWidthDp = 70f)
            }
            val context = LocalContext.current
            val density = context.resources.displayMetrics.density
            val size = LocalSize.current
            val wPx = ((size.width.value - 20f) * density).toInt()
            val bar = Bitmaps.progressBar(context, pct / 100f, wPx, (12 * density).toInt(), color, design.fg or 0x28000000L)
            Image(provider = ImageProvider(bar), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(12.dp))
        }
        "digital" -> Column(
            modifier = GlanceModifier.fillMaxSize(),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            GText(pctText, design, 40f * design.fontScale, color, maxLines = 1)
            GText("من الطاقة", design, 11f, design.fg, maxLines = 1)
        }
        else -> {
            val context = LocalContext.current
            val size = LocalSize.current
            val density = context.resources.displayMetrics.density
            val wPx = (size.width.value * density).toInt()
            val hPx = (size.height.value * density).toInt()
            val ring = Bitmaps.batteryRing(context, pct, wPx, hPx, color, design.fg or 0x28000000L)
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(provider = ImageProvider(ring), contentDescription = "البطارية $pctText", modifier = GlanceModifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    GText(pctText, design, 26f * design.fontScale, color, maxLines = 1)
                    GText("البطارية", design, 10f, design.fg, maxLines = 1)
                }
            }
        }
    }
}

// ── المناسبات ──

@androidx.compose.runtime.Composable
private fun OccasionBody(design: WidgetDesign, snap: Snapshot) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        val days = snap.occasionDays
        if (days != null) {
            GText(days.toArabicDigits(), design, 40f * design.fontScale, design.fg, maxLines = 1)
            val label = when (days) {
                0 -> "اليوم"
                1 -> "يوم باقٍ"
                2 -> "يومان باقيان"
                else -> "يوم على"
            }
            GText(label, design, 11f, design.accent, maxLines = 1)
        } else {
            GText("حدّد تاريخ المناسبة", design, 13f, design.accent, maxLines = 1)
        }
        if (snap.occasionTitle.isNotEmpty()) {
            GText(snap.occasionTitle, design, 13.5f * design.fontScale, design.fg, maxLines = 1)
        }
        if (snap.occasionDateLine.isNotEmpty()) {
            GText(snap.occasionDateLine, design, 10f, design.fg, maxLines = 1)
        }
    }
}

// ── الاختصارات ──

@androidx.compose.runtime.Composable
private fun ShortcutBody(design: WidgetDesign) {
    val icons = listOf(
        R.drawable.ic_shortcut_call to "اتصال",
        R.drawable.ic_shortcut_mail to "بريد",
        R.drawable.ic_shortcut_place to "خريطة",
        R.drawable.ic_shortcut_home to "منزل"
    )
    val sz = LocalSize.current
    val cellW = (sz.width.value - 12f) / 4f
    val showLabels = design.variant != "row" && sz.width.value >= 150f
    Row(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 6.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        icons.forEach { (res, label) ->
            Column(modifier = GlanceModifier.width(cellW.dp), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                Box(
                    modifier = GlanceModifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(res),
                        contentDescription = label,
                        modifier = GlanceModifier.size(22.dp)
                    )
                }
                if (showLabels) {
                    GText(label, design, 9f, design.accent, maxLines = 1, maxWidthDp = cellW - 2f)
                }
            }
        }
    }
}
