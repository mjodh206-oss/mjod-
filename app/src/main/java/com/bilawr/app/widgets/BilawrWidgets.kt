package com.bilawr.app.widgets

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.bilawr.app.core.Catalog
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.core.WidgetType
import com.bilawr.app.data.CalcMethod
import com.bilawr.app.data.AsrFactor
import com.bilawr.app.data.Cities
import com.bilawr.app.data.Content
import com.bilawr.app.data.HijriCalendar
import com.bilawr.app.data.HijriDate
import com.bilawr.app.data.PrayerCalculator
import com.bilawr.app.data.PrayerTimes
import com.bilawr.app.data.Settings
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.WeatherBundle
import com.bilawr.app.data.WeatherRepo
import com.bilawr.app.data.WidgetStore
import java.util.Calendar

/** البيانات الحيّة التي يحتاجها الودجت عند كل تحديث. */
data class Snapshot(
    val widgetId: Int,
    val now: Calendar,
    val hijri: HijriDate,
    val prayers: PrayerTimes?,
    val weather: WeatherBundle?,
    val battery: Int,
    val dhikrCount: Int,
    val quote: Content.Item,
    val quoteIndex: Int,
    val faceB: Boolean,
    val occasionDays: Int?,
    val occasionTitle: String,
    val occasionDateLine: String
)

object WidgetData {

    fun load(context: Context, type: WidgetType, design: WidgetDesign, settings: Settings, widgetId: Int): Snapshot {
        val store = WidgetStore(context)
        val now = Calendar.getInstance()
        val hijri = HijriCalendar.fromGregorian(
            now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
            settings.hijriAdjust
        )
        val prayers = runCatching {
            if (type == WidgetType.PRAYER || type == WidgetType.CLOCK) {
                val city = Cities.byId(settings.cityId)
                PrayerCalculator.computeToday(
                    city.lat, city.lon,
                    runCatching { CalcMethod.valueOf(settings.calcMethod) }.getOrDefault(CalcMethod.MWL),
                    if (settings.asrHanafi) AsrFactor.HANAFI else AsrFactor.STANDARD
                )
            } else null
        }.getOrNull()

        val weather = if (type == WidgetType.WEATHER) WeatherRepo.cached(context, settings.cityId) else null
        val battery = if (type == WidgetType.BATTERY) readBattery(context) else 100
        val dhikrCount = if (type == WidgetType.DHIKR) store.dhikrCount(widgetId) else 0
        val quoteIndex = if (type == WidgetType.QUOTE) store.quoteIndex(widgetId) else 0
        val quote = when (design.variant) {
            "user" -> Content.Item(design.customText ?: "اكتب اقتباسك من التطبيق", "من إعدادك")
            else -> Content.quoteFor(design.variant)
        }

        var occDays: Int? = null
        var occTitle = ""
        var occLine = ""
        if (type == WidgetType.OCCASION) {
            if (design.variant == "custom") {
                occTitle = design.customText ?: "مناسبة جديدة"
                if (design.customDate > 0) {
                    val diff = design.customDate - System.currentTimeMillis()
                    occDays = (diff / 86_400_000L).toInt().coerceAtLeast(0)
                    val c = Calendar.getInstance().apply { timeInMillis = design.customDate }
                    val h = HijriCalendar.fromGregorian(
                        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
                        settings.hijriAdjust
                    )
                    occLine = "${h.day} ${h.monthName} ${h.year} هـ"
                }
            } else {
                val ev = Content.event(design.variant) ?: Content.hijriEvents.first()
                occTitle = ev.title
                val target = HijriCalendar.nextOccurrence(ev.hMonth, ev.hDay, settings.hijriAdjust)
                if (target != null) {
                    val diff = target.timeInMillis - System.currentTimeMillis()
                    occDays = (diff / 86_400_000L).toInt().coerceAtLeast(0)
                    val h = HijriCalendar.fromGregorian(
                        target.get(Calendar.YEAR), target.get(Calendar.MONTH) + 1, target.get(Calendar.DAY_OF_MONTH),
                        settings.hijriAdjust
                    )
                    occLine = "${h.day} ${h.monthName} ${h.year} هـ"
                }
            }
        }

        return Snapshot(
            widgetId = widgetId,
            now = now,
            hijri = hijri,
            prayers = prayers,
            weather = weather,
            battery = battery,
            dhikrCount = dhikrCount,
            quote = quote,
            quoteIndex = quoteIndex,
            faceB = store.faceB(widgetId),
            occasionDays = occDays,
            occasionTitle = occTitle,
            occasionDateLine = occLine
        )
    }

    private fun readBattery(context: Context): Int = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level >= 0) level * 100 / scale else 100
    }.getOrDefault(100)
}

/** قالب الودجت: أحجام متعدّدة + تحميل البيانات + اختيار التصميم المثبَّت. */
abstract class BilawrGlanceWidget(val type: WidgetType) : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 110.dp),
            DpSize(180.dp, 110.dp),
            DpSize(180.dp, 180.dp),
            DpSize(250.dp, 110.dp),
            DpSize(250.dp, 180.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        val store = WidgetStore(context)
        val design = (if (widgetId > 0) store.designFor(widgetId) else null)
            ?: Catalog.all.firstOrNull { it.type == type }
            ?: Catalog.all.first()
        val settings = SettingsRepo(context).current()
        val snap = WidgetData.load(context, type, design, settings, widgetId)
        provideContent {
            WidgetBody(type = type, design = design, snap = snap, settings = settings)
        }
    }
}

class ClockGlanceWidget : BilawrGlanceWidget(WidgetType.CLOCK)
class DateGlanceWidget : BilawrGlanceWidget(WidgetType.DATE)
class PrayerGlanceWidget : BilawrGlanceWidget(WidgetType.PRAYER)
class WeatherGlanceWidget : BilawrGlanceWidget(WidgetType.WEATHER)
class QuoteGlanceWidget : BilawrGlanceWidget(WidgetType.QUOTE)
class DhikrGlanceWidget : BilawrGlanceWidget(WidgetType.DHIKR)
class BatteryGlanceWidget : BilawrGlanceWidget(WidgetType.BATTERY)
class OccasionGlanceWidget : BilawrGlanceWidget(WidgetType.OCCASION)
class ShortcutGlanceWidget : BilawrGlanceWidget(WidgetType.SHORTCUT)

/** مستقبِل عام: يربط الوصفة المعلَّقة بعد الإضافة للشاشة ثم يعرض. */
abstract class BaseWidgetReceiver : GlanceAppWidgetReceiver() {
    abstract val type: WidgetType

    override val glanceAppWidget: GlanceAppWidget
        get() = when (type) {
            WidgetType.CLOCK -> ClockGlanceWidget()
            WidgetType.DATE -> DateGlanceWidget()
            WidgetType.PRAYER -> PrayerGlanceWidget()
            WidgetType.WEATHER -> WeatherGlanceWidget()
            WidgetType.QUOTE -> QuoteGlanceWidget()
            WidgetType.DHIKR -> DhikrGlanceWidget()
            WidgetType.BATTERY -> BatteryGlanceWidget()
            WidgetType.OCCASION -> OccasionGlanceWidget()
            WidgetType.SHORTCUT -> ShortcutGlanceWidget()
        }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val store = WidgetStore(context)
        appWidgetIds.forEach { id ->
            store.popPending(type.name)?.second?.let { design -> store.bindDesign(id, design) }
        }
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetStore(context)
        appWidgetIds.forEach { store.clear(it) }
        super.onDeleted(context, appWidgetIds)
    }
}

class ClockWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.CLOCK }
class DateWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.DATE }
class PrayerWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.PRAYER }
class WeatherWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.WEATHER }
class QuoteWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.QUOTE }
class DhikrWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.DHIKR }
class BatteryWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.BATTERY }
class OccasionWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.OCCASION }
class ShortcutWidgetReceiver : BaseWidgetReceiver() { override val type = WidgetType.SHORTCUT }

// ── مساعدات تحديث شامل ──

/** تحديث كل واجهات الطقس. */
suspend fun Context.updateAllWeatherWidgets() {
    WeatherGlanceWidget().updateAll(this)
}

/** تحديث كل الواجهات (بعد الإقلاع أو تشغيل الشاشة). */
suspend fun Context.updateAllGlanceWidgets() {
    listOf(
        ClockGlanceWidget(), DateGlanceWidget(), PrayerGlanceWidget(),
        WeatherGlanceWidget(), QuoteGlanceWidget(), DhikrGlanceWidget(),
        BatteryGlanceWidget(), OccasionGlanceWidget(), ShortcutGlanceWidget()
    ).forEach { it.updateAll(this) }
}
