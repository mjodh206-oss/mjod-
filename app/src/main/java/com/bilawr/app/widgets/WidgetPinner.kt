package com.bilawr.app.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.core.WidgetType
import com.bilawr.app.data.WidgetStore

/**
 * إضافة الودجت للشاشة بنقرة واحدة (requestPinAppWidget)
 * مع ربط الوصفة المختارة عند أول ظهور.
 */
object WidgetPinner {

    fun receiverClass(type: WidgetType): Class<out android.content.BroadcastReceiver> = when (type) {
        WidgetType.CLOCK -> ClockWidgetReceiver::class.java
        WidgetType.DATE -> DateWidgetReceiver::class.java
        WidgetType.PRAYER -> PrayerWidgetReceiver::class.java
        WidgetType.WEATHER -> WeatherWidgetReceiver::class.java
        WidgetType.QUOTE -> QuoteWidgetReceiver::class.java
        WidgetType.DHIKR -> DhikrWidgetReceiver::class.java
        WidgetType.BATTERY -> BatteryWidgetReceiver::class.java
        WidgetType.OCCASION -> OccasionWidgetReceiver::class.java
        WidgetType.SHORTCUT -> ShortcutWidgetReceiver::class.java
    }

    fun isSupported(context: Context): Boolean =
        AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

    fun pin(context: Context, type: WidgetType, design: WidgetDesign): Boolean {
        if (!isSupported(context)) return false
        return runCatching {
            WidgetStore(context).enqueuePending(type.name, design)
            val manager = AppWidgetManager.getInstance(context) ?: return false
            val component = ComponentName(context, receiverClass(type))
            manager.requestPinAppWidget(component, null, null)
        }.getOrDefault(false)
    }
}
