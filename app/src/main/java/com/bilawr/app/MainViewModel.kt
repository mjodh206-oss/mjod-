package com.bilawr.app

import android.app.AlarmManager
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bilawr.app.core.Catalog
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.data.Settings
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.Cities
import com.bilawr.app.data.DesignsRepo
import com.bilawr.app.data.WeatherRepo
import com.bilawr.app.data.WidgetStore
import com.bilawr.app.widgets.WidgetPinner
import com.bilawr.app.widgets.updateAllWeatherWidgets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Editor : Screen
    data object Settings : Screen
    data object Pro : Screen
    data object About : Screen
    data object Help : Screen
}

enum class SplashStart { FULL, SHORT }

/** الحالة المركزية للتطبيق: التنقل، المحرر، الإعدادات، الرسائل. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepo(app)
    private val widgetStore = WidgetStore(app)

    val settings: StateFlow<Settings> = settingsRepo.settings.stateIn(
        viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, Settings()
    )
    val designsRepo = DesignsRepo(app)

    private val _start = MutableStateFlow(SplashStart.FULL)
    val start: StateFlow<SplashStart> = _start

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen

    private val _onboardingDone = MutableStateFlow(true)
    val onboardingDone: StateFlow<Boolean> = _onboardingDone

    private val _snackbar = MutableStateFlow<String?>(null)
    val snackbar: StateFlow<String?> = _snackbar

    private val _editorDraft = MutableStateFlow<WidgetDesign?>(null)
    val editorDraft: StateFlow<WidgetDesign?> = _editorDraft

    private var handledIntent = false

    init {
        viewModelScope.launch {
            val s = settingsRepo.settings.first()
            _start.value = if (s.splashShort) SplashStart.SHORT else SplashStart.FULL
            _onboardingDone.value = s.onboarded
        }
        // تحديث الطقس والواجهات عند الإقلاع
        viewModelScope.launch {
            runCatching {
                val s = settingsRepo.settings.first()
                WeatherRepo.refresh(get(), Cities.byId(s.cityId))
                updateAllWeatherWidgets(get())
            }
        }
    }

    /** روابط التصميم: bilawr://design?d=id أو https://bilawr.app/d?d=id */
    fun handleIntent(intent: Intent?) {
        if (handledIntent) return
        val data = intent?.data ?: return
        val id = data.getQueryParameter("d") ?: return
        handledIntent = true
        val design = Catalog.by(id) ?: return
        _editorDraft.value = design
        _screen.value = Screen.Editor
    }

    fun open(screen: Screen) {
        _screen.value = screen
    }

    fun openEditor(design: WidgetDesign) {
        _editorDraft.value = design
        _screen.value = Screen.Editor
    }

    fun updateEditor(transform: (WidgetDesign) -> WidgetDesign) {
        val current = _editorDraft.value ?: return
        _editorDraft.value = transform(current)
    }

    fun saveCurrentDesign() {
        val draft = _editorDraft.value ?: return
        viewModelScope.launch {
            designsRepo.save(draft)
        }
        snack("حُفظ التصميم في «مصمّماتي» ♥")
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            designsRepo.toggleFavorite(id)
        }
    }

    fun pinToHome(design: WidgetDesign) {
        if (design.pro && !settings.value.pro) {
            snack("هذا التصميم من باقة برو — جرّبه من صفحة برو أولاً")
            _screen.value = Screen.Pro
            return
        }
        val ctx: Context = get()
        val pi = android.app.PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        WidgetPinner.requestPinAppWidget(ctx, design, pi) {
            snack("أضِف الودجت من قائمة الودجتس — ابحث عن بلّور")
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            settingsRepo.update(transform(settings.value))
        }
    }

    fun buyPro() {
        updateSettings { it.copy(pro = true) }
        snack("✦ تم تفعيل برو تجريبي — كل المزايا مفتوحة")
    }

    fun buyProToggle(enabled: Boolean) {
        updateSettings { it.copy(pro = enabled) }
        if (!enabled) snack("أُلغي التفعيل التجريبي")
    }

    fun completeOnboarding() {
        _onboardingDone.value = true
        updateSettings { it.copy(onboarded = true) }
    }

    fun setAltIcon(id: String) {
        updateSettings { it.copy(altIcon = id) }
        val ctx: Context = get()
        val aliases = mapOf(
            "default" to "com.bilawr.app.launcher.DefaultIcon",
            "gold" to "com.bilawr.app.launcher.GoldIcon",
            "emerald" to "com.bilawr.app.launcher.EmeraldIcon",
            "black" to "com.bilawr.app.launcher.BlackIcon"
        )
        aliases.forEach { (key, component) ->
            val state = if (key == id) {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                ctx.packageManager.setComponentEnabledSetting(
                    ComponentName(ctx, component), state,
                    android.content.pm.PackageManager.DONT_KILL_APP
                )
            }
        }
        snack("غيّرت أيقونة التطبيق ✦")
    }

    fun applyExactAlarmPref() {
        if (Build.VERSION.SDK_INT >= 31) {
            val am = get().getSystemService(AlarmManager::class.java)
            if (settings.value.exactAlarms && am != null && !am.canScheduleExactAlarms()) {
                runCatching {
                    get().startActivity(
                        Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
    }

    fun snack(message: String) {
        _snackbar.value = message
    }

    fun dismissSnack() {
        _snackbar.value = null
    }
}
