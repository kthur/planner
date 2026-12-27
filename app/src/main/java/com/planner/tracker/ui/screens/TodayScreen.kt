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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Repository
import com.planner.tracker.data.Template
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.ui.components.EntryCard
import com.planner.tracker.ui.components.EntryEditDialog
import com.planner.tracker.ui.components.SwipeToDeleteEntryRow
import com.planner.tracker.ui.components.design.EmptyStateView
import com.planner.tracker.ui.components.design.SectionHeader
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.screens.today.AddPlanItemSheet
import com.planner.tracker.ui.screens.today.CarryOverBanner
import com.planner.tracker.ui.screens.today.TodayEmptyPlanCard
import com.planner.tracker.ui.screens.today.TodayHeroCard
import com.planner.tracker.ui.screens.today.TodayPlanRow
import com.planner.tracker.ui.screens.today.TodayRoutineStrip
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(
    todayDayStart: Long,
    categories: List<CategoryEntity>,
    activeCategories: List<CategoryEntity>,
    todayEntries: List<Entry>,
    todayPlanItems: List<PlanItem>,
    carryOverPlanItems: List<PlanItem>,
    suggestedGoals: List<Goal>,
    goals: List<Goal>,
    goalProgressMap: Map<Long, GoalProgress>,
    todayGoalPercentOverride: Int? = null,
    templates: List<Template>,
    currentStreak: Int,
    onStartTimerForPlan: (PlanItem) -> Unit,
    onQuickCountForPlan: (PlanItem) -> Unit,
    onTogglePlanDone: (PlanItem) -> Unit,
    onCarryOverPlan: (PlanItem) -> Unit,
    onSkipPlan: (PlanItem) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onAddPlanItem: (
        category: String,
        title: String,
        plannedMinutes: Int,
        plannedCount: Int,
        goalId: Long?,
        scheduledStartTime: Long?,
        scheduledEndTime: Long?
    ) -> Unit,
    onUpdatePlanItem: (PlanItem) -> Unit,
    onAddGoalToTodayPlan: (Goal) -> Unit,
    onQuickSaveTemplate: (Template) -> Unit,
    onStartTimerTemplate: (Template) -> Unit,
    onEditEntry: (Entry) -> Unit,
    onAdjustEntryCount: ((Entry, Int) -> Unit)? = null,
    onDeleteEntryWithUndo: (Entry) -> Unit,
    onLocationClick: (Entry) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenQuickRecord: () -> Unit,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null
) {
    val colors = PlannerTheme.colors
    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    val goalMap = remember(goals) { goals.associateBy { it.id } }
    val dateFmt = remember { SimpleDateFormat("M월 d일 EEEE", Locale.KOREA) }
    val todayEnd = remember(todayDayStart) { Repository.getDayRange(todayDayStart).second }

    var expandedEntryId by remember { mutableStateOf<Long?>(null) }
    var editingEntry by remember { mutableStateOf<Entry?>(null) }
    var showAddPlanSheet by remember { mutableStateOf(false) }
    var editingPlanItem by remember { mutableStateOf<PlanItem?>(null) }
    var pendingDeletePlanId by remember { mutableStateOf<Long?>(null) }
    var showAllCarryOver by remember { mutableStateOf(false) }

    pendingDeletePlanId?.let { planId ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlanId = null },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("계획 삭제") },
            text = { Text("이 계획을 오늘 목록에서 삭제할까요? 연결된 기록은 삭제되지 않습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlan(planId)
                    pendingDeletePlanId = null
                }) { Text("삭제", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingDeletePlanId = null }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    val todaySeconds = remember(todayEntries, todayDayStart, todayEnd) {
        todayEntries.sumOf { entry ->
            if (entry.startTime > 0L && entry.endTime > entry.startTime) {
                if (entry.startTime < todayDayStart || entry.endTime > todayEnd) {
                    val clipStart = maxOf(entry.startTime, todayDayStart)
                    val clipEnd = minOf(entry.endTime, todayEnd)
                    ((clipEnd - clipStart) / 1000L).coerceAtLeast(0L).toInt()
                } else {
                    entry.effectiveDurationSeconds
                }
            } else if (entry.date in todayDayStart..todayEnd) {
                entry.effectiveDurationSeconds
            } else 0
        }
    }
    val todayGoalPercent = remember(goalProgressMap, todayGoalPercentOverride) {
        todayGoalPercentOverride ?: if (goalProgressMap.isEmpty()) 0
        else (goalProgressMap.values.map { it.progressRatio.coerceIn(0f, 1f) }.average() * 100).toInt()
    }

    editingEntry?.let { entry ->
        EntryEditDialog(
            entry = entry,
            categories = activeCategories.ifEmpty { categories },
            goals = goals,
            onDismiss = { editingEntry = null },
            onConfirm = { updated ->
                onEditEntry(updated)
                editingEntry = null
            }
        )
    }

    if (showAddPlanSheet || editingPlanItem != null) {
        AddPlanItemSheet(
            baseDateMs = todayDayStart,
            existing = editingPlanItem,
            categories = activeCategories.ifEmpty { categories },
            goals = goals.filter { it.status == "ACTIVE" },
            onAddCategory = onAddCategory,
            onDismiss = {
                showAddPlanSheet = false
                editingPlanItem = null
            },
            onConfirm = { cat, title, min, cnt, gId, startMs, endMs ->
                val target = editingPlanItem
                if (target != null) {
                    onUpdatePlanItem(
                        target.copy(
                            category = cat,
                            title = title,
                            plannedMinutes = min,
                            plannedCount = cnt,
                            goalId = gId,
                            scheduledStartTime = startMs,
                            scheduledEndTime = endMs
                        )
                    )
                } else {
                    onAddPlanItem(cat, title, min, cnt, gId, startMs, endMs)
                }
                showAddPlanSheet = false
                editingPlanItem = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Refined Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = PlannerSpacing.screenHorizontal, end = 8.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = dateFmt.format(Date(todayDayStart)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "오늘",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentStreak > 0) {
                    StatusBadge(
                        label = "${currentStreak}일 연속",
                        tint = colors.warning,
                        icon = Icons.Rounded.LocalFireDepartment,
                        useTabularNumbers = true
                    )
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "설정", tint = colors.textSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PlannerSpacing.screenHorizontal,
                end = PlannerSpacing.screenHorizontal,
                top = 8.dp,
                bottom = 148.dp // Space for floating GlobalMiniTimerBar + Squircle FAB
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero") {
                TodayHeroCard(
                    todaySeconds = todaySeconds,
                    goalPercent = todayGoalPercent,
                    completedPlans = todayPlanItems.count { it.status == "DONE" },
                    totalPlans = todayPlanItems.size,
                    onOpenGoals = onOpenGoals
                )
            }

            if (carryOverPlanItems.isNotEmpty()) {
                item(key = "carry_over") {
                    CarryOverBanner(
                        items = carryOverPlanItems,
                        showAll = showAllCarryOver,
                        onToggleShowAll = { showAllCarryOver = !showAllCarryOver },
                        onCarryOver = onCarryOverPlan,
                        onSkip = onSkipPlan
                    )
                }
            }

            item(key = "plan_header") {
                SectionHeader(
                    title = "오늘의 계획",
                    countText = "${todayPlanItems.count { it.status == "DONE" }}/${todayPlanItems.size}",
                    actionLabel = "추가",
                    actionIcon = Icons.Rounded.Add,
                    onActionClick = { showAddPlanSheet = true },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (todayPlanItems.isEmpty()) {
                item(key = "plan_empty") {
                    TodayEmptyPlanCard(
                        suggestedGoals = suggestedGoals,
                        onAddGoalToPlan = onAddGoalToTodayPlan
                    )
                }
            } else {
                items(todayPlanItems, key = { "plan_${it.id}" }) { plan ->
                    TodayPlanRow(
                        plan = plan,
                        category = categoryMap[plan.category],
                        onToggleDone = { onTogglePlanDone(plan) },
                        onStartTimer = { onStartTimerForPlan(plan) },
                        onQuickCount = { onQuickCountForPlan(plan) },
                        onEdit = { editingPlanItem = plan },
                        onDelete = { pendingDeletePlanId = plan.id }
                    )
                }
            }

            if (templates.isNotEmpty()) {
                item(key = "routines") {
                    Box(modifier = Modifier.padding(top = 8.dp)) {
                        TodayRoutineStrip(
                            templates = templates,
                            categoryMap = categoryMap,
                            onQuickSave = onQuickSaveTemplate,
                            onStartTimer = onStartTimerTemplate
                        )
                    }
                }
            }

            item(key = "entries_header") {
                SectionHeader(
                    title = "오늘의 타임라인",
                    countText = "${todayEntries.size}건",
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (todayEntries.isEmpty()) {
                item(key = "entries_empty") {
                    EmptyStateView(
                        icon = Icons.Rounded.Timelapse,
                        title = "아직 오늘 기록이 없습니다",
                        subtitle = "오른쪽 아래 + 버튼으로 집중 타이머나 빠른 기록을 시작해 보세요.",
                        actionLabel = "기록 시작하기",
                        onActionClick = onOpenQuickRecord
                    )
                }
            } else {
                items(todayEntries, key = { "entry_${it.id}" }) { entry ->
                    val isSpillover = entry.date < todayDayStart && entry.endTime > todayDayStart
                    SwipeToDeleteEntryRow(onDelete = { onDeleteEntryWithUndo(entry) }) {
                        EntryCard(
                            entry = entry,
                            categoryInfo = categoryMap,
                            isSelected = expandedEntryId == entry.id,
                            isSpillover = isSpillover,
                            goalTitle = entry.goalId?.let { goalMap[it]?.displayTitle },
                            onToggleSelect = {
                                expandedEntryId = if (expandedEntryId == entry.id) null else entry.id
                            },
                            onEdit = { editingEntry = entry },
                            onDelete = { onDeleteEntryWithUndo(entry) },
                            onIncrement = if (onAdjustEntryCount != null) { { onAdjustEntryCount(entry, 1) } } else null,
                            onDecrement = if (onAdjustEntryCount != null) { { onAdjustEntryCount(entry, -1) } } else null,
                            onLocationClick = onLocationClick
                        )
                    }
                }
            }
        }
    }
}
