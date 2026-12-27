package com.planner.tracker.ui.screens.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.components.design.HeroProgressRing
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular

@Composable
internal fun GoalsSummaryCard(
    totalCount: Int,
    completedCount: Int,
    behindCount: Int,
    avgProgressRatio: Float,
    activeStatusFilter: String,
    onSelectStatusFilter: (String) -> Unit
) {
    val colors = PlannerTheme.colors
    val pct = (avgProgressRatio * 100).toInt().coerceIn(0, 100)
    val ringColor = if (totalCount > 0 && completedCount == totalCount) colors.success else colors.primary

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroProgressRing(
                progress = avgProgressRatio,
                size = 72.dp,
                strokeWidth = 6.5.dp,
                activeColor = ringColor,
                trackColor = colors.cardElevated,
                accessibilityLabel = "평균 목표 달성률 ${pct}퍼센트"
            ) {
                Text(
                    text = "${pct}%",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = ringColor
                )
            }
            Spacer(Modifier.width(14.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryFilterStat(
                    label = "전체",
                    value = "$totalCount",
                    tint = colors.textPrimary,
                    selected = activeStatusFilter == "ALL",
                    onClick = { onSelectStatusFilter("ALL") },
                    modifier = Modifier.weight(1f)
                )
                SummaryFilterStat(
                    label = "달성",
                    value = "$completedCount",
                    tint = colors.success,
                    selected = activeStatusFilter == "COMPLETED",
                    onClick = {
                        onSelectStatusFilter(if (activeStatusFilter == "COMPLETED") "ALL" else "COMPLETED")
                    },
                    modifier = Modifier.weight(1f)
                )
                SummaryFilterStat(
                    label = "지연",
                    value = "$behindCount",
                    tint = colors.warning,
                    selected = activeStatusFilter == "BEHIND",
                    onClick = {
                        onSelectStatusFilter(if (activeStatusFilter == "BEHIND") "ALL" else "BEHIND")
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryFilterStat(
    label: String,
    value: String,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    val shape = RoundedCornerShape(PlannerRadius.innerItem)
    Surface(
        modifier = modifier.clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = if (selected) colors.primaryContainer else colors.cardElevated,
        border = BorderStroke(1.dp, if (selected) colors.primary.copy(alpha = 0.6f) else colors.hairline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (selected && tint == colors.textPrimary) colors.onPrimaryContainer else tint
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onPrimaryContainer else colors.textSecondary
            )
        }
    }
}
