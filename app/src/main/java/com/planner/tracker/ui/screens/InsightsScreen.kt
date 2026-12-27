package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.planner.tracker.ui.components.design.EmptyStateView
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.screens.insights.ReflectionCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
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
    val colors = PlannerTheme.colors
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
            .background(colors.canvas)
    ) {
        SegmentedPillBar(
            items = insightTabs,
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            modifier = Modifier.padding(
                start = PlannerSpacing.screenHorizontal,
                end = PlannerSpacing.screenHorizontal,
                top = 12.dp,
                bottom = 8.dp
            )
        )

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
                    contentPadding = PaddingValues(start = PlannerSpacing.screenHorizontal, end = PlannerSpacing.screenHorizontal, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val prev = Calendar.getInstance().apply {
                                        timeInMillis = selectedDate; add(Calendar.DAY_OF_MONTH, -1)
                                    }.timeInMillis
                                    onSelectDate(prev)
                                },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "이전 날") }
                            Text(dateFmt.format(Date(selectedDate)), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium.tabular())
                            Row {
                                IconButton(
                                    onClick = {
                                        val next = Calendar.getInstance().apply {
                                            timeInMillis = selectedDate; add(Calendar.DAY_OF_MONTH, 1)
                                        }.timeInMillis
                                        onSelectDate(next)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) { Icon(Icons.Rounded.ChevronRight, contentDescription = "다음 날") }
                                IconButton(
                                    onClick = {
                                        val topCat = dailyStats.maxByOrNull { it.totalSeconds }?.let { categoryMap[it.category]?.displayName ?: it.category }
                                        onShareStatsCard(dateFmt.format(Date(selectedDate)), summary.actualTotalMinutes, currentStreak, topCat)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) { Icon(Icons.Rounded.Share, contentDescription = "공유", tint = colors.primary) }
                            }
                        }
                    }

                    item {
                        PlannerCard(contentPadding = PaddingValues(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("계획 대비 실행", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text(
                                    "${summary.completedPlans}/${summary.plannedCount} 완료",
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge.tabular()
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "실제 ${TimeUtils.formatDurationSeconds(summary.actualTotalSeconds)} / 계획 ${TimeUtils.formatDurationMinutes(summary.plannedTotalMinutes)}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.textSecondary
                            )
                            if (summary.plannedCount > 0) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { summary.completionRatio },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(PlannerRadius.pill)),
                                    color = colors.primary,
                                    trackColor = colors.cardElevated
                                )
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
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "검색어 지우기")
                                    }
                                }
                            } else null,
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    if (filteredEntries.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.SearchOff,
                                title = if (searchQuery.isBlank()) "이 날짜에 기록이 없습니다" else "'$searchQuery' 검색 결과가 없습니다",
                                subtitle = if (searchQuery.isBlank()) "다른 날짜를 선택하거나 오늘 탭에서 기록해 보세요." else "검색어를 지우거나 다른 키워드로 시도하세요."
                            )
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
                    contentPadding = PaddingValues(start = PlannerSpacing.screenHorizontal, end = PlannerSpacing.screenHorizontal, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val prev = Calendar.getInstance().apply {
                                        timeInMillis = selectedDate; add(Calendar.DAY_OF_MONTH, -7)
                                    }.timeInMillis
                                    onSelectDate(prev)
                                },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "이전 주") }
                            Text(weekKey, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium.tabular())
                            IconButton(
                                onClick = {
                                    val next = Calendar.getInstance().apply {
                                        timeInMillis = selectedDate; add(Calendar.DAY_OF_MONTH, 7)
                                    }.timeInMillis
                                    onSelectDate(next)
                                },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Rounded.ChevronRight, contentDescription = "다음 주") }
                        }
                    }

                    item {
                        SegmentedPillBar(
                            items = listOf("시간 기준", "횟수 기준"),
                            selectedIndex = if (showCountMode) 1 else 0,
                            onSelect = { showCountMode = it == 1 }
                        )
                    }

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
                    contentPadding = PaddingValues(start = PlannerSpacing.screenHorizontal, end = PlannerSpacing.screenHorizontal, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPrevMonth, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "이전 달")
                            }
                            Text("${currentYear}년 ${currentMonth}월", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium.tabular())
                            IconButton(onClick = onNextMonth, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "다음 달")
                            }
                        }
                    }

                    item {
                        SegmentedPillBar(
                            items = listOf("시간 기준", "횟수 기준"),
                            selectedIndex = if (showCountMode) 1 else 0,
                            onSelect = { showCountMode = it == 1 }
                        )
                    }

                    item {
                        MonthCalendar(
                            year = currentYear,
                            month = currentMonth,
                            dailyCategoryMap = dotMap,
                            categoryMap = categoryMap,
                            selectedDateMs = selectedDate,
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
                            currentMonth = currentMonth,
                            showCountMode = showCountMode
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

            // ── 장소 ──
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
private fun CategoryBreakdownCard(
    stats: List<CategoryDurationStat>,
    categoryMap: Map<String, CategoryEntity>,
    showCountMode: Boolean
) {
    val colors = PlannerTheme.colors
    val filtered = remember(stats, showCountMode) {
        if (showCountMode) stats.filter { it.totalCount > 0 }.sortedByDescending { it.totalCount }
        else stats.filter { it.totalSeconds > 0 }.sortedByDescending { it.totalSeconds }
    }
    if (filtered.isEmpty()) return
    val totalVal = filtered.sumOf { if (showCountMode) it.totalCount else it.totalSeconds }.coerceAtLeast(1)

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            text = if (showCountMode) "카테고리별 횟수" else "카테고리별 시간",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            filtered.forEach { stat ->
                val cat = categoryMap[stat.category]
                val barColor = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
                val v = if (showCountMode) stat.totalCount else stat.totalSeconds
                val ratio = (v.toFloat() / totalVal).coerceIn(0f, 1f)
                val label = if (showCountMode) "${stat.totalCount}회" else TimeUtils.formatDurationSeconds(stat.totalSeconds)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat?.displayName ?: stat.category, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        Text("$label (${(ratio * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall.tabular(), color = colors.textSecondary)
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(PlannerRadius.pill)),
                        color = barColor,
                        trackColor = colors.cardElevated
                    )
                }
            }
        }
    }
}
