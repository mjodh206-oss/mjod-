package com.bilawr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.bilawr.app.ui.home.HomeScreen
import com.bilawr.app.ui.onboarding.OnboardingScreen
import com.bilawr.app.ui.editor.EditorScreen
import com.bilawr.app.ui.settings.AboutScreen
import com.bilawr.app.ui.settings.HelpScreen
import com.bilawr.app.ui.settings.ProScreen
import com.bilawr.app.ui.settings.SettingsScreen
import com.bilawr.app.ui.splash.SplashScreen
import com.bilawr.app.ui.theme.BilawrColors
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        vm.handleIntent(intent)
        setContent {
            MaterialTheme {
                Surface(color = Color(BilawrColors.InkLong)) {
                    AppRoot(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        vm.handleIntent(intent)
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    val start by vm.start.collectAsState()
    val screen by vm.screen.collectAsState()
    val onboarded by vm.onboardingDone.collectAsState()
    val splashSettings by vm.settings.collectAsState()
    val splashHaptic = splashSettings.splashHaptic
    val splashSound = splashSettings.splashSound

    var showingSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(if (start == SplashStart.SHORT) 1500 else 3500)
        showingSplash = false
    }

    AnimatedContent(
        targetState = showingSplash,
        transitionSpec = {
            fadeIn(tween(500)) togetherWith fadeOut(tween(300))
        },
        label = "root"
    ) { splash ->
        if (splash) {
            SplashScreen(
                full = start != SplashStart.SHORT,
                haptic = splashHaptic,
                sound = splashSound,
                onFinished = { showingSplash = false },
                onSkip = { showingSplash = false }
            )
        } else {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                when {
                    !onboarded -> OnboardingScreen { vm.completeOnboarding() }
                    else -> when (screen) {
                        Screen.Home -> HomeScreen(vm)
                        Screen.Editor -> EditorScreen(vm)
                        Screen.Settings -> SettingsScreen(vm)
                        Screen.Pro -> ProScreen(vm)
                        Screen.About -> AboutScreen(vm)
                        Screen.Help -> HelpScreen(vm)
                    }
                }
            }
        }
    }
}
