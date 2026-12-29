package com.aiguitarcoach.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class GuitarSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 40.dp,
    val screenHorizontal: Dp = 20.dp,
    val cardPadding: Dp = 20.dp,
    val sectionGap: Dp = 24.dp,
    val topBarHeight: Dp = 56.dp,
    val floatingNavHeight: Dp = 64.dp,
    val floatingNavBottomMargin: Dp = 16.dp,
    val floatingNavContentPadding: Dp = 96.dp,
    val minTouchTarget: Dp = 48.dp,
    val hairline: Dp = 1.dp
)

val DefaultGuitarSpacing = GuitarSpacing()
