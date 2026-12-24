package com.wisprflowback.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.ui.theme.CoralAccent
import com.wisprflowback.app.ui.theme.EmeraldSuccess
import com.wisprflowback.app.ui.theme.IndigoLight
import com.wisprflowback.app.ui.theme.IndigoPrimary

/**
 * 4-screen onboarding flow that explains each permission in plain language
 * before sending the user to system settings or requesting runtime access.
 * Requests each permission one step at a time (never all at once on launch).
 */
@Composable
fun OnboardingScreen(
    onFinished: (goToCalibration: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var page by remember { mutableIntStateOf(0) }
    var permissions by remember { mutableStateOf(PermissionHelper.checkAll(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = PermissionHelper.checkAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissions = PermissionHelper.checkAll(context)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissions = PermissionHelper.checkAll(context)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { index ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .size(width = if (index == page) 24.dp else 8.dp, height = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (index <= page) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
                TextButton(onClick = { onFinished(false) }) {
                    Text("Skip")
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            when (page) {
                0 -> OnboardingPageContent(
                    icon = Icons.Rounded.GraphicEq,
                    accentColors = listOf(IndigoPrimary, IndigoLight),
                    title = "Voice typing & reading in any app",
                    body = "Wispr Flow Back floats a tiny bubble only while you're typing. Tap Mic to dictate in English, Hindi, or Hinglish — or tap Speaker to listen to messages aloud.",
                    bulletPoints = listOf(
                        "Smart cleanup removes fillers and fixes punctuation",
                        "Auto-switches Hindi and English voices while reading",
                        "Ships with Excluded Apps for banking & passwords"
                    )
                )

                1 -> OnboardingPageContent(
                    icon = Icons.Rounded.Layers,
                    accentColors = listOf(IndigoPrimary, CoralAccent),
                    title = "Allow floating bubble",
                    body = "We need 'Display over other apps' so the tiny assistant bubble can float neatly above your keyboard in WhatsApp, Gmail, Notes, and any other app.",
                    statusGranted = permissions.overlayGranted,
                    statusLabel = if (permissions.overlayGranted) "Overlay permission granted" else "Not granted yet",
                    actionLabel = if (permissions.overlayGranted) "Granted" else "Open Overlay Settings",
                    onAction = {
                        if (!permissions.overlayGranted) {
                            context.startActivity(PermissionHelper.overlaySettingsIntent(context))
                        }
                    }
                )

                2 -> OnboardingPageContent(
                    icon = Icons.Rounded.AccessibilityNew,
                    accentColors = listOf(CoralAccent, Color(0xFFFFA07A)),
                    title = "Detect typing & read screen text",
                    body = "Android Accessibility lets the bubble appear only when a text box and keyboard are open, insert your dictated text at the cursor, and read messages aloud. It never runs in your excluded apps.",
                    statusGranted = permissions.accessibilityEnabled,
                    statusLabel = if (permissions.accessibilityEnabled) "Accessibility service enabled" else "Not enabled yet",
                    actionLabel = if (permissions.accessibilityEnabled) "Enabled" else "Open Accessibility Settings",
                    onAction = {
                        if (!permissions.accessibilityEnabled) {
                            context.startActivity(PermissionHelper.accessibilitySettingsIntent())
                        }
                    }
                )

                3 -> OnboardingPageContent(
                    icon = Icons.Rounded.Mic,
                    accentColors = listOf(EmeraldSuccess, IndigoLight),
                    title = "Microphone & ready notification",
                    body = "Microphone access lets you dictate only when you tap the Mic button. Notifications keep the minimal Pause/Resume control visible while the assistant runs.",
                    statusGranted = permissions.microphoneGranted && permissions.notificationsGranted,
                    statusLabel = when {
                        permissions.microphoneGranted && permissions.notificationsGranted -> "All set!"
                        permissions.microphoneGranted -> "Mic granted • Notification optional"
                        else -> "Microphone permission needed"
                    },
                    actionLabel = when {
                        !permissions.microphoneGranted -> "Allow Microphone"
                        !permissions.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                            "Allow Notifications"
                        else -> "Ready"
                    },
                    onAction = {
                        when {
                            !permissions.microphoneGranted ->
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            !permissions.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (page > 0) {
                    OutlinedButton(
                        onClick = { page-- },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (page < 3) {
                            page++
                        } else {
                            onFinished(permissions.microphoneGranted)
                        }
                    },
                    modifier = Modifier
                        .weight(if (page > 0) 1.6f else 1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (page < 3) "Continue" else "Test Microphone")
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(
    icon: ImageVector,
    accentColors: List<Color>,
    title: String,
    body: String,
    bulletPoints: List<String> = emptyList(),
    statusGranted: Boolean? = null,
    statusLabel: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(accentColors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (bulletPoints.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    bulletPoints.forEach { point ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(text = point, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (statusGranted != null && statusLabel != null && actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (statusGranted) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onAction,
                        enabled = !statusGranted,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}
