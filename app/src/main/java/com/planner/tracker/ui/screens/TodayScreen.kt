package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Repository
import com.planner.tracker.data.Template
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.CategorySelector
import com.planner.tracker.ui.components.QuickAddCategoryDialog
import com.planner.tracker.ui.components.EntryCard
import com.planner.tracker.ui.components.EntryEditDialog
import com.planner.tracker.ui.components.ShortTimerStopDialog
import com.planner.tracker.ui.components.SwipeToDeleteEntryRow
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.PausedContainerDark
import com.planner.tracker.ui.theme.PausedContainerLight
import com.planner.tracker.ui.theme.SuccessDark
import com.planner.tracker.ui.theme.SuccessLight
import com.planner.tracker.ui.theme.WarningDark
import com.planner.tracker.ui.theme.WarningLight
import com.planner.tracker.ui.theme.categoryColorFromHex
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
    timerState: ActiveTimerState,
    elapsedSeconds: Long,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopTimer: (saveUnder60: Boolean, padToOneMinute: Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onStartTimerForPlan: (PlanItem) -> Unit,
    onQuickCountForPlan: (PlanItem) -> Unit,
    onTogglePlanDone: (PlanItem) -> Unit,
    onCarryOverPlan: (PlanItem) -> Unit,
    onSkipPlan: (PlanItem) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onAddPlanItem: (category: String, title: String, plannedMinutes: Int, goalId: Long?) -> Unit,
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
    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    val goalMap = remember(goals) { goals.associateBy { it.id } }
    val dateFmt = remember { SimpleDateFormat("M월 d일 (E)", Locale.KOREA) }
    val todayEnd = remember(todayDayStart) { Repository.getDayRange(todayDayStart).second }

    var expandedEntryId by remember { mutableStateOf<Long?>(null) }
    var editingEntry by remember { mutableStateOf<Entry?>(null) }
    var showAddPlanDialog by remember { mutableStateOf(false) }
    var showShortStopDialog by remember { mutableStateOf(false) }
    var pendingDeletePlanId by remember { mutableStateOf<Long?>(null) }
    var showAllCarryOver by remember { mutableStateOf(false) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val successColor = if (isDark) SuccessDark else SuccessLight
    val warningColor = if (isDark) WarningDark else WarningLight
    val pausedBg = if (isDark) PausedContainerDark else PausedContainerLight

    pendingDeletePlanId?.let { planId ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlanId = null },
            title = { Text("계획 삭제") },
            text = { Text("이 계획을 오늘 목록에서 삭제할까요? 연결된 기록은 삭제되지 않습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlan(planId)
                    pendingDeletePlanId = null
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeletePlanId = null }) { Text("취소") } }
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

    if (showShortStopDialog) {
        ShortTimerStopDialog(
            elapsedSeconds = elapsedSeconds,
            onSaveExactSeconds = {
                showShortStopDialog = false
                onStopTimer(true, false)
            },
            onSaveAsOneMinute = {
                showShortStopDialog = false
                onStopTimer(true, true)
            },
            onKeepRunning = { showShortStopDialog = false },
            onDiscard = {
                showShortStopDialog = false
                onCancelTimer()
            }
        )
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

    if (showAddPlanDialog) {
        AddPlanItemDialog(
            categories = activeCategories.ifEmpty { categories },
            goals = goals.filter { it.status == "ACTIVE" },
            onAddCategory = onAddCategory,
            onDismiss = { showAddPlanDialog = false },
            onConfirm = { cat, title, min, gId ->
                onAddPlanItem(cat, title, min, gId)
                showAddPlanDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("오늘", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    dateFmt.format(Date(todayDayStart)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentStreak > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(warningColor.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("🔥 ${currentStreak}일", color = warningColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "설정")
                }
            }
        }

        // Sticky Mini Timer Bar when active
        if (timerState.isActive) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (timerState.isPaused) pausedBg else Accent.copy(alpha = 0.18f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (timerState.isPaused) "⏸ ${timerState.categoryDisplays.ifBlank { "활동" }} 일시정지"
                            else "▶ ${timerState.categoryDisplays.ifBlank { "활동" }} 측정 중",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (timerState.isPaused) warningColor else Accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = TimeUtils.formatTimerClock(elapsedSeconds),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (timerState.isPaused) {
                        FilledIconButton(
                            onClick = onResumeTimer,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF4CAF50))
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "재개", tint = Color.White)
                        }
                    } else {
                        FilledIconButton(
                            onClick = onPauseTimer,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFFF9800))
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = "일시정지", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = {
                            if (elapsedSeconds < 60L) {
                                showShortStopDialog = true
                            } else {
                                onStopTimer(true, false)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "종료 및 저장", tint = Color.White)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Today Goal Pace Strip
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenGoals() }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("오늘 집중 ${TimeUtils.formatDurationSeconds(todaySeconds)}", fontWeight = FontWeight.Bold)
                            Text("목표 달성률 ${todayGoalPercent}%", color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (todayGoalPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Accent,
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }

            // Carry-over banner
            if (carryOverPlanItems.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFF9800).copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("어제 미완료 계획 (${carryOverPlanItems.size}개)", fontWeight = FontWeight.Bold, color = warningColor, fontSize = 13.sp)
                                if (carryOverPlanItems.size > 3) {
                                    TextButton(onClick = { showAllCarryOver = !showAllCarryOver }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                        Text(if (showAllCarryOver) "접기" else "전체 보기", fontSize = 11.sp, color = warningColor)
                                    }
                                }
                            }
                            (if (showAllCarryOver) carryOverPlanItems else carryOverPlanItems.take(3)).forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.title, modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                    Row {
                                        TextButton(onClick = { onCarryOverPlan(item) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                            Text("오늘로", fontSize = 12.sp, color = Accent)
                                        }
                                        TextButton(onClick = { onSkipPlan(item) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                            Text("건너뛰기", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Today's Plan Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("오늘의 계획 (${todayPlanItems.count { it.status == "DONE" }}/${todayPlanItems.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showAddPlanDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("계획 추가")
                    }
                }
            }

            if (todayPlanItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("오늘 실행할 계획이 아직 없어요.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (suggestedGoals.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("목표에서 바로 추가:", style = MaterialTheme.typography.labelSmall, color = Accent)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    suggestedGoals.take(5).forEach { goal ->
                                        AssistChip(
                                            onClick = { onAddGoalToTodayPlan(goal) },
                                            label = { Text("+ ${goal.displayTitle.ifBlank { goal.category }}") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(todayPlanItems, key = { "plan_${it.id}" }) { plan ->
                    val cat = categoryMap[plan.category]
                    val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent
                    val isDone = plan.status == "DONE"
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onTogglePlanDone(plan) }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "완료 토글",
                                    tint = if (isDone) successColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plan.title.ifBlank { cat?.displayName ?: plan.category },
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                )
                                val sub = buildString {
                                    append(cat?.displayName ?: plan.category)
                                    if (plan.plannedMinutes > 0) append(" · ${TimeUtils.formatDurationMinutes(plan.plannedMinutes)}")
                                    if (plan.plannedCount > 0) append(" · ${plan.plannedCount}회")
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = color)
                            }
                            if (!isDone) {
                                if (plan.plannedCount > 0 && plan.plannedMinutes == 0) {
                                    TextButton(onClick = { onQuickCountForPlan(plan) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                        Text("+1", fontWeight = FontWeight.Bold, color = color)
                                    }
                                } else {
                                    FilledIconButton(
                                        onClick = { onStartTimerForPlan(plan) },
                                        modifier = Modifier.size(34.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = color.copy(alpha = 0.2f))
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "타이머 시작", tint = color, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            IconButton(onClick = { pendingDeletePlanId = plan.id }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "계획 삭제", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Quick Templates
            if (templates.isNotEmpty()) {
                item {
                    Column {
                        Text("원탭 루틴", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            templates.take(8).forEach { tmpl ->
                                val cat = categoryMap[tmpl.category]
                                val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.14f)),
                                    modifier = Modifier.clickable {
                                        if (tmpl.entryType == "DURATION" && tmpl.durationMinutes == 0) {
                                            onStartTimerTemplate(tmpl)
                                        } else {
                                            onQuickSaveTemplate(tmpl)
                                        }
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(tmpl.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = color)
                                        val desc = when (tmpl.entryType) {
                                            "COUNT" -> "+${tmpl.defaultCount}회 저장"
                                            "EVENT" -> "이벤트 체크"
                                            else -> if (tmpl.durationMinutes > 0) "${tmpl.durationMinutes}분 저장" else "▶ 타이머"
                                        }
                                        Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Today's Entries
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("오늘 기록 (${todayEntries.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenQuickRecord) {
                        Text("+ 기록")
                    }
                }
            }

            if (todayEntries.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "아직 오늘 기록이 없습니다.\n오른쪽 아래 + 버튼으로 바로 시작하세요!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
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

@Composable
private fun AddPlanItemDialog(
    categories: List<CategoryEntity>,
    goals: List<Goal>,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null,
    onDismiss: () -> Unit,
    onConfirm: (category: String, title: String, plannedMinutes: Int, goalId: Long?) -> Unit
) {
    var category by remember { mutableStateOf(categories.firstOrNull()?.name.orEmpty()) }
    var title by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("30") }
    var goalId by remember { mutableStateOf<Long?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("오늘의 계획 추가") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("할 일 제목 (예: 영단어 암기)") },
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
                if (goals.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.material3.FilterChip(selected = goalId == null, onClick = { goalId = null }, label = { Text("목표 미연결") })
                        goals.forEach { g ->
                            androidx.compose.material3.FilterChip(
                                selected = goalId == g.id,
                                onClick = { goalId = g.id; category = g.category; if (title.isBlank()) title = g.displayTitle },
                                label = { Text(g.displayTitle.ifBlank { g.category }) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() } },
                    label = { Text("예상 시간 (분)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = category.isNotBlank(),
                onClick = {
                    val catName = categories.firstOrNull { it.name == category }?.displayName ?: category
                    onConfirm(category, title.ifBlank { catName }, minutes.toIntOrNull() ?: 30, goalId)
                }
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
