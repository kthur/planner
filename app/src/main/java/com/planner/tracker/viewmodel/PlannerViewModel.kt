package com.planner.tracker.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.room.withTransaction
import com.planner.tracker.data.PendingDelete
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.catch
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import android.content.Intent
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.planner.tracker.data.CloudService
import com.planner.tracker.data.AppDatabase
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.CategoryStat
import com.planner.tracker.data.DailyCategoryStat
import com.planner.tracker.data.DailyStat
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Repository
import com.planner.tracker.data.CalendarSyncManager
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.data.NetworkMonitor
import com.planner.tracker.data.Template
import com.planner.tracker.data.TemplateDao
import com.planner.tracker.data.HourStat
import com.planner.tracker.util.LocationHelper
import com.planner.tracker.util.LocationResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModel(application: Application) : AndroidViewModel(application) {

    // ─── SharedPreferences 키 상수 ───────────────────────────────────────────
    companion object {
        private const val PREFS_TRACKER        = "tracker_prefs"
        private const val PREFS_GOAL_REMINDER  = "goal_reminder_prefs"
        private const val PREFS_GPS            = "gps_prefs"

        private const val KEY_IS_TRACKING       = "is_tracking"
        private const val KEY_START_ELAPSED     = "start_elapsed"
        private const val KEY_TARGET_SEC        = "target_sec"
        private const val KEY_TIMER_MINUTES     = "timer_minutes"
        private const val KEY_NOTE              = "note"
        private const val KEY_CATEGORIES        = "categories"
        private const val KEY_CATEGORY_DISPLAYS = "category_displays"
        private const val KEY_PHOTO_URI         = "photo_uri"
        private const val KEY_LAST_NOTIFIED_KEY = "last_notified_key"  // "YYYY-DDD" 형식
        private const val KEY_GPS_DEFAULT_ENABLED = "gps_default_enabled"
    }

    private val repository: Repository

    private val _selectedDate = MutableStateFlow(System.currentTimeMillis())
    val selectedDate: StateFlow<Long> = _selectedDate

    private val _currentYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val currentYear: StateFlow<Int> = _currentYear

    private val _currentMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val currentMonth: StateFlow<Int> = _currentMonth

    val entriesForSelectedDate: StateFlow<List<Entry>>

    val monthlyStats: StateFlow<List<CategoryStat>>

    val dailyStats: StateFlow<List<CategoryStat>>

    val weeklyStats: StateFlow<List<CategoryStat>>

    val weeklyDailyStats: StateFlow<List<DailyStat>>

    val monthlyDailyStats: StateFlow<List<DailyStat>>

    val goals: StateFlow<List<Goal>>

    val categories: StateFlow<List<CategoryEntity>>

    val categoryProgress: StateFlow<Map<String, Pair<Int, Int>>>

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak

    private val _longestStreak = MutableStateFlow(0)
    val longestStreak: StateFlow<Int> = _longestStreak

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking

    // ─── 위치 상태 ────────────────────────────────────────────────────────────
    private val _isGpsDefaultEnabled = MutableStateFlow(
        application.getSharedPreferences(PREFS_GPS, Context.MODE_PRIVATE)
            .getBoolean(KEY_GPS_DEFAULT_ENABLED, true)
    )
    val isGpsDefaultEnabled: StateFlow<Boolean> = _isGpsDefaultEnabled

    private val _locationState = MutableStateFlow<LocationResult?>(null)
    val locationState: StateFlow<LocationResult?> = _locationState

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation

    val gpsEntries: StateFlow<List<Entry>>

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds

    private val _alarmTriggered = MutableStateFlow(false)
    val alarmTriggered: StateFlow<Boolean> = _alarmTriggered

    private val _restoredNote = MutableStateFlow("")
    val restoredNote: StateFlow<String> = _restoredNote

    private val _restoredCategories = MutableStateFlow<Set<String>>(emptySet())
    val restoredCategories: StateFlow<Set<String>> = _restoredCategories

    private val _restoredPhotoUri = MutableStateFlow<String?>(null)
    val restoredPhotoUri: StateFlow<String?> = _restoredPhotoUri

    private var _trackingStartedAt = 0L
    private var trackingJob: Job? = null
    private var timerTargetSec = 0

    val weeklyDailyCategoryStats: StateFlow<List<DailyCategoryStat>>

    val monthlyDailyCategoryMap: StateFlow<Map<Long, List<String>>>

    private val templateDao: TemplateDao
    val templates: StateFlow<List<Template>>
    val hourlyStats: StateFlow<List<HourStat>>

    // Firebase states
    val currentUserState = CloudService.getAuthStateFlow().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val userProfileState = currentUserState.flatMapLatest { user ->
        if (user != null) {
            CloudService.getUserProfileFlow(user.uid)
        } else {
            kotlinx.coroutines.flow.flowOf(null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sharedFeed = userProfileState.flatMapLatest { profile ->
        if (profile?.groupId != null) {
            CloudService.subscribeToFeed(profile.groupId).catch { emit(emptyList()) }
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val db = AppDatabase.getInstance(application)
    private val syncMutex = Mutex()

    init {
        repository = Repository(db.entryDao(), db.goalDao(), db.categoryDao())
        templateDao = db.templateDao()

        templates = templateDao.getAll().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

        hourlyStats = _selectedDate.flatMapLatest { date ->
            val dayRange = Repository.getDayRange(date)
            repository.getHourlyStatsInRange(dayRange.first, dayRange.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        gpsEntries = repository.getGpsEntries().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

        if (_isGpsDefaultEnabled.value && LocationHelper.hasLocationPermission(application)) {
            fetchCurrentLocation()
        }

        categories = repository.getAllCategories().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

        viewModelScope.launch {
            categories.collect { catList ->
                WearDataManager.syncCategories(application, catList)
            }
        }

        viewModelScope.launch {
            userProfileState.collect { profile ->
                if (profile?.groupId != null) {
                    syncUnsyncedEntries()
                }
            }
        }

        viewModelScope.launch {
            NetworkMonitor(application).isOnline.collect { online ->
                if (online) {
                    syncUnsyncedEntries()
                }
            }
        }

        viewModelScope.launch {
            val todayRange = Repository.getDayRange(System.currentTimeMillis())
            repository.getEntriesByDate(todayRange.first).collect { todayEntries ->
                val totalMinutes = todayEntries.sumOf { it.minutes }
                WearDataManager.syncTodayTotalMinutes(application, totalMinutes)
            }
        }

        entriesForSelectedDate = _selectedDate.flatMapLatest { date ->
            val dayRange = Repository.getDayRange(date)
            repository.getEntriesByDate(dayRange.first)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        val monthRange = combine(_currentYear, _currentMonth) { y, m ->
            Repository.getMonthRange(y, m)
        }

        monthlyStats = monthRange.flatMapLatest { (start, end) ->
            repository.getStatsInRange(start, end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        dailyStats = _selectedDate.flatMapLatest { date ->
            val dayRange = Repository.getDayRange(date)
            repository.getStatsInRange(dayRange.first, dayRange.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        weeklyStats = _selectedDate.flatMapLatest { date ->
            val weekRange = Repository.getWeekRange(date)
            repository.getStatsInRange(weekRange.first, weekRange.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        weeklyDailyStats = _selectedDate.flatMapLatest { date ->
            val weekRange = Repository.getWeekRange(date)
            repository.getDailyStatsInRange(weekRange.first, weekRange.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        monthlyDailyStats = monthRange.flatMapLatest { (start, end) ->
            repository.getDailyStatsInRange(start, end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        goals = combine(_currentYear, _currentMonth) { year, month ->
            "${year}-${String.format("%02d", month)}"
        }.flatMapLatest { ym ->
            repository.getGoalsByMonth(ym)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        categoryProgress = goals.combine(monthlyStats) { goals, stats ->
            val statMap = stats.associate { it.category to it.totalMinutes }
            goals.associate { goal ->
                goal.category to ((statMap[goal.category] ?: 0) to goal.targetMinutes)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

        // DB 변경 시 자동 갱신: mapLatest(1회성) → flatMapLatest + Flow 기반 DAO 쿼리
        weeklyDailyCategoryStats = _selectedDate.flatMapLatest { date ->
            val (start, end) = Repository.getWeekRange(date)
            repository.getDailyCategoryStatsInRange(start, end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // monthlyDailyCategoryMap도 Flow 기반으로 교체
        monthlyDailyCategoryMap = monthRange.flatMapLatest { (start, end) ->
            repository.getDailyCategoryStatsInRange(start, end)
        }.mapLatest { stats ->
            stats.groupBy { it.date }.mapValues { (_, dayStats) ->
                dayStats.map { it.category }.distinct()
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

        viewModelScope.launch {
            repository.observeDates().distinctUntilChanged().mapLatest { dates ->
                withContext(Dispatchers.Default) { Streaks.calculate(dates) }
            }.collect { result ->
                _currentStreak.value = result.current
                _longestStreak.value = result.longest
            }
        }

        // Load tracking state from SharedPreferences
        val prefs = application.getSharedPreferences(PREFS_TRACKER, Context.MODE_PRIVATE)
        val isTrackingRestore = prefs.getBoolean(KEY_IS_TRACKING, false)
        if (isTrackingRestore) {
            val startElapsed = prefs.getLong(KEY_START_ELAPSED, 0L)
            val targetSec = prefs.getInt(KEY_TARGET_SEC, 0)
            val note = prefs.getString(KEY_NOTE, "") ?: ""
            val categoriesString = prefs.getString(KEY_CATEGORIES, "") ?: ""
            val categoriesSet = if (categoriesString.isEmpty()) emptySet() else categoriesString.split(",").toSet()
            val timerMinutes = prefs.getString(KEY_TIMER_MINUTES, "") ?: ""

            _trackingStartedAt = startElapsed
            _isTracking.value = true
            timerTargetSec = targetSec
            _restoredNote.value = note
            _restoredCategories.value = categoriesSet
            _restoredPhotoUri.value = prefs.getString(KEY_PHOTO_URI, null)

            trackingJob = viewModelScope.launch {
                while (true) {
                    val secs = (SystemClock.elapsedRealtime() - _trackingStartedAt) / 1000
                    if (timerTargetSec > 0 && secs >= timerTargetSec) {
                        _elapsedSeconds.value = timerTargetSec.toLong()
                        if (!_alarmTriggered.value) {
                            _alarmTriggered.value = true
                        }
                        break
                    }
                    _elapsedSeconds.value = secs
                    delay(1000)
                }
            }
        }
    }

    fun setSelectedDate(date: Long) {
        _selectedDate.value = date
    }

    fun setCurrentMonth(year: Int, month: Int) {
        _currentYear.value = year
        _currentMonth.value = month
    }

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
        skipAutoLocation: Boolean = false
    ) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val resolvedLoc = if (latitude != null && longitude != null) {
                LocationResult(latitude, longitude, locationName)
            } else if (!skipAutoLocation && _isGpsDefaultEnabled.value && LocationHelper.hasLocationPermission(ctx)) {
                _locationState.value ?: LocationHelper.getCurrentLocation(ctx)?.also {
                    _locationState.value = it
                }
            } else {
                null
            }

            val dayRange = Repository.getDayRange(if (startTime > 0) startTime else _selectedDate.value)
            val catInfo = repository.getCategoryByName(category)
            val displayName = catInfo?.displayName ?: category

            val tempEntry = Entry(
                date = dayRange.first,
                category = category,
                minutes = minutes,
                note = note,
                startTime = startTime,
                endTime = endTime,
                entryType = entryType,
                count = count,
                photoUri = photoUri,
                latitude = resolvedLoc?.latitude,
                longitude = resolvedLoc?.longitude,
                locationName = resolvedLoc?.locationName
            )

            val eventId = CalendarSyncManager.addEvent(getApplication(), tempEntry, displayName)
            val finalEntry = tempEntry.copy(calendarEventId = eventId)
            val insertedId = repository.insertEntry(finalEntry)
            syncEntryToCloud(finalEntry.copy(id = insertedId))

        }
    }

    fun deleteEntry(entry: Entry, deletePhotoFile: Boolean = true) {
        viewModelScope.launch {
            val profile = userProfileState.value
            db.withTransaction {
                if (profile?.groupId != null && profile.uid == currentUserState.value?.uid) {
                    db.entryDao().enqueue(PendingDelete(entry.syncId, entry.legacyId, profile.uid, profile.groupId))
                }
                repository.deleteEntry(entry)
            }
            syncUnsyncedEntries()
            if (entry.calendarEventId != null) {
                CalendarSyncManager.deleteEvent(getApplication(), entry.calendarEventId)
            }
            if (deletePhotoFile && !entry.photoUri.isNullOrEmpty()) {
                val file = java.io.File(java.io.File(getApplication<Application>().filesDir, "photos"), entry.photoUri)
                if (file.exists()) file.delete()
            }
        }
    }

    fun restoreEntry(entry: Entry) {
        viewModelScope.launch {
            val catInfo = repository.getCategoryByName(entry.category)
            val displayName = catInfo?.displayName ?: entry.category
            val eventId = CalendarSyncManager.addEvent(getApplication(), entry, displayName)
            val restored = entry.copy(id = 0, calendarEventId = eventId, isSynced = false,
                syncId = java.util.UUID.randomUUID().toString(), legacyId = null)
            val insertedId = repository.insertEntry(restored)
            syncEntryToCloud(restored.copy(id = insertedId))
        }
    }

    fun updateEntry(entry: Entry) {
        viewModelScope.launch {
            val oldEntry = repository.getEntryById(entry.id)
            if (oldEntry != null && !oldEntry.photoUri.isNullOrEmpty() && oldEntry.photoUri != entry.photoUri) {
                val file = java.io.File(java.io.File(getApplication<Application>().filesDir, "photos"), oldEntry.photoUri)
                if (file.exists()) file.delete()
            }

            val catInfo = repository.getCategoryByName(entry.category)
            val displayName = catInfo?.displayName ?: entry.category

            var newEventId = entry.calendarEventId
            if (entry.calendarEventId != null) {
                val success = CalendarSyncManager.updateEvent(getApplication(), entry.calendarEventId, entry, displayName)
                if (!success) {
                    newEventId = CalendarSyncManager.addEvent(getApplication(), entry, displayName)
                }
            } else {
                newEventId = CalendarSyncManager.addEvent(getApplication(), entry, displayName)
            }

            val updatedLocal = entry.copy(
                calendarEventId = newEventId, isSynced = false,
                syncId = oldEntry?.syncId ?: entry.syncId, legacyId = oldEntry?.legacyId,
                photoUrl = oldEntry?.takeIf { it.photoUri == entry.photoUri }?.photoUrl
            )
            repository.updateEntry(updatedLocal)
            syncEntryToCloud(updatedLocal)
        }
    }

    fun upsertGoal(goal: Goal) {
        viewModelScope.launch {
            repository.upsertGoal(goal)
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            repository.deleteGoal(id)
        }
    }

    fun startTracking(categories: Set<String>, categoryDisplays: String, note: String, timerMinutes: String, photoUri: String? = null) {
        val now = SystemClock.elapsedRealtime()
        val timerSec = timerMinutes.toIntOrNull() ?: 0
        _trackingStartedAt = now
        _elapsedSeconds.value = 0
        _isTracking.value = true
        _alarmTriggered.value = false
        timerTargetSec = timerSec * 60

        _restoredNote.value = note
        _restoredCategories.value = categories
        _restoredPhotoUri.value = photoUri

        val prefs = getApplication<Application>().getSharedPreferences(PREFS_TRACKER, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean(KEY_IS_TRACKING, true)
            putLong(KEY_START_ELAPSED, now)
            putInt(KEY_TARGET_SEC, timerTargetSec)
            putString(KEY_TIMER_MINUTES, timerMinutes)
            putString(KEY_NOTE, note)
            putString(KEY_CATEGORIES, categories.joinToString(","))
            putString(KEY_CATEGORY_DISPLAYS, categoryDisplays)
            putString(KEY_PHOTO_URI, photoUri)
        }.apply()

        val ctx = getApplication<Application>()
        val serviceIntent = Intent(ctx, com.planner.tracker.TrackerService::class.java).apply {
            action = com.planner.tracker.TrackerService.ACTION_START
            putExtra(com.planner.tracker.TrackerService.EXTRA_NOTE, note)
            putExtra(com.planner.tracker.TrackerService.EXTRA_CATEGORIES, categories.joinToString(","))
            putExtra(com.planner.tracker.TrackerService.EXTRA_CATEGORY_DISPLAYS, categoryDisplays)
            putExtra(com.planner.tracker.TrackerService.EXTRA_TIMER_MINUTES, timerMinutes)
        }
        try {
            ctx.startForegroundService(serviceIntent)
        } catch (e: Exception) {
            ctx.startService(serviceIntent)
        }

        WearDataManager.syncTrackingState(
            context = ctx,
            isTracking = true,
            startElapsed = now,
            targetSec = timerTargetSec,
            note = note,
            categories = categories,
            categoryDisplays = categoryDisplays,
            photoUri = photoUri
        )

        trackingJob?.cancel()
        trackingJob = viewModelScope.launch {
            while (true) {
                val secs = (SystemClock.elapsedRealtime() - _trackingStartedAt) / 1000
                if (timerTargetSec > 0 && secs >= timerTargetSec) {
                    _elapsedSeconds.value = timerTargetSec.toLong()
                    if (!_alarmTriggered.value) {
                        _alarmTriggered.value = true
                    }
                    break
                }
                _elapsedSeconds.value = secs
                delay(1000)
            }
        }
    }

    fun stopTrackingAndSave(
        categories: Set<String>,
        note: String,
        photoUri: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationName: String? = null,
        skipAutoLocation: Boolean = false
    ): Pair<Long, Long>? {
        trackingJob?.cancel()
        trackingJob = null
        val ctx = getApplication<Application>()
        val stopIntent = Intent(ctx, com.planner.tracker.TrackerService::class.java).apply {
            action = com.planner.tracker.TrackerService.ACTION_STOP
        }
        ctx.startService(stopIntent)

        val now = System.currentTimeMillis()
        val startWallClock = now - (SystemClock.elapsedRealtime() - _trackingStartedAt)
        val actualSeconds = (SystemClock.elapsedRealtime() - _trackingStartedAt) / 1000
        val savedSeconds = if (timerTargetSec > 0) minOf(actualSeconds, timerTargetSec.toLong()) else actualSeconds
        val minutes = (savedSeconds / 60).toInt()
        val endTimeValue = if (timerTargetSec > 0 && actualSeconds > timerTargetSec) startWallClock + timerTargetSec * 1000L else now
        _isTracking.value = false
        _alarmTriggered.value = false
        clearTrackingPrefs()

        WearDataManager.syncTrackingState(
            context = ctx,
            isTracking = false,
            startElapsed = 0L,
            targetSec = 0,
            note = "",
            categories = emptySet(),
            categoryDisplays = "",
            photoUri = null
        )

        if (minutes > 0 && categories.isNotEmpty()) {
            val dayRange = Repository.getDayRange(startWallClock)
            val cachedLoc = _locationState.value
            viewModelScope.launch {
                val resolvedLoc = if (latitude != null && longitude != null) {
                    LocationResult(latitude, longitude, locationName)
                } else if (!skipAutoLocation && _isGpsDefaultEnabled.value && LocationHelper.hasLocationPermission(ctx)) {
                    cachedLoc ?: LocationHelper.getCurrentLocation(ctx)?.also {
                        _locationState.value = it
                    }
                } else {
                    null
                }

                categories.forEach { category ->
                    val catInfo = repository.getCategoryByName(category)
                    val displayName = catInfo?.displayName ?: category

                    val tempEntry = Entry(
                        date = dayRange.first,
                        category = category,
                        minutes = minutes,
                        note = note,
                        startTime = startWallClock,
                        endTime = endTimeValue,
                        photoUri = photoUri,
                        latitude = resolvedLoc?.latitude,
                        longitude = resolvedLoc?.longitude,
                        locationName = resolvedLoc?.locationName
                    )

                    val eventId = CalendarSyncManager.addEvent(getApplication(), tempEntry, displayName)
                    val finalEntry = tempEntry.copy(calendarEventId = eventId)
                    val insertedId = repository.insertEntry(finalEntry)
                    syncEntryToCloud(finalEntry.copy(id = insertedId))
                }
            }
            return Pair(startWallClock, endTimeValue)
        }
        return null
    }

    fun cancelTracking() {
        trackingJob?.cancel()
        trackingJob = null
        val ctx = getApplication<Application>()
        val stopIntent = Intent(ctx, com.planner.tracker.TrackerService::class.java).apply {
            action = com.planner.tracker.TrackerService.ACTION_STOP
        }
        ctx.startService(stopIntent)
        _isTracking.value = false
        _alarmTriggered.value = false
        clearTrackingPrefs()

        WearDataManager.syncTrackingState(
            context = ctx,
            isTracking = false,
            startElapsed = 0L,
            targetSec = 0,
            note = "",
            categories = emptySet(),
            categoryDisplays = "",
            photoUri = null
        )
    }

    // ─── 위치 가져오기 ────────────────────────────────────────────────────────
    fun setGpsDefaultEnabled(enabled: Boolean) {
        _isGpsDefaultEnabled.value = enabled
        getApplication<Application>()
            .getSharedPreferences(PREFS_GPS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GPS_DEFAULT_ENABLED, enabled)
            .apply()
        if (enabled) {
            if (LocationHelper.hasLocationPermission(getApplication())) {
                fetchCurrentLocation()
            }
        } else {
            _locationState.value = null
        }
    }

    fun setPresetLocation(latitude: Double, longitude: Double, locationName: String?) {
        _locationState.value = LocationResult(latitude, longitude, locationName)
    }

    fun fetchCurrentLocation() {
        viewModelScope.launch {
            _isFetchingLocation.value = true
            val ctx = getApplication<Application>()
            val result = LocationHelper.getCurrentLocation(ctx)
            _locationState.value = result
            _isFetchingLocation.value = false
        }
    }

    fun fetchCurrentLocationIfDefault() {
        if (_isGpsDefaultEnabled.value && LocationHelper.hasLocationPermission(getApplication())) {
            fetchCurrentLocation()
        }
    }

    fun clearLocation() {
        _locationState.value = null
    }

    fun updateTrackingNote(note: String) {
        _restoredNote.value = note
        val ctx = getApplication<Application>()
        val prefs = ctx.getSharedPreferences(PREFS_TRACKER, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_NOTE, note).apply()
        val intent = Intent(ctx, com.planner.tracker.TrackerService::class.java).apply {
            action = com.planner.tracker.TrackerService.ACTION_UPDATE_NOTE
            putExtra(com.planner.tracker.TrackerService.EXTRA_NOTE, note)
        }
        ctx.startService(intent)

        val isTracking = prefs.getBoolean(KEY_IS_TRACKING, false)
        val startElapsed = prefs.getLong(KEY_START_ELAPSED, 0L)
        val targetSec = prefs.getInt(KEY_TARGET_SEC, 0)
        val categoriesString = prefs.getString(KEY_CATEGORIES, "") ?: ""
        val categoriesSet = if (categoriesString.isEmpty()) emptySet() else categoriesString.split(",").toSet()
        val categoryDisplays = prefs.getString(KEY_CATEGORY_DISPLAYS, "") ?: ""
        val photoUri = prefs.getString(KEY_PHOTO_URI, null)

        WearDataManager.syncTrackingState(
            context = ctx,
            isTracking = isTracking,
            startElapsed = startElapsed,
            targetSec = targetSec,
            note = note,
            categories = categoriesSet,
            categoryDisplays = categoryDisplays,
            photoUri = photoUri
        )
    }

    fun updateTrackingCategories(categories: Set<String>, categoryDisplays: String) {
        _restoredCategories.value = categories
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, com.planner.tracker.TrackerService::class.java).apply {
            action = com.planner.tracker.TrackerService.ACTION_UPDATE_CATEGORIES
            putExtra(com.planner.tracker.TrackerService.EXTRA_CATEGORIES, categories.joinToString(","))
            putExtra(com.planner.tracker.TrackerService.EXTRA_CATEGORY_DISPLAYS, categoryDisplays)
        }
        ctx.startService(intent)

        val prefs = ctx.getSharedPreferences(PREFS_TRACKER, Context.MODE_PRIVATE)
        val isTracking = prefs.getBoolean(KEY_IS_TRACKING, false)
        val startElapsed = prefs.getLong(KEY_START_ELAPSED, 0L)
        val targetSec = prefs.getInt(KEY_TARGET_SEC, 0)
        val note = prefs.getString(KEY_NOTE, "") ?: ""
        val photoUri = prefs.getString(KEY_PHOTO_URI, null)

        WearDataManager.syncTrackingState(
            context = ctx,
            isTracking = isTracking,
            startElapsed = startElapsed,
            targetSec = targetSec,
            note = note,
            categories = categories,
            categoryDisplays = categoryDisplays,
            photoUri = photoUri
        )
    }

    private fun clearTrackingPrefs() {
        val prefs = getApplication<Application>().getSharedPreferences(PREFS_TRACKER, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        _restoredNote.value = ""
        _restoredCategories.value = emptySet()
        _restoredPhotoUri.value = null
    }

    fun addCategory(name: String, displayName: String, colorHex: String, entryType: String = "DURATION") {
        viewModelScope.launch {
            repository.upsertCategory(CategoryEntity(name = name, displayName = displayName, colorHex = colorHex, entryType = entryType))
        }
    }

    fun updateCategory(name: String, displayName: String, colorHex: String, entryType: String = "DURATION") {
        viewModelScope.launch {
            repository.upsertCategory(CategoryEntity(name = name, displayName = displayName, colorHex = colorHex, entryType = entryType))
        }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch {
            repository.deleteCategory(name)
        }
    }

    fun clearAlarmTriggered() {
        _alarmTriggered.value = false
    }

    fun addTemplate(
        name: String,
        category: String,
        note: String,
        durationMinutes: Int,
        entryType: String = "DURATION",
        defaultCount: Int = 1,
        locationName: String? = null
    ) {
        viewModelScope.launch {
            templateDao.insert(
                Template(
                    name = name,
                    category = category,
                    note = note,
                    durationMinutes = durationMinutes,
                    entryType = entryType,
                    defaultCount = defaultCount,
                    locationName = locationName?.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    fun deleteTemplate(template: Template) {
        viewModelScope.launch {
            templateDao.delete(template)
        }
    }

    fun useTemplate(template: Template) {
        viewModelScope.launch {
            templateDao.incrementUsage(template.id)
        }
    }

    fun checkAndNotifyGoalReminder() {
        val ctx = getApplication<Application>()
        val prefs = ctx.getSharedPreferences(PREFS_GOAL_REMINDER, Context.MODE_PRIVATE)
        // DAY_OF_YEAR 단독 사용 시 연도가 달라도 같은 값 → "YYYY-DDD" 조합으로 고유화
        val cal = Calendar.getInstance()
        val todayKey = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
        val lastNotifiedKey = prefs.getString(KEY_LAST_NOTIFIED_KEY, "") ?: ""
        if (todayKey == lastNotifiedKey) return

        viewModelScope.launch {
            val goals = repository.getAllGoals().firstOrNull() ?: return@launch
            val stats = monthlyStats.value
            val statMap = stats.associate { it.category to it.totalMinutes }
            val incomplete = goals.filter { !it.isCompleted && it.targetMinutes > 0 && (statMap[it.category] ?: 0) < it.targetMinutes }
            if (incomplete.isEmpty()) return@launch

            val notifManager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "goal_reminder"
            val channel = NotificationChannel(channelId, "목표 리마인더", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "달성하지 못한 목표를 알려줍니다"
            }
            notifManager.createNotificationChannel(channel)

            val summary = incomplete.joinToString(", ") { it.category }
            val notification = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("목표 알림")
                .setContentText("${incomplete.size}개의 목표를 달성하지 못했습니다: $summary")
                .setStyle(NotificationCompat.BigTextStyle().bigText("${incomplete.size}개의 목표가 아직 달성되지 않았습니다.\n\n목표: $summary\n\n오늘 기록을 추가해보세요!"))
                .setAutoCancel(true)
                .build()

            notifManager.notify(1001, notification)
            prefs.edit().putString(KEY_LAST_NOTIFIED_KEY, todayKey).apply()
        }
    }

    fun registerUser(email: String, password: String, displayName: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = CloudService.registerUser(email, password, displayName)
            if (result.isSuccess) {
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
                onResult(true, "로그인 성공")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "로그인 실패")
            }
        }
    }

    fun logoutUser() {
        CloudService.logout()
    }

    fun createGroup(name: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value
        if (user == null) {
            onResult(false, "로그인이 필요합니다.")
            return
        }
        viewModelScope.launch {
            val result = CloudService.createGroup(name, user.uid)
            if (result.isSuccess) {
                onResult(true, result.getOrThrow())
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "그룹 생성 실패")
            }
        }
    }

    fun joinGroup(code: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value
        if (user == null) {
            onResult(false, "로그인이 필요합니다.")
            return
        }
        viewModelScope.launch {
            val result = CloudService.joinGroup(code, user.uid)
            if (result.isSuccess) {
                onResult(true, result.getOrThrow())
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "그룹 가입 실패")
            }
        }
    }

    fun leaveGroup(code: String, onResult: (Boolean, String) -> Unit) {
        val user = currentUserState.value
        if (user == null) {
            onResult(false, "로그인이 필요합니다.")
            return
        }
        viewModelScope.launch {
            val result = CloudService.leaveGroup(user.uid, code)
            if (result.isSuccess) {
                onResult(true, "그룹 탈퇴 성공")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "그룹 탈퇴 실패")
            }
        }
    }

    private fun syncEntryToCloud(entry: Entry) = scheduleSync(entry.id)

    fun syncUnsyncedEntries() = scheduleSync(null)

    private fun scheduleSync(id: Long?) {
        val user = currentUserState.value ?: return
        val profile = userProfileState.value ?: return
        val group = profile.groupId ?: return
        if (profile.uid != user.uid) return
        viewModelScope.launch {
            syncMutex.withLock {
                suspend fun attempt(block: suspend () -> Unit): Boolean {
                    return try {
                        block()
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("Planner", "Sync pending", e)
                        false
                    }
                }
                fun active() = CloudService.auth.currentUser?.uid == user.uid &&
                    userProfileState.value?.groupId == group
                var failed = false
                val dao = db.entryDao()
                for (item in dao.pending(user.uid, group)) {
                    if (!active()) return@withLock
                    val stub = Entry(date = 0, category = "", syncId = item.syncId, legacyId = item.legacyId)
                    if (!attempt {
                        CloudService.writeEntry(group, user.uid, "", stub, delete = true)
                        dao.complete(item)
                    }) failed = true
                }
                val ids = if (id == null) repository.getUnsyncedEntries().map { it.id } else listOf(id)
                for (key in ids) {
                    if (!active()) return@withLock
                    val entry = dao.getEntryById(key) ?: continue
                    if (entry.isSynced) continue
                    if (!attempt {
                        val fileName = entry.photoUri
                        val ready = if (!fileName.isNullOrEmpty() && entry.photoUrl.isNullOrBlank()) {
                            val file = java.io.File(getApplication<Application>().filesDir, "photos/$fileName")
                            check(file.isFile) { "사진 파일이 없습니다." }
                            val url = CloudService.uploadPhoto(group, Uri.fromFile(file), entry.syncId)
                            entry.copy(photoUrl = url)
                        } else entry
                        if (!active() || dao.getEntryById(key) != entry) return@attempt
                        CloudService.writeEntry(group, user.uid, profile.displayName.ifBlank { "멤버" }, ready)
                        db.withTransaction {
                            if (dao.getEntryById(key) == entry) dao.update(ready.copy(isSynced = true))
                        }
                    }) failed = true
                }
                if (failed) Toast.makeText(getApplication<Application>(),
                    "일부 기록 동기화 실패. 사진과 네트워크를 확인하세요. 다시 연결하면 재시도합니다.",
                    Toast.LENGTH_LONG).show()
            }
        }
    }

    fun addReaction(entryId: String, emoji: String) {
        val user = currentUserState.value ?: return
        val profile = userProfileState.value ?: return
        val groupId = profile.groupId ?: return

        viewModelScope.launch {
            CloudService.addReaction(
                groupId = groupId,
                entryId = entryId,
                userId = user.uid,
                emoji = emoji
            ).onFailure {
                Toast.makeText(getApplication<Application>(), "반응 등록 실패", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
