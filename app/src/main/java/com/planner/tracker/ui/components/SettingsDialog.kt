package com.planner.tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.theme.Accent

@Composable
fun SettingsDialog(
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    autoLocationEnabled: Boolean,
    onToggleAutoLocation: (Boolean) -> Unit,
    reminderEnabled: Boolean,
    onToggleReminder: (Boolean) -> Unit,
    reminderHour: Int,
    onChangeReminderHour: (Int) -> Unit,
    onOpenCalendarSettings: () -> Unit,
    onOpenCategoryManage: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("설정 및 관리", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "일반",
                    style = MaterialTheme.typography.labelMedium,
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleDarkMode() }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("다크 모드", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = isDarkMode, onCheckedChange = { onToggleDarkMode() })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoLocation(!autoLocationEnabled) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("위치 자동 기록", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "기록 탭 진입 시 현재 위치를 자동으로 가져옵니다",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = autoLocationEnabled, onCheckedChange = onToggleAutoLocation)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleReminder(!reminderEnabled) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("미활동 리마인더 알림", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "오늘 기록이 없으면 설정된 시간 이후에 알립니다",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = reminderEnabled, onCheckedChange = onToggleReminder)
                }

                if (reminderEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 36.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(18, 20, 21).forEach { hour ->
                            FilterChip(
                                selected = reminderHour == hour,
                                onClick = { onChangeReminderHour(hour) },
                                label = { Text("${hour}시") }
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "연동 및 관리",
                    style = MaterialTheme.typography.labelMedium,
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))

                SettingsActionRow(
                    icon = Icons.Default.CalendarMonth,
                    title = "캘린더 연동 설정",
                    subtitle = "Google 캘린더 계정 및 동기화 대상 선택",
                    onClick = {
                        onDismiss()
                        onOpenCalendarSettings()
                    }
                )
                SettingsActionRow(
                    icon = Icons.Default.Category,
                    title = "카테고리 관리",
                    subtitle = "활동 카테고리 추가, 색상 및 유형 편집",
                    onClick = {
                        onDismiss()
                        onOpenCategoryManage()
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "데이터 백업 및 내보내기",
                    style = MaterialTheme.typography.labelMedium,
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))

                SettingsActionRow(
                    icon = Icons.Default.Backup,
                    title = "JSON 백업 내보내기",
                    subtitle = "모든 기록과 목표를 JSON 파일로 저장",
                    onClick = {
                        onDismiss()
                        onExportJson()
                    }
                )
                SettingsActionRow(
                    icon = Icons.Default.Restore,
                    title = "JSON 백업 복원",
                    subtitle = "저장된 JSON 파일에서 데이터 불러오기",
                    onClick = {
                        onDismiss()
                        onImportJson()
                    }
                )
                SettingsActionRow(
                    icon = Icons.Default.TableChart,
                    title = "CSV 내보내기",
                    subtitle = "엑셀/스프레드시트용 기록 내보내기",
                    onClick = {
                        onDismiss()
                        onExportCsv()
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
