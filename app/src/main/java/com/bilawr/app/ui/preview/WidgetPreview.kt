package com.bilawr.app.ui.preview

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bilawr.app.R
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.core.WidgetType
import com.bilawr.app.core.formatClock
import com.bilawr.app.core.toArabicDigits
import com.bilawr.app.data.CalcMethod
import com.bilawr.app.data.Cities
import com.bilawr.app.data.Content
import com.bilawr.app.data.HijriCalendar
import com.bilawr.app.data.PrayerCalculator
import com.bilawr.app.data.AsrFactor
import com.bilawr.app.data.PrayerTimes
import com.bilawr.app.data.Settings
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.WeatherBundle
import com.bilawr.app.data.WeatherCodes
import com.bilawr.app.data.WeatherRepo
import com.bilawr.app.ui.components.GlassCard
import com.bilawr.app.ui.theme.calligraphyFontFamily
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

private val GREG_MONTHS = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)
private val WEEK_DAYS = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

/**
 * معاينة حيّة للودجت — نفس المحتوى الفعلي الذي يظهر على الشاشة.
 * `width`/`height` تحدّدان الحجم؛ المحتوى يتكيّف مع المقاس.
 */
@Composable
fun WidgetPreview(
    design: WidgetDesign,
    modifier: Modifier = Modifier,
    live: Boolean = true
) {
    val context = LocalContext.current
    val settings by SettingsRepo(context).settings.collectAsState(initial = Settings())

    val now by produceState(initialValue = Calendar.getInstance()) {
        while (live) {
            value = Calendar.getInstance()
            delay(if (design.showSeconds || design.type == WidgetType.CLOCK) 1000 else 15_000)
        }
    }

    val city = remember(settings.cityId) { Cities.byId(settings.cityId) }
    val prayers = remember(city.id, settings.calcMethod, settings.asrHanafi, now.get(Calendar.DAY_OF_YEAR)) {
        runCatching {
            PrayerCalculator.computeToday(
                city.lat, city.lon,
                runCatching { CalcMethod.valueOf(settings.calcMethod) }.getOrDefault(CalcMethod.MWL),
                if (settings.asrHanafi) AsrFactor.HANAFI else AsrFactor.STANDARD
            )
        }.getOrNull()
    }
    val hijri = remember(now.get(Calendar.DAY_OF_YEAR), settings.hijriAdjust) {
        HijriCalendar.fromGregorian(
            now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
            settings.hijriAdjust
        )
    }

    var weather by remember { androidx.compose.runtime.mutableStateOf<WeatherBundle?>(null) }
    LaunchedEffect(city.id) {
        weather = WeatherRepo.cached(context, city.id)
        if (weather == null || !WeatherRepo.isFresh(context, city.id)) {
            WeatherRepo.refresh(context, city)?.let { weather = it }
        }
    }

    val battery by produceState(initialValue = readBattery(context)) {
        while (true) {
            value = readBattery(context)
            delay(30_000)
        }
    }

    GlassCard(design = design, modifier = modifier.fillMaxSize(), contentPadding = 10.dp) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val k = (min(maxWidth.value, maxHeight.value) / 150f).coerceIn(0.45f, 3.2f)
            when (design.type) {
                WidgetType.CLOCK ->
                    if (design.analog) AnalogClock(design, now, k)
                    else DigitalClock(design, now, settings, hijri, k)

                WidgetType.DATE -> DateBlock(design, now, hijri, settings, k)
                WidgetType.PRAYER -> PrayerBlock(design, prayers, now, settings, city.name, k)
                WidgetType.WEATHER -> WeatherBlock(design, weather, city.name, settings, k)
                WidgetType.QUOTE -> QuoteBlock(design, k)
                WidgetType.DHIKR -> DhikrBlock(design, k)
                WidgetType.BATTERY -> BatteryBlock(design, battery, k)
                WidgetType.OCCASION -> OccasionBlock(design, settings, k)
                WidgetType.SHORTCUT -> ShortcutBlock(design, k)
            }
        }
    }
}

// ─────────────────────────── الساعة التناظرية ───────────────────────────

@Composable
private fun AnalogClock(design: WidgetDesign, now: Calendar, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = min(size.width, size.height) / 2f - 4f
            // علامات الساعات
            for (i in 0 until 12) {
                val a = Math.toRadians((i * 30 - 90).toDouble())
                val outer = Offset(c.x + r * 0.94f * kotlin.math.cos(a).toFloat(), c.y + r * 0.94f * kotlin.math.sin(a).toFloat())
                val innerR = if (i % 3 == 0) 0.80f else 0.87f
                val inner = Offset(c.x + r * innerR * kotlin.math.cos(a).toFloat(), c.y + r * innerR * kotlin.math.sin(a).toFloat())
                drawLine(
                    color = if (i % 3 == 0) accent else fg.copy(alpha = 0.55f),
                    start = inner, end = outer,
                    strokeWidth = if (i % 3 == 0) r * 0.045f else r * 0.022f,
                    cap = StrokeCap.Round
                )
            }
            val minute = now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
            val hour = (now.get(Calendar.HOUR_OF_DAY) % 12) + minute / 60f
            fun hand(angleDeg: Float, len: Float, color: Color, width: Float) {
                val a = Math.toRadians((angleDeg - 90).toDouble())
                drawLine(
                    color = color,
                    start = c,
                    end = Offset(c.x + len * kotlin.math.cos(a).toFloat(), c.y + len * kotlin.math.sin(a).toFloat()),
                    strokeWidth = width,
                    cap = StrokeCap.Round
                )
            }
            hand(hour * 30f, r * 0.48f, fg, r * 0.055f)
            hand(minute * 6f, r * 0.72f, fg, r * 0.040f)
            if (design.showSeconds) {
                hand(now.get(Calendar.SECOND) * 6f, r * 0.80f, accent, r * 0.018f)
            }
            drawCircle(color = accent, radius = r * 0.055f, center = c)
            drawCircle(color = fg, radius = r * 0.022f, center = c)
        }
        Text(
            text = "بلّور",
            color = accent.copy(alpha = 0.85f),
            fontSize = (9f * k * design.fontScale).sp,
            fontFamily = calligraphyFontFamily(design.style),
            fontWeight = if (design.bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (8f * k).dp)
        )
    }
}

// ─────────────────────────── الساعة الرقمية ───────────────────────────

@Composable
private fun DigitalClock(
    design: WidgetDesign, now: Calendar, settings: Settings,
    hijri: com.bilawr.app.data.HijriDate, k: Float
) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val weight = if (design.bold) FontWeight.Bold else FontWeight.Normal
    val time = formatClock(
        now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
        settings.time24, settings.arabicDigits, design.showSeconds, now.get(Calendar.SECOND)
    )
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = time,
            color = fg,
            fontSize = (38f * k * design.fontScale).sp,
            fontFamily = font,
            fontWeight = weight,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        if (design.showWeekday || design.showGregorian || design.showHijri) {
            Spacer(Modifier.height((4f * k).dp))
            Text(
                text = dateLine(design, now, hijri, settings, separator = "  ·  "),
                color = accent,
                fontSize = (11f * k * design.fontScale).sp,
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

private fun dateLine(
    design: WidgetDesign, now: Calendar, hijri: com.bilawr.app.data.HijriDate,
    settings: Settings, separator: String
): String {
    val parts = mutableListOf<String>()
    if (design.showWeekday) parts += WEEK_DAYS[now.get(Calendar.DAY_OF_WEEK) - 1]
    if (design.showGregorian) {
        parts += "${now.get(Calendar.DAY_OF_MONTH)} ${GREG_MONTHS[now.get(Calendar.MONTH)]}"
    }
    if (design.showHijri) {
        val d = if (settings.arabicDigits) {
            "${hijri.day.toArabicDigits()} ${hijri.monthName} ${hijri.year.toArabicDigits()}"
        } else "${hijri.day} ${hijri.monthName} ${hijri.year}"
        parts += d
    }
    return parts.joinToString(separator)
}

// ─────────────────────────── التاريخ ───────────────────────────

@Composable
private fun DateBlock(
    design: WidgetDesign, now: Calendar, hijri: com.bilawr.app.data.HijriDate,
    settings: Settings, k: Float
) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val weight = if (design.bold) FontWeight.Bold else FontWeight.Normal

    if (design.variant == "strip") {
        Row(
            Modifier.fillMaxSize().padding(horizontal = (6f * k).dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(WEEK_DAYS[now.get(Calendar.DAY_OF_WEEK) - 1], color = accent, fontSize = (12f * k).sp, fontFamily = font, fontWeight = weight)
            Text(
                "${now.get(Calendar.DAY_OF_MONTH)} ${GREG_MONTHS[now.get(Calendar.MONTH)]}",
                color = fg, fontSize = (14f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight
            )
            if (design.showHijri) {
                Text(
                    "${hijri.day.toArabicDigits()} ${hijri.monthName}",
                    color = accent, fontSize = (12f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium
                )
            }
        }
        return
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val day = if (settings.arabicDigits) now.get(Calendar.DAY_OF_MONTH).toArabicDigits() else now.get(Calendar.DAY_OF_MONTH).toString()
        Text(day, color = fg, fontSize = (46f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight, maxLines = 1)
        Text(
            "${WEEK_DAYS[now.get(Calendar.DAY_OF_WEEK) - 1]} · ${GREG_MONTHS[now.get(Calendar.MONTH)]}",
            color = fg.copy(alpha = 0.85f), fontSize = (12f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium, maxLines = 1
        )
        if (design.showHijri) {
            Spacer(Modifier.height((3f * k).dp))
            Text(
                "${hijri.day.toArabicDigits()} ${hijri.monthName} ${hijri.year.toArabicDigits()} هـ",
                color = accent, fontSize = (13f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight, maxLines = 1
            )
        }
    }
}

// ─────────────────────────── الصلاة ───────────────────────────

private fun minutesToClock(min: Int, settings: Settings): String {
    val h = ((min / 60) % 24 + 24) % 24
    val m = ((min % 60) + 60) % 60
    return formatClock(h, m, settings.time24, settings.arabicDigits)
}

@Composable
private fun PrayerBlock(
    design: WidgetDesign, times: PrayerTimes?, now: Calendar, settings: Settings,
    cityName: String, k: Float
) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val weight = if (design.bold) FontWeight.Bold else FontWeight.Normal
    if (times == null) {
        Text("مواقيت الصلاة", color = fg, fontSize = (13f * k).sp, fontFamily = font)
        return
    }
    val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val (nextName, nextMin, tomorrow) = PrayerCalculator.next(times, nowMin)

    when (design.variant) {
        "next" -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("الصلاة القادمة", color = accent, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium)
            Text(nextName, color = fg, fontSize = (34f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight)
            val remain = nextMin - nowMin
            val h = remain / 60; val m = remain % 60
            val remainText = buildString {
                if (h > 0) append("${h.toArabicDigits()} س ")
                append("${m.toArabicDigits()} د")
            }
            Text("متبقي $remainText", color = accent, fontSize = (13f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium)
            if (design.showCity) {
                Spacer(Modifier.height((3f * k).dp))
                Text(cityName, color = fg.copy(alpha = 0.7f), fontSize = (10f * k).sp, fontFamily = font)
            }
        }
        "progress" -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("$nextName · ${minutesToClock(nextMin, settings)}", color = fg, fontSize = (13f * k).sp, fontFamily = font, fontWeight = weight)
            Spacer(Modifier.height((7f * k).dp))
            val p = PrayerCalculator.progress(times, nowMin)
            Canvas(Modifier.fillMaxWidth().height((7f * k).dp)) {
                drawRoundRect(color = fg.copy(alpha = 0.18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                drawRoundRect(
                    color = accent, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                    size = Size(size.width * p, size.height)
                )
            }
            Spacer(Modifier.height((5f * k).dp))
            Text(
                "${minutesToClock(times.fajr, settings)} ← ${minutesToClock(times.isha, settings)}",
                color = fg.copy(alpha = 0.75f), fontSize = (10f * k).sp, fontFamily = font
            )
        }
        "dual" -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("الشروق", color = accent, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium)
                Text(minutesToClock(times.sunrise, settings), color = fg, fontSize = (22f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight)
            }
            Box(Modifier.width(1.dp).fillMaxHeight(0.5f).background(fg.copy(alpha = 0.25f)))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (tomorrow) "الفجر غداً" else nextName, color = accent, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium)
                Text(minutesToClock(nextMin, settings), color = fg, fontSize = (22f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight)
            }
        }
        else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            PrayerTimes.PRAYER_NAMES.forEachIndexed { i, name ->
                val min = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)[i]
                val isNext = name == nextName && !tomorrow
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        name,
                        color = if (isNext) accent else fg.copy(alpha = 0.8f),
                        fontSize = (10f * k).sp, fontFamily = font,
                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                    )
                    Text(
                        minutesToClock(min, settings),
                        color = if (isNext) accent else fg,
                        fontSize = (11.5f * k).sp, fontFamily = font,
                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ─────────────────────────── الطقس ───────────────────────────

@Composable
private fun WeatherBlock(
    design: WidgetDesign, weather: WeatherBundle?, cityName: String,
    settings: Settings, k: Float
) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val weight = if (design.bold) FontWeight.Bold else FontWeight.Normal
    val imperial = settings.units == "imperial"
    val unit = if (imperial) "°F" else "°C"
    fun tempOf(c: Double): Int = (if (imperial) c * 9 / 5 + 32 else c).toInt()

    if (weather == null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_w_cloud), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size((34f * k).dp))
            Spacer(Modifier.height((5f * k).dp))
            Text("الطقس", color = fg, fontSize = (12f * k).sp, fontFamily = font)
        }
        return
    }

    if (design.variant == "fiveday") {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${tempOf(weather.temp).toArabicDigits()}$unit · ${WeatherCodes.info(weather.code, weather.isDay).label}",
                    color = fg, fontSize = (12f * k).sp, fontFamily = font, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Clip
                )
                if (design.showCity) Text(cityName, color = accent, fontSize = (10f * k).sp, fontFamily = font, maxLines = 1)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                weather.days.take(5).forEach { day ->
                    val label = day.date.takeLast(5).replace("-", "/")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label.toArabicDigits(), color = fg.copy(alpha = 0.8f), fontSize = (9f * k).sp, fontFamily = font)
                        Icon(painterResource(WeatherCodes.info(day.code).icon), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size((18f * k).dp))
                        Text(
                            "${tempOf(day.max).toArabicDigits()}°",
                            color = fg, fontSize = (10f * k).sp, fontFamily = font, fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${tempOf(day.min).toArabicDigits()}°",
                            color = fg.copy(alpha = 0.65f), fontSize = (9f * k).sp, fontFamily = font
                        )
                    }
                }
            }
        }
        return
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${tempOf(weather.temp).toArabicDigits()}°",
                color = fg, fontSize = (40f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight, maxLines = 1
            )
            Text(
                WeatherCodes.info(weather.code, weather.isDay).label,
                color = accent, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium, maxLines = 1
            )
            if (design.showCity) {
                Text(cityName, color = fg.copy(alpha = 0.75f), fontSize = (10f * k).sp, fontFamily = font, maxLines = 1)
            }
        }
        Icon(
            painterResource(WeatherCodes.info(weather.code, weather.isDay).icon),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size((46f * k).dp)
        )
    }
}

// ─────────────────────────── الاقتباسات ───────────────────────────

@Composable
private fun QuoteBlock(design: WidgetDesign, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val item = when (design.variant) {
        "user" -> Content.Item(design.customText ?: "اكتب اقتباسك من التطبيق", "من إعدادك")
        else -> Content.quoteFor(design.variant)
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = item.text,
            color = fg,
            fontSize = (13.5f * k * design.fontScale).sp,
            fontFamily = font,
            fontWeight = if (design.bold) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = (21f * k * design.fontScale).sp,
            letterSpacing = ((design.letterSpacing + if (design.kashida) 1.5f else 0f) * k).sp,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height((6f * k).dp))
        Text(
            text = item.source,
            color = accent,
            fontSize = (10f * k).sp,
            fontFamily = font,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

// ─────────────────────────── الأذكار ───────────────────────────

@Composable
private fun DhikrBlock(design: WidgetDesign, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)

    if (design.variant == "counter") {
        val tasbih = Content.tasbih[0]
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(tasbih.text, color = fg, fontSize = (14f * k * design.fontScale).sp, fontFamily = font, fontWeight = if (design.bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            Spacer(Modifier.height((5f * k).dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("٠", color = accent, fontSize = (26f * k * design.fontScale).sp, fontFamily = font, fontWeight = FontWeight.Bold)
                Text(" / ${tasbih.count.toArabicDigits()}", color = fg.copy(alpha = 0.7f), fontSize = (13f * k).sp, fontFamily = font)
            }
        }
        return
    }

    val items = Content.dhikrFor(design.variant)
    val first = items.first()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text = first.text,
            color = fg,
            fontSize = (11.5f * k * design.fontScale).sp,
            fontFamily = font,
            fontWeight = if (design.bold) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = (18f * k * design.fontScale).sp,
            maxLines = 7,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height((5f * k).dp))
        Text(
            "${first.source} · ١/${items.size.toArabicDigits()}",
            color = accent, fontSize = (9.5f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium, maxLines = 1
        )
    }
}

// ─────────────────────────── البطارية ───────────────────────────

@Composable
private fun BatteryBlock(design: WidgetDesign, percent: Int, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val pct = percent.coerceIn(0, 100)
    val color = when {
        pct <= 15 -> Color(0xFFE57373)
        pct <= 35 -> Color(0xFFFFB74D)
        else -> accent
    }
    val pctText = if (pct == 100) "١٠٠٪" else "${pct.toArabicDigits()}٪"

    when (design.variant) {
        "bar" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("البطارية", color = fg, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium)
                Text(pctText, color = color, fontSize = (13f * k * design.fontScale).sp, fontFamily = font, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height((7f * k).dp))
            Canvas(Modifier.fillMaxWidth().height((12f * k).dp)) {
                drawRoundRect(color = fg.copy(alpha = 0.16f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                drawRoundRect(
                    color = color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                    size = Size(size.width * pct / 100f, size.height)
                )
            }
        }
        "digital" -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(pctText, color = color, fontSize = (44f * k * design.fontScale).sp, fontFamily = font, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("من الطاقة", color = fg.copy(alpha = 0.8f), fontSize = (11f * k).sp, fontFamily = font)
        }
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 7f * k
                val pad = stroke + 4f
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                drawArc(
                    color = fg.copy(alpha = 0.16f),
                    startAngle = 135f, sweepAngle = 270f, useCenter = false,
                    topLeft = Offset(pad, pad), size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = 135f, sweepAngle = 270f * pct / 100f, useCenter = false,
                    topLeft = Offset(pad, pad), size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(pctText, color = color, fontSize = (30f * k * design.fontScale).sp, fontFamily = font, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("البطارية", color = fg.copy(alpha = 0.8f), fontSize = (10f * k).sp, fontFamily = font)
            }
        }
    }
}

// ─────────────────────────── المناسبات ───────────────────────────

@Composable
private fun OccasionBlock(design: WidgetDesign, settings: Settings, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val font = calligraphyFontFamily(design.style)
    val weight = if (design.bold) FontWeight.Bold else FontWeight.Normal

    val title: String
    val target: Calendar?
    if (design.variant == "custom") {
        title = design.customText ?: "مناسبة جديدة"
        target = if (design.customDate > 0) Calendar.getInstance().apply { timeInMillis = design.customDate } else null
    } else {
        val ev = Content.event(design.variant) ?: Content.hijriEvents.first()
        title = ev.title
        target = HijriCalendar.nextOccurrence(ev.hMonth, ev.hDay, settings.hijriAdjust)
    }

    val days = target?.let {
        val diff = it.timeInMillis - System.currentTimeMillis()
        (diff / 86_400_000L).toInt().coerceAtLeast(0)
    }
    val remaining = if (target != null && days != null) {
        val h = HijriCalendar.fromGregorian(
            target.get(Calendar.YEAR), target.get(Calendar.MONTH) + 1, target.get(Calendar.DAY_OF_MONTH),
            settings.hijriAdjust
        )
        "${h.day.toArabicDigits()} ${h.monthName} ${h.year.toArabicDigits()} هـ"
    } else ""

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (days != null) {
            Text(days.toArabicDigits(), color = fg, fontSize = (44f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight, maxLines = 1)
            val label = when (days) {
                0 -> "اليوم"
                1 -> "يوم باقٍ"
                2 -> "يومان باقيان"
                else -> "يوم على"
            }
            Text(label, color = accent, fontSize = (11f * k).sp, fontFamily = font, fontWeight = FontWeight.Medium, maxLines = 1)
        } else {
            Text("حدّد تاريخ المناسبة", color = accent, fontSize = (14f * k).sp, fontFamily = font, fontWeight = weight)
        }
        Spacer(Modifier.height((3f * k).dp))
        Text(title, color = fg, fontSize = (14f * k * design.fontScale).sp, fontFamily = font, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (remaining.isNotEmpty()) {
            Text(remaining, color = fg.copy(alpha = 0.7f), fontSize = (10f * k).sp, fontFamily = font, maxLines = 1)
        }
    }
}

// ─────────────────────────── الاختصارات ───────────────────────────

@Composable
private fun ShortcutBlock(design: WidgetDesign, k: Float) {
    val fg = Color(design.fg)
    val accent = Color(design.accent)
    val icons = listOf(
        Icons.Default.Call to "اتصال",
        Icons.Default.Email to "بريد",
        Icons.Default.Place to "خريطة",
        Icons.Default.Home to "منزل"
    )
    val size = (if (design.variant == "row") 46f else 40f) * k
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        icons.forEach { (res, label) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(size.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = res, contentDescription = label,
                        tint = fg, modifier = Modifier.size(size.dp * 0.5f)
                    )
                }
                if (design.variant != "row") {
                    Spacer(Modifier.height((3f * k).dp))
                    Text(label, color = accent.copy(alpha = 0.9f), fontSize = (8.5f * k).sp, fontFamily = calligraphyFontFamily(design.style), maxLines = 1)
                }
            }
        }
    }
}

// ─────────────────────────── مساعدات ───────────────────────────

private fun readBattery(context: android.content.Context): Int {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level >= 0) level * 100 / scale else 100
    }.getOrDefault(100)
    }
}
