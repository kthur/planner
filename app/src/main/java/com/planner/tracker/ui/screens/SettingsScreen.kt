package com.planner.tracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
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
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.theme.ForestDarkCanvas
import com.planner.tracker.ui.theme.ForestDarkCard
import com.planner.tracker.ui.theme.ForestDarkPrimary
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.StoneLightCanvas
import com.planner.tracker.ui.theme.StoneLightCard
import com.planner.tracker.ui.theme.StoneLightPrimary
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
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onToggleGpsDefault: (Boolean) -> Unit,
    onToggleShareLocation: (Boolean) -> Unit,
    onChangeReminder: (Boolean, Int, Int) -> Unit,
    onToggleStreakProtection: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit = {},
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
    val colors = PlannerTheme.colors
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
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("JSON 백업 복원") },
            text = { Text("백업 파일의 데이터를 현재 기록과 병합합니다. 같은 syncId의 기록은 최신 수정 시각 기준으로 갱신될 수 있습니다. 계속할까요?") },
            confirmButton = {
                TextButton(onClick = { showRestoreConfirm = false; onImportJson() }) {
                    Text("복원 파일 선택", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    if (showReminderPicker) {
        TimePickerDialogScreen(
            currentHour = prefs.reminderHour,
            currentMinute = prefs.reminderMinute,
            onTimeSelected = { h, m -> onChangeReminder(true, h, m); showReminderPicker = false },
            onDismiss = { showReminderPicker = false }
        )
    }

    rationalePermission?.let { (permKey, msg) ->
        AlertDialog(
            onDismissRequest = { rationalePermission = null },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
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
                }) { Text("권한 요청", color = colors.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { rationalePermission = null }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    if (showCategoryDialog) {
        CategoryManageDialog(
            categories = categories,
            onDismiss = { showCategoryDialog = false },
            onAdd = { display, hex, type ->
                if (onCreateCategory != null) onCreateCategory(display, hex, type)
                else onAddCategory("cat_${java.util.UUID.randomUUID().toString().replace("-", "").take(12)}", display, hex, type)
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

    Column(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "뒤로", tint = colors.textPrimary)
            }
            Text("설정", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = PlannerSpacing.screenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Theme Preview Cards + Dynamic Color
            item {
                SettingsGroupCard("화면 테마") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemePreviewCard(
                            label = "시스템",
                            selected = prefs.themeMode == "SYSTEM",
                            leftCanvas = StoneLightCanvas,
                            rightCanvas = ForestDarkCanvas,
                            accent = colors.primary,
                            onClick = { onChangeTheme("SYSTEM") },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewCard(
                            label = "라이트",
                            selected = prefs.themeMode == "LIGHT",
                            leftCanvas = StoneLightCanvas,
                            rightCanvas = StoneLightCard,
                            accent = StoneLightPrimary,
                            onClick = { onChangeTheme("LIGHT") },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewCard(
                            label = "다크",
                            selected = prefs.themeMode == "DARK",
                            leftCanvas = ForestDarkCanvas,
                            rightCanvas = ForestDarkCard,
                            accent = ForestDarkPrimary,
                            onClick = { onChangeTheme("DARK") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = colors.hairline)
                        Spacer(Modifier.height(4.dp))
                        SettingsSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            iconTint = colors.primary,
                            title = "시스템 색상에 맞추기 (Material You)",
                            subtitle = "배경화면 색상 팔레트 적용",
                            checked = prefs.dynamicColorEnabled,
                            onCheckedChange = onToggleDynamicColor
                        )
                    }
                }
            }

            // Permissions Dashboard
            item {
                SettingsGroupCard("권한 상태") {
                    PermissionStatusRow(Icons.Rounded.Notifications, colors.info, "알림", hasNotifPerm) {
                        rationalePermission = "NOTIF" to "저녁 리마인더, 목표 페이스 알림, 타이머 완료 알림을 받으려면 알림 권한이 필요합니다."
                    }
                    HorizontalDivider(color = colors.hairline)
                    PermissionStatusRow(Icons.Rounded.LocationOn, colors.success, "위치 (GPS)", hasLocPerm) {
                        rationalePermission = "LOC" to "활동 장소를 지도에 자동으로 기록하려면 위치 권한이 필요합니다."
                    }
                    HorizontalDivider(color = colors.hairline)
                    PermissionStatusRow(Icons.Rounded.CalendarMonth, colors.warning, "구글 캘린더", hasCalPerm) {
                        rationalePermission = "CAL" to "완료한 활동 기록을 캘린더에 자동 동기화하려면 읽기/쓰기 권한이 필요합니다."
                    }
                }
            }

            // Recording & Reminders
            item {
                SettingsGroupCard("기록 및 알림") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.LocationOn,
                        iconTint = colors.success,
                        title = "위치 자동 기록 (GPS)",
                        subtitle = "기록 시작·저장 시 현재 위치 첨부",
                        checked = prefs.gpsDefaultEnabled,
                        onCheckedChange = onToggleGpsDefault
                    )
                    HorizontalDivider(color = colors.hairline)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Public,
                        iconTint = colors.info,
                        title = "그룹 공유 시 장소명 공개",
                        subtitle = "끄면 그룹 피드에 위치 이름이 전송되지 않습니다",
                        checked = prefs.shareLocationEnabled,
                        onCheckedChange = onToggleShareLocation
                    )
                    HorizontalDivider(color = colors.hairline)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Notifications,
                        iconTint = colors.primary,
                        title = "저녁 리마인더 알림",
                        subtitle = "오늘 기록이 없거나 지연된 목표 안내",
                        checked = prefs.reminderEnabled,
                        onCheckedChange = { onChangeReminder(it, prefs.reminderHour, prefs.reminderMinute) }
                    )
                    if (prefs.reminderEnabled) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 48.dp, top = 4.dp),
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
                                label = { Text(String.format(Locale.ROOT, "직접 (%02d:%02d)", prefs.reminderHour, prefs.reminderMinute)) }
                            )
                        }
                    }
                    HorizontalDivider(color = colors.hairline)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.LocalFireDepartment,
                        iconTint = colors.warning,
                        title = "연속 기록 보호 알림",
                        subtitle = "스트릭이 끊기기 전 저녁 안내",
                        checked = prefs.streakProtectionEnabled,
                        onCheckedChange = onToggleStreakProtection
                    )
                }
            }

            // Management & Sync
            item {
                SettingsGroupCard("관리 및 연동") {
                    SettingsNavRow(Icons.Rounded.Category, colors.primary, "카테고리 관리", "순서 변경, 추가, 보관·복구") { showCategoryDialog = true }
                    HorizontalDivider(color = colors.hairline)
                    SettingsNavRow(Icons.Rounded.Description, colors.info, "기록 템플릿 관리", "자주 쓰는 루틴 및 위치·목표 연결") { showTemplateDialog = true }
                    HorizontalDivider(color = colors.hairline)
                    SettingsNavRow(Icons.Rounded.CalendarMonth, colors.warning, "Google 캘린더 연동", "계정 및 대상 캘린더 선택") { showCalendarDialog = true }
                    HorizontalDivider(color = colors.hairline)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(icon = Icons.Rounded.Watch, tint = colors.success)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wear OS 동기화", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                            Text("카테고리·타이머·오늘 요약 자동 동기화", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        StatusBadge(label = "자동", tint = colors.success, showDot = true)
                    }
                }
            }

            // Backup & Export
            item {
                SettingsGroupCard("백업 및 내보내기") {
                    SettingsNavRow(Icons.Rounded.Backup, colors.primary, "JSON v3 전체 백업", "카테고리·목표·템플릿·기록·계획·회고 저장", onExportJson)
                    HorizontalDivider(color = colors.hairline)
                    SettingsNavRow(Icons.Rounded.Restore, colors.info, "JSON 백업 복원", "v1 / v2 / v3 백업 파일 호환 병합 복원") { showRestoreConfirm = true }
                    HorizontalDivider(color = colors.hairline)
                    SettingsNavRow(Icons.Rounded.TableChart, colors.success, "CSV 내보내기", "엑셀 호환 UTF-8 BOM 포함", onExportCsv)
                }
            }

            // Info
            item {
                SettingsGroupCard("정보") {
                    SettingsNavRow(Icons.Rounded.PlayCircleOutline, colors.primary, "온보딩 다시 보기", "핵심 흐름 안내 화면 열기", onReplayOnboarding)
                    HorizontalDivider(color = colors.hairline)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(icon = Icons.Rounded.Info, tint = colors.textSecondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("버전", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                            Text("Planner v$appVersion", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    selected: Boolean,
    leftCanvas: Color,
    rightCanvas: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    val shape = RoundedCornerShape(PlannerRadius.innerItem)
    Surface(
        shape = shape,
        color = if (selected) colors.primaryContainer else colors.cardElevated,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.hairline),
        modifier = modifier.clip(shape).clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp))
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxSize().background(leftCanvas)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize().background(rightCanvas))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.onPrimaryContainer else colors.textPrimary
            )
        }
    }
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable () -> Unit) {
    val colors = PlannerTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        PlannerCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
            content()
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    val colors = PlannerTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.textPrimary, modifier = Modifier.weight(1f))
        if (granted) {
            StatusBadge(label = "허용됨", tint = colors.success, showDot = true)
        } else {
            TextButton(onClick = onRequest) {
                Text("허용하기", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.primary)
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = PlannerTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = PlannerTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
    }
}
