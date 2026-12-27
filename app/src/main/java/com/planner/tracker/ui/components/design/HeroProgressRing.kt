package com.planner.tracker.ui.components.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HeroProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    strokeWidth: Dp = 7.dp,
    activeColor: Color = PlannerTheme.colors.primary,
    trackColor: Color = PlannerTheme.colors.cardElevated,
    expectedMarker: Float? = null,
    accessibilityLabel: String? = null,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = PlannerMotion.gentleSpring(),
        label = "hero_ring_progress"
    )
    val markerColor = PlannerTheme.colors.textPrimary.copy(alpha = 0.7f)

    Box(
        modifier = modifier
            .size(size)
            .let { m ->
                if (accessibilityLabel != null) m.semantics { contentDescription = accessibilityLabel } else m
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            if (expectedMarker != null && expectedMarker in 0.02f..0.98f) {
                val angleRad = Math.toRadians((expectedMarker * 360f - 90f).toDouble())
                val radius = (this.size.minDimension - strokePx) / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val innerR = radius - strokePx * 0.75f
                val outerR = radius + strokePx * 0.75f
                drawLine(
                    color = markerColor,
                    start = Offset(
                        cx + (innerR * cos(angleRad)).toFloat(),
                        cy + (innerR * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        cx + (outerR * cos(angleRad)).toFloat(),
                        cy + (outerR * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        content()
    }
}
