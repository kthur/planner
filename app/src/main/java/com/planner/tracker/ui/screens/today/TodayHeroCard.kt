package com.planner.tracker.ui.screens.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.HeroProgressRing
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular

@Composable
internal fun TodayHeroCard(
    todaySeconds: Int,
    goalPercent: Int,
    completedPlans: Int,
    totalPlans: Int,
    onOpenGoals: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    val ratio = (goalPercent / 100f).coerceIn(0f, 1f)
    val ringColor = if (goalPercent >= 100) colors.success else colors.primary

    PlannerCard(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp),
        onClick = onOpenGoals
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroProgressRing(
                progress = ratio,
                size = 82.dp,
                strokeWidth = 7.5.dp,
                activeColor = ringColor,
                trackColor = colors.cardElevated,
                accessibilityLabel = "오늘 목표 달성률 ${goalPercent}퍼센트"
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${goalPercent}%",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = ringColor
                    )
                    Text(
                        text = "목표",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "오늘 집중 시간",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = TimeUtils.formatTimerClock(todaySeconds.toLong()),
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (totalPlans > 0) {
                        StatusBadge(
                            label = "계획 $completedPlans/$totalPlans",
                            tint = if (completedPlans == totalPlans) colors.success else colors.info,
                            icon = if (completedPlans == totalPlans) Icons.Rounded.CheckCircle else null,
                            useTabularNumbers = true
                        )
                    } else {
                        StatusBadge(
                            label = "목표 보기",
                            tint = colors.primary,
                            icon = Icons.Rounded.Flag
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "목표 탭 열기",
                tint = colors.textSecondary
            )
        }
    }
}
