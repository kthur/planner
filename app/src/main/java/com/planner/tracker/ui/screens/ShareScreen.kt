package com.planner.tracker.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CloudService
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.viewmodel.PlannerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val reactionEmojis = listOf("👍", "🔥", "👏", "💪")

@Composable
fun ShareScreen(
    viewModel: PlannerViewModel,
    categories: List<CategoryEntity>
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUserState.collectAsState()
    val profile by viewModel.userProfileState.collectAsState()
    val feed by viewModel.sharedFeed.collectAsState()
    val groupGoals by viewModel.groupGoals.collectAsState()
    val myGoals by viewModel.allActiveGoals.collectAsState()
    val categoriesMap = remember(categories) { categories.associateBy { it.name } }
    var isSubmitting by remember { mutableStateOf(false) }
    var showLeaveGroupConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var pendingDeleteGroupGoalId by remember { mutableStateOf<String?>(null) }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("로그아웃") },
            text = { Text("현재 계정에서 로그아웃할까요? 로컬 기록은 그대로 유지됩니다.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showLogoutConfirm = false
                    viewModel.logoutUser()
                }) { Text("로그아웃", color = Accent) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showLogoutConfirm = false }) { Text("취소") }
            }
        )
    }

    if (showLeaveGroupConfirm) {
        val gid = profile?.groupId.orEmpty()
        AlertDialog(
            onDismissRequest = { showLeaveGroupConfirm = false },
            title = { Text("그룹 탈퇴") },
            text = { Text("그룹($gid)에서 탈퇴할까요? 이후 공유 피드를 볼 수 없습니다.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showLeaveGroupConfirm = false
                    isSubmitting = true
                    viewModel.leaveGroup(gid) { _, msg ->
                        isSubmitting = false
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }) { Text("탈퇴", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showLeaveGroupConfirm = false }) { Text("취소") }
            }
        )
    }

    pendingDeleteGroupGoalId?.let { gId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGroupGoalId = null },
            title = { Text("공유 목표 삭제") },
            text = { Text("그룹에 공유한 이 목표를 삭제할까요? 내 로컬 목표는 유지됩니다.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.deleteGroupGoal(gId)
                    pendingDeleteGroupGoalId = null
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDeleteGroupGoalId = null }) { Text("취소") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
                CircularProgressIndicator(color = Accent)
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Weekly Goal Challenge Board
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("🏆 함께 도전하는 목표 (${groupGoals.size})", fontWeight = FontWeight.Bold)
                                    if (myGoals.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            myGoals.filter { it.status == "ACTIVE" }.take(4).forEach { goal ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        viewModel.publishGoalToGroup(goal) { _, msg ->
                                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    label = { Text("+ '${goal.displayTitle.ifBlank { goal.category }}' 공유", fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                    }
                                    if (groupGoals.isEmpty()) {
                                        Text(
                                            "아직 공유된 목표가 없어요. 위 칩을 눌러 내 목표를 공유해 보세요!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        groupGoals.forEach { sg ->
                                            val cat = categoriesMap[sg.category]
                                            val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent
                                            val pct = (sg.progressRatio * 100).toInt().coerceIn(0, 100)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .padding(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${sg.userName} · ${sg.title.ifBlank { cat?.displayName ?: sg.category }}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                        Text("$pct% 달성", fontSize = 11.sp, color = color)
                                                    }
                                                    if (sg.userId == uid) {
                                                        IconButton(onClick = { pendingDeleteGroupGoalId = sg.id }, modifier = Modifier.size(36.dp)) {
                                                            Icon(Icons.Default.Delete, contentDescription = "공유 목표 삭제", modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                LinearProgressIndicator(
                                                    progress = { (sg.progressRatio.toFloat()).coerceIn(0f, 1f) },
                                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                                    color = color,
                                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (feed.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                    Spacer(Modifier.height(10.dp))
                                    Text("아직 공유된 기록이 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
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
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Accent)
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
    val dateFormat = remember { SimpleDateFormat("yyyy년 M월 d일 (E)", Locale.KOREAN) }
    val entryDateStr = remember(entry.date) { dateFormat.format(Date(entry.date)) }
    val cat = categoriesMap[entry.category]
    val displayName = cat?.displayName ?: entry.category
    val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent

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

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(36.dp).background(color.copy(alpha = 0.2f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(entry.userName.take(1).uppercase(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(entry.userName, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(entryDateStr, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.background(color.copy(alpha = 0.1f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(displayName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
                Spacer(Modifier.width(8.dp))
                Text(summaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }

            if (!snapshotTitle.isNullOrBlank() && snapshotRatio != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "🎯 $snapshotTitle · ${(snapshotRatio * 100).toInt().coerceIn(0, 100)}% 진행",
                    fontSize = 11.sp,
                    color = Accent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!entry.locationName.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("📍 ${entry.locationName}", fontSize = 12.sp, color = Color(0xFF4CAF50))
            }

            if (entry.note.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(entry.note, fontSize = 13.sp, lineHeight = 18.sp)
            }

            if (!entry.photoUrl.isNullOrEmpty()) {
                Spacer(Modifier.height(10.dp))
                AsyncImage(
                    model = entry.photoUrl,
                    contentDescription = "공유 사진",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))
                )
            }

            // Emoji Reaction Bar
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val ownEmoji = entry.reactions[currentUserId]
                val emojiNames = mapOf("👍" to "좋아요", "🔥" to "응원 불꽃", "👏" to "박수", "💪" to "화이팅")
                reactionEmojis.forEach { emoji ->
                    val count = entry.reactions.values.count { it == emoji }
                    val selected = ownEmoji == emoji
                    val desc = "${emojiNames[emoji] ?: emoji} ${count}명" + if (selected) ", 선택됨" else ""
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleReaction(emoji) },
                        modifier = Modifier.semantics { contentDescription = desc },
                        label = { Text(if (count > 0) "$emoji $count" else emoji, fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@Composable
fun ShareAuthCard(
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), contentAlignment = Alignment.Center) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("함께 성장하기", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Accent)
                Spacer(Modifier.height(6.dp))
                Text("로그인하여 친구들과 목표·기록을 공유하세요", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(18.dp))
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(tabPositions[selectedTab]), color = Accent)
                    }
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("로그인") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("회원가입") })
                }
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("이메일") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent),
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedTab == 1) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("닉네임") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("비밀번호 (6자 이상)") },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) "비밀번호 숨기기" else "비밀번호 보기"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    enabled = email.isNotBlank() && password.length >= 6,
                    onClick = {
                        if (selectedTab == 0) onLogin(email.trim(), password.trim())
                        else onRegister(email.trim(), password.trim(), displayName.trim().ifBlank { "멤버" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(if (selectedTab == 0) "로그인" else "가입하고 시작", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun ShareGroupCard(
    onJoinGroup: (String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onLogout: () -> Unit
) {
    var groupCode by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), contentAlignment = Alignment.Center) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("공유 그룹 설정", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Accent)
                Spacer(Modifier.height(16.dp))
                AnimatedVisibility(visible = !isCreating) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = groupCode, onValueChange = { groupCode = it }, label = { Text("초대 코드 (GP- 포함)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        Button(enabled = groupCode.isNotBlank(), onClick = { onJoinGroup(groupCode.trim()) }, colors = ButtonDefaults.buttonColors(containerColor = Accent), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("그룹 가입", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("새 그룹 만들기", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { isCreating = true })
                    }
                }
                AnimatedVisibility(visible = isCreating) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("새 그룹 이름") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        Button(enabled = groupName.isNotBlank(), onClick = { onCreateGroup(groupName.trim()) }, colors = ButtonDefaults.buttonColors(containerColor = Accent), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("새 그룹 생성", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("초대 코드로 가입하기", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { isCreating = false })
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surface, thickness = 1.dp)
                TextButtonHelper("로그아웃", Icons.AutoMirrored.Filled.ExitToApp, MaterialTheme.colorScheme.onSurfaceVariant, onLogout)
            }
        }
    }
}

@Composable
fun GroupHeader(
    groupCode: String,
    userName: String,
    onLogout: () -> Unit,
    onLeaveGroup: () -> Unit,
    onRefresh: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("함께", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Accent)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("초대 코드: $groupCode", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(groupCode))
                            Toast.makeText(context, "초대 코드가 복사되었습니다.", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "초대 코드 복사", tint = Accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Row {
                IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "동기화", tint = Accent) }
                IconButton(onClick = onLeaveGroup) { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "그룹 탈퇴") }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).background(Accent.copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(13.dp), tint = Accent)
                }
                Spacer(Modifier.width(6.dp))
                Text("$userName 님", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "로그아웃",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Accent,
                modifier = Modifier.clickable { onLogout() }.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun TextButtonHelper(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color)
    }
}
