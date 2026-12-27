package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
import java.util.Calendar

private val weekDayNamesMonFirst = listOf("월", "화", "수", "목", "금", "토", "일")

@Composable
internal fun MonthCalendar(
    year: Int,
    month: Int,
    dailyCategoryMap: Map<Long, List<String>>,
    categoryMap: Map<String, CategoryEntity>,
    selectedDateMs: Long = 0L,
    onDateClick: (Long) -> Unit
) {
    val colors = PlannerTheme.colors
    val todayKey = remember { Repository.getDayRange(System.currentTimeMillis()).first }
    val selectedKey = remember(selectedDateMs) {
        if (selectedDateMs > 0L) Repository.getDayRange(selectedDateMs).first else 0L
    }

    val firstOfMonth = remember(year, month) {
        Calendar.getInstance().apply {
            set(year, month - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val startMs = remember(year, month) { Repository.getWeekRange(firstOfMonth.timeInMillis).first }
    val endMs = remember(year, month) { Repository.getMonthRange(year, month).second }

    val cells = remember(startMs, endMs, year, month) {
        val list = mutableListOf<Triple<Long, Int, Boolean>>()
        val c = Calendar.getInstance().apply { timeInMillis = startMs }
        var wk = 0
        while (c.timeInMillis <= endMs && wk < 6) {
            repeat(7) {
                val dayMs = Repository.getDayRange(c.timeInMillis).first
                val inMonth = c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) + 1 == month
                list.add(Triple(dayMs, c.get(Calendar.DAY_OF_MONTH), inMonth))
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
            wk++
        }
        list
    }

    PlannerCard(contentPadding = PaddingValues(14.dp)) {
        Text("월간 활동 캘린더", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            weekDayNamesMonFirst.forEach { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        cells.chunked(7).forEach { weekCells ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                weekCells.forEach { (dayKey, dayOfMonth, inMonth) ->
                    if (!inMonth) {
                        Spacer(modifier = Modifier.weight(1f).heightIn(min = 42.dp))
                    } else {
                        val cats = dailyCategoryMap[dayKey]
                        val isToday = dayKey == todayKey
                        val isSelected = dayKey == selectedKey
                        val cellShape = RoundedCornerShape(12.dp)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(cellShape)
                                .background(
                                    when {
                                        isSelected -> colors.primaryContainer
                                        cats != null -> colors.cardElevated
                                        else -> colors.card
                                    }
                                )
                                .then(
                                    if (isToday) Modifier.border(1.5.dp, colors.primary, cellShape)
                                    else Modifier
                                )
                                .clickable { onDateClick(dayKey) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = dayOfMonth.toString(),
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                fontWeight = if (isToday || isSelected || cats != null) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected -> colors.onPrimaryContainer
                                    isToday -> colors.primary
                                    else -> colors.textPrimary
                                }
                            )
                            if (!cats.isNullOrEmpty()) {
                                Spacer(Modifier.height(3.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                                    cats.take(3).forEach { catName ->
                                        val dotColor = categoryMap[catName]?.let { categoryColorFromHex(it.colorHex) } ?: colors.primary
                                        Box(Modifier.size(4.5.dp).clip(CircleShape).background(dotColor))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HeatmapCalendar(
    year: Int,
    month: Int,
    monthlyDailyStats: List<DailyStat>,
    showCountMode: Boolean = false,
    onDateClick: ((Long) -> Unit)? = null
) {
    val colors = PlannerTheme.colors
    val valueOf: (DailyStat) -> Int = { if (showCountMode) it.totalCount else it.totalSeconds }
    val maxVal = monthlyDailyStats.maxOfOrNull(valueOf)?.coerceAtLeast(1) ?: 1

    val dailyMap = remember(monthlyDailyStats, showCountMode) {
        monthlyDailyStats.associate { stat ->
            Repository.getDayRange(stat.date).first to valueOf(stat)
        }
    }

    val firstOfMonth = remember(year, month) {
        Calendar.getInstance().apply {
            set(year, month - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val startMs = remember(year, month) { Repository.getWeekRange(firstOfMonth.timeInMillis).first }
    val endMs = remember(year, month) { Repository.getMonthRange(year, month).second }

    val cells = remember(startMs, endMs, year, month) {
        val list = mutableListOf<Triple<Long, Int, Boolean>>()
        val c = Calendar.getInstance().apply { timeInMillis = startMs }
        var wk = 0
        while (c.timeInMillis <= endMs && wk < 6) {
            repeat(7) {
                val dayMs = Repository.getDayRange(c.timeInMillis).first
                val inMonth = c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) + 1 == month
                list.add(Triple(dayMs, c.get(Calendar.DAY_OF_MONTH), inMonth))
                c.add(Calendar.DAY_OF_MONTH, 1)
            }
            wk++
        }
        list
    }

    PlannerCard(contentPadding = PaddingValues(14.dp)) {
        Text(
            text = if (showCountMode) "집중 밀도 (횟수)" else "집중 밀도 (시간)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            weekDayNamesMonFirst.forEach { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        cells.chunked(7).forEach { weekCells ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                weekCells.forEach { (dayKey, dayOfMonth, isTargetMonth) ->
                    val value = if (isTargetMonth) (dailyMap[dayKey] ?: 0) else 0
                    val intensity = if (maxVal > 0) value.toFloat() / maxVal else 0f
                    val bgColor = when {
                        !isTargetMonth -> colors.card
                        value == 0 -> colors.cardElevated
                        intensity < 0.25f -> colors.primary.copy(alpha = 0.24f)
                        intensity < 0.5f -> colors.primary.copy(alpha = 0.45f)
                        intensity < 0.75f -> colors.primary.copy(alpha = 0.70f)
                        else -> colors.primary
                    }
                    val textColor = when {
                        !isTargetMonth -> colors.textSecondary.copy(alpha = 0.0f)
                        value <= 0 -> colors.textSecondary
                        intensity >= 0.75f -> colors.onPrimary
                        intensity >= 0.5f -> if (colors.isDark) colors.onPrimary else colors.white
                        else -> colors.textPrimary
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(PlannerRadius.badge))
                            .background(bgColor)
                            .then(
                                if (isTargetMonth && onDateClick != null) {
                                    Modifier.clickable { onDateClick(dayKey) }
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isTargetMonth) {
                            Text(
                                text = dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (intensity >= 0.5f) FontWeight.Bold else FontWeight.Normal,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("적음 ", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            listOf(0.24f, 0.45f, 0.70f, 1.0f).forEach { a ->
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.primary.copy(alpha = a))
                )
            }
            Text(
                text = if (showCountMode) " 많음 (최대 ${maxVal}회)" else " 많음 (최대 ${TimeUtils.formatDurationSeconds(maxVal)})",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = colors.textSecondary
            )
        }
    }
}
