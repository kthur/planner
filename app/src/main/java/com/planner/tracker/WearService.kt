package com.planner.tracker

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.CalendarSyncManager
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.viewmodel.Streaks
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.util.LocationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Calendar

class WearService : WearableListenerService() {
    companion object {
        private const val TAG = "WearService"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (messageEvent.path == "/tracking/command") {
            val payload = String(messageEvent.data)
            try {
                val json = JSONObject(payload)
                val command = json.getString("command")
                handleCommand(command, json)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse or execute command", e)
            }
        }
    }

    private fun handleCommand(command: String, json: JSONObject) {
        val ctx = applicationContext
        val container = (ctx as PlannerApp).container
        val prefsRepo = container.preferences
        val repository = container.repository
        val syncManager = container.syncManager
        val planUseCase = container.planUseCase

        when (command) {
            "START" -> {
                serviceScope.launch {
                    val categoriesStr = json.optString("categories", "")
                    val categoryDisplays = json.optString("category_displays", "")
                    val note = json.optString("note", "")
                    val timerMinutes = json.optString("timer_minutes", "")
                    val goalId = json.optLong("goal_id", 0L).takeIf { it > 0L }
                    val planItemId = json.optLong("plan_item_id", 0L).takeIf { it > 0L }

                    val categories = if (categoriesStr.isBlank()) emptySet() else categoriesStr.split(",").filter { it.isNotBlank() }.toSet()
                    val timerSec = (timerMinutes.toIntOrNull() ?: 0).coerceAtLeast(0) * 60
                    val now = System.currentTimeMillis()

                    val state = ActiveTimerState(
                        status = ActiveTimerState.STATUS_RUNNING,
                        accumulatedSeconds = 0L,
                        resumedAtEpochMs = now,
                        startedWallClock = now,
                        targetSeconds = timerSec,
                        categories = categories,
                        categoryDisplays = categoryDisplays,
                        goalId = goalId,
                        planItemId = planItemId,
                        note = note
                    )
                    prefsRepo.saveActiveTimer(state)

                    val serviceIntent = Intent(ctx, TrackerService::class.java).apply {
                        action = TrackerService.ACTION_START
                        putExtra(TrackerService.EXTRA_NOTE, note)
                        putExtra(TrackerService.EXTRA_CATEGORIES, categoriesStr)
                        putExtra(TrackerService.EXTRA_CATEGORY_DISPLAYS, categoryDisplays)
                        putExtra(TrackerService.EXTRA_TARGET_SEC, timerSec)
                        putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, 0L)
                        putExtra(TrackerService.EXTRA_RESUMED_AT_EPOCH, now)
                        putExtra(TrackerService.EXTRA_STATUS, state.status)
                    }
                    try {
                        ctx.startForegroundService(serviceIntent)
                    } catch (_: Exception) {
                        ctx.startService(serviceIntent)
                    }
                    WearDataManager.syncTrackingState(ctx, state)
                }
            }

            "PAUSE" -> {
                serviceScope.launch {
                    val state = prefsRepo.getActiveTimerOnce()
                    if (!state.isRunning) return@launch
                    val accumulated = state.currentElapsedSeconds(System.currentTimeMillis())
                    val paused = state.copy(
                        status = ActiveTimerState.STATUS_PAUSED,
                        accumulatedSeconds = accumulated,
                        resumedAtEpochMs = 0L
                    )
                    prefsRepo.saveActiveTimer(paused)
                    val intent = Intent(ctx, TrackerService::class.java).apply {
                        action = TrackerService.ACTION_PAUSE
                        putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, accumulated)
                    }
                    ctx.startService(intent)
                    WearDataManager.syncTrackingState(ctx, paused)
                }
            }

            "RESUME" -> {
                serviceScope.launch {
                    val state = prefsRepo.getActiveTimerOnce()
                    if (!state.isPaused) return@launch
                    val now = System.currentTimeMillis()
                    val resumed = state.copy(
                        status = ActiveTimerState.STATUS_RUNNING,
                        resumedAtEpochMs = now
                    )
                    prefsRepo.saveActiveTimer(resumed)
                    val intent = Intent(ctx, TrackerService::class.java).apply {
                        action = TrackerService.ACTION_RESUME
                        putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, resumed.accumulatedSeconds)
                        putExtra(TrackerService.EXTRA_RESUMED_AT_EPOCH, now)
                    }
                    try {
                        ctx.startForegroundService(intent)
                    } catch (_: Exception) {
                        ctx.startService(intent)
                    }
                    WearDataManager.syncTrackingState(ctx, resumed)
                }
            }

            "STOP" -> {
                serviceScope.launch {
                    val state = prefsRepo.getActiveTimerOnce()
                    if (!state.isActive) return@launch

                    val now = System.currentTimeMillis()
                    val elapsedSeconds = state.currentElapsedSeconds(now).coerceAtLeast(0L)
                    val startWallClock = if (state.startedWallClock > 0L) state.startedWallClock else (now - elapsedSeconds * 1000L)
                    val endWallClock = startWallClock + elapsedSeconds * 1000L

                    ctx.startService(Intent(ctx, TrackerService::class.java).apply {
                        action = TrackerService.ACTION_STOP
                    })
                    prefsRepo.clearActiveTimer()
                    WearDataManager.syncTrackingState(ctx, ActiveTimerState())

                    if (elapsedSeconds > 0L && state.categories.isNotEmpty()) {
                        val userPrefs = prefsRepo.getPreferencesOnce()
                        val dayRange = Repository.getDayRange(startWallClock)
                        val loc = if (userPrefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(ctx)) {
                            LocationHelper.getCurrentLocation(ctx)
                        } else null

                        state.categories.forEach { category ->
                            val catInfo = repository.getCategoryByName(category)
                            val displayName = catInfo?.displayName ?: category
                            val tempEntry = Entry(
                                date = dayRange.first,
                                category = category,
                                minutes = (elapsedSeconds / 60L).toInt(),
                                durationSeconds = elapsedSeconds.toInt(),
                                note = state.note,
                                startTime = startWallClock,
                                endTime = endWallClock,
                                entryType = "DURATION",
                                goalId = state.goalId,
                                planItemId = state.planItemId,
                                latitude = loc?.latitude,
                                longitude = loc?.longitude,
                                locationName = loc?.locationName,
                                updatedAt = now
                            )
                            val eventId = CalendarSyncManager.addEvent(ctx, tempEntry, displayName)
                            val insertedId = repository.insertEntry(tempEntry.copy(calendarEventId = eventId))
                            if (state.planItemId != null) {
                                planUseCase.markDone(state.planItemId, insertedId)
                            }
                        }
                        syncTodaySummaryToWear(container)
                        syncManager.refreshWidgets()
                        syncManager.enqueueCloudSync()
                    }
                }
            }

            "CANCEL" -> {
                serviceScope.launch {
                    ctx.startService(Intent(ctx, TrackerService::class.java).apply {
                        action = TrackerService.ACTION_STOP
                    })
                    prefsRepo.clearActiveTimer()
                    WearDataManager.syncTrackingState(ctx, ActiveTimerState())
                }
            }

            "ADD_ENTRY" -> {
                serviceScope.launch {
                    val category = json.optString("category", "")
                    val entryType = json.optString("entryType", "DURATION").let {
                        if (it in setOf("DURATION", "COUNT", "EVENT")) it else "DURATION"
                    }
                    val minutes = json.optInt("minutes", 0).coerceAtLeast(0)
                    val durationSeconds = json.optInt("durationSeconds", minutes * 60).coerceAtLeast(0)
                    val count = json.optInt("count", if (entryType == "COUNT") 1 else 0).coerceAtLeast(0)
                    val note = json.optString("note", "")
                    val goalId = json.optLong("goal_id", 0L).takeIf { it > 0L }

                    val valid = category.isNotBlank() && when (entryType) {
                        "COUNT" -> count > 0
                        "EVENT" -> true
                        else -> durationSeconds > 0
                    }
                    if (!valid) return@launch

                    val userPrefs = prefsRepo.getPreferencesOnce()
                    val now = System.currentTimeMillis()
                    val dayRange = Repository.getDayRange(now)
                    val catInfo = repository.getCategoryByName(category)
                    val displayName = catInfo?.displayName ?: category

                    val loc = if (userPrefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(ctx)) {
                        LocationHelper.getCurrentLocation(ctx)
                    } else null

                    val entry = Entry(
                        date = dayRange.first,
                        category = category,
                        minutes = if (entryType == "DURATION") durationSeconds / 60 else 0,
                        durationSeconds = if (entryType == "DURATION") durationSeconds else 0,
                        count = if (entryType == "COUNT") count else 0,
                        entryType = entryType,
                        note = note,
                        goalId = goalId,
                        startTime = if (entryType == "DURATION") now - durationSeconds * 1000L else now,
                        endTime = now,
                        latitude = loc?.latitude,
                        longitude = loc?.longitude,
                        locationName = loc?.locationName,
                        updatedAt = now
                    )
                    val eventId = CalendarSyncManager.addEvent(ctx, entry, displayName)
                    repository.insertEntry(entry.copy(calendarEventId = eventId))
                    syncTodaySummaryToWear(container)
                    syncManager.refreshWidgets()
                    syncManager.enqueueCloudSync()
                    Log.d(TAG, "Quick log entry added from wear: $category ($entryType)")
                }
            }
        }
    }

    private suspend fun syncTodaySummaryToWear(container: com.planner.tracker.domain.AppContainer) {
        val now = System.currentTimeMillis()
        val (todayStart, todayEnd) = Repository.getDayRange(now)
        val todayEntries = container.repository.getEntriesBetweenOnce(todayStart, todayEnd)
        val totalSeconds = todayEntries.sumOf { it.effectiveDurationSeconds }
        val activeGoals = container.repository.getActiveGoalsOnce()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val goalPct = if (activeGoals.isNotEmpty()) {
            val allRanges = activeGoals.map {
                container.goalProgressUseCase.resolveRange(it, now, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
            }
            val entries = container.repository.getEntriesBetweenOnce(allRanges.minOf { it.first }, allRanges.maxOf { it.second })
            val avg = activeGoals.map {
                container.goalProgressUseCase.calculateProgress(
                    it, entries, now, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1
                ).progressRatio.coerceIn(0f, 1f)
            }.average()
            (avg * 100).toInt()
        } else 0
        val streak = Streaks.calculate(container.repository.getDistinctDatesOnce()).current
        val dayKey = TimeUtils.periodKeyFor("DAILY", now)
        WearDataManager.syncTodaySummary(applicationContext, totalSeconds, goalPct, streak, dayKey)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
