package com.planner.tracker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.ui.components.design.EmptyStateView
import com.planner.tracker.ui.screens.social.FeedItemCard
import com.planner.tracker.ui.screens.social.GroupGoalsBoardCard
import com.planner.tracker.ui.screens.social.GroupHeader
import com.planner.tracker.ui.screens.social.ShareAuthCard
import com.planner.tracker.ui.screens.social.ShareGroupCard
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.viewmodel.PlannerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    viewModel: PlannerViewModel,
    categories: List<CategoryEntity>
) {
    val colors = PlannerTheme.colors
    val context = LocalContext.current
    val currentUser by viewModel.currentUserState.collectAsStateWithLifecycle()
    val profile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val feed by viewModel.sharedFeed.collectAsStateWithLifecycle()
    val groupGoals by viewModel.groupGoals.collectAsStateWithLifecycle()
    val myGoals by viewModel.allActiveGoals.collectAsStateWithLifecycle()
    val categoriesMap = remember(categories) { categories.associateBy { it.name } }

    var isSubmitting by remember { mutableStateOf(false) }
    var showLeaveGroupConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showShareGoalSheet by remember { mutableStateOf(false) }
    var pendingDeleteGroupGoalId by remember { mutableStateOf<String?>(null) }

    val activeGoalsToShare = remember(myGoals) { myGoals.filter { it.status == "ACTIVE" } }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("로그아웃") },
            text = { Text("현재 계정에서 로그아웃할까요? 로컬 기록은 그대로 유지됩니다.") },
            confirmButton = {
                TextButton(onClick = { showLogoutConfirm = false; viewModel.logoutUser() }) {
                    Text("로그아웃", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    if (showLeaveGroupConfirm) {
        val gid = profile?.groupId.orEmpty()
        AlertDialog(
            onDismissRequest = { showLeaveGroupConfirm = false },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("그룹 탈퇴") },
            text = { Text("그룹($gid)에서 탈퇴할까요? 이후 공유 피드를 볼 수 없습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    showLeaveGroupConfirm = false
                    isSubmitting = true
                    viewModel.leaveGroup(gid) { _, msg ->
                        isSubmitting = false
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }) { Text("탈퇴", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showLeaveGroupConfirm = false }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    pendingDeleteGroupGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGroupGoalId = null },
            shape = RoundedCornerShape(PlannerRadius.sheet),
            containerColor = colors.card,
            title = { Text("공유 목표 삭제") },
            text = { Text("그룹에 공유한 이 목표를 삭제할까요? 내 로컬 목표는 유지됩니다.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteGroupGoal(gId); pendingDeleteGroupGoalId = null }) {
                    Text("삭제", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteGroupGoalId = null }) { Text("취소", color = colors.textSecondary) } }
        )
    }

    if (showShareGoalSheet) {
        ModalBottomSheet(
            onDismissRequest = { showShareGoalSheet = false },
            shape = RoundedCornerShape(topStart = PlannerRadius.sheet, topEnd = PlannerRadius.sheet),
            containerColor = colors.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("그룹에 공유할 목표 선택", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeGoalsToShare, key = { it.id }) { goal ->
                        val catName = categoriesMap[goal.category]?.displayName ?: goal.category
                        Surface(
                            shape = RoundedCornerShape(PlannerRadius.innerItem),
                            color = colors.cardElevated,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(PlannerRadius.innerItem)).clickable {
                                showShareGoalSheet = false
                                viewModel.publishGoalToGroup(goal) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(goal.displayTitle.ifBlank { catName }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(catName, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Icon(Icons.Rounded.Share, contentDescription = "공유하기", tint = colors.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        when {
            currentUser == null -> ShareAuthCard(
                onLogin = { email, pw ->
                    isSubmitting = true
                    viewModel.loginUser(email, pw) { _, msg ->
                        isSubmitting = false
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onRegister = { email, pw, name ->
                    isSubmitting = true
                    viewModel.registerUser(email, pw, name) { _, msg ->
                        isSubmitting = false
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            profile == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
            profile?.groupId.isNullOrEmpty() -> ShareGroupCard(
                onJoinGroup = { code ->
                    isSubmitting = true
                    viewModel.joinGroup(code) { ok, msg ->
                        isSubmitting = false
                        Toast.makeText(context, if (ok) "그룹 가입 성공: $msg" else msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onCreateGroup = { name ->
                    isSubmitting = true
                    viewModel.createGroup(name) { ok, msg ->
                        isSubmitting = false
                        Toast.makeText(context, if (ok) "그룹 생성 완료: $msg" else msg, Toast.LENGTH_LONG).show()
                    }
                },
                onLogout = { showLogoutConfirm = true }
            )
            else -> {
                val groupId = profile?.groupId.orEmpty()
                val displayName = profile?.displayName ?: currentUser?.email ?: "멤버"
                val uid = currentUser?.uid.orEmpty()

                Column(modifier = Modifier.fillMaxSize()) {
                    GroupHeader(
                        groupCode = groupId,
                        userName = displayName,
                        onLogout = { showLogoutConfirm = true },
                        onLeaveGroup = { showLeaveGroupConfirm = true },
                        onRefresh = {
                            viewModel.syncUnsyncedEntries()
                            Toast.makeText(context, "동기화를 요청했습니다.", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HorizontalDivider(color = colors.hairline, thickness = 1.dp)

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(
                            start = PlannerSpacing.screenHorizontal,
                            end = PlannerSpacing.screenHorizontal,
                            top = 12.dp,
                            bottom = 120.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "group_goals") {
                            GroupGoalsBoardCard(
                                groupGoals = groupGoals,
                                categoriesMap = categoriesMap,
                                currentUserId = uid,
                                hasActiveGoalsToShare = activeGoalsToShare.isNotEmpty(),
                                onOpenSharePicker = { showShareGoalSheet = true },
                                onDeleteGroupGoal = { pendingDeleteGroupGoalId = it }
                            )
                        }

                        if (feed.isEmpty()) {
                            item(key = "empty_feed") {
                                EmptyStateView(
                                    icon = Icons.Rounded.Groups,
                                    title = "아직 공유된 기록이 없습니다",
                                    subtitle = "기록을 저장하면 그룹 멤버와 함께 실시간으로 공유됩니다."
                                )
                            }
                        } else {
                            items(feed, key = { it.id }) { entry ->
                                FeedItemCard(
                                    entry = entry,
                                    categoriesMap = categoriesMap,
                                    currentUserId = uid,
                                    onToggleReaction = { emoji -> viewModel.toggleReaction(entry, emoji) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isSubmitting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.primary)
            }
        }
    }
}
