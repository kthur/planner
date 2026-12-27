package com.planner.tracker.ui.screens.social

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.components.design.HeroProgressRing
import com.planner.tracker.ui.components.design.IconBadge
import com.planner.tracker.ui.components.design.PlannerCard
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme

@Composable
fun ShareAuthCard(
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit
) {
    val colors = PlannerTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val emailValid = email.isBlank() || android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordValid = password.isEmpty() || password.length >= 6
    val canSubmit = email.isNotBlank() && emailValid && password.length >= 6

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.primaryContainer.copy(alpha = if (colors.isDark) 0.3f else 0.45f), colors.canvas)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroProgressRing(
                    progress = 0.78f,
                    size = 64.dp,
                    strokeWidth = 5.5.dp,
                    activeColor = colors.primary,
                    trackColor = colors.cardElevated
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = colors.primary, modifier = Modifier.size(26.dp))
                }
                Text("함께 성장하기", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text(
                    "그룹을 만들어 목표와 집중 기록을 나누고\n서로를 응원해 보세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            PlannerCard(contentPadding = PaddingValues(20.dp)) {
                SegmentedPillBar(
                    items = listOf("로그인", "회원가입"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
                Spacer(Modifier.height(18.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("이메일") },
                    isError = !emailValid,
                    supportingText = if (!emailValid) { { Text("올바른 이메일 형식을 입력하세요.") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedTab == 1) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("닉네임") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("비밀번호 (6자 이상)") },
                    isError = !passwordValid,
                    supportingText = if (!passwordValid) { { Text("비밀번호는 6자 이상이어야 합니다.") } } else null,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "비밀번호 숨기기" else "비밀번호 보기"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    enabled = canSubmit,
                    onClick = {
                        if (selectedTab == 0) onLogin(email.trim(), password.trim())
                        else onRegister(email.trim(), password.trim(), displayName.trim().ifBlank { "멤버" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                    shape = RoundedCornerShape(PlannerRadius.pill),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(if (selectedTab == 0) "로그인" else "가입하고 시작", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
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
    val colors = PlannerTheme.colors
    var groupCode by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        PlannerCard(contentPadding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(icon = Icons.Rounded.Groups, tint = colors.primary, size = 42.dp, iconSize = 22.dp)
                Column {
                    Text("공유 그룹 설정", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text("초대 코드로 참여하거나 새 그룹을 만드세요", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
            Spacer(Modifier.height(18.dp))
            AnimatedVisibility(visible = !isCreating) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = groupCode,
                        onValueChange = { groupCode = it },
                        label = { Text("초대 코드 (GP- 포함)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = groupCode.isNotBlank(),
                        onClick = { onJoinGroup(groupCode.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                        shape = RoundedCornerShape(PlannerRadius.pill),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("그룹 가입", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { isCreating = true },
                        shape = RoundedCornerShape(PlannerRadius.pill),
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("새 그룹 만들기", color = colors.primary, fontWeight = FontWeight.SemiBold) }
                }
            }
            AnimatedVisibility(visible = isCreating) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("새 그룹 이름") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = groupName.isNotBlank(),
                        onClick = { onCreateGroup(groupName.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                        shape = RoundedCornerShape(PlannerRadius.pill),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("새 그룹 생성", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { isCreating = false },
                        shape = RoundedCornerShape(PlannerRadius.pill),
                        border = BorderStroke(1.dp, colors.hairline),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("초대 코드로 가입하기", color = colors.primary, fontWeight = FontWeight.SemiBold) }
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.hairline)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.textSecondary)
                Spacer(Modifier.width(6.dp))
                Text("로그아웃", color = colors.textSecondary)
            }
        }
    }
}
