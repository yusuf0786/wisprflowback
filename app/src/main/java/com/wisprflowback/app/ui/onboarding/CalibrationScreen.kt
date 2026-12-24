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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wisprflowback.app.ui.components.WaveformBars
import com.wisprflowback.app.ui.theme.CrimsonError
import com.wisprflowback.app.ui.theme.EmeraldSuccess
import com.wisprflowback.app.ui.theme.IndigoPrimary

/**
 * First-run calibration test so users confirm mic + STT + cleanup works
 * before relying on the floating overlay inside other apps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                    .background(if (state.isListening) CrimsonError else IndigoPrimary)
                    .clickable(onClick = viewModel::toggleListening),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (state.isListening) "Stop" else "Start test",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            WaveformBars(
                active = state.isListening,
                amplitude = state.rmsLevel,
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
                        state.finalCleaned != null -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess
                            )
                            Text("Cleaned output", style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                            Text(state.finalCleaned.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                            state.detectedScript?.let {
                                Text(
                                    "Detected: $it",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        state.partialTranscript.isNotBlank() -> {
                            Text("Listening…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(state.partialTranscript, style = MaterialTheme.typography.bodyLarge)
                        }
                        state.errorMessage != null -> {
                            Text(state.errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = CrimsonError)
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
                onClick = { viewModel.markCompleted(onDone) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (state.finalCleaned != null) "Looks great — Continue" else "Finish later")
            }
        }
    }
}
