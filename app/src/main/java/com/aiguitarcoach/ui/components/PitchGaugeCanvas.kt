package com.aiguitarcoach.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.ui.theme.GuitarTheme
import kotlin.math.abs

@Composable
fun PitchGaugeCanvas(
    centsOffset: Float,
    hasSignal: Boolean,
    modifier: Modifier = Modifier
) {
    val gColors = GuitarTheme.colors
    val mutedTrack = MaterialTheme.colorScheme.outlineVariant
    val clampedTarget = if (hasSignal) centsOffset.coerceIn(-50f, 50f) else 0f

    val smoothedCents by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tuner_cents_anim"
    )

    val needleColor: Color = when {
        !hasSignal -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        abs(smoothedCents) <= 5f -> gColors.statusGood
        abs(smoothedCents) <= 15f -> gColors.statusWarn
        else -> gColors.statusMiss
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        val centerX = size.width / 2f
        val barY = size.height / 2f
        val halfSpan = size.width * 0.44f

        // Background track
        drawLine(
            color = mutedTrack,
            start = Offset(centerX - halfSpan, barY),
            end = Offset(centerX + halfSpan, barY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Sweet spot highlight band (-5 .. +5 cents)
        val bandHalf = halfSpan * 0.1f
        drawLine(
            color = gColors.statusGood.copy(alpha = if (hasSignal && abs(smoothedCents) <= 5f) 0.55f else 0.25f),
            start = Offset(centerX - bandHalf, barY),
            end = Offset(centerX + bandHalf, barY),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Ticks every 10 cents
        for (c in -50..50 step 10) {
            val x = centerX + (c / 50f) * halfSpan
            val tickH = when {
                c == 0 -> 18.dp.toPx()
                c % 20 == 0 -> 11.dp.toPx()
                else -> 6.dp.toPx()
            }
            drawLine(
                color = if (c == 0) gColors.statusGood else mutedTrack,
                start = Offset(x, barY - tickH),
                end = Offset(x, barY + tickH),
                strokeWidth = if (c == 0) 2.5.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Animated indicator needle / pill
        val needleX = centerX + (smoothedCents / 50f) * halfSpan
        drawLine(
            color = needleColor,
            start = Offset(needleX, barY - 24.dp.toPx()),
            end = Offset(needleX, barY + 24.dp.toPx()),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = needleColor,
            radius = 5.dp.toPx(),
            center = Offset(needleX, barY)
        )
    }
}
