package com.aiguitarcoach.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object GuitarShapes {
    val HeroCard = RoundedCornerShape(24.dp)
    val Card = RoundedCornerShape(20.dp)
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val MetricTile = RoundedCornerShape(16.dp)
    val SubTile = RoundedCornerShape(14.dp)
    val CodeBlock = RoundedCornerShape(14.dp)
    val NoteCapsule = RoundedCornerShape(10.dp)
    val Pill = CircleShape
    val Composer = CircleShape
    val UserBubble = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 22.dp,
        bottomEnd = 6.dp
    )
}

val GuitarMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
