package com.bilawr.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.bilawr.app.core.WidgetDesign
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "bilawr_settings")
private val Context.designsStore: DataStore<Preferences> by preferencesDataStore(name = "bilawr_designs")

/** إعدادات التطبيق الكاملة. */
data class Settings(
    val language: String = "ar",
    val dateSystem: String = "both",      // both | greg | hijri
    val time24: Boolean = false,
    val arabicDigits: Boolean = true,
    val cityId: String = "damascus",
    val calcMethod: String = "MWL",
    val asrHanafi: Boolean = false,
    val units: String = "metric",         // metric | imperial
    val refreshMinutes: Int = 30,
    val splashMode: String = "auto",      // auto | short | full
    val theme: String = "dark",           // dark | light | system | auto
    val splashSound: Boolean = false,
    val splashHaptic: Boolean = true,
    val altIcon: String = "default",      // default | gold | emerald | black
    val hijriAdjust: Int = 0,
    val dailyDesign: Boolean = true,
    val pro: Boolean = false,
    val proTrialStart: Long = 0L,
    val onboarded: Boolean = false,
    val splashSeen: Boolean = false,
    val rateShown: Boolean = false
) {
    fun encode(): String = JSONObject().apply {
        put("language", language); put("dateSystem", dateSystem); put("time24", time24)
        put("arabicDigits", arabicDigits); put("cityId", cityId); put("calcMethod", calcMethod)
        put("asrHanafi", asrHanafi); put("units", units); put("refreshMinutes", refreshMinutes)
        put("splashMode", splashMode); put("splashSound", splashSound); put("splashHaptic", splashHaptic); put("theme", theme)
        put("altIcon", altIcon); put("hijriAdjust", hijriAdjust); put("dailyDesign", dailyDesign)
        put("pro", pro); put("proTrialStart", proTrialStart); put("onboarded", onboarded)
        put("splashSeen", splashSeen); put("rateShown", rateShown)
    }.toString()

    companion object {
        fun decode(raw: String?): Settings = runCatching {
            if (raw == null) return Settings()
            val o = JSONObject(raw)
            Settings(
                language = o.optString("language", "ar"),
                dateSystem = o.optString("dateSystem", "both"),
                time24 = o.optBoolean("time24", false),
                arabicDigits = o.optBoolean("arabicDigits", true),
                cityId = o.optString("cityId", "damascus"),
                calcMethod = o.optString("calcMethod", "MWL"),
                asrHanafi = o.optBoolean("asrHanafi", false),
                units = o.optString("units", "metric"),
                refreshMinutes = o.optInt("refreshMinutes", 30),
                splashMode = o.optString("splashMode", "auto"),
                theme = o.optString("theme", "dark"),
                splashSound = o.optBoolean("splashSound", false),
                splashHaptic = o.optBoolean("splashHaptic", true),
                altIcon = o.optString("altIcon", "default"),
                hijriAdjust = o.optInt("hijriAdjust", 0),
                dailyDesign = o.optBoolean("dailyDesign", true),
                pro = o.optBoolean("pro", false),
                proTrialStart = o.optLong("proTrialStart", 0L),
                onboarded = o.optBoolean("onboarded", false),
                splashSeen = o.optBoolean("splashSeen", false),
                rateShown = o.optBoolean("rateShown", false)
            )
        }.getOrDefault(Settings())
    }
}

/** مخزن الإعدادات (DataStore). */
class SettingsRepo(private val context: Context) {

    val settings: Flow<Settings> = context.settingsStore.data
        .map { Settings.decode(it[KEY_SETTINGS]) }
        .distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        context.settingsStore.edit { prefs ->
            prefs[KEY_SETTINGS] = transform(Settings.decode(prefs[KEY_SETTINGS])).encode()
        }
    }

    companion object {
        private val KEY_SETTINGS = androidx.datastore.preferences.core.stringPreferencesKey("settings")
    }
}

/** مكتبة تصاميم المستخدم: المحفوظة + المفضلة + عدّاد الاستخدام. */
class DesignsRepo(private val context: Context) {

    val designs: Flow<List<WidgetDesign>> = context.designsStore.data.map { prefs ->
        parseArray(prefs[KEY_DESIGNS])
    }.distinctUntilChanged()

    val favorites: Flow<Set<String>> = context.designsStore.data.map { prefs ->
        parseIds(prefs[KEY_FAVORITES])
    }.distinctUntilChanged()

    val usage: Flow<Map<String, Int>> = context.designsStore.data.map { prefs ->
        parseUsage(prefs[KEY_USAGE])
    }.distinctUntilChanged()

    suspend fun save(design: WidgetDesign) {
        context.designsStore.edit { prefs ->
            val list = parseArray(prefs[KEY_DESIGNS]).filterNot { it.id == design.id } + design
            prefs[KEY_DESIGNS] = JSONArray().apply { list.forEach { put(it.encode()) } }.toString()
        }
    }

    suspend fun delete(id: String) {
        context.designsStore.edit { prefs ->
            val list = parseArray(prefs[KEY_DESIGNS]).filterNot { it.id == id }
            prefs[KEY_DESIGNS] = JSONArray().apply { list.forEach { put(it.encode()) } }.toString()
        }
    }

    suspend fun toggleFavorite(id: String) {
        context.designsStore.edit { prefs ->
            val set = parseIds(prefs[KEY_FAVORITES]).toMutableSet()
            if (!set.add(id)) set.remove(id)
            prefs[KEY_FAVORITES] = JSONArray().apply { set.forEach { put(it) } }.toString()
        }
    }

    suspend fun bumpUsage(id: String) {
        context.designsStore.edit { prefs ->
            val map = parseUsage(prefs[KEY_USAGE]).toMutableMap()
            map[id] = (map[id] ?: 0) + 1
            prefs[KEY_USAGE] = JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
        }
    }

    private fun parseArray(raw: String?): List<WidgetDesign> = runCatching {
        if (raw.isNullOrEmpty()) return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { WidgetDesign.decode(arr.getString(it)) }
    }.getOrDefault(emptyList())

    private fun parseIds(raw: String?): Set<String> = runCatching {
        if (raw.isNullOrEmpty()) return emptySet()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.getString(it) }.toSet()
    }.getOrDefault(emptySet())

    private fun parseUsage(raw: String?): Map<String, Int> = runCatching {
        if (raw.isNullOrEmpty()) return emptyMap()
        val o = JSONObject(raw)
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    companion object {
        private val KEY_DESIGNS = androidx.datastore.preferences.core.stringPreferencesKey("designs")
        private val KEY_FAVORITES = androidx.datastore.preferences.core.stringPreferencesKey("favorites")
        private val KEY_USAGE = androidx.datastore.preferences.core.stringPreferencesKey("usage")
    }
}

/**
 * مخزن جانب الودجس — SharedPreferences للوصول السينكرونوني
 * من Glance ومستقبِلات الودجتس (تصميم كل مثبَّت + قائمة الانتظار + كاش الطقس).
 */
class WidgetStore(context: Context) {
    private val sp = context.getSharedPreferences("bilawr_widgets", Context.MODE_PRIVATE)

    fun designFor(widgetId: Int): WidgetDesign? =
        WidgetDesign.decode(sp.getString("design_$widgetId", null))

    fun bindDesign(widgetId: Int, design: WidgetDesign) {
        sp.edit().putString("design_$widgetId", design.encode()).apply()
    }

    fun clear(widgetId: Int) {
        sp.edit().remove("design_$widgetId").apply()
    }

    /** وصفة بانتظار أول ظهور للودجت بعد الإضافة للشاشة (يستبدل الوصفة السابقة من نفس النوع). */
    fun enqueuePending(type: String, design: WidgetDesign) {
        val old = JSONArray(sp.getString("pending", "[]") ?: "[]")
        val arr = JSONArray()
        for (i in 0 until old.length()) {
            if (old.getJSONObject(i).getString("type") != type) arr.put(old.get(i))
        }
        arr.put(JSONObject().put("type", type).put("design", design.encode()))
        sp.edit().putString("pending", arr.toString()).apply()
    }

    fun popPending(type: String): Pair<String, WidgetDesign>? {
        val raw = sp.getString("pending", null) ?: return null
        return runCatching {
            val arr = JSONArray(raw)
            var found = -1
            for (i in 0 until arr.length()) {
                if (arr.getJSONObject(i).getString("type") == type) { found = i; break }
            }
            if (found < 0) return null
            val first = arr.getJSONObject(found)
            val rest = JSONArray()
            for (i in 0 until arr.length()) if (i != found) rest.put(arr.get(i))
            sp.edit().putString("pending", rest.toString()).apply()
            first.getString("type") to WidgetDesign.decode(first.getString("design"))!!
        }.getOrNull()
    }

    fun saveWeather(cityId: String, json: String) {
        sp.edit()
            .putString("weather_$cityId", json)
            .putLong("weather_ts_$cityId", System.currentTimeMillis())
            .apply()
    }

    fun weather(cityId: String): String? = sp.getString("weather_$cityId", null)

    fun weatherTs(cityId: String): Long = sp.getLong("weather_ts_$cityId", 0L)

    fun lastDailyNotice(): Long = sp.getLong("daily_notice_day", 0L)

    fun setLastDailyNotice(day: Long) {
        sp.edit().putLong("daily_notice_day", day).apply()
    }

    fun dhikrCount(widgetId: Int): Int = sp.getInt("dhikr_$widgetId", 0)

    fun setDhikrCount(widgetId: Int, value: Int) {
        sp.edit().putInt("dhikr_$widgetId", value).apply()
    }

    fun quoteIndex(widgetId: Int): Int = sp.getInt("quote_$widgetId", 0)

    fun setQuoteIndex(widgetId: Int, value: Int) {
        sp.edit().putInt("quote_$widgetId", value).apply()
    }

    fun faceB(widgetId: Int): Boolean = sp.getBoolean("faceb_$widgetId", false)

    fun setFaceB(widgetId: Int, value: Boolean) {
        sp.edit().putBoolean("faceb_$widgetId", value).apply()
    }

    fun nextAlarmAt(): Long = sp.getLong("next_alarm_at", 0L)

    fun setNextAlarmAt(at: Long) {
        sp.edit().putLong("next_alarm_at", at).apply()
    }
}
