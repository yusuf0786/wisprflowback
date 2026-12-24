package com.wisprflowback.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.core.model.SupportedLanguages
import com.wisprflowback.app.core.model.ThemeMode
import com.wisprflowback.app.ui.components.SectionHeader
import com.wisprflowback.app.ui.components.SettingsCard
import com.wisprflowback.app.ui.components.SettingsNavRow
import com.wisprflowback.app.ui.components.SettingsToggleRow
import com.wisprflowback.app.ui.theme.AmberWarning
import com.wisprflowback.app.ui.theme.CoralAccent
import com.wisprflowback.app.ui.theme.EmeraldSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenExcludedApps: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenAccountData: () -> Unit,
    onOpenPrivacyInfo: () -> Unit,
    onOpenAuth: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val prefs by viewModel.preferences.collectAsState()
    var showDictationLangDialog by remember { mutableStateOf(false) }
    var showTtsLangDialog by remember { mutableStateOf(false) }
    var showLlmDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { SectionHeader("Languages & Speech") }
            item {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Rounded.Language,
                        title = "Dictation language",
                        subtitle = SupportedLanguages.fromCode(prefs.dictationLanguageCode).displayName,
                        onClick = { showDictationLangDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.Translate,
                        title = "Read-aloud language",
                        subtitle = SupportedLanguages.fromCode(prefs.ttsLanguageCode).displayName,
                        iconTint = CoralAccent,
                        onClick = { showTtsLangDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Auto-detect per sentence",
                        subtitle = "Switches Hindi & English voices automatically",
                        checked = prefs.autoDetectLanguage,
                        onCheckedChange = viewModel::setAutoDetectLanguage
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.Translate,
                        title = "Hinglish code-switching",
                        subtitle = "Preserve mixed Hindi + English words while dictating",
                        checked = prefs.preferHinglishHandling,
                        iconTint = EmeraldSuccess,
                        onCheckedChange = viewModel::setPreferHinglish
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = "TTS voices & speed",
                        subtitle = "Speed: ${prefs.ttsSpeed}x • Choose English & Hindi voices",
                        iconTint = CoralAccent,
                        onClick = onOpenVoices
                    )
                }
            }

            item { SectionHeader("Cleanup & Offline Mode") }
            item {
                SettingsCard {
                    SettingsToggleRow(
                        icon = Icons.Rounded.WifiOff,
                        title = "Prefer offline mode",
                        subtitle = "Always use on-device STT & TTS even when online",
                        checked = prefs.offlineModeOnly,
                        iconTint = AmberWarning,
                        onCheckedChange = viewModel::setOfflineMode
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Smart text cleanup",
                        subtitle = "Remove fillers, fix punctuation & capitalization",
                        checked = prefs.llmCleanupEnabled,
                        iconTint = EmeraldSuccess,
                        onCheckedChange = viewModel::setLlmCleanupEnabled
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Optional LLM endpoint",
                        subtitle = if (prefs.llmEndpointUrl.isBlank()) "Using fast local cleanup (offline)" else prefs.llmEndpointUrl,
                        onClick = { showLlmDialog = true }
                    )
                }
            }

            item { SectionHeader("Overlay Appearance") }
            item {
                SettingsCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Bubble size", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OverlaySize.entries.forEach { size ->
                                FilterChip(
                                    selected = prefs.overlaySize == size,
                                    onClick = { viewModel.setOverlaySize(size) },
                                    label = { Text(size.label) }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Theme", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic feedback",
                        subtitle = "Subtle vibration on mic & speaker actions",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Reset bubble position",
                        subtitle = "Move back to default bottom-right above keyboard",
                        onClick = viewModel::resetOverlayPosition
                    )
                }
            }

            item { SectionHeader("Privacy & Data") }
            item {
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Rounded.Block,
                        title = "Excluded apps",
                        subtitle = "${prefs.excludedPackages.size} apps blocked (banking, passwords, etc.)",
                        iconTint = CoralAccent,
                        onClick = onOpenExcludedApps
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.History,
                        title = "Save local history",
                        subtitle = "Stored only on your device by default",
                        checked = prefs.historyEnabled,
                        onCheckedChange = viewModel::setHistoryEnabled
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsToggleRow(
                        icon = Icons.Rounded.CloudSync,
                        title = "Opt-in cloud sync",
                        subtitle = "Sync history to Firestore when signed in",
                        checked = prefs.cloudSyncOptIn,
                        onCheckedChange = viewModel::setCloudSyncOptIn
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.ManageAccounts,
                        title = "Account & data",
                        subtitle = "Sign in, export history JSON, delete data/account",
                        onClick = onOpenAccountData
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    SettingsNavRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy & permissions guide",
                        subtitle = "Review how Accessibility & Mic are used",
                        onClick = onOpenPrivacyInfo
                    )
                }
            }
        }
    }

    if (showDictationLangDialog) {
        LanguagePickerDialog(
            title = "Dictation Language",
            selectedCode = prefs.dictationLanguageCode,
            onSelect = {
                viewModel.setDictationLanguage(it)
                showDictationLangDialog = false
            },
            onDismiss = { showDictationLangDialog = false }
        )
    }

    if (showTtsLangDialog) {
        LanguagePickerDialog(
            title = "Read-Aloud Language",
            selectedCode = prefs.ttsLanguageCode,
            onSelect = {
                viewModel.setTtsLanguage(it)
                showTtsLangDialog = false
            },
            onDismiss = { showTtsLangDialog = false }
        )
    }

    if (showLlmDialog) {
        LlmEndpointDialog(
            initialUrl = prefs.llmEndpointUrl,
            initialKey = prefs.llmApiKey,
            onSave = { url, key ->
                viewModel.setLlmConfig(url, key)
                showLlmDialog = false
            },
            onDismiss = { showLlmDialog = false }
        )
    }
}

@Composable
private fun LanguagePickerDialog(
    title: String,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                SupportedLanguages.all.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = lang.code == selectedCode,
                            onClick = { onSelect(lang.code) }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(lang.displayName, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                lang.nativeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun LlmEndpointDialog(
    initialUrl: String,
    initialKey: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var key by remember { mutableStateOf(initialKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("LLM Cleanup Endpoint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Optional OpenAI-compatible HTTPS endpoint for smarter filler removal and punctuation. Leave blank to use fast on-device cleanup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS Endpoint URL") },
                    placeholder = { Text("https://api.openai.com/v1/chat/completions") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("API Key (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(url, key) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
