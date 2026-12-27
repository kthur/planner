package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.PaceStatus
import com.planner.tracker.ui.components.design.EmptyStateView
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.screens.goals.ArchivedGoalsSheet
import com.planner.tracker.ui.screens.goals.GoalFormSheet
import com.planner.tracker.ui.screens.goals.GoalItemCard
import com.planner.tracker.ui.screens.goals.GoalsSummaryCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular

private val periodFilters = listOf(
    "ALL" to "전체",
    "DAILY" to "일간",
    "WEEKLY" to "주간",
    "MONTHLY" to "월간",
    "CUSTOM" to "기한"
)

@Composable
fun GoalsScreen(
    currentYear: Int,
    currentMonth: Int,
    goals: List<Goal>,
    archivedGoals: List<Goal> = emptyList(),
    goalProgressMap: Map<Long, GoalProgress>,
    categories: List<CategoryEntity>,
    activeCategories: List<CategoryEntity>,
    isInGroup: Boolean,
    focusedGoalId: Long? = null,
    onConsumeFocusedGoal: () -> Unit = {},
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveGoal: (
        existing: Goal?,
        category: String,
        title: String,
        periodType: String,
        targetMinutes: Int,
        targetCount: Int,
        deadline: Long,
        autoComplete: Boolean,
        customStartDate: Long,
        customEndDate: Long
    ) -> Unit,
    onToggleComplete: (Goal) -> Unit,
    onArchiveGoal: (Long) -> Unit,
    onRestoreGoal: (Long) -> Unit = {},
    onDuplicateGoalNextMonth: (Goal) -> Unit = {},
    onDeleteGoal: (Long) -> Unit,
    onAddGoalToTodayPlan: (Goal) -> Unit,
    onStartTimerForGoal: (Goal) -> Unit,
    onQuickIncrementCount: (Goal) -> Unit,
    onShareGoalToGroup: (Goal) -> Unit,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null
) {
    val colors = PlannerTheme.colors
    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showForm by remember { mutableStateOf(false) }
    var showArchiveSheet by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Goal?>(null) }
    var pendingArchiveGoalId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteGoalId by remember { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()

    val filteredGoals = remember(goals, selectedFilter, statusFilter, goalProgressMap) {
        goals.filter { g ->
            val periodOk = selectedFilter == "ALL" || g.periodType == selectedFilter
            val progress = goalProgressMap[g.id]
            val statusOk = when (statusFilter) {
                "COMPLETED" -> g.effectiveCompleted || progress?.isAchieved == true
                "BEHIND" -> !g.effectiveCompleted && progress?.paceStatus == PaceStatus.BEHIND
                else -> true
            }
            periodOk && statusOk
        }
    }

    LaunchedEffect(focusedGoalId, filteredGoals) {
        val targetId = focusedGoalId ?: return@LaunchedEffect
        val idx = filteredGoals.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx + 1)
            onConsumeFocusedGoal()
        }
    }

    pendingArchiveGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingArchiveGoalId = null },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("목표 보관") },
            text = { Text("이 목표를 보관할까요? 기존 활동 기록은 유지되며 보관함에서 언제든 복원할 수 있습니다.") },
            confirmButton = {
                TextButton(onClick = { onArchiveGoal(gId); pendingArchiveGoalId = null }) {
                    Text("보관", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pendingArchiveGoalId = null }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    pendingDeleteGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGoalId = null },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("목표 삭제") },
            text = { Text("이 목표를 삭제할까요? 연결된 과거 기록은 유지되며 연결만 해제됩니다.") },
            confirmButton = {
                TextButton(onClick = { onDeleteGoal(gId); pendingDeleteGoalId = null }) {
                    Text("삭제", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteGoalId = null }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    if (showForm) {
        GoalFormSheet(
            existing = editTarget,
            categories = activeCategories.ifEmpty { categories },
            onAddCategory = onAddCategory,
            onDismiss = { showForm = false; editTarget = null },
            onSave = { cat, title, pType, tMin, tCnt, deadline, autoComplete, sDate, eDate ->
                onSaveGoal(editTarget, cat, title, pType, tMin, tCnt, deadline, autoComplete, sDate, eDate)
                showForm = false
                editTarget = null
            }
        )
    }

    if (showArchiveSheet) {
        ArchivedGoalsSheet(
            archivedGoals = archivedGoals,
            categoryMap = categoryMap,
            onRestore = onRestoreGoal,
            onDelete = { pendingDeleteGoalId = it },
            onDismiss = { showArchiveSheet = false }
        )
    }

    val completedCount = remember(goals, goalProgressMap) {
        goals.count { it.effectiveCompleted || goalProgressMap[it.id]?.isAchieved == true }
    }
    val behindCount = remember(goals, goalProgressMap) {
        goals.count { !it.effectiveCompleted && goalProgressMap[it.id]?.paceStatus == PaceStatus.BEHIND }
    }
    val avgProgressRatio = remember(goals, goalProgressMap) {
        if (goals.isEmpty()) 0f
        else goals.map { g ->
            if (g.effectiveCompleted) 1f
            else (goalProgressMap[g.id]?.progressRatio ?: 0f).coerceIn(0f, 1f)
        }.average().toFloat()
    }

    val selectedPeriodIdx = periodFilters.indexOfFirst { it.first == selectedFilter }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Month navigation header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "이전 달", tint = colors.textPrimary)
                }
                Text(
                    text = "${currentYear}년 ${currentMonth}월",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "다음 달", tint = colors.textPrimary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showArchiveSheet = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.Inventory2,
                        contentDescription = "보관함 (${archivedGoals.size})",
                        tint = colors.textSecondary
                    )
                }
                IconButton(onClick = { editTarget = null; showForm = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "목표 추가", tint = colors.primary)
                }
            }
        }

        SegmentedPillBar(
            items = periodFilters.map { it.second },
            selectedIndex = selectedPeriodIdx,
            onSelect = { selectedFilter = periodFilters[it].first },
            modifier = Modifier.padding(horizontal = PlannerSpacing.screenHorizontal)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PlannerSpacing.screenHorizontal,
                end = PlannerSpacing.screenHorizontal,
                top = 12.dp,
                bottom = 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                GoalsSummaryCard(
                    totalCount = goals.size,
                    completedCount = completedCount,
                    behindCount = behindCount,
                    avgProgressRatio = avgProgressRatio,
                    activeStatusFilter = statusFilter,
                    onSelectStatusFilter = { statusFilter = it }
                )
            }

            if (filteredGoals.isEmpty()) {
                item(key = "empty") {
                    EmptyStateView(
                        icon = Icons.Rounded.Flag,
                        title = if (goals.isEmpty()) "등록된 목표가 없습니다" else "조건에 맞는 목표가 없습니다",
                        subtitle = if (goals.isEmpty()) "일간·주간·월간 목표를 세워 오늘의 계획으로 연결해 보세요." else "필터를 전체로 돌려 모든 목표를 확인하세요.",
                        actionLabel = if (goals.isEmpty()) "첫 목표 만들기" else "필터 초기화",
                        onActionClick = {
                            if (goals.isEmpty()) {
                                editTarget = null; showForm = true
                            } else {
                                selectedFilter = "ALL"; statusFilter = "ALL"
                            }
                        }
                    )
                }
            } else {
                items(filteredGoals, key = { it.id }) { goal ->
                    GoalItemCard(
                        goal = goal,
                        progress = goalProgressMap[goal.id],
                        category = categoryMap[goal.category],
                        isInGroup = isInGroup,
                        isFocused = focusedGoalId == goal.id,
                        onToggleComplete = { onToggleComplete(goal) },
                        onAddToToday = { onAddGoalToTodayPlan(goal) },
                        onStartTimer = { onStartTimerForGoal(goal) },
                        onQuickCount = { onQuickIncrementCount(goal) },
                        onShareToGroup = { onShareGoalToGroup(goal) },
                        onDuplicateNextMonth = { onDuplicateGoalNextMonth(goal) },
                        onEdit = { editTarget = goal; showForm = true },
                        onArchive = { pendingArchiveGoalId = goal.id },
                        onDelete = { pendingDeleteGoalId = goal.id }
                    )
                }
            }
        }
    }
}
