package com.wisprflowback.app.ui.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.service.OverlayMode
import com.wisprflowback.app.service.OverlayUiState
import com.wisprflowback.app.ui.components.WaveformBars
import com.wisprflowback.app.ui.theme.CoralAccent
import com.wisprflowback.app.ui.theme.CrimsonError
import com.wisprflowback.app.ui.theme.EmeraldSuccess
import com.wisprflowback.app.ui.theme.IndigoLight
import com.wisprflowback.app.ui.theme.IndigoPrimary

private val OverlayDarkSurface = Color(0xF0151826)
private val OverlayBorder = Color(0x557C7DFF)

@Composable
fun OverlayBubbleContent(
    state: OverlayUiState,
    bubbleSize: OverlaySize,
    onBubbleTap: () -> Unit,
    onStartDictation: () -> Unit,
    onStopDictation: () -> Unit,
    onCancelDictation: () -> Unit,
    onStartReadAloud: () -> Unit,
    onToggleTtsPause: () -> Unit,
    onSkipTtsNext: () -> Unit,
    onCycleTtsSpeed: () -> Unit,
    onStopTts: () -> Unit,
    onCollapse: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .animateContentSize()
            .padding(4.dp)
    ) {
        // Optional partial transcript or status chip above the bubble
        AnimatedVisibility(
            visible = state.mode == OverlayMode.LISTENING && state.partialTranscript.isNotBlank() ||
                !state.statusMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val message = when {
                state.mode == OverlayMode.LISTENING && state.partialTranscript.isNotBlank() ->
                    state.partialTranscript
                else -> state.statusMessage.orEmpty()
            }
            Surface(
                color = OverlayDarkSurface,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .widthIn(max = 260.dp)
                    .border(1.dp, OverlayBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (state.isOfflineMode) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = "Offline mode",
                            tint = Color(0xFFF5A623),
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = message,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Main floating control surface
        when (state.mode) {
            OverlayMode.IDLE -> {
                DraggableMainBubble(
                    size = bubbleSize,
                    isOffline = state.isOfflineMode,
                    onTap = onBubbleTap,
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd
                )
            }

            OverlayMode.EXPANDED -> {
                ExpandedActionPill(
                    isOffline = state.isOfflineMode,
                    onDictate = onStartDictation,
                    onReadAloud = onStartReadAloud,
                    onClose = onCollapse,
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd
                )
            }

            OverlayMode.LISTENING -> {
                ListeningPill(
                    rmsLevel = state.rmsLevel,
                    isOffline = state.isOfflineMode,
                    onStop = onStopDictation,
                    onCancel = onCancelDictation
                )
            }

            OverlayMode.PROCESSING -> {
                ProcessingPill()
            }

            OverlayMode.SPEAKING -> {
                TtsPlaybackBar(
                    isPaused = state.tts.isPaused,
                    speed = state.tts.speed,
                    currentIndex = state.tts.currentIndex,
                    totalSegments = state.tts.totalSegments,
                    scriptLabel = state.tts.activeScript.name,
                    onTogglePause = onToggleTtsPause,
                    onSkipNext = onSkipTtsNext,
                    onCycleSpeed = onCycleTtsSpeed,
                    onStop = onStopTts
                )
            }

            OverlayMode.ERROR -> {
                DraggableMainBubble(
                    size = bubbleSize,
                    isOffline = state.isOfflineMode,
                    isError = true,
                    onTap = onBubbleTap,
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd
                )
            }
        }
    }
}

@Composable
private fun DraggableMainBubble(
    size: OverlaySize,
    isOffline: Boolean,
    isError: Boolean = false,
    onTap: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val gradient = if (isError) {
        Brush.linearGradient(listOf(CrimsonError, CoralAccent))
    } else {
        Brush.linearGradient(listOf(IndigoPrimary, IndigoLight))
    }

    Box(
        modifier = Modifier
            .size(size.dp.dp)
            .shadow(10.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(gradient)
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                ) { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Wispr Flow Back Assistant",
            tint = Color.White,
            modifier = Modifier.size((size.dp * 0.48f).dp)
        )
        if (isOffline) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF5A623))
                    .border(1.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
private fun ExpandedActionPill(
    isOffline: Boolean,
    onDictate: () -> Unit,
    onReadAloud: () -> Unit,
    onClose: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    Surface(
        color = OverlayDarkSurface,
        shape = RoundedCornerShape(32.dp),
        shadowElevation = 12.dp,
        modifier = Modifier
            .border(1.dp, OverlayBorder, RoundedCornerShape(32.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                ) { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            // Mic button -> Speech-to-Text
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(IndigoPrimary, IndigoLight)))
                    .clickable(onClick = onDictate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Start dictation",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Speaker button -> Text-to-Speech
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(CoralAccent, Color(0xFFFF9A76))))
                    .clickable(onClick = onReadAloud),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Read screen aloud",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (isOffline) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = "Offline mode",
                    tint = Color(0xFFF5A623),
                    modifier = Modifier.size(16.dp)
                )
            }

            // Collapse button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Collapse",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ListeningPill(
    rmsLevel: Float,
    isOffline: Boolean,
    onStop: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        color = OverlayDarkSurface,
        shape = RoundedCornerShape(32.dp),
        shadowElevation = 14.dp,
        modifier = Modifier
            .border(1.5.dp, IndigoLight.copy(alpha = 0.8f), RoundedCornerShape(32.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            // Cancel (or swipe away) button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel dictation",
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }

            WaveformBars(
                active = true,
                amplitude = rmsLevel,
                color = IndigoLight,
                barCount = 6,
                maxHeight = 22.dp,
                spacing = 3.dp
            )

            if (isOffline) {
                Text(
                    text = "OFF",
                    color = Color(0xFFF5A623),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Stop & insert button
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CrimsonError)
                    .clickable(onClick = onStop),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop and insert text",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ProcessingPill() {
    Surface(
        color = OverlayDarkSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 10.dp,
        modifier = Modifier.border(1.dp, EmeraldSuccess.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            WaveformBars(
                active = true,
                amplitude = 0.55f,
                color = EmeraldSuccess,
                barCount = 4,
                maxHeight = 16.dp
            )
            Text(
                text = "Cleaning up…",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun TtsPlaybackBar(
    isPaused: Boolean,
    speed: Float,
    currentIndex: Int,
    totalSegments: Int,
    scriptLabel: String,
    onTogglePause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        color = OverlayDarkSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 12.dp,
        modifier = Modifier.border(1.dp, CoralAccent.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Pause/Resume
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CoralAccent)
                    .clickable(onClick = onTogglePause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) "Resume" else "Pause",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Skip next segment
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onSkipNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip next",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Speed toggle pill (0.75x - 2.0x)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onCycleSpeed)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${if (speed % 1f == 0f) speed.toInt() else speed}x",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "${(currentIndex + 1).coerceAtMost(totalSegments.coerceAtLeast(1))}/${totalSegments.coerceAtLeast(1)}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = scriptLabel.take(3),
                    color = Color(0xFFFFB29C),
                    fontSize = 9.sp
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            // Stop playback
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CrimsonError.copy(alpha = 0.9f))
                    .clickable(onClick = onStop),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop reading",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
