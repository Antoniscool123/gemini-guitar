package com.aiguitarcoach.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme

@Composable
fun AiGlowCard(
    modifier: Modifier = Modifier,
    shape: Shape = GuitarShapes.HeroCard,
    content: @Composable BoxScope.() -> Unit
) {
    val gradient = GuitarTheme.colors.aiGradient
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = gradient.map { it.copy(alpha = 0.65f) }
                ),
                shape = shape
            )
            .background(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = shape
            )
            .padding(GuitarTheme.spacing.cardPadding),
        content = content
    )
}

@Composable
fun HairlineCard(
    modifier: Modifier = Modifier,
    shape: Shape = GuitarShapes.Card,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = GuitarTheme.spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier.padding(GuitarTheme.spacing.cardPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = GuitarTheme.spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier.padding(GuitarTheme.spacing.cardPadding),
                content = content
            )
        }
    }
}
