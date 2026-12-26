package com.planner.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryDurationStat
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.HourStat
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.Accent
import java.time.YearMonth
import java.util.Calendar

@Composable
fun HourlyBarChart(hourlyStats: List<HourStat>) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("⏰ 시간대별 집중도", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            val maxSec = hourlyStats.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1) ?: 1
            val hourMap = hourlyStats.associateBy { it.hour }

            Row(
                modifier = Modifier.fillMaxWidth().height(90.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (h in 0..23) {
                    val secs = hourMap[h]?.totalSeconds ?: 0
                    val ratio = if (maxSec > 0) secs.toFloat() / maxSec else 0f
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(ratio.coerceAtLeast(0.04f))
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(if (secs > 0) Accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("0시", "6시", "12시", "18시", "23시").forEach { label ->
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ReportSummaryCard(
    periodTitle: String,
    stats: List<CategoryDurationStat>,
    dailyStats: List<DailyStat>,
    categoryMap: Map<String, CategoryEntity>,
    showCountMode: Boolean = false
) {
    if (stats.isEmpty()) return
    val cardColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "📋 $periodTitle 리포트 (${if (showCountMode) "횟수 기준" else "시간 기준"})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (showCountMode) {
                val totalCount = stats.sumOf { it.totalCount }
                val topStat = stats.maxByOrNull { it.totalCount }
                val topName = topStat?.let { categoryMap[it.category]?.displayName ?: it.category } ?: "기록"
                val activeDays = dailyStats.count { it.totalCount > 0 }
                Text("가장 자주 기록한 활동은 '$topName' (${topStat?.totalCount ?: 0}회)입니다.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text("총 ${totalCount}회 · 활동일 ${activeDays}일", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val totalSeconds = stats.sumOf { it.totalSeconds }
                val topStat = stats.maxByOrNull { it.totalSeconds }
                val topName = topStat?.let { categoryMap[it.category]?.displayName ?: it.category } ?: "기록"
                val activeDays = dailyStats.count { it.totalSeconds > 0 }
                val avgSeconds = if (activeDays > 0) totalSeconds / activeDays else 0
                Text(
                    "가장 많이 집중한 활동은 '$topName' (${TimeUtils.formatDurationSeconds(topStat?.totalSeconds ?: 0)})입니다.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "총 ${TimeUtils.formatDurationSeconds(totalSeconds)} · 활동일 ${activeDays}일 평균 ${TimeUtils.formatDurationSeconds(avgSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MonthlyCumulativeLineChart(
    monthlyDailyStats: List<DailyStat>,
    currentYear: Int,
    currentMonth: Int
) {
    if (monthlyDailyStats.isEmpty()) return

    val maxDaysInMonth = YearMonth.of(currentYear, currentMonth).lengthOfMonth()
    val cumulativeByDay = remember(monthlyDailyStats, currentYear, currentMonth) {
        val cal = Calendar.getInstance()
        val totals = IntArray(maxDaysInMonth + 1)
        monthlyDailyStats.forEach { stat ->
            cal.timeInMillis = stat.date
            val day = cal.get(Calendar.DAY_OF_MONTH)
            if (day in 1..maxDaysInMonth) totals[day] += stat.totalSeconds
        }
        var total = 0
        (1..maxDaysInMonth).map { day ->
            total += totals[day]
            day to total
        }
    }
    val runningTotalSec = cumulativeByDay.last().second
    if (runningTotalSec <= 0) return

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("📈 월간 누적 집중 추이", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("일별 누적 시간 (현재 총 ${TimeUtils.formatDurationSeconds(runningTotalSec)})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))

            val primaryColor = Accent
            val paceColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

            Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                val w = size.width
                val h = size.height
                val pad = 12f
                val chartW = w - pad * 2
                val chartH = h - pad * 2

                drawLine(
                    color = paceColor,
                    start = Offset(pad, h - pad),
                    end = Offset(w - pad, pad),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )

                val points = cumulativeByDay.map { (day, cum) ->
                    val x = pad + ((day - 1).toFloat() / (maxDaysInMonth - 1).coerceAtLeast(1)) * chartW
                    val y = h - pad - (cum.toFloat() / runningTotalSec) * chartH
                    Offset(x, y)
                }

                val path = Path()
                points.forEachIndexed { idx, pt ->
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(path = path, color = primaryColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                points.lastOrNull()?.let { drawCircle(color = primaryColor, radius = 6f, center = it) }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("1일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("15일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${maxDaysInMonth}일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
