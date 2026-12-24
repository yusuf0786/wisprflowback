package com.wisprflowback.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.util.PermissionHelper
import com.wisprflowback.app.core.util.ScriptLanguageDetector
import com.wisprflowback.app.service.stt.AndroidSpeechRecognizerEngine
import com.wisprflowback.app.service.stt.SttEvent
import com.wisprflowback.app.ui.components.WaveformBars
import com.wisprflowback.app.ui.theme.CrimsonError
import com.wisprflowback.app.ui.theme.EmeraldSuccess
import com.wisprflowback.app.ui.theme.IndigoPrimary
import kotlinx.coroutines.launch

/**
 * First-run calibration test so users confirm mic + STT + cleanup works
 * before relying on the floating overlay inside other apps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as WisprFlowApplication
    val scope = rememberCoroutineScope()

    val sttEngine = remember { AndroidSpeechRecognizerEngine(context) }
    var listening by remember { mutableStateOf(false) }
    var rms by remember { mutableFloatStateOf(0.2f) }
    var partial by remember { mutableStateOf("") }
    var finalCleaned by remember { mutableStateOf<String?>(null) }
    var detectedScript by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { sttEngine.release() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mic Calibration") },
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "Try saying something now",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Example: \"Hey um let's meet tomorrow shaam ko 6 baje\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(if (listening) CrimsonError else IndigoPrimary)
                    .clickable {
                        if (listening) {
                            sttEngine.stopListening()
                            listening = false
                        } else {
                            if (!PermissionHelper.hasMicrophonePermission(context)) {
                                errorMessage = "Microphone permission is required for calibration."
                                return@clickable
                            }
                            errorMessage = null
                            partial = ""
                            finalCleaned = null
                            detectedScript = null
                            listening = true
                            sttEngine.startListening(
                                languageTag = "en-IN",
                                preferOffline = !app.networkMonitor.refresh(),
                                allowCodeSwitching = true
                            ) { event ->
                                when (event) {
                                    is SttEvent.RmsChanged -> rms = event.normalizedLevel
                                    is SttEvent.PartialResult -> partial = event.text
                                    is SttEvent.FinalResult -> {
                                        listening = false
                                        val cleaned = app.textCleanupEngine.localCleanup(event.text)
                                        finalCleaned = cleaned
                                        detectedScript = ScriptLanguageDetector.detectScript(cleaned).name
                                        scope.launch { app.settingsRepository.setCalibrationCompleted(true) }
                                    }
                                    is SttEvent.Error -> {
                                        listening = false
                                        errorMessage = event.message
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (listening) "Stop" else "Start test",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            WaveformBars(
                active = listening,
                amplitude = rms,
                color = MaterialTheme.colorScheme.primary,
                barCount = 9,
                maxHeight = 36.dp,
                spacing = 5.dp
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        finalCleaned != null -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess
                            )
                            Text("Cleaned output", style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                            Text(finalCleaned.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                            detectedScript?.let {
                                Text(
                                    "Detected: $it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        partial.isNotBlank() -> {
                            Text("Listening…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(partial, style = MaterialTheme.typography.bodyLarge)
                        }
                        errorMessage != null -> {
                            Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = CrimsonError)
                        }
                        else -> {
                            Text(
                                "Tap the microphone button and speak a short sentence in English, Hindi, or Hinglish.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    scope.launch { app.settingsRepository.setCalibrationCompleted(true) }
                    onDone()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (finalCleaned != null) "Looks great — Continue" else "Finish later")
            }
        }
    }
}
