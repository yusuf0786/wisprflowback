package com.wisprflowback.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wisprflowback.app.service.tts.AndroidTtsEngine
import com.wisprflowback.app.service.tts.VoiceInfo
import com.wisprflowback.app.ui.components.SectionHeader
import com.wisprflowback.app.ui.components.SettingsCard
import com.wisprflowback.app.ui.components.SettingsToggleRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSelectionScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    var voices by remember { mutableStateOf<List<VoiceInfo>>(emptyList()) }
    val ttsEngine = remember { AndroidTtsEngine(context) }

    DisposableEffect(Unit) {
        ttsEngine.initialize { ready ->
            if (ready) {
                voices = ttsEngine.availableVoices()
            }
        }
        onDispose { ttsEngine.release() }
    }

    val englishVoices = voices.filter { it.localeTag.startsWith("en") }
    val hindiVoices = voices.filter { it.localeTag.startsWith("hi") }
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TTS Voices & Speed") },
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionHeader("Playback Speed") }
            item {
                SettingsCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        speeds.forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(prefs.ttsSpeed - spd) < 0.05f,
                                onClick = { viewModel.setTtsSpeed(spd) },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Cloud Upgrade (Optional)") }
            item {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Cloud,
                        title = "Prefer cloud TTS voices",
                        subtitle = "Falls back to on-device TTS when offline or unconfigured",
                        checked = prefs.useCloudTts,
                        onCheckedChange = viewModel::setUseCloudTts
                    )
                }
            }

            item { SectionHeader("English Voices") }
            item {
                SettingsCard {
                    VoiceOptionRow(
                        label = "System default (English)",
                        sublabel = "Automatic best available",
                        selected = prefs.englishTtsVoiceName == null,
                        onClick = { viewModel.setEnglishVoice(null) }
                    )
                    englishVoices.forEach { voice ->
                        VoiceOptionRow(
                            label = voice.label,
                            sublabel = if (voice.isOfflineCapable) "On-device" else "Requires network",
                            selected = prefs.englishTtsVoiceName == voice.name,
                            onClick = { viewModel.setEnglishVoice(voice.name) }
                        )
                    }
                }
            }

            item { SectionHeader("Hindi Voices (हिन्दी)") }
            item {
                SettingsCard {
                    VoiceOptionRow(
                        label = "System default (Hindi)",
                        sublabel = "Automatic best available",
                        selected = prefs.hindiTtsVoiceName == null,
                        onClick = { viewModel.setHindiVoice(null) }
                    )
                    if (hindiVoices.isEmpty()) {
                        Text(
                            "No Hindi voice pack detected yet. Install Hindi in Android Settings → Text-to-speech for native Hindi playback.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        hindiVoices.forEach { voice ->
                            VoiceOptionRow(
                                label = voice.label,
                                sublabel = if (voice.isOfflineCapable) "On-device" else "Requires network",
                                selected = prefs.hindiTtsVoiceName == voice.name,
                                onClick = { viewModel.setHindiVoice(voice.name) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceOptionRow(
    label: String,
    sublabel: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
