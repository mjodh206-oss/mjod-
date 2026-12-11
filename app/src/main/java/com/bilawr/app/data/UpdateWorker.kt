package com.bilawr.app.data

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.bilawr.app.BilawrApp
import com.bilawr.app.MainActivity
import com.bilawr.app.R
import com.bilawr.app.core.Catalog
import com.bilawr.app.widgets.WeatherGlanceWidget
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * عامل الخلفية: تحديث الطقس كل فترة الإعداد، وإشعار «تصميم اليوم» مرة واحدة يومياً.
 */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext
        val settings = SettingsRepo(app).current()

        // ١) الطقس — تحديث الكاش ثم الودجتس المعروضة
        runCatching {
            val city = Cities.byId(settings.cityId)
            WeatherRepo.refresh(app, city)
            WeatherGlanceWidget().updateAll(app)
        }

        // ٢) تصميم اليوم — إشعار لطيف مرة يومياً (قابل للإيقاف)
        runCatching {
            if (settings.dailyDesign) {
                val today = System.currentTimeMillis() / 86_400_000L
                val store = WidgetStore(app)
                if (store.lastDailyNotice() != today) {
                    store.setLastDailyNotice(today)
                    postDailyDesign(app)
                }
            }
        }
        return Result.success()
    }

    private fun postDailyDesign(context: Context) {
        val design = Catalog.designOfDay()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_design", design.id)
        }
        val pending = PendingIntent.getActivity(
            context, 42, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, BilawrApp.CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_stat_bilawr)
            .setContentTitle("تصميم اليوم · ${design.name}")
            .setContentText("افتح بلّور وشاهد التصميم الجديد")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(42, notification)
    }

    companion object {
        private const val UNIQUE = "bilawr_sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun nextMidnightDelay(): Long {
            val now = Calendar.getInstance()
            val next = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 5)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, 1)
            }
            return next.timeInMillis - now.timeInMillis
        }
    }
}
