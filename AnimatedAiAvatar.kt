package com.ultron.assistant.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.ultron.assistant.voice.AssistantState
import kotlin.math.sin

@Composable
fun AnimatedAiAvatar(
    state: AssistantState,
    soundLevelDb: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "avatar_transition")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.IDLE -> 2200
                    AssistantState.LISTENING -> 650
                    AssistantState.THINKING -> 900
                    AssistantState.SPEAKING -> 420
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == AssistantState.THINKING) 1400 else 6000,
                easing = LinearEasing
            )
        ),
        label = "rotation"
    )

    val primaryColor = when (state) {
        AssistantState.IDLE -> Color(0xFF38BDF8)
        AssistantState.LISTENING -> Color(0xFF10B981)
        AssistantState.THINKING -> Color(0xFFA855F7)
        AssistantState.SPEAKING -> Color(0xFF6366F1)
    }

    val secondaryColor = when (state) {
        AssistantState.IDLE -> Color(0xFF1D4ED8)
        AssistantState.LISTENING -> Color(0xFF059669)
        AssistantState.THINKING -> Color(0xFFEC4899)
        AssistantState.SPEAKING -> Color(0xFF22D3EE)
    }

    Box(modifier = modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(160.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.30f
            val dynamicBoost = if (state == AssistantState.LISTENING) {
                (soundLevelDb.coerceIn(0f, 12f) / 12f) * 18f
            } else 0f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = (baseRadius + 36f + dynamicBoost) * pulseScale
                ),
                radius = (baseRadius + 36f + dynamicBoost) * pulseScale,
                center = center
            )

            rotate(degrees = rotationAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, Color.Transparent)),
                    startAngle = 0f,
                    sweepAngle = if (state == AssistantState.THINKING) 280f else 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius - 14f, center.y - baseRadius - 14f),
                    size = Size((baseRadius + 14f) * 2, (baseRadius + 14f) * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            drawCircle(
                brush = Brush.linearGradient(listOf(primaryColor, secondaryColor)),
                radius = (baseRadius + dynamicBoost * 0.4f) * pulseScale,
                center = center
            )

            if (state == AssistantState.SPEAKING || state == AssistantState.LISTENING) {
                val barCount = 5
                val spacing = 10.dp.toPx()
                val startX = center.x - ((barCount - 1) * spacing) / 2f
                for (i in 0 until barCount) {
                    val phase = (rotationAngle / 57.3f) + i * 0.9f
                    val barHeight = (12.dp.toPx() + sin(phase) * 10.dp.toPx() + dynamicBoost * 0.6f)
                        .coerceAtLeast(6.dp.toPx())
                    val x = startX + i * spacing
                    drawLine(
                        color = Color.White,
                        start = Offset(x, center.y - barHeight / 2f),
                        end = Offset(x, center.y + barHeight / 2f),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
