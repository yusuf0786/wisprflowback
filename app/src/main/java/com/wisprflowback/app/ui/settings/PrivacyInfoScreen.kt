package com.wisprflowback.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wisprflowback.app.ui.components.SettingsCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyInfoScreen(
    onBack: () -> Unit,
    onRevisitOnboarding: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Permissions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PolicyCard(
                    title = "Accessibility Service",
                    body = "Used strictly to (1) detect when an editable text box and keyboard are visible so the bubble appears only while typing, (2) insert your dictated text at the cursor, and (3) read visible text aloud when you tap Speaker. Password fields and Excluded Apps are always skipped."
                )
            }
            item {
                PolicyCard(
                    title = "Microphone (RECORD_AUDIO)",
                    body = "Audio is captured only after you tap the Mic button inside the overlay or the calibration screen. Dictation stops immediately when you tap Stop or Cancel."
                )
            }
            item {
                PolicyCard(
                    title = "Display Over Other Apps",
                    body = "Required to render the small draggable floating bubble above your keyboard inside chat, email, and note apps."
                )
            }
            item {
                PolicyCard(
                    title = "Local-First Storage & Opt-In Cloud Sync",
                    body = "Dictation and read-aloud history stay on your device in a local Room database. Nothing is uploaded to Firebase unless you explicitly sign in and toggle Opt-in cloud sync."
                )
            }
            item {
                PolicyCard(
                    title = "Analytics & Crash Reports",
                    body = "When Firebase is configured, only aggregate operational events (e.g., overlay enabled, STT error code) and crash stack traces are logged — never the text you dictate or read aloud."
                )
            }
            item {
                TextButton(onClick = onRevisitOnboarding) {
                    Text("Re-open permission walkthrough")
                }
            }
        }
    }
}

@Composable
private fun PolicyCard(title: String, body: String) {
    SettingsCard {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
