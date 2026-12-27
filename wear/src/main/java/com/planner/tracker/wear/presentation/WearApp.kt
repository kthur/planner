package com.planner.tracker.wear.presentation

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme as WearMaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlinx.coroutines.delay
import java.util.Locale

// Confirmed C안 · Warm Stone & Deep Forest (AMOLED optimized)
private val WearBlack = Color(0xFF000000)
private val WearCard = Color(0xFF141715)
private val WearElevated = Color(0xFF1E2420)
private val WearPrimary = Color(0xFF52B788)
private val WearOnPrimary = Color(0xFF071A11)
private val WearTextPrimary = Color(0xFFF2F4F1)
private val WearTextSecondary = Color(0xFF9AA59C)
private val WearWarning = Color(0xFFFBBF24)
private val WearDanger = Color(0xFFF87171)

private val PlannerWearColors = Colors(
    primary = WearPrimary,
    primaryVariant = Color(0xFF3E946C),
    secondary = Color(0xFF74C69D),
    secondaryVariant = Color(0xFF52B788),
    background = WearBlack,
    surface = WearCard,
    error = WearDanger,
    onPrimary = WearOnPrimary,
    onSecondary = WearOnPrimary,
    onBackground = WearTextPrimary,
    onSurface = WearTextPrimary,
    onSurfaceVariant = WearTextSecondary,
    onError = Color(0xFF2B0A0A)
)

fun parseCategoryColor(colorHex: String?): Color {
    if (colorHex.isNullOrEmpty()) return WearPrimary
    return try {
        val hex = if (colorHex.startsWith("#")) colorHex else "#$colorHex"
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        WearPrimary
    }
}

internal fun formatDurationShort(totalSeconds: Int): String {
    val sec = totalSeconds.coerceAtLeast(0)
    return when {
        sec == 0 -> "0분"
        sec < 60 -> "${sec}초"
        sec < 3600 -> "${sec / 60}분"
        else -> {
            val h = sec / 3600
            val m = (sec % 3600) / 60
            if (m > 0) "${h}시간 ${m}분" else "${h}시간"
        }
    }
}

@Composable
fun rememberWallClockTickSeconds(
    timerStatus: String,
    accumulatedSeconds: Long,
    resumedAtEpochMs: Long,
    targetSec: Int
): Long {
    fun calc(): Long {
        val raw = when (timerStatus) {
            WearViewModel.STATUS_RUNNING -> {
                val delta = if (resumedAtEpochMs > 0L) ((System.currentTimeMillis() - resumedAtEpochMs) / 1000L).coerceAtLeast(0L) else 0L
                accumulatedSeconds + delta
            }
            WearViewModel.STATUS_PAUSED -> accumulatedSeconds
            else -> 0L
        }
        return if (targetSec > 0) raw.coerceAtMost(targetSec.toLong()) else raw.coerceAtLeast(0L)
    }

    var seconds by remember(timerStatus, accumulatedSeconds, resumedAtEpochMs, targetSec) {
        mutableLongStateOf(calc())
    }

    LaunchedEffect(timerStatus, accumulatedSeconds, resumedAtEpochMs, targetSec) {
        if (timerStatus == WearViewModel.STATUS_RUNNING) {
            while (true) {
                seconds = calc()
                delay(500L)
            }
        } else {
            seconds = calc()
        }
    }
    return seconds
}

@Composable
fun WearApp(viewModel: WearViewModel = viewModel()) {
    val navController = rememberSwipeDismissableNavController()

    WearMaterialTheme(colors = PlannerWearColors) {
        Scaffold(
            modifier = Modifier.background(WearBlack),
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
        ) {
            SwipeDismissableNavHost(navController = navController, startDestination = "main") {
                composable("main") {
                    MainScreen(
                        viewModel = viewModel,
                        onNavigateToSelectCategory = { action -> navController.navigate("select_category/$action") }
                    )
                }
                composable("select_category/{action}") { backStackEntry ->
                    val action = backStackEntry.arguments?.getString("action") ?: "track"
                    CategorySelectScreen(
                        viewModel = viewModel,
                        timerOnly = action == "track",
                        onCategorySelected = { category ->
                            viewModel.selectCategory(category)
                            if (action == "track") {
                                navController.navigate("config_timer")
                            } else {
                                when (category.entryType) {
                                    "COUNT" -> navController.navigate("quick_count")
                                    "EVENT" -> navController.navigate("quick_event")
                                    else -> navController.navigate("quick_log")
                                }
                            }
                        }
                    )
                }
                composable("config_timer") {
                    val cat = viewModel.selectedCategory.collectAsState().value
                    if (cat == null) {
                        LaunchedEffect(Unit) { navController.popBackStack("main", false) }
                    } else {
                        TimerConfigScreen(cat.displayName, cat.colorHex) { durationMins ->
                            viewModel.startTracking(setOf(cat.name), cat.displayName, "", durationMins)
                            navController.popBackStack("main", false)
                        }
                    }
                }
                composable("quick_log") {
                    val cat = viewModel.selectedCategory.collectAsState().value
                    if (cat == null) {
                        LaunchedEffect(Unit) { navController.popBackStack("main", false) }
                    } else {
                        QuickLogScreen(cat.displayName, cat.colorHex) { mins ->
                            viewModel.quickLog(cat.name, mins, "Watch Quick Log")
                            navController.popBackStack("main", false)
                        }
                    }
                }
                composable("quick_count") {
                    val cat = viewModel.selectedCategory.collectAsState().value
                    if (cat == null) {
                        LaunchedEffect(Unit) { navController.popBackStack("main", false) }
                    } else {
                        QuickCountScreen(cat.displayName, cat.colorHex) { cnt ->
                            viewModel.quickLogCount(cat.name, cnt, "Watch Count")
                            navController.popBackStack("main", false)
                        }
                    }
                }
                composable("quick_event") {
                    val cat = viewModel.selectedCategory.collectAsState().value
                    if (cat == null) {
                        LaunchedEffect(Unit) { navController.popBackStack("main", false) }
                    } else {
                        QuickEventScreen(cat.displayName, cat.colorHex) {
                            viewModel.quickLogEvent(cat.name, "Watch Event")
                            navController.popBackStack("main", false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainScreen(viewModel: WearViewModel, onNavigateToSelectCategory: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val timerStatus by viewModel.timerStatus.collectAsState()
    val accumulatedSeconds by viewModel.accumulatedSeconds.collectAsState()
    val resumedAtEpochMs by viewModel.resumedAtEpochMs.collectAsState()
    val targetSec by viewModel.targetSec.collectAsState()
    val categoryDisplays by viewModel.categoryDisplays.collectAsState()
    val activeCategories by viewModel.activeCategories.collectAsState()
    val categoriesList by viewModel.categories.collectAsState()
    val todaySeconds by viewModel.todaySeconds.collectAsState()
    val goalPercent by viewModel.goalPercent.collectAsState()
    val streak by viewModel.currentStreak.collectAsState()

    val isActive = timerStatus == WearViewModel.STATUS_RUNNING || timerStatus == WearViewModel.STATUS_PAUSED
    val isPaused = timerStatus == WearViewModel.STATUS_PAUSED
    val elapsedSeconds = rememberWallClockTickSeconds(timerStatus, accumulatedSeconds, resumedAtEpochMs, targetSec)
    var confirmCancel by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (!isActive) confirmCancel = false
    }

    Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
        if (isActive) {
            val primaryCat = activeCategories.firstOrNull().orEmpty()
            val catColor = categoriesList.find { it.name == primaryCat }?.colorHex?.let { parseCategoryColor(it) } ?: WearPrimary

            if (targetSec > 0) {
                CircularProgressIndicator(
                    progress = (elapsedSeconds.toFloat() / targetSec).coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 6.dp,
                    indicatorColor = if (isPaused) WearWarning else catColor,
                    trackColor = WearElevated
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 4.dp,
                    indicatorColor = if (isPaused) WearWarning else WearPrimary,
                    trackColor = WearElevated.copy(alpha = 0.45f)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 10.dp)) {
                Text(
                    text = if (isPaused) "${categoryDisplays.ifEmpty { "일시정지" }} · 정지" else categoryDisplays.ifEmpty { "측정 중" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPaused) WearWarning else WearPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val hrs = elapsedSeconds / 3600
                val mins = (elapsedSeconds % 3600) / 60
                val secs = elapsedSeconds % 60
                val timeStr = if (hrs > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hrs, mins, secs) else String.format(Locale.ROOT, "%02d:%02d", mins, secs)
                Text(
                    text = timeStr,
                    style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = WearTextPrimary, fontFeatureSettings = "tnum")
                )

                Spacer(Modifier.height(8.dp))
                if (confirmCancel) {
                    Text("측정을 취소할까요?", fontSize = 11.sp, color = WearDanger, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { confirmCancel = false },
                            colors = ButtonDefaults.buttonColors(backgroundColor = WearElevated, contentColor = WearTextPrimary),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Text("유지", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                confirmCancel = false
                                viewModel.cancelTracking()
                            },
                            colors = ButtonDefaults.buttonColors(backgroundColor = WearDanger, contentColor = Color(0xFF2B0A0A)),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Text("취소", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isPaused) viewModel.resumeTracking() else viewModel.pauseTracking()
                            },
                            colors = ButtonDefaults.buttonColors(
                                backgroundColor = if (isPaused) WearPrimary else WearWarning,
                                contentColor = WearOnPrimary
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isPaused) "재개" else "일시정지",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.stopTracking()
                            },
                            colors = ButtonDefaults.buttonColors(backgroundColor = WearPrimary, contentColor = WearOnPrimary),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "종료 및 저장", modifier = Modifier.size(22.dp))
                        }
                        Button(
                            onClick = { confirmCancel = true },
                            colors = ButtonDefaults.buttonColors(backgroundColor = WearElevated, contentColor = WearTextPrimary),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "취소", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Text("Planner", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WearPrimary)
                Text(
                    text = "오늘 ${formatDurationShort(todaySeconds)} · 목표 ${goalPercent}%" + if (streak > 0) " · ${streak}일" else "",
                    style = TextStyle(fontSize = 11.sp, color = WearTextSecondary, fontFeatureSettings = "tnum"),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Chip(
                    onClick = { onNavigateToSelectCategory("track") },
                    label = { Text("시간 측정 시작", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                    colors = ChipDefaults.chipColors(backgroundColor = WearPrimary, contentColor = WearOnPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Chip(
                    onClick = { onNavigateToSelectCategory("quick_log") },
                    label = { Text("간편 기록", fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = WearCard, contentColor = WearTextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun CategorySelectScreen(
    viewModel: WearViewModel,
    timerOnly: Boolean = false,
    onCategorySelected: (WearCategory) -> Unit
) {
    val allCategories by viewModel.categories.collectAsState()
    val categories = remember(allCategories, timerOnly) {
        if (timerOnly) allCategories.filter { it.entryType == "DURATION" || it.entryType == "BOTH" }
        else allCategories
    }
    val listState = rememberScalingLazyListState()
    Box(modifier = Modifier.fillMaxSize().background(WearBlack)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Text("카테고리 선택", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WearTextSecondary, modifier = Modifier.padding(bottom = 8.dp))
            }
            if (categories.isEmpty()) {
                item {
                    Text(
                        text = if (allCategories.isEmpty()) "동기화된 카테고리가 없습니다.\n휴대폰 앱을 열어주세요."
                        else "시간 측정 가능한 카테고리가 없습니다.",
                        fontSize = 11.sp,
                        color = WearTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(categories) { category ->
                    val typeTag = when (category.entryType) {
                        "COUNT" -> " (횟수)"
                        "EVENT" -> " (이벤트)"
                        else -> ""
                    }
                    Chip(
                        onClick = { onCategorySelected(category) },
                        label = { Text("${category.displayName}$typeTag", color = WearTextPrimary, fontWeight = FontWeight.SemiBold) },
                        colors = ChipDefaults.chipColors(backgroundColor = WearCard),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    )
                }
            }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
fun TimerConfigScreen(categoryDisplay: String, colorHex: String, onStart: (String) -> Unit) {
    val catColor = parseCategoryColor(colorHex)
    val durations = listOf("0" to "제한 없음", "15" to "15분", "25" to "25분", "30" to "30분", "60" to "1시간", "90" to "1.5시간")
    val listState = rememberScalingLazyListState()
    Box(modifier = Modifier.fillMaxSize().background(WearBlack)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Text("$categoryDisplay 타이머", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = catColor, modifier = Modifier.padding(bottom = 8.dp)) }
            items(durations) { (valStr, displayStr) ->
                Chip(
                    onClick = { onStart(valStr) },
                    label = { Text(displayStr, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = WearCard, contentColor = WearTextPrimary),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                )
            }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
fun QuickLogScreen(categoryDisplay: String, colorHex: String, onSave: (Int) -> Unit) {
    val catColor = parseCategoryColor(colorHex)
    val options = listOf(15 to "15분", 30 to "30분", 45 to "45분", 60 to "1시간", 90 to "1.5시간", 120 to "2시간")
    val listState = rememberScalingLazyListState()
    Box(modifier = Modifier.fillMaxSize().background(WearBlack)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Text("$categoryDisplay 기록", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = catColor, modifier = Modifier.padding(bottom = 8.dp)) }
            items(options) { (mins, displayStr) ->
                Chip(
                    onClick = { onSave(mins) },
                    label = { Text(displayStr, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = WearCard, contentColor = WearTextPrimary),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                )
            }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
fun QuickCountScreen(categoryDisplay: String, colorHex: String, onSave: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val catColor = parseCategoryColor(colorHex)
    var count by remember { mutableIntStateOf(1) }
    Box(modifier = Modifier.fillMaxSize().background(WearBlack).padding(10.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(categoryDisplay, color = catColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (count > 1) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            count--
                        }
                    },
                    colors = ButtonDefaults.buttonColors(backgroundColor = WearElevated, contentColor = WearTextPrimary),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "감소", modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "${count}회",
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WearTextPrimary, fontFeatureSettings = "tnum")
                )
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        count++
                    },
                    colors = ButtonDefaults.buttonColors(backgroundColor = WearPrimary, contentColor = WearOnPrimary),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "증가", modifier = Modifier.size(20.dp))
                }
            }
            Chip(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSave(count)
                },
                label = { Text("저장하기", fontWeight = FontWeight.Bold) },
                colors = ChipDefaults.chipColors(backgroundColor = WearPrimary, contentColor = WearOnPrimary),
                modifier = Modifier.fillMaxWidth(0.84f)
            )
        }
    }
}

@Composable
fun QuickEventScreen(categoryDisplay: String, colorHex: String, onSave: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val catColor = parseCategoryColor(colorHex)
    Box(modifier = Modifier.fillMaxSize().background(WearBlack).padding(16.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(categoryDisplay, color = catColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Chip(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSave()
                },
                label = { Text("지금 체크하기", fontWeight = FontWeight.Bold) },
                colors = ChipDefaults.chipColors(backgroundColor = WearPrimary, contentColor = WearOnPrimary),
                modifier = Modifier.fillMaxWidth(0.88f)
            )
        }
    }
}
