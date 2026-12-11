package com.bilawr.app.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bilawr.app.data.UpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** استقبال الإقلاع: إعادة جدولة المنبه والطاقم والتحديث الشامل. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    runCatching {
                        WidgetTicker.scheduleNext(context)
                        UpdateWorker.schedule(context)
                        context.updateAllGlanceWidgets()
                    }
                    pending.finish()
                }
            }
        }
    }
}

/** تحديث عند إشعال الشاشة: الساعة والبطارية تظهر محدثة دائماً. */
class ScreenOnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_SCREEN_ON) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                WidgetTicker.scheduleNext(context)
                context.updateAllGlanceWidgets()
            }
            pending.finish()
        }
    }
}
