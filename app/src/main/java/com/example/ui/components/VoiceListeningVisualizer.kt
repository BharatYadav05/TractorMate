package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.LocalAppStrings
import kotlin.math.sin

/**
 * Audio-reactive multi-bar equalizer animation for active voice listening.
 * Combines real SpeechRecognizer RMS dB amplitude with smooth organic idle motion.
 */
@Composable
fun VoiceListeningBars(
    rmsLevel: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave_transition")

    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val smoothedRms by animateFloatAsState(
        targetValue = if (isActive) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "smoothed_rms"
    )

    // Symmetric weighting gives a classic audio-wave silhouette (taller in center, tapering at edges)
    val barWeights = listOf(0.45f, 0.72f, 0.95f, 1.0f, 0.95f, 0.72f, 0.45f)

    Box(
        modifier = modifier
            .height(96.dp)
            .drawBehind {
                val radius = (size.minDimension * 0.75f) * (pulseScale + smoothedRms * 0.2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.20f + smoothedRms * 0.14f),
                            primaryColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        radius = radius
                    ),
                    radius = radius
                )
            }
            .testTag("voice_listening_bars"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            barWeights.forEachIndexed { index, weight ->
                val waveOffset = ((sin(phase + index * 0.85) + 1.0) * 0.5).toFloat()
                val dynamicFraction = if (isActive) {
                    val base = 0.22f + waveOffset * 0.32f
                    val boost = smoothedRms * (0.48f + waveOffset * 0.25f)
                    ((base + boost) * weight).coerceIn(0.18f, 1.0f)
                } else {
                    0.20f * weight
                }

                val barHeight = (18f + dynamicFraction * 54f).dp
                val barColor = if (index % 2 == 0) primaryColor else secondaryColor

                Box(
                    modifier = Modifier
                        .width(7.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(50))
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    barColor,
                                    barColor.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun VoiceMicHeroBadge(
    isListening: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = if (isListening) primaryColor else MaterialTheme.colorScheme.primaryContainer
    val iconTint = if (isListening) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary

    Surface(
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 4.dp,
        shadowElevation = if (isListening) 8.dp else 2.dp,
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun VoiceSpeechLanguageSelector(
    selectedMode: String, // "AUTO", "en-IN", "hi-IN"
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val S = LocalAppStrings.current
    val options = listOf(
        "AUTO" to S.voiceSpeechLangAuto,
        "en-IN" to "Eng / Hinglish",
        "hi-IN" to "हिन्दी"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (code, label) ->
                val isSelected = selectedMode == code
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelect(code) }
                        .testTag("voice_lang_${code.lowercase()}")
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
