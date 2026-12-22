package com.planner.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import kotlin.math.cos
import kotlin.math.sin
import java.util.Calendar

private fun timeToAngle(hourOfDay: Int, minute: Int): Float {
    val h = hourOfDay % 12
    return (h * 30 + minute * 0.5f) - 90f
}

@Composable
internal fun DailyClockView(
    entries: List<Entry>,
    categoryMap: Map<String, CategoryEntity>
) {
    val entriesWithTime = entries.filter { it.startTime > 0 && it.endTime > 0 }
    val cal = remember { Calendar.getInstance() }

    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "12시간 시계", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(modifier = Modifier.height(12.dp))

            Canvas(modifier = Modifier.size(260.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = minOf(cx, cy) - 16f

                drawCircle(color = Accent.copy(alpha = 0.06f), radius = radius, center = Offset(cx, cy))

                entriesWithTime.forEach { entry ->
                    cal.timeInMillis = entry.startTime
                    val startHour = cal.get(Calendar.HOUR_OF_DAY)
                    val startMin = cal.get(Calendar.MINUTE)
                    cal.timeInMillis = entry.endTime
                    val endHour = cal.get(Calendar.HOUR_OF_DAY)
                    val endMin = cal.get(Calendar.MINUTE)

                    val startAngle = timeToAngle(startHour, startMin)
                    val endAngle = timeToAngle(endHour, endMin)
                    val sweep = if (endAngle > startAngle) endAngle - startAngle else (360f - startAngle + endAngle)

                    val catInfo = categoryMap[entry.category]
                    val color = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent

                    drawArc(
                        color = color.copy(alpha = 0.55f),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2, radius * 2)
                    )
                }

                for (i in 0 until 12) {
                    val angle = Math.toRadians((i * 30 - 90).toDouble())
                    val outerX = cx + (radius * cos(angle)).toFloat()
                    val outerY = cy + (radius * sin(angle)).toFloat()
                    val innerX = cx + (radius * 0.85f * cos(angle)).toFloat()
                    val innerY = cy + (radius * 0.85f * sin(angle)).toFloat()
                    drawLine(
                        color = Accent.copy(alpha = 0.6f),
                        start = Offset(innerX, innerY),
                        end = Offset(outerX, outerY),
                        strokeWidth = if (i % 3 == 0) 3f else 1.5f
                    )
                }

                drawCircle(color = Accent.copy(alpha = 0.2f), radius = 8f, center = Offset(cx, cy))
            }

            Spacer(modifier = Modifier.height(12.dp))

            entriesWithTime.take(6).forEach { entry ->
                val catInfo = categoryMap[entry.category]
                val color = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
                val displayName = catInfo?.displayName ?: entry.category
                cal.timeInMillis = entry.startTime
                val sh = cal.get(Calendar.HOUR_OF_DAY)
                val sm = cal.get(Calendar.MINUTE)
                cal.timeInMillis = entry.endTime
                val eh = cal.get(Calendar.HOUR_OF_DAY)
                val em = cal.get(Calendar.MINUTE)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(6.dp))
                    Text(text = displayName, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(text = "${sh}:${sm.toString().padStart(2, '0')}-${eh}:${em.toString().padStart(2, '0')}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (entriesWithTime.size > 6) {
                Text(text = "...외 ${entriesWithTime.size - 6}개", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
