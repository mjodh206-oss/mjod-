package com.bilawr.app.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.updateAll
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.UpdateWorker
import com.bilawr.app.data.WidgetStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * نبضة الدقيقة: تحديث الساعة/التاريخ/الصلاة/البطارية كل دقيقة
 * بدون استهلاك بطارية — إنذار واحد لدقيقة واحدة مع تحديث عند إقلاع الشاشة.
 */
object ClockTicker {
    const val ACTION_TICK = "com.bilawr.app.ACTION_TICK"
    private const val REQ = 71001

    fun scheduleNext(context: Context) {
        runCatching {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            val at = (System.currentTimeMillis() / 60_000L + 1) * 60_000L + 200L
            val intent = Intent(context, TickReceiver::class.java).setAction(ACTION_TICK)
            val pi = PendingIntent.getBroadcast(
                context, REQ, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val canExact = if (Build.VERSION.SDK_INT >= 31) {
                runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
            } else true
            try {
                if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
            WidgetStore(context).setNextAlarmAt(at)
        }
    }

    /** تحديث فوري لعائلة الودجتس الحيّة (يستدعى عند النبضة وعند إقلاع الشاشة). */
    fun updateLiveWidgets(context: Context) {
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { ClockGlanceWidget().updateAll(context) }
            runCatching { DateGlanceWidget().updateAll(context) }
            runCatching { PrayerGlanceWidget().updateAll(context) }
            runCatching { BatteryGlanceWidget().updateAll(context) }
        }
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ClockGlanceWidget().updateAll(context)
                DateGlanceWidget().updateAll(context)
                PrayerGlanceWidget().updateAll(context)
                BatteryGlanceWidget().updateAll(context)
            } finally {
                ClockTicker.scheduleNext(context)
                pending.finish()
            }
        }
    }
}

class ScreenOnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ClockTicker.updateLiveWidgets(context)
        ClockTicker.scheduleNext(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ClockTicker.scheduleNext(context)
                UpdateWorker.schedule(context)
                ClockTicker.updateLiveWidgets(context)
            } finally {
                pending.finish()
            }
        }
    }
}
