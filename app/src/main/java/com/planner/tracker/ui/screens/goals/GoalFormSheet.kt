package com.planner.tracker.ui.screens.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.CategorySelector
import com.planner.tracker.ui.components.DatePickerDialogScreen
import com.planner.tracker.ui.components.QuickAddCategoryDialog
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val formPeriods = listOf(
    "DAILY" to "일간",
    "WEEKLY" to "주간",
    "MONTHLY" to "월간",
    "CUSTOM" to "기한"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalFormSheet(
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
    val colors = PlannerTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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

    val totalMin = (targetHours.toIntOrNull() ?: 0) * 60 + (targetMins.toIntOrNull() ?: 0)
    val totalCnt = targetCount.toIntOrNull() ?: 0
    val selectedPeriodIdx = formPeriods.indexOfFirst { it.first == periodType }.coerceAtLeast(1)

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
                    text = if (existing == null) "새 목표 만들기" else "목표 수정",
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
                label = { Text("목표 이름 (예: 주 3시간 영어 회화)") },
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

            SegmentedPillBar(
                items = formPeriods.map { it.second },
                selectedIndex = selectedPeriodIdx,
                onSelect = { periodType = formPeriods[it].first }
            )

            if (periodType == "CUSTOM") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(PlannerRadius.innerItem)).clickable { showStartPicker = true }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("시작", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            Text(dateFmt.format(Date(customStart)), style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(PlannerRadius.innerItem)).clickable { showEndPicker = true }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("종료", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            Text(dateFmt.format(Date(customEnd)), style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 30, 60, 120, 180).forEach { m ->
                    FilterChip(
                        selected = totalMin == m,
                        onClick = {
                            targetHours = (m / 60).takeIf { it > 0 }?.toString().orEmpty()
                            targetMins = (m % 60).takeIf { it > 0 }?.toString().orEmpty()
                        },
                        label = { Text(TimeUtils.formatDurationMinutes(m)) }
                    )
                }
            }

            OutlinedTextField(
                value = targetCount,
                onValueChange = { targetCount = it.filter { c -> c.isDigit() } },
                label = { Text("목표 횟수 (선택)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (totalMin == 0 && totalCnt == 0) {
                Text(
                    "저장하려면 목표 시간 또는 목표 횟수를 1 이상 입력하세요.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.danger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("목표치 도달 시 자동 완료", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Switch(checked = autoComplete, onCheckedChange = { autoComplete = it })
            }

            Spacer(Modifier.height(4.dp))
            Button(
                enabled = category.isNotBlank() && (totalMin > 0 || totalCnt > 0),
                onClick = {
                    val deadline = if (periodType == "CUSTOM") customEnd else 0L
                    onSave(category, title, periodType, totalMin, totalCnt, deadline, autoComplete, customStart, customEnd)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                shape = RoundedCornerShape(PlannerRadius.pill),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("목표 저장", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArchivedGoalsSheet(
    archivedGoals: List<Goal>,
    categoryMap: Map<String, CategoryEntity>,
    onRestore: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PlannerTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = PlannerRadius.sheet, topEnd = PlannerRadius.sheet),
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("보관된 목표 (${archivedGoals.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            if (archivedGoals.isEmpty()) {
                Text(
                    "보관된 목표가 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(archivedGoals, key = { it.id }) { goal ->
                        val catName = categoryMap[goal.category]?.displayName ?: goal.category
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.innerItem),
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(goal.displayTitle.ifBlank { catName }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$catName · ${goal.yearMonth.ifBlank { goal.periodKey }}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                TextButton(onClick = { onRestore(goal.id) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
                                    Text(" 복원", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                                }
                                IconButton(onClick = { onDelete(goal.id) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "영구 삭제", tint = colors.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
