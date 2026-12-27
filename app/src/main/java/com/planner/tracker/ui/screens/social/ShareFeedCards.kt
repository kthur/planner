package com.planner.tracker.ui.screens.social

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CloudService
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerSpacing
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val reactionEmojis = listOf("👍", "🔥", "👏", "💪")

@Composable
fun GroupHeader(
    groupCode: String,
    userName: String,
    onLogout: () -> Unit,
    onLeaveGroup: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = PlannerTheme.colors
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var copied by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .padding(start = PlannerSpacing.screenHorizontal, end = 6.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$userName 님의 그룹",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "함께",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "동기화", tint = colors.primary)
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "그룹 메뉴", tint = colors.textSecondary)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("로그아웃") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                            onClick = { menuExpanded = false; onLogout() }
                        )
                        DropdownMenuItem(
                            text = { Text("그룹 탈퇴", color = colors.danger) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, tint = colors.danger) },
                            onClick = { menuExpanded = false; onLeaveGroup() }
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(PlannerRadius.pill),
            color = if (copied) colors.primaryContainer else colors.card,
            border = BorderStroke(1.dp, if (copied) colors.primary else colors.hairline),
            modifier = Modifier
                .clip(RoundedCornerShape(PlannerRadius.pill))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    clipboard.setText(AnnotatedString(groupCode))
                    copied = true
                    Toast.makeText(context, "초대 코드가 복사되었습니다.", Toast.LENGTH_SHORT).show()
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedContent(targetState = copied, label = "copy_icon_anim") { isCopied ->
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (isCopied) colors.onPrimaryContainer else colors.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = if (copied) "초대 코드 복사됨" else "초대 코드  $groupCode",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = if (copied) colors.onPrimaryContainer else colors.textPrimary
                )
            }
        }
    }
}

@Composable
internal fun GroupGoalsBoardCard(
    groupGoals: List<CloudService.SharedGoal>,
    categoriesMap: Map<String, CategoryEntity>,
    currentUserId: String,
    hasActiveGoalsToShare: Boolean,
    onOpenSharePicker: () -> Unit,
    onDeleteGroupGoal: (String) -> Unit
) {
    val colors = PlannerTheme.colors
    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(icon = Icons.Rounded.EmojiEvents, tint = colors.warning)
                Text(
                    text = "함께 도전하는 목표 (${groupGoals.size})",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            if (hasActiveGoalsToShare) {
                TextButton(onClick = onOpenSharePicker, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
                    Spacer(Modifier.width(2.dp))
                    Text("목표 공유", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.primary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (groupGoals.isEmpty()) {
            Text(
                text = "아직 공유된 목표가 없어요. '목표 공유'를 눌러 함께 도전해 보세요.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groupGoals.forEach { sg ->
                    val cat = categoriesMap[sg.category]
                    val catColor = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
                    val pct = (sg.progressRatio * 100).toInt().coerceIn(0, 100)
                    Surface(
                        shape = RoundedCornerShape(PlannerRadius.innerItem),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(26.dp).clip(CircleShape).background(catColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(sg.userName.take(1).uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = catColor)
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${sg.userName} · ${sg.title.ifBlank { cat?.displayName ?: sg.category }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pct}% 달성",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = if (pct >= 100) colors.success else colors.primary
                                    )
                                }
                                if (sg.userId == currentUserId) {
                                    IconButton(onClick = { onDeleteGroupGoal(sg.id) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "공유 목표 삭제", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Spacer(Modifier.width(8.dp))
                                }
                            }
                            LinearProgressIndicator(
                                progress = { sg.progressRatio.toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp, top = 4.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(PlannerRadius.pill)),
                                color = if (pct >= 100) colors.success else catColor,
                                trackColor = colors.card
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FeedItemCard(
    entry: CloudService.SharedEntry,
    categoriesMap: Map<String, CategoryEntity>,
    currentUserId: String,
    onToggleReaction: (String) -> Unit
) {
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    val dateFormat = remember { SimpleDateFormat("M월 d일 (E)", Locale.KOREA) }
    val entryDateStr = remember(entry.date) { dateFormat.format(Date(entry.date)) }
    val cat = categoriesMap[entry.category]
    val displayName = cat?.displayName ?: entry.category
    val catColor = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
    var showFullImage by remember { mutableStateOf(false) }

    val summaryText = when {
        entry.entryType == "COUNT" || (entry.entryType != "EVENT" && entry.count > 0 && entry.durationSeconds == 0 && entry.minutes == 0) -> "${entry.count}회 완료"
        entry.entryType == "EVENT" -> "이벤트 기록"
        else -> {
            val sec = if (entry.durationSeconds > 0) entry.durationSeconds else entry.minutes * 60
            "${TimeUtils.formatDurationSeconds(sec)} 기록"
        }
    }

    val snapshotTitle = entry.goalProgressSnapshot?.get("title") as? String
    val snapshotRatio = (entry.goalProgressSnapshot?.get("progressRatio") as? Number)?.toDouble()

    if (showFullImage && !entry.photoUrl.isNullOrEmpty()) {
        Dialog(
            onDismissRequest = { showFullImage = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(colors.scrim.copy(alpha = 0.94f)).clickable { showFullImage = false }
            ) {
                SubcomposeAsyncImage(
                    model = entry.photoUrl,
                    contentDescription = "공유 사진 전체 보기",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
                IconButton(
                    onClick = { showFullImage = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "닫기", tint = colors.white)
                }
            }
        }
    }

    PlannerCard(contentPadding = PaddingValues(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(catColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(entry.userName.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = catColor)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(entry.userName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text(entryDateStr, style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
            }
        }

        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(PlannerRadius.badge),
            color = colors.cardElevated,
            border = BorderStroke(1.dp, colors.hairline)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(catColor))
                Spacer(Modifier.width(6.dp))
                Text(displayName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Spacer(Modifier.width(8.dp))
                Text(summaryText, style = MaterialTheme.typography.labelMedium.tabular(), color = colors.textSecondary)
            }
        }

        if (!snapshotTitle.isNullOrBlank() && snapshotRatio != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                Text(
                    text = "$snapshotTitle · ${(snapshotRatio * 100).toInt().coerceIn(0, 100)}% 진행",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (!entry.locationName.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.success, modifier = Modifier.size(14.dp))
                Text(entry.locationName, style = MaterialTheme.typography.labelSmall, color = colors.success)
            }
        }

        if (entry.note.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(entry.note, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        }

        if (!entry.photoUrl.isNullOrEmpty()) {
            Spacer(Modifier.height(10.dp))
            SubcomposeAsyncImage(
                model = entry.photoUrl,
                contentDescription = "공유 사진",
                contentScale = ContentScale.Crop,
                loading = { ShimmerPlaceholder(Modifier.fillMaxSize()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showFullImage = true }
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val ownEmoji = entry.reactions[currentUserId]
            val emojiNames = mapOf("👍" to "좋아요", "🔥" to "응원 불꽃", "👏" to "박수", "💪" to "화이팅")
            reactionEmojis.forEach { emoji ->
                val count = entry.reactions.values.count { it == emoji }
                val selected = ownEmoji == emoji
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.04f else 1f,
                    animationSpec = PlannerMotion.snappySpring(),
                    label = "reaction_scale"
                )
                val desc = "${emojiNames[emoji] ?: emoji} ${count}명" + if (selected) ", 선택됨" else ""
                Surface(
                    shape = RoundedCornerShape(PlannerRadius.pill),
                    color = if (selected) colors.primaryContainer else colors.cardElevated,
                    border = BorderStroke(1.dp, if (selected) colors.primary else colors.hairline),
                    modifier = Modifier
                        .scale(scale)
                        .clip(RoundedCornerShape(PlannerRadius.pill))
                        .semantics { contentDescription = desc }
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleReaction(emoji)
                        }
                ) {
                    Text(
                        text = if (count > 0) "$emoji $count" else emoji,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.onPrimaryContainer else colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShimmerPlaceholder(modifier: Modifier = Modifier) {
    val colors = PlannerTheme.colors
    val inf = rememberInfiniteTransition(label = "shimmer")
    val alpha by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "shimmer_alpha"
    )
    Box(
        modifier = modifier
            .alpha(alpha)
            .background(colors.cardElevated)
    )
}
