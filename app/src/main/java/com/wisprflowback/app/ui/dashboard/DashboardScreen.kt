package com.wisprflowback.app.ui.dashboard

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wisprflowback.app.core.model.SupportedLanguages
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.ui.components.SettingsCard
import com.wisprflowback.app.ui.components.SettingsNavRow
import com.wisprflowback.app.ui.components.StatusDot
import com.wisprflowback.app.ui.theme.AmberWarning
import com.wisprflowback.app.ui.theme.CoralAccent
import com.wisprflowback.app.ui.theme.EmeraldSuccess
import com.wisprflowback.app.ui.theme.IndigoLight
import com.wisprflowback.app.ui.theme.IndigoPrimary

@Composable
fun DashboardScreen(
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenExcludedApps: () -> Unit,
    onOpenCalibration: () -> Unit,
    viewModel: DashboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isActive = state.preferences.serviceEnabled && state.permissions.allCoreGranted
    val isOfflineEffective = state.preferences.offlineModeOnly || !state.isOnline
    val activeLangLabel = SupportedLanguages.fromCode(state.preferences.dictationLanguageCode).displayName

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Wispr Flow Back", style = MaterialTheme.typography.headlineMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusDot(granted = isActive && !state.preferences.servicePaused)
                        Text(
                            text = when {
                                !state.permissions.allCoreGranted -> "Permissions needed"
                                isActive && state.preferences.servicePaused -> "Paused"
                                isActive -> "Ready when typing"
                                else -> "Assistant off"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isOfflineEffective) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = "Offline mode",
                                tint = AmberWarning,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Crash-safe permission revocation banner
        if (!state.permissions.allCoreGranted) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.14f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = AmberWarning
                            )
                            Text(
                                "Action needed to enable overlay",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Missing: ${state.permissions.missingCoreLabels.joinToString(", ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.permissions.overlayGranted) {
                                TextButton(onClick = {
                                    context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                                }) {
                                    Text("Overlay")
                                }
                            }
                            if (!state.permissions.accessibilityEnabled) {
                                TextButton(onClick = {
                                    context.startActivity(PermissionHelper.accessibilitySettingsIntent())
                                }) {
                                    Text("Accessibility")
                                }
                            }
                            if (!state.permissions.microphoneGranted) {
                                TextButton(onClick = {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }) {
                                    Text("Microphone")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hero Overlay Control Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (isActive && !state.preferences.servicePaused) {
                                listOf(IndigoPrimary, IndigoLight)
                            } else {
                                listOf(Color(0xFF23263B), Color(0xFF333856))
                            }
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Floating Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = activeLangLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { enabled ->
                                if (enabled && !state.permissions.allCoreGranted) {
                                    if (!state.permissions.overlayGranted) {
                                        context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                                    } else if (!state.permissions.accessibilityEnabled) {
                                        context.startActivity(PermissionHelper.accessibilitySettingsIntent())
                                    } else if (!state.permissions.microphoneGranted) {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    viewModel.toggleService(enabled)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IndigoPrimary,
                                checkedTrackColor = Color.White
                            )
                        )
                    }

                    if (isActive) {
                        Button(
                            onClick = { viewModel.togglePause() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = if (state.preferences.servicePaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.preferences.servicePaused) "Resume overlay" else "Pause overlay")
                        }
                    }
                }
            }
        }

        // Weekly stats row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Mic,
                    iconTint = IndigoPrimary,
                    value = state.weeklyStats.wordsDictated.toString(),
                    label = "Words dictated",
                    sublabel = "Last 7 days"
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.VolumeUp,
                    iconTint = CoralAccent,
                    value = state.weeklyStats.messagesReadAloud.toString(),
                    label = "Read aloud",
                    sublabel = "${state.weeklyStats.wordsReadAloud} words"
                )
            }
        }

        // Quick actions
        item {
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Mic,
                    title = "Test microphone & cleanup",
                    subtitle = if (state.preferences.calibrationCompleted) "Calibrated — tap to re-test" else "Run quick first-time calibration",
                    iconTint = EmeraldSuccess,
                    onClick = onOpenCalibration
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Block,
                    title = "Excluded apps",
                    subtitle = "${state.preferences.excludedPackages.size} apps hidden for privacy",
                    iconTint = CoralAccent,
                    onClick = onOpenExcludedApps
                )
                SettingsNavRow(
                    icon = Icons.Rounded.History,
                    title = "Activity history",
                    subtitle = if (state.preferences.historyEnabled) "Local log enabled" else "History logging paused",
                    iconTint = IndigoPrimary,
                    onClick = onOpenHistory
                )
                SettingsNavRow(
                    icon = Icons.Rounded.Settings,
                    title = "Preferences & voices",
                    subtitle = "Languages, TTS voices, offline mode, appearance",
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onOpenSettings
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    sublabel: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
