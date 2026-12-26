package com.planner.tracker.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.Accent

private data class OnboardingGoalPreset(
    val title: String,
    val categoryHint: String,
    val periodType: String,
    val targetMinutes: Int,
    val targetCount: Int
)

private val defaultGoalPresets = listOf(
    OnboardingGoalPreset("매일 30분 운동", "HEALTH", "DAILY", 30, 0),
    OnboardingGoalPreset("매일 20분 독서", "MIND", "DAILY", 20, 0),
    OnboardingGoalPreset("주간 5시간 공부", "TECHNOLOGY", "WEEKLY", 300, 0),
    OnboardingGoalPreset("주간 3회 스트레칭", "HEALTH", "WEEKLY", 0, 3)
)

@Composable
fun OnboardingScreen(
    categories: List<CategoryEntity>,
    onAddPresetGoal: (category: String, title: String, periodType: String, targetMinutes: Int, targetCount: Int) -> Unit,
    onFinish: (reminderEnabled: Boolean, reminderHour: Int) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val selectedPresets = remember { mutableStateListOf<OnboardingGoalPreset>() }
    var reminderEnabled by remember { mutableStateOf(true) }
    var reminderHour by remember { mutableIntStateOf(20) }
    var goalsCommitted by remember { mutableStateOf(false) }

    val commitSelectedGoals: () -> Unit = {
        if (!goalsCommitted) {
            goalsCommitted = true
            selectedPresets.distinctBy { it.title }.forEach { preset ->
                val matchedCat = categories.firstOrNull {
                    it.name.equals(preset.categoryHint, ignoreCase = true)
                }?.name ?: categories.firstOrNull()?.name ?: preset.categoryHint
                onAddPresetGoal(matchedCat, preset.title, preset.periodType, preset.targetMinutes, preset.targetCount)
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        commitSelectedGoals()
        onFinish(reminderEnabled, reminderHour)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Step indicator dots
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = if (idx == step) 24.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (idx == step) Accent else MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }

        when (step) {
            0 -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎯", fontSize = 56.sp)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "계획 → 기록 → 회고까지\n한 흐름으로 관리하세요",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "목표를 오늘의 계획으로 쪼개고, 원탭 타이머로 바로 측정하며,\n장소·시간 인사이트와 회고로 성장을 이어갑니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            1 -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "첫 목표를 골라보세요",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "나중에 목표 탭에서 언제든 추가하거나 수정할 수 있어요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    defaultGoalPresets.forEach { preset ->
                        val selected = selectedPresets.contains(preset)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) Accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            onClick = {
                                if (selected) selectedPresets.remove(preset) else selectedPresets.add(preset)
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(preset.title, fontWeight = FontWeight.Bold)
                                    val periodLabel = if (preset.periodType == "DAILY") "일간" else "주간"
                                    val targetLabel = if (preset.targetMinutes > 0) TimeUtils.formatDurationMinutes(preset.targetMinutes) else "${preset.targetCount}회"
                                    Text("$periodLabel · $targetLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (selected) "✓ 선택됨" else "+ 선택", color = if (selected) Accent else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "저녁 리마인더 설정",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "오늘 기록이 없거나 연속 기록이 끊길 위기일 때 알려드립니다.\n위치·캘린더 권한은 실제로 사용할 때 요청합니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("저녁 리마인더 받기", fontWeight = FontWeight.Bold)
                                Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                            }
                            if (reminderEnabled) {
                                Spacer(Modifier.height(10.dp))
                                Text("알림 시각", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(18, 20, 21, 22).forEach { h ->
                                        FilterChip(
                                            selected = reminderHour == h,
                                            onClick = { reminderHour = h },
                                            label = { Text("${h}:00") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom actions
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    when (step) {
                        0 -> step = 1
                        1 -> step = 2
                        else -> {
                            if (reminderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                commitSelectedGoals()
                                onFinish(reminderEnabled, reminderHour)
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    when (step) {
                        0 -> "시작하기"
                        1 -> if (selectedPresets.isEmpty()) "목표 없이 계속" else "${selectedPresets.size}개 목표로 계속"
                        else -> "완료하고 시작"
                    },
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            if (step > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { step-- }) { Text("이전") }
                    TextButton(onClick = { onFinish(false, reminderHour) }) { Text("건너뛰기") }
                }
            } else {
                TextButton(
                    onClick = { onFinish(false, reminderHour) },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("건너뛰기", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
