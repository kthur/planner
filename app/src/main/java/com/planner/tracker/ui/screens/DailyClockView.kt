package com.planner.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.domain.TimelineBlock
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DailyClockView(
    dayStartMs: Long,
    blocks: List<TimelineBlock>,
    categoryMap: Map<String, CategoryEntity>,
    onEntryClick: (Entry) -> Unit = {}
) {
    val colors = PlannerTheme.colors
    val hourHeight: Dp = 40.dp
    val labelColumnWidth: Dp = 48.dp
    val dayRange = remember(dayStartMs) { Repository.getDayRange(dayStartMs) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var showFullDay by remember { mutableStateOf(false) }

    val planBlocks = remember(blocks) { blocks.filter { it.isPlan } }
    val actualBlocks = remember(blocks) { blocks.filter { !it.isPlan } }

    val startHour = remember(blocks, showFullDay, dayStartMs) {
        if (showFullDay) 0
        else {
            val earliestBlockHour = blocks.minOfOrNull { b ->
                Calendar.getInstance().apply { timeInMillis = b.startMs }.get(Calendar.HOUR_OF_DAY)
            }
            if (earliestBlockHour != null && earliestBlockHour < 6) earliestBlockHour else 6
        }
    }
    val visibleHours = 24 - startHour
    val windowStartMs = remember(dayRange, startHour) {
        Calendar.getInstance().apply {
            timeInMillis = dayRange.first
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val windowSpanMs = (dayRange.second - windowStartMs).coerceAtLeast(1L).toFloat()

    val nowMs = System.currentTimeMillis()
    val isToday = TimeUtils.isSameDay(dayStartMs, nowMs)
    val nowFrac = if (isToday && nowMs in windowStartMs..dayRange.second) {
        ((nowMs - windowStartMs).toFloat() / windowSpanMs).coerceIn(0f, 1f)
    } else null

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("24시간 타임라인", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("점선: 계획 · 실선: 실제", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
            TextButton(onClick = { showFullDay = !showFullDay }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(
                    text = if (showFullDay) "06시~24시" else "전체 24h",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        val totalHeight = hourHeight * visibleHours
        val gridLineColor = colors.hairline
        val nowColor = colors.primary

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
            val laneTotalWidth = (maxWidth - labelColumnWidth - 4.dp).coerceAtLeast(80.dp)
            val hasPlans = planBlocks.isNotEmpty()
            val laneGap = 6.dp
            val planWidth = if (hasPlans) (laneTotalWidth - laneGap) / 2f else 0.dp
            val actualStartX = if (hasPlans) labelColumnWidth + planWidth + laneGap else labelColumnWidth
            val actualWidth = if (hasPlans) (laneTotalWidth - laneGap) / 2f else laneTotalWidth

            Canvas(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                val pxPerHour = size.height / visibleHours.toFloat()
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                for (i in 0..visibleHours) {
                    val h = startHour + i
                    val y = i * pxPerHour
                    drawLine(
                        color = gridLineColor,
                        start = Offset(44.dp.toPx(), y),
                        end = Offset(size.width, y),
                        strokeWidth = if (h % 6 == 0) 1.5.dp.toPx() else 0.8.dp.toPx(),
                        pathEffect = if (h % 6 == 0) null else dash
                    )
                }
                if (nowFrac != null) {
                    val y = nowFrac * size.height
                    drawCircle(color = nowColor, radius = 4.dp.toPx(), center = Offset(44.dp.toPx(), y))
                    drawLine(
                        color = nowColor,
                        start = Offset(44.dp.toPx(), y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }

            for (i in 0 until visibleHours) {
                val h = startHour + i
                Text(
                    text = String.format(Locale.ROOT, "%02d:00", h),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.textSecondary.copy(alpha = if (h % 3 == 0) 0.95f else 0.55f),
                    modifier = Modifier.offset(y = hourHeight * i - 7.dp)
                )
            }

            planBlocks.forEach { block ->
                if (block.endMs <= windowStartMs) return@forEach
                val s = maxOf(block.startMs, windowStartMs)
                val startFrac = ((s - windowStartMs).toFloat() / windowSpanMs).coerceIn(0f, 1f)
                val endFrac = ((block.endMs - windowStartMs).toFloat() / windowSpanMs).coerceIn(startFrac, 1f)
                val topDp = totalHeight * startFrac
                val heightDp = (totalHeight * (endFrac - startFrac)).coerceAtLeast(24.dp)
                val color = categoryMap[block.category]?.let { categoryColorFromHex(it.colorHex) } ?: colors.primary

                Box(
                    modifier = Modifier
                        .offset(x = labelColumnWidth, y = topDp)
                        .width(planWidth)
                        .height(heightDp)
                        .clip(RoundedCornerShape(PlannerRadius.badge))
                        .background(color.copy(alpha = 0.14f))
                        .semantics {
                            contentDescription = "계획 ${block.title}, ${timeFmt.format(Date(block.startMs))}부터 ${timeFmt.format(Date(block.endMs))}"
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            color = color.copy(alpha = 0.85f),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            )
                        )
                    }
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (colors.isDark) colors.textPrimary else color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            actualBlocks.forEach { block ->
                if (block.endMs <= windowStartMs) return@forEach
                val s = maxOf(block.startMs, windowStartMs)
                val startFrac = ((s - windowStartMs).toFloat() / windowSpanMs).coerceIn(0f, 1f)
                val endFrac = ((block.endMs - windowStartMs).toFloat() / windowSpanMs).coerceIn(startFrac, 1f)
                val topDp = totalHeight * startFrac
                val heightDp = (totalHeight * (endFrac - startFrac)).coerceAtLeast(26.dp)
                val color = categoryMap[block.category]?.let { categoryColorFromHex(it.colorHex) } ?: colors.primary
                val onBlockColor = if (color.luminance() > 0.55f) colors.onLightSurface else colors.white

                Box(
                    modifier = Modifier
                        .offset(x = actualStartX, y = topDp)
                        .width(actualWidth)
                        .height(heightDp)
                        .clip(RoundedCornerShape(PlannerRadius.badge))
                        .background(color.copy(alpha = 0.92f))
                        .clickable { block.entry?.let(onEntryClick) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    val label = buildString {
                        if (block.isSpillover) append("↪ ")
                        append(block.title)
                        append(" · ")
                        append(timeFmt.format(Date(block.startMs)))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = onBlockColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (blocks.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "시작·종료 시각이 있는 기록이나 시간 지정 계획이 표시됩니다.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}
