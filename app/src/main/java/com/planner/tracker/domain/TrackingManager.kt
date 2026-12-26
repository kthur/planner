package com.planner.tracker.domain

import android.content.Context
import android.content.Intent
import android.util.Log
import com.planner.tracker.TrackerService
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.UserPreferencesRepository
import com.planner.tracker.data.WearDataManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicLong

class TrackingManager(
    private val context: Context,
    private val prefsRepo: UserPreferencesRepository
) {
    companion object {
        private const val TAG = "TrackingManager"
        private const val MAX_TIMER_MINUTES = 10_080L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val persistMutex = Mutex()
    private val mutationVersion = AtomicLong(0L)
    private var lastAlarmWallClock: Long = -1L
    private var tickJob: Job? = null

    private val _timerState = MutableStateFlow(ActiveTimerState())
    val timerState: StateFlow<ActiveTimerState> = _timerState.asStateFlow()

    private val _hasLoaded = MutableStateFlow(false)
    val hasLoaded: StateFlow<Boolean> = _hasLoaded.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _alarmTriggered = MutableStateFlow(false)
    val alarmTriggered: StateFlow<Boolean> = _alarmTriggered.asStateFlow()

    init {
        scope.launch {
            prefsRepo.activeTimerFlow.collect { state ->
                _hasLoaded.value = true
                _timerState.value = state
                when (state.status) {
                    ActiveTimerState.STATUS_RUNNING -> {
                        startTicking(state)
                    }
                    ActiveTimerState.STATUS_PAUSED -> {
                        stopTicking()
                        _elapsedSeconds.value = state.currentElapsedSeconds()
                    }
                    else -> {
                        stopTicking()
                        _elapsedSeconds.value = 0L
                        _alarmTriggered.value = false
                    }
                }
            }
        }
    }

    private fun startTicking(state: ActiveTimerState) {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                val secs = state.currentElapsedSeconds(System.currentTimeMillis())
                _elapsedSeconds.value = secs
                if (state.targetSeconds > 0 && secs >= state.targetSeconds) {
                    if (lastAlarmWallClock != state.startedWallClock) {
                        lastAlarmWallClock = state.startedWallClock
                        _alarmTriggered.value = true
                    }
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun persistAndSync(state: ActiveTimerState?, clear: Boolean = false) {
        val version = mutationVersion.incrementAndGet()
        scope.launch(Dispatchers.IO) {
            persistMutex.withLock {
                if (version < mutationVersion.get() && !clear) return@withLock
                if (clear) {
                    prefsRepo.clearActiveTimer()
                    WearDataManager.syncTrackingState(context, ActiveTimerState())
                } else if (state != null) {
                    prefsRepo.saveActiveTimer(state)
                    WearDataManager.syncTrackingState(context, state)
                }
            }
        }
    }

    fun start(
        categories: Set<String>,
        categoryDisplays: String,
        note: String,
        timerMinutes: String,
        photoUri: String? = null,
        goalId: Long? = null,
        planItemId: Long? = null
    ) {
        val now = System.currentTimeMillis()
        val targetSec = (timerMinutes.toLongOrNull() ?: 0L).coerceIn(0L, MAX_TIMER_MINUTES).toInt() * 60
        val newState = ActiveTimerState(
            status = ActiveTimerState.STATUS_RUNNING,
            accumulatedSeconds = 0L,
            resumedAtEpochMs = now,
            startedWallClock = now,
            targetSeconds = targetSec,
            categories = categories,
            categoryDisplays = categoryDisplays,
            goalId = goalId,
            planItemId = planItemId,
            note = note,
            photoUri = photoUri
        )
        lastAlarmWallClock = -1L
        _timerState.value = newState
        _elapsedSeconds.value = 0L
        _alarmTriggered.value = false
        startTicking(newState)

        persistAndSync(newState)
        sendServiceIntent(TrackerService.ACTION_START, newState)
    }

    fun pause() {
        val current = _timerState.value
        if (!current.isRunning) return
        val accumulated = current.currentElapsedSeconds(System.currentTimeMillis())
        val paused = current.copy(
            status = ActiveTimerState.STATUS_PAUSED,
            accumulatedSeconds = accumulated,
            resumedAtEpochMs = 0L
        )
        _timerState.value = paused
        _elapsedSeconds.value = accumulated
        _alarmTriggered.value = false
        stopTicking()

        persistAndSync(paused)
        sendServiceIntent(TrackerService.ACTION_PAUSE, paused)
    }

    fun resume() {
        val current = _timerState.value
        if (!current.isPaused) return
        val now = System.currentTimeMillis()
        val resumed = current.copy(
            status = ActiveTimerState.STATUS_RUNNING,
            resumedAtEpochMs = now
        )
        _timerState.value = resumed
        startTicking(resumed)

        persistAndSync(resumed)
        sendServiceIntent(TrackerService.ACTION_RESUME, resumed)
    }

    /**
     * Snapshot the current elapsed duration and timing metadata without clearing until DB save succeeds.
     */
    fun snapshotStop(): ActiveTimerState {
        val current = _timerState.value
        val elapsed = current.currentElapsedSeconds(System.currentTimeMillis())
        return current.copy(accumulatedSeconds = elapsed)
    }

    fun finishAndClear() {
        stopTicking()
        lastAlarmWallClock = -1L
        val idle = ActiveTimerState()
        _timerState.value = idle
        _elapsedSeconds.value = 0L
        _alarmTriggered.value = false
        persistAndSync(null, clear = true)
        val stopIntent = Intent(context, TrackerService::class.java).apply {
            action = TrackerService.ACTION_STOP
        }
        try {
            context.startService(stopIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to stop TrackerService from current state", e)
        }
    }

    fun updateNote(note: String) {
        val current = _timerState.value
        if (!current.isActive) return
        val updated = current.copy(note = note)
        _timerState.value = updated
        persistAndSync(updated)
        sendServiceIntent(TrackerService.ACTION_UPDATE_NOTE, updated)
    }

    fun updateCategories(categories: Set<String>, categoryDisplays: String) {
        val current = _timerState.value
        if (!current.isActive) return
        val updated = current.copy(categories = categories, categoryDisplays = categoryDisplays)
        _timerState.value = updated
        persistAndSync(updated)
        sendServiceIntent(TrackerService.ACTION_UPDATE_CATEGORIES, updated)
    }

    fun clearAlarm() {
        _alarmTriggered.value = false
    }

    private fun sendServiceIntent(action: String, state: ActiveTimerState) {
        val categoriesJson = JSONArray().apply { state.categories.forEach { put(it) } }.toString()
        val intent = Intent(context, TrackerService::class.java).apply {
            this.action = action
            putExtra(TrackerService.EXTRA_NOTE, state.note)
            putExtra(TrackerService.EXTRA_CATEGORIES, state.categories.joinToString(","))
            putExtra(TrackerService.EXTRA_CATEGORIES_JSON, categoriesJson)
            putExtra(TrackerService.EXTRA_CATEGORY_DISPLAYS, state.categoryDisplays)
            putExtra(TrackerService.EXTRA_TARGET_SEC, state.targetSeconds)
            putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, state.accumulatedSeconds)
            putExtra(TrackerService.EXTRA_RESUMED_AT_EPOCH, state.resumedAtEpochMs)
            putExtra(TrackerService.EXTRA_STARTED_WALL_CLOCK, state.startedWallClock)
            putExtra(TrackerService.EXTRA_STATUS, state.status)
            putExtra(TrackerService.EXTRA_SKIP_PERSIST, true)
        }
        try {
            if (action == TrackerService.ACTION_START || action == TrackerService.ACTION_RESUME) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Primary service dispatch failed for action=$action", e)
            try {
                context.startService(intent)
            } catch (fallbackErr: Exception) {
                Log.w(TAG, "Fallback service dispatch failed for action=$action", fallbackErr)
            }
        }
    }
}
