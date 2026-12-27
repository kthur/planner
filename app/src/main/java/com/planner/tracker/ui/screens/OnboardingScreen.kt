package com.planner.tracker.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.TimePickerDialogScreen
import com.planner.tracker.ui.components.design.HeroProgressRing
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import kotlinx.coroutines.launch
import java.util.Locale

private data class OnboardingGoalPreset(
    val title: String,
    val categoryHint: String,
    val periodType: String,
    val targetMinutes: Int,
    val targetCount: Int,
    val icon: ImageVector
)

private val defaultGoalPresets = listOf(
    OnboardingGoalPreset("매일 30분 운동", "HEALTH", "DAILY", 30, 0, Icons.Rounded.DirectionsRun),
    OnboardingGoalPreset("매일 20분 독서", "MIND", "DAILY", 20, 0, Icons.Rounded.MenuBook),
    OnboardingGoalPreset("주간 5시간 공부", "TECHNOLOGY", "WEEKLY", 300, 0, Icons.Rounded.School),
    OnboardingGoalPreset("주간 3회 스트레칭", "HEALTH", "WEEKLY", 0, 3, Icons.Rounded.SelfImprovement)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    categories: List<CategoryEntity>,
    onAddPresetGoal: (category: String, title: String, periodType: String, targetMinutes: Int, targetCount: Int) -> Unit,
    onFinish: (reminderEnabled: Boolean, reminderHour: Int, reminderMinute: Int) -> Unit
) {
    val colors = PlannerTheme.colors
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })
    val selectedPresets = remember { mutableStateListOf<OnboardingGoalPreset>() }
    var reminderEnabled by remember { mutableStateOf(true) }
    var reminderHour by remember { mutableIntStateOf(20) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var showTimePicker by remember { mutableStateOf(false) }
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
        onFinish(reminderEnabled, reminderHour, reminderMinute)
    }

    if (showTimePicker) {
        TimePickerDialogScreen(
            currentHour = reminderHour,
            currentMinute = reminderMinute,
            onTimeSelected = { h, m ->
                reminderHour = h
                reminderMinute = m
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Animated capsule indicator
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(3) { idx ->
                val w by animateDpAsState(
                    targetValue = if (idx == pagerState.currentPage) 28.dp else 8.dp,
                    animationSpec = PlannerMotion.gentleSpring(),
                    label = "onboard_dot_w"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = w, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (idx == pagerState.currentPage) colors.primary else colors.cardElevated)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = if (page == 0) Alignment.CenterHorizontally else Alignment.Start
            ) {
                when (page) {
                    0 -> {
                        // Tactile mini UI collage instead of giant emoji
                        OnboardingCollagePreview()
                        Spacer(Modifier.height(28.dp))
                        Text(
                            text = "목표에서 오늘의 실행,\n회고까지 한 흐름으로",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "목표를 오늘 계획으로 쪼개고, 원탭 타이머로 바로 집중하며,\n타임라인·장소·회고로 성장을 이어갑니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    1 -> {
                        Text(
                            text = "첫 목표를 골라보세요",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "목표 탭에서 언제든 추가·수정·보관할 수 있어요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(18.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            defaultGoalPresets.forEach { preset ->
                                val selected = selectedPresets.contains(preset)
                                PlannerCard(
                                    containerColor = if (selected) colors.primaryContainer else colors.card,
                                    borderColor = if (selected) colors.primary else colors.hairline,
                                    borderWidth = if (selected) 1.5.dp else 1.dp,
                                    contentPadding = PaddingValues(16.dp),
                                    onClick = {
                                        if (selected) selectedPresets.remove(preset) else selectedPresets.add(preset)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconBadge(
                                            icon = preset.icon,
                                            tint = if (selected) colors.onPrimaryContainer else colors.primary
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) colors.onPrimaryContainer else colors.textPrimary
                                            )
                                            val periodLabel = if (preset.periodType == "DAILY") "일간" else "주간"
                                            val targetLabel = if (preset.targetMinutes > 0) TimeUtils.formatDurationMinutes(preset.targetMinutes) else "${preset.targetCount}회"
                                            Text(
                                                text = "$periodLabel · $targetLabel",
                                                style = MaterialTheme.typography.bodySmall.tabular(),
                                                color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.textSecondary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = if (selected) "선택됨" else "선택",
                                            tint = if (selected) colors.primary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        IconBadge(icon = Icons.Rounded.Notifications, tint = colors.primary, size = 48.dp, iconSize = 24.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "저녁 리마인더 설정",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "오늘 기록이 없거나 연속 기록이 끊기기 전 알려드려요.\n위치·캘린더 권한은 실제 사용 시점에만 요청합니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(20.dp))
                        PlannerCard(contentPadding = PaddingValues(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("저녁 리마인더 받기", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                            }
                            if (reminderEnabled) {
                                Spacer(Modifier.height(12.dp))
                                Text("알림 시각", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(18, 20, 21, 22).forEach { h ->
                                        FilterChip(
                                            selected = reminderHour == h && reminderMinute == 0,
                                            onClick = { reminderHour = h; reminderMinute = 0 },
                                            label = { Text("${h}:00") }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { showTimePicker = true },
                                    shape = RoundedCornerShape(PlannerRadius.pill)
                                ) {
                                    Text(
                                        text = String.format(Locale.ROOT, "직접 선택 (%02d:%02d)", reminderHour, reminderMinute),
                                        style = MaterialTheme.typography.labelMedium.tabular()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val step = pagerState.currentPage
            Button(
                onClick = {
                    when {
                        step < 2 -> scope.launch { pagerState.animateScrollToPage(step + 1) }
                        reminderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        else -> {
                            commitSelectedGoals()
                            onFinish(reminderEnabled, reminderHour, reminderMinute)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(PlannerRadius.pill)
            ) {
                Text(
                    text = when (step) {
                        0 -> "시작하기"
                        1 -> if (selectedPresets.isEmpty()) "목표 없이 계속" else "${selectedPresets.size}개 목표로 계속"
                        else -> "완료하고 시작"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (step > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(step - 1) } },
                        shape = RoundedCornerShape(PlannerRadius.pill)
                    ) { Text("이전") }
                    TextButton(onClick = { onFinish(false, reminderHour, reminderMinute) }) {
                        Text("건너뛰기", color = colors.textSecondary)
                    }
                }
            } else {
                TextButton(
                    onClick = { onFinish(false, reminderHour, reminderMinute) },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("건너뛰기", color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun OnboardingCollagePreview() {
    val colors = PlannerTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlannerCard(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HeroProgressRing(progress = 0.73f, size = 66.dp, strokeWidth = 6.dp) {
                    Text("73%", style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("오늘 집중 시간", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text("02:45:10", style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(0.92f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(PlannerRadius.card),
                color = colors.card,
                border = BorderStroke(1.dp, colors.hairline),
                modifier = Modifier.weight(1f)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(20.dp))
                    Text("아침 러닝", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                shape = RoundedCornerShape(PlannerRadius.card),
                color = colors.primaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    Text("주간 회고", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.onPrimaryContainer)
                }
            }
        }
    }
}
