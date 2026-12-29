package com.aiguitarcoach.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.MonospaceTabTextStyle

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val bodyStyle = MaterialTheme.typography.bodyLarge
    val textColor = MaterialTheme.colorScheme.onSurface
    val codeBg = MaterialTheme.colorScheme.surfaceContainerLow
    val accent = MaterialTheme.colorScheme.primary

    val blocks = parseBlocks(markdown)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(codeBg, GuitarShapes.CodeBlock)
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = MonospaceTabTextStyle,
                            color = textColor
                        )
                    }
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .size(5.dp)
                                .background(accent, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = formatInline(block.text, codeBg),
                            style = bodyStyle,
                            color = textColor
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = formatInline(block.text, codeBg),
                        style = bodyStyle,
                        color = textColor
                    )
                }
            }
        }
    }
}

private sealed class MdBlock {
    data class Paragraph(val text: String) : MdBlock()
    data class Bullet(val text: String) : MdBlock()
    data class Code(val code: String) : MdBlock()
}

private fun parseBlocks(raw: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val lines = raw.lines()
    var inCode = false
    val codeBuf = mutableListOf<String>()

    for (line in lines) {
        if (line.trim().startsWith("```")) {
            if (inCode) {
                out += MdBlock.Code(codeBuf.joinToString("\n"))
                codeBuf.clear()
                inCode = false
            } else {
                inCode = true
            }
            continue
        }
        if (inCode) {
            codeBuf += line
            continue
        }
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> Unit
            trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                out += MdBlock.Bullet(trimmed.drop(2))
            else -> out += MdBlock.Paragraph(trimmed)
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        out += MdBlock.Code(codeBuf.joinToString("\n"))
    }
    return out
}

private fun formatInline(text: String, codeBg: androidx.compose.ui.graphics.Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        val content = text.substring(i + 2, end)
                        val startIdx = length
                        append(content)
                        addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), startIdx, length)
                        i = end + 2
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end != -1) {
                        val content = text.substring(i + 1, end)
                        val startIdx = length
                        append(" $content ")
                        addStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBg
                            ),
                            startIdx,
                            length
                        )
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end != -1) {
                        val content = text.substring(i + 1, end)
                        val startIdx = length
                        append(content)
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), startIdx, length)
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
