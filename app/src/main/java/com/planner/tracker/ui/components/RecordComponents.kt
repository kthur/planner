package com.planner.tracker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.planner.tracker.domain.TimeRangeResult
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordModeInputSection(
    mode: RecordMode,
    timerMinutes: String,
    onTimerMinutesChange: (String) -> Unit,
    inputHours: String,
    onInputHoursChange: (String) -> Unit,
    inputMinutes: String,
    onInputMinutesChange: (String) -> Unit,
    startTimeMs: Long,
    endTimeMs: Long,
    eventTimeMs: Long,
    rangeResult: TimeRangeResult,
    timeFmt: SimpleDateFormat,
    inputCount: Int,
    onCountChange: (Int) -> Unit,
    onShowStartPicker: () -> Unit,
    onShowEndPicker: () -> Unit,
    onShowEventPicker: () -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current

    when (mode) {
        RecordMode.TIMER -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = timerMinutes,
                    onValueChange = { onTimerMinutesChange(it.filter { c -> c.isDigit() }) },
                    label = { Text("목표 알람 시간 (분 · 비우면 스톱워치)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "자유 측정", "15" to "15분", "25" to "25분", "45" to "45분", "60" to "60분").forEach { (value, label) ->
                        val selected = timerMinutes == value
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            color = if (selected) colors.primaryContainer else colors.cardElevated,
                            border = BorderStroke(1.dp, if (selected) colors.primary else colors.hairline),
                            modifier = Modifier.clip(RoundedCornerShape(PlannerRadius.pill)).clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTimerMinutesChange(value)
                            }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onPrimaryContainer else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
        RecordMode.DURATION -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = inputHours,
                        onValueChange = { onInputHoursChange(it.filter { c -> c.isDigit() }) },
                        label = { Text("시간") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = inputMinutes,
                        onValueChange = { onInputMinutesChange(it.filter { c -> c.isDigit() }) },
                        label = { Text("분") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.clip(RoundedCornerShape(PlannerRadius.pill)).clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInputHoursChange((m / 60).takeIf { it > 0 }?.toString().orEmpty())
                                onInputMinutesChange((m % 60).toString())
                            }
                        ) {
                            Text(
                                text = TimeUtils.formatDurationMinutes(m),
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
        RecordMode.RANGE -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(PlannerRadius.innerItem)).clickable(onClick = onShowStartPicker)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("시작", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(timeFmt.format(Date(startTimeMs)), style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(PlannerRadius.innerItem)).clickable(onClick = onShowEndPicker)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (rangeResult.crossedMidnight) "종료 (+1일)" else "종료", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(timeFmt.format(Date(endTimeMs)), style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                }
                if (rangeResult.isValid) {
                    Text(
                        text = "총 ${TimeUtils.formatDurationMinutes(rangeResult.durationMinutes)}" +
                            if (rangeResult.crossedMidnight) " · 자정 넘어 다음날(+1일) 계산" else "",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = if (rangeResult.crossedMidnight) colors.warning else colors.textSecondary
                    )
                } else {
                    Text("시작 시간과 종료 시간이 같습니다.", style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }
            }
        }
        RecordMode.COUNT -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = {
                        if (inputCount > 1) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCountChange(inputCount - 1)
                        }
                    },
                    modifier = Modifier.size(52.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "감소")
                }
                AnimatedContent(
                    targetState = inputCount,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically { if (up) it / 2 else -it / 2 } + fadeIn()) togetherWith
                            (slideOutVertically { if (up) -it / 2 else it / 2 } + fadeOut())
                    },
                    label = "record_count_anim"
                ) { cnt ->
                    Text(
                        text = "${cnt}회",
                        style = MaterialTheme.typography.headlineLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCountChange(inputCount + 1)
                    },
                    modifier = Modifier.size(52.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "증가")
                }
            }
        }
        RecordMode.EVENT -> {
            OutlinedButton(
                onClick = onShowEventPicker,
                shape = RoundedCornerShape(PlannerRadius.innerItem),
                border = BorderStroke(1.dp, colors.hairline),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "발생 시각  ${timeFmt.format(Date(eventTimeMs))}",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.primary
                )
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
    val colors = PlannerTheme.colors
    AlertDialog(
        onDismissRequest = onKeepRunning,
        shape = RoundedCornerShape(PlannerRadius.sheet),
        containerColor = colors.card,
        title = { Text("1분 미만 기록 (${elapsedSeconds}초)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = { Text("짧은 집중 세션이네요. 어떻게 저장할까요?", color = colors.textSecondary) },
        confirmButton = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onSaveExactSeconds, modifier = Modifier.fillMaxWidth()) {
                    Text("${elapsedSeconds}초 그대로 저장", fontWeight = FontWeight.Bold, color = colors.primary)
                }
                TextButton(onClick = onSaveAsOneMinute, modifier = Modifier.fillMaxWidth()) {
                    Text("1분으로 저장", color = colors.textPrimary)
                }
                TextButton(onClick = onKeepRunning, modifier = Modifier.fillMaxWidth()) {
                    Text("계속 측정하기", color = colors.textSecondary)
                }
                TextButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) {
                    Text("저장하지 않고 버리기", color = colors.danger)
                }
            }
        }
    )
}
