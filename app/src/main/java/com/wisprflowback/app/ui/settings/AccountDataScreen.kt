package com.wisprflowback.app.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.ui.components.SectionHeader
import com.wisprflowback.app.ui.components.SettingsCard
import com.wisprflowback.app.ui.components.SettingsNavRow
import com.wisprflowback.app.ui.theme.CrimsonError
import kotlinx.coroutines.launch

/**
 * Play Store Data Safety compliant screen: account management, history export,
 * delete local/cloud history, and full account deletion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDataScreen(
    onBack: () -> Unit,
    onOpenAuth: () -> Unit,
    onDataWiped: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = context.applicationContext as WisprFlowApplication
    val authState by app.authRepository.state.collectAsState()
    val scope = rememberCoroutineScope()

    var showDeleteHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account & Data") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader("Account")
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Person,
                    title = authState.account?.email ?: "Sign in / Create account",
                    subtitle = when {
                        authState.account != null -> "Signed in • Tap to manage or sign out"
                        authState.firebaseConfigured -> "Optional for cloud history sync"
                        else -> "Offline mode (Firebase not configured yet)"
                    },
                    onClick = onOpenAuth
                )
            }

            SectionHeader("Your Data")
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Download,
                    title = "Export history as JSON",
                    subtitle = "Share or save a copy of your local records",
                    onClick = {
                        scope.launch {
                            val json = viewModel.exportHistoryJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "Wispr Flow Back History Export")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export history"))
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsNavRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete all history",
                    subtitle = "Clears local log (and synced cloud history if signed in)",
                    iconTint = CrimsonError,
                    onClick = { showDeleteHistoryDialog = true }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsNavRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete account & reset app",
                    subtitle = "Removes account, preferences, and all stored history",
                    iconTint = CrimsonError,
                    onClick = { showDeleteAccountDialog = true }
                )
            }
        }
    }

    if (showDeleteHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteHistoryDialog = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete all history?") },
            text = { Text("This permanently deletes all saved dictation and read-aloud logs.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAllHistory()
                    showDeleteHistoryDialog = false
                }) {
                    Text("Delete", color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteHistoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete account & reset?") },
            text = { Text("This deletes your Firebase account (if signed in), local history, and all settings.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAccountDialog = false
                    viewModel.deleteAccountAndData(onDataWiped)
                }) {
                    Text("Delete Everything", color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") }
            }
        )
    }
}
