package com.planner.tracker.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Template
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.screens.LocationRow
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.util.LocationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class RecordMode(val label: String) {
    TIMER("타이머"),
    DURATION("시간"),
    RANGE("기간"),
    COUNT("횟수"),
    EVENT("이벤트")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRecordBottomSheet(
    selectedDate: Long,
    categories: List<CategoryEntity>,
    goals: List<Goal>,
    templates: List<Template>,
    isGpsDefaultEnabled: Boolean,
    locationState: LocationResult?,
    isFetchingLocation: Boolean,
    initialMode: RecordMode = RecordMode.TIMER,
    initialGoalId: Long? = null,
    initialCategory: String? = null,
    onToggleGpsDefault: (Boolean) -> Unit,
    onFetchLocation: () -> Unit,
    onClearLocation: () -> Unit,
    onStartTimer: (
        categories: Set<String>,
        categoryDisplays: String,
        note: String,
        timerMinutes: String,
        photoUri: String?,
        goalId: Long?,
        planItemId: Long?
    ) -> Unit,
    onSaveEntry: (
        category: String,
        durationSeconds: Int,
        note: String,
        startTime: Long,
        endTime: Long,
        entryType: String,
        count: Int,
        photoUri: String?,
        skipAutoLocation: Boolean,
        goalId: Long?,
        planItemId: Long?
    ) -> Unit,
    onUseTemplate: (Template) -> Unit,
    onAddCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var modeName by rememberSaveable(initialMode) { mutableStateOf(initialMode.name) }
    val mode = runCatching { RecordMode.valueOf(modeName) }.getOrDefault(initialMode)
    var selectedCategory by rememberSaveable(initialCategory) {
        mutableStateOf(initialCategory ?: categories.firstOrNull()?.name.orEmpty())
    }
    LaunchedEffect(categories) {
        if (selectedCategory.isBlank() && categories.isNotEmpty()) {
            selectedCategory = categories.first().name
        }
    }
    var selectedGoalId by rememberSaveable(initialGoalId) { mutableStateOf(initialGoalId) }

    var timerMinutes by rememberSaveable { mutableStateOf("") }
    var inputHours by rememberSaveable { mutableStateOf("") }
    var inputMinutes by rememberSaveable { mutableStateOf("30") }
    var inputCount by rememberSaveable { mutableIntStateOf(1) }
    var note by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var skipLocationOnce by rememberSaveable { mutableStateOf(false) }
    var expandDetails by rememberSaveable { mutableStateOf(false) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var tempPhotoPath by rememberSaveable { mutableStateOf("") }

    var startTimeMs by rememberSaveable { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis() - 30 * 60_000L)) }
    var endTimeMs by rememberSaveable { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())) }
    var eventTimeMs by rememberSaveable { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showEventPicker by remember { mutableStateOf(false) }

    LaunchedEffect(selectedDate) {
        startTimeMs = TimeUtils.bindTimeToDate(selectedDate, startTimeMs)
        endTimeMs = TimeUtils.bindTimeToDate(selectedDate, endTimeMs)
        eventTimeMs = TimeUtils.bindTimeToDate(selectedDate, eventTimeMs)
    }

    LaunchedEffect(initialGoalId, goals) {
        if (initialGoalId != null) {
            goals.firstOrNull { it.id == initialGoalId }?.let { g ->
                selectedCategory = g.category
                selectedGoalId = g.id
            }
        }
    }

    val hasLocationPerm = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onFetchLocation()
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && tempPhotoPath.isNotEmpty()) {
            val temp = File(tempPhotoPath)
            if (temp.exists()) {
                val dest = File(File(context.filesDir, "photos"), "photo_${System.currentTimeMillis()}.jpg")
                if (temp.renameTo(dest)) photoUri = dest.name
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedName = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }
                    val dest = File(dir, "photo_${System.currentTimeMillis()}.jpg")
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(dest).use { output -> input.copyTo(output) }
                        }
                        dest.name
                    }.onFailure {
                        if (dest.exists()) dest.delete()
                    }.getOrNull()
                }
                if (savedName != null) photoUri = savedName
            }
        }
    }

    val rangeResult = remember(startTimeMs, endTimeMs) { TimeUtils.resolveRange(startTimeMs, endTimeMs) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("M월 d일 (E)", Locale.KOREA) }

    val detailSummary = remember(note, photoUri, isGpsDefaultEnabled, skipLocationOnce, locationState) {
        buildList {
            if (note.isNotBlank()) add("메모")
            if (!photoUri.isNullOrEmpty()) add("사진 1장")
            if (isGpsDefaultEnabled && !skipLocationOnce && locationState != null) add("위치 포함")
        }.joinToString(" · ")
    }

    if (showAddCategoryDialog && onAddCategory != null) {
        QuickAddCategoryDialog(
            existingCategories = categories,
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { display, hex, type ->
                selectedCategory = onAddCategory(display, hex, type)
                showAddCategoryDialog = false
            }
        )
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("위치 권한 안내") },
            text = { Text("활동이 일어난 장소를 지도에 함께 기록하려면 위치 권한이 필요합니다. 언제든 설정에서 끌 수 있습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    showLocationRationale = false
                    locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }) { Text("권한 허용", color = colors.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) { Text("나중에", color = colors.textSecondary) }
            }
        )
    }

    if (showPhotoDialog) {
        PhotoActionDialog(
            onDismiss = { showPhotoDialog = false },
            onTakePhoto = {
                val dir = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }
                val temp = File(dir, "temp_${System.currentTimeMillis()}.jpg")
                tempPhotoPath = temp.absolutePath
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", temp)
                cameraLauncher.launch(uri)
            },
            onPickPhoto = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    if (showStartPicker) {
        val c = Calendar.getInstance().apply { timeInMillis = startTimeMs }
        TimePickerDialogScreen(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), { h, m ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = selectedDate
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            startTimeMs = cal.timeInMillis
            showStartPicker = false
        }, { showStartPicker = false })
    }

    if (showEndPicker) {
        val c = Calendar.getInstance().apply { timeInMillis = endTimeMs }
        TimePickerDialogScreen(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), { h, m ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = selectedDate
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            endTimeMs = cal.timeInMillis
            showEndPicker = false
        }, { showEndPicker = false })
    }

    if (showEventPicker) {
        val c = Calendar.getInstance().apply { timeInMillis = eventTimeMs }
        TimePickerDialogScreen(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), { h, m ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = selectedDate
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            eventTimeMs = cal.timeInMillis
            showEventPicker = false
        }, { showEventPicker = false })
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
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("빠른 기록", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text(dateFmt.format(Date(selectedDate)), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }

            Spacer(Modifier.height(14.dp))

            SegmentedPillBar(
                items = RecordMode.entries.map { it.label },
                selectedIndex = mode.ordinal,
                onSelect = { idx -> modeName = RecordMode.entries[idx].name }
            )

            if (templates.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    templates.take(6).forEach { tmpl ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedCategory = tmpl.category
                                selectedGoalId = tmpl.goalId
                                note = tmpl.note
                                when (tmpl.entryType) {
                                    "COUNT" -> {
                                        modeName = RecordMode.COUNT.name
                                        inputCount = tmpl.defaultCount.coerceAtLeast(1)
                                    }
                                    "EVENT" -> modeName = RecordMode.EVENT.name
                                    else -> {
                                        if (tmpl.durationMinutes > 0) {
                                            modeName = RecordMode.DURATION.name
                                            inputHours = (tmpl.durationMinutes / 60).takeIf { it > 0 }?.toString().orEmpty()
                                            inputMinutes = (tmpl.durationMinutes % 60).toString()
                                        }
                                    }
                                }
                                onUseTemplate(tmpl)
                            },
                            leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary) },
                            label = { Text(tmpl.name) }
                        )
                    }
                }
            }

            if (goals.any { it.status == "ACTIVE" }) {
                Spacer(Modifier.height(12.dp))
                Text("목표 연결 (선택)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = selectedGoalId == null, onClick = { selectedGoalId = null }, label = { Text("미연결") })
                    goals.filter { it.status == "ACTIVE" }.forEach { g ->
                        FilterChip(
                            selected = selectedGoalId == g.id,
                            onClick = { selectedGoalId = g.id; selectedCategory = g.category },
                            leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(g.displayTitle.ifBlank { g.category }) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("카테고리", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            CategorySelector(
                categories = categories,
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
                onAddClick = if (onAddCategory != null) {
                    { showAddCategoryDialog = true }
                } else null
            )

            Spacer(Modifier.height(16.dp))
            RecordModeInputSection(
                mode = mode,
                timerMinutes = timerMinutes,
                onTimerMinutesChange = { timerMinutes = it },
                inputHours = inputHours,
                onInputHoursChange = { inputHours = it },
                inputMinutes = inputMinutes,
                onInputMinutesChange = { inputMinutes = it },
                startTimeMs = startTimeMs,
                endTimeMs = endTimeMs,
                eventTimeMs = eventTimeMs,
                rangeResult = rangeResult,
                timeFmt = timeFmt,
                inputCount = inputCount,
                onCountChange = { inputCount = it },
                onShowStartPicker = { showStartPicker = true },
                onShowEndPicker = { showEndPicker = true },
                onShowEventPicker = { showEventPicker = true }
            )

            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(PlannerRadius.innerItem),
                color = colors.cardElevated.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, colors.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PlannerRadius.innerItem))
                    .clickable { expandDetails = !expandDetails }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("세부 정보 (메모 · 사진 · 위치)", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        if (!expandDetails && detailSummary.isNotEmpty()) {
                            Text(detailSummary, style = MaterialTheme.typography.labelSmall, color = colors.primary)
                        }
                    }
                    Icon(
                        imageVector = if (expandDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expandDetails) "세부 정보 접기" else "세부 정보 펼치기",
                        tint = colors.textSecondary
                    )
                }
            }

            AnimatedVisibility(visible = expandDetails) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("메모 (선택)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    LocationRow(
                        isGpsDefaultEnabled = isGpsDefaultEnabled,
                        hasPermission = hasLocationPerm,
                        skipLocationOnce = skipLocationOnce,
                        locationState = locationState,
                        isFetchingLocation = isFetchingLocation,
                        onToggleGpsDefault = onToggleGpsDefault,
                        onFetchLocation = {
                            if (hasLocationPerm) onFetchLocation() else showLocationRationale = true
                        },
                        onSkipOnce = { skipLocationOnce = true },
                        onUndoSkipOnce = { skipLocationOnce = false },
                        onClearLocation = onClearLocation
                    )
                    if (!photoUri.isNullOrEmpty()) {
                        val file = remember(photoUri) { File(File(context.filesDir, "photos"), photoUri!!) }
                        if (file.exists()) {
                            Box(modifier = Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(12.dp))) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = "첨부 사진",
                                    modifier = Modifier.fillMaxWidth().height(132.dp),
                                    contentScale = ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { photoUri = null },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(48.dp)
                                        .background(colors.scrim, CircleShape)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "첨부 사진 삭제", tint = colors.white)
                                }
                            }
                        } else {
                            OutlinedButton(onClick = { showPhotoDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("사진 파일 없음 · 다시 첨부")
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showPhotoDialog = true },
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("사진 첨부")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            val canSubmit = selectedCategory.isNotBlank() && when (mode) {
                RecordMode.DURATION -> ((inputHours.toIntOrNull() ?: 0) * 60 + (inputMinutes.toIntOrNull() ?: 0)) > 0
                RecordMode.RANGE -> rangeResult.isValid
                RecordMode.COUNT -> inputCount > 0
                else -> true
            }

            Button(
                enabled = canSubmit,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val catDisplay = categories.firstOrNull { it.name == selectedCategory }?.displayName ?: selectedCategory
                    when (mode) {
                        RecordMode.TIMER -> {
                            onStartTimer(setOf(selectedCategory), catDisplay, note.trim(), timerMinutes, photoUri, selectedGoalId, null)
                        }
                        RecordMode.DURATION -> {
                            val totalMin = (inputHours.toIntOrNull() ?: 0) * 60 + (inputMinutes.toIntOrNull() ?: 0)
                            val endNow = TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())
                            val startCalc = endNow - totalMin * 60_000L
                            onSaveEntry(selectedCategory, totalMin * 60, note.trim(), startCalc, endNow, "DURATION", 0, photoUri, skipLocationOnce, selectedGoalId, null)
                        }
                        RecordMode.RANGE -> {
                            onSaveEntry(
                                selectedCategory,
                                rangeResult.durationMinutes * 60,
                                note.trim(),
                                rangeResult.effectiveStartMs,
                                rangeResult.effectiveEndMs,
                                "DURATION",
                                0,
                                photoUri,
                                skipLocationOnce,
                                selectedGoalId,
                                null
                            )
                        }
                        RecordMode.COUNT -> {
                            val ts = TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())
                            onSaveEntry(selectedCategory, 0, note.trim(), ts, ts, "COUNT", inputCount, photoUri, skipLocationOnce, selectedGoalId, null)
                        }
                        RecordMode.EVENT -> {
                            onSaveEntry(selectedCategory, 0, note.trim(), eventTimeMs, 0L, "EVENT", 0, photoUri, skipLocationOnce, selectedGoalId, null)
                        }
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(PlannerRadius.pill)
            ) {
                if (mode == RecordMode.TIMER) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("타이머 시작", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                } else {
                    Text("기록 저장", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
