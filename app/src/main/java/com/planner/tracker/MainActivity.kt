package com.planner.tracker

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.planner.tracker.data.Entry
import com.planner.tracker.ui.components.QuickRecordBottomSheet
import com.planner.tracker.ui.components.RecordMode
import com.planner.tracker.ui.components.design.GlobalMiniTimerBar
import com.planner.tracker.ui.components.design.HeroProgressRing
import com.planner.tracker.ui.screens.GoalsScreen
import com.planner.tracker.ui.screens.InsightsScreen
import com.planner.tracker.ui.screens.OnboardingScreen
import com.planner.tracker.ui.screens.SettingsScreen
import com.planner.tracker.ui.screens.ShareScreen
import com.planner.tracker.ui.screens.TodayScreen
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.viewmodel.ExportViewModel
import com.planner.tracker.viewmodel.PlannerViewModel
import kotlinx.coroutines.launch
import java.util.Calendar

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    BottomNavTab("today", "오늘", Icons.Rounded.Today, Icons.Outlined.Today),
    BottomNavTab("goals", "목표", Icons.Rounded.Flag, Icons.Outlined.Flag),
    BottomNavTab("insights", "인사이트", Icons.Rounded.Insights, Icons.Outlined.Insights),
    BottomNavTab("social", "함께", Icons.Rounded.Groups, Icons.Outlined.Groups)
)

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: PlannerViewModel
    private lateinit var exportViewModel: ExportViewModel

    private val exportJsonLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@registerForActivityResult
        exportViewModel.exportDataAsJson(uri) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    private val importJsonLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        exportViewModel.importDataFromJson(uri) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    private val exportCsvLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@registerForActivityResult
        exportViewModel.exportDataAsCsv(uri) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }

    private val pendingDeepLinkState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[PlannerViewModel::class.java]
        exportViewModel = ViewModelProvider(this)[ExportViewModel::class.java]
        if (savedInstanceState == null) {
            pendingDeepLinkState.value = intent
        }

        setContent {
            val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
            val prefsLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
            val timerLoaded by viewModel.timerLoaded.collectAsStateWithLifecycle()
            val categories by viewModel.categories.collectAsStateWithLifecycle()
            val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
            val todayDayStart by viewModel.todayDayStart.collectAsStateWithLifecycle()
            val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
            val currentYear by viewModel.currentYear.collectAsStateWithLifecycle()
            val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
            val todayEntries by viewModel.todayEntries.collectAsStateWithLifecycle()
            val entriesForSelectedDate by viewModel.entriesForSelectedDate.collectAsStateWithLifecycle()
            val todayPlanItems by viewModel.todayPlanItems.collectAsStateWithLifecycle()
            val selectedDayPlanItems by viewModel.selectedDayPlanItems.collectAsStateWithLifecycle()
            val carryOverPlanItems by viewModel.carryOverPlanItems.collectAsStateWithLifecycle()
            val suggestedGoals by viewModel.suggestedGoalsForToday.collectAsStateWithLifecycle()
            val goals by viewModel.goals.collectAsStateWithLifecycle()
            val archivedGoals by viewModel.archivedGoals.collectAsStateWithLifecycle()
            val allActiveGoals by viewModel.allActiveGoals.collectAsStateWithLifecycle()
            val goalProgressMap by viewModel.goalProgressMap.collectAsStateWithLifecycle()
            val todayGoalPercent by viewModel.todayGoalPercent.collectAsStateWithLifecycle()
            val templates by viewModel.templates.collectAsStateWithLifecycle()
            val currentStreak by viewModel.currentStreak.collectAsStateWithLifecycle()
            val timerState by viewModel.timerState.collectAsStateWithLifecycle()
            // Note: elapsedSeconds is intentionally NOT collected here; GlobalMiniTimerBar isolates 1s ticks.
            val locationState by viewModel.locationState.collectAsStateWithLifecycle()
            val isFetchingLocation by viewModel.isFetchingLocation.collectAsStateWithLifecycle()
            val gpsEntries by viewModel.gpsEntries.collectAsStateWithLifecycle()
            val dailyStats by viewModel.dailyStats.collectAsStateWithLifecycle()
            val weeklyStats by viewModel.weeklyStats.collectAsStateWithLifecycle()
            val monthlyStats by viewModel.monthlyStats.collectAsStateWithLifecycle()
            val weeklyDailyStats by viewModel.weeklyDailyStats.collectAsStateWithLifecycle()
            val monthlyDailyStats by viewModel.monthlyDailyStats.collectAsStateWithLifecycle()
            val monthlyDailyCategoryMap by viewModel.monthlyDailyCategoryMap.collectAsStateWithLifecycle()
            val hourlyStats by viewModel.hourlyStats.collectAsStateWithLifecycle()
            val currentWeeklyReflection by viewModel.currentWeeklyReflection.collectAsStateWithLifecycle()
            val currentMonthlyReflection by viewModel.currentMonthlyReflection.collectAsStateWithLifecycle()
            val userProfile by viewModel.userProfileState.collectAsStateWithLifecycle()

            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            var showQuickRecord by rememberSaveable { mutableStateOf(false) }
            var quickRecordMode by remember { mutableStateOf(RecordMode.TIMER) }
            var quickRecordGoalId by rememberSaveable { mutableStateOf<Long?>(null) }
            var quickRecordCategory by rememberSaveable { mutableStateOf<String?>(null) }
            var focusedGoalId by rememberSaveable { mutableStateOf<Long?>(null) }
            var insightsInitialTab by rememberSaveable { mutableStateOf(0) }
            var focusedMapEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
            var hasTempPresetLocation by remember { mutableStateOf(false) }

            val handleDeleteWithUndo: (Entry) -> Unit = { entry ->
                viewModel.deleteEntry(entry, deletePhotoFile = false)
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "기록이 삭제되었습니다.",
                        actionLabel = "되돌리기",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreEntry(entry)
                    }
                }
            }

            LaunchedEffect(Unit) {
                viewModel.celebrationMessage.collect { msg ->
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
            }

            PlannerTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColorEnabled
            ) {
                val colors = PlannerTheme.colors
                if (!prefsLoaded) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(colors.canvas),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            HeroProgressRing(
                                progress = 0.72f,
                                size = 64.dp,
                                strokeWidth = 5.5.dp,
                                activeColor = colors.primary,
                                trackColor = colors.cardElevated
                            )
                            Text(
                                text = "Planner",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        }
                    }
                    return@PlannerTheme
                }

                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val showChrome = currentRoute != "onboarding" && currentRoute != "settings"
                val showFab = currentRoute == "today" || currentRoute == "goals"

                if (showQuickRecord) {
                    QuickRecordBottomSheet(
                        selectedDate = if (currentRoute == "today") todayDayStart else selectedDate,
                        categories = activeCategories.ifEmpty { categories },
                        goals = allActiveGoals,
                        templates = templates,
                        isGpsDefaultEnabled = prefs.gpsDefaultEnabled,
                        locationState = locationState,
                        isFetchingLocation = isFetchingLocation,
                        initialMode = quickRecordMode,
                        initialGoalId = quickRecordGoalId,
                        initialCategory = quickRecordCategory,
                        onToggleGpsDefault = viewModel::setGpsDefaultEnabled,
                        onFetchLocation = viewModel::fetchCurrentLocation,
                        onClearLocation = viewModel::clearLocation,
                        onStartTimer = { cats, displays, note, timerMin, photo, goalId, planId ->
                            viewModel.startTracking(cats, displays, note, timerMin, photo, goalId, planId)
                        },
                        onSaveEntry = { cat, durSec, note, start, end, entryType, count, photo, skipAutoLoc, goalId, planId ->
                            viewModel.addEntry(
                                category = cat,
                                minutes = durSec / 60,
                                durationSeconds = durSec,
                                note = note,
                                startTime = start,
                                endTime = end,
                                entryType = entryType,
                                count = count,
                                photoUri = photo,
                                skipAutoLocation = skipAutoLoc,
                                goalId = goalId,
                                planItemId = planId
                            )
                        },
                        onUseTemplate = { tmpl ->
                            viewModel.useTemplate(tmpl)
                            if (tmpl.latitude != null && tmpl.longitude != null) {
                                hasTempPresetLocation = true
                                viewModel.setPresetLocation(tmpl.latitude, tmpl.longitude, tmpl.locationName)
                            }
                        },
                        onAddCategory = viewModel::createCategory,
                        onDismiss = {
                            showQuickRecord = false
                            quickRecordGoalId = null
                            quickRecordCategory = null
                            if (hasTempPresetLocation) {
                                hasTempPresetLocation = false
                                viewModel.clearLocation()
                            }
                        }
                    )
                }

                Scaffold(
                    containerColor = colors.canvas,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (showFab) {
                            FloatingActionButton(
                                onClick = {
                                    if (hasTempPresetLocation) {
                                        hasTempPresetLocation = false
                                        viewModel.clearLocation()
                                    }
                                    quickRecordMode = RecordMode.TIMER
                                    quickRecordGoalId = null
                                    quickRecordCategory = null
                                    showQuickRecord = true
                                },
                                shape = RoundedCornerShape(PlannerRadius.fab),
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "빠른 기록", modifier = Modifier.size(26.dp))
                            }
                        }
                    },
                    bottomBar = {
                        if (showChrome) {
                            Column(modifier = Modifier.background(colors.canvas)) {
                                // Global floating mini timer accessible on all 4 primary tabs
                                GlobalMiniTimerBar(
                                    timerState = timerState,
                                    elapsedSecondsFlow = viewModel.elapsedSeconds,
                                    onPause = viewModel::pauseTracking,
                                    onResume = viewModel::resumeTracking,
                                    onStop = { saveUnder60, pad ->
                                        viewModel.stopAndSaveTimer(saveUnder60Seconds = saveUnder60, padToOneMinute = pad)
                                    },
                                    onCancel = viewModel::cancelTracking,
                                    onOpenToday = {
                                        navController.navigate("today") {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                                HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                                NavigationBar(
                                    containerColor = colors.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    mainTabs.forEach { tab ->
                                        val isSelected = currentRoute?.startsWith(tab.route) == true
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                if (tab.route == "insights") {
                                                    insightsInitialTab = 0
                                                }
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = null
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = colors.onPrimaryContainer,
                                                selectedTextColor = colors.primary,
                                                indicatorColor = colors.primaryContainer,
                                                unselectedIconColor = colors.textSecondary,
                                                unselectedTextColor = colors.textSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    val startDest = remember(prefs.onboardingCompleted) {
                        if (prefs.onboardingCompleted) "today" else "onboarding"
                    }

                    NavHost(
                        navController = navController,
                        startDestination = startDest,
                        modifier = Modifier.padding(padding),
                        enterTransition = { PlannerMotion.tabEnter },
                        exitTransition = { PlannerMotion.tabExit },
                        popEnterTransition = { PlannerMotion.popEnter },
                        popExitTransition = { PlannerMotion.popExit }
                    ) {
                        composable("onboarding") {
                            OnboardingScreen(
                                categories = activeCategories.ifEmpty { categories },
                                onAddPresetGoal = { cat, title, pType, tMin, tCnt ->
                                    viewModel.saveGoalFromForm(
                                        existing = null,
                                        category = cat,
                                        title = title,
                                        periodType = pType,
                                        targetMinutes = tMin,
                                        targetCount = tCnt,
                                        deadline = 0L,
                                        autoComplete = true
                                    )
                                },
                                onFinish = { remEnabled, remHour, remMin ->
                                    viewModel.completeOnboarding(remEnabled, remHour, remMin)
                                    navController.navigate("today") {
                                        popUpTo("onboarding") { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(
                            route = "today",
                            deepLinks = listOf(navDeepLink { uriPattern = "planner://today" })
                        ) {
                            TodayScreen(
                                todayDayStart = todayDayStart,
                                categories = categories,
                                activeCategories = activeCategories,
                                todayEntries = todayEntries,
                                todayPlanItems = todayPlanItems,
                                carryOverPlanItems = carryOverPlanItems,
                                suggestedGoals = suggestedGoals,
                                goals = allActiveGoals,
                                goalProgressMap = goalProgressMap,
                                todayGoalPercentOverride = todayGoalPercent,
                                templates = templates,
                                currentStreak = currentStreak,
                                onStartTimerForPlan = { plan ->
                                    val catDisplay = categories.firstOrNull { it.name == plan.category }?.displayName ?: plan.category
                                    viewModel.startTracking(
                                        categories = setOf(plan.category),
                                        categoryDisplays = catDisplay,
                                        note = plan.title,
                                        timerMinutes = if (plan.plannedMinutes > 0) plan.plannedMinutes.toString() else "",
                                        goalId = plan.goalId,
                                        planItemId = plan.id
                                    )
                                },
                                onQuickCountForPlan = { plan ->
                                    viewModel.addEntry(
                                        category = plan.category,
                                        minutes = 0,
                                        durationSeconds = 0,
                                        note = plan.title,
                                        startTime = System.currentTimeMillis(),
                                        endTime = System.currentTimeMillis(),
                                        entryType = "COUNT",
                                        count = 1,
                                        goalId = plan.goalId,
                                        planItemId = plan.id
                                    )
                                },
                                onTogglePlanDone = viewModel::togglePlanDone,
                                onCarryOverPlan = viewModel::carryOverPlanItem,
                                onSkipPlan = viewModel::skipPlanItem,
                                onDeletePlan = viewModel::deletePlanItem,
                                onAddPlanItem = { cat, title, min, cnt, gId, startMs, endMs ->
                                    viewModel.addPlanItem(todayDayStart, cat, title, min, cnt, gId, startMs, endMs)
                                },
                                onUpdatePlanItem = viewModel::updatePlanItem,
                                onAddGoalToTodayPlan = viewModel::addGoalToTodayPlan,
                                onQuickSaveTemplate = { tmpl ->
                                    viewModel.useTemplate(tmpl)
                                    val now = System.currentTimeMillis()
                                    val durSec = if (tmpl.entryType == "DURATION") tmpl.durationMinutes * 60 else 0
                                    viewModel.addEntry(
                                        category = tmpl.category,
                                        minutes = if (tmpl.entryType == "DURATION") tmpl.durationMinutes else 0,
                                        durationSeconds = durSec,
                                        note = tmpl.note,
                                        startTime = if (durSec > 0) now - durSec * 1000L else now,
                                        endTime = if (tmpl.entryType == "EVENT") 0L else now,
                                        entryType = tmpl.entryType,
                                        count = if (tmpl.entryType == "COUNT") tmpl.defaultCount.coerceAtLeast(1) else 0,
                                        latitude = tmpl.latitude,
                                        longitude = tmpl.longitude,
                                        locationName = tmpl.locationName,
                                        goalId = tmpl.goalId
                                    )
                                    scope.launch { snackbarHostState.showSnackbar("'${tmpl.name}' 저장됨") }
                                },
                                onStartTimerTemplate = { tmpl ->
                                    viewModel.useTemplate(tmpl)
                                    if (tmpl.latitude != null && tmpl.longitude != null) {
                                        viewModel.setPresetLocation(tmpl.latitude, tmpl.longitude, tmpl.locationName)
                                    }
                                    val catDisplay = categories.firstOrNull { it.name == tmpl.category }?.displayName ?: tmpl.category
                                    viewModel.startTracking(
                                        categories = setOf(tmpl.category),
                                        categoryDisplays = catDisplay,
                                        note = tmpl.note,
                                        timerMinutes = "",
                                        goalId = tmpl.goalId
                                    )
                                },
                                onEditEntry = viewModel::updateEntry,
                                onAdjustEntryCount = { entry, delta ->
                                    val next = (entry.count + delta).coerceAtLeast(1)
                                    viewModel.updateEntry(entry.copy(count = next))
                                },
                                onDeleteEntryWithUndo = handleDeleteWithUndo,
                                onLocationClick = { entry ->
                                    insightsInitialTab = 3
                                    focusedMapEntryId = entry.id
                                    navController.navigate("insights") {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenSettings = { navController.navigate("settings") },
                                onOpenGoals = {
                                    navController.navigate("goals") {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenQuickRecord = {
                                    quickRecordMode = RecordMode.TIMER
                                    quickRecordGoalId = null
                                    quickRecordCategory = null
                                    showQuickRecord = true
                                },
                                onAddCategory = viewModel::createCategory
                            )
                        }

                        composable(
                            route = "goals",
                            deepLinks = listOf(navDeepLink { uriPattern = "planner://goals" })
                        ) {
                            GoalsScreen(
                                currentYear = currentYear,
                                currentMonth = currentMonth,
                                goals = goals,
                                archivedGoals = archivedGoals,
                                goalProgressMap = goalProgressMap,
                                categories = categories,
                                activeCategories = activeCategories,
                                isInGroup = !userProfile?.groupId.isNullOrBlank(),
                                focusedGoalId = focusedGoalId,
                                onConsumeFocusedGoal = { focusedGoalId = null },
                                onPrevMonth = {
                                    val cal = Calendar.getInstance().apply { set(currentYear, currentMonth - 1, 1); add(Calendar.MONTH, -1) }
                                    viewModel.setCurrentMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                                },
                                onNextMonth = {
                                    val cal = Calendar.getInstance().apply { set(currentYear, currentMonth - 1, 1); add(Calendar.MONTH, 1) }
                                    viewModel.setCurrentMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                                },
                                onSaveGoal = viewModel::saveGoalFromForm,
                                onToggleComplete = viewModel::toggleGoalComplete,
                                onArchiveGoal = viewModel::archiveGoal,
                                onRestoreGoal = viewModel::restoreGoal,
                                onDuplicateGoalNextMonth = viewModel::duplicateGoalToNextMonth,
                                onDeleteGoal = viewModel::deleteGoal,
                                onAddGoalToTodayPlan = viewModel::addGoalToTodayPlan,
                                onStartTimerForGoal = { goal ->
                                    val display = categories.firstOrNull { it.name == goal.category }?.displayName ?: goal.category
                                    viewModel.startTracking(setOf(goal.category), display, goal.displayTitle, "", goalId = goal.id)
                                    navController.navigate("today") {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onQuickIncrementCount = { goal -> viewModel.quickIncrementGoalCount(goal, 1) },
                                onShareGoalToGroup = { goal ->
                                    viewModel.publishGoalToGroup(goal) { _, msg ->
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onAddCategory = viewModel::createCategory
                            )
                        }

                        composable(
                            route = "insights",
                            deepLinks = listOf(
                                navDeepLink { uriPattern = "planner://stats?period={period}" },
                                navDeepLink { uriPattern = "planner://insights/map?focusEntryId={focusEntryId}" }
                            ),
                            arguments = listOf(
                                navArgument("period") { type = NavType.StringType; nullable = true; defaultValue = null },
                                navArgument("focusEntryId") { type = NavType.StringType; nullable = true; defaultValue = null }
                            )
                        ) {
                            InsightsScreen(
                                selectedDate = selectedDate,
                                currentYear = currentYear,
                                currentMonth = currentMonth,
                                categories = categories,
                                activeCategories = activeCategories,
                                entriesForSelectedDate = entriesForSelectedDate,
                                selectedDayPlanItems = selectedDayPlanItems,
                                goals = goals,
                                goalProgressMap = goalProgressMap,
                                dailyStats = dailyStats,
                                weeklyStats = weeklyStats,
                                monthlyStats = monthlyStats,
                                weeklyDailyStats = weeklyDailyStats,
                                monthlyDailyStats = monthlyDailyStats,
                                monthlyDailyCategoryMap = monthlyDailyCategoryMap,
                                hourlyStats = hourlyStats,
                                currentWeeklyReflection = currentWeeklyReflection,
                                currentMonthlyReflection = currentMonthlyReflection,
                                gpsEntries = gpsEntries,
                                locationState = locationState,
                                currentStreak = currentStreak,
                                insightsUseCase = viewModel.insightsUseCase,
                                initialTabIndex = insightsInitialTab,
                                focusedMapEntryId = focusedMapEntryId,
                                onConsumeFocusedMapEntry = { focusedMapEntryId = null },
                                onSelectDate = viewModel::setSelectedDate,
                                onPrevMonth = {
                                    val cal = Calendar.getInstance().apply { set(currentYear, currentMonth - 1, 1); add(Calendar.MONTH, -1) }
                                    viewModel.setCurrentMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                                },
                                onNextMonth = {
                                    val cal = Calendar.getInstance().apply { set(currentYear, currentMonth - 1, 1); add(Calendar.MONTH, 1) }
                                    viewModel.setCurrentMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
                                },
                                onEditEntry = viewModel::updateEntry,
                                onAdjustEntryCount = { entry, delta ->
                                    val next = (entry.count + delta).coerceAtLeast(1)
                                    viewModel.updateEntry(entry.copy(count = next))
                                },
                                onDeleteEntryWithUndo = handleDeleteWithUndo,
                                onSaveReflection = viewModel::saveReflection,
                                onAdjustGoalTarget = { goal, newTarget ->
                                    if (goal.targetMinutes > 0) viewModel.upsertGoal(goal.copy(targetMinutes = newTarget))
                                    else viewModel.upsertGoal(goal.copy(targetCount = newTarget))
                                },
                                onShareStatsCard = { dateText, totalMinutes, streak, topCat ->
                                    exportViewModel.shareStatsCard(this@MainActivity, dateText, totalMinutes, streak, topCat)
                                },
                                onFetchLocation = viewModel::fetchCurrentLocation,
                                onStartRecordAtLocation = { lat, lng, name ->
                                    hasTempPresetLocation = true
                                    viewModel.setPresetLocation(lat, lng, name)
                                    quickRecordMode = RecordMode.TIMER
                                    showQuickRecord = true
                                }
                            )
                        }

                        composable("social") {
                            ShareScreen(viewModel = viewModel, categories = categories)
                        }

                        composable(
                            route = "settings",
                            enterTransition = { PlannerMotion.pushEnter },
                            exitTransition = { PlannerMotion.pushExit },
                            popEnterTransition = { PlannerMotion.popEnter },
                            popExitTransition = { PlannerMotion.popExit }
                        ) {
                            SettingsScreen(
                                prefs = prefs,
                                categories = categories,
                                goals = allActiveGoals,
                                templates = templates,
                                locationState = locationState,
                                onBack = { navController.popBackStack() },
                                onChangeTheme = viewModel::setThemeMode,
                                onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                                onToggleGpsDefault = viewModel::setGpsDefaultEnabled,
                                onToggleShareLocation = viewModel::setShareLocationEnabled,
                                onChangeReminder = viewModel::setReminder,
                                onToggleStreakProtection = viewModel::setStreakProtectionEnabled,
                                onReplayOnboarding = {
                                    navController.navigate("onboarding") {
                                        popUpTo("settings") { inclusive = true }
                                    }
                                },
                                onAddCategory = viewModel::addCategory,
                                onCreateCategory = viewModel::createCategory,
                                onUpdateCategory = viewModel::updateCategory,
                                onArchiveCategory = viewModel::archiveCategory,
                                onUnarchiveCategory = viewModel::unarchiveCategory,
                                onMoveCategoryOrder = viewModel::moveCategoryOrder,
                                onAddTemplate = viewModel::addTemplate,
                                onDeleteTemplate = viewModel::deleteTemplate,
                                onExportJson = { exportJsonLauncher.launch("planner_backup_v3.json") },
                                onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                onExportCsv = { exportCsvLauncher.launch("planner_entries.csv") }
                            )
                        }
                    }

                    // Deep link / app shortcut dispatcher
                    val incomingIntent by pendingDeepLinkState
                    LaunchedEffect(incomingIntent, timerLoaded, prefs.onboardingCompleted) {
                        val uri = incomingIntent?.data ?: return@LaunchedEffect
                        if (uri.scheme != "planner") {
                            pendingDeepLinkState.value = null
                            return@LaunchedEffect
                        }
                        if (uri.host == "timer" && !timerLoaded) return@LaunchedEffect
                        if (!prefs.onboardingCompleted) return@LaunchedEffect
                        pendingDeepLinkState.value = null
                        val startId = navController.graph.findStartDestination().id
                        when (uri.host) {
                            "record" -> {
                                quickRecordMode = if (uri.getQueryParameter("mode") == "manual") RecordMode.DURATION else RecordMode.TIMER
                                quickRecordGoalId = uri.getQueryParameter("goalId")?.toLongOrNull()
                                quickRecordCategory = uri.getQueryParameter("category")
                                navController.navigate("today") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                                showQuickRecord = true
                            }
                            "timer" -> {
                                navController.navigate("today") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                                if (!timerState.isActive) {
                                    quickRecordMode = RecordMode.TIMER
                                    quickRecordGoalId = uri.getQueryParameter("goalId")?.toLongOrNull()
                                    quickRecordCategory = uri.getQueryParameter("category")
                                    showQuickRecord = true
                                }
                            }
                            "goals" -> {
                                navController.navigate("goals") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                            }
                            "goal" -> {
                                focusedGoalId = uri.lastPathSegment?.toLongOrNull()
                                navController.navigate("goals") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                            }
                            "stats" -> {
                                insightsInitialTab = when (uri.getQueryParameter("period")) {
                                    "weekly" -> 1
                                    "monthly" -> 2
                                    "map" -> 3
                                    else -> 0
                                }
                                navController.navigate("insights") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                            }
                            "insights" -> {
                                if (uri.lastPathSegment == "map") {
                                    insightsInitialTab = 3
                                    focusedMapEntryId = uri.getQueryParameter("focusEntryId")?.toLongOrNull()
                                } else {
                                    insightsInitialTab = 0
                                }
                                navController.navigate("insights") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                            }
                            "today" -> {
                                navController.navigate("today") { popUpTo(startId) { saveState = true }; launchSingleTop = true; restoreState = true }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkState.value = intent
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            viewModel.refreshTodayIfDayChanged()
        }
    }
}
