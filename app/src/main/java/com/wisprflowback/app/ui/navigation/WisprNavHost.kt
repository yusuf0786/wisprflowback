package com.wisprflowback.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.ui.auth.AuthScreen
import com.wisprflowback.app.ui.dashboard.DashboardScreen
import com.wisprflowback.app.ui.history.HistoryScreen
import com.wisprflowback.app.ui.onboarding.CalibrationScreen
import com.wisprflowback.app.ui.onboarding.OnboardingScreen
import com.wisprflowback.app.ui.settings.AccountDataScreen
import com.wisprflowback.app.ui.settings.ExcludedAppsScreen
import com.wisprflowback.app.ui.settings.PrivacyInfoScreen
import com.wisprflowback.app.ui.settings.SettingsScreen
import com.wisprflowback.app.ui.settings.VoiceSelectionScreen
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val CALIBRATION = "calibration"
    const val DASHBOARD = "dashboard"
    const val SETTINGS = "settings"
    const val EXCLUDED_APPS = "excluded_apps"
    const val VOICES = "voices"
    const val ACCOUNT_DATA = "account_data"
    const val PRIVACY_INFO = "privacy_info"
    const val AUTH = "auth"
    const val HISTORY = "history"
}

@Composable
fun WisprNavHost(onboardingCompleted: Boolean) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as WisprFlowApplication
    val scope = rememberCoroutineScope()

    val startDestination = if (onboardingCompleted) Routes.DASHBOARD else Routes.ONBOARDING

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinished = { goToCalibration ->
                    scope.launch { app.settingsRepository.setOnboardingCompleted(true) }
                    if (goToCalibration) {
                        navController.navigate(Routes.CALIBRATION) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    } else {
                        navController.navigate(Routes.DASHBOARD) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.CALIBRATION) {
            CalibrationScreen(
                onBack = { navController.popBackStack() },
                onDone = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenExcludedApps = { navController.navigate(Routes.EXCLUDED_APPS) },
                onOpenCalibration = { navController.navigate(Routes.CALIBRATION) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenExcludedApps = { navController.navigate(Routes.EXCLUDED_APPS) },
                onOpenVoices = { navController.navigate(Routes.VOICES) },
                onOpenAccountData = { navController.navigate(Routes.ACCOUNT_DATA) },
                onOpenPrivacyInfo = { navController.navigate(Routes.PRIVACY_INFO) },
                onOpenAuth = { navController.navigate(Routes.AUTH) }
            )
        }

        composable(Routes.EXCLUDED_APPS) {
            ExcludedAppsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.VOICES) {
            VoiceSelectionScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.ACCOUNT_DATA) {
            AccountDataScreen(
                onBack = { navController.popBackStack() },
                onOpenAuth = { navController.navigate(Routes.AUTH) },
                onDataWiped = {
                    navController.navigate(Routes.ONBOARDING) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.PRIVACY_INFO) {
            PrivacyInfoScreen(
                onBack = { navController.popBackStack() },
                onRevisitOnboarding = { navController.navigate(Routes.ONBOARDING) }
            )
        }

        composable(Routes.AUTH) {
            AuthScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { navController.popBackStack() })
        }
    }
}
