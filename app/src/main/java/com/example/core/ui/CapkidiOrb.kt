package com.example.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.model.OrbState
import com.example.ui.theme.CapkidiCoralError
import com.example.ui.theme.CapkidiCyan
import com.example.ui.theme.CapkidiIndigo
import com.example.ui.theme.CapkidiViolet
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable CAPKIDI AI Assistant Orb component.
 *
 * Supports:
 * - Customizable [size]
 * - Reactive [state] (IDLE, LISTENING, THINKING, SPEAKING, ERROR)
 * - State-driven multi-layer Canvas animations
 * - [onClick] and [onLongPress] callbacks
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CapkidiOrb(
    state: OrbState,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    onClick: () -> Unit = {},
    onLongPress: () -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "capkidi_orb_infinite")

    // Continuous rotation for orbital arcs (faster in THINKING/PROCESSING_STT/EXECUTING)
    val primaryRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.PROCESSING_STT -> 1800
                    OrbState.THINKING -> 2200
                    OrbState.EXECUTING -> 1600
                    OrbState.LISTENING -> 3400
                    OrbState.SPEAKING -> 4000
                    OrbState.ERROR -> 6000
                    OrbState.IDLE -> 9000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )

    // Breathing / active pulse wave (0f..1f)
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE -> 3200
                    OrbState.LISTENING -> 950
                    OrbState.PROCESSING_STT -> 1100
                    OrbState.THINKING -> 1400
                    OrbState.EXECUTING -> 800
                    OrbState.SPEAKING -> 650
                    OrbState.ERROR -> 450
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    // Outer ripple expansion (0f..1f restart) for SPEAKING, LISTENING, & EXECUTING
    val waveExpansion by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.SPEAKING -> 1100
                    OrbState.EXECUTING -> 1250
                    OrbState.LISTENING -> 1500
                    else -> 2800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_wave_expansion"
    )

    // Primary and secondary colors animated smoothly per state
    val corePrimaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> CapkidiCyan
            OrbState.LISTENING -> Color(0xFF00F5D4)
            OrbState.PROCESSING_STT -> Color(0xFF38BDF8)
            OrbState.THINKING -> CapkidiViolet
            OrbState.EXECUTING -> Color(0xFF34D399)
            OrbState.SPEAKING -> CapkidiCyan
            OrbState.ERROR -> CapkidiCoralError
        },
        animationSpec = tween(450),
        label = "core_primary_color"
    )

    val coreSecondaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> CapkidiIndigo
            OrbState.LISTENING -> CapkidiCyan
            OrbState.PROCESSING_STT -> CapkidiViolet
            OrbState.THINKING -> CapkidiIndigo
            OrbState.EXECUTING -> CapkidiCyan
            OrbState.SPEAKING -> CapkidiViolet
            OrbState.ERROR -> Color(0xFF9F1239)
        },
        animationSpec = tween(450),
        label = "core_secondary_color"
    )

    val activeScaleTarget = when (state) {
        OrbState.IDLE -> 0.92f + (pulseProgress * 0.06f)
        OrbState.LISTENING -> 0.96f + (pulseProgress * 0.14f)
        OrbState.PROCESSING_STT -> 0.94f + (pulseProgress * 0.10f)
        OrbState.THINKING -> 0.94f + (pulseProgress * 0.08f)
        OrbState.EXECUTING -> 0.96f + (pulseProgress * 0.12f)
        OrbState.SPEAKING -> 0.95f + (pulseProgress * 0.18f)
        OrbState.ERROR -> 0.93f + (pulseProgress * 0.05f)
    }

    val animatedScale by animateFloatAsState(
        targetValue = activeScaleTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "orb_scale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics {
                contentDescription = "CAPKIDI AI Orb, current state ${state.displayName}"
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = corePrimaryColor),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongPress
            )
            .testTag("capkidi_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val canvasCenter = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = (this.size.minDimension / 2f)

            // 1. Ambient outer aura glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        corePrimaryColor.copy(alpha = 0.28f * animatedScale),
                        coreSecondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = canvasCenter,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = canvasCenter
            )

            // 2. State-specific expanding sonar / pulse rings
            if (state == OrbState.SPEAKING || state == OrbState.LISTENING) {
                val ringRadius = maxRadius * (0.48f + 0.46f * waveExpansion)
                val ringAlpha = (1f - waveExpansion).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = corePrimaryColor.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = canvasCenter,
                    style = Stroke(width = 2.5.dp.toPx())
                )

                val secondWave = (waveExpansion + 0.5f) % 1f
                val secondRadius = maxRadius * (0.48f + 0.46f * secondWave)
                val secondAlpha = (1f - secondWave).coerceIn(0f, 1f) * 0.35f
                drawCircle(
                    color = coreSecondaryColor.copy(alpha = secondAlpha),
                    radius = secondRadius,
                    center = canvasCenter,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // 3. Thinking processing orbital arcs
            val orbitRadius = maxRadius * 0.66f
            val arcSize = Size(orbitRadius * 2, orbitRadius * 2)
            val arcTopLeft = Offset(canvasCenter.x - orbitRadius, canvasCenter.y - orbitRadius)

            rotate(degrees = primaryRotation, pivot = canvasCenter) {
                val sweep = if (state == OrbState.THINKING) 115f else 75f
                val strokeWidth = if (state == OrbState.THINKING) 4.dp.toPx() else 2.dp.toPx()
                val arcAlpha = if (state == OrbState.THINKING) 0.9f else 0.45f

                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            corePrimaryColor.copy(alpha = arcAlpha),
                            coreSecondaryColor.copy(alpha = arcAlpha),
                            Color.Transparent
                        ),
                        center = canvasCenter
                    ),
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            coreSecondaryColor.copy(alpha = arcAlpha),
                            corePrimaryColor.copy(alpha = arcAlpha),
                            Color.Transparent
                        ),
                        center = canvasCenter
                    ),
                    startAngle = 180f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Counter-rotating inner ring for THINKING / LISTENING depth
            rotate(degrees = -primaryRotation * 1.3f, pivot = canvasCenter) {
                val innerOrbitRadius = maxRadius * 0.56f
                val innerSize = Size(innerOrbitRadius * 2, innerOrbitRadius * 2)
                val innerTopLeft = Offset(
                    canvasCenter.x - innerOrbitRadius,
                    canvasCenter.y - innerOrbitRadius
                )
                drawArc(
                    color = corePrimaryColor.copy(
                        alpha = when (state) {
                            OrbState.THINKING -> 0.75f
                            OrbState.LISTENING -> 0.65f
                            OrbState.ERROR -> 0.7f
                            else -> 0.25f
                        }
                    ),
                    startAngle = 45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = coreSecondaryColor.copy(
                        alpha = when (state) {
                            OrbState.THINKING -> 0.75f
                            OrbState.LISTENING -> 0.65f
                            OrbState.ERROR -> 0.7f
                            else -> 0.25f
                        }
                    ),
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 4. Main dark glassmorphic sphere body
            val sphereRadius = maxRadius * 0.46f * animatedScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF141B2D),
                        Color(0xFF090D16),
                        Color(0xFF05070B)
                    ),
                    center = canvasCenter,
                    radius = sphereRadius
                ),
                radius = sphereRadius,
                center = canvasCenter
            )

            // 5. Luminous energy core inside sphere
            val innerCoreRadius = sphereRadius * (0.72f + 0.14f * pulseProgress)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        corePrimaryColor.copy(alpha = 0.85f),
                        coreSecondaryColor.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(
                        x = canvasCenter.x + cos(Math.toRadians(primaryRotation.toDouble())).toFloat() * 4.dp.toPx(),
                        y = canvasCenter.y + sin(Math.toRadians(primaryRotation.toDouble())).toFloat() * 4.dp.toPx()
                    ),
                    radius = innerCoreRadius
                ),
                radius = innerCoreRadius,
                center = canvasCenter
            )

            // 6. Crisp rim highlight around the orb sphere
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        corePrimaryColor.copy(alpha = 0.9f),
                        coreSecondaryColor.copy(alpha = 0.4f),
                        corePrimaryColor.copy(alpha = 0.8f)
                    )
                ),
                radius = sphereRadius,
                center = canvasCenter,
                style = Stroke(width = 2.2.dp.toPx())
            )

            // 7. Error state visual alert indicator (segmented warning ring)
            if (state == OrbState.ERROR) {
                val errRadius = sphereRadius * 0.45f
                drawCircle(
                    color = CapkidiCoralError.copy(alpha = 0.9f),
                    radius = errRadius,
                    center = canvasCenter,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }
    }
}
