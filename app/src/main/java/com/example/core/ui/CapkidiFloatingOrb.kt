package com.example.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.model.OrbState
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiIndigo
import com.example.ui.theme.CapkidiViolet
import kotlinx.coroutines.delay

/**
 * Reusable compact Floating AI Companion Orb (`56dp–68dp`, default `62.dp`) rendered
 * inside `CapkidiFloatingService`'s system overlay window (`TYPE_APPLICATION_OVERLAY`).
 *
 * Uses the unified [OrbState] (`IDLE`, `LISTENING`, `PROCESSING_STT`, `THINKING`,
 * `EXECUTING`, `SPEAKING`, `ERROR`) with battery-efficient, lightweight animations:
 * - `IDLE`: slow breathing scale (`0.96f -> 1.04f -> 0.96f` over `2400ms`)
 * - `LISTENING`: stronger cyan glow and active pulse
 * - `THINKING` / `PROCESSING_STT`: smooth rotating ring
 * - `EXECUTING`: active emerald-cyan pulse
 * - `SPEAKING`: smooth audio-like pulse wave
 * - `ERROR`: brief red/coral indication that auto-resets back to `IDLE`
 */
@Composable
fun CapkidiFloatingOrb(
    state: OrbState,
    modifier: Modifier = Modifier,
    size: Dp = 62.dp,
    onErrorAutoReset: () -> Unit = {}
) {
    // Automatically reset ERROR state back to IDLE after a brief visual indication
    LaunchedEffect(state) {
        if (state == OrbState.ERROR) {
            delay(1_800L)
            onErrorAutoReset()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "floating_orb_transition")

    // Lightweight scale / pulse animation (0.96 -> 1.04 -> 0.96 in IDLE over 2400ms)
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE -> 2400
                    OrbState.LISTENING -> 850
                    OrbState.PROCESSING_STT -> 1000
                    OrbState.THINKING -> 1200
                    OrbState.EXECUTING -> 750
                    OrbState.SPEAKING -> 600
                    OrbState.ERROR -> 450
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floating_orb_pulse"
    )

    // Lightweight ring rotation (active in THINKING/PROCESSING_STT/EXECUTING, gentle in IDLE)
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.THINKING,
                    OrbState.PROCESSING_STT -> 1600
                    OrbState.EXECUTING -> 1400
                    OrbState.LISTENING -> 2800
                    OrbState.SPEAKING -> 3000
                    OrbState.ERROR -> 4000
                    OrbState.IDLE -> 8000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "floating_orb_rotation"
    )

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> CapkidiCyan
            OrbState.LISTENING -> Color(0xFF00F5D4)
            OrbState.PROCESSING_STT -> Color(0xFF38BDF8)
            OrbState.THINKING -> CapkidiViolet
            OrbState.EXECUTING -> Color(0xFF34D399)
            OrbState.SPEAKING -> CapkidiCyan
            OrbState.ERROR -> CapkidiCoralError
        },
        animationSpec = tween(350),
        label = "floating_orb_primary_color"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> CapkidiIndigo
            OrbState.LISTENING -> CapkidiCyan
            OrbState.PROCESSING_STT -> CapkidiViolet
            OrbState.THINKING -> CapkidiCyan
            OrbState.EXECUTING -> CapkidiCyan
            OrbState.SPEAKING -> CapkidiViolet
            OrbState.ERROR -> Color(0xFF9F1239)
        },
        animationSpec = tween(350),
        label = "floating_orb_secondary_color"
    )

    val orbScale = when (state) {
        OrbState.IDLE -> 0.96f + (pulseProgress * 0.08f) // 0.96 -> 1.04
        OrbState.LISTENING -> 0.95f + (pulseProgress * 0.12f)
        OrbState.THINKING,
        OrbState.PROCESSING_STT -> 0.97f + (pulseProgress * 0.06f)
        OrbState.EXECUTING -> 0.96f + (pulseProgress * 0.11f)
        OrbState.SPEAKING -> 0.94f + (pulseProgress * 0.14f)
        OrbState.ERROR -> 0.95f + (pulseProgress * 0.07f)
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = orbScale
                scaleY = orbScale
            }
            .clip(CircleShape)
            .semantics {
                contentDescription = "Capkidi Floating Assistant Orb (${state.displayName})"
            }
            .testTag("capkidi_floating_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = this.size.minDimension / 2f

            // 1. Subtle outer cyan/blue ambient glow
            val glowAlpha = when (state) {
                OrbState.LISTENING -> 0.48f
                OrbState.SPEAKING,
                OrbState.EXECUTING -> 0.42f
                OrbState.THINKING,
                OrbState.PROCESSING_STT -> 0.36f
                OrbState.ERROR -> 0.44f
                OrbState.IDLE -> 0.24f + (pulseProgress * 0.10f)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = glowAlpha),
                        secondaryColor.copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // 2. Dark glassmorphic circular body
            val glassRadius = maxRadius * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF151E34).copy(alpha = 0.95f),
                        Color(0xFF0A0F1D).copy(alpha = 0.96f),
                        Color(0xFF050811).copy(alpha = 0.98f)
                    ),
                    center = center,
                    radius = glassRadius
                ),
                radius = glassRadius,
                center = center
            )

            // 3. Audio/listening pulse ring inside glass when LISTENING, SPEAKING, or EXECUTING
            if (state == OrbState.LISTENING ||
                state == OrbState.SPEAKING ||
                state == OrbState.EXECUTING
            ) {
                val pulseRingRadius = glassRadius * (0.58f + (pulseProgress * 0.34f))
                drawCircle(
                    color = primaryColor.copy(alpha = 0.65f * (1f - pulseProgress * 0.4f)),
                    radius = pulseRingRadius,
                    center = center,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }

            // 4. Subtle animated orbital ring
            val ringRadius = glassRadius * 0.88f
            val ringSize = Size(ringRadius * 2f, ringRadius * 2f)
            val ringTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)

            rotate(degrees = ringRotation, pivot = center) {
                val sweep = when (state) {
                    OrbState.THINKING,
                    OrbState.PROCESSING_STT -> 125f
                    OrbState.LISTENING -> 105f
                    else -> 80f
                }
                val ringStroke = when (state) {
                    OrbState.THINKING,
                    OrbState.PROCESSING_STT -> 2.4.dp.toPx()
                    else -> 1.6.dp.toPx()
                }
                val arcAlpha = when (state) {
                    OrbState.IDLE -> 0.55f
                    else -> 0.92f
                }

                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = arcAlpha),
                            secondaryColor.copy(alpha = arcAlpha),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = ringSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                )

                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            secondaryColor.copy(alpha = arcAlpha),
                            primaryColor.copy(alpha = arcAlpha),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 180f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = ringSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                )
            }

            // 5. Inner luminous companion core
            val coreRadius = glassRadius * (0.44f + (pulseProgress * 0.14f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.90f),
                        primaryColor.copy(alpha = 0.88f),
                        secondaryColor.copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            // 6. Crisp dark-glass outer rim highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.35f),
                        primaryColor.copy(alpha = 0.75f)
                    )
                ),
                radius = glassRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}
