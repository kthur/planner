package com.planner.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex

internal val categoryPresetColors = listOf(
    "FF4CAF50", "FF2196F3", "FFFF9800", "FF9C27B0", "FFF44336", "FF00BCD4",
    "FFFF5722", "FF607D8B", "FF795548", "FF009688", "FFE91E63", "FF3F51B5"
)

data class CategoryPreset(val name: String, val colorHex: String, val entryType: String = "DURATION")

internal val koreanCategoryPresets = listOf(
    CategoryPreset("공부", "FF3F51B5"),
    CategoryPreset("업무", "FF607D8B"),
    CategoryPreset("취미", "FFE91E63"),
    CategoryPreset("산책", "FF4CAF50"),
    CategoryPreset("명상", "FF009688"),
    CategoryPreset("수면", "FF2196F3"),
    CategoryPreset("식사", "FFFF9800"),
    CategoryPreset("집안일", "FF795548"),
    CategoryPreset("육아", "FFFF5722"),
    CategoryPreset("모임", "FFE91E63"),
    CategoryPreset("사이드프로젝트", "FF00BCD4"),
    CategoryPreset("쇼핑", "FF9C27B0"),
    CategoryPreset("여행", "FF009688"),
    CategoryPreset("메모", "FF795548", "EVENT")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddCategoryDialog(
    existingCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (displayName: String, colorHex: String, entryType: String) -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(categoryPresetColors.first()) }
    var entryType by remember { mutableStateOf("DURATION") }

    val existingNames = remember(existingCategories) {
        existingCategories.filter { !it.isArchived }.map { it.displayName.lowercase() }.toSet()
    }
    val suggestedPresets = remember(existingNames) {
        koreanCategoryPresets.filter { it.name.lowercase() !in existingNames }
    }
    val isDuplicate = displayName.trim().lowercase() in existingNames

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("새 카테고리 추가") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (suggestedPresets.isNotEmpty()) {
                    Text("추천 카테고리", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestedPresets.forEach { preset ->
                            val selected = displayName == preset.name && colorHex == preset.colorHex
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        displayName = preset.name
                                        colorHex = preset.colorHex
                                        entryType = preset.entryType
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(categoryColorFromHex(preset.colorHex)))
                                Spacer(Modifier.size(5.dp))
                                Text(preset.name, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("카테고리 이름 (직접 입력 가능)") },
                    isError = isDuplicate,
                    supportingText = if (isDuplicate) {
                        { Text("이미 있는 카테고리입니다. 저장 시 기존 항목이 선택됩니다.") }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Text("색상", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoryPresetColors.forEach { hex ->
                        val isSelected = hex == colorHex
                        IconButton(onClick = { colorHex = hex }, modifier = Modifier.size(32.dp)) {
                            Box(
                                modifier = Modifier.size(if (isSelected) 26.dp else 22.dp).clip(CircleShape).background(categoryColorFromHex(hex)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("기록 방식", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DURATION" to "⏱ 시간", "COUNT" to "# 횟수", "BOTH" to "⏱/# 둘 다").forEach { (type, label) ->
                        val isSelected = entryType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { entryType = type }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = displayName.isNotBlank(),
                onClick = { onConfirm(displayName.trim(), colorHex, entryType) }
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryManageDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit,
    onUpdate: (CategoryEntity) -> Unit,
    onArchive: (String) -> Unit,
    onUnarchive: (String) -> Unit,
    onMoveOrder: (CategoryEntity, Int) -> Unit = { _, _ -> }
) {
    val activeCategories = remember(categories) { categories.filter { !it.isArchived } }
    val archivedCategories = remember(categories) { categories.filter { it.isArchived } }

    var editTarget by remember { mutableStateOf<CategoryEntity?>(null) }
    var editDisplay by remember { mutableStateOf("") }
    var editColor by remember { mutableStateOf(categoryPresetColors.first()) }
    var editEntryType by remember { mutableStateOf("DURATION") }
    var isAdding by remember { mutableStateOf(false) }
    var pendingArchiveCat by remember { mutableStateOf<CategoryEntity?>(null) }

    pendingArchiveCat?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingArchiveCat = null },
            title = { Text("카테고리 보관") },
            text = { Text("'${cat.displayName}' 카테고리를 보관할까요? 기존 기록·통계는 그대로 유지되며 나중에 복구할 수 있습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    onArchive(cat.name)
                    pendingArchiveCat = null
                }) { Text("보관", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { pendingArchiveCat = null }) { Text("취소") } }
        )
    }

    fun startAdd() {
        isAdding = true; editTarget = null; editDisplay = ""; editColor = categoryPresetColors.first(); editEntryType = "DURATION"
    }

    fun startEdit(cat: CategoryEntity) {
        isAdding = false; editTarget = cat; editDisplay = cat.displayName; editColor = cat.colorHex; editEntryType = cat.entryType
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("카테고리 관리") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("활성 카테고리", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                activeCategories.forEachIndexed { idx, cat ->
                    val color = categoryColorFromHex(cat.colorHex)
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.size(8.dp))
                            Text(text = cat.displayName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                            IconButton(enabled = idx > 0, onClick = { onMoveOrder(cat, -1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "위로", modifier = Modifier.size(15.dp))
                            }
                            IconButton(enabled = idx < activeCategories.lastIndex, onClick = { onMoveOrder(cat, 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "아래로", modifier = Modifier.size(15.dp))
                            }
                            if (!cat.isDefault) {
                                IconButton(onClick = { startEdit(cat) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "수정", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { pendingArchiveCat = cat }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Archive, contentDescription = "카테고리 보관", tint = Accent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (archivedCategories.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("보관된 카테고리 (통계·지도에 유지됨)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    archivedCategories.forEach { cat ->
                        val color = categoryColorFromHex(cat.colorHex)
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).alpha(0.75f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.size(8.dp))
                                Text(text = cat.displayName, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onUnarchive(cat.name) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Unarchive, contentDescription = "복구", tint = Color(0xFF4CAF50), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (editTarget != null || isAdding) {
                    if (isAdding) {
                        val existingNames = activeCategories.map { it.displayName.lowercase() }.toSet()
                        val filteredPresets = koreanCategoryPresets.filter { it.name.lowercase() !in existingNames }
                        if (filteredPresets.isNotEmpty()) {
                            Text("추천 카테고리", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(4.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredPresets.forEach { preset ->
                                    val isSelected = editDisplay == preset.name && editColor == preset.colorHex
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable {
                                                editDisplay = preset.name
                                                editColor = preset.colorHex
                                                editEntryType = preset.entryType
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(categoryColorFromHex(preset.colorHex)))
                                        Spacer(Modifier.size(5.dp))
                                        Text(preset.name, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    OutlinedTextField(
                        value = editDisplay,
                        onValueChange = { editDisplay = it },
                        label = { Text("표시 이름") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categoryPresetColors.forEach { hex ->
                            val isSelected = hex == editColor
                            IconButton(onClick = { editColor = hex }, modifier = Modifier.size(32.dp)) {
                                Box(
                                    modifier = Modifier.size(if (isSelected) 26.dp else 22.dp).clip(CircleShape).background(categoryColorFromHex(hex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DURATION" to "⏱ 시간", "COUNT" to "# 횟수", "BOTH" to "⏱/# 둘 다").forEach { (type, label) ->
                            val isSelected = editEntryType == type
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { editEntryType = type }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editTarget = null; isAdding = false }) { Text("취소") }
                        TextButton(
                            enabled = editDisplay.isNotBlank(),
                            onClick = {
                                if (isAdding) onAdd(editDisplay.trim(), editColor, editEntryType)
                                else editTarget?.let {
                                    onUpdate(it.copy(displayName = editDisplay.trim(), colorHex = editColor, entryType = editEntryType))
                                }
                                editTarget = null; isAdding = false
                            }
                        ) { Text("저장") }
                    }
                } else {
                    TextButton(onClick = { startAdd() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("새 카테고리 추가")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
    )
}
