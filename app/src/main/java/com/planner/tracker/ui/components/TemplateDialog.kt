package com.planner.tracker.ui.components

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Template
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.util.LocationResult

@Composable
fun TemplateDialog(
    templates: List<Template>,
    categories: List<CategoryEntity>,
    goals: List<Goal> = emptyList(),
    currentLocation: LocationResult? = null,
    onSelect: (Template) -> Unit,
    onAdd: (
        name: String,
        category: String,
        note: String,
        durationMinutes: Int,
        entryType: String,
        defaultCount: Int,
        locationName: String?,
        latitude: Double?,
        longitude: Double?,
        goalId: Long?
    ) -> Unit,
    onDelete: (Template) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PlannerTheme.colors
    var showAddForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(categories.firstOrNull()?.name ?: "") }
    var newNote by remember { mutableStateOf("") }
    var newMinutes by remember { mutableStateOf("") }
    var newEntryType by remember { mutableStateOf("DURATION") }
    var newCount by remember { mutableStateOf("1") }
    var newLocationName by remember { mutableStateOf(currentLocation?.locationName.orEmpty()) }
    var includeCoords by remember { mutableStateOf(currentLocation != null) }
    var newGoalId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteTemplate by remember { mutableStateOf<Template?>(null) }

    val categoryMap = remember(categories) { categories.associateBy { it.name } }
    val goalMap = remember(goals) { goals.associateBy { it.id } }

    pendingDeleteTemplate?.let { tmpl ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTemplate = null },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("템플릿 삭제") },
            text = { Text("'${tmpl.name}' 템플릿을 삭제할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(tmpl)
                    pendingDeleteTemplate = null
                }) { Text("삭제", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTemplate = null }) { Text("취소", color = colors.textSecondary) }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(PlannerRadius.sheet),
        containerColor = colors.card,
        title = { Text("기록 템플릿", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp)) {
                if (!showAddForm) {
                    if (templates.isEmpty()) {
                        Text(
                            "저장된 템플릿이 없습니다.\n자주 쓰는 기록을 템플릿으로 저장해보세요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(templates, key = { it.id }) { tmpl ->
                                val cat = categoryMap[tmpl.category]
                                val color = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
                                val displayName = cat?.displayName ?: tmpl.category
                                val goalName = tmpl.goalId?.let { goalMap[it]?.displayTitle }
                                Surface(
                                    shape = RoundedCornerShape(PlannerRadius.innerItem),
                                    color = colors.cardElevated,
                                    border = BorderStroke(1.dp, colors.hairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(PlannerRadius.innerItem))
                                        .clickable { onSelect(tmpl) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp).fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tmpl.name, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val valueDesc = when (tmpl.entryType) {
                                                "COUNT" -> "${tmpl.defaultCount}회"
                                                "EVENT" -> "이벤트"
                                                else -> if (tmpl.durationMinutes > 0) "${tmpl.durationMinutes}분" else "타이머"
                                            }
                                            val locPart = if (!tmpl.locationName.isNullOrBlank()) " · ${tmpl.locationName}" else ""
                                            val goalPart = if (!goalName.isNullOrBlank()) " · $goalName" else ""
                                            val notePart = if (tmpl.note.isNotEmpty()) " · ${tmpl.note}" else ""
                                            Text(
                                                "$displayName · $valueDesc$goalPart$locPart$notePart",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = color,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { pendingDeleteTemplate = tmpl }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "템플릿 삭제", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = { showAddForm = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(PlannerRadius.pill)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("새 템플릿 추가")
                    }
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("새 템플릿", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("템플릿 이름 (예: 아침 운동)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        CategorySelector(categories = categories, selected = newCategory, onSelect = { newCategory = it })
                        if (goals.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = newGoalId == null, onClick = { newGoalId = null }, label = { Text("목표 미연결") })
                                goals.forEach { g ->
                                    FilterChip(
                                        selected = newGoalId == g.id,
                                        onClick = { newGoalId = g.id; newCategory = g.category },
                                        label = { Text(g.displayTitle.ifBlank { g.category }) }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("DURATION" to "시간", "COUNT" to "횟수", "EVENT" to "이벤트").forEach { (typeKey, label) ->
                                FilterChip(selected = newEntryType == typeKey, onClick = { newEntryType = typeKey }, label = { Text(label) })
                            }
                        }
                        if (newEntryType == "DURATION") {
                            OutlinedTextField(
                                value = newMinutes,
                                onValueChange = { newMinutes = it.filter { c -> c.isDigit() } },
                                label = { Text("기본 시간 (분)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        } else if (newEntryType == "COUNT") {
                            OutlinedTextField(
                                value = newCount,
                                onValueChange = { newCount = it.filter { c -> c.isDigit() } },
                                label = { Text("기본 횟수") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        OutlinedTextField(
                            value = newLocationName,
                            onValueChange = { newLocationName = it },
                            label = { Text("기본 장소 (선택)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        if (currentLocation != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = includeCoords, onCheckedChange = { includeCoords = it })
                                Text("현재 GPS 좌표 함께 저장", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                            }
                        }
                        OutlinedTextField(
                            value = newNote,
                            onValueChange = { newNote = it },
                            label = { Text("기본 메모 (선택)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showAddForm = false }, modifier = Modifier.weight(1f)) { Text("취소", color = colors.textSecondary) }
                            Button(
                                enabled = newName.isNotBlank() && newCategory.isNotBlank(),
                                onClick = {
                                    onAdd(
                                        newName.trim(),
                                        newCategory,
                                        newNote.trim(),
                                        if (newEntryType == "DURATION") (newMinutes.toIntOrNull() ?: 0) else 0,
                                        newEntryType,
                                        if (newEntryType == "COUNT") (newCount.toIntOrNull() ?: 1).coerceAtLeast(1) else 1,
                                        newLocationName.trim().takeIf { it.isNotEmpty() },
                                        if (includeCoords) currentLocation?.latitude else null,
                                        if (includeCoords) currentLocation?.longitude else null,
                                        newGoalId
                                    )
                                    showAddForm = false
                                    newName = ""; newNote = ""; newMinutes = ""; newCount = "1"; newLocationName = ""; newGoalId = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                                shape = RoundedCornerShape(PlannerRadius.pill),
                                modifier = Modifier.weight(1f)
                            ) { Text("저장", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = colors.textPrimary) } }
    )
}
