package com.planner.tracker

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TrackerService : Service() {

    companion object {
        const val ACTION_START = "com.planner.tracker.START"
        const val ACTION_PAUSE = "com.planner.tracker.PAUSE"
        const val ACTION_RESUME = "com.planner.tracker.RESUME"
        const val ACTION_STOP = "com.planner.tracker.STOP"
        const val ACTION_UPDATE_NOTE = "com.planner.tracker.UPDATE_NOTE"
        const val ACTION_UPDATE_CATEGORIES = "com.planner.tracker.UPDATE_CATEGORIES"

        const val EXTRA_NOTE = "note"
        const val EXTRA_CATEGORIES = "categories"
        const val EXTRA_CATEGORY_DISPLAYS = "category_displays"
        const val EXTRA_TIMER_MINUTES = "timer_minutes"
        const val EXTRA_TARGET_SEC = "target_sec"
        const val EXTRA_ACCUMULATED_SEC = "accumulated_sec"
        const val EXTRA_RESUMED_AT_EPOCH = "resumed_at_epoch"
        const val EXTRA_STATUS = "status"

        private const val NOTIF_ID_TRACKING = 1002
        private const val NOTIF_ID_ALARM = 1001

        private var _isRunning = false
        val isRunning: Boolean get() = _isRunning

        private val _elapsedSeconds = MutableStateFlow(0L)
        val elapsedSeconds: StateFlow<Long> = _elapsedSeconds
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickJob: Job? = null
    private var currentState = ActiveTimerState()
    private var alarmSent = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefsRepo = (application as PlannerApp).container.preferences
        when (intent?.action) {
            ACTION_START -> {
                val now = System.currentTimeMillis()
                val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
                val categoriesStr = intent.getStringExtra(EXTRA_CATEGORIES).orEmpty()
                val categoryDisplays = intent.getStringExtra(EXTRA_CATEGORY_DISPLAYS).orEmpty()
                val targetFromExtra = intent.getIntExtra(EXTRA_TARGET_SEC, -1)
                val targetSec = if (targetFromExtra >= 0) targetFromExtra else {
                    (intent.getStringExtra(EXTRA_TIMER_MINUTES)?.toIntOrNull() ?: 0).coerceAtLeast(0) * 60
                }
                val accumulated = intent.getLongExtra(EXTRA_ACCUMULATED_SEC, 0L)
                val resumedAt = intent.getLongExtra(EXTRA_RESUMED_AT_EPOCH, now).takeIf { it > 0L } ?: now
                val cats = if (categoriesStr.isBlank()) emptySet() else categoriesStr.split(",").filter { it.isNotBlank() }.toSet()

                currentState = ActiveTimerState(
                    status = ActiveTimerState.STATUS_RUNNING,
                    accumulatedSeconds = accumulated,
                    resumedAtEpochMs = resumedAt,
                    startedWallClock = resumedAt - accumulated * 1000L,
                    targetSeconds = targetSec,
                    categories = cats,
                    categoryDisplays = categoryDisplays,
                    note = note
                )
                alarmSent = false
                _isRunning = true
                startForeground(NOTIF_ID_TRACKING, buildNotification(currentState, currentState.currentElapsedSeconds(now)))
                startTickLoop()
            }

            ACTION_PAUSE -> {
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
                serviceScope.launch {
                    val persisted = prefsRepo.getActiveTimerOnce()
                    val merged = if (persisted.isActive || persisted.categories.isNotEmpty()) {
                        persisted.copy(
                            status = ActiveTimerState.STATUS_PAUSED,
                            accumulatedSeconds = accumulated,
                            resumedAtEpochMs = 0L
                        )
                    } else updated
                    currentState = merged
                    prefsRepo.saveActiveTimer(merged)
                    WearDataManager.syncTrackingState(this@TrackerService, merged)
                    updateNotification(merged, accumulated)
                }
            }

            ACTION_RESUME -> {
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
                startForeground(NOTIF_ID_TRACKING, buildNotification(updated, accumulated))
                startTickLoop()
                serviceScope.launch {
                    val persisted = prefsRepo.getActiveTimerOnce()
                    val merged = if (persisted.isActive || persisted.categories.isNotEmpty()) {
                        persisted.copy(
                            status = ActiveTimerState.STATUS_RUNNING,
                            accumulatedSeconds = accumulated,
                            resumedAtEpochMs = resumedAt
                        )
                    } else updated
                    currentState = merged
                    prefsRepo.saveActiveTimer(merged)
                    WearDataManager.syncTrackingState(this@TrackerService, merged)
                }
            }

            ACTION_STOP -> {
                stopLoopAndClearUi()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            ACTION_UPDATE_NOTE -> {
                val note = intent.getStringExtra(EXTRA_NOTE).orEmpty()
                currentState = currentState.copy(note = note)
                updateNotification(currentState, currentState.currentElapsedSeconds())
            }

            ACTION_UPDATE_CATEGORIES -> {
                val categoriesStr = intent.getStringExtra(EXTRA_CATEGORIES).orEmpty()
                val displays = intent.getStringExtra(EXTRA_CATEGORY_DISPLAYS).orEmpty()
                val cats = if (categoriesStr.isBlank()) emptySet() else categoriesStr.split(",").filter { it.isNotBlank() }.toSet()
                currentState = currentState.copy(categories = cats, categoryDisplays = displays)
                updateNotification(currentState, currentState.currentElapsedSeconds())
            }

            null -> {
                // Sticky restart recovery from DataStore
                serviceScope.launch {
                    val persisted = prefsRepo.getActiveTimerOnce()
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
        return START_STICKY
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (currentState.isRunning) {
                val elapsed = currentState.currentElapsedSeconds(System.currentTimeMillis())
                _elapsedSeconds.value = elapsed
                if (currentState.targetSeconds > 0 && elapsed >= currentState.targetSeconds) {
                    updateNotification(currentState, currentState.targetSeconds.toLong())
                    if (!alarmSent) {
                        alarmSent = true
                        sendTimerAlarmNotification()
                    }
                    break
                }
                updateNotification(currentState, elapsed)
                delay(1000L)
            }
        }
    }

    private fun stopLoopAndClearUi() {
        tickJob?.cancel()
        tickJob = null
        _isRunning = false
        _elapsedSeconds.value = 0L
        currentState = ActiveTimerState()
    }

    private fun buildNotification(state: ActiveTimerState, seconds: Long): Notification {
        val timeStr = TimeUtils.formatTimerClock(seconds)
        val mmss = String.format("%02d:%02d", seconds / 60, seconds % 60)
        val isPaused = state.isPaused
        val title = when {
            isPaused && state.categoryDisplays.isNotEmpty() -> "[${state.categoryDisplays}] 일시정지됨"
            isPaused -> "타이머 일시정지됨"
            state.categoryDisplays.isNotEmpty() -> "[${state.categoryDisplays}] 측정 중"
            else -> "시간 측정 중"
        }

        val desc = when {
            isPaused -> "일시정지됨 ($mmss)"
            state.targetSeconds > 0 -> {
                val remaining = (state.targetSeconds - seconds).coerceAtLeast(0)
                if (remaining > 0) "남은 시간: ${remaining / 60}분 ${remaining % 60}초"
                else "⏰ 시간 초과!"
            }
            else -> timeStr
        }

        val bigText = buildString {
            appendLine(if (isPaused) "일시정지됨: $timeStr" else "경과: $timeStr")
            if (state.categoryDisplays.isNotEmpty()) appendLine("카테고리: ${state.categoryDisplays}")
            if (state.note.isNotEmpty()) appendLine("메모: ${state.note}")
            if (state.targetSeconds > 0) {
                val remaining = (state.targetSeconds - seconds).coerceAtLeast(0)
                if (remaining > 0) append("남은 시간: ${remaining / 60}분 ${remaining % 60}초")
                else append("⏰ 시간 초과!")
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
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)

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

        val finishIntent = Intent(Intent.ACTION_VIEW, Uri.parse("planner://timer"), this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val finishPending = PendingIntent.getActivity(
            this, 12, finishIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.addAction(android.R.drawable.ic_menu_save, "열기/종료", finishPending)

        return builder.build()
    }

    private fun updateNotification(state: ActiveTimerState, seconds: Long) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_TRACKING, buildNotification(state, seconds))
    }

    private fun sendTimerAlarmNotification() {
        val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse("planner://timer"), this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 20, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, "timer_alarm")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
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
        tickJob?.cancel()
        serviceScope.cancel()
        _isRunning = false
        super.onDestroy()
    }
}
