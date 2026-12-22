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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CategoryStat
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.HourStat
import com.planner.tracker.ui.theme.Accent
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
            val maxMinutes = hourlyStats.maxOfOrNull { it.totalMinutes } ?: 1
            val hourMap = hourlyStats.associateBy { it.hour }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (h in 0..23) {
                    val mins = hourMap[h]?.totalMinutes ?: 0
                    val ratio = if (maxMinutes > 0) mins.toFloat() / maxMinutes else 0f
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(ratio.coerceAtLeast(0.04f))
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(
                                    if (mins > 0) Accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
                                )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0시", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("6시", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("12시", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("18시", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("23시", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ReportSummaryCard(
    periodTitle: String,
    stats: List<CategoryStat>,
    dailyStats: List<DailyStat>,
    categoryMap: Map<String, CategoryEntity>
) {
    if (stats.isEmpty()) return
    val totalMinutes = stats.sumOf { it.totalMinutes }
    val topCategoryStat = stats.maxByOrNull { it.totalMinutes }
    val topCategoryName = topCategoryStat?.let { categoryMap[it.category]?.displayName ?: it.category } ?: "기록"
    val activeDays = dailyStats.count { it.totalMinutes > 0 }
    val avgMinutes = if (activeDays > 0) totalMinutes / activeDays else 0

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("📋 $periodTitle 분석 리포트", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "가장 많이 집중한 활동은 '${topCategoryName}' (${topCategoryStat?.totalMinutes ?: 0}분)입니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "총 ${activeDays}일 동안 활동했으며, 활동일 평균 ${avgMinutes / 60}시간 ${avgMinutes % 60}분 집중했습니다 ✨",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

    val maxDaysInMonth = java.time.YearMonth.of(currentYear, currentMonth).lengthOfMonth()
    val cumulativeByDay = remember(monthlyDailyStats, currentYear, currentMonth) {
        val calendar = Calendar.getInstance()
        val totals = IntArray(maxDaysInMonth + 1)
        monthlyDailyStats.forEach {
            calendar.timeInMillis = it.date
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            if (day <= maxDaysInMonth) totals[day] += it.totalMinutes
        }
        var total = 0
        (1..maxDaysInMonth).map { day ->
            total += totals[day]
            day to total
        }
    }
    val runningTotal = cumulativeByDay.last().second
    val maxCumulative = runningTotal
    if (maxCumulative <= 0) return

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("📈 월간 누적 집중 추이", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("일별 누적 시간 (현재 총 ${runningTotal / 60}시간 ${runningTotal % 60}분)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))

            val primaryColor = Accent
            val paceColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val w = size.width
                val h = size.height
                val padLeft = 10f
                val padRight = 10f
                val padTop = 15f
                val padBottom = 15f
                val chartW = w - padLeft - padRight
                val chartH = h - padTop - padBottom

                // 기준선 (점선 페이스 라인)
                drawLine(
                    color = paceColor,
                    start = Offset(padLeft, h - padBottom),
                    end = Offset(w - padRight, padTop),
                    strokeWidth = 2f,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )

                // 누적 곡선
                val points = cumulativeByDay.map { (day, cum) ->
                    val x = padLeft + ((day - 1).toFloat() / (maxDaysInMonth - 1)) * chartW
                    val y = h - padBottom - (cum.toFloat() / maxCumulative) * chartH
                    Offset(x, y)
                }

                val path = androidx.compose.ui.graphics.Path()
                points.forEachIndexed { idx, pt ->
                    if (idx == 0) path.moveTo(pt.x, pt.y)
                    else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = primaryColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                // 최신 데이터 점
                points.lastOrNull()?.let { lastPt ->
                    drawCircle(
                        color = primaryColor,
                        radius = 6f,
                        center = lastPt
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("15일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${maxDaysInMonth}일", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
