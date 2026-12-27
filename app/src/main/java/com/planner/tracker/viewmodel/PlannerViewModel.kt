package com.planner.tracker.viewmodel

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.google.firebase.messaging.FirebaseMessaging
import com.planner.tracker.PlannerApp
import com.planner.tracker.PlannerFirebaseMessagingService
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.CalendarSyncManager
import com.planner.tracker.data.CategoryDurationStat
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CloudService
import com.planner.tracker.data.DailyCategoryDurationStat
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.HourStat
import com.planner.tracker.data.NetworkMonitor
import com.planner.tracker.data.PendingDelete
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Reflection
import com.planner.tracker.data.Repository
import com.planner.tracker.data.Template
import com.planner.tracker.data.UserPreferences
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.domain.GoalProgress
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.util.LocationHelper
import com.planner.tracker.util.LocationResult
import com.planner.tracker.workers.InactivityCheckWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PlannerApp
    private val container = app.container
    private val db = container.database
    private val repository: Repository = container.repository
    private val prefsRepo = container.preferences
    val goalProgressUseCase = container.goalProgressUseCase
    val planUseCase = container.planUseCase
    val insightsUseCase = container.insightsUseCase
    val trackingManager = container.trackingManager
    private val syncManager = container.syncManager
    private val templateDao = db.templateDao()

    val userPreferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded

    private val _selectedDate = MutableStateFlow(System.currentTimeMillis())
    val selectedDate: StateFlow<Long> = _selectedDate

    private val _currentYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val currentYear: StateFlow<Int> = _currentYear

    private val _currentMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val currentMonth: StateFlow<Int> = _currentMonth

    // Midnight rollover ticker so today summaries, widgets, and Wear complications reset at 00:00
    private val _todayDayStart = MutableStateFlow(Repository.getDayRange(System.currentTimeMillis()).first)
    val todayDayStart: StateFlow<Long> = _todayDayStart

    val entriesForSelectedDate: StateFlow<List<Entry>>
    val todayEntries: StateFlow<List<Entry>>
    val dailyStats: StateFlow<List<CategoryDurationStat>>
    val weeklyStats: StateFlow<List<CategoryDurationStat>>
    val monthlyStats: StateFlow<List<CategoryDurationStat>>
    val weeklyDailyStats: StateFlow<List<DailyStat>>
    val monthlyDailyStats: StateFlow<List<DailyStat>>
    val weeklyDailyCategoryStats: StateFlow<List<DailyCategoryDurationStat>>
    val monthlyDailyCategoryMap: StateFlow<Map<Long, List<String>>>
    val hourlyStats: StateFlow<List<HourStat>>

    val goals: StateFlow<List<Goal>>
    val allActiveGoals: StateFlow<List<Goal>>
    val archivedGoals: StateFlow<List<Goal>>
    val goalProgressMap: StateFlow<Map<Long, GoalProgress>>
    val todayGoalPercent: StateFlow<Int>

    val activeCategories: StateFlow<List<CategoryEntity>>
    val categories: StateFlow<List<CategoryEntity>>

    val templates: StateFlow<List<Template>>
    val gpsEntries: StateFlow<List<Entry>>

    val todayPlanItems: StateFlow<List<PlanItem>>
    val selectedDayPlanItems: StateFlow<List<PlanItem>>
    val carryOverPlanItems: StateFlow<List<PlanItem>>
    val suggestedGoalsForToday: StateFlow<List<Goal>>

    val currentWeeklyReflection: StateFlow<Reflection?>
    val currentMonthlyReflection: StateFlow<Reflection?>

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak

    private val _longestStreak = MutableStateFlow(0)
    val longestStreak: StateFlow<Int> = _longestStreak

    // Timer delegates from TrackingManager (Wall-Clock Epoch + Pause/Resume)
    val timerState: StateFlow<ActiveTimerState> = trackingManager.timerState
    val timerLoaded: StateFlow<Boolean> = trackingManager.hasLoaded
    val elapsedSeconds: StateFlow<Long> = trackingManager.elapsedSeconds
    val alarmTriggered: StateFlow<Boolean> = trackingManager.alarmTriggered

    // Location state
    private val _locationState = MutableStateFlow<LocationResult?>(null)
    val locationState: StateFlow<LocationResult?> = _locationState

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation

    // Snackbar / celebration events
    private val _celebrationMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val celebrationMessage: SharedFlow<String> = _celebrationMessage.asSharedFlow()

    // Firebase states
    val currentUserState = CloudService.getAuthStateFlow().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val userProfileState = currentUserState.flatMapLatest { user ->
        if (user != null) {
            CloudService.getUserProfileFlow(user.uid).catch { emit(null) }
        } else {
            flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sharedFeed = userProfileState.flatMapLatest { profile ->
        if (!profile?.groupId.isNullOrBlank()) {
            CloudService.subscribeToFeed(profile!!.groupId!!).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupGoals = userProfileState.flatMapLatest { profile ->
        if (!profile?.groupId.isNullOrBlank()) {
            CloudService.subscribeToGroupGoals(profile!!.groupId!!).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect {
                if (!_preferencesLoaded.value) _preferencesLoaded.value = true
            }
        }

        templates = templateDao.getAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        activeCategories = repository.getActiveCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        categories = repository.getAllCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        gpsEntries = repository.getGpsEntries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        hourlyStats = _selectedDate.flatMapLatest { date ->
            val range = Repository.getDayRange(date)
            repository.getHourlyStatsInRange(range.first, range.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        entriesForSelectedDate = _selectedDate.flatMapLatest { date ->
            val (start, end) = Repository.getDayRange(date)
            repository.getEntriesWithSpillover(start, end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        todayEntries = _todayDayStart.flatMapLatest { dayStart ->
            val (start, end) = Repository.getDayRange(dayStart)
            repository.getEntriesWithSpillover(start, end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val monthRangeFlow = combine(_currentYear, _currentMonth) { y, m ->
            Triple(y, m, Repository.getMonthRange(y, m))
        }

        dailyStats = _selectedDate.flatMapLatest { date ->
            val (s, e) = Repository.getDayRange(date)
            repository.getDurationStatsInRange(s, e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        weeklyStats = _selectedDate.flatMapLatest { date ->
            val (s, e) = Repository.getWeekRange(date)
            repository.getDurationStatsInRange(s, e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        monthlyStats = monthRangeFlow.flatMapLatest { (_, _, range) ->
            repository.getDurationStatsInRange(range.first, range.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        weeklyDailyStats = _selectedDate.flatMapLatest { date ->
            val (s, e) = Repository.getWeekRange(date)
            repository.getDailyStatsInRange(s, e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        monthlyDailyStats = monthRangeFlow.flatMapLatest { (_, _, range) ->
            repository.getDailyStatsInRange(range.first, range.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        weeklyDailyCategoryStats = _selectedDate.flatMapLatest { date ->
            val (s, e) = Repository.getWeekRange(date)
            repository.getDailyCategoryStatsInRange(s, e)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        monthlyDailyCategoryMap = monthRangeFlow.flatMapLatest { (_, _, range) ->
            repository.getDailyCategoryStatsInRange(range.first, range.second)
        }.mapLatest { stats ->
            stats.groupBy { it.date }.mapValues { (_, list) -> list.map { it.category }.distinct() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

        goals = monthRangeFlow.flatMapLatest { (y, m, range) ->
            val ym = String.format("%04d-%02d", y, m)
            repository.getGoalsOverlappingRange(range.first, range.second, ym)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allActiveGoals = repository.getNonArchivedGoals()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        archivedGoals = repository.getArchivedGoals()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Compute GoalProgress over the union of all goal date ranges (supports DAILY/WEEKLY/MONTHLY/CUSTOM)
        goalProgressMap = combine(goals, _currentYear, _currentMonth, _todayDayStart) { goalList, y, m, todayMs ->
            GoalQueryContext(goalList, y, m, todayMs)
        }.flatMapLatest { ctx ->
            if (ctx.goals.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val monthRange = Repository.getMonthRange(ctx.year, ctx.month)
                val now = System.currentTimeMillis()
                val refDate = if (TimeUtils.isSameDay(ctx.todayMs, now)) now else ctx.todayMs
                val ranges = ctx.goals.map { goalProgressUseCase.resolveRange(it, refDate, ctx.year, ctx.month) }
                val minStart = minOf(monthRange.first, ranges.minOf { it.first })
                val maxEnd = maxOf(monthRange.second, ranges.maxOf { it.second })
                repository.getEntriesBetween(minStart, maxEnd).mapLatest { entries ->
                    goalProgressUseCase.calculateAll(ctx.goals, entries, refDate, ctx.year, ctx.month)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

        // Compute GoalProgress strictly for goals overlapping today (decoupled from browsed month)
        todayGoalPercent = combine(allActiveGoals, _todayDayStart) { activeList, todayMs ->
            activeList.filter { it.status == "ACTIVE" } to todayMs
        }.flatMapLatest { (activeList, todayMs) ->
            if (activeList.isEmpty()) {
                flowOf(0)
            } else {
                val now = System.currentTimeMillis()
                val refDate = if (TimeUtils.isSameDay(todayMs, now)) now else todayMs
                val (todayStart, todayEnd) = Repository.getDayRange(todayMs)
                val cal = Calendar.getInstance().apply { timeInMillis = refDate }
                val y = cal.get(Calendar.YEAR)
                val m = cal.get(Calendar.MONTH) + 1
                val goalsForToday = activeList.filter { goal ->
                    val r = goalProgressUseCase.resolveRange(goal, refDate, y, m)
                    r.first <= todayEnd && r.second >= todayStart
                }
                if (goalsForToday.isEmpty()) {
                    flowOf(0)
                } else {
                    val ranges = goalsForToday.map { goalProgressUseCase.resolveRange(it, refDate, y, m) }
                    repository.getEntriesBetween(ranges.minOf { it.first }, ranges.maxOf { it.second })
                        .mapLatest { entries ->
                            val avg = goalsForToday.map { g ->
                                goalProgressUseCase.calculateProgress(g, entries, refDate, y, m)
                                    .progressRatio.coerceIn(0f, 1f)
                            }.average()
                            (avg * 100).toInt()
                        }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        todayPlanItems = _todayDayStart.flatMapLatest { dayStart ->
            planUseCase.observeForDate(dayStart)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        selectedDayPlanItems = _selectedDate.flatMapLatest { date ->
            planUseCase.observeForDate(date)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        carryOverPlanItems = _todayDayStart.flatMapLatest { dayStart ->
            planUseCase.observeCarryOverCandidates(dayStart)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        suggestedGoalsForToday = combine(allActiveGoals, todayPlanItems) { activeGoals, plans ->
            planUseCase.suggestGoalsForToday(activeGoals, plans)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        currentWeeklyReflection = _selectedDate.flatMapLatest { date ->
            val key = TimeUtils.periodKeyFor("WEEKLY", date)
            insightsUseCase.observeReflection("WEEKLY", key)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        currentMonthlyReflection = monthRangeFlow.flatMapLatest { (y, m, _) ->
            val key = String.format("%04d-%02d", y, m)
            insightsUseCase.observeReflection("MONTHLY", key)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        // Midnight rollover loop
        viewModelScope.launch {
            while (true) {
                val delayMs = TimeUtils.millisUntilNextMidnight()
                delay(delayMs)
                _todayDayStart.value = Repository.getDayRange(System.currentTimeMillis()).first
                syncManager.refreshWidgets()
            }
        }

        // Streak calculation
        viewModelScope.launch {
            repository.observeDates().distinctUntilChanged().mapLatest { dates ->
                withContext(Dispatchers.Default) { Streaks.calculate(dates) }
            }.collect { result ->
                _currentStreak.value = result.current
                _longestStreak.value = result.longest
            }
        }

        // Sync active categories to Wear OS (skip initial empty default before Room emits)
        viewModelScope.launch {
            repository.getActiveCategories().distinctUntilChanged().collect { catList ->
                WearDataManager.syncCategories(application, catList)
            }
        }

        // Sync today summary (seconds + goal % + streak + day_key) to Wear OS from real DB emissions
        viewModelScope.launch {
            combine(
                _todayDayStart.flatMapLatest { dayStart ->
                    val (start, end) = Repository.getDayRange(dayStart)
                    repository.getEntriesWithSpillover(start, end)
                },
                _todayDayStart,
                repository.observeDates().distinctUntilChanged().mapLatest { dates ->
                    withContext(Dispatchers.Default) { Streaks.calculate(dates).current }
                },
                todayGoalPercent
            ) { entries, dayStart, streak, avgPct ->
                val dayEnd = Repository.getDayRange(dayStart).second
                val totalSeconds = entries.sumOf { entry ->
                    if (entry.startTime > 0L && entry.endTime > entry.startTime &&
                        (entry.startTime < dayStart || entry.endTime > dayEnd)
                    ) {
                        val cs = maxOf(entry.startTime, dayStart)
                        val ce = minOf(entry.endTime, dayEnd)
                        ((ce - cs) / 1000L).coerceAtLeast(0L).toInt()
                    } else if (entry.date in dayStart..dayEnd) {
                        entry.effectiveDurationSeconds
                    } else 0
                }
                val dayKey = TimeUtils.periodKeyFor("DAILY", dayStart)
                Triple(totalSeconds, avgPct, streak to dayKey)
            }.distinctUntilChanged().collect { (totalSeconds, avgPct, pair) ->
                WearDataManager.syncTodaySummary(application, totalSeconds, avgPct, pair.first, pair.second)
            }
        }

        // Auto-sync when group profile or network comes online
        viewModelScope.launch {
            userProfileState.collect { profile ->
                if (!profile?.groupId.isNullOrBlank()) {
                    syncManager.enqueueCloudSync()
                    saveFcmTokenIfLoggedIn()
                }
            }
        }

        viewModelScope.launch {
            NetworkMonitor(application).isOnline.collect { online ->
                if (online) {
                    syncManager.enqueueCloudSync()
                }
            }
        }

        // Fetch initial GPS silently if already permitted & default enabled
        viewModelScope.launch {
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(application)) {
                fetchCurrentLocation()
            }
        }
    }

    private data class GoalQueryContext(
        val goals: List<Goal>,
        val year: Int,
        val month: Int,
        val todayMs: Long
    )

    fun refreshTodayIfDayChanged() {
        val current = Repository.getDayRange(System.currentTimeMillis()).first
        if (_todayDayStart.value != current) {
            _todayDayStart.value = current
            syncManager.refreshWidgets()
        }
    }

    fun setSelectedDate(date: Long) {
        _selectedDate.value = date
        val cal = Calendar.getInstance().apply { timeInMillis = date }
        _currentYear.value = cal.get(Calendar.YEAR)
        _currentMonth.value = cal.get(Calendar.MONTH) + 1
    }

    fun setCurrentMonth(year: Int, month: Int) {
        _currentYear.value = year
        _currentMonth.value = month
    }

    // ─── Preferences ──────────────────────────────────────────────────────────
    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColorEnabled(enabled) }
    }

    fun completeOnboarding(reminderEnabled: Boolean, reminderHour: Int, reminderMinute: Int = 0) {
        viewModelScope.launch {
            prefsRepo.setReminder(reminderEnabled, reminderHour, reminderMinute)
            prefsRepo.setOnboardingCompleted(true)
            if (reminderEnabled) {
                InactivityCheckWorker.scheduleNext(app, reminderHour, reminderMinute)
            } else {
                InactivityCheckWorker.cancel(app)
            }
        }
    }

    fun setGpsDefaultEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGpsDefaultEnabled(enabled) }
        if (enabled && LocationHelper.hasLocationPermission(app)) {
            fetchCurrentLocation()
        } else if (!enabled) {
            _locationState.value = null
        }
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShareLocationEnabled(enabled) }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int = 0) {
        viewModelScope.launch {
            prefsRepo.setReminder(enabled, hour, minute)
            if (enabled) {
                InactivityCheckWorker.scheduleNext(app, hour, minute)
            } else {
                InactivityCheckWorker.cancel(app)
            }
        }
    }

    fun setStreakProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setStreakProtectionEnabled(enabled) }
    }

    // ─── Entries ──────────────────────────────────────────────────────────────
    fun addEntry(
        category: String,
        minutes: Int,
        note: String,
        startTime: Long = 0,
        endTime: Long = 0,
        entryType: String = "DURATION",
        count: Int = 0,
        photoUri: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationName: String? = null,
        skipAutoLocation: Boolean = false,
        goalId: Long? = null,
        planItemId: Long? = null,
        durationSeconds: Int? = null
    ) {
        viewModelScope.launch {
            val prefs = prefsRepo.getPreferencesOnce()
            val resolvedLoc = if (latitude != null && longitude != null) {
                LocationResult(latitude, longitude, locationName)
            } else if (!skipAutoLocation && prefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(app)) {
                _locationState.value ?: LocationHelper.getCurrentLocation(app)?.also {
                    _locationState.value = it
                }
            } else null

            val resolvedSec = durationSeconds ?: (minutes.coerceAtLeast(0) * 60)
            val resolvedMin = if (entryType == "DURATION") resolvedSec / 60 else 0
            val baseDateMs = if (startTime > 0L) startTime else _selectedDate.value
            val dayStart = Repository.getDayRange(baseDateMs).first
            val catInfo = repository.getCategoryByName(category)
            val displayName = catInfo?.displayName ?: category
            val now = System.currentTimeMillis()

            val tempEntry = Entry(
                date = dayStart,
                category = category,
                minutes = resolvedMin,
                durationSeconds = if (entryType == "DURATION") resolvedSec else 0,
                note = note,
                startTime = startTime,
                endTime = endTime,
                entryType = entryType,
                count = if (entryType == "COUNT") count else 0,
                photoUri = photoUri,
                latitude = resolvedLoc?.latitude,
                longitude = resolvedLoc?.longitude,
                locationName = resolvedLoc?.locationName,
                goalId = goalId,
                planItemId = planItemId,
                updatedAt = now
            )

            val eventId = CalendarSyncManager.addEvent(app, tempEntry, displayName)
            val finalEntry = tempEntry.copy(calendarEventId = eventId)
            val insertedId = repository.insertEntry(finalEntry)
            if (planItemId != null) {
                planUseCase.markDone(planItemId, insertedId)
            }
            checkGoalAutoComplete(category, goalId, now)
            syncManager.refreshWidgets()
            syncManager.enqueueCloudSync()
        }
    }

    fun quickIncrementGoalCount(goal: Goal, delta: Int = 1) {
        addEntry(
            category = goal.category,
            minutes = 0,
            durationSeconds = 0,
            note = goal.displayTitle,
            startTime = System.currentTimeMillis(),
            endTime = System.currentTimeMillis(),
            entryType = "COUNT",
            count = delta.coerceAtLeast(1),
            goalId = goal.id
        )
    }

    fun deleteEntry(entry: Entry, deletePhotoFile: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val authUid = CloudService.auth.currentUser?.uid ?: currentUserState.value?.uid
            val profile = userProfileState.value
                ?: authUid?.let { uid -> runCatching { CloudService.getUserProfileOnce(uid) }.getOrNull() }
            db.withTransaction {
                if (authUid != null && !profile?.groupId.isNullOrBlank() && profile?.uid == authUid) {
                    db.entryDao().enqueue(PendingDelete(entry.syncId, entry.legacyId, authUid, profile.groupId!!))
                }
                planUseCase.resetByLinkedEntryId(entry.id)
                repository.deleteEntry(entry)
            }
            syncManager.refreshWidgets()
            syncManager.enqueueCloudSync()
            if (entry.calendarEventId != null) {
                CalendarSyncManager.deleteEvent(app, entry.calendarEventId)
            }
            if (deletePhotoFile && !entry.photoUri.isNullOrEmpty()) {
                val file = File(File(app.filesDir, "photos"), entry.photoUri)
                if (file.exists()) file.delete()
            }
        }
    }

    fun restoreEntry(entry: Entry) {
        viewModelScope.launch(Dispatchers.IO) {
            val catInfo = repository.getCategoryByName(entry.category)
            val displayName = catInfo?.displayName ?: entry.category
            val eventId = CalendarSyncManager.addEvent(app, entry, displayName)
            val restored = entry.copy(
                id = 0L,
                calendarEventId = eventId,
                isSynced = false,
                // Preserve original syncId/legacyId so undo cancels pending deletion cleanly
                syncId = entry.syncId.ifBlank { UUID.randomUUID().toString() },
                legacyId = entry.legacyId,
                updatedAt = System.currentTimeMillis()
            )
            db.withTransaction {
                repository.deletePendingDeletesBySyncId(restored.syncId)
                val insertedId = repository.insertEntry(restored)
                if (entry.planItemId != null && planUseCase.getById(entry.planItemId) != null) {
                    planUseCase.markDone(entry.planItemId, insertedId)
                }
            }
            syncManager.refreshWidgets()
            syncManager.enqueueCloudSync()
        }
    }

    fun updateEntry(entry: Entry) {
        viewModelScope.launch(Dispatchers.IO) {
            val oldEntry = repository.getEntryById(entry.id)
            val catInfo = repository.getCategoryByName(entry.category)
            val displayName = catInfo?.displayName ?: entry.category

            var newEventId = entry.calendarEventId
            if (entry.calendarEventId != null) {
                val ok = CalendarSyncManager.updateEvent(app, entry.calendarEventId, entry, displayName)
                if (!ok) newEventId = CalendarSyncManager.addEvent(app, entry, displayName)
            } else {
                newEventId = CalendarSyncManager.addEvent(app, entry, displayName)
            }

            val updatedLocal = entry.copy(
                calendarEventId = newEventId,
                isSynced = false,
                syncId = oldEntry?.syncId ?: entry.syncId,
                legacyId = oldEntry?.legacyId,
                photoUrl = oldEntry?.takeIf { it.photoUri == entry.photoUri }?.photoUrl,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateEntry(updatedLocal)
            // Delete replaced photo file ONLY after DB update succeeds
            if (oldEntry != null && !oldEntry.photoUri.isNullOrEmpty() && oldEntry.photoUri != entry.photoUri) {
                val file = File(File(app.filesDir, "photos"), oldEntry.photoUri)
                if (file.exists()) file.delete()
            }
            checkGoalAutoComplete(updatedLocal.category, updatedLocal.goalId, System.currentTimeMillis())
            syncManager.refreshWidgets()
            syncManager.enqueueCloudSync()
        }
    }

    // ─── Goals ────────────────────────────────────────────────────────────────
    fun upsertGoal(goal: Goal) {
        viewModelScope.launch {
            repository.upsertGoal(goal)
            syncManager.refreshWidgets()
        }
    }

    fun saveGoalFromForm(
        existing: Goal?,
        category: String,
        title: String,
        periodType: String,
        targetMinutes: Int,
        targetCount: Int,
        deadline: Long,
        autoComplete: Boolean,
        customStartDate: Long = 0L,
        customEndDate: Long = 0L
    ) {
        viewModelScope.launch {
            val ym = String.format("%04d-%02d", _currentYear.value, _currentMonth.value)
            val goal = goalProgressUseCase.buildGoal(
                existing = existing,
                yearMonth = ym,
                category = category,
                title = title,
                periodType = periodType,
                targetMinutes = targetMinutes,
                targetCount = targetCount,
                deadline = deadline,
                referenceDateMs = _selectedDate.value,
                autoComplete = autoComplete,
                customStartDate = customStartDate,
                customEndDate = customEndDate
            )
            repository.upsertGoal(goal)
            syncManager.refreshWidgets()
        }
    }

    fun toggleGoalComplete(goal: Goal) {
        viewModelScope.launch {
            val nextDone = !goal.effectiveCompleted
            repository.upsertGoal(
                goal.copy(
                    isCompleted = nextDone,
                    status = if (nextDone) "COMPLETED" else "ACTIVE",
                    completedAt = if (nextDone) System.currentTimeMillis() else null
                )
            )
            syncManager.refreshWidgets()
        }
    }

    fun archiveGoal(id: Long) {
        viewModelScope.launch {
            repository.archiveGoal(id)
            syncManager.refreshWidgets()
        }
    }

    fun restoreGoal(id: Long) {
        viewModelScope.launch {
            repository.unarchiveGoal(id)
            syncManager.refreshWidgets()
            _celebrationMessage.tryEmit("목표가 복원되었습니다.")
        }
    }

    fun duplicateGoalToNextMonth(goal: Goal) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(_currentYear.value, _currentMonth.value - 1, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MONTH, 1)
            }
            val nextYm = String.format(java.util.Locale.ROOT, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
            val duplicated = goalProgressUseCase.buildGoal(
                existing = null,
                yearMonth = nextYm,
                category = goal.category,
                title = goal.displayTitle,
                periodType = goal.periodType,
                targetMinutes = goal.targetMinutes,
                targetCount = goal.targetCount,
                deadline = 0L,
                referenceDateMs = cal.timeInMillis,
                autoComplete = goal.autoComplete
            )
            repository.upsertGoal(duplicated)
            _celebrationMessage.tryEmit("다음 달(${cal.get(Calendar.MONTH) + 1}월)로 복제되었습니다.")
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            db.withTransaction {
                repository.deleteGoal(id)
            }
            syncManager.refreshWidgets()
        }
    }

    private suspend fun checkGoalAutoComplete(category: String, goalId: Long?, now: Long) {
        val activeGoals = repository.getActiveGoalsOnce()
        val targets = activeGoals.filter { g ->
            g.id == goalId || (goalId == null && g.category == category)
        }
        if (targets.isEmpty()) return
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        for (goal in targets) {
            val (rStart, rEnd) = goalProgressUseCase.resolveRange(goal, now, y, m)
            val entries = repository.getEntriesBetweenOnce(rStart, rEnd)
            val progress = goalProgressUseCase.calculateProgress(goal, entries, now, y, m)
            if (goalProgressUseCase.shouldAutoComplete(goal, progress)) {
                repository.upsertGoal(
                    goal.copy(
                        isCompleted = true,
                        status = "COMPLETED",
                        completedAt = now
                    )
                )
                val label = goal.displayTitle.ifBlank { goal.category }
                _celebrationMessage.tryEmit("목표 달성! '$label' 완료했어요.")
            }
        }
    }

    // ─── Plan Items ───────────────────────────────────────────────────────────
    fun addPlanItem(
        dateMs: Long = _todayDayStart.value,
        category: String,
        title: String,
        plannedMinutes: Int,
        plannedCount: Int = 0,
        goalId: Long? = null,
        scheduledStartTime: Long? = null,
        scheduledEndTime: Long? = null
    ) {
        viewModelScope.launch {
            planUseCase.addPlanItem(
                dateMs = dateMs,
                category = category,
                title = title,
                plannedMinutes = plannedMinutes,
                plannedCount = plannedCount,
                goalId = goalId,
                scheduledStartTime = scheduledStartTime,
                scheduledEndTime = scheduledEndTime
            )
        }
    }

    fun addGoalToTodayPlan(goal: Goal) {
        viewModelScope.launch {
            val catDisplay = repository.getCategoryByName(goal.category)?.displayName ?: goal.category
            planUseCase.addFromGoal(goal, _todayDayStart.value, catDisplay)
            _celebrationMessage.tryEmit("오늘 계획에 '${goal.displayTitle.ifBlank { catDisplay }}' 추가됨")
        }
    }

    fun carryOverPlanItem(item: PlanItem) {
        viewModelScope.launch {
            planUseCase.carryOverToDate(item, _todayDayStart.value)
        }
    }

    fun togglePlanDone(item: PlanItem) {
        viewModelScope.launch {
            planUseCase.toggleDoneManual(item)
        }
    }

    fun skipPlanItem(item: PlanItem) {
        viewModelScope.launch {
            planUseCase.skipItem(item)
        }
    }

    fun deletePlanItem(id: Long) {
        viewModelScope.launch {
            planUseCase.deleteItem(id)
        }
    }

    fun updatePlanItem(item: PlanItem) {
        viewModelScope.launch {
            planUseCase.updateItem(item)
        }
    }

    // ─── Reflections ──────────────────────────────────────────────────────────
    fun saveReflection(
        periodType: String,
        periodKey: String,
        rating: Int,
        wins: String,
        blockers: String,
        nextAction: String
    ) {
        viewModelScope.launch {
            insightsUseCase.saveReflection(periodType, periodKey, rating, wins, blockers, nextAction)
            _celebrationMessage.tryEmit("회고가 저장되었습니다.")
        }
    }

    // ─── Tracking (Timer with Pause/Resume + <60s handling) ──────────────────
    fun startTracking(
        categories: Set<String>,
        categoryDisplays: String,
        note: String,
        timerMinutes: String,
        photoUri: String? = null,
        goalId: Long? = null,
        planItemId: Long? = null
    ) {
        trackingManager.start(categories, categoryDisplays, note, timerMinutes, photoUri, goalId, planItemId)
        syncManager.refreshWidgets()
    }

    fun pauseTracking() {
        trackingManager.pause()
        syncManager.refreshWidgets()
    }

    fun resumeTracking() {
        trackingManager.resume()
        syncManager.refreshWidgets()
    }

    fun stopAndSaveTimer(
        saveUnder60Seconds: Boolean = true,
        padToOneMinute: Boolean = false,
        overrideCategories: Set<String>? = null,
        overrideNote: String? = null,
        photoUri: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationName: String? = null,
        skipAutoLocation: Boolean = false
    ) {
        val snapshot = trackingManager.snapshotStop()
        val rawSec = snapshot.accumulatedSeconds.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val cats = overrideCategories ?: snapshot.categories
        val note = overrideNote ?: snapshot.note
        val finalPhoto = photoUri ?: snapshot.photoUri

        val savedSec = when {
            rawSec <= 0 -> 0
            rawSec < 60 && padToOneMinute -> 60
            rawSec < 60 && !saveUnder60Seconds -> 0
            else -> rawSec
        }
        if (savedSec <= 0 || cats.isEmpty()) {
            trackingManager.finishAndClear()
            syncManager.refreshWidgets()
            return
        }

        val now = System.currentTimeMillis()
        val startWall = if (snapshot.startedWallClock > 0L) snapshot.startedWallClock else (now - rawSec * 1000L)
        val endWall = maxOf(now, startWall)

        viewModelScope.launch(Dispatchers.IO) {
            val prefs = prefsRepo.getPreferencesOnce()
            val resolvedLoc = if (latitude != null && longitude != null) {
                LocationResult(latitude, longitude, locationName)
            } else if (!skipAutoLocation && prefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(app)) {
                _locationState.value ?: LocationHelper.getCurrentLocation(app)?.also {
                    _locationState.value = it
                }
            } else null

            val dayStart = Repository.getDayRange(startWall).first
            var firstInsertedId: Long? = null
            cats.forEach { category ->
                val displayName = repository.getCategoryByName(category)?.displayName ?: category
                val tempEntry = Entry(
                    date = dayStart,
                    category = category,
                    minutes = savedSec / 60,
                    durationSeconds = savedSec,
                    note = note,
                    startTime = startWall,
                    endTime = endWall,
                    entryType = "DURATION",
                    photoUri = finalPhoto,
                    goalId = snapshot.goalId,
                    planItemId = snapshot.planItemId,
                    latitude = resolvedLoc?.latitude,
                    longitude = resolvedLoc?.longitude,
                    locationName = resolvedLoc?.locationName,
                    updatedAt = now
                )
                val eventId = CalendarSyncManager.addEvent(app, tempEntry, displayName)
                val insertedId = repository.insertEntry(tempEntry.copy(calendarEventId = eventId))
                if (firstInsertedId == null) firstInsertedId = insertedId
                checkGoalAutoComplete(category, snapshot.goalId, now)
            }
            if (snapshot.planItemId != null && firstInsertedId != null) {
                planUseCase.markDone(snapshot.planItemId, firstInsertedId!!)
            }
            // Clear active timer ONLY after DB inserts succeed
            trackingManager.finishAndClear()
            syncManager.refreshWidgets()
            syncManager.enqueueCloudSync()
        }
    }

    fun cancelTracking() {
        trackingManager.finishAndClear()
        syncManager.refreshWidgets()
    }

    fun updateTrackingNote(note: String) = trackingManager.updateNote(note)

    fun updateTrackingCategories(categories: Set<String>, categoryDisplays: String) =
        trackingManager.updateCategories(categories, categoryDisplays)

    fun clearAlarmTriggered() = trackingManager.clearAlarm()

    // ─── Location ─────────────────────────────────────────────────────────────
    fun setPresetLocation(latitude: Double, longitude: Double, locationName: String?) {
        _locationState.value = LocationResult(latitude, longitude, locationName)
    }

    fun fetchCurrentLocation() {
        viewModelScope.launch {
            _isFetchingLocation.value = true
            _locationState.value = LocationHelper.getCurrentLocation(app)
            _isFetchingLocation.value = false
        }
    }

    fun fetchCurrentLocationIfDefault() {
        viewModelScope.launch {
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(app)) {
                fetchCurrentLocation()
            }
        }
    }

    fun clearLocation() {
        _locationState.value = null
    }

    // ─── Categories ───────────────────────────────────────────────────────────
    fun createCategory(displayName: String, colorHex: String, entryType: String = "DURATION"): String {
        val cleanDisplay = displayName.trim()
        val existing = categories.value.firstOrNull { it.displayName.equals(cleanDisplay, ignoreCase = true) }
        if (existing != null) {
            if (existing.isArchived) unarchiveCategory(existing.name)
            return existing.name
        }
        val slug = "cat_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        viewModelScope.launch(Dispatchers.IO) {
            val all = repository.getAllCategoriesOnce()
            val dbExisting = all.firstOrNull { it.displayName.equals(cleanDisplay, ignoreCase = true) }
            if (dbExisting != null) {
                if (dbExisting.isArchived) repository.unarchiveCategory(dbExisting.name)
                return@launch
            }
            val nextOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
            repository.upsertCategoryPreservingDefault(
                CategoryEntity(
                    name = slug,
                    displayName = cleanDisplay,
                    colorHex = colorHex,
                    entryType = entryType,
                    sortOrder = nextOrder,
                    isArchived = false
                )
            )
        }
        return slug
    }

    fun addCategory(name: String, displayName: String, colorHex: String, entryType: String = "DURATION") {
        val safeName = name.replace(",", "_").trim()
        if (safeName.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val all = repository.getAllCategoriesOnce()
            val nextOrder = (all.maxOfOrNull { it.sortOrder } ?: 0) + 1
            repository.upsertCategoryPreservingDefault(
                CategoryEntity(
                    name = safeName,
                    displayName = displayName.trim(),
                    colorHex = colorHex,
                    entryType = entryType,
                    sortOrder = nextOrder,
                    isArchived = false
                )
            )
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch(Dispatchers.IO) { repository.upsertCategoryPreservingDefault(category) }
    }

    fun archiveCategory(name: String) {
        viewModelScope.launch { repository.deleteCategory(name) }
    }

    fun unarchiveCategory(name: String) {
        viewModelScope.launch { repository.unarchiveCategory(name) }
    }

    fun moveCategoryOrder(category: CategoryEntity, direction: Int) {
        viewModelScope.launch {
            val list = activeCategories.value.toMutableList()
            val idx = list.indexOfFirst { it.name == category.name }
            val targetIdx = idx + direction
            if (idx < 0 || targetIdx !in list.indices) return@launch
            val swapped = list[targetIdx]
            list[targetIdx] = list[idx]
            list[idx] = swapped
            list.forEachIndexed { i, item ->
                repository.upsertCategory(item.copy(sortOrder = i))
            }
        }
    }

    // ─── Templates ────────────────────────────────────────────────────────────
    fun addTemplate(
        name: String,
        category: String,
        note: String,
        durationMinutes: Int,
        entryType: String = "DURATION",
        defaultCount: Int = 1,
        locationName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        goalId: Long? = null
    ) {
        viewModelScope.launch {
            val nextOrder = (templates.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
            templateDao.insert(
                Template(
                    name = name,
                    category = category,
                    note = note,
                    durationMinutes = durationMinutes,
                    entryType = entryType,
                    defaultCount = defaultCount,
                    locationName = locationName?.takeIf { it.isNotBlank() },
                    latitude = latitude,
                    longitude = longitude,
                    goalId = goalId,
                    sortOrder = nextOrder
                )
            )
        }
    }

    fun updateTemplate(template: Template) {
        viewModelScope.launch { templateDao.update(template) }
    }

    fun deleteTemplate(template: Template) {
        viewModelScope.launch { templateDao.delete(template) }
    }

    fun useTemplate(template: Template) {
        viewModelScope.launch { templateDao.incrementUsage(template.id) }
    }

    // ─── Social / Cloud ───────────────────────────────────────────────────────
    fun saveFcmTokenIfLoggedIn() {
        val uid = CloudService.auth.currentUser?.uid ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = app.getSharedPreferences(PlannerFirebaseMessagingService.PREFS_FCM, Context.MODE_PRIVATE)
            val pendingToken = prefs.getString(PlannerFirebaseMessagingService.KEY_PENDING_TOKEN, null)
            try {
                val liveToken = try {
                    FirebaseMessaging.getInstance().token.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val tokenToSave = liveToken?.takeIf { it.isNotBlank() } ?: pendingToken?.takeIf { it.isNotBlank() }
                if (!tokenToSave.isNullOrBlank()) {
                    val res = CloudService.saveFcmToken(uid, tokenToSave)
                    if (res.isSuccess) {
                        prefs.edit().remove(PlannerFirebaseMessagingService.KEY_PENDING_TOKEN).apply()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun registerUser(email: String, password: String, displayName: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = CloudService.registerUser(email, password, displayName)
            if (result.isSuccess) {
                saveFcmTokenIfLoggedIn()
                onResult(true, "회원가입 성공")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "회원가입 실패")
            }
        }
    }

    fun loginUser(email: String, password: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = CloudService.loginUser(email, password)
            if (result.isSuccess) {
                saveFcmTokenIfLoggedIn()
                onResult(true, "로그인 성공")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "로그인 실패")
            }
        }
    }

    fun logoutUser() {
        val uid = CloudService.auth.currentUser?.uid
        if (uid == null) {
            CloudService.logout()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val prefs = app.getSharedPreferences(PlannerFirebaseMessagingService.PREFS_FCM, Context.MODE_PRIVATE)
                val cached = prefs.getString(PlannerFirebaseMessagingService.KEY_PENDING_TOKEN, null)
                withTimeoutOrNull(2_000L) {
                    val token = try {
                        FirebaseMessaging.getInstance().token.await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        cached
                    }
                    if (!token.isNullOrBlank()) {
                        CloudService.deleteFcmToken(uid, token)
                    }
                }
                prefs.edit().remove(PlannerFirebaseMessagingService.KEY_PENDING_TOKEN).apply()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                withContext(Dispatchers.Main) {
                    CloudService.logout()
                }
            }
        }
    }

    fun createGroup(name: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value ?: return onResult(false, "로그인이 필요합니다.")
        if (!userProfileState.value?.groupId.isNullOrBlank()) {
            return onResult(false, "이미 그룹에 참여 중입니다. 기존 그룹에서 먼저 탈퇴해 주세요.")
        }
        viewModelScope.launch {
            val result = CloudService.createGroup(name, user.uid)
            if (result.isSuccess) onResult(true, result.getOrThrow())
            else onResult(false, result.exceptionOrNull()?.message ?: "그룹 생성 실패")
        }
    }

    fun joinGroup(code: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value ?: return onResult(false, "로그인이 필요합니다.")
        if (!userProfileState.value?.groupId.isNullOrBlank()) {
            return onResult(false, "이미 그룹에 참여 중입니다. 기존 그룹에서 먼저 탈퇴해 주세요.")
        }
        viewModelScope.launch {
            val result = CloudService.joinGroup(code, user.uid)
            if (result.isSuccess) onResult(true, result.getOrThrow())
            else onResult(false, result.exceptionOrNull()?.message ?: "그룹 가입 실패")
        }
    }

    fun leaveGroup(code: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value ?: return onResult(false, "로그인이 필요합니다.")
        viewModelScope.launch {
            val result = CloudService.leaveGroup(user.uid, code)
            if (result.isSuccess) onResult(true, "그룹 탈퇴 성공")
            else onResult(false, result.exceptionOrNull()?.message ?: "그룹 탈퇴 실패")
        }
    }

    fun syncUnsyncedEntries() {
        syncManager.enqueueCloudSync()
    }

    fun publishGoalToGroup(goal: Goal, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val user = currentUserState.value ?: return onResult(false, "로그인이 필요합니다.")
        val profile = userProfileState.value ?: return onResult(false, "프로필을 불러오는 중입니다.")
        val groupId = profile.groupId?.takeIf { it.isNotBlank() } ?: return onResult(false, "그룹에 먼저 참여하세요.")
        val progress = goalProgressMap.value[goal.id]
        val now = System.currentTimeMillis()
        val shared = CloudService.SharedGoal(
            id = "${user.uid}_${goal.id}",
            userId = user.uid,
            userName = profile.displayName.ifBlank { "멤버" },
            title = goal.displayTitle.ifBlank { goal.category }.take(120),
            category = goal.category.take(100),
            periodType = goal.periodType,
            periodKey = goal.periodKey.ifBlank { goal.yearMonth },
            startDate = goal.startDate,
            endDate = goal.endDate,
            targetType = goal.effectiveTargetType,
            targetMinutes = goal.targetMinutes,
            targetCount = goal.targetCount,
            currentMinutes = progress?.currentMinutes ?: 0,
            currentCount = progress?.currentCount ?: 0,
            progressRatio = (progress?.progressRatio ?: 0f).toDouble().coerceIn(0.0, 1000.0),
            status = goal.status,
            createdAt = if (goal.createdAt > 0L) goal.createdAt else now,
            updatedAt = now
        )
        viewModelScope.launch {
            val result = CloudService.publishGroupGoal(groupId, shared)
            if (result.isSuccess) onResult(true, "그룹에 목표를 공유했습니다.")
            else onResult(false, result.exceptionOrNull()?.message ?: "목표 공유 실패")
        }
    }

    fun deleteGroupGoal(goalId: String) {
        val groupId = userProfileState.value?.groupId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            CloudService.deleteGroupGoal(groupId, goalId)
        }
    }

    fun toggleReaction(entry: CloudService.SharedEntry, emoji: String) {
        val user = currentUserState.value ?: return
        val groupId = userProfileState.value?.groupId?.takeIf { it.isNotBlank() } ?: return
        val currentOwn = entry.reactions[user.uid]
        val nextValue = if (currentOwn == emoji) "" else emoji
        viewModelScope.launch {
            CloudService.addReaction(groupId, entry.id, user.uid, nextValue).onFailure {
                Toast.makeText(app, "반응 등록 실패", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
