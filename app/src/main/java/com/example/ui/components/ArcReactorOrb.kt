package com.example.ui.components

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AssistantState
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.PrecisionAmber
import com.example.ui.theme.TelemetryBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Precision Tactical HUD Arc Reactor Orb reacting smoothly to real-time microphone RMS
 * amplitude and assistant lifecycle state (Standby / Listening / Thinking / Speaking).
 */
@Composable
fun ArcReactorOrb(
    assistantState: AssistantState,
    audioAmplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reactorCd = stringResource(R.string.hud_reactor_cd)

    val targetColor = when (assistantState) {
        AssistantState.THINKING -> PrecisionAmber
        AssistantState.LISTENING -> ArcCyan
        AssistantState.SPEAKING -> TelemetryBlue
        AssistantState.WAKE_STANDBY -> ArcCyan
        AssistantState.IDLE -> ArcCyan.copy(alpha = 0.85f)
    }
    val accentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 320),
        label = "arc_accent_color"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = audioAmplitude.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "arc_rms_amp"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor_motion")
    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (assistantState) {
                    AssistantState.THINKING -> 4200
                    AssistantState.LISTENING -> 8500
                    AssistantState.SPEAKING -> 10000
                    else -> 22000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_rot"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (assistantState) {
                    AssistantState.THINKING -> 3000
                    AssistantState.LISTENING -> 6000
                    else -> 16000
                },
                easing = LinearEasing
            )
        ),
        label = "inner_rot"
    )

    val breathPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (assistantState == AssistantState.LISTENING || assistantState == AssistantState.SPEAKING) 900 else 2400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_pulse"
    )

    val statusLabel = when (assistantState) {
        AssistantState.IDLE -> stringResource(R.string.status_idle)
        AssistantState.WAKE_STANDBY -> stringResource(R.string.status_wake_standby)
        AssistantState.LISTENING -> stringResource(R.string.status_listening)
        AssistantState.THINKING -> stringResource(R.string.status_thinking)
        AssistantState.SPEAKING -> stringResource(R.string.status_speaking)
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(216.dp)
            .clip(CircleShape)
            .testTag("arc_reactor_button")
            .semantics { contentDescription = "$reactorCd — $statusLabel" }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = accentColor),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            val baseRadius = size.minDimension * 0.44f
            val reactiveBoost = smoothAmp * (size.minDimension * 0.055f)
            val breatheBoost = breathPulse * (size.minDimension * 0.015f)

            // 1. Atmospheric radial energy glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f + smoothAmp * 0.24f),
                        accentColor.copy(alpha = 0.08f + smoothAmp * 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (baseRadius + reactiveBoost + breatheBoost) * 1.24f
                ),
                radius = (baseRadius + reactiveBoost + breatheBoost) * 1.24f,
                center = center
            )

            // 2. Live acoustic pulse halo when listening or speaking
            if (assistantState == AssistantState.LISTENING || assistantState == AssistantState.SPEAKING) {
                val haloRadius = baseRadius + reactiveBoost * 1.25f + breatheBoost * 1.6f
                drawCircle(
                    color = accentColor.copy(alpha = (0.28f + smoothAmp * 0.35f).coerceAtMost(0.75f)),
                    radius = haloRadius,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // 3. Outer precision calibration track (hairline)
            val outerR = baseRadius
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = outerR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // 4. Precision radial degree ticks (24 ticks around outer perimeter)
            for (i in 0 until 24) {
                val angleRad = (i * 15.0) * PI / 180.0
                val isMajor = i % 6 == 0
                val innerTick = outerR - if (isMajor) 9.dp.toPx() else 4.5.dp.toPx()
                val start = Offset(
                    cx + (cos(angleRad) * innerTick).toFloat(),
                    cy + (sin(angleRad) * innerTick).toFloat()
                )
                val end = Offset(
                    cx + (cos(angleRad) * outerR).toFloat(),
                    cy + (sin(angleRad) * outerR).toFloat()
                )
                drawLine(
                    color = accentColor.copy(alpha = if (isMajor) 0.72f else 0.28f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 5. Rotating outer segmented tactical ring (6 arc segments)
            val segRadius = baseRadius * 0.84f + reactiveBoost * 0.45f
            rotate(degrees = outerRotation, pivot = center) {
                for (i in 0 until 6) {
                    drawArc(
                        color = accentColor.copy(alpha = 0.85f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 42f,
                        useCenter = false,
                        topLeft = Offset(cx - segRadius, cy - segRadius),
                        size = Size(segRadius * 2f, segRadius * 2f),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }
            }

            // 6. Counter-rotating inner precision coil ring
            val midRadius = baseRadius * 0.67f + reactiveBoost * 0.30f
            rotate(degrees = innerRotation, pivot = center) {
                for (i in 0 until 10) {
                    drawArc(
                        color = accentColor.copy(alpha = if (i % 2 == 0) 0.7f else 0.32f),
                        startAngle = i * 36f + 5f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = Offset(cx - midRadius, cy - midRadius),
                        size = Size(midRadius * 2f, midRadius * 2f),
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // 7. Inner dark core disc & glowing crystalline reactor triangle
            val coreR = baseRadius * 0.50f
            drawCircle(
                color = ObsidianDeep.copy(alpha = 0.92f),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.65f + breatheBoost * 0.02f),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )

            // Crystalline inner triangle emblem (subtle behind label)
            val triR = coreR * 0.66f
            val triPath = Path().apply {
                for (k in 0 until 3) {
                    val deg = 90.0 + k * 120.0
                    val rad = deg * PI / 180.0
                    val px = cx + (cos(rad) * triR).toFloat()
                    val py = cy + (sin(rad) * triR).toFloat()
                    if (k == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(
                path = triPath,
                color = accentColor.copy(alpha = 0.14f + smoothAmp * 0.16f)
            )
            drawPath(
                path = triPath,
                color = accentColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "J.A.R.V.I.S",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = accentColor
            )
        }
    }
}
