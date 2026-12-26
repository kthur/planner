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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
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
import androidx.wear.compose.material.Icon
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

private val NavyBackground = Color(0xFF1A1A2E)
private val CardBackground = Color(0xFF1E2A4A)
private val AccentColor = Color(0xFFE94560)

fun parseCategoryColor(colorHex: String?): Color {
    if (colorHex.isNullOrEmpty()) return Color.White
    return try {
        val hex = if (colorHex.startsWith("#")) colorHex else "#$colorHex"
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color.White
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

/**
 * Wall-Clock Epoch timer ticker that avoids phone-watch SystemClock.elapsedRealtime() boot skew.
 */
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

    Scaffold(
        modifier = Modifier.background(NavyBackground),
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

@Composable
fun MainScreen(viewModel: WearViewModel, onNavigateToSelectCategory: (String) -> Unit) {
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

    Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
        if (isActive) {
            val primaryCat = activeCategories.firstOrNull().orEmpty()
            val catColor = parseCategoryColor(categoriesList.find { it.name == primaryCat }?.colorHex ?: "E94560")

            if (targetSec > 0) {
                CircularProgressIndicator(
                    progress = (elapsedSeconds.toFloat() / targetSec).coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 6.dp,
                    indicatorColor = if (isPaused) Color(0xFFFFB74D) else catColor,
                    trackColor = Color.DarkGray.copy(alpha = 0.5f)
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 4.dp,
                    indicatorColor = if (isPaused) Color(0xFFFFB74D) else catColor,
                    trackColor = Color.Transparent
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(
                    text = if (isPaused) "⏸ ${categoryDisplays.ifEmpty { "일시정지" }}" else categoryDisplays.ifEmpty { "측정 중" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPaused) Color(0xFFFFB74D) else catColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val hrs = elapsedSeconds / 3600
                val mins = (elapsedSeconds % 3600) / 60
                val secs = elapsedSeconds % 60
                val timeStr = if (hrs > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hrs, mins, secs) else String.format(Locale.ROOT, "%02d:%02d", mins, secs)
                Text(timeStr, fontSize = 23.sp, fontWeight = FontWeight.Black, color = Color.White)

                Spacer(Modifier.height(8.dp))
                if (confirmCancel) {
                    Text("측정을 취소할까요?", fontSize = 11.sp, color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { confirmCancel = false },
                            colors = ButtonDefaults.buttonColors(backgroundColor = Color.DarkGray),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Text("유지", fontSize = 9.sp, color = Color.White)
                        }
                        Button(
                            onClick = {
                                confirmCancel = false
                                viewModel.cancelTracking()
                            },
                            colors = ButtonDefaults.buttonColors(backgroundColor = AccentColor),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Text("취소", fontSize = 9.sp, color = Color.White)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { if (isPaused) viewModel.resumeTracking() else viewModel.pauseTracking() },
                            colors = ButtonDefaults.buttonColors(backgroundColor = if (isPaused) Color(0xFF4CAF50) else Color(0xFFFF9800)),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = if (isPaused) "재개" else "일시정지", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Button(
                            onClick = { viewModel.stopTracking() },
                            colors = ButtonDefaults.buttonColors(backgroundColor = AccentColor),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Button(
                            onClick = { confirmCancel = true },
                            colors = ButtonDefaults.buttonColors(backgroundColor = Color.DarkGray),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Text("Planner", fontSize = 16.sp, fontWeight = FontWeight.Black, color = AccentColor)
                Text(
                    text = "오늘 ${formatDurationShort(todaySeconds)} · 목표 ${goalPercent}%" + if (streak > 0) " · 🔥${streak}" else "",
                    fontSize = 10.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Chip(
                    onClick = { onNavigateToSelectCategory("track") },
                    label = { Text("시간 측정 시작", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Start") },
                    colors = ChipDefaults.chipColors(backgroundColor = CardBackground),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Chip(
                    onClick = { onNavigateToSelectCategory("quick_log") },
                    label = { Text("간편 기록", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = Color.DarkGray.copy(alpha = 0.5f)),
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
    Box(modifier = Modifier.fillMaxSize().background(NavyBackground)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Text("카테고리 선택", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.LightGray, modifier = Modifier.padding(bottom = 8.dp))
            }
            if (categories.isEmpty()) {
                item {
                    Text(
                        text = if (allCategories.isEmpty()) "동기화된 카테고리가 없습니다.\n모바일 앱을 열어주세요."
                        else "시간 측정 가능한 카테고리가 없습니다.",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(categories) { category ->
                    val typeTag = when (category.entryType) {
                        "COUNT" -> " #"
                        "EVENT" -> " 📍"
                        else -> ""
                    }
                    Chip(
                        onClick = { onCategorySelected(category) },
                        label = { Text("${category.displayName}$typeTag", color = Color.White, fontWeight = FontWeight.Bold) },
                        colors = ChipDefaults.chipColors(backgroundColor = CardBackground),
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
    Box(modifier = Modifier.fillMaxSize().background(NavyBackground)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Text("[$categoryDisplay] 타이머", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = catColor, modifier = Modifier.padding(bottom = 8.dp)) }
            items(durations) { (valStr, displayStr) ->
                Chip(
                    onClick = { onStart(valStr) },
                    label = { Text(displayStr, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = CardBackground),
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
    Box(modifier = Modifier.fillMaxSize().background(NavyBackground)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { Text("[$categoryDisplay] 시간 기록", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = catColor, modifier = Modifier.padding(bottom = 8.dp)) }
            items(options) { (mins, displayStr) ->
                Chip(
                    onClick = { onSave(mins) },
                    label = { Text(displayStr, fontWeight = FontWeight.Medium) },
                    colors = ChipDefaults.chipColors(backgroundColor = CardBackground),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                )
            }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
fun QuickCountScreen(categoryDisplay: String, colorHex: String, onSave: (Int) -> Unit) {
    val catColor = parseCategoryColor(colorHex)
    var count by remember { mutableIntStateOf(1) }
    Box(modifier = Modifier.fillMaxSize().background(NavyBackground).padding(12.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(categoryDisplay, color = catColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { if (count > 1) count-- }, colors = ButtonDefaults.buttonColors(backgroundColor = Color.DarkGray), modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = "감소", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text("${count}회", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                Button(onClick = { count++ }, colors = ButtonDefaults.buttonColors(backgroundColor = catColor), modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "증가", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Chip(
                onClick = { onSave(count) },
                label = { Text("저장하기", fontWeight = FontWeight.Bold) },
                colors = ChipDefaults.chipColors(backgroundColor = AccentColor),
                modifier = Modifier.fillMaxWidth(0.8f)
            )
        }
    }
}

@Composable
fun QuickEventScreen(categoryDisplay: String, colorHex: String, onSave: () -> Unit) {
    val catColor = parseCategoryColor(colorHex)
    Box(modifier = Modifier.fillMaxSize().background(NavyBackground).padding(16.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("📍 $categoryDisplay", color = catColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Chip(
                onClick = onSave,
                label = { Text("지금 체크하기", fontWeight = FontWeight.Bold) },
                colors = ChipDefaults.chipColors(backgroundColor = AccentColor),
                modifier = Modifier.fillMaxWidth(0.85f)
            )
        }
    }
}
