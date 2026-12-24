package com.wisprflowback.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.di.AppContainer
import com.wisprflowback.app.di.appContainer
import com.wisprflowback.app.ui.navigation.WisprNavHost
import com.wisprflowback.app.ui.theme.WisprFlowBackTheme

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("LocalAppContainer not provided")
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = appContainer

        setContent {
            val prefs by container.settingsRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)
            val resolvedPrefs = prefs ?: UserPreferences()

            CompositionLocalProvider(LocalAppContainer provides container) {
                WisprFlowBackTheme(themeMode = resolvedPrefs.themeMode) {
                    if (prefs == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        WisprNavHost(onboardingCompleted = resolvedPrefs.onboardingCompleted)
                    }
                }
            }
        }
    }
}
