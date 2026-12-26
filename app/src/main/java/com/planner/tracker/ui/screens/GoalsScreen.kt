package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.PaceStatus
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.CategorySelector
import com.planner.tracker.ui.components.QuickAddCategoryDialog
import com.planner.tracker.ui.components.DatePickerDialogScreen
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    onDeleteGoal: (Long) -> Unit,
    onAddGoalToTodayPlan: (Goal) -> Unit,
    onStartTimerForGoal: (Goal) -> Unit,
    onQuickIncrementCount: (Goal) -> Unit,
    onShareGoalToGroup: (Goal) -> Unit,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null
) {
    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var showForm by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Goal?>(null) }
    var pendingArchiveGoalId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteGoalId by remember { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()

    val filteredGoals = remember(goals, selectedFilter) {
        if (selectedFilter == "ALL") goals else goals.filter { it.periodType == selectedFilter }
    }

    LaunchedEffect(focusedGoalId, filteredGoals) {
        val targetId = focusedGoalId ?: return@LaunchedEffect
        val idx = filteredGoals.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx + 1) // +1 for summary banner item
            onConsumeFocusedGoal()
        }
    }

    pendingArchiveGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingArchiveGoalId = null },
            title = { Text("목표 보관") },
            text = { Text("이 목표를 보관할까요? 기존 활동 기록은 그대로 유지됩니다.") },
            confirmButton = {
                TextButton(onClick = { onArchiveGoal(gId); pendingArchiveGoalId = null }) {
                    Text("보관", color = Accent)
                }
            },
            dismissButton = { TextButton(onClick = { pendingArchiveGoalId = null }) { Text("취소") } }
        )
    }

    pendingDeleteGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGoalId = null },
            title = { Text("목표 삭제") },
            text = { Text("이 목표를 삭제할까요? 연결된 과거 기록은 유지되며 연결만 해제됩니다.") },
            confirmButton = {
                TextButton(onClick = { onDeleteGoal(gId); pendingDeleteGoalId = null }) {
                    Text("삭제", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteGoalId = null }) { Text("취소") } }
        )
    }

    val completedCount = remember(goals, goalProgressMap) {
        goals.count { it.effectiveCompleted || goalProgressMap[it.id]?.isAchieved == true }
    }
    val behindCount = remember(goals, goalProgressMap) {
        goals.count { !it.effectiveCompleted && goalProgressMap[it.id]?.paceStatus == PaceStatus.BEHIND }
    }

    if (showForm) {
        GoalFormDialog(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Month navigation header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "이전 달")
            }
            Text("${currentYear}년 ${currentMonth}월 목표", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "다음 달")
                }
                IconButton(onClick = { editTarget = null; showForm = true }) {
                    Icon(Icons.Default.Add, contentDescription = "목표 추가", tint = Accent)
                }
            }
        }

        // Period filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            periodFilters.forEach { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label) }
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Summary banner
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${goals.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("진행 목표", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$completedCount", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                            Text("달성", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$behindCount", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFFFFB74D))
                            Text("페이스 지연", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (filteredGoals.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("등록된 목표가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { editTarget = null; showForm = true }) {
                                Text("+ 첫 목표 만들기")
                            }
                        }
                    }
                }
            } else {
                items(filteredGoals, key = { it.id }) { goal ->
                    val progress = goalProgressMap[goal.id]
                    val cat = categoryMap[goal.category]
                    val isFocused = focusedGoalId == goal.id
                    GoalItemCard(
                        goal = goal,
                        progress = progress,
                        category = cat,
                        isInGroup = isInGroup,
                        isFocused = isFocused,
                        onToggleComplete = { onToggleComplete(goal) },
                        onAddToToday = { onAddGoalToTodayPlan(goal) },
                        onStartTimer = { onStartTimerForGoal(goal) },
                        onQuickCount = { onQuickIncrementCount(goal) },
                        onShareToGroup = { onShareGoalToGroup(goal) },
                        onEdit = { editTarget = goal; showForm = true },
                        onArchive = { pendingArchiveGoalId = goal.id },
                        onDelete = { pendingDeleteGoalId = goal.id }
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalItemCard(
    goal: Goal,
    progress: GoalProgress?,
    category: CategoryEntity?,
    isInGroup: Boolean,
    isFocused: Boolean,
    onToggleComplete: () -> Unit,
    onAddToToday: () -> Unit,
    onStartTimer: () -> Unit,
    onQuickCount: () -> Unit,
    onShareToGroup: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val color = if (category != null) categoryColorFromHex(category.colorHex) else Accent
    val displayCat = category?.displayName ?: goal.category
    val targetType = goal.effectiveTargetType
    val periodLabel = when (goal.periodType) {
        "DAILY" -> "일간"
        "WEEKLY" -> "주간"
        "CUSTOM" -> "기한"
        else -> "월간"
    }
    val (badgeColor, badgeText) = when (progress?.paceStatus) {
        PaceStatus.COMPLETED -> Color(0xFF4CAF50) to "달성 완료"
        PaceStatus.ON_TRACK -> Color(0xFF2196F3) to "순조"
        PaceStatus.BEHIND -> Color(0xFFFF9800) to "지연"
        else -> MaterialTheme.colorScheme.onSurfaceVariant to "시작 전"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleComplete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "완료 토글",
                        tint = if (goal.effectiveCompleted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(goal.displayTitle.ifBlank { displayCat }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(badgeText, fontSize = 10.sp, color = badgeColor, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("$periodLabel · $displayCat", style = MaterialTheme.typography.bodySmall, color = color)
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "수정", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onArchive, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Archive, contentDescription = "보관", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "삭제", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                }
            }

            // Separate bars for DURATION, COUNT, and BOTH
            if (targetType == "DURATION" || targetType == "BOTH") {
                val curSec = progress?.currentSeconds ?: 0
                val ratio = progress?.timeRatio?.coerceIn(0f, 1f) ?: 0f
                val pct = ((progress?.timeRatio ?: 0f) * 100).toInt()
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("시간: ${TimeUtils.formatDurationSeconds(curSec)} / ${TimeUtils.formatDurationMinutes(goal.targetMinutes)}", style = MaterialTheme.typography.bodySmall)
                        Text("${pct}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = color)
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
            if (targetType == "COUNT" || targetType == "BOTH") {
                val curCnt = progress?.currentCount ?: 0
                val ratio = progress?.countRatio?.coerceIn(0f, 1f) ?: 0f
                val pct = ((progress?.countRatio ?: 0f) * 100).toInt()
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("횟수: ${curCnt}회 / ${goal.targetCount}회", style = MaterialTheme.typography.bodySmall)
                        Text("${pct}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = color)
                    }
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = color.copy(alpha = 0.8f),
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }
            }

            if (progress != null) {
                Text(progress.paceMessage, style = MaterialTheme.typography.bodySmall, color = badgeColor)
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextButton(onClick = onAddToToday, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("오늘 계획", fontSize = 12.sp)
                }
                if (targetType != "COUNT") {
                    TextButton(onClick = onStartTimer, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("지금 시작", fontSize = 12.sp)
                    }
                }
                if (targetType != "DURATION") {
                    TextButton(onClick = onQuickCount, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("+1회", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
                    }
                }
                if (isInGroup) {
                    TextButton(onClick = onShareToGroup, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("그룹 공유", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalFormDialog(
    existing: Goal?,
    categories: List<CategoryEntity>,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null,
    onDismiss: () -> Unit,
    onSave: (
        category: String,
        title: String,
        periodType: String,
        targetMinutes: Int,
        targetCount: Int,
        deadline: Long,
        autoComplete: Boolean,
        customStartDate: Long,
        customEndDate: Long
    ) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: categories.firstOrNull()?.name.orEmpty()) }
    var title by remember { mutableStateOf(existing?.displayTitle.orEmpty()) }
    var periodType by remember { mutableStateOf(existing?.periodType ?: "WEEKLY") }
    var targetHours by remember { mutableStateOf(existing?.targetMinutes?.let { (it / 60).takeIf { h -> h > 0 }?.toString() }.orEmpty()) }
    var targetMins by remember { mutableStateOf(existing?.targetMinutes?.let { (it % 60).takeIf { m -> m > 0 }?.toString() }.orEmpty()) }
    var targetCount by remember { mutableStateOf(existing?.targetCount?.takeIf { it > 0 }?.toString().orEmpty()) }
    var autoComplete by remember { mutableStateOf(existing?.autoComplete ?: true) }
    var customStart by remember { mutableLongStateOf(existing?.startDate?.takeIf { it > 0L } ?: System.currentTimeMillis()) }
    var customEnd by remember { mutableLongStateOf(existing?.endDate?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 7 * 86_400_000L)) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("yyyy.MM.dd", Locale.KOREA) }

    if (showAddCategoryDialog && onAddCategory != null) {
        QuickAddCategoryDialog(
            existingCategories = categories,
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { display, hex, type ->
                category = onAddCategory(display, hex, type)
                showAddCategoryDialog = false
            }
        )
    }

    if (showStartPicker) {
        DatePickerDialogScreen(customStart, { customStart = it; if (customEnd < it) customEnd = it; showStartPicker = false }, { showStartPicker = false })
    }
    if (showEndPicker) {
        DatePickerDialogScreen(customEnd, { customEnd = maxOf(customStart, it); showEndPicker = false }, { showEndPicker = false })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "새 목표 추가" else "목표 수정") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("목표 이름 (예: 주 3시간 영어 회화)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategorySelector(
                    categories = categories,
                    selected = category,
                    onSelect = { category = it },
                    onAddClick = if (onAddCategory != null) {
                        { showAddCategoryDialog = true }
                    } else null
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DAILY" to "일간", "WEEKLY" to "주간", "MONTHLY" to "월간", "CUSTOM" to "기한").forEach { (key, label) ->
                        FilterChip(selected = periodType == key, onClick = { periodType = key }, label = { Text(label) })
                    }
                }
                if (periodType == "CUSTOM") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showStartPicker = true }, modifier = Modifier.weight(1f)) {
                            Text("시작\n${dateFmt.format(Date(customStart))}", fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { showEndPicker = true }, modifier = Modifier.weight(1f)) {
                            Text("종료\n${dateFmt.format(Date(customEnd))}", fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetHours,
                        onValueChange = { targetHours = it.filter { c -> c.isDigit() } },
                        label = { Text("목표 시간") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetMins,
                        onValueChange = { targetMins = it.filter { c -> c.isDigit() } },
                        label = { Text("분") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = targetCount,
                    onValueChange = { targetCount = it.filter { c -> c.isDigit() } },
                    label = { Text("목표 횟수 (선택)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                val previewMin = (targetHours.toIntOrNull() ?: 0) * 60 + (targetMins.toIntOrNull() ?: 0)
                val previewCnt = targetCount.toIntOrNull() ?: 0
                if (previewMin == 0 && previewCnt == 0) {
                    Text(
                        "저장하려면 목표 시간 또는 목표 횟수를 1 이상 입력하세요.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("목표치 도달 시 자동 완료", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = autoComplete, onCheckedChange = { autoComplete = it })
                }
            }
        },
        confirmButton = {
            val totalMin = (targetHours.toIntOrNull() ?: 0) * 60 + (targetMins.toIntOrNull() ?: 0)
            val totalCnt = targetCount.toIntOrNull() ?: 0
            TextButton(
                enabled = category.isNotBlank() && (totalMin > 0 || totalCnt > 0),
                onClick = {
                    val deadline = if (periodType == "CUSTOM") customEnd else 0L
                    onSave(category, title, periodType, totalMin, totalCnt, deadline, autoComplete, customStart, customEnd)
                }
            ) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
