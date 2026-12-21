package com.pangoli.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.google.android.gms.ads.MobileAds
import com.pangoli.app.data.PangoliPrefs
import com.pangoli.app.remote.PangoliModelHub
import com.pangoli.app.remote.PangoliRemote
import com.pangoli.app.service.DynamicIslandService
import com.pangoli.app.ui.components.LiquidGlassBottomBar
import com.pangoli.app.ui.components.PangoliTab
import com.pangoli.app.ui.screens.ConnectScreen
import com.pangoli.app.ui.screens.OnboardingScreen
import com.pangoli.app.ui.screens.SettingsScreen
import com.pangoli.app.ui.screens.VoiceScreen
import com.pangoli.app.ui.theme.LocalPangoliColors
import com.pangoli.app.ui.theme.PangoliTheme

class MainActivity : ComponentActivity() {

    private fun handleAssistIntent(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        if (action == Intent.ACTION_ASSIST || action == "android.intent.action.VOICE_COMMAND") {
            DynamicIslandService.start(applicationContext)
            moveTaskToBack(true)
            return true
        }
        return false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAssistIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MobileAds.initialize(this) {}

        val prefs = PangoliPrefs(applicationContext)
        PangoliModelHub.start(applicationContext)
        if (prefs.remoteServerEnabled) {
            PangoliRemote.startServer(applicationContext)
        }

        if (handleAssistIntent(intent)) {
            return
        }

        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var darkMode by remember { mutableStateOf(themeMode != "light") }
            var accentColorId by remember { mutableStateOf(prefs.accentColorId) }
            var onboardingDone by remember { mutableStateOf(prefs.onboardingCompleted) }
            var assistantAllowed by remember { mutableStateOf(prefs.assistantAllowed) }
            var selectedTab by remember { mutableStateOf(PangoliTab.VOICE) }

            PangoliTheme(darkMode = darkMode, accentId = accentColorId, themeMode = themeMode) {
                val view = LocalView.current
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkMode
                    controller.isAppearanceLightNavigationBars = !darkMode
                }
                val colors = LocalPangoliColors.current
                if (!onboardingDone) {
                    OnboardingScreen(
                        assistantAllowed = assistantAllowed,
                        onAssistantAllowed = {
                            assistantAllowed = true
                            prefs.assistantAllowed = true
                        },
                        onComplete = {
                            prefs.onboardingCompleted = true
                            onboardingDone = true
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.canvas)
                    ) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 16 })
                                    .togetherWith(fadeOut(tween(160)))
                            },
                            label = "tabAnim"
                        ) { tab ->
                            when (tab) {
                                PangoliTab.CONNECT -> ConnectScreen(prefs = prefs)
                                PangoliTab.VOICE -> VoiceScreen(prefs = prefs)
                                PangoliTab.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    darkMode = darkMode,
                                    themeMode = themeMode,
                                    accentColorId = accentColorId,
                                    onSelectThemeMode = { mode ->
                                        themeMode = mode
                                        darkMode = mode != "light"
                                        prefs.themeMode = mode
                                    },
                                    onToggleDarkMode = { enabled ->
                                        val next = if (enabled) "dark" else "light"
                                        themeMode = next
                                        darkMode = enabled
                                        prefs.themeMode = next
                                    },
                                    onSelectAccentColor = { id ->
                                        accentColorId = id
                                        prefs.accentColorId = id
                                    },
                                    onReopenOnboarding = {
                                        onboardingDone = false
                                    }
                                )
                            }
                        }

                        LiquidGlassBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
