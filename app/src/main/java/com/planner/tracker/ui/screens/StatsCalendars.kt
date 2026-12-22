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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.util.Calendar
import java.util.Date

@Composable
internal fun MonthCalendar(
    year: Int,
    month: Int,
    dailyCategoryMap: Map<Long, List<String>>,
    categoryMap: Map<String, CategoryEntity>,
    onDateClick: (Long) -> Unit
) {
    val cal = remember { Calendar.getInstance() }
    val dayNames = listOf("일", "월", "화", "수", "목", "금", "토")

    cal.set(year, month - 1, 1)
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dayNames.forEach { name ->
                    Text(text = name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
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
                            cal.set(year, month - 1, currentDay)
                            cal.set(Calendar.HOUR_OF_DAY, 0)
                            cal.set(Calendar.MINUTE, 0)
                            cal.set(Calendar.SECOND, 0)
                            cal.set(Calendar.MILLISECOND, 0)
                            val dayMillis = cal.timeInMillis
                            val categories = dailyCategoryMap[dayMillis]

                            val primaryCatColor = if (categories != null && categories.isNotEmpty()) {
                                val firstCatInfo = categoryMap[categories.first()]
                                if (firstCatInfo != null) categoryColorFromHex(firstCatInfo.colorHex) else Accent
                            } else null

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
                                    color = if (primaryCatColor != null) primaryCatColor else MaterialTheme.colorScheme.onBackground,
                                    fontWeight = if (categories != null) FontWeight.Bold else FontWeight.Normal
                                )
                                if (categories != null && categories.size > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        categories.take(3).forEach { catName ->
                                            val catInfo = categoryMap[catName]
                                            val dotColor = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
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

@Composable
internal fun HeatmapCalendar(monthlyDailyStats: List<DailyStat>) {
    val cal = remember { Calendar.getInstance() }
    val dayNames = listOf("", "월", "", "수", "", "금", "")

    val maxVal = monthlyDailyStats.maxOfOrNull { it.totalMinutes + it.totalCount } ?: 1

    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = "히트맵", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dayNames.forEach { name ->
                    Text(text = name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            cal.timeInMillis = monthlyDailyStats.minOfOrNull { it.date } ?: System.currentTimeMillis()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val startCal = cal.clone() as Calendar
            startCal.timeInMillis = com.planner.tracker.data.Repository.getWeekRange(cal.timeInMillis).first
            val endCal = cal.clone() as Calendar
            endCal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            val dailyMap = remember(monthlyDailyStats) {
                monthlyDailyStats.associate { it.date to (it.totalMinutes + it.totalCount) }
            }

            var week = 0
            var currentCal = startCal.clone() as Calendar
            while (currentCal.timeInMillis <= endCal.timeInMillis && week < 6) {
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (dow in 0 until 7) {
                        val millis = currentCal.timeInMillis
                        val value = dailyMap[millis] ?: 0
                        val intensity = if (maxVal > 0) (value.toFloat() / maxVal) else 0f
                        val color = when {
                            value == 0 -> MaterialTheme.colorScheme.surfaceVariant
                            intensity < 0.25f -> Accent.copy(alpha = 0.2f)
                            intensity < 0.5f -> Accent.copy(alpha = 0.4f)
                            intensity < 0.75f -> Accent.copy(alpha = 0.6f)
                            else -> Accent.copy(alpha = 0.85f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentCal.get(Calendar.DAY_OF_MONTH).toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (value > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        currentCal.add(Calendar.DAY_OF_WEEK, 1)
                    }
                }
                week++
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                Text(text = "적음", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Accent.copy(alpha = 0.2f)))
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Accent.copy(alpha = 0.4f)))
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Accent.copy(alpha = 0.6f)))
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Accent.copy(alpha = 0.85f)))
                Text(text = "많음", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
