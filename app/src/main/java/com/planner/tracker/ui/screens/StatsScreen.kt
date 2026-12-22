package com.planner.tracker.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CategoryStat
import com.planner.tracker.data.DailyCategoryStat
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.HourStat
import com.planner.tracker.data.Entry
import com.planner.tracker.ui.components.EntryCard
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.CardBackground
import com.planner.tracker.ui.theme.TextPrimary
import com.planner.tracker.ui.theme.TextSecondary
import com.planner.tracker.ui.theme.categoryColorFromHex
import kotlin.math.cos
import kotlin.math.sin
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    categories: List<CategoryEntity>,
    currentYear: Int,
    currentMonth: Int,
    selectedDate: Long,
    dailyEntries: List<Entry>,
    monthlyStats: List<CategoryStat>,
    dailyStats: List<CategoryStat>,
    weeklyStats: List<CategoryStat>,
    weeklyDailyStats: List<DailyStat>,
    weeklyDailyCategoryStats: List<DailyCategoryStat>,
    monthlyDailyStats: List<DailyStat>,
    monthlyDailyCategoryMap: Map<Long, List<String>>,
    onMonthChange: (Int, Int) -> Unit,
    onDateSelected: (Long) -> Unit,
    onNavigateToGoals: () -> Unit,
    currentStreak: Int = 0,
    longestStreak: Int = 0,
    hourlyStats: List<HourStat> = emptyList(),
    onShareStatsCard: (String, Int, Int, String?) -> Unit = { _, _, _, _ -> },
    selectedEntry: Entry? = null,
    onSelectEntry: (Entry?) -> Unit = {},
    onUpdateEntry: (Entry) -> Unit = {},
    onDeleteEntry: (Entry) -> Unit = {},
    onRestoreEntry: (Entry) -> Unit = {},
    onRequestEdit: (Entry) -> Unit = {},
    onRequestDelete: (Entry) -> Unit = {},
    onOpenEntryOnMap: ((Entry) -> Unit)? = null
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var year by remember(currentYear) { mutableIntStateOf(currentYear) }
    var month by remember(currentMonth) { mutableIntStateOf(currentMonth) }
    var selectedDay by remember(selectedDate) { mutableLongStateOf(selectedDate) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedLocationFilter by remember(selectedDate) { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val tabs = listOf("일간", "주간", "월간")

    val categoryMap = remember(categories) { categories.associateBy { it.name } }

    val stats = when (selectedTab) {
        0 -> dailyStats
        1 -> weeklyStats
        else -> monthlyStats
    }

    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            // 스트릭 배지
            if (currentStreak > 0) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🔥", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${currentStreak}일 연속 기록 중!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF6B35)
                                )
                                if (longestStreak > currentStreak) {
                                    Text(
                                        text = "최장 기록: ${longestStreak}일",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (currentStreak >= longestStreak) {
                            Text("🏆 최고!", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFD700))
                        }
                    }
                }
            }
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> {
                    val cal = remember { Calendar.getInstance() }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { cal.timeInMillis = selectedDay; cal.add(Calendar.DAY_OF_MONTH, -1); selectedDay = cal.timeInMillis; onDateSelected(selectedDay) }) { Icon(Icons.Default.ChevronLeft, "이전 날", tint = MaterialTheme.colorScheme.onBackground) }
                        Text(text = SimpleDateFormat("yyyy년 M월 d일 (E)", Locale.KOREAN).format(Date(selectedDay)), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                        IconButton(onClick = { cal.timeInMillis = selectedDay; cal.add(Calendar.DAY_OF_MONTH, 1); selectedDay = cal.timeInMillis; onDateSelected(selectedDay) }) { Icon(Icons.Default.ChevronRight, "다음 날", tint = MaterialTheme.colorScheme.onBackground) }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (dailyEntries.isNotEmpty()) {
                        DailyClockView(entries = dailyEntries, categoryMap = categoryMap)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    if (hourlyStats.isNotEmpty()) {
                        HourlyBarChart(hourlyStats = hourlyStats)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
                1 -> {
                    val cal = remember { Calendar.getInstance() }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { cal.timeInMillis = selectedDay; cal.add(Calendar.WEEK_OF_YEAR, -1); selectedDay = cal.timeInMillis; onDateSelected(selectedDay) }) { Icon(Icons.Default.ChevronLeft, "이전 주", tint = MaterialTheme.colorScheme.onBackground) }
                        Text(
                            text = {
                                val (start, end) = com.planner.tracker.data.Repository.getWeekRange(selectedDay)
                                val fmt = SimpleDateFormat("M/d", Locale.KOREAN)
                                "${fmt.format(Date(start))} - ${fmt.format(Date(end))}"
                            }(),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        IconButton(onClick = { cal.timeInMillis = selectedDay; cal.add(Calendar.WEEK_OF_YEAR, 1); selectedDay = cal.timeInMillis; onDateSelected(selectedDay) }) { Icon(Icons.Default.ChevronRight, "다음 주", tint = MaterialTheme.colorScheme.onBackground) }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    ReportSummaryCard(
                        periodTitle = "주간",
                        stats = weeklyStats,
                        dailyStats = weeklyDailyStats,
                        categoryMap = categoryMap
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                2 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { month--; if (month < 1) { month = 12; year-- }; onMonthChange(year, month) }) { Icon(Icons.Default.ChevronLeft, "이전 달", tint = MaterialTheme.colorScheme.onBackground) }
                        Text(text = "${year}년 ${month}월", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                        IconButton(onClick = { month++; if (month > 12) { month = 1; year++ }; onMonthChange(year, month) }) { Icon(Icons.Default.ChevronRight, "다음 달", tint = MaterialTheme.colorScheme.onBackground) }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    MonthCalendar(
                        year = year,
                        month = month,
                        dailyCategoryMap = monthlyDailyCategoryMap,
                        categoryMap = categoryMap,
                        onDateClick = { millis ->
                            selectedDay = millis
                            onDateSelected(millis)
                            selectedTab = 0
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    if (monthlyDailyStats.isNotEmpty()) {
                        MonthlyCumulativeLineChart(
                            monthlyDailyStats = monthlyDailyStats,
                            currentYear = year,
                            currentMonth = month
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        HeatmapCalendar(monthlyDailyStats = monthlyDailyStats)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    ReportSummaryCard(
                        periodTitle = "월간",
                        stats = monthlyStats,
                        dailyStats = monthlyDailyStats,
                        categoryMap = categoryMap
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (stats.isEmpty()) {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📊", style = MaterialTheme.typography.displaySmall)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "통계 데이터가 없습니다", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "기록 탭에서 활동을 추가하면\n여기에 통계가 표시됩니다", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                val totalMinutes = stats.sumOf { it.totalMinutes }
                val totalCount = stats.sumOf { it.totalCount }

                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val summaryText = buildString {
                            if (totalMinutes > 0) {
                                append("총 ${totalMinutes}분 (${totalMinutes / 60}시간 ${totalMinutes % 60}분)")
                                if (totalCount > 0) append(" / ")
                            }
                            if (totalCount > 0) append("${totalCount}회")
                        }
                        Text(text = summaryText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(modifier = Modifier.height(16.dp))

                        if (totalMinutes > 0) {
                            val strokeWidth = 40f
                            Canvas(modifier = Modifier.size(200.dp)) {
                                val canvasSize = size
                                val padding = strokeWidth / 2f
                                var startAngle = -90f
                                stats.forEach { stat ->
                                    val sweepAngle = (stat.totalMinutes.toFloat() / totalMinutes) * 360f
                                    val catColor = categoryMap[stat.category]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                                    drawArc(color = catColor, startAngle = startAngle, sweepAngle = sweepAngle, useCenter = false, style = Stroke(width = strokeWidth, cap = StrokeCap.Butt), size = Size(canvasSize.width - strokeWidth, canvasSize.height - strokeWidth), topLeft = Offset(padding, padding))
                                    startAngle += sweepAngle
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        if (stats.size > 1 && totalMinutes > 0) {
                            Text(text = "카테고리별 비교", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            val maxVal = stats.maxOfOrNull { it.totalMinutes } ?: 1
                            stats.forEach { stat ->
                                val catInfo = categoryMap[stat.category]
                                val color = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
                                val displayName = catInfo?.displayName ?: stat.category
                                val barPct = stat.totalMinutes.toFloat() / maxVal
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = displayName, modifier = Modifier.width(64.dp), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.12f))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(barPct).clip(RoundedCornerShape(4.dp)).background(color))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = "${stat.totalMinutes}분", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(50.dp), textAlign = TextAlign.End)
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        stats.forEach { stat ->
                            val catInfo = categoryMap[stat.category]
                            val color = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
                            val displayName = catInfo?.displayName ?: stat.category
                            val valueText = buildString {
                                if (stat.totalMinutes > 0) append("${stat.totalMinutes}분")
                                if (stat.totalMinutes > 0 && stat.totalCount > 0) append(" / ")
                                if (stat.totalCount > 0) append("${stat.totalCount}회")
                            }
                            val pctText = if (totalMinutes > 0) String.format("%.1f%%", stat.totalMinutes.toFloat() / totalMinutes * 100) else ""
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = displayName, modifier = Modifier.width(80.dp), color = MaterialTheme.colorScheme.onBackground)
                                Text(text = valueText, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (pctText.isNotEmpty()) {
                                    Text(text = pctText, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, modifier = Modifier.width(60.dp), textAlign = TextAlign.End)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val dateStr = when (selectedTab) {
                                        0 -> SimpleDateFormat("yyyy년 M월 d일", Locale.KOREAN).format(Date(selectedDay))
                                        1 -> "주간 요약"
                                        else -> "${year}년 ${month}월 요약"
                                    }
                                    val topCatName = stats.maxByOrNull { it.totalMinutes }?.let {
                                        categoryMap[it.category]?.displayName ?: it.category
                                    }
                                    onShareStatsCard(dateStr, totalMinutes, currentStreak, topCatName)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("카드 공유")
                            }
                            OutlinedButton(
                                onClick = onNavigateToGoals,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("목표 확인 →")
                            }
                        }
                    }
                }

                if (selectedTab == 0 && dailyEntries.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = "상세 기록", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("메모, 카테고리, 장소 검색...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall
                            )
                            val distinctLocations = remember(dailyEntries) {
                                dailyEntries.mapNotNull { it.locationName?.takeIf { n -> n.isNotBlank() } }.distinct()
                            }
                            if (distinctLocations.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                androidx.compose.foundation.lazy.LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item {
                                        androidx.compose.material3.FilterChip(
                                            selected = selectedLocationFilter == null,
                                            onClick = { selectedLocationFilter = null },
                                            label = { Text("전체 장소", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    items(distinctLocations.size) { idx ->
                                        val loc = distinctLocations[idx]
                                        androidx.compose.material3.FilterChip(
                                            selected = selectedLocationFilter == loc,
                                            onClick = { selectedLocationFilter = if (selectedLocationFilter == loc) null else loc },
                                            label = { Text("📍 $loc", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            val filteredEntries = remember(dailyEntries, searchQuery, selectedLocationFilter) {
                                dailyEntries.filter { e ->
                                    val matchesLoc = selectedLocationFilter == null || e.locationName == selectedLocationFilter
                                    val matchesQuery = if (searchQuery.isBlank()) true else {
                                        val disp = categoryMap[e.category]?.displayName ?: e.category
                                        e.note.contains(searchQuery, ignoreCase = true) ||
                                            disp.contains(searchQuery, ignoreCase = true) ||
                                            (e.locationName?.contains(searchQuery, ignoreCase = true) == true)
                                    }
                                    matchesLoc && matchesQuery
                                }
                            }

                            if (filteredEntries.isEmpty()) {
                                Text(
                                    text = "검색 결과가 없습니다.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                filteredEntries.forEach { entry ->
                                    val isSelected = selectedEntry?.id == entry.id
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                                onDeleteEntry(entry)
                                                scope.launch {
                                                    val result = snackbarHostState.showSnackbar(
                                                        message = "삭제되었습니다",
                                                        actionLabel = "실행취소",
                                                        duration = androidx.compose.material3.SnackbarDuration.Short
                                                    )
                                                    if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                                        onRestoreEntry(entry)
                                                    }
                                                }
                                                true
                                            } else false
                                        }
                                    )
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        backgroundContent = {
                                            val color by animateColorAsState(
                                                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                                                label = "swipe_color"
                                            )
                                            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(color))
                                        },
                                        enableDismissFromStartToEnd = false,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        EntryCard(
                                            entry = entry,
                                            categoryInfo = categoryMap,
                                            isSelected = isSelected,
                                            onToggleSelect = {
                                                if (isSelected) onSelectEntry(null) else onSelectEntry(entry)
                                            },
                                            onEdit = { onRequestEdit(entry) },
                                            onDelete = { onRequestDelete(entry) },
                                            onLocationClick = onOpenEntryOnMap,
                                            onIncrement = if (entry.count > 0) {{ onUpdateEntry(entry.copy(count = entry.count + 1)) }} else null,
                                            onDecrement = if (entry.count > 0 && entry.count > 1) {{ onUpdateEntry(entry.copy(count = entry.count - 1)) }} else null,
                                            modifier = Modifier.clickable {
                                                if (isSelected) onSelectEntry(null) else onSelectEntry(entry)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (selectedTab == 1 && weeklyDailyCategoryStats.isNotEmpty()) {
                    val dayFormat = remember { SimpleDateFormat("E", Locale.KOREAN) }
                    val dailyTotals = remember(weeklyDailyStats) { weeklyDailyStats.associate { it.date to (it.totalMinutes + it.totalCount) } }
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(text = "일별 기록", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))
                            val grouped = remember(weeklyDailyCategoryStats) {
                                weeklyDailyCategoryStats.groupBy { it.date }.mapValues { (_, rows) ->
                                    rows.sortedBy { it.category }
                                }
                            }
                            grouped.forEach { (date, catStats) ->
                                val dayTotal = dailyTotals[date] ?: catStats.sumOf { it.totalMinutes + it.totalCount }
                                val dayName = dayFormat.format(Date(date))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedDay = date
                                            onDateSelected(date)
                                            selectedTab = 0
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = dayName, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.width(40.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(4.dp)).background(Accent.copy(alpha = 0.12f))) {
                                        if (dayTotal > 0) {
                                            Row(Modifier.fillMaxSize()) {
                                                catStats.forEach { stat ->
                                                    val barCatInfo = categoryMap[stat.category]
                                                    val barColor = if (barCatInfo != null) categoryColorFromHex(barCatInfo.colorHex) else Accent
                                                    val barValue = stat.totalMinutes + stat.totalCount
                                                    Box(
                                                        Modifier.fillMaxHeight().weight(barValue.toFloat() / dayTotal)
                                                            .background(barColor),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        val barLabel = buildString {
                                                            if (stat.totalMinutes >= 15) append("${stat.totalMinutes}분")
                                                            if (stat.totalMinutes >= 15 && stat.totalCount > 0) append(" ")
                                                            if (stat.totalCount >= 5) append("${stat.totalCount}회")
                                                        }
                                                        if (barLabel.isNotEmpty()) Text(barLabel, color = MaterialTheme.colorScheme.onBackground, fontSize = MaterialTheme.typography.labelSmall.fontSize, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val dayTotalText = buildString {
                                        val dayTotalMin = catStats.sumOf { it.totalMinutes }
                                        val dayTotalCount = catStats.sumOf { it.totalCount }
                                        if (dayTotalMin > 0) append("${dayTotalMin}분")
                                        if (dayTotalMin > 0 && dayTotalCount > 0) append(" ")
                                        if (dayTotalCount > 0) append("${dayTotalCount}회")
                                    }
                                    Text(text = dayTotalText, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(60.dp), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}
