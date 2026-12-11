package com.bilawr.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.bilawr.app.R

/** بلّور — تطبيق ودجتس عربية زجاجية. */
class BilawrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createChannels()
        runCatching {
            com.bilawr.app.widgets.WidgetTicker.scheduleNext(this)
            com.bilawr.app.data.UpdateWorker.schedule(this)
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DAILY,
                getString(R.string.notif_channel_daily),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.notif_channel_daily_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                getString(R.string.notif_channel_updates),
                NotificationManager.IMPORTANCE_MIN
            ).apply { description = getString(R.string.notif_channel_updates_desc) }
        )
    }

    companion object {
        const val CHANNEL_DAILY = "daily_design"
        const val CHANNEL_UPDATES = "widget_updates"
    }
}
