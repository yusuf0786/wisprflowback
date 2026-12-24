package com.wisprflowback.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.wisprflowback.app.LocalAppContainer
import com.wisprflowback.app.di.viewModelFactory
import com.wisprflowback.app.ui.auth.AuthScreen
import com.wisprflowback.app.ui.auth.AuthViewModel
import com.wisprflowback.app.ui.dashboard.DashboardScreen
import com.wisprflowback.app.ui.dashboard.DashboardViewModel
import com.wisprflowback.app.ui.history.HistoryScreen
import com.wisprflowback.app.ui.history.HistoryViewModel
import com.wisprflowback.app.ui.onboarding.CalibrationScreen
import com.wisprflowback.app.ui.onboarding.CalibrationViewModel
import com.wisprflowback.app.ui.onboarding.OnboardingScreen
import com.wisprflowback.app.ui.settings.AccountDataScreen
import com.wisprflowback.app.ui.settings.ExcludedAppsScreen
import com.wisprflowback.app.ui.settings.PrivacyInfoScreen
import com.wisprflowback.app.ui.settings.SettingsScreen
import com.wisprflowback.app.ui.settings.SettingsViewModel
import com.wisprflowback.app.ui.settings.VoiceSelectionScreen
import com.wisprflowback.app.ui.settings.VoiceSelectionViewModel
import kotlinx.coroutines.launch

sealed class Route(val path: String) {
    data object Onboarding : Route("onboarding")
    data object Calibration : Route("calibration")
    data object Dashboard : Route("dashboard")
    data object Settings : Route("settings")
    data object ExcludedApps : Route("excluded_apps")
    data object Voices : Route("voices")
    data object AccountData : Route("account_data")
    data object PrivacyInfo : Route("privacy_info")
    data object Auth : Route("auth")
    data object History : Route("history")
}

@Composable
fun WisprNavHost(onboardingCompleted: Boolean) {
    val navController = rememberNavController()
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()

    val startDestination = if (onboardingCompleted) Route.Dashboard.path else Route.Onboarding.path

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Route.Onboarding.path) {
            OnboardingScreen(
                onFinished = { goToCalibration ->
                    scope.launch { container.settingsRepository.setOnboardingCompleted(true) }
                    val target = if (goToCalibration) Route.Calibration.path else Route.Dashboard.path
                    navController.navigate(target) {
                        popUpTo(Route.Onboarding.path) { inclusive = true }
                    }
                }
            )
        }

        composable(Route.Calibration.path) {
            val vm: CalibrationViewModel = viewModel(
                factory = viewModelFactory { CalibrationViewModel(container) }
            )
            CalibrationScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onDone = {
                    navController.navigate(Route.Dashboard.path) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Route.Dashboard.path) {
            val vm: DashboardViewModel = viewModel(
                factory = viewModelFactory { DashboardViewModel(container) }
            )
            DashboardScreen(
                viewModel = vm,
                onOpenSettings = { navController.navigate(Route.Settings.path) },
                onOpenHistory = { navController.navigate(Route.History.path) },
                onOpenExcludedApps = { navController.navigate(Route.ExcludedApps.path) },
                onOpenCalibration = { navController.navigate(Route.Calibration.path) }
            )
        }

        composable(Route.Settings.path) {
            val vm: SettingsViewModel = viewModel(
                factory = viewModelFactory { SettingsViewModel(container) }
            )
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenExcludedApps = { navController.navigate(Route.ExcludedApps.path) },
                onOpenVoices = { navController.navigate(Route.Voices.path) },
                onOpenAccountData = { navController.navigate(Route.AccountData.path) },
                onOpenPrivacyInfo = { navController.navigate(Route.PrivacyInfo.path) }
            )
        }

        composable(Route.ExcludedApps.path) {
            val vm: SettingsViewModel = viewModel(
                factory = viewModelFactory { SettingsViewModel(container) }
            )
            ExcludedAppsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.Voices.path) {
            val settingsVm: SettingsViewModel = viewModel(
                factory = viewModelFactory { SettingsViewModel(container) }
            )
            val voicesVm: VoiceSelectionViewModel = viewModel(
                factory = viewModelFactory { VoiceSelectionViewModel(container.context) }
            )
            VoiceSelectionScreen(
                settingsViewModel = settingsVm,
                voiceSelectionViewModel = voicesVm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.AccountData.path) {
            val vm: SettingsViewModel = viewModel(
                factory = viewModelFactory { SettingsViewModel(container) }
            )
            AccountDataScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenAuth = { navController.navigate(Route.Auth.path) },
                onDataWiped = {
                    navController.navigate(Route.Onboarding.path) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Route.PrivacyInfo.path) {
            PrivacyInfoScreen(
                onBack = { navController.popBackStack() },
                onRevisitOnboarding = { navController.navigate(Route.Onboarding.path) }
            )
        }

        composable(Route.Auth.path) {
            val vm: AuthViewModel = viewModel(
                factory = viewModelFactory { AuthViewModel(container.authRepository) }
            )
            AuthScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Route.History.path) {
            val vm: HistoryViewModel = viewModel(
                factory = viewModelFactory { HistoryViewModel(container) }
            )
            HistoryScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
