package com.planner.tracker.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Template
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.screens.LocationRow
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.util.LocationResult
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class RecordMode(val label: String) {
    TIMER("타이머"),
    DURATION("시간입력"),
    RANGE("기간입력"),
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var selectedCategory by remember(initialCategory) {
        mutableStateOf(initialCategory ?: categories.firstOrNull()?.name.orEmpty())
    }
    LaunchedEffect(categories) {
        if (selectedCategory.isBlank() && categories.isNotEmpty()) {
            selectedCategory = categories.first().name
        }
    }
    var selectedGoalId by remember(initialGoalId) { mutableStateOf(initialGoalId) }

    var timerMinutes by remember { mutableStateOf("") }
    var inputHours by remember { mutableStateOf("") }
    var inputMinutes by remember { mutableStateOf("30") }
    var inputCount by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }
    var skipLocationOnce by remember { mutableStateOf(false) }
    var expandDetails by remember { mutableStateOf(false) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var tempPhotoPath by rememberSaveable { mutableStateOf("") }

    var startTimeMs by remember { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis() - 30 * 60_000L)) }
    var endTimeMs by remember { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())) }
    var eventTimeMs by remember { mutableLongStateOf(TimeUtils.bindTimeToDate(selectedDate, System.currentTimeMillis())) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showEventPicker by remember { mutableStateOf(false) }

    // Bind time pickers whenever selectedDate changes so entries land on the intended date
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
                val savedName = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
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

    if (showAddCategoryDialog && onAddCategory != null) {
        QuickAddCategoryDialog(
            existingCategories = categories,
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { display, hex, type ->
                val slug = onAddCategory(display, hex, type)
                selectedCategory = slug
                showAddCategoryDialog = false
            }
        )
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text("위치 권한 안내") },
            text = { Text("활동이 일어난 장소를 지도에 함께 기록하려면 위치 권한이 필요합니다. 언제든 설정에서 끌 수 있습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    showLocationRationale = false
                    locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }) { Text("권한 허용") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) { Text("나중에") }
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("빠른 기록", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(dateFmt.format(Date(selectedDate)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))

            // Mode selector tabs
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecordMode.entries.forEach { item ->
                    FilterChip(
                        selected = mode == item,
                        onClick = { mode = item },
                        label = { Text(item.label) }
                    )
                }
            }

            // Recent Templates quick fill
            if (templates.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.take(6).forEach { tmpl ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedCategory = tmpl.category
                                selectedGoalId = tmpl.goalId
                                note = tmpl.note
                                when (tmpl.entryType) {
                                    "COUNT" -> { mode = RecordMode.COUNT; inputCount = tmpl.defaultCount.coerceAtLeast(1) }
                                    "EVENT" -> mode = RecordMode.EVENT
                                    else -> {
                                        if (tmpl.durationMinutes > 0) {
                                            mode = RecordMode.DURATION
                                            inputHours = (tmpl.durationMinutes / 60).takeIf { it > 0 }?.toString().orEmpty()
                                            inputMinutes = (tmpl.durationMinutes % 60).toString()
                                        }
                                    }
                                }
                                onUseTemplate(tmpl)
                            },
                            label = { Text("⚡ ${tmpl.name}") }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Optional Goal linking
            if (goals.isNotEmpty()) {
                Text("목표 연결 (선택)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = selectedGoalId == null, onClick = { selectedGoalId = null }, label = { Text("미연결") })
                    goals.filter { it.status == "ACTIVE" }.forEach { g ->
                        FilterChip(
                            selected = selectedGoalId == g.id,
                            onClick = { selectedGoalId = g.id; selectedCategory = g.category },
                            label = { Text("🎯 ${g.displayTitle.ifBlank { g.category }}") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Step 1: Category Selector
            Text("카테고리", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            CategorySelector(
                categories = categories,
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
                onAddClick = if (onAddCategory != null) {
                    { showAddCategoryDialog = true }
                } else null
            )

            Spacer(Modifier.height(14.dp))

            // Mode-specific primary input
            when (mode) {
                RecordMode.TIMER -> {
                    OutlinedTextField(
                        value = timerMinutes,
                        onValueChange = { timerMinutes = it.filter { c -> c.isDigit() } },
                        label = { Text("목표 알람 시간(분, 선택 · 비우면 스톱워치)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("15", "25", "45", "60").forEach { min ->
                            FilterChip(selected = timerMinutes == min, onClick = { timerMinutes = min }, label = { Text("${min}분") })
                        }
                    }
                }
                RecordMode.DURATION -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inputHours,
                            onValueChange = { inputHours = it.filter { c -> c.isDigit() } },
                            label = { Text("시간") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = inputMinutes,
                            onValueChange = { inputMinutes = it.filter { c -> c.isDigit() } },
                            label = { Text("분") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 60, 90).forEach { m ->
                            FilterChip(
                                selected = false,
                                onClick = { inputHours = (m / 60).takeIf { it > 0 }?.toString().orEmpty(); inputMinutes = (m % 60).toString() },
                                label = { Text(TimeUtils.formatDurationMinutes(m)) }
                            )
                        }
                    }
                }
                RecordMode.RANGE -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showStartPicker = true }, modifier = Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("시작", style = MaterialTheme.typography.bodySmall)
                                Text(timeFmt.format(Date(startTimeMs)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                            }
                        }
                        OutlinedButton(onClick = { showEndPicker = true }, modifier = Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (rangeResult.crossedMidnight) "종료 (+1일)" else "종료", style = MaterialTheme.typography.bodySmall)
                                Text(timeFmt.format(Date(endTimeMs)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (rangeResult.isValid) {
                        Text(
                            text = "총 ${TimeUtils.formatDurationMinutes(rangeResult.durationMinutes)}" +
                                if (rangeResult.crossedMidnight) " · 자정 넘어 다음날로 계산 (+1일)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (rangeResult.crossedMidnight) Color(0xFFFFB74D) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("시작 시간과 종료 시간이 같습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                RecordMode.COUNT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (inputCount > 1) inputCount-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "감소", tint = Accent)
                        }
                        Text("${inputCount}회", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Accent, modifier = Modifier.padding(horizontal = 24.dp))
                        IconButton(onClick = { inputCount++ }) {
                            Icon(Icons.Default.Add, contentDescription = "증가", tint = Accent)
                        }
                    }
                }
                RecordMode.EVENT -> {
                    OutlinedButton(onClick = { showEventPicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("발생 시각: ${timeFmt.format(Date(eventTimeMs))}", fontWeight = FontWeight.Bold, color = Accent)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Step 2: Expandable optional details
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expandDetails = !expandDetails }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("세부 정보 추가 (메모 · 사진 · 위치)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(if (expandDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }

            AnimatedVisibility(visible = expandDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Box(modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))) {
                                AsyncImage(model = file, contentDescription = "첨부 사진", modifier = Modifier.fillMaxWidth().height(120.dp), contentScale = ContentScale.Crop)
                                IconButton(
                                    onClick = { photoUri = null },
                                    modifier = Modifier.align(Alignment.TopEnd).background(Color.Black.copy(alpha = 0.5f))
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "첨부 사진 삭제", tint = Color.White)
                                }
                            }
                        } else {
                            OutlinedButton(onClick = { showPhotoDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("사진 파일 없음 · 다시 첨부")
                            }
                        }
                    } else {
                        OutlinedButton(onClick = { showPhotoDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("사진 첨부")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val canSubmit = selectedCategory.isNotBlank() && when (mode) {
                RecordMode.DURATION -> ((inputHours.toIntOrNull() ?: 0) * 60 + (inputMinutes.toIntOrNull() ?: 0)) > 0
                RecordMode.RANGE -> rangeResult.isValid
                RecordMode.COUNT -> inputCount > 0
                else -> true
            }

            Button(
                enabled = canSubmit,
                onClick = {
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
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (mode == RecordMode.TIMER) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("타이머 시작", fontWeight = FontWeight.Bold)
                } else {
                    Text("기록 저장", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ShortTimerStopDialog(
    elapsedSeconds: Long,
    onSaveExactSeconds: () -> Unit,
    onSaveAsOneMinute: () -> Unit,
    onKeepRunning: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepRunning,
        title = { Text("1분 미만 기록 (${elapsedSeconds}초)") },
        text = { Text("짧은 활동이네요. 어떻게 저장할까요?") },
        confirmButton = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onSaveExactSeconds, modifier = Modifier.fillMaxWidth()) {
                    Text("${elapsedSeconds}초 그대로 저장", fontWeight = FontWeight.Bold, color = Accent)
                }
                TextButton(onClick = onSaveAsOneMinute, modifier = Modifier.fillMaxWidth()) {
                    Text("1분으로 저장")
                }
                TextButton(onClick = onKeepRunning, modifier = Modifier.fillMaxWidth()) {
                    Text("계속 측정하기")
                }
                TextButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) {
                    Text("저장하지 않고 버리기", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}
