package com.planner.tracker.ui.screens.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Reflection
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.tabular

private val ratingLabels = listOf(1 to "힘듦", 2 to "아쉬움", 3 to "보통", 4 to "좋음", 5 to "최고")

@Composable
internal fun ReflectionCard(
    title: String,
    periodKey: String,
    existing: Reflection?,
    missedGoals: List<Goal>,
    onSave: (rating: Int, wins: String, blockers: String, nextAction: String) -> Unit,
    onAdjustGoalTarget: (Goal, Int) -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    var rating by remember(periodKey, existing?.id, existing?.updatedAt) { mutableIntStateOf(existing?.rating ?: 3) }
    var wins by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.wins.orEmpty()) }
    var blockers by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.blockers.orEmpty()) }
    var nextAction by remember(periodKey, existing?.id, existing?.updatedAt) { mutableStateOf(existing?.nextAction.orEmpty()) }
    var isEditing by remember(periodKey, existing?.id) { mutableStateOf(existing == null) }

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(icon = Icons.Rounded.EditNote, tint = colors.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            }
            if (existing != null && !isEditing) {
                TextButton(onClick = { isEditing = true }) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("편집", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!isEditing && existing != null) {
            // Cozy Journal Summary Mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "만족도 ${existing.rating}/5 (${ratingLabels.firstOrNull { it.first == existing.rating }?.second.orEmpty()})",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary
                )
                if (existing.wins.isNotBlank()) {
                    JournalSnippet("잘한 점", existing.wins)
                }
                if (existing.blockers.isNotBlank()) {
                    JournalSnippet("아쉬웠던 점", existing.blockers)
                }
                if (existing.nextAction.isNotBlank()) {
                    JournalSnippet("다음 실천", existing.nextAction)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("만족도", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ratingLabels.forEach { (score, label) ->
                        val selected = rating == score
                        val shape = RoundedCornerShape(PlannerRadius.innerItem)
                        Surface(
                            shape = shape,
                            color = if (selected) colors.primaryContainer else colors.cardElevated,
                            border = BorderStroke(1.dp, if (selected) colors.primary else colors.hairline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    rating = score
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$score",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onPrimaryContainer else colors.textPrimary
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.onPrimaryContainer else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = wins,
                    onValueChange = { wins = it },
                    label = { Text("잘한 점") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                OutlinedTextField(
                    value = blockers,
                    onValueChange = { blockers = it },
                    label = { Text("아쉬웠던 점 / 방해 요인") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                OutlinedTextField(
                    value = nextAction,
                    onValueChange = { nextAction = it },
                    label = { Text("다음 주기 실천 한 가지") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave(rating, wins, blockers, nextAction)
                        isEditing = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                    shape = RoundedCornerShape(PlannerRadius.pill),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("회고 저장", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (missedGoals.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(PlannerRadius.innerItem),
                color = colors.warning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "미달 목표 난이도 조정 제안 (-15%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.warning,
                        fontWeight = FontWeight.Bold
                    )
                    missedGoals.take(3).forEach { goal ->
                        val currentTarget = if (goal.targetMinutes > 0) goal.targetMinutes else goal.targetCount
                        val suggested = ((currentTarget * 0.85).toInt()).coerceAtLeast(1)
                        val unit = if (goal.targetMinutes > 0) "분" else "회"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${goal.displayTitle.ifBlank { goal.category }}: ${currentTarget}$unit → ${suggested}$unit",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onAdjustGoalTarget(goal, suggested) },
                                shape = RoundedCornerShape(PlannerRadius.pill),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                            ) {
                                Text("적용", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalSnippet(label: String, body: String) {
    val colors = PlannerTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PlannerRadius.innerItem))
            .padding(0.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(PlannerRadius.innerItem),
            color = colors.cardElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            }
        }
    }
}
