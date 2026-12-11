package com.bilawr.app

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bilawr.app.core.Catalog
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.data.DesignsRepo
import com.bilawr.app.data.Settings
import com.bilawr.app.data.SettingsRepo
import com.bilawr.app.data.WidgetStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** شاشات التنقّل. */
sealed class Screen {
    data object Splash : Screen()
    data object Onboarding : Screen()
    data object Home : Screen()
    data class Editor(val design: WidgetDesign) : Screen()
    data object Settings : Screen()
    data object Pro : Screen()
    data object About : Screen()
    data object Help : Screen()
    data object Privacy : Screen()
}

/** حالة التطبيق المركزية. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    val settingsRepo = SettingsRepo(app)
    val designsRepo = DesignsRepo(app)

    val settings = settingsRepo.settings.stateIn(
        viewModelScope, SharingStarted.Eagerly, Settings()
    )

    var screen by mutableStateOf<Screen>(Screen.Splash)
        private set

    var snackbar by mutableStateOf<String?>(null)
        private set

    var pendingPin by mutableStateOf<WidgetDesign?>(null)
        private set

    fun showSnack(message: String) {
        snackbar = message
    }

    fun dismissSnack() {
        snackbar = null
    }

    /** الانتقال بعد الافتتاحية. */
    fun splashFinished() {
        viewModelScope.launch {
            val s = settingsRepo.current()
            settingsRepo.update { it.copy(splashSeen = true) }
            screen = if (!s.onboarded) Screen.Onboarding else Screen.Home
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepo.update { it.copy(onboarded = true) }
            screen = Screen.Home
        }
    }

    fun openEditor(design: WidgetDesign) {
        screen = Screen.Editor(design)
    }

    fun goHome() {
        screen = Screen.Home
    }

    fun open(screen: Screen) {
        this.screen = screen
    }

    fun back() {
        screen = when (screen) {
            is Screen.Editor, is Screen.Settings, is Screen.Pro, is Screen.About,
            is Screen.Help, is Screen.Privacy -> Screen.Home
            else -> Screen.Home
        }
    }

    fun saveDesign(design: WidgetDesign) {
        viewModelScope.launch {
            designsRepo.save(design)
            designsRepo.bumpUsage(design.id)
            showSnack("حُفظ التصميم «${design.name}»")
        }
    }

    fun deleteDesign(id: String) {
        viewModelScope.launch { designsRepo.delete(id) }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch { designsRepo.toggleFavorite(id) }
    }

    fun copyDesign(design: WidgetDesign): WidgetDesign {
        val copy = design.copy(
            id = "u${System.currentTimeMillis()}",
            name = "${design.name} — نسخة",
            userDesign = true,
            createdAt = System.currentTimeMillis(),
            pro = design.pro && false
        )
        viewModelScope.launch { designsRepo.save(copy) }
        return copy
    }

    /** إضافة ودجت للشاشة (مع وصفة بانتظار الربط). */
    fun pinToHome(design: WidgetDesign): Boolean {
        val app = getApplication<Application>()
        val ok = com.bilawr.app.widgets.WidgetPinner.pin(app, design.type, design)
        if (ok) {
            pendingPin = design
            viewModelScope.launch { designsRepo.bumpUsage(design.id) }
            showSnack("اضغط مطولاً على الشاشة واختر «الودجتس» لإتمام الإضافة")
        } else {
            showSnack("جهازك لا يدعم الإضافة المباشرة — أضف الودجت يدوياً من قائمة الودجتس")
        }
        return ok
    }

    /** روابط مشاركة التصميم: bilawr://design/<id> */
    fun handleIntent(intent: Intent) {
        val designId = intent.data?.lastPathSegment
            ?: intent.getStringExtra("open_design")
        if (designId != null) {
            val design = Catalog.get(designId)
                ?: run {
                    var found: WidgetDesign? = null
                    viewModelScope.launch {
                        designsRepo.designs.collect { list ->
                            if (found == null) list.firstOrNull { it.id == designId }?.let {
                                found = it
                                screen = Screen.Editor(it)
                            }
                        }
                    }
                    null
                }
            if (design != null) screen = Screen.Editor(design)
        }
    }
}
