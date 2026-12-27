package com.planner.tracker.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.PlanItem
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.CategorySelector
import com.planner.tracker.ui.components.QuickAddCategoryDialog
import com.planner.tracker.ui.components.TimePickerDialogScreen
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPlanItemSheet(
    baseDateMs: Long,
    existing: PlanItem? = null,
    categories: List<CategoryEntity>,
    goals: List<Goal>,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        category: String,
        title: String,
        plannedMinutes: Int,
        plannedCount: Int,
        goalId: Long?,
        scheduledStartTime: Long?,
        scheduledEndTime: Long?
    ) -> Unit
) {
    val colors = PlannerTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var category by remember(existing) { mutableStateOf(existing?.category ?: categories.firstOrNull()?.name.orEmpty()) }
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var minutes by remember(existing) { mutableStateOf(existing?.plannedMinutes?.takeIf { it > 0 }?.toString() ?: if (existing == null) "30" else "") }
    var countText by remember(existing) { mutableStateOf(existing?.plannedCount?.takeIf { it > 0 }?.toString().orEmpty()) }
    var goalId by remember(existing) { mutableStateOf(existing?.goalId) }

    var useTimeBlock by remember(existing) { mutableStateOf(existing?.scheduledStartTime != null && existing.scheduledStartTime > 0L) }
    val defaultStart = remember(baseDateMs, existing) {
        existing?.scheduledStartTime?.takeIf { it > 0L }
            ?: Calendar.getInstance().apply {
                timeInMillis = baseDateMs
                set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
    }
    var scheduledStart by remember(existing) { mutableLongStateOf(defaultStart) }
    var scheduledEnd by remember(existing) {
        mutableLongStateOf(
            existing?.scheduledEndTime?.takeIf { it > 0L }
                ?: (defaultStart + (existing?.plannedMinutes?.takeIf { it > 0 } ?: 30) * 60_000L)
        )
    }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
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

    if (showStartPicker) {
        val c = Calendar.getInstance().apply { timeInMillis = scheduledStart }
        TimePickerDialogScreen(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), { h, m ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = baseDateMs
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val durMs = (scheduledEnd - scheduledStart).coerceAtLeast(30 * 60_000L)
            scheduledStart = cal.timeInMillis
            scheduledEnd = scheduledStart + durMs
            showStartPicker = false
        }, { showStartPicker = false })
    }

    if (showEndPicker) {
        val c = Calendar.getInstance().apply { timeInMillis = scheduledEnd }
        TimePickerDialogScreen(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), { h, m ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = baseDateMs
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            scheduledEnd = if (cal.timeInMillis <= scheduledStart) {
                cal.timeInMillis + 24 * 60 * 60_000L
            } else {
                cal.timeInMillis
            }
            showEndPicker = false
        }, { showEndPicker = false })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = PlannerRadius.sheet, topEnd = PlannerRadius.sheet),
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "오늘의 계획 추가" else "계획 수정",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "닫기", tint = colors.textSecondary)
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("할 일 제목 (예: 영단어 암기)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("카테고리", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = goalId == null, onClick = { goalId = null }, label = { Text("목표 미연결") })
                    goals.forEach { g ->
                        FilterChip(
                            selected = goalId == g.id,
                            onClick = {
                                goalId = g.id
                                category = g.category
                                if (title.isBlank()) title = g.displayTitle
                            },
                            label = { Text(g.displayTitle.ifBlank { g.category }) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() } },
                    label = { Text("예상 시간 (분)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = countText,
                    onValueChange = { countText = it.filter { c -> c.isDigit() } },
                    label = { Text("목표 횟수 (선택)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(PlannerRadius.innerItem),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, colors.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.info, modifier = Modifier.size(18.dp))
                            Text("타임블록 시각 지정", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                        Switch(checked = useTimeBlock, onCheckedChange = { useTimeBlock = it })
                    }
                    if (useTimeBlock) {
                        val range = TimeUtils.resolveRange(scheduledStart, scheduledEnd)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.card,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { showStartPicker = true }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("시작", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                    Text(timeFmt.format(Date(scheduledStart)), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.card,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { showEndPicker = true }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (range.crossedMidnight) "종료 (+1일)" else "종료", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                    Text(timeFmt.format(Date(scheduledEnd)), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                enabled = category.isNotBlank(),
                onClick = {
                    val catName = categories.firstOrNull { it.name == category }?.displayName ?: category
                    val pMin = minutes.toIntOrNull() ?: 0
                    val pCnt = countText.toIntOrNull() ?: 0
                    onConfirm(
                        category,
                        title.ifBlank { catName },
                        pMin,
                        pCnt,
                        goalId,
                        if (useTimeBlock) scheduledStart else null,
                        if (useTimeBlock) scheduledEnd else null
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                shape = RoundedCornerShape(PlannerRadius.pill),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (existing == null) "계획 추가" else "변경 저장", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}
