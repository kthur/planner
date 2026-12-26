package com.planner.tracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Template
import com.planner.tracker.data.UserPreferences
import com.planner.tracker.ui.components.CalendarSettingsDialog
import com.planner.tracker.ui.components.CategoryManageDialog
import com.planner.tracker.ui.components.TemplateDialog
import com.planner.tracker.ui.components.TimePickerDialogScreen
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.util.LocationResult
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    categories: List<CategoryEntity>,
    goals: List<Goal>,
    templates: List<Template>,
    locationState: LocationResult?,
    onBack: () -> Unit,
    onChangeTheme: (String) -> Unit,
    onToggleGpsDefault: (Boolean) -> Unit,
    onToggleShareLocation: (Boolean) -> Unit,
    onChangeReminder: (Boolean, Int, Int) -> Unit,
    onToggleStreakProtection: (Boolean) -> Unit,
    onAddCategory: (name: String, displayName: String, colorHex: String, entryType: String) -> Unit,
    onCreateCategory: ((displayName: String, colorHex: String, entryType: String) -> String)? = null,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onArchiveCategory: (String) -> Unit,
    onUnarchiveCategory: (String) -> Unit,
    onMoveCategoryOrder: (CategoryEntity, Int) -> Unit,
    onAddTemplate: (
        name: String, category: String, note: String, durationMinutes: Int,
        entryType: String, defaultCount: Int, locationName: String?,
        latitude: Double?, longitude: Double?, goalId: Long?
    ) -> Unit,
    onDeleteTemplate: (Template) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var permRefreshTick by remember { mutableIntStateOf(0) }
    var rationalePermission by remember { mutableStateOf<Pair<String, String>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasNotifPerm = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasLocPerm = remember(permRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val hasCalPerm = remember(permRefreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    val singlePermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permRefreshTick++ }
    val calPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permRefreshTick++ }

    val appVersion = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("JSON 백업 복원") },
            text = { Text("백업 파일의 데이터를 현재 기록과 병합합니다. 같은 syncId의 기록은 최신 수정 시각 기준으로 갱신될 수 있습니다. 계속할까요?") },
            confirmButton = {
                TextButton(onClick = {
                    showRestoreConfirm = false
                    onImportJson()
                }) { Text("복원 파일 선택", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text("취소") } }
        )
    }

    if (showReminderPicker) {
        TimePickerDialogScreen(
            currentHour = prefs.reminderHour,
            currentMinute = prefs.reminderMinute,
            onTimeSelected = { h, m ->
                onChangeReminder(true, h, m)
                showReminderPicker = false
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    rationalePermission?.let { (permKey, msg) ->
        AlertDialog(
            onDismissRequest = { rationalePermission = null },
            title = { Text("권한 안내") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = {
                    rationalePermission = null
                    when (permKey) {
                        "NOTIF" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        "LOC" -> singlePermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        "CAL" -> calPermLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    }
                }) { Text("권한 요청") }
            },
            dismissButton = { TextButton(onClick = { rationalePermission = null }) { Text("취소") } }
        )
    }

    if (showCategoryDialog) {
        CategoryManageDialog(
            categories = categories,
            onDismiss = { showCategoryDialog = false },
            onAdd = { display, hex, type ->
                if (onCreateCategory != null) {
                    onCreateCategory(display, hex, type)
                } else {
                    val slug = "cat_${java.util.UUID.randomUUID().toString().replace("-", "").take(12)}"
                    onAddCategory(slug, display, hex, type)
                }
            },
            onUpdate = onUpdateCategory,
            onArchive = onArchiveCategory,
            onUnarchive = onUnarchiveCategory,
            onMoveOrder = onMoveCategoryOrder
        )
    }

    if (showTemplateDialog) {
        TemplateDialog(
            templates = templates,
            categories = categories.filter { !it.isArchived },
            goals = goals,
            currentLocation = locationState,
            onSelect = { showTemplateDialog = false },
            onAdd = onAddTemplate,
            onDelete = onDeleteTemplate,
            onDismiss = { showTemplateDialog = false }
        )
    }

    if (showCalendarDialog) {
        CalendarSettingsDialog(onDismiss = { showCalendarDialog = false })
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로") }
            Text("설정", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Theme
            item {
                SettingsSection("화면 테마") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM" to "시스템", "LIGHT" to "라이트", "DARK" to "다크").forEach { (key, label) ->
                            FilterChip(
                                selected = prefs.themeMode == key,
                                onClick = { onChangeTheme(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Permissions Dashboard
            item {
                SettingsSection("권한 상태") {
                    PermissionRow("알림", hasNotifPerm) {
                        rationalePermission = "NOTIF" to "저녁 리마인더, 목표 페이스 알림, 타이머 완료 알림을 받으려면 알림 권한이 필요합니다."
                    }
                    PermissionRow("위치 (GPS)", hasLocPerm) {
                        rationalePermission = "LOC" to "활동 장소를 지도에 자동으로 기록하려면 위치 권한이 필요합니다."
                    }
                    PermissionRow("구글 캘린더", hasCalPerm) {
                        rationalePermission = "CAL" to "완료한 활동 기록을 캘린더에 자동 동기화하려면 읽기/쓰기 권한이 필요합니다."
                    }
                }
            }

            // Recording & Reminders
            item {
                SettingsSection("기록 및 알림") {
                    SettingsSwitchRow("위치 자동 기록 (GPS)", "기록 시작/저장 시 현재 위치 첨부", prefs.gpsDefaultEnabled, onToggleGpsDefault)
                    SettingsSwitchRow("그룹 공유 시 장소명 공개", "끄면 그룹 피드에 위치 이름이 전송되지 않습니다", prefs.shareLocationEnabled, onToggleShareLocation)
                    SettingsSwitchRow("저녁 리마인더 알림", "오늘 기록이 없거나 지연된 목표를 알려줍니다", prefs.reminderEnabled) {
                        onChangeReminder(it, prefs.reminderHour, prefs.reminderMinute)
                    }
                    if (prefs.reminderEnabled) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(18, 20, 21, 22).forEach { h ->
                                FilterChip(
                                    selected = prefs.reminderHour == h && prefs.reminderMinute == 0,
                                    onClick = { onChangeReminder(true, h, 0) },
                                    label = { Text("${h}시") }
                                )
                            }
                            FilterChip(
                                selected = prefs.reminderHour !in listOf(18, 20, 21, 22) || prefs.reminderMinute != 0,
                                onClick = { showReminderPicker = true },
                                label = {
                                    Text(
                                        String.format(Locale.ROOT, "직접 (%02d:%02d)", prefs.reminderHour, prefs.reminderMinute)
                                    )
                                }
                            )
                        }
                    }
                    SettingsSwitchRow("연속 기록 보호 알림", "오늘 기록이 없을 때 스트릭 보호 안내", prefs.streakProtectionEnabled, onToggleStreakProtection)
                }
            }

            // Management & Sync
            item {
                SettingsSection("관리 및 연동") {
                    SettingsNavRow(Icons.Default.Category, "카테고리 관리", "순서 변경, 추가, 보관/복구") { showCategoryDialog = true }
                    HorizontalDivider()
                    SettingsNavRow(Icons.Default.Description, "기록 템플릿 관리", "자주 쓰는 루틴 및 위치·목표 연결") { showTemplateDialog = true }
                    HorizontalDivider()
                    SettingsNavRow(Icons.Default.CalendarMonth, "Google 캘린더 연동", "계정 및 대상 캘린더 선택") { showCalendarDialog = true }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Watch, contentDescription = null, tint = Accent)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Wear OS 동기화", fontWeight = FontWeight.Medium)
                            Text("활성 카테고리·타이머·오늘 요약이 자동 동기화됩니다", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Backup & Export
            item {
                SettingsSection("백업 및 내보내기") {
                    SettingsNavRow(Icons.Default.Backup, "JSON v3 전체 백업", "카테고리·목표·템플릿·기록·계획·회고 저장", onExportJson)
                    HorizontalDivider()
                    SettingsNavRow(Icons.Default.Restore, "JSON 백업 복원", "v1 / v2 / v3 백업 파일 호환 복원") { showRestoreConfirm = true }
                    HorizontalDivider()
                    SettingsNavRow(Icons.Default.TableChart, "CSV 내보내기", "엑셀 호환 UTF-8 BOM 포함", onExportCsv)
                }
            }

            item {
                Text(
                    text = "Planner v$appVersion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Accent, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onRequest: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                if (granted) "허용됨" else "미허용",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) Color(0xFF4CAF50) else Color(0xFFFFB74D)
            )
        }
        if (!granted) {
            TextButton(onClick = onRequest) { Text("허용하기", color = Accent) }
        }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
