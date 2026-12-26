package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planner.tracker.data.CategoryDurationStat
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.HourStat
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Reflection
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.InsightsUseCase
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.EntryCard
import com.planner.tracker.ui.components.EntryEditDialog
import com.planner.tracker.ui.components.SwipeToDeleteEntryRow
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.util.LocationResult
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val insightTabs = listOf("일간", "주간", "월간", "장소")

@Composable
fun InsightsScreen(
    selectedDate: Long,
    currentYear: Int,
    currentMonth: Int,
    categories: List<CategoryEntity>,
    activeCategories: List<CategoryEntity>,
    entriesForSelectedDate: List<Entry>,
    selectedDayPlanItems: List<PlanItem>,
    goals: List<Goal>,
    goalProgressMap: Map<Long, GoalProgress>,
    dailyStats: List<CategoryDurationStat>,
    weeklyStats: List<CategoryDurationStat>,
    monthlyStats: List<CategoryDurationStat>,
    weeklyDailyStats: List<DailyStat>,
    monthlyDailyStats: List<DailyStat>,
    monthlyDailyCategoryMap: Map<Long, List<String>> = emptyMap(),
    hourlyStats: List<HourStat>,
    currentWeeklyReflection: Reflection?,
    currentMonthlyReflection: Reflection?,
    gpsEntries: List<Entry>,
    locationState: LocationResult?,
    currentStreak: Int,
    insightsUseCase: InsightsUseCase,
    initialTabIndex: Int = 0,
    focusedMapEntryId: Long? = null,
    onConsumeFocusedMapEntry: () -> Unit = {},
    onSelectDate: (Long) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditEntry: (Entry) -> Unit,
    onAdjustEntryCount: ((Entry, Int) -> Unit)? = null,
    onDeleteEntryWithUndo: (Entry) -> Unit,
    onSaveReflection: (periodType: String, periodKey: String, rating: Int, wins: String, blockers: String, nextAction: String) -> Unit,
    onAdjustGoalTarget: (Goal, Int) -> Unit,
    onShareStatsCard: (dateText: String, totalMinutes: Int, streak: Int, topCategory: String?) -> Unit,
    onFetchLocation: () -> Unit,
    onStartRecordAtLocation: (Double, Double, String?) -> Unit
) {
    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    val goalMap = remember(goals) { goals.associateBy { it.id } }
    var tabIndex by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, 3)) }
    var mapFocusId by remember(focusedMapEntryId) { mutableStateOf(focusedMapEntryId) }
    var showCountMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedEntryId by remember { mutableStateOf<Long?>(null) }
    var editingEntry by remember { mutableStateOf<Entry?>(null) }

    LaunchedEffect(focusedMapEntryId) {
        if (focusedMapEntryId != null) {
            tabIndex = 3
            mapFocusId = focusedMapEntryId
        }
    }

    editingEntry?.let { entry ->
        EntryEditDialog(
            entry = entry,
            categories = activeCategories.ifEmpty { categories },
            goals = goals,
            onDismiss = { editingEntry = null },
            onConfirm = { updated -> onEditEntry(updated); editingEntry = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TabRow(selectedTabIndex = tabIndex, containerColor = MaterialTheme.colorScheme.surface) {
            insightTabs.forEachIndexed { idx, label ->
                Tab(
                    selected = tabIndex == idx,
                    onClick = { tabIndex = idx },
                    text = { Text(label, fontWeight = if (tabIndex == idx) FontWeight.Bold else FontWeight.Normal) }
                )
            }
        }

        when (tabIndex) {
            // ── 일간 ──
            0 -> {
                val dateFmt = remember { SimpleDateFormat("yyyy년 M월 d일 (E)", Locale.KOREA) }
                val dayStart = remember(selectedDate) { Repository.getDayRange(selectedDate).first }
                val timelineBlocks = remember(dayStart, entriesForSelectedDate, selectedDayPlanItems, categoryMap) {
                    val names = categoryMap.mapValues { it.value.displayName }
                    insightsUseCase.buildDailyTimelineBlocks(dayStart, entriesForSelectedDate, selectedDayPlanItems, names)
                }
                val summary = remember(selectedDayPlanItems, entriesForSelectedDate) {
                    insightsUseCase.summarizePlanVsActual(selectedDayPlanItems, entriesForSelectedDate)
                }
                val filteredEntries = remember(entriesForSelectedDate, searchQuery, categoryMap) {
                    val q = searchQuery.trim()
                    if (q.isEmpty()) entriesForSelectedDate
                    else entriesForSelectedDate.filter { e ->
                        val catName = categoryMap[e.category]?.displayName ?: e.category
                        catName.contains(q, true) || e.note.contains(q, true) || (e.locationName?.contains(q, true) == true)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                val prev = Calendar.getInstance().apply {
                                    timeInMillis = selectedDate
                                    add(Calendar.DAY_OF_MONTH, -1)
                                }.timeInMillis
                                onSelectDate(prev)
                            }) { Icon(Icons.Default.ChevronLeft, contentDescription = "이전 날") }
                            Text(dateFmt.format(Date(selectedDate)), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Row {
                                IconButton(onClick = {
                                    val next = Calendar.getInstance().apply {
                                        timeInMillis = selectedDate
                                        add(Calendar.DAY_OF_MONTH, 1)
                                    }.timeInMillis
                                    onSelectDate(next)
                                }) { Icon(Icons.Default.ChevronRight, contentDescription = "다음 날") }
                                IconButton(onClick = {
                                    val topCat = dailyStats.maxByOrNull { it.totalSeconds }?.let { categoryMap[it.category]?.displayName ?: it.category }
                                    onShareStatsCard(dateFmt.format(Date(selectedDate)), summary.actualTotalMinutes, currentStreak, topCat)
                                }) { Icon(Icons.Default.Share, contentDescription = "공유") }
                            }
                        }
                    }

                    // Plan vs Actual Summary
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("계획 대비 실행", fontWeight = FontWeight.Bold)
                                    Text(
                                        "${summary.completedPlans}/${summary.plannedCount} 완료",
                                        color = Accent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                Text(
                                    "실제 ${TimeUtils.formatDurationSeconds(summary.actualTotalSeconds)} / 계획 ${TimeUtils.formatDurationMinutes(summary.plannedTotalMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (summary.plannedCount > 0) {
                                    LinearProgressIndicator(
                                        progress = { summary.completionRatio },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                        color = Accent,
                                        trackColor = MaterialTheme.colorScheme.surface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        DailyClockView(
                            dayStartMs = dayStart,
                            blocks = timelineBlocks,
                            categoryMap = categoryMap,
                            onEntryClick = { editingEntry = it }
                        )
                    }

                    item { HourlyBarChart(hourlyStats = hourlyStats) }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("기록·메모·장소 검색") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "검색어 지우기")
                                    }
                                }
                            } else null,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    if (filteredEntries.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    if (searchQuery.isBlank()) "이 날짜에 기록이 없습니다."
                                    else "'$searchQuery' 검색 결과가 없습니다.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(filteredEntries, key = { it.id }) { entry ->
                            val isSpillover = entry.date < dayStart && entry.endTime > dayStart
                            SwipeToDeleteEntryRow(onDelete = { onDeleteEntryWithUndo(entry) }) {
                                EntryCard(
                                    entry = entry,
                                    categoryInfo = categoryMap,
                                    isSelected = expandedEntryId == entry.id,
                                    isSpillover = isSpillover,
                                    goalTitle = entry.goalId?.let { goalMap[it]?.displayTitle },
                                    onToggleSelect = { expandedEntryId = if (expandedEntryId == entry.id) null else entry.id },
                                    onEdit = { editingEntry = entry },
                                    onDelete = { onDeleteEntryWithUndo(entry) },
                                    onIncrement = if (onAdjustEntryCount != null) { { onAdjustEntryCount(entry, 1) } } else null,
                                    onDecrement = if (onAdjustEntryCount != null) { { onAdjustEntryCount(entry, -1) } } else null,
                                    onLocationClick = { target ->
                                        mapFocusId = target.id
                                        tabIndex = 3
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ── 주간 ──
            1 -> {
                val weekKey = remember(selectedDate) { TimeUtils.periodKeyFor("WEEKLY", selectedDate) }
                val missedWeeklyGoals = remember(goals, goalProgressMap) {
                    goals.filter { it.periodType == "WEEKLY" && !it.effectiveCompleted && goalProgressMap[it.id]?.isAchieved == false }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                val prev = Calendar.getInstance().apply {
                                    timeInMillis = selectedDate
                                    add(Calendar.DAY_OF_MONTH, -7)
                                }.timeInMillis
                                onSelectDate(prev)
                            }) { Icon(Icons.Default.ChevronLeft, contentDescription = "이전 주") }
                            Text(weekKey, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = {
                                val next = Calendar.getInstance().apply {
                                    timeInMillis = selectedDate
                                    add(Calendar.DAY_OF_MONTH, 7)
                                }.timeInMillis
                                onSelectDate(next)
                            }) { Icon(Icons.Default.ChevronRight, contentDescription = "다음 주") }
                        }
                    }

                    item { MetricModeToggle(showCountMode = showCountMode, onChange = { showCountMode = it }) }

                    item {
                        ReportSummaryCard(
                            periodTitle = "주간",
                            stats = weeklyStats,
                            dailyStats = weeklyDailyStats,
                            categoryMap = categoryMap,
                            showCountMode = showCountMode
                        )
                    }

                    item {
                        CategoryBreakdownCard(
                            stats = weeklyStats,
                            categoryMap = categoryMap,
                            showCountMode = showCountMode
                        )
                    }

                    item {
                        ReflectionCard(
                            title = "주간 회고 ($weekKey)",
                            periodKey = "WEEKLY:$weekKey",
                            existing = currentWeeklyReflection,
                            missedGoals = missedWeeklyGoals,
                            onSave = { rating, wins, blockers, nextAction ->
                                onSaveReflection("WEEKLY", weekKey, rating, wins, blockers, nextAction)
                            },
                            onAdjustGoalTarget = onAdjustGoalTarget
                        )
                    }
                }
            }

            // ── 월간 ──
            2 -> {
                val monthKey = String.format(Locale.ROOT, "%04d-%02d", currentYear, currentMonth)
                val missedMonthlyGoals = remember(goals, goalProgressMap) {
                    goals.filter { it.periodType == "MONTHLY" && !it.effectiveCompleted && goalProgressMap[it.id]?.isAchieved == false }
                }
                val dotMap = remember(monthlyDailyCategoryMap, gpsEntries, currentYear, currentMonth) {
                    if (monthlyDailyCategoryMap.isNotEmpty()) {
                        monthlyDailyCategoryMap.entries.associate { (date, cats) ->
                            Repository.getDayRange(date).first to cats
                        }
                    } else {
                        val range = Repository.getMonthRange(currentYear, currentMonth)
                        gpsEntries.filter { it.date in range.first..range.second }
                            .groupBy { Repository.getDayRange(it.date).first }
                            .mapValues { (_, list) -> list.map { it.category }.distinct() }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPrevMonth) { Icon(Icons.Default.ChevronLeft, contentDescription = "이전 달") }
                            Text("${currentYear}년 ${currentMonth}월", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = onNextMonth) { Icon(Icons.Default.ChevronRight, contentDescription = "다음 달") }
                        }
                    }

                    item { MetricModeToggle(showCountMode = showCountMode, onChange = { showCountMode = it }) }

                    item {
                        MonthCalendar(
                            year = currentYear,
                            month = currentMonth,
                            dailyCategoryMap = dotMap,
                            categoryMap = categoryMap,
                            onDateClick = { clickedMs ->
                                onSelectDate(clickedMs)
                                tabIndex = 0
                            }
                        )
                    }

                    item {
                        HeatmapCalendar(
                            year = currentYear,
                            month = currentMonth,
                            monthlyDailyStats = monthlyDailyStats,
                            showCountMode = showCountMode,
                            onDateClick = { clickedMs ->
                                onSelectDate(clickedMs)
                                tabIndex = 0
                            }
                        )
                    }

                    item {
                        MonthlyCumulativeLineChart(
                            monthlyDailyStats = monthlyDailyStats,
                            currentYear = currentYear,
                            currentMonth = currentMonth
                        )
                    }

                    item {
                        ReportSummaryCard(
                            periodTitle = "월간",
                            stats = monthlyStats,
                            dailyStats = monthlyDailyStats,
                            categoryMap = categoryMap,
                            showCountMode = showCountMode
                        )
                    }

                    item {
                        ReflectionCard(
                            title = "월간 회고 ($monthKey)",
                            periodKey = "MONTHLY:$monthKey",
                            existing = currentMonthlyReflection,
                            missedGoals = missedMonthlyGoals,
                            onSave = { rating, wins, blockers, nextAction ->
                                onSaveReflection("MONTHLY", monthKey, rating, wins, blockers, nextAction)
                            },
                            onAdjustGoalTarget = onAdjustGoalTarget
                        )
                    }
                }
            }

            // ── 장소 (Integrated MapScreen) ──
            else -> {
                MapScreen(
                    gpsEntries = gpsEntries,
                    categories = categories,
                    locationState = locationState,
                    onFetchLocation = onFetchLocation,
                    focusedEntryId = mapFocusId,
                    onConsumeFocusedEntry = {
                        mapFocusId = null
                        onConsumeFocusedMapEntry()
                    },
                    onStartRecordAtLocation = onStartRecordAtLocation
                )
            }
        }
    }
}

@Composable
private fun MetricModeToggle(showCountMode: Boolean, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !showCountMode, onClick = { onChange(false) }, label = { Text("시간 기준") })
        FilterChip(selected = showCountMode, onClick = { onChange(true) }, label = { Text("횟수 기준") })
    }
}

@Composable
private fun CategoryBreakdownCard(
    stats: List<CategoryDurationStat>,
    categoryMap: Map<String, CategoryEntity>,
    showCountMode: Boolean
) {
    val filtered = remember(stats, showCountMode) {
        if (showCountMode) stats.filter { it.totalCount > 0 }.sortedByDescending { it.totalCount }
        else stats.filter { it.totalSeconds > 0 }.sortedByDescending { it.totalSeconds }
    }
    if (filtered.isEmpty()) return
    val totalVal = filtered.sumOf { if (showCountMode) it.totalCount else it.totalSeconds }.coerceAtLeast(1)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (showCountMode) "카테고리별 횟수" else "카테고리별 시간", fontWeight = FontWeight.Bold)
            filtered.forEach { stat ->
                val cat = categoryMap[stat.category]
                val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent
                val v = if (showCountMode) stat.totalCount else stat.totalSeconds
                val ratio = (v.toFloat() / totalVal).coerceIn(0f, 1f)
                val label = if (showCountMode) "${stat.totalCount}회" else TimeUtils.formatDurationSeconds(stat.totalSeconds)
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat?.displayName ?: stat.category, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        Text("$label (${(ratio * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }
    }
}

@Composable
private fun ReflectionCard(
    title: String,
    periodKey: String,
    existing: Reflection?,
    missedGoals: List<Goal>,
    onSave: (rating: Int, wins: String, blockers: String, nextAction: String) -> Unit,
    onAdjustGoalTarget: (Goal, Int) -> Unit
) {
    var rating by remember(periodKey, existing?.id, existing?.updatedAt) { mutableIntStateOf(existing?.rating ?: 3) }
    var wins by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.wins.orEmpty()) }
    var blockers by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.blockers.orEmpty()) }
    var nextAction by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.nextAction.orEmpty()) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("✍️ $title", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("만족도:", style = MaterialTheme.typography.bodySmall)
                (1..5).forEach { score ->
                    FilterChip(
                        selected = rating == score,
                        onClick = { rating = score },
                        label = { Text("$score") }
                    )
                }
            }
            OutlinedTextField(value = wins, onValueChange = { wins = it }, label = { Text("잘한 점") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(value = blockers, onValueChange = { blockers = it }, label = { Text("아쉬웠던 점 / 방해 요인") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(value = nextAction, onValueChange = { nextAction = it }, label = { Text("다음 주기 실천 한 가지") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

            if (missedGoals.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("미달 목표 난이도 조정 제안 (-15%)", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFB74D), fontWeight = FontWeight.Bold)
                missedGoals.take(3).forEach { goal ->
                    val currentTarget = if (goal.targetMinutes > 0) goal.targetMinutes else goal.targetCount
                    val suggested = ((currentTarget * 0.85).toInt()).coerceAtLeast(1)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val unit = if (goal.targetMinutes > 0) "분" else "회"
                        Text("${goal.displayTitle.ifBlank { goal.category }}: ${currentTarget}$unit → ${suggested}$unit", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { onAdjustGoalTarget(goal, suggested) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("적용", fontSize = 11.sp)
                        }
                    }
                }
            }

            Button(
                onClick = { onSave(rating, wins, blockers, nextAction) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("회고 저장", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
