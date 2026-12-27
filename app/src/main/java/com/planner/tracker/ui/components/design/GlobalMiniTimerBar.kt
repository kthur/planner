package com.planner.tracker.ui.components.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.ShortTimerStopDialog
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular
import kotlinx.coroutines.flow.StateFlow

/**
 * Floating global capsule mini timer bar.
 * Collects [elapsedSecondsFlow] locally so 1-second timer ticks never recompose MainActivity's root.
 */
@Composable
fun GlobalMiniTimerBar(
    timerState: ActiveTimerState,
    elapsedSecondsFlow: StateFlow<Long>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: (saveUnder60: Boolean, padToOneMinute: Boolean) -> Unit,
    onCancel: () -> Unit,
    onOpenToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    var showShortStopDialog by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = timerState.isActive,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        val elapsedSeconds by elapsedSecondsFlow.collectAsStateWithLifecycle()

        if (showShortStopDialog) {
            ShortTimerStopDialog(
                elapsedSeconds = elapsedSeconds,
                onSaveExactSeconds = {
                    showShortStopDialog = false
                    onStop(true, false)
                },
                onSaveAsOneMinute = {
                    showShortStopDialog = false
                    onStop(true, true)
                },
                onKeepRunning = { showShortStopDialog = false },
                onDiscard = {
                    showShortStopDialog = false
                    onCancel()
                }
            )
        }

        val dotColor = if (timerState.isPaused) colors.warning else colors.primary
        val containerBg = if (timerState.isPaused) colors.pausedContainer else colors.cardElevated
        val borderColor = dotColor.copy(alpha = 0.42f)

        val pulseAlpha = if (!timerState.isPaused) {
            val inf = rememberInfiniteTransition(label = "timer_dot_pulse")
            val a by inf.animateFloat(
                initialValue = 1f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                label = "timer_dot_alpha"
            )
            a
        } else 1f

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(PlannerRadius.miniTimer),
            color = containerBg,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenToday)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (timerState.isPaused) {
                            "${timerState.categoryDisplays.ifBlank { "활동" }} · 일시정지"
                        } else {
                            "${timerState.categoryDisplays.ifBlank { "활동" }} · 측정 중"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = dotColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = TimeUtils.formatTimerClock(elapsedSeconds),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }

                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (timerState.isPaused) onResume() else onPause()
                    },
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = dotColor.copy(alpha = 0.18f),
                        contentColor = dotColor
                    )
                ) {
                    Icon(
                        imageVector = if (timerState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (timerState.isPaused) "재개" else "일시정지"
                    )
                }

                Spacer(Modifier.width(2.dp))

                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (elapsedSeconds < 60L) {
                            showShortStopDialog = true
                        } else {
                            onStop(true, false)
                        }
                    },
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "종료 및 저장"
                    )
                }
            }
        }
    }
}
