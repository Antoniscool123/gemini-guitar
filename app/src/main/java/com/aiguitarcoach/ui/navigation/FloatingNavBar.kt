package com.aiguitarcoach.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aiguitarcoach.ui.components.AiSparkIcon
import com.aiguitarcoach.ui.theme.GuitarShapes
import com.aiguitarcoach.ui.theme.GuitarTheme

enum class MainNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector? = null,
    val usesAiSpark: Boolean = false
) {
    COACH(route = "coach", label = "Coach", usesAiSpark = true),
    PRACTICE(route = "practice", label = "Øv", icon = Icons.Rounded.MusicNote),
    TUNER(route = "tuner", label = "Tuner", icon = Icons.Rounded.Tune),
    PROGRESS(route = "progress", label = "Status", icon = Icons.Rounded.Insights)
}

@Composable
fun rememberIsKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    return WindowInsets.ime.getBottom(density) > 0
}

@Composable
fun FloatingNavBar(
    currentDestination: MainNavDestination,
    onSelect: (MainNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    hideWhenKeyboardOpen: Boolean = true,
    isAiStreaming: Boolean = false
) {
    val isKeyboardOpen = rememberIsKeyboardOpen()
    val shouldShow = visible && !(hideWhenKeyboardOpen && isKeyboardOpen)

    AnimatedVisibility(
        visible = shouldShow,
        enter = fadeIn(tween(180)) + slideInVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it / 2 }
        ),
        exit = fadeOut(tween(140)) + slideOutVertically(
            animationSpec = tween(160),
            targetOffsetY = { it / 2 }
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = GuitarTheme.spacing.lg,
                    end = GuitarTheme.spacing.lg,
                    bottom = GuitarTheme.spacing.floatingNavBottomMargin
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .height(GuitarTheme.spacing.floatingNavHeight),
                shape = GuitarShapes.Pill,
                color = GuitarTheme.colors.floatingNavBackground,
                border = BorderStroke(
                    width = GuitarTheme.spacing.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = 6.dp,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MainNavDestination.entries.forEach { destination ->
                        val isSelected = destination == currentDestination
                        FloatingNavTabItem(
                            destination = destination,
                            selected = isSelected,
                            isAiStreaming = isAiStreaming && destination == MainNavDestination.COACH,
                            onClick = { onSelect(destination) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingNavTabItem(
    destination: MainNavDestination,
    selected: Boolean,
    isAiStreaming: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "nav_pill_color"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180),
        label = "nav_content_color"
    )
    val indicatorPadding by animateDpAsState(
        targetValue = if (selected) 0.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_indicator_padding"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = indicatorPadding)
            .clip(CircleShape)
            .semantics {
                this.selected = selected
                this.contentDescription = destination.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        shape = CircleShape,
        color = pillColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (destination.usesAiSpark) {
                AiSparkIcon(
                    size = 20.dp,
                    isGlowing = isAiStreaming,
                    tint = if (selected) null else contentColor
                )
            } else if (destination.icon != null) {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = destination.label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
