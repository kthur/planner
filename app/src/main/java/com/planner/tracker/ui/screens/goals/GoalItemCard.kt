package com.planner.tracker.ui.screens.goals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.PaceStatus
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular

@Composable
internal fun GoalItemCard(
    goal: Goal,
    progress: GoalProgress?,
    category: CategoryEntity?,
    isInGroup: Boolean,
    isFocused: Boolean,
    onToggleComplete: () -> Unit,
    onAddToToday: () -> Unit,
    onStartTimer: () -> Unit,
    onQuickCount: () -> Unit,
    onShareToGroup: () -> Unit,
    onDuplicateNextMonth: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    val catColor = if (category != null) categoryColorFromHex(category.colorHex) else colors.primary
    val displayCat = category?.displayName ?: goal.category
    val targetType = goal.effectiveTargetType
    val periodLabel = when (goal.periodType) {
        "DAILY" -> "일간"
        "WEEKLY" -> "주간"
        "CUSTOM" -> "기한"
        else -> "월간"
    }
    val (badgeColor, badgeText, badgeIcon) = when (progress?.paceStatus) {
        PaceStatus.COMPLETED -> Triple(colors.success, "달성 완료", Icons.Rounded.CheckCircle)
        PaceStatus.ON_TRACK -> Triple(colors.info, "순조", null)
        PaceStatus.BEHIND -> Triple(colors.warning, "지연", null)
        else -> Triple(colors.textSecondary, "시작 전", null)
    }

    var menuExpanded by remember { mutableStateOf(false) }
    val checkScale by animateFloatAsState(
        targetValue = if (goal.effectiveCompleted) 1.06f else 1f,
        animationSpec = PlannerMotion.snappySpring(),
        label = "goal_check_scale"
    )
    val checkTint by animateColorAsState(
        targetValue = if (goal.effectiveCompleted) colors.success else colors.textSecondary.copy(alpha = 0.6f),
        label = "goal_check_tint"
    )

    val expectedMarker = if (goal.periodType != "DAILY") {
        progress?.expectedRatio?.takeIf { it in 0.03f..0.97f }
    } else null

    PlannerCard(
        containerColor = if (isFocused) colors.cardElevated else colors.card,
        borderColor = if (isFocused) colors.primary else colors.hairline,
        borderWidth = if (isFocused) 1.5.dp else 1.dp,
        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleComplete()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (goal.effectiveCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (goal.effectiveCompleted) "달성 취소" else "달성 체크",
                    tint = checkTint,
                    modifier = Modifier.size(24.dp).scale(checkScale)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = goal.displayTitle.ifBlank { displayCat },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(catColor))
                    Text(
                        text = "$periodLabel · $displayCat",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            StatusBadge(
                label = badgeText,
                tint = badgeColor,
                icon = badgeIcon,
                showDot = badgeIcon == null
            )

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "목표 옵션", tint = colors.textSecondary)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("수정") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("다음 달로 복제") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        onClick = { menuExpanded = false; onDuplicateNextMonth() }
                    )
                    if (isInGroup) {
                        DropdownMenuItem(
                            text = { Text("그룹에 공유") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = { menuExpanded = false; onShareToGroup() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("보관하기") },
                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                        onClick = { menuExpanded = false; onArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("삭제", color = colors.danger) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.danger) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (targetType == "DURATION" || targetType == "BOTH") {
                val curSec = progress?.currentSeconds ?: 0
                val ratio = progress?.timeRatio?.coerceIn(0f, 1f) ?: 0f
                val pct = ((progress?.timeRatio ?: 0f) * 100).toInt()
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${TimeUtils.formatDurationSeconds(curSec)} / ${TimeUtils.formatDurationMinutes(goal.targetMinutes)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.textSecondary
                        )
                        Text(
                            text = "${pct}%",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = if (progress?.paceStatus == PaceStatus.COMPLETED) colors.success else colors.primary
                        )
                    }
                    PaceProgressBar(
                        progress = ratio,
                        expectedMarker = expectedMarker,
                        activeColor = if (progress?.paceStatus == PaceStatus.COMPLETED) colors.success else catColor,
                        trackColor = colors.cardElevated
                    )
                }
            }

            if (targetType == "COUNT" || targetType == "BOTH") {
                val curCnt = progress?.currentCount ?: 0
                val ratio = progress?.countRatio?.coerceIn(0f, 1f) ?: 0f
                val pct = ((progress?.countRatio ?: 0f) * 100).toInt()
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${curCnt}회 / ${goal.targetCount}회",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.textSecondary
                        )
                        Text(
                            text = "${pct}%",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = if (progress?.paceStatus == PaceStatus.COMPLETED) colors.success else colors.primary
                        )
                    }
                    PaceProgressBar(
                        progress = ratio,
                        expectedMarker = expectedMarker,
                        activeColor = if (progress?.paceStatus == PaceStatus.COMPLETED) colors.success else catColor.copy(alpha = 0.85f),
                        trackColor = colors.cardElevated
                    )
                }
            }

            if (progress != null) {
                Text(
                    text = progress.paceMessage,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = badgeColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddToToday()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
                    Spacer(Modifier.width(5.dp))
                    Text("오늘 계획", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targetType != "DURATION") {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQuickCount()
                            },
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("1회", style = MaterialTheme.typography.labelMedium.tabular(), fontWeight = FontWeight.Bold)
                        }
                    }
                    if (targetType != "COUNT") {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStartTimer()
                            },
                            shape = RoundedCornerShape(PlannerRadius.pill),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("시작", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaceProgressBar(
    progress: Float,
    expectedMarker: Float?,
    activeColor: Color,
    trackColor: Color
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = PlannerMotion.gentleSpring(),
        label = "pace_bar_progress"
    )
    val markerColor = PlannerTheme.colors.textPrimary.copy(alpha = 0.85f)
    val markerDesc = expectedMarker?.let { ", 오늘 기대 페이스 ${(it * 100).toInt()}%" }.orEmpty()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .semantics {
                contentDescription = "진행률 ${(progress * 100).toInt()}%$markerDesc"
            }
    ) {
        val barH = 7.dp.toPx()
        val y = (size.height - barH) / 2f
        val radius = CornerRadius(barH / 2f, barH / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, y),
            size = Size(size.width, barH),
            cornerRadius = radius
        )
        if (animated > 0f) {
            val fillW = (size.width * animated).coerceAtLeast(barH)
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, y),
                size = Size(fillW.coerceAtMost(size.width), barH),
                cornerRadius = radius
            )
        }
        if (expectedMarker != null) {
            val x = size.width * expectedMarker.coerceIn(0.02f, 0.98f)
            drawLine(
                color = markerColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
