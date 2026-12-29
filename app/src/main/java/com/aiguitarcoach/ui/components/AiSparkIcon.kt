package com.aiguitarcoach.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.ui.theme.GuitarTheme

object AiSparkDefaults {
    val InlineSize = 20.dp
    val ChatSize = 24.dp
    val HeroSize = 36.dp
}

@Composable
fun AiSparkIcon(
    modifier: Modifier = Modifier,
    size: Dp = AiSparkDefaults.ChatSize,
    isGlowing: Boolean = false,
    tint: Color? = null,
    contentDescription: String? = null
) {
    val gradientColors = GuitarTheme.colors.aiGradient

    val pulseProgress = if (isGlowing) {
        val transition = rememberInfiniteTransition(label = "ai_spark_glow")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "spark_phase"
        )
        value
    } else {
        0f
    }

    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Canvas(modifier = semanticsModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val scale = if (isGlowing) 0.90f + (0.10f * pulseProgress) else 1f
        val rx = (w / 2f) * scale
        val ry = (h / 2f) * scale
        val pinch = 0.24f

        val brush = if (tint != null) {
            SolidColor(tint)
        } else {
            val shift = if (isGlowing) (pulseProgress - 0.5f) * w * 0.6f else 0f
            Brush.linearGradient(
                colors = gradientColors,
                start = Offset(shift, 0f),
                end = Offset(w + shift, h)
            )
        }

        if (isGlowing && tint == null) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        gradientColors.first().copy(alpha = 0.22f * (0.6f + 0.4f * pulseProgress)),
                        gradientColors.last().copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = (w / 2f) * (1.15f + 0.25f * pulseProgress)
                ),
                radius = (w / 2f) * 1.4f,
                center = Offset(cx, cy)
            )
        }

        val path = Path().apply {
            moveTo(cx, cy - ry)
            cubicTo(cx + rx * pinch * 0.35f, cy - ry * pinch, cx + rx * pinch, cy - ry * pinch * 0.35f, cx + rx, cy)
            cubicTo(cx + rx * pinch, cy + ry * pinch * 0.35f, cx + rx * pinch * 0.35f, cy + ry * pinch, cx, cy + ry)
            cubicTo(cx - rx * pinch * 0.35f, cy + ry * pinch, cx - rx * pinch, cy + ry * pinch * 0.35f, cx - rx, cy)
            cubicTo(cx - rx * pinch, cy - ry * pinch * 0.35f, cx - rx * pinch * 0.35f, cy - ry * pinch, cx, cy - ry)
            close()
        }

        drawPath(path = path, brush = brush)
    }
}
