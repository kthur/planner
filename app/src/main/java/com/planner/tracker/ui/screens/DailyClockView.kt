package com.planner.tracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimelineBlock
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.DarkNavy
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 24-hour vertical timeline displaying scheduled plan blocks (dashed) vs actual entries (solid),
 * with non-overlapping responsive 2-column geometry for phones and tablets.
 */
@Composable
fun DailyClockView(
    dayStartMs: Long,
    blocks: List<TimelineBlock>,
    categoryMap: Map<String, CategoryEntity>,
    onEntryClick: (Entry) -> Unit = {}
) {
    val hourHeight: Dp = 36.dp
    val labelColumnWidth: Dp = 46.dp
    val dayRange = remember(dayStartMs) { Repository.getDayRange(dayStartMs) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val planBlocks = remember(blocks) { blocks.filter { it.isPlan } }
    val actualBlocks = remember(blocks) { blocks.filter { !it.isPlan } }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("24시간 타임라인", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("점선: 계획  ·  실선: 실제", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))

            val totalHeight = hourHeight * 24
            val gridLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                val laneTotalWidth = (maxWidth - labelColumnWidth - 4.dp).coerceAtLeast(80.dp)
                val hasPlans = planBlocks.isNotEmpty()
                val laneGap = 4.dp
                val planWidth = if (hasPlans) (laneTotalWidth - laneGap) / 2f else 0.dp
                val actualStartX = if (hasPlans) labelColumnWidth + planWidth + laneGap else labelColumnWidth
                val actualWidth = if (hasPlans) (laneTotalWidth - laneGap) / 2f else laneTotalWidth

                // Background hour lines
                Canvas(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                    val pxPerHour = size.height / 24f
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (h in 0..24) {
                        val y = h * pxPerHour
                        drawLine(
                            color = gridLineColor,
                            start = Offset(44.dp.toPx(), y),
                            end = Offset(size.width, y),
                            strokeWidth = if (h % 6 == 0) 2f else 1f,
                            pathEffect = if (h % 6 == 0) null else dash
                        )
                    }
                }

                // Hour labels
                for (h in 0..23) {
                    Text(
                        text = String.format(Locale.ROOT, "%02d:00", h),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (h % 3 == 0) 0.9f else 0.45f),
                        modifier = Modifier.offset(y = hourHeight * h - 6.dp)
                    )
                }

                val daySpanMs = (dayRange.second - dayRange.first).coerceAtLeast(1L).toFloat()

                // Plan blocks (left lane, real dashed border)
                planBlocks.forEach { block ->
                    val startFrac = ((block.startMs - dayRange.first).toFloat() / daySpanMs).coerceIn(0f, 1f)
                    val endFrac = ((block.endMs - dayRange.first).toFloat() / daySpanMs).coerceIn(startFrac, 1f)
                    val topDp = totalHeight * startFrac
                    val heightDp = (totalHeight * (endFrac - startFrac)).coerceAtLeast(22.dp)
                    val color = categoryMap[block.category]?.let { categoryColorFromHex(it.colorHex) } ?: Accent

                    Box(
                        modifier = Modifier
                            .offset(x = labelColumnWidth, y = topDp)
                            .width(planWidth)
                            .height(heightDp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color.copy(alpha = 0.14f))
                            .semantics {
                                contentDescription = "계획 ${block.title}, ${timeFmt.format(Date(block.startMs))}부터 ${timeFmt.format(Date(block.endMs))}"
                            }
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = color.copy(alpha = 0.8f),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(
                                    width = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                )
                            )
                        }
                        Text(
                            text = "계획 · ${block.title}",
                            fontSize = 10.sp,
                            color = color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                // Actual blocks (right lane, solid fill with contrast-aware text)
                actualBlocks.forEach { block ->
                    val startFrac = ((block.startMs - dayRange.first).toFloat() / daySpanMs).coerceIn(0f, 1f)
                    val endFrac = ((block.endMs - dayRange.first).toFloat() / daySpanMs).coerceIn(startFrac, 1f)
                    val topDp = totalHeight * startFrac
                    val heightDp = (totalHeight * (endFrac - startFrac)).coerceAtLeast(24.dp)
                    val color = categoryMap[block.category]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                    val onBlockColor = if (color.luminance() > 0.5f) DarkNavy else Color.White

                    Box(
                        modifier = Modifier
                            .offset(x = actualStartX, y = topDp)
                            .width(actualWidth)
                            .height(heightDp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(color.copy(alpha = 0.9f))
                            .clickable { block.entry?.let(onEntryClick) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        val label = buildString {
                            if (block.isSpillover) append("↪ ")
                            append(block.title)
                            append(" (${timeFmt.format(Date(block.startMs))})")
                        }
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = onBlockColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (blocks.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "시작/종료 시각이 있는 기록이나 시간 지정 계획이 표시됩니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
