package com.bilawr.app.widgets

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.bilawr.app.data.Cities
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.WeatherRepo
import com.bilawr.app.data.WidgetStore

/** تحديث الطقس يدوياً من الودجت. */
class RefreshWeatherAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val settings = SettingsRepo(context).current()
            WeatherRepo.refresh(context, Cities.byId(settings.cityId))
            WeatherGlanceWidget().updateAll(context)
        }
    }
}

/** الاقتباس التالي / الذكر التالي — نقرة على النص. */
class NextQuoteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val store = WidgetStore(context)
            store.setQuoteIndex(widgetId, store.quoteIndex(widgetId) + 1)
            QuoteGlanceWidget().updateAll(context)
            DhikrGlanceWidget().updateAll(context)
        }
    }
}

/** عدّاد التسبيح: نقرة تزيد العدّاد وعند ٣٤ يعود إلى الصفر. */
class DhikrTapAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val store = WidgetStore(context)
            val next = (store.dhikrCount(widgetId) + 1) % 34
            store.setDhikrCount(widgetId, next)
            DhikrGlanceWidget().updateAll(context)
        }
    }
}

/** الوجه الثاني للودجت التفاعلي (ساعة ⇄ تقويم). */
class FlipFaceAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val store = WidgetStore(context)
            store.setFaceB(widgetId, !store.faceB(widgetId))
            ClockGlanceWidget().updateAll(context)
            DateGlanceWidget().updateAll(context)
        }
    }
}
