package com.planner.tracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val PlannerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object PlannerRadius {
    val badge = 8.dp
    val iconBadge = 10.dp
    val innerItem = 12.dp
    val fab = 18.dp
    val card = 20.dp
    val miniTimer = 24.dp
    val sheet = 28.dp
    val pill = 999.dp
}
