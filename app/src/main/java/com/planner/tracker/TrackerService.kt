package com.planner.tracker

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.CalendarSyncManager
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.util.LocationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

class TrackerService : Service() {

    companion object {
        private const val TAG = "TrackerService"
        const val ACTION_START = "com.planner.tracker.START"
        const val ACTION_PAUSE = "com.planner.tracker.PAUSE"
        const val ACTION_RESUME = "com.planner.tracker.RESUME"
        const val ACTION_STOP = "com.planner.tracker.STOP"
        const val ACTION_STOP_AND_SAVE = "com.planner.tracker.STOP_AND_SAVE"
        const val ACTION_UPDATE_NOTE = "com.planner.tracker.UPDATE_NOTE"
        const val ACTION_UPDATE_CATEGORIES = "com.planner.tracker.UPDATE_CATEGORIES"

        const val EXTRA_NOTE = "note"
        const val EXTRA_CATEGORIES = "categories"
        const val EXTRA_CATEGORIES_JSON = "categories_json"
        const val EXTRA_CATEGORY_DISPLAYS = "category_displays"
        const val EXTRA_TIMER_MINUTES = "timer_minutes"
        const val EXTRA_TARGET_SEC = "target_sec"
        const val EXTRA_ACCUMULATED_SEC = "accumulated_sec"
        const val EXTRA_RESUMED_AT_EPOCH = "resumed_at_epoch"
        const val EXTRA_STARTED_WALL_CLOCK = "started_wall_clock"
        const val EXTRA_STATUS = "status"
        const val EXTRA_SKIP_PERSIST = "skip_persist"

        private const val NOTIF_ID_TRACKING = 1002
        private const val NOTIF_ID_ALARM = 1001
        private const val MAX_TIMER_MINUTES = 10_080L

        @Volatile
        private var _isRunning = false
        val isRunning: Boolean get() = _isRunning

        private val _elapsedSeconds = MutableStateFlow(0L)
        val elapsedSeconds: StateFlow<Long> = _elapsedSeconds
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()
    private var tickJob: Job? = null
    private var stateJob: Job? = null

    @Volatile
    private var currentState = ActiveTimerState()

    @Volatile
    private var alarmSent = false

    @Volatile
    private var stopped = false

    override fun onBind(intent: Intent?): IBinder? = null

    private fun parseCategories(intent: Intent): Set<String> {
        val jsonStr = intent.getStringExtra(EXTRA_CATEGORIES_JSON).orEmpty()
        if (jsonStr.isNotBlank()) {
            try {
                val arr = JSONArray(jsonStr)
                return buildSet {
                    for (i in 0 until arr.length()) {
                        val name = arr.optString(i, "")
                        if (name.isNotBlank()) add(name)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed parsing EXTRA_CATEGORIES_JSON", e)
            }
        }
        val categoriesStr = intent.getStringExtra(EXTRA_CATEGORIES).orEmpty()
        return if (categoriesStr.isBlank()) emptySet() else categoriesStr.split(",").filter { it.isNotBlank() }.toSet()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service timeout reached (startId=$startId, fgsType=$fgsType)")
        stopped = true
        stateJob?.cancel()
        stateJob = null
        stopLoopAndClearUi()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as PlannerApp).container
        val prefsRepo = container.preferences
        when (intent?.action) {
            ACTION_START -> {
                stopped = false
                val now = System.currentTimeMillis()
                val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
                val categoryDisplays = intent.getStringExtra(EXTRA_CATEGORY_DISPLAYS).orEmpty()
                val targetFromExtra = intent.getIntExtra(EXTRA_TARGET_SEC, -1)
                val targetSec = if (targetFromExtra >= 0) targetFromExtra else {
                    (intent.getStringExtra(EXTRA_TIMER_MINUTES)?.toLongOrNull() ?: 0L)
                        .coerceIn(0L, MAX_TIMER_MINUTES).toInt() * 60
                }
                val accumulated = intent.getLongExtra(EXTRA_ACCUMULATED_SEC, 0L)
                val resumedAt = intent.getLongExtra(EXTRA_RESUMED_AT_EPOCH, now).takeIf { it > 0L } ?: now
                val startedWall = intent.getLongExtra(EXTRA_STARTED_WALL_CLOCK, 0L)
                    .takeIf { it > 0L } ?: (resumedAt - accumulated * 1000L)
                val cats = parseCategories(intent)

                val newState = ActiveTimerState(
                    status = ActiveTimerState.STATUS_RUNNING,
                    accumulatedSeconds = accumulated,
                    resumedAtEpochMs = resumedAt,
                    startedWallClock = startedWall,
                    targetSeconds = targetSec,
                    categories = cats,
                    categoryDisplays = categoryDisplays,
                    note = note
                )
                currentState = newState
                alarmSent = false
                _isRunning = true
                startForeground(NOTIF_ID_TRACKING, buildNotification(newState, newState.currentElapsedSeconds(now)))
                startTickLoop()
            }

            ACTION_PAUSE -> {
                stopped = false
                val skipPersist = intent.getBooleanExtra(EXTRA_SKIP_PERSIST, false)
                val now = System.currentTimeMillis()
                val accumulated = if (intent.hasExtra(EXTRA_ACCUMULATED_SEC)) {
                    intent.getLongExtra(EXTRA_ACCUMULATED_SEC, currentState.currentElapsedSeconds(now))
                } else {
                    currentState.currentElapsedSeconds(now)
                }
                val updated = currentState.copy(
                    status = ActiveTimerState.STATUS_PAUSED,
                    accumulatedSeconds = accumulated,
                    resumedAtEpochMs = 0L
                )
                currentState = updated
                _isRunning = false
                _elapsedSeconds.value = accumulated
                tickJob?.cancel()
                tickJob = null
                startForeground(NOTIF_ID_TRACKING, buildNotification(updated, accumulated))
                if (!skipPersist) {
                    stateJob?.cancel()
                    stateJob = serviceScope.launch {
                        stateMutex.withLock {
                            if (stopped) return@withLock
                            val persisted = prefsRepo.getActiveTimerOnce()
                            val merged = if (persisted.isActive || persisted.categories.isNotEmpty()) {
                                persisted.copy(
                                    status = ActiveTimerState.STATUS_PAUSED,
                                    accumulatedSeconds = accumulated,
                                    resumedAtEpochMs = 0L
                                )
                            } else updated
                            if (stopped) return@withLock
                            currentState = merged
                            prefsRepo.saveActiveTimer(merged)
                            WearDataManager.syncTrackingState(this@TrackerService, merged)
                            container.syncManager.refreshWidgets()
                            updateNotification(merged, accumulated)
                        }
                    }
                }
            }

            ACTION_RESUME -> {
                stopped = false
                val skipPersist = intent.getBooleanExtra(EXTRA_SKIP_PERSIST, false)
                val now = System.currentTimeMillis()
                val resumedAt = intent.getLongExtra(EXTRA_RESUMED_AT_EPOCH, now).takeIf { it > 0L } ?: now
                val accumulated = if (intent.hasExtra(EXTRA_ACCUMULATED_SEC)) {
                    intent.getLongExtra(EXTRA_ACCUMULATED_SEC, currentState.accumulatedSeconds)
                } else {
                    currentState.accumulatedSeconds
                }
                val updated = currentState.copy(
                    status = ActiveTimerState.STATUS_RUNNING,
                    accumulatedSeconds = accumulated,
                    resumedAtEpochMs = resumedAt
                )
                currentState = updated
                _isRunning = true
                alarmSent = false
                startForeground(NOTIF_ID_TRACKING, buildNotification(updated, accumulated))
                startTickLoop()
                if (!skipPersist) {
                    stateJob?.cancel()
                    stateJob = serviceScope.launch {
                        stateMutex.withLock {
                            if (stopped) return@withLock
                            val persisted = prefsRepo.getActiveTimerOnce()
                            val merged = if (persisted.isActive || persisted.categories.isNotEmpty()) {
                                persisted.copy(
                                    status = ActiveTimerState.STATUS_RUNNING,
                                    accumulatedSeconds = accumulated,
                                    resumedAtEpochMs = resumedAt
                                )
                            } else updated
                            if (stopped) return@withLock
                            currentState = merged
                            prefsRepo.saveActiveTimer(merged)
                            WearDataManager.syncTrackingState(this@TrackerService, merged)
                            container.syncManager.refreshWidgets()
                        }
                    }
                }
            }

            ACTION_STOP -> {
                stopped = true
                stateJob?.cancel()
                stateJob = null
                stopLoopAndClearUi()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_STOP_AND_SAVE -> {
                stopped = true
                stateJob?.cancel()
                stateJob = null
                tickJob?.cancel()
                tickJob = null
                serviceScope.launch {
                    withContext(NonCancellable) {
                        val saved = saveActiveTimerFromNotification(container)
                        stopLoopAndClearUi()
                        if (saved) {
                            container.syncManager.enqueueCloudSync()
                        }
                        container.syncManager.refreshWidgets()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_UPDATE_NOTE -> {
                val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
                currentState = currentState.copy(note = note)
                if (!stopped) updateNotification(currentState, currentState.currentElapsedSeconds())
            }

            ACTION_UPDATE_CATEGORIES -> {
                val displays = intent.getStringExtra(EXTRA_CATEGORY_DISPLAYS).orEmpty()
                val cats = parseCategories(intent)
                currentState = currentState.copy(categories = cats, categoryDisplays = displays)
                if (!stopped) updateNotification(currentState, currentState.currentElapsedSeconds())
            }

            null -> {
                stopped = false
                stateJob = serviceScope.launch {
                    stateMutex.withLock {
                        val persisted = prefsRepo.getActiveTimerOnce()
                        if (stopped) return@withLock
                        if (persisted.isActive) {
                            currentState = persisted
                            val elapsed = persisted.currentElapsedSeconds()
                            _isRunning = persisted.isRunning
                            _elapsedSeconds.value = elapsed
                            startForeground(NOTIF_ID_TRACKING, buildNotification(persisted, elapsed))
                            if (persisted.isRunning) startTickLoop()
                        } else {
                            stopSelf()
                        }
                    }
                }
            }
        }
        return if (stopped) START_NOT_STICKY else START_STICKY
    }

    private suspend fun saveActiveTimerFromNotification(container: com.planner.tracker.domain.AppContainer): Boolean {
        val prefsRepo = container.preferences
        val repository = container.repository
        val planUseCase = container.planUseCase
        val state = prefsRepo.getActiveTimerOnce().takeIf { it.isActive } ?: currentState
        if (!state.isActive) return false

        val now = System.currentTimeMillis()
        val elapsedSeconds = state.currentElapsedSeconds(now).coerceAtLeast(0L)
        val startWall = if (state.startedWallClock > 0L) state.startedWallClock else (now - elapsedSeconds * 1000L)
        val endWall = maxOf(now, startWall)
        var firstInsertedId: Long? = null

        if (elapsedSeconds > 0L && state.categories.isNotEmpty()) {
            val userPrefs = prefsRepo.getPreferencesOnce()
            val loc = if (userPrefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(applicationContext)) {
                runCatching { LocationHelper.getCurrentLocation(applicationContext) }.getOrNull()
            } else null
            val dayStart = Repository.getDayRange(startWall).first
            state.categories.forEach { category ->
                val displayName = repository.getCategoryByName(category)?.displayName ?: category
                val tempEntry = Entry(
                    date = dayStart,
                    category = category,
                    minutes = (elapsedSeconds / 60L).toInt(),
                    durationSeconds = elapsedSeconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    note = state.note,
                    startTime = startWall,
                    endTime = endWall,
                    entryType = "DURATION",
                    photoUri = state.photoUri,
                    goalId = state.goalId,
                    planItemId = state.planItemId,
                    latitude = loc?.latitude,
                    longitude = loc?.longitude,
                    locationName = loc?.locationName,
                    updatedAt = now
                )
                val eventId = CalendarSyncManager.addEvent(applicationContext, tempEntry, displayName)
                val insertedId = repository.insertEntry(tempEntry.copy(calendarEventId = eventId))
                if (firstInsertedId == null) firstInsertedId = insertedId
            }
            if (state.planItemId != null && firstInsertedId != null) {
                planUseCase.markDone(state.planItemId, firstInsertedId!!)
            }
        }

        prefsRepo.clearActiveTimer()
        WearDataManager.syncTrackingState(applicationContext, ActiveTimerState())
        return firstInsertedId != null
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (!stopped && currentState.isRunning) {
                val snapshot = currentState
                val elapsed = snapshot.currentElapsedSeconds(System.currentTimeMillis())
                _elapsedSeconds.value = elapsed
                if (snapshot.targetSeconds > 0 && elapsed >= snapshot.targetSeconds) {
                    updateNotification(snapshot, snapshot.targetSeconds.toLong(), isTargetCompleted = true)
                    if (!alarmSent) {
                        alarmSent = true
                        sendTimerAlarmNotification()
                    }
                    break
                }
                updateNotification(snapshot, elapsed)
                delay(1000L)
            }
        }
    }

    private fun stopLoopAndClearUi() {
        tickJob?.cancel()
        tickJob = null
        _isRunning = false
        _elapsedSeconds.value = 0L
        alarmSent = false
        currentState = ActiveTimerState()
    }

    private fun buildNotification(
        state: ActiveTimerState,
        seconds: Long,
        isTargetCompleted: Boolean = false
    ): Notification {
        val timeStr = TimeUtils.formatTimerClock(seconds)
        val isPaused = state.isPaused
        val title = when {
            isTargetCompleted && state.categoryDisplays.isNotEmpty() -> "⏰ [${state.categoryDisplays}] 목표 시간 완료"
            isTargetCompleted -> "⏰ 목표 시간 완료"
            isPaused && state.categoryDisplays.isNotEmpty() -> "[${state.categoryDisplays}] 일시정지됨"
            isPaused -> "타이머 일시정지됨"
            state.categoryDisplays.isNotEmpty() -> "[${state.categoryDisplays}] 측정 중"
            else -> "시간 측정 중"
        }

        val desc = when {
            isTargetCompleted -> "측정 완료 ($timeStr) · 저장하려면 완료를 누르세요"
            isPaused -> "일시정지됨 ($timeStr)"
            state.targetSeconds > 0 -> {
                val remaining = (state.targetSeconds - seconds).coerceAtLeast(0)
                if (remaining > 0) {
                    "남은 시간: ${TimeUtils.formatTimerClock(remaining)}"
                } else {
                    "⏰ 목표 시간 완료!"
                }
            }
            else -> timeStr
        }

        val bigText = buildString {
            appendLine(
                when {
                    isTargetCompleted -> "완료: $timeStr"
                    isPaused -> "일시정지됨: $timeStr"
                    else -> "경과: $timeStr"
                }
            )
            if (state.categoryDisplays.isNotEmpty()) appendLine("카테고리: ${state.categoryDisplays}")
            if (state.note.isNotEmpty()) appendLine("메모: ${state.note}")
            if (state.targetSeconds > 0 && !isTargetCompleted) {
                val remaining = (state.targetSeconds - seconds).coerceAtLeast(0)
                if (remaining > 0) append("남은 시간: ${TimeUtils.formatTimerClock(remaining)}")
                else append("⏰ 목표 시간 완료!")
            }
        }.trimEnd()

        val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse("planner://timer"), this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, "tracking_channel")
            .setContentTitle(title)
            .setContentText(desc)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSmallIcon(R.drawable.ic_stat_planner)
            .setOngoing(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (!isTargetCompleted) {
            if (isPaused) {
                val resumeIntent = Intent(this, TrackerService::class.java).apply { action = ACTION_RESUME }
                val resumePending = PendingIntent.getService(
                    this, 10, resumeIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                builder.addAction(android.R.drawable.ic_media_play, "재개", resumePending)
            } else {
                val pauseIntent = Intent(this, TrackerService::class.java).apply { action = ACTION_PAUSE }
                val pausePending = PendingIntent.getService(
                    this, 11, pauseIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                builder.addAction(android.R.drawable.ic_media_pause, "일시정지", pausePending)
            }
        }

        val finishIntent = Intent(this, TrackerService::class.java).apply { action = ACTION_STOP_AND_SAVE }
        val finishPending = PendingIntent.getService(
            this, 12, finishIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.addAction(android.R.drawable.ic_menu_save, "완료 저장", finishPending)

        return builder.build()
    }

    private fun updateNotification(
        state: ActiveTimerState,
        seconds: Long,
        isTargetCompleted: Boolean = false
    ) {
        if (stopped) return
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_TRACKING, buildNotification(state, seconds, isTargetCompleted))
    }

    private fun sendTimerAlarmNotification() {
        val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse("planner://timer"), this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 20, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, "timer_alarm")
            .setSmallIcon(R.drawable.ic_stat_planner)
            .setContentTitle("⏰ 타이머 완료")
            .setContentText("설정한 시간이 되었습니다! 탭하여 기록을 저장하세요.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_ALARM, notification)
    }

    override fun onDestroy() {
        stopped = true
        tickJob?.cancel()
        stateJob?.cancel()
        serviceScope.cancel()
        _isRunning = false
        super.onDestroy()
    }
}
