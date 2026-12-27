package com.planner.tracker.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import com.planner.tracker.util.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditDialog(
    entry: Entry,
    categories: List<CategoryEntity>,
    goals: List<Goal> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Entry) -> Unit
) {
    var editCat by remember(entry) { mutableStateOf(entry.category) }
    var editNote by remember(entry) { mutableStateOf(entry.note) }
    var editGoalId by remember(entry) { mutableStateOf(entry.goalId) }

    val isEvent = entry.entryType == "EVENT"
    val isCount = entry.entryType == "COUNT" || (entry.entryType != "EVENT" && entry.count > 0 && entry.effectiveDurationSeconds == 0)
    val hasStartEndRange = entry.startTime > 0 && entry.endTime > 0
    val origSec = entry.effectiveDurationSeconds

    var editCount by remember(entry) { mutableIntStateOf(if (entry.count > 0) entry.count else 1) }
    var editHours by remember(entry) { mutableStateOf(if (origSec / 3600 > 0) (origSec / 3600).toString() else "") }
    var editMinsOnly by remember(entry) { mutableStateOf(((origSec % 3600) / 60).toString()) }
    var durationTouched by remember(entry) { mutableStateOf(false) }

    var editStartTime by remember(entry) { mutableLongStateOf(if (entry.startTime > 0) entry.startTime else entry.date) }
    var editEndTime by remember(entry) { mutableLongStateOf(if (entry.endTime > 0) entry.endTime else entry.date) }
    var rangeTouched by remember(entry) { mutableStateOf(false) }
    var showEditStartTimePicker by remember { mutableStateOf(false) }
    var showEditEndTimePicker by remember { mutableStateOf(false) }
    val cal = remember { Calendar.getInstance() }

    val rangeResult = remember(editStartTime, editEndTime, hasStartEndRange) {
        if (hasStartEndRange) TimeUtils.resolveRange(editStartTime, editEndTime) else null
    }
    val canSave = when {
        isEvent || isCount -> true
        hasStartEndRange && rangeTouched -> rangeResult?.isValid == true
        else -> true
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = PlannerTheme.colors
    var editPhotoUri by remember(entry) { mutableStateOf(entry.photoUri) }
    var editLatitude by remember(entry) { mutableStateOf(entry.latitude) }
    var editLongitude by remember(entry) { mutableStateOf(entry.longitude) }
    var editLocationName by remember(entry) { mutableStateOf(entry.locationName) }
    var isFetchingEditLoc by remember { mutableStateOf(false) }
    var showPhotoDialog by remember { mutableStateOf(false) }
    var tempPhotoPath by rememberSaveable { mutableStateOf("") }
    val newPhotosCreated = remember { mutableStateListOf<String>() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                isFetchingEditLoc = true
                val res = LocationHelper.getCurrentLocation(context)
                if (res != null) {
                    editLatitude = res.latitude
                    editLongitude = res.longitude
                    editLocationName = res.locationName ?: String.format(Locale.US, "%.4f, %.4f", res.latitude, res.longitude)
                } else {
                    Toast.makeText(context, "현재 위치를 가져오지 못했습니다.", Toast.LENGTH_SHORT).show()
                }
                isFetchingEditLoc = false
            }
        } else {
            Toast.makeText(context, "위치 권한이 거부되어 좌표를 가져올 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && tempPhotoPath.isNotEmpty()) {
            val tempFile = File(tempPhotoPath)
            if (tempFile.exists()) {
                val photosDir = File(context.filesDir, "photos")
                val finalFile = File(photosDir, "photo_${System.currentTimeMillis()}.jpg")
                if (tempFile.renameTo(finalFile)) {
                    editPhotoUri = finalFile.name
                    newPhotosCreated.add(finalFile.name)
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedName = withContext(Dispatchers.IO) {
                    val photosDir = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }
                    val finalFile = File(photosDir, "photo_${System.currentTimeMillis()}.jpg")
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(finalFile).use { output -> input.copyTo(output) }
                        }
                        finalFile.name
                    } catch (_: Exception) {
                        if (finalFile.exists()) finalFile.delete()
                        null
                    }
                }
                if (savedName != null) {
                    editPhotoUri = savedName
                    newPhotosCreated.add(savedName)
                } else {
                    Toast.makeText(context, "사진을 불러오지 못했습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val dismissAction = {
        newPhotosCreated.forEach { filename ->
            val file = File(File(context.filesDir, "photos"), filename)
            if (file.exists()) file.delete()
        }
        onDismiss()
    }

    if (showPhotoDialog) {
        PhotoActionDialog(
            onDismiss = { showPhotoDialog = false },
            onTakePhoto = {
                val photosDir = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }
                val tempFile = File(photosDir, "temp_${System.currentTimeMillis()}.jpg")
                tempPhotoPath = tempFile.absolutePath
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                cameraLauncher.launch(uri)
            },
            onPickPhoto = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    if (showEditStartTimePicker) {
        val now = Calendar.getInstance().apply { timeInMillis = editStartTime }
        TimePickerDialogScreen(
            currentHour = now.get(Calendar.HOUR_OF_DAY),
            currentMinute = now.get(Calendar.MINUTE),
            onTimeSelected = { h, m ->
                cal.timeInMillis = editStartTime
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                editStartTime = cal.timeInMillis
                rangeTouched = true
                showEditStartTimePicker = false
            },
            onDismiss = { showEditStartTimePicker = false }
        )
    }

    if (showEditEndTimePicker) {
        val now = Calendar.getInstance().apply { timeInMillis = editEndTime }
        TimePickerDialogScreen(
            currentHour = now.get(Calendar.HOUR_OF_DAY),
            currentMinute = now.get(Calendar.MINUTE),
            onTimeSelected = { h, m ->
                cal.timeInMillis = editStartTime
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                editEndTime = cal.timeInMillis
                rangeTouched = true
                showEditEndTimePicker = false
            },
            onDismiss = { showEditEndTimePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = dismissAction,
        shape = RoundedCornerShape(PlannerRadius.sheet),
        containerColor = colors.card,
        title = { Text("항목 수정", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("카테고리 변경", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                CategorySelector(categories = categories, selected = editCat, onSelect = { editCat = it })

                if (goals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("연결된 목표", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = editGoalId == null,
                            onClick = { editGoalId = null },
                            label = { Text("없음") }
                        )
                        goals.forEach { g ->
                            FilterChip(
                                selected = editGoalId == g.id,
                                onClick = { editGoalId = g.id },
                                label = { Text(g.displayTitle.ifBlank { g.category }) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                if (isEvent) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedButton(onClick = { showEditStartTimePicker = true }, modifier = Modifier.width(180.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("발생 시간", style = MaterialTheme.typography.bodySmall)
                                Text(timeFormat.format(Date(editStartTime)), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                            }
                        }
                    }
                } else if (isCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (editCount > 1) editCount-- }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Remove, contentDescription = "횟수 감소", tint = colors.textSecondary)
                        }
                        Text("${editCount}회", style = MaterialTheme.typography.headlineSmall.tabular(), fontWeight = FontWeight.Bold, color = colors.primary, modifier = Modifier.padding(horizontal = 16.dp))
                        IconButton(onClick = { editCount++ }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "횟수 증가", tint = colors.primary)
                        }
                    }
                } else if (hasStartEndRange) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { showEditStartTimePicker = true }, modifier = Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("시작", style = MaterialTheme.typography.bodySmall)
                                Text(timeFormat.format(Date(editStartTime)), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                            }
                        }
                        OutlinedButton(onClick = { showEditEndTimePicker = true }, modifier = Modifier.weight(1f)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (rangeResult?.crossedMidnight == true) "종료 (+1일)" else "종료", style = MaterialTheme.typography.bodySmall)
                                Text(timeFormat.format(Date(editEndTime)), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                            }
                        }
                    }
                    if (rangeResult != null) {
                        if (rangeResult.isValid) {
                            Text(
                                text = "총 ${TimeUtils.formatDurationMinutes(rangeResult.durationMinutes)}" +
                                    if (rangeResult.crossedMidnight) " · 자정 경과 (+1일 적용)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (rangeResult.crossedMidnight) colors.warning else colors.textSecondary
                            )
                        } else if (rangeTouched) {
                            Text(
                                text = "시작 시간과 종료 시간이 같습니다.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = editHours,
                            onValueChange = { editHours = it.filter { c -> c.isDigit() }; durationTouched = true },
                            label = { Text("시간") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = editMinsOnly,
                            onValueChange = { editMinsOnly = it.filter { c -> c.isDigit() }; durationTouched = true },
                            label = { Text("분") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text("메모") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("위치 정보", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row {
                        TextButton(
                            enabled = !isFetchingEditLoc,
                            onClick = {
                                val perm = android.Manifest.permission.ACCESS_FINE_LOCATION
                                if (ContextCompat.checkSelfPermission(context, perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    scope.launch {
                                        isFetchingEditLoc = true
                                        val res = LocationHelper.getCurrentLocation(context)
                                        if (res != null) {
                                            editLatitude = res.latitude
                                            editLongitude = res.longitude
                                            editLocationName = res.locationName ?: String.format(Locale.US, "%.4f, %.4f", res.latitude, res.longitude)
                                        }
                                        isFetchingEditLoc = false
                                    }
                                } else {
                                    locationPermissionLauncher.launch(perm)
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.success)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFetchingEditLoc) "가져오는 중..." else "현재 위치")
                        }
                        if (!editLocationName.isNullOrBlank() || editLatitude != null) {
                            IconButton(onClick = {
                                editLatitude = null; editLongitude = null; editLocationName = null
                            }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "위치 삭제")
                            }
                        }
                    }
                }
                if (!editLocationName.isNullOrBlank() || editLatitude != null) {
                    OutlinedTextField(
                        value = editLocationName.orEmpty(),
                        onValueChange = { editLocationName = it },
                        label = { Text("장소 이름") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("사진 첨부", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                if (!editPhotoUri.isNullOrEmpty()) {
                    val photoFile = remember(editPhotoUri) {
                        File(File(context.filesDir, "photos"), editPhotoUri!!)
                    }
                    if (photoFile.exists()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = "첨부 사진",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = { editPhotoUri = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(48.dp)
                                    .background(colors.scrim, CircleShape)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "사진 삭제", tint = colors.white)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showPhotoDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("원본 사진 파일 없음 · 다시 첨부")
                        }
                    }
                } else {
                    OutlinedButton(onClick = { showPhotoDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("사진 추가")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val cleanLoc = editLocationName?.trim()?.takeIf { it.isNotEmpty() }
                    val now = System.currentTimeMillis()
                    when {
                        isEvent -> onConfirm(
                            entry.copy(
                                category = editCat,
                                note = editNote,
                                goalId = editGoalId,
                                minutes = 0,
                                durationSeconds = 0,
                                startTime = editStartTime,
                                endTime = 0L,
                                photoUri = editPhotoUri,
                                latitude = editLatitude,
                                longitude = editLongitude,
                                locationName = cleanLoc,
                                updatedAt = now
                            )
                        )
                        isCount -> onConfirm(
                            entry.copy(
                                category = editCat,
                                note = editNote,
                                goalId = editGoalId,
                                count = editCount,
                                photoUri = editPhotoUri,
                                latitude = editLatitude,
                                longitude = editLongitude,
                                locationName = cleanLoc,
                                updatedAt = now
                            )
                        )
                        else -> {
                            val (finalStart, finalEnd, finalSec) = if (hasStartEndRange && rangeTouched && rangeResult?.isValid == true) {
                                Triple(rangeResult.effectiveStartMs, rangeResult.effectiveEndMs, rangeResult.durationMinutes * 60)
                            } else if (hasStartEndRange && !rangeTouched) {
                                Triple(entry.startTime, entry.endTime, origSec)
                            } else if (durationTouched) {
                                val mins = ((editHours.toIntOrNull() ?: 0) * 60 + (editMinsOnly.toIntOrNull() ?: 0)).coerceAtLeast(1)
                                Triple(0L, 0L, mins * 60)
                            } else {
                                Triple(0L, 0L, origSec)
                            }
                            onConfirm(
                                entry.copy(
                                    category = editCat,
                                    note = editNote,
                                    goalId = editGoalId,
                                    minutes = finalSec / 60,
                                    durationSeconds = finalSec,
                                    startTime = finalStart,
                                    endTime = finalEnd,
                                    photoUri = editPhotoUri,
                                    latitude = editLatitude,
                                    longitude = editLongitude,
                                    locationName = cleanLoc,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
            ) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = dismissAction) { Text("취소", color = colors.textSecondary) } }
    )
}
