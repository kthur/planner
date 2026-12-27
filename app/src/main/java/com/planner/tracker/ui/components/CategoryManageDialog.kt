package com.planner.tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex

internal val categoryPresetColors = listOf(
    "FF2E7D32", "FF1D4ED8", "FFB45309", "FF6D28D9", "FFB91C1C", "FF0E7490",
    "FFC2410C", "FF475569", "FF78350F", "FF0F766E", "FFBE185D", "FF4338CA"
)

data class CategoryPreset(val name: String, val colorHex: String, val entryType: String = "DURATION")

internal val koreanCategoryPresets = listOf(
    CategoryPreset("공부", "FF4338CA"),
    CategoryPreset("업무", "FF475569"),
    CategoryPreset("취미", "FFBE185D"),
    CategoryPreset("산책", "FF2E7D32"),
    CategoryPreset("명상", "FF0F766E"),
    CategoryPreset("수면", "FF1D4ED8"),
    CategoryPreset("식사", "FFB45309"),
    CategoryPreset("집안일", "FF78350F"),
    CategoryPreset("육아", "FFC2410C"),
    CategoryPreset("모임", "FFBE185D"),
    CategoryPreset("사이드프로젝트", "FF0E7490"),
    CategoryPreset("쇼핑", "FF6D28D9"),
    CategoryPreset("여행", "FF0F766E"),
    CategoryPreset("메모", "FF78350F", "EVENT")
)

private val categoryColorNames = mapOf(
    "FF2E7D32" to "포레스트 그린", "FF1D4ED8" to "코발트 블루", "FFB45309" to "앰버",
    "FF6D28D9" to "바이올렛", "FFB91C1C" to "크림슨", "FF0E7490" to "딥 시안",
    "FFC2410C" to "테라코타", "FF475569" to "슬레이트", "FF78350F" to "우드 브라운",
    "FF0F766E" to "틸 그린", "FFBE185D" to "베리 로즈", "FF4338CA" to "인디고"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddCategoryDialog(
    existingCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (displayName: String, colorHex: String, entryType: String) -> Unit
) {
    val colors = PlannerTheme.colors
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
        shape = RoundedCornerShape(PlannerRadius.sheet),
        containerColor = colors.card,
        title = { Text("새 카테고리 추가", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (suggestedPresets.isNotEmpty()) {
                    Text("추천 카테고리", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestedPresets.forEach { preset ->
                            val selected = displayName == preset.name && colorHex == preset.colorHex
                            Surface(
                                shape = RoundedCornerShape(PlannerRadius.pill),
                                color = if (selected) colors.primaryContainer else colors.cardElevated,
                                border = BorderStroke(1.dp, if (selected) colors.primary else colors.hairline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PlannerRadius.pill))
                                    .clickable {
                                        displayName = preset.name
                                        colorHex = preset.colorHex
                                        entryType = preset.entryType
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(categoryColorFromHex(preset.colorHex)))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        preset.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colors.onPrimaryContainer else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("카테고리 이름") },
                    isError = isDuplicate,
                    supportingText = if (isDuplicate) {
                        { Text("이미 있는 카테고리입니다. 저장 시 기존 항목이 선택됩니다.") }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Text("색상", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    categoryPresetColors.forEach { hex ->
                        val isSelected = hex == colorHex
                        val swatchColor = categoryColorFromHex(hex)
                        val label = categoryColorNames[hex] ?: hex
                        IconButton(
                            onClick = { colorHex = hex },
                            modifier = Modifier.size(48.dp).semantics {
                                contentDescription = if (isSelected) "$label 색상, 선택됨" else "$label 색상"
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 30.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (swatchColor.luminance() > 0.55f) colors.onLightSurface else colors.white,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("기록 방식", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DURATION" to "시간", "COUNT" to "횟수", "BOTH" to "혼합").forEach { (type, label) ->
                        val isSelected = entryType == type
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            color = if (isSelected) colors.primaryContainer else colors.cardElevated,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.hairline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(PlannerRadius.pill))
                                .clickable { entryType = type }
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) colors.onPrimaryContainer else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = displayName.isNotBlank(),
                onClick = { onConfirm(displayName.trim(), colorHex, entryType) }
            ) { Text("추가", fontWeight = FontWeight.Bold, color = if (displayName.isNotBlank()) colors.primary else colors.textSecondary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소", color = colors.textSecondary) } }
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
    val colors = PlannerTheme.colors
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
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("카테고리 보관") },
            text = { Text("'${cat.displayName}' 카테고리를 보관할까요? 기존 기록·통계는 그대로 유지되며 나중에 복구할 수 있습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    onArchive(cat.name)
                    pendingArchiveCat = null
                }) { Text("보관", color = colors.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingArchiveCat = null }) { Text("취소", color = colors.textSecondary) } }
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
        shape = RoundedCornerShape(PlannerRadius.sheet),
        containerColor = colors.card,
        title = { Text("카테고리 관리", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("활성 카테고리", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                activeCategories.forEachIndexed { idx, cat ->
                    val color = categoryColorFromHex(cat.colorHex)
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = cat.displayName,
                                    modifier = Modifier.weight(1f),
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(enabled = idx > 0, onClick = { onMoveOrder(cat, -1) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "위로 이동", modifier = Modifier.size(18.dp))
                                }
                                IconButton(enabled = idx < activeCategories.lastIndex, onClick = { onMoveOrder(cat, 1) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "아래로 이동", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (!cat.isDefault) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { startEdit(cat) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "수정", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingArchiveCat = cat }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.Archive, contentDescription = "카테고리 보관", tint = colors.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (archivedCategories.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("보관된 카테고리 (통계·지도 유지)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    archivedCategories.forEach { cat ->
                        val color = categoryColorFromHex(cat.colorHex)
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.innerItem),
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth().alpha(0.8f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.width(8.dp))
                                Text(text = cat.displayName, modifier = Modifier.weight(1f), color = colors.textPrimary)
                                IconButton(onClick = { onUnarchive(cat.name) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Unarchive, contentDescription = "복구", tint = colors.success, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (editTarget != null || isAdding) {
                    if (isAdding) {
                        val existingNames = activeCategories.map { it.displayName.lowercase() }.toSet()
                        val filteredPresets = koreanCategoryPresets.filter { it.name.lowercase() !in existingNames }
                        if (filteredPresets.isNotEmpty()) {
                            Text("추천 카테고리", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filteredPresets.forEach { preset ->
                                    val isSelected = editDisplay == preset.name && editColor == preset.colorHex
                                    Surface(
                                        shape = RoundedCornerShape(PlannerRadius.pill),
                                        color = if (isSelected) colors.primaryContainer else colors.cardElevated,
                                        border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.hairline),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PlannerRadius.pill))
                                            .clickable {
                                                editDisplay = preset.name
                                                editColor = preset.colorHex
                                                editEntryType = preset.entryType
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(Modifier.size(8.dp).clip(CircleShape).background(categoryColorFromHex(preset.colorHex)))
                                            Spacer(Modifier.width(5.dp))
                                            Text(preset.name, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = editDisplay,
                        onValueChange = { editDisplay = it },
                        label = { Text("표시 이름") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        categoryPresetColors.forEach { hex ->
                            val isSelected = hex == editColor
                            val swatchColor = categoryColorFromHex(hex)
                            val label = categoryColorNames[hex] ?: hex
                            IconButton(
                                onClick = { editColor = hex },
                                modifier = Modifier.size(48.dp).semantics {
                                    contentDescription = if (isSelected) "$label 색상, 선택됨" else "$label 색상"
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 28.dp else 22.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (swatchColor.luminance() > 0.55f) colors.onLightSurface else colors.white,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DURATION" to "시간", "COUNT" to "횟수", "BOTH" to "혼합").forEach { (type, label) ->
                            val isSelected = editEntryType == type
                            Surface(
                                shape = RoundedCornerShape(PlannerRadius.pill),
                                color = if (isSelected) colors.primaryContainer else colors.cardElevated,
                                border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.hairline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PlannerRadius.pill))
                                    .clickable { editEntryType = type }
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editTarget = null; isAdding = false }) { Text("취소", color = colors.textSecondary) }
                        TextButton(
                            enabled = editDisplay.isNotBlank(),
                            onClick = {
                                if (isAdding) onAdd(editDisplay.trim(), editColor, editEntryType)
                                else editTarget?.let {
                                    onUpdate(it.copy(displayName = editDisplay.trim(), colorHex = editColor, entryType = editEntryType))
                                }
                                editTarget = null; isAdding = false
                            }
                        ) { Text("저장", fontWeight = FontWeight.Bold, color = colors.primary) }
                    }
                } else {
                    TextButton(onClick = { startAdd() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("새 카테고리 추가", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기", color = colors.textPrimary) } }
    )
}
