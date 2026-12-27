package com.planner.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryDurationStat
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.HourStat
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import java.time.YearMonth
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun HourlyBarChart(hourlyStats: List<HourStat>) {
    val colors = PlannerTheme.colors
    val hourMap = remember(hourlyStats) { hourlyStats.associateBy { it.hour } }
    val maxSec = remember(hourlyStats) { hourlyStats.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1) ?: 1 }
    val peakHour = remember(hourlyStats) { hourlyStats.maxByOrNull { it.totalSeconds }?.takeIf { it.totalSeconds > 0 }?.hour }
    var selectedHour by remember { mutableStateOf<Int?>(null) }

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("시간대별 집중도", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            val inspectedHour = selectedHour ?: peakHour
            if (inspectedHour != null) {
                val sec = hourMap[inspectedHour]?.totalSeconds ?: 0
                StatusBadge(
                    label = "${inspectedHour}시 · ${TimeUtils.formatDurationSeconds(sec)}",
                    tint = colors.primary,
                    useTabularNumbers = true
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
                .semantics {
                    val peakTxt = peakHour?.let { "최고 집중 시간대 ${it}시" } ?: "기록 없음"
                    contentDescription = "시간대별 집중 막대 그래프, $peakTxt"
                },
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            for (h in 0..23) {
                val secs = hourMap[h]?.totalSeconds ?: 0
                val ratio = if (maxSec > 0) secs.toFloat() / maxSec else 0f
                val isHighlighted = (selectedHour == h) || (selectedHour == null && h == peakHour)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { selectedHour = if (selectedHour == h) null else h },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(ratio.coerceAtLeast(0.05f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                when {
                                    secs <= 0 -> colors.cardElevated
                                    isHighlighted -> colors.primary
                                    else -> colors.primary.copy(alpha = 0.48f)
                                }
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0시", "6시", "12시", "18시", "23시").forEach { label ->
                Text(label, style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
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
    val colors = PlannerTheme.colors

    PlannerCard(
        containerColor = colors.primaryContainer.copy(alpha = if (colors.isDark) 0.55f else 0.7f),
        borderColor = colors.primary.copy(alpha = 0.25f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = "$periodTitle 리포트 · ${if (showCountMode) "횟수" else "시간"}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (colors.isDark) colors.onPrimaryContainer else colors.primary
        )
        Spacer(Modifier.height(6.dp))
        if (showCountMode) {
            val totalCount = stats.sumOf { it.totalCount }
            val topStat = stats.maxByOrNull { it.totalCount }
            val topName = topStat?.let { categoryMap[it.category]?.displayName ?: it.category } ?: "기록"
            val activeDays = dailyStats.count { it.totalCount > 0 }
            Text(
                text = "가장 자주 기록한 활동은 '${topName}' (${topStat?.totalCount ?: 0}회)입니다.",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.Medium,
                color = colors.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "총 ${totalCount}회 · 활동일 ${activeDays}일",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onPrimaryContainer.copy(alpha = 0.8f)
            )
        } else {
            val totalSeconds = stats.sumOf { it.totalSeconds }
            val topStat = stats.maxByOrNull { it.totalSeconds }
            val topName = topStat?.let { categoryMap[it.category]?.displayName ?: it.category } ?: "기록"
            val activeDays = dailyStats.count { it.totalSeconds > 0 }
            val avgSeconds = if (activeDays > 0) totalSeconds / activeDays else 0
            Text(
                text = "가장 오래 집중한 활동은 '${topName}' (${TimeUtils.formatDurationSeconds(topStat?.totalSeconds ?: 0)})입니다.",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.Medium,
                color = colors.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "총 ${TimeUtils.formatDurationSeconds(totalSeconds)} · 활동일 ${activeDays}일 평균 ${TimeUtils.formatDurationSeconds(avgSeconds)}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colors.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun MonthlyCumulativeLineChart(
    monthlyDailyStats: List<DailyStat>,
    currentYear: Int,
    currentMonth: Int,
    showCountMode: Boolean = false
) {
    if (monthlyDailyStats.isEmpty()) return
    val colors = PlannerTheme.colors
    val maxDaysInMonth = YearMonth.of(currentYear, currentMonth).lengthOfMonth()
    val cumulativeByDay = remember(monthlyDailyStats, currentYear, currentMonth, showCountMode) {
        val cal = Calendar.getInstance()
        val totals = IntArray(maxDaysInMonth + 1)
        monthlyDailyStats.forEach { stat ->
            cal.timeInMillis = stat.date
            val day = cal.get(Calendar.DAY_OF_MONTH)
            if (day in 1..maxDaysInMonth) {
                totals[day] += if (showCountMode) stat.totalCount else stat.totalSeconds
            }
        }
        var total = 0
        (1..maxDaysInMonth).map { day ->
            total += totals[day]
            day to total
        }
    }
    val runningTotal = cumulativeByDay.last().second
    if (runningTotal <= 0) return

    var selectedDay by remember(currentYear, currentMonth, showCountMode) { mutableStateOf<Int?>(null) }
    val activePoint = selectedDay?.let { d -> cumulativeByDay.firstOrNull { it.first == d } } ?: cumulativeByDay.last()

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showCountMode) "월간 누적 횟수 추이" else "월간 누적 집중 추이",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = if (showCountMode) "${activePoint.first}일 누적 ${activePoint.second}회"
                    else "${activePoint.first}일 누적 ${TimeUtils.formatDurationSeconds(activePoint.second)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.textSecondary
                )
            }
            StatusBadge(
                label = if (showCountMode) "총 ${runningTotal}회" else TimeUtils.formatDurationSeconds(runningTotal),
                tint = colors.primary,
                useTabularNumbers = true
            )
        }
        Spacer(Modifier.height(16.dp))

        val primaryColor = colors.primary
        val paceColor = colors.textSecondary.copy(alpha = 0.35f)
        val dotStrokeColor = colors.card

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(maxDaysInMonth) {
                    detectTapGestures { offset ->
                        val pad = 12f
                        val chartW = (size.width - pad * 2).coerceAtLeast(1f)
                        val frac = ((offset.x - pad) / chartW).coerceIn(0f, 1f)
                        val day = (1 + (frac * (maxDaysInMonth - 1)).roundToInt()).coerceIn(1, maxDaysInMonth)
                        selectedDay = day
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val pad = 12f
            val chartW = w - pad * 2
            val chartH = h - pad * 2

            // Reference linear pace line
            drawLine(
                color = paceColor,
                start = Offset(pad, h - pad),
                end = Offset(w - pad, pad),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            )

            val points = cumulativeByDay.map { (day, cum) ->
                val x = pad + ((day - 1).toFloat() / (maxDaysInMonth - 1).coerceAtLeast(1)) * chartW
                val y = h - pad - (cum.toFloat() / runningTotal) * chartH
                Offset(x, y)
            }

            if (points.isNotEmpty()) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        val prev = points[i - 1]
                        val curr = points[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, h - pad)
                    lineTo(points.first().x, h - pad)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.28f), Color.Transparent),
                        startY = pad,
                        endY = h - pad
                    )
                )
                drawPath(
                    path = linePath,
                    color = primaryColor,
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                )

                val focusIdx = (activePoint.first - 1).coerceIn(0, points.lastIndex)
                val focusPt = points[focusIdx]
                drawCircle(color = dotStrokeColor, radius = 6.5.dp.toPx(), center = focusPt)
                drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = focusPt)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1일", style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
            Text("15일", style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
            Text("${maxDaysInMonth}일", style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
        }
    }
}
