package com.planner.tracker.ui.screens.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Goal
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Template
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CarryOverBanner(
    items: List<PlanItem>,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onCarryOver: (PlanItem) -> Unit,
    onSkip: (PlanItem) -> Unit
) {
    val colors = PlannerTheme.colors
    PlannerCard(
        containerColor = colors.warning.copy(alpha = 0.11f),
        borderColor = colors.warning.copy(alpha = 0.3f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(icon = Icons.Rounded.History, tint = colors.warning, size = 30.dp, iconSize = 16.dp)
                Text(
                    text = "어제 미완료 계획 ${items.size}개",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.warning
                )
            }
            if (items.size > 3) {
                TextButton(onClick = onToggleShowAll, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(if (showAll) "접기" else "전체 보기", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val visible = if (showAll) items else items.take(3)
        visible.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onCarryOver(item) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("오늘로", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.primary)
                }
                TextButton(onClick = { onSkip(item) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("건너뛰기", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
internal fun TodayPlanRow(
    plan: PlanItem,
    category: CategoryEntity?,
    onToggleDone: () -> Unit,
    onStartTimer: () -> Unit,
    onQuickCount: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    val catColor = if (category != null) categoryColorFromHex(category.colorHex) else colors.primary
    val isDone = plan.status == "DONE"
    var menuExpanded by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val rowAlpha by animateFloatAsState(
        targetValue = if (isDone) 0.66f else 1f,
        animationSpec = PlannerMotion.gentleSpring(),
        label = "plan_row_alpha"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (isDone) 1.05f else 1f,
        animationSpec = PlannerMotion.snappySpring(),
        label = "plan_check_scale"
    )
    val checkTint by animateColorAsState(
        targetValue = if (isDone) colors.success else colors.textSecondary.copy(alpha = 0.65f),
        label = "plan_check_tint"
    )

    PlannerCard(
        modifier = Modifier.alpha(rowAlpha),
        containerColor = if (isDone) colors.card.copy(alpha = 0.72f) else colors.card,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleDone()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isDone) "완료 취소" else "완료 체크",
                    tint = checkTint,
                    modifier = Modifier.size(24.dp).scale(checkScale)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEdit)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = plan.title.ifBlank { category?.displayName ?: plan.category },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(catColor))
                    val sub = buildString {
                        append(category?.displayName ?: plan.category)
                        if (plan.plannedMinutes > 0) append(" · ${TimeUtils.formatDurationMinutes(plan.plannedMinutes)}")
                        if (plan.plannedCount > 0) append(" · ${plan.plannedCount}회")
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (plan.scheduledStartTime != null && plan.scheduledStartTime > 0L) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.info,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = timeFmt.format(Date(plan.scheduledStartTime)),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colors.info
                        )
                    }
                }
            }

            if (!isDone) {
                if (plan.plannedCount > 0 && plan.plannedMinutes == 0) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onQuickCount()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text("+1회", style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                } else {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStartTimer()
                        },
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = catColor.copy(alpha = 0.16f),
                            contentColor = catColor
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "타이머 시작", modifier = Modifier.size(22.dp))
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "계획 옵션",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("수정") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("삭제", color = colors.danger) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.danger) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun TodayEmptyPlanCard(
    suggestedGoals: List<Goal>,
    onAddGoalToPlan: (Goal) -> Unit
) {
    val colors = PlannerTheme.colors
    PlannerCard(
        containerColor = colors.card,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = "오늘 실행할 계획이 아직 없어요.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        if (suggestedGoals.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "진행 중인 목표에서 바로 추가",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestedGoals.take(5).forEach { goal ->
                    AssistChip(
                        onClick = { onAddGoalToPlan(goal) },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(goal.displayTitle.ifBlank { goal.category }) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun TodayRoutineStrip(
    templates: List<Template>,
    categoryMap: Map<String, CategoryEntity>,
    onQuickSave: (Template) -> Unit,
    onStartTimer: (Template) -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "원탭 루틴",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            templates.take(8).forEach { tmpl ->
                val cat = categoryMap[tmpl.category]
                val catColor = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
                val shape = RoundedCornerShape(PlannerRadius.innerItem)
                Surface(
                    shape = shape,
                    color = colors.card,
                    border = BorderStroke(1.dp, colors.hairline),
                    modifier = Modifier
                        .clip(shape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (tmpl.entryType == "DURATION" && tmpl.durationMinutes == 0) {
                                onStartTimer(tmpl)
                            } else {
                                onQuickSave(tmpl)
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(catColor))
                            Text(
                                text = tmpl.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            if (!tmpl.locationName.isNullOrBlank()) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = "위치 포함",
                                    tint = colors.success,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        val desc = when (tmpl.entryType) {
                            "COUNT" -> "+${tmpl.defaultCount}회 저장"
                            "EVENT" -> "이벤트 체크"
                            else -> if (tmpl.durationMinutes > 0) "${tmpl.durationMinutes}분 저장" else "타이머 시작"
                        }
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
