package com.wisprflowback.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wisprflowback.app.core.model.UserPreferences
import com.wisprflowback.app.ui.navigation.WisprNavHost
import com.wisprflowback.app.ui.theme.WisprFlowBackTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as WisprFlowApplication

        setContent {
            val prefs by app.settingsRepository.preferences.collectAsState(initial = null)
            val resolvedPrefs = prefs ?: UserPreferences()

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
