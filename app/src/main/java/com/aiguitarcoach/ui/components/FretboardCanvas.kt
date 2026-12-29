package com.aiguitarcoach.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.data.NoteEvent
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme

@Composable
fun FretboardCanvas(
    activeNote: NoteEvent?,
    nextNote: NoteEvent?,
    startFret: Int = 0,
    visibleFrets: Int = 8,
    modifier: Modifier = Modifier
) {
    val gColors = GuitarTheme.colors
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = gColors.accentBlue
    val stringLabels = remember { arrayOf("e", "B", "G", "D", "A", "E") }

    val fretPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 26f
        }
    }
    val fingerPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
        }
    }

    val safeStart = remember(activeNote, startFret) {
        val target = activeNote?.fret ?: startFret
        if (target <= visibleFrets - 1) 0 else (target - 2).coerceAtLeast(0)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(GuitarShapes.Card)
            .background(gColors.fretboardWood)
            .border(1.dp, outlineColor, GuitarShapes.Card)
    ) {
        val leftPad = 36.dp.toPx()
        val rightPad = 14.dp.toPx()
        val topPad = 20.dp.toPx()
        val bottomPad = 26.dp.toPx()
        val width = size.width - leftPad - rightPad
        val height = size.height - topPad - bottomPad
        val fretWidth = width / visibleFrets
        val stringStep = height / 5f

        // Fret wires & inlays
        for (i in 0..visibleFrets) {
            val x = leftPad + i * fretWidth
            val actualFret = safeStart + i
            val isNut = actualFret == 0
            drawLine(
                color = if (isNut) onSurface.copy(alpha = 0.7f) else gColors.fretWire,
                start = Offset(x, topPad),
                end = Offset(x, topPad + height),
                strokeWidth = if (isNut) 4.dp.toPx() else 1.2.dp.toPx()
            )
            if (i < visibleFrets) {
                val fretNum = safeStart + i + 1
                val centerX = x + fretWidth / 2f
                if (fretNum in listOf(3, 5, 7, 9, 12, 15, 17, 19)) {
                    drawCircle(
                        color = mutedColor.copy(alpha = 0.18f),
                        radius = 4.5.dp.toPx(),
                        center = Offset(centerX, topPad + height / 2f)
                    )
                }
                fretPaint.color = mutedColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    fretNum.toString(),
                    centerX,
                    size.height - 6.dp.toPx(),
                    fretPaint
                )
            }
        }

        // Strings
        for (row in 0 until 6) {
            val y = topPad + row * stringStep
            drawLine(
                color = gColors.stringLine,
                start = Offset(leftPad, y),
                end = Offset(leftPad + width, y),
                strokeWidth = (1.0f + row * 0.24f).dp.toPx()
            )
            fretPaint.color = mutedColor.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                stringLabels[row],
                leftPad * 0.45f,
                y + 9f,
                fretPaint
            )
        }

        // Next note ghost marker
        nextNote?.let { n ->
            val rel = n.fret - safeStart
            if (rel in 0..visibleFrets) {
                val row = (n.stringNumber - 1).coerceIn(0, 5)
                val cx = if (n.fret == 0) leftPad else leftPad + (rel - 0.5f) * fretWidth
                val cy = topPad + row * stringStep
                drawCircle(
                    color = accent.copy(alpha = 0.24f),
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        // Active note marker with finger number
        activeNote?.let { n ->
            val rel = n.fret - safeStart
            if (rel in 0..visibleFrets) {
                val row = (n.stringNumber - 1).coerceIn(0, 5)
                val cx = if (n.fret == 0) leftPad else leftPad + (rel - 0.5f) * fretWidth
                val cy = topPad + row * stringStep
                drawCircle(
                    color = accent.copy(alpha = 0.25f),
                    radius = 16.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = accent,
                    radius = 11.dp.toPx(),
                    center = Offset(cx, cy)
                )
                if (n.finger > 0) {
                    fingerPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(
                        n.finger.toString(),
                        cx,
                        cy + 10f,
                        fingerPaint
                    )
                }
            }
        }
    }
}
