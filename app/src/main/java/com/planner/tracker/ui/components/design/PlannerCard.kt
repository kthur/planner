package com.planner.tracker.ui.components.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme

@Composable
fun PlannerCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(PlannerRadius.card),
    containerColor: Color = PlannerTheme.colors.card,
    borderColor: Color = PlannerTheme.colors.hairline,
    borderWidth: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickModifier = if (onClick != null) {
        Modifier.clip(shape).clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.fillMaxWidth().then(clickModifier),
        shape = shape,
        color = containerColor,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun PlannerResponsiveContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 720.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val containerWidth = if (this.maxWidth > maxWidth) maxWidth else this.maxWidth
            Box(modifier = Modifier.padding(0.dp).fillMaxWidth()) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                        .let { m ->
                            if (this@BoxWithConstraints.maxWidth > maxWidth) {
                                m.then(androidx.compose.ui.Modifier.padding(horizontal = (this@BoxWithConstraints.maxWidth - containerWidth) / 2))
                            } else m
                        }
                ) {
                    content()
                }
            }
        }
    }
}
