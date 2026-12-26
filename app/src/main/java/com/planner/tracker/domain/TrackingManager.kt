package com.planner.tracker.domain

import android.content.Context
import android.content.Intent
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

class TrackingManager(
    private val context: Context,
    private val prefsRepo: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    private val _timerState = MutableStateFlow(ActiveTimerState())
    val timerState: StateFlow<ActiveTimerState> = _timerState.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _alarmTriggered = MutableStateFlow(false)
    val alarmTriggered: StateFlow<Boolean> = _alarmTriggered.asStateFlow()

    init {
        scope.launch {
            prefsRepo.activeTimerFlow.collect { state ->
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
                    _alarmTriggered.value = true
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
        val targetSec = (timerMinutes.toIntOrNull() ?: 0).coerceAtLeast(0) * 60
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
        _timerState.value = newState
        _elapsedSeconds.value = 0L
        _alarmTriggered.value = false
        startTicking(newState)

        scope.launch(Dispatchers.IO) {
            prefsRepo.saveActiveTimer(newState)
        }
        sendServiceIntent(TrackerService.ACTION_START, newState)
        WearDataManager.syncTrackingState(context, newState)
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
        stopTicking()

        scope.launch(Dispatchers.IO) {
            prefsRepo.saveActiveTimer(paused)
        }
        sendServiceIntent(TrackerService.ACTION_PAUSE, paused)
        WearDataManager.syncTrackingState(context, paused)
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

        scope.launch(Dispatchers.IO) {
            prefsRepo.saveActiveTimer(resumed)
        }
        sendServiceIntent(TrackerService.ACTION_RESUME, resumed)
        WearDataManager.syncTrackingState(context, resumed)
    }

    /**
     * Snapshot the current elapsed duration and timing metadata without clearing until confirmed or discarded.
     */
    fun snapshotStop(): ActiveTimerState {
        val current = _timerState.value
        val elapsed = current.currentElapsedSeconds(System.currentTimeMillis())
        return current.copy(accumulatedSeconds = elapsed)
    }

    fun finishAndClear() {
        stopTicking()
        val idle = ActiveTimerState()
        _timerState.value = idle
        _elapsedSeconds.value = 0L
        _alarmTriggered.value = false
        scope.launch(Dispatchers.IO) {
            prefsRepo.clearActiveTimer()
        }
        val stopIntent = Intent(context, TrackerService::class.java).apply {
            action = TrackerService.ACTION_STOP
        }
        context.startService(stopIntent)
        WearDataManager.syncTrackingState(context, idle)
    }

    fun updateNote(note: String) {
        val current = _timerState.value
        if (!current.isActive) return
        val updated = current.copy(note = note)
        _timerState.value = updated
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveActiveTimer(updated)
        }
        sendServiceIntent(TrackerService.ACTION_UPDATE_NOTE, updated)
        WearDataManager.syncTrackingState(context, updated)
    }

    fun updateCategories(categories: Set<String>, categoryDisplays: String) {
        val current = _timerState.value
        if (!current.isActive) return
        val updated = current.copy(categories = categories, categoryDisplays = categoryDisplays)
        _timerState.value = updated
        scope.launch(Dispatchers.IO) {
            prefsRepo.saveActiveTimer(updated)
        }
        sendServiceIntent(TrackerService.ACTION_UPDATE_CATEGORIES, updated)
        WearDataManager.syncTrackingState(context, updated)
    }

    fun clearAlarm() {
        _alarmTriggered.value = false
    }

    private fun sendServiceIntent(action: String, state: ActiveTimerState) {
        val intent = Intent(context, TrackerService::class.java).apply {
            this.action = action
            putExtra(TrackerService.EXTRA_NOTE, state.note)
            putExtra(TrackerService.EXTRA_CATEGORIES, state.categories.joinToString(","))
            putExtra(TrackerService.EXTRA_CATEGORY_DISPLAYS, state.categoryDisplays)
            putExtra(TrackerService.EXTRA_TARGET_SEC, state.targetSeconds)
            putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, state.accumulatedSeconds)
            putExtra(TrackerService.EXTRA_RESUMED_AT_EPOCH, state.resumedAtEpochMs)
            putExtra(TrackerService.EXTRA_STATUS, state.status)
        }
        try {
            if (action == TrackerService.ACTION_START || action == TrackerService.ACTION_RESUME) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
