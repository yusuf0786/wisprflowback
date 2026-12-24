package com.wisprflowback.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Compact Wispr Flow-inspired animated waveform indicator used inside both
 * the floating overlay bubble and the first-run mic calibration screen.
 */
@Composable
fun WaveformBars(
    active: Boolean,
    amplitude: Float,
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 5,
    barWidth: Dp = 3.5.dp,
    maxHeight: Dp = 24.dp,
    spacing: Dp = 3.dp
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val safeAmp = amplitude.coerceIn(0.15f, 1f)
        for (i in 0 until barCount) {
            val weight = if (active) {
                val wave = (sin(phase + i * 0.9f) + 1f) * 0.5f
                val centerBias = 1f - kotlin.math.abs(i - (barCount - 1) / 2f) / barCount.toFloat()
                (0.22f + wave * 0.78f * safeAmp * (0.65f + centerBias * 0.55f)).coerceIn(0.18f, 1f)
            } else {
                when (i % 3) {
                    1 -> 0.55f
                    else -> 0.30f
                }
            }
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * weight)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}
