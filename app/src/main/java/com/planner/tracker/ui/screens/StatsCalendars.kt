package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.Repository
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.util.Calendar

@Composable
internal fun MonthCalendar(
    year: Int,
    month: Int,
    dailyCategoryMap: Map<Long, List<String>>,
    categoryMap: Map<String, CategoryEntity>,
    onDateClick: (Long) -> Unit
) {
    val dayNames = listOf("일", "월", "화", "수", "목", "금", "토")
    val cal = remember(year, month) {
        Calendar.getInstance().apply {
            set(year, month - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val dayMillisList = remember(year, month, daysInMonth) {
        val c = Calendar.getInstance()
        (1..daysInMonth).map { d ->
            c.set(year, month - 1, d, 0, 0, 0)
            c.set(Calendar.MILLISECOND, 0)
            c.timeInMillis
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dayNames.forEach { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            var day = 1
            for (week in 0 until 6) {
                if (day > daysInMonth) break
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (dow in 0 until 7) {
                        if ((week == 0 && dow < firstDayOfWeek) || day > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val currentDay = day
                            val dayMillis = dayMillisList[currentDay - 1]
                            val categories = dailyCategoryMap[dayMillis]
                            val primaryCatColor = categories?.firstOrNull()?.let { firstCat ->
                                categoryMap[firstCat]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .then(
                                        if (primaryCatColor != null) Modifier
                                            .background(primaryCatColor.copy(alpha = 0.15f), CircleShape)
                                            .border(1.5.dp, primaryCatColor.copy(alpha = 0.4f), CircleShape)
                                        else Modifier
                                    )
                                    .clip(CircleShape)
                                    .clickable { onDateClick(dayMillis) },
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = currentDay.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryCatColor ?: MaterialTheme.colorScheme.onBackground,
                                    fontWeight = if (categories != null) FontWeight.Bold else FontWeight.Normal
                                )
                                if (categories != null && categories.size > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        categories.take(3).forEach { catName ->
                                            val dotColor = categoryMap[catName]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                                            Box(Modifier.size(4.dp).clip(CircleShape).background(dotColor))
                                        }
                                    }
                                }
                            }
                            day++
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fixed HeatmapCalendar accepting explicit (year, month) and strictly separating duration (seconds) vs count mode.
 */
@Composable
internal fun HeatmapCalendar(
    year: Int,
    month: Int,
    monthlyDailyStats: List<DailyStat>,
    showCountMode: Boolean = false,
    onDateClick: ((Long) -> Unit)? = null
) {
    val dayNames = listOf("월", "화", "수", "목", "금", "토", "일")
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

    val dayMillisList = remember(year, month, daysInMonth) {
        val c = Calendar.getInstance()
        (1..daysInMonth).map { d ->
            c.set(year, month - 1, d, 0, 0, 0)
            c.set(Calendar.MILLISECOND, 0)
            c.timeInMillis
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (showCountMode) "히트맵 (횟수 기준)" else "히트맵 (시간 기준)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dayNames.forEach { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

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

            cells.chunked(7).forEach { weekCells ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    weekCells.forEach { (dayKey, dayOfMonth, isTargetMonth) ->
                        val value = if (isTargetMonth) (dailyMap[dayKey] ?: 0) else 0
                        val intensity = if (maxVal > 0) value.toFloat() / maxVal else 0f
                        val color = when {
                            !isTargetMonth -> MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
                            value == 0 -> MaterialTheme.colorScheme.surface
                            intensity < 0.25f -> Accent.copy(alpha = 0.25f)
                            intensity < 0.5f -> Accent.copy(alpha = 0.45f)
                            intensity < 0.75f -> Accent.copy(alpha = 0.65f)
                            else -> Accent.copy(alpha = 0.9f)
                        }
                        val textColor = when {
                            value <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            intensity >= 0.5f -> Color.White
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color)
                                .then(
                                    if (isTargetMonth && onDateClick != null) Modifier.clickable { onDateClick(dayKey) }
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isTargetMonth) {
                                Text(
                                    text = dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                Text("적음 ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(0.25f, 0.45f, 0.65f, 0.9f).forEach { a ->
                    Box(Modifier.padding(horizontal = 1.dp).size(12.dp).clip(RoundedCornerShape(2.dp)).background(Accent.copy(alpha = a)))
                }
                Text(" 많음", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
