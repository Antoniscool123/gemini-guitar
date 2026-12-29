package com.aiguitarcoach.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.data.BpmHistoryPoint
import com.aiguitarcoach.ui.theme.GuitarTheme

@Composable
fun ProgressChartCanvas(
    points: List<BpmHistoryPoint>,
    modifier: Modifier = Modifier
) {
    val gColors = GuitarTheme.colors
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val accentBlue = gColors.accentBlue
    val gradientColors = gColors.aiGradient
    val pointSurface = MaterialTheme.colorScheme.surfaceContainer

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
    ) {
        if (points.size < 2) return@Canvas
        val padX = 16.dp.toPx()
        val padTop = 18.dp.toPx()
        val padBottom = 18.dp.toPx()
        val w = size.width - padX * 2f
        val h = size.height - padTop - padBottom

        // Minimal 3 horizontal gridlines
        for (i in 0..2) {
            val y = padTop + (h * i / 2f)
            drawLine(
                color = gridColor,
                start = Offset(padX, y),
                end = Offset(size.width - padX, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val minBpm = (points.minOf { it.bpm } - 5).coerceAtLeast(30)
        val maxBpm = (points.maxOf { it.bpm } + 5).coerceAtLeast(minBpm + 10)
        val range = (maxBpm - minBpm).toFloat()

        val coords = points.mapIndexed { idx, p ->
            val x = padX + (idx.toFloat() / (points.size - 1).toFloat()) * w
            val norm = (p.bpm - minBpm).toFloat() / range
            val y = padTop + h - (norm * h)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, padTop + h)
            lineTo(coords.first().x, padTop + h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentBlue.copy(alpha = 0.24f), Color.Transparent),
                startY = padTop,
                endY = padTop + h
            )
        )

        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(gradientColors),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        coords.forEach { pt ->
            drawCircle(color = pointSurface, radius = 5.5.dp.toPx(), center = pt)
            drawCircle(color = accentBlue, radius = 3.5.dp.toPx(), center = pt)
        }
    }
}
