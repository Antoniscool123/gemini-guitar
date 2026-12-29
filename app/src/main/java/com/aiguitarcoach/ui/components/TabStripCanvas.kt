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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.data.NoteEvent
import com.aiguitarcoach.data.NoteJudgement
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme

@Composable
fun TabStripCanvas(
    notes: List<NoteEvent>,
    judgements: List<NoteJudgement>,
    currentBeat: Double,
    beatsPerMeasure: Int,
    loopStartBeat: Double? = null,
    loopEndBeat: Double? = null,
    modifier: Modifier = Modifier
) {
    val gColors = GuitarTheme.colors
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val accentBlue = gColors.accentBlue
    val good = gColors.statusGood
    val warn = gColors.statusWarn
    val miss = gColors.statusMiss
    val stringLabels = remember { arrayOf("e", "B", "G", "D", "A", "E") }

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 34f
        }
    }
    val chordPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
        }
    }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 28f
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(212.dp)
            .clip(GuitarShapes.Card)
            .background(surfaceColor)
            .border(1.dp, outlineColor, GuitarShapes.Card)
    ) {
        val leftGutter = 42.dp.toPx()
        val topPadding = 34.dp.toPx()
        val bottomPadding = 24.dp.toPx()
        val usableHeight = size.height - topPadding - bottomPadding
        val stringStep = usableHeight / 5f

        val playheadX = leftGutter + (size.width - leftGutter) * 0.24f
        val pxPerBeat = 84.dp.toPx()

        // Optional loop bar highlight
        if (loopStartBeat != null && loopEndBeat != null && loopEndBeat > loopStartBeat) {
            val lx1 = (playheadX + ((loopStartBeat - currentBeat) * pxPerBeat).toFloat()).coerceAtLeast(leftGutter)
            val lx2 = (playheadX + ((loopEndBeat - currentBeat) * pxPerBeat).toFloat()).coerceAtMost(size.width)
            if (lx2 > lx1) {
                drawRect(
                    color = accentBlue.copy(alpha = 0.08f),
                    topLeft = Offset(lx1, topPadding - 10.dp.toPx()),
                    size = Size(lx2 - lx1, usableHeight + 20.dp.toPx())
                )
            }
        }

        // Measure grid lines
        val visibleStartBeat = (currentBeat - 2.0).toInt().coerceAtLeast(0)
        val visibleEndBeat = (currentBeat + 10.0).toInt()
        for (b in visibleStartBeat..visibleEndBeat) {
            val x = playheadX + ((b - currentBeat) * pxPerBeat).toFloat()
            if (x < leftGutter || x > size.width) continue
            val isBar = b % beatsPerMeasure == 0
            drawLine(
                color = if (isBar) outlineColor else outlineColor.copy(alpha = 0.35f),
                start = Offset(x, topPadding - 8.dp.toPx()),
                end = Offset(x, topPadding + usableHeight + 8.dp.toPx()),
                strokeWidth = if (isBar) 1.5.dp.toPx() else 1.dp.toPx()
            )
        }

        // 6 horizontal strings (high e at top, low E at bottom)
        for (row in 0 until 6) {
            val y = topPadding + row * stringStep
            val thickness = (1.0f + row * 0.22f).dp.toPx()
            drawLine(
                color = gColors.stringLine.copy(alpha = 0.6f),
                start = Offset(leftGutter, y),
                end = Offset(size.width - 10.dp.toPx(), y),
                strokeWidth = thickness
            )
            labelPaint.color = labelColor.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                stringLabels[row],
                leftGutter * 0.5f,
                y + 10f,
                labelPaint
            )
        }

        // Vertical playhead line
        drawLine(
            color = accentBlue,
            start = Offset(playheadX, topPadding - 16.dp.toPx()),
            end = Offset(playheadX, topPadding + usableHeight + 14.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = accentBlue,
            radius = 4.dp.toPx(),
            center = Offset(playheadX, topPadding - 16.dp.toPx())
        )

        // Note capsules
        notes.forEachIndexed { idx, note ->
            val x = playheadX + ((note.beat - currentBeat) * pxPerBeat).toFloat()
            if (x < leftGutter - 28.dp.toPx() || x > size.width + 28.dp.toPx()) return@forEachIndexed
            val row = (note.stringNumber - 1).coerceIn(0, 5)
            val y = topPadding + row * stringStep
            val isNearPlayhead = kotlin.math.abs(note.beat - currentBeat) < 0.22

            val judge = judgements.getOrElse(idx) { NoteJudgement.UPCOMING }
            val capsuleFill: Color
            val capsuleStroke: Color
            val txtColor: Color
            when (judge) {
                NoteJudgement.HIT -> {
                    capsuleFill = gColors.statusGoodContainer
                    capsuleStroke = good
                    txtColor = good
                }
                NoteJudgement.WARN -> {
                    capsuleFill = gColors.statusWarnContainer
                    capsuleStroke = warn
                    txtColor = warn
                }
                NoteJudgement.MISS -> {
                    capsuleFill = gColors.statusMissContainer
                    capsuleStroke = miss
                    txtColor = miss
                }
                else -> {
                    capsuleFill = if (isNearPlayhead) accentBlue.copy(alpha = 0.22f) else surfaceContainerHigh
                    capsuleStroke = if (isNearPlayhead) accentBlue else outlineColor
                    txtColor = onSurface
                }
            }

            val capW = if (note.fret >= 10) 36.dp.toPx() else 30.dp.toPx()
            val capH = 24.dp.toPx()
            drawRoundRect(
                color = capsuleFill,
                topLeft = Offset(x - capW / 2f, y - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            drawRoundRect(
                color = capsuleStroke,
                topLeft = Offset(x - capW / 2f, y - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(width = if (isNearPlayhead) 2.dp.toPx() else 1.2.dp.toPx())
            )
            textPaint.color = txtColor.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                note.fret.toString(),
                x,
                y + 11f,
                textPaint
            )

            note.label?.let { label ->
                chordPaint.color = if (isNearPlayhead) accentBlue.toArgb() else labelColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    x,
                    topPadding - 14.dp.toPx(),
                    chordPaint
                )
            }
        }
    }
}
