package com.planner.tracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.planner.tracker.util.LocationResult
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.AlertDialog
import com.planner.tracker.data.Template
import com.planner.tracker.ui.components.PhotoActionDialog
import com.planner.tracker.ui.components.TemplateDialog
import com.planner.tracker.util.LocationHelper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.ui.components.CategorySelector
import com.planner.tracker.ui.components.EntryCard
import com.planner.tracker.ui.components.EntryDeleteConfirmDialog
import com.planner.tracker.ui.components.EntryEditDialog
import com.planner.tracker.ui.components.TimePickerDialogScreen
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    categories: List<CategoryEntity>,
    selectedDate: Long,
    onAddEntry: (String, Int, String, Long, Long, String, Int, String?, Double?, Double?, String?, Boolean) -> Unit,
    isTracking: Boolean = false,
    elapsedSeconds: Long = 0,
    alarmTriggered: Boolean = false,
    restoredNote: String = "",
    restoredCategories: Set<String> = emptySet(),
    restoredPhotoUri: String? = null,
    templates: List<Template> = emptyList(),
    onAddTemplate: (String, String, String, Int, String, Int, String?) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteTemplate: (Template) -> Unit = {},
    onUseTemplate: (Template) -> Unit = {},
    onStartTracking: (Set<String>, String, String, String, String?) -> Unit = { _, _, _, _, _ -> },
    onStopTrackingAndSave: (Set<String>, String, String?, Double?, Double?, String?, Boolean) -> Pair<Long, Long>? = { _, _, _, _, _, _, _ -> null },
    onCancelTracking: () -> Unit = {},
    onClearAlarm: () -> Unit = {},
    isGpsDefaultEnabled: Boolean = true,
    onSetGpsDefaultEnabled: (Boolean) -> Unit = {},
    locationState: LocationResult? = null,
    isFetchingLocation: Boolean = false,
    onFetchLocation: () -> Unit = {},
    onClearLocation: () -> Unit = {},
    dailyEntries: List<Entry> = emptyList(),
    onUpdateEntry: (Entry) -> Unit = {},
    onDeleteEntry: (Entry) -> Unit = {}
) {
    var editingEntry by remember { mutableStateOf<Entry?>(null) }
    var deletingEntry by remember { mutableStateOf<Entry?>(null) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showSaveCurrentTemplateDialog by remember { mutableStateOf(false) }
    var quickTemplateName by remember { mutableStateOf("") }
    var selectedCategory by remember(categories) { mutableStateOf(categories.firstOrNull()?.name ?: "") }
    var note by remember { mutableStateOf("") }

    val categoryInfoMap = remember(categories) { categories.associateBy { it.name } }
    val categoryDisplayStr = remember(selectedCategory, categoryInfoMap) {
        categoryInfoMap[selectedCategory]?.displayName ?: selectedCategory
    }

    LaunchedEffect(restoredCategories) {
        if (restoredCategories.isNotEmpty()) {
            selectedCategory = restoredCategories.firstOrNull() ?: selectedCategory
        }
    }

    LaunchedEffect(restoredNote) {
        if (restoredNote.isNotEmpty()) {
            note = restoredNote
        }
    }

    val context = LocalContext.current
    var selectedPhotoName by remember { mutableStateOf<String?>(null) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var tempPhotoPath by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(restoredPhotoUri) {
        if (restoredPhotoUri != null) {
            selectedPhotoName = restoredPhotoUri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success && tempPhotoPath.isNotEmpty()) {
            val tempFile = java.io.File(tempPhotoPath)
            if (tempFile.exists()) {
                val photosDir = java.io.File(context.filesDir, "photos")
                val finalFile = java.io.File(photosDir, "photo_${System.currentTimeMillis()}.jpg")
                if (tempFile.renameTo(finalFile)) {
                    selectedPhotoName = finalFile.name
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val photosDir = java.io.File(context.filesDir, "photos")
            if (!photosDir.exists()) photosDir.mkdirs()
            val finalFile = java.io.File(photosDir, "photo_${System.currentTimeMillis()}.jpg")
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    java.io.FileOutputStream(finalFile).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                selectedPhotoName = finalFile.name
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    val clearSelectedPhoto = {
        selectedPhotoName?.let { filename ->
            val file = java.io.File(java.io.File(context.filesDir, "photos"), filename)
            if (file.exists()) file.delete()
        }
        selectedPhotoName = null
    }

    if (showPhotoDialog) {
        PhotoActionDialog(
            onDismiss = { showPhotoDialog = false },
            onTakePhoto = {
                val photosDir = java.io.File(context.filesDir, "photos")
                if (!photosDir.exists()) photosDir.mkdirs()
                val tempFile = java.io.File(photosDir, "temp_${System.currentTimeMillis()}.jpg")
                tempPhotoPath = tempFile.absolutePath
                val authority = "${context.packageName}.fileprovider"
                val providerUri = androidx.core.content.FileProvider.getUriForFile(context, authority, tempFile)
                cameraLauncher.launch(providerUri)
            },
            onPickPhoto = {
                galleryLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }
    var startTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var endTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var durationH by remember { mutableStateOf("") }
    var durationM by remember { mutableStateOf("") }
    var directInputSubMode by remember { mutableStateOf(0) } // 0: 소요시간, 1: 기간, 2: 이벤트, 3: 횟수
    var eventTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showEventTimePicker by remember { mutableStateOf(false) }
    var timerMinutes by remember { mutableStateOf("") }
    var showAlarmDialog by remember { mutableStateOf(false) }
    var inputMode by remember { mutableStateOf(false) }
    var countValue by remember { mutableStateOf("1") }
    val cal = remember { Calendar.getInstance() }

    var skipLocationOnce by remember { mutableStateOf(false) }
    var hasLocationPermission by remember { mutableStateOf(LocationHelper.hasLocationPermission(context)) }

    // ─── 위치 권한 launcher ────────────────────────────────────────────────────
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        hasLocationPermission = granted || LocationHelper.hasLocationPermission(context)
        if (hasLocationPermission) {
            skipLocationOnce = false
            onFetchLocation()
        }
    }

    val requestOrFetchLocation = {
        hasLocationPermission = LocationHelper.hasLocationPermission(context)
        if (hasLocationPermission) {
            skipLocationOnce = false
            onFetchLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(isGpsDefaultEnabled, hasLocationPermission) {
        if (isGpsDefaultEnabled && !skipLocationOnce && hasLocationPermission && locationState == null && !isFetchingLocation) {
            onFetchLocation()
        }
    }

    val renderLocationRow: @Composable () -> Unit = {
        LocationRow(
            isGpsDefaultEnabled = isGpsDefaultEnabled,
            hasPermission = hasLocationPermission,
            skipLocationOnce = skipLocationOnce,
            locationState = locationState,
            isFetchingLocation = isFetchingLocation,
            onToggleGpsDefault = { enabled ->
                skipLocationOnce = false
                onSetGpsDefaultEnabled(enabled)
                if (enabled && !LocationHelper.hasLocationPermission(context)) {
                    requestOrFetchLocation()
                }
            },
            onFetchLocation = requestOrFetchLocation,
            onSkipOnce = { skipLocationOnce = true },
            onUndoSkipOnce = {
                skipLocationOnce = false
                if (locationState == null) requestOrFetchLocation()
            },
            onClearLocation = onClearLocation
        )
    }

    LaunchedEffect(Unit) {
        val nowCal = Calendar.getInstance()
        val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
        val currentMin = nowCal.get(Calendar.MINUTE)
        cal.timeInMillis = selectedDate
        cal.set(Calendar.HOUR_OF_DAY, currentHour)
        cal.set(Calendar.MINUTE, currentMin)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        endTime = cal.timeInMillis
        eventTime = cal.timeInMillis
        cal.add(Calendar.HOUR, -1)
        startTime = cal.timeInMillis
    }

    LaunchedEffect(alarmTriggered) {
        if (alarmTriggered) showAlarmDialog = true
    }

    LaunchedEffect(selectedCategory, categoryInfoMap) {
        val catType = categoryInfoMap[selectedCategory]?.entryType ?: "DURATION"
        when (catType) {
            "COUNT" -> { inputMode = true; directInputSubMode = 3 }
            "DURATION" -> { inputMode = false; directInputSubMode = 0 }
            "BOTH" -> { inputMode = false; directInputSubMode = 0 }
        }
    }

    fun calcMinutesFromTimestamps(): Int {
        if (inputMode && directInputSubMode == 0) {
            val dh = durationH.toIntOrNull() ?: 0
            val dm = durationM.toIntOrNull() ?: 0
            return dh * 60 + dm
        }
        if (startTime > 0 && endTime > 0 && endTime > startTime) {
            return ((endTime - startTime) / 60000).toInt()
        }
        return 0
    }

    if (showStartTimePicker) {
        val now = Calendar.getInstance().apply { timeInMillis = startTime }
        TimePickerDialogScreen(
            currentHour = now.get(Calendar.HOUR_OF_DAY),
            currentMinute = now.get(Calendar.MINUTE),
            onTimeSelected = { h, m ->
                cal.timeInMillis = startTime
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                startTime = cal.timeInMillis
                showStartTimePicker = false
            },
            onDismiss = { showStartTimePicker = false }
        )
    }

    if (showEndTimePicker) {
        val now = Calendar.getInstance().apply { timeInMillis = endTime }
        TimePickerDialogScreen(
            currentHour = now.get(Calendar.HOUR_OF_DAY),
            currentMinute = now.get(Calendar.MINUTE),
            onTimeSelected = { h, m ->
                cal.timeInMillis = endTime
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                endTime = cal.timeInMillis
                showEndTimePicker = false
            },
            onDismiss = { showEndTimePicker = false }
        )
    }

    if (showEventTimePicker) {
        val now = Calendar.getInstance().apply { timeInMillis = eventTime }
        TimePickerDialogScreen(
            currentHour = now.get(Calendar.HOUR_OF_DAY),
            currentMinute = now.get(Calendar.MINUTE),
            onTimeSelected = { h, m ->
                cal.timeInMillis = eventTime
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                eventTime = cal.timeInMillis
                showEventTimePicker = false
            },
            onDismiss = { showEventTimePicker = false }
        )
    }

    if (alarmTriggered && showAlarmDialog) {
        AlertDialog(
            onDismissRequest = { showAlarmDialog = false; onClearAlarm() },
            title = { Text("⏰ 타이머 완료") },
            text = { Text("설정한 ${timerMinutes}분이 지났습니다!") },
            confirmButton = { TextButton(onClick = { showAlarmDialog = false; onClearAlarm() }) { Text("확인") } }
        )
    }

    editingEntry?.let { target ->
        EntryEditDialog(
            entry = target,
            categories = categories,
            onDismiss = { editingEntry = null },
            onConfirm = { updated ->
                onUpdateEntry(updated)
                editingEntry = null
                android.widget.Toast.makeText(context, "기록이 수정되었습니다", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    deletingEntry?.let { target ->
        EntryDeleteConfirmDialog(
            entry = target,
            categoryInfoMap = categoryInfoMap,
            onDismiss = { deletingEntry = null },
            onConfirm = {
                onDeleteEntry(target)
                deletingEntry = null
                android.widget.Toast.makeText(context, "기록이 삭제되었습니다", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showSaveCurrentTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveCurrentTemplateDialog = false },
            title = { Text("현재 입력을 템플릿으로 저장") },
            text = {
                OutlinedTextField(
                    value = quickTemplateName,
                    onValueChange = { quickTemplateName = it },
                    label = { Text("템플릿 이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val tName = quickTemplateName.trim()
                    if (tName.isNotEmpty() && selectedCategory.isNotEmpty()) {
                        val tType = when {
                            inputMode && directInputSubMode == 3 -> "COUNT"
                            inputMode && directInputSubMode == 2 -> "EVENT"
                            else -> "DURATION"
                        }
                        val tMins = if (tType == "DURATION") {
                            if (inputMode) calcMinutesFromTimestamps() else (timerMinutes.toIntOrNull() ?: 0)
                        } else 0
                        val tCount = if (tType == "COUNT") (countValue.toIntOrNull() ?: 1).coerceAtLeast(1) else 1
                        val tLoc = if (skipLocationOnce) null else locationState?.locationName
                        onAddTemplate(tName, selectedCategory, note.trim(), tMins, tType, tCount, tLoc)
                        android.widget.Toast.makeText(context, "템플릿이 저장되었습니다", android.widget.Toast.LENGTH_SHORT).show()
                        quickTemplateName = ""
                        showSaveCurrentTemplateDialog = false
                    }
                }) { Text("저장") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveCurrentTemplateDialog = false }) { Text("취소") }
            }
        )
    }

    if (showTemplateDialog) {
        TemplateDialog(
            templates = templates,
            categories = categories,
            onSelect = { tmpl ->
                selectedCategory = tmpl.category
                note = tmpl.note
                when (tmpl.entryType) {
                    "COUNT" -> {
                        inputMode = true
                        directInputSubMode = 3
                        countValue = tmpl.defaultCount.coerceAtLeast(1).toString()
                    }
                    "EVENT" -> {
                        inputMode = true
                        directInputSubMode = 2
                    }
                    else -> {
                        if (tmpl.durationMinutes > 0) {
                            val h = tmpl.durationMinutes / 60
                            val m = tmpl.durationMinutes % 60
                            durationH = if (h > 0) h.toString() else ""
                            durationM = if (m > 0) m.toString() else ""
                            timerMinutes = tmpl.durationMinutes.toString()
                        }
                    }
                }
                if (!tmpl.locationName.isNullOrBlank()) {
                    android.widget.Toast.makeText(context, "📍 ${tmpl.locationName} 템플릿 적용", android.widget.Toast.LENGTH_SHORT).show()
                }
                onUseTemplate(tmpl)
                showTemplateDialog = false
            },
            onAdd = onAddTemplate,
            onDelete = onDeleteTemplate,
            onDismiss = { showTemplateDialog = false }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        // ── 상단 고정 입력/측정 패널 ──
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (isTracking) {
                    // 측정 중 대시보드
                    val displaySeconds = if (timerMinutes.toIntOrNull() ?: 0 > 0) {
                        val totalSecs = (timerMinutes.toIntOrNull() ?: 0) * 60
                        maxOf(0L, totalSecs - elapsedSeconds)
                    } else {
                        elapsedSeconds
                    }
                    val bH = displaySeconds / 3600; val bM = (displaySeconds % 3600) / 60; val bS = displaySeconds % 60
                    Text(text = "⏱ [$categoryDisplayStr] 측정 중", color = Accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = String.format("%02d:%02d:%02d", bH, bM, bS),
                        color = Accent,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note, onValueChange = { note = it },
                        label = { Text("메모 (선택사항)") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { showPhotoDialog = true }) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = "사진 추가", tint = Accent)
                            }
                        }
                    )
                    if (selectedPhotoName != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val file = remember(selectedPhotoName) {
                                java.io.File(java.io.File(context.filesDir, "photos"), selectedPhotoName!!)
                            }
                            if (file.exists()) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = "첨부 사진",
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("사진 첨부됨", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { clearSelectedPhoto() }) {
                                    Icon(Icons.Default.Close, contentDescription = "삭제", tint = Accent)
                                }
                            } else {
                                selectedPhotoName = null
                            }
                        }
                    }
                    // ─── 위치 버튼 (타이머 모드) ───────────────────────────────────
                    Spacer(modifier = Modifier.height(8.dp))
                    renderLocationRow()
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val timestamps = onStopTrackingAndSave(
                                if (selectedCategory.isNotEmpty()) setOf(selectedCategory) else emptySet(),
                                note,
                                selectedPhotoName,
                                if (skipLocationOnce) null else locationState?.latitude,
                                if (skipLocationOnce) null else locationState?.longitude,
                                if (skipLocationOnce) null else locationState?.locationName,
                                skipLocationOnce
                            )
                            if (timestamps != null) {
                                note = ""
                                selectedPhotoName = null
                                skipLocationOnce = false
                                if (isGpsDefaultEnabled && hasLocationPermission) onFetchLocation() else onClearLocation()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("종료 및 저장")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onCancelTracking(); clearSelectedPhoto() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Accent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("측정 취소", color = Accent)
                    }
                } else {
                    // 기록 추가 입력 패널
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("활동 카테고리", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                quickTemplateName = categoryDisplayStr
                                showSaveCurrentTemplateDialog = true
                            }) {
                                Text("현재 저장", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { showTemplateDialog = true }) {
                                Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp), tint = Accent)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("템플릿", style = MaterialTheme.typography.bodySmall, color = Accent)
                            }
                        }
                    }
                    CategorySelector(categories = categories, selected = selectedCategory, onSelect = { selectedCategory = it })
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { inputMode = false }, colors = ButtonDefaults.textButtonColors(contentColor = if (!inputMode) Accent else MaterialTheme.colorScheme.onSurfaceVariant)) {
                            Text("실시간 측정", fontWeight = if (!inputMode) FontWeight.Bold else FontWeight.Normal)
                        }
                        TextButton(onClick = { inputMode = true }, colors = ButtonDefaults.textButtonColors(contentColor = if (inputMode) Accent else MaterialTheme.colorScheme.onSurfaceVariant)) {
                            Text("직접 입력", fontWeight = if (inputMode) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    if (inputMode) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { directInputSubMode = 0 }, colors = ButtonDefaults.textButtonColors(contentColor = if (directInputSubMode == 0) Accent else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text("소요 시간", fontWeight = if (directInputSubMode == 0) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { directInputSubMode = 1 }, colors = ButtonDefaults.textButtonColors(contentColor = if (directInputSubMode == 1) Accent else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text("기간", fontWeight = if (directInputSubMode == 1) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { directInputSubMode = 2 }, colors = ButtonDefaults.textButtonColors(contentColor = if (directInputSubMode == 2) Accent else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text("이벤트", fontWeight = if (directInputSubMode == 2) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { directInputSubMode = 3 }, colors = ButtonDefaults.textButtonColors(contentColor = if (directInputSubMode == 3) Accent else MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text("횟수", fontWeight = if (directInputSubMode == 3) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (directInputSubMode == 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = durationH, onValueChange = { durationH = it }, label = { Text("시간") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = durationM, onValueChange = { durationM = it }, label = { Text("분") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            }
                        } else if (directInputSubMode == 3) {
                            val count = countValue.toIntOrNull() ?: 1
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                IconButton(onClick = {
                                    val v = (countValue.toIntOrNull() ?: 1) - 1
                                    if (v >= 0) countValue = v.toString()
                                }) {
                                    Icon(Icons.Default.Remove, "감소", tint = Accent)
                                }
                                Text(text = if (count > 0) "${count}회" else "0회", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineMedium, color = Accent, modifier = Modifier.padding(horizontal = 24.dp))
                                IconButton(onClick = {
                                    countValue = ((countValue.toIntOrNull() ?: 0) + 1).toString()
                                }) {
                                    Icon(Icons.Default.Add, "증가", tint = Accent)
                                }
                            }
                        } else if (directInputSubMode == 1) {
                            val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showStartTimePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("시작 시간", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(timeFormat.format(Date(startTime)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { showEndTimePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("종료 시간", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(timeFormat.format(Date(endTime)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                                    }
                                }
                            }
                        } else {
                            val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showEventTimePicker = true },
                                    modifier = Modifier.width(180.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("발생 시간", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(timeFormat.format(Date(eventTime)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (directInputSubMode != 2 && directInputSubMode != 3) {
                            val minutes = calcMinutesFromTimestamps()
                            Text(text = if (minutes > 0) "소요 시간: ${minutes / 60}시간 ${minutes % 60}분" else "시간을 입력하세요", color = if (minutes > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (minutes > 0) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        OutlinedTextField(
                            value = note, onValueChange = { note = it },
                            label = { Text("메모 (선택사항)") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showPhotoDialog = true }) {
                                    Icon(Icons.Default.AddAPhoto, contentDescription = "사진 추가", tint = Accent)
                                }
                            }
                        )
                        if (selectedPhotoName != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val file = remember(selectedPhotoName) {
                                    java.io.File(java.io.File(context.filesDir, "photos"), selectedPhotoName!!)
                                }
                                if (file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "첨부 사진",
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("사진 첨부됨", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { clearSelectedPhoto() }) {
                                        Icon(Icons.Default.Close, contentDescription = "삭제", tint = Accent)
                                    }
                                } else {
                                    selectedPhotoName = null
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        renderLocationRow()
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = {
                            val cat = selectedCategory
                            if (cat.isEmpty()) {
                                android.widget.Toast.makeText(context, "카테고리를 선택해주세요", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                val lat = if (skipLocationOnce) null else locationState?.latitude
                                val lng = if (skipLocationOnce) null else locationState?.longitude
                                val locName = if (skipLocationOnce) null else locationState?.locationName
                                val skipAuto = skipLocationOnce
                                val resetAfterSave = {
                                    skipLocationOnce = false
                                    if (isGpsDefaultEnabled && hasLocationPermission) onFetchLocation() else onClearLocation()
                                }
                                if (directInputSubMode == 2) {
                                    onAddEntry(cat, 0, note, eventTime, 0L, "EVENT", 0, selectedPhotoName, lat, lng, locName, skipAuto)
                                    note = ""; selectedPhotoName = null; resetAfterSave()
                                    android.widget.Toast.makeText(context, "기록이 저장되었습니다", android.widget.Toast.LENGTH_SHORT).show()
                                } else if (directInputSubMode == 3) {
                                    val cnt = countValue.toIntOrNull() ?: 0
                                    if (cnt > 0) {
                                        onAddEntry(cat, 0, note, 0L, 0L, "COUNT", cnt, selectedPhotoName, lat, lng, locName, skipAuto)
                                        note = ""; countValue = "1"; selectedPhotoName = null; resetAfterSave()
                                        android.widget.Toast.makeText(context, "기록이 저장되었습니다", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(context, "1회 이상 입력해주세요", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    val mins = calcMinutesFromTimestamps()
                                    if (mins > 0) {
                                        if (directInputSubMode == 0) {
                                            onAddEntry(cat, mins, note, 0L, 0L, "DURATION", 0, selectedPhotoName, lat, lng, locName, skipAuto)
                                        } else {
                                            onAddEntry(cat, mins, note, startTime, endTime, "DURATION", 0, selectedPhotoName, lat, lng, locName, skipAuto)
                                        }
                                        durationH = ""; durationM = ""; note = ""; selectedPhotoName = null; resetAfterSave()
                                        android.widget.Toast.makeText(context, "기록이 저장되었습니다", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        android.widget.Toast.makeText(context, "1분 이상의 시간을 입력해주세요", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = Accent), modifier = Modifier.fillMaxWidth()) {
                            Text("저장")
                        }
                    } else {
                        // 실시간 측정 모드
                        val isToday = remember(selectedDate) {
                            val c1 = Calendar.getInstance().apply { timeInMillis = selectedDate }
                            val c2 = Calendar.getInstance()
                            c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
                        }
                        if (!isToday) {
                            Text(
                                text = "※ 실시간 측정은 오늘 날짜로 기록됩니다",
                                style = MaterialTheme.typography.bodySmall,
                                color = Accent,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        val h = elapsedSeconds / 3600; val m = (elapsedSeconds % 3600) / 60; val s = elapsedSeconds % 60
                        val timerProgress = if (timerMinutes.toIntOrNull() ?: 0 > 0) elapsedSeconds.toFloat() / ((timerMinutes.toIntOrNull() ?: 1) * 60) else 0f
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            if ((timerMinutes.toIntOrNull() ?: 0) > 0) {
                                Canvas(modifier = Modifier.size(140.dp)) {
                                    val stroke = 8f
                                    val sz = this.size
                                    drawArc(color = Accent.copy(alpha = 0.15f), startAngle = -90f, sweepAngle = 360f, useCenter = false, style = Stroke(width = stroke, cap = StrokeCap.Round), size = Size(sz.width - stroke, sz.height - stroke), topLeft = Offset(stroke / 2f, stroke / 2f))
                                    drawArc(color = Accent, startAngle = -90f, sweepAngle = (timerProgress.coerceIn(0f, 1f) * 360f), useCenter = false, style = Stroke(width = stroke, cap = StrokeCap.Round), size = Size(sz.width - stroke, sz.height - stroke), topLeft = Offset(stroke / 2f, stroke / 2f))
                                }
                            }
                            Text(text = "⏱ ${String.format("%02d:%02d:%02d", h, m, s)}", color = Accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineLarge)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = timerMinutes, onValueChange = { timerMinutes = it.filter { c -> c.isDigit() } }, label = { Text("알림 타이머 설정 (분)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true, enabled = !isTracking)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = note, onValueChange = { note = it },
                            label = { Text("메모 (선택사항)") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showPhotoDialog = true }) {
                                    Icon(Icons.Default.AddAPhoto, contentDescription = "사진 추가", tint = Accent)
                                }
                            }
                        )
                        if (selectedPhotoName != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val file = remember(selectedPhotoName) {
                                    java.io.File(java.io.File(context.filesDir, "photos"), selectedPhotoName!!)
                                }
                                if (file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "첨부 사진",
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("사진 첨부됨", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { clearSelectedPhoto() }) {
                                        Icon(Icons.Default.Close, contentDescription = "삭제", tint = Accent)
                                    }
                                } else {
                                    selectedPhotoName = null
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        renderLocationRow()
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = {
                            if (isGpsDefaultEnabled && !skipLocationOnce && locationState == null && hasLocationPermission && !isFetchingLocation) {
                                onFetchLocation()
                            }
                            val now = Calendar.getInstance()
                            cal.timeInMillis = System.currentTimeMillis()
                            cal.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
                            cal.set(Calendar.MINUTE, now.get(Calendar.MINUTE))
                            cal.set(Calendar.SECOND, 0)
                            cal.set(Calendar.MILLISECOND, 0)
                            startTime = cal.timeInMillis
                            onStartTracking(if (selectedCategory.isNotEmpty()) setOf(selectedCategory) else emptySet(), categoryDisplayStr, note, timerMinutes, selectedPhotoName)
                        }, colors = ButtonDefaults.buttonColors(containerColor = Accent), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("시작")
                        }
                    }
                }
            }
        }

        if (dailyEntries.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "기록 내역 (${dailyEntries.size}건)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "항목을 눌러 수정",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    dailyEntries.forEach { entry ->
                        EntryCard(
                            entry = entry,
                            categoryInfo = categoryInfoMap,
                            isSelected = true,
                            onEdit = { editingEntry = entry },
                            onDelete = { deletingEntry = entry },
                            onIncrement = if (entry.count > 0) {{ onUpdateEntry(entry.copy(count = entry.count + 1)) }} else null,
                            onDecrement = if (entry.count > 0 && entry.count > 1) {{ onUpdateEntry(entry.copy(count = entry.count - 1)) }} else null,
                            modifier = Modifier.clickable { editingEntry = entry }
                        )
                    }
                }
            }
        }
    }
}


// ─── 위치 행 Composable ────────────────────────────────────────────────────────
@Composable
private fun LocationRow(
    isGpsDefaultEnabled: Boolean,
    hasPermission: Boolean,
    skipLocationOnce: Boolean,
    locationState: LocationResult?,
    isFetchingLocation: Boolean,
    onToggleGpsDefault: (Boolean) -> Unit,
    onFetchLocation: () -> Unit,
    onSkipOnce: () -> Unit,
    onUndoSkipOnce: () -> Unit,
    onClearLocation: () -> Unit
) {
    val active = isGpsDefaultEnabled && !skipLocationOnce && locationState != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (active || (isGpsDefaultEnabled && !skipLocationOnce)) Icons.Default.LocationOn else Icons.Default.LocationOff,
            contentDescription = "GPS 위치",
            tint = if (active) Color(0xFF4CAF50)
            else if (isGpsDefaultEnabled && !skipLocationOnce) Accent
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    !isGpsDefaultEnabled && locationState == null -> "GPS 기본 기록 꺼짐"
                    skipLocationOnce -> "이번 기록 위치 제외됨"
                    isGpsDefaultEnabled && !hasPermission -> "GPS 위치 권한 필요"
                    isFetchingLocation -> "📍 GPS 위치 확인 중..."
                    locationState != null -> "📍 ${locationState.locationName ?: String.format(Locale.US, "%.4f, %.4f", locationState.latitude, locationState.longitude)}"
                    else -> "📍 GPS 위치 대기 중"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (active || isFetchingLocation) 1f else 0.7f),
                maxLines = 1
            )
            Text(
                text = if (isGpsDefaultEnabled) "GPS 기본 기록 ON" else "수동 기록 모드",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isGpsDefaultEnabled) {
            if (!hasPermission) {
                TextButton(
                    onClick = onFetchLocation,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("권한", style = MaterialTheme.typography.labelSmall)
                }
            } else if (skipLocationOnce) {
                TextButton(
                    onClick = onUndoSkipOnce,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("포함", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                IconButton(
                    onClick = onFetchLocation,
                    enabled = !isFetchingLocation,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "위치 새로고침", modifier = Modifier.size(16.dp))
                }
                if (locationState != null) {
                    IconButton(onClick = onSkipOnce, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "이번 기록 위치 제외", modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else {
            if (locationState != null) {
                IconButton(onClick = onClearLocation, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "위치 지우기", modifier = Modifier.size(16.dp))
                }
            } else {
                TextButton(
                    onClick = onFetchLocation,
                    enabled = !isFetchingLocation,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("추가", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Switch(
            checked = isGpsDefaultEnabled,
            onCheckedChange = onToggleGpsDefault
        )
    }
}
