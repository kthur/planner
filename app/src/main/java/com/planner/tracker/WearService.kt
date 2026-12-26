package com.planner.tracker

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.planner.tracker.data.ActiveTimerState
import com.planner.tracker.data.CalendarSyncManager
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.data.WearDataManager
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.util.LocationHelper
import com.planner.tracker.viewmodel.Streaks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class WearService : WearableListenerService() {
    companion object {
        private const val TAG = "WearService"
        private const val MAX_TIMER_MINUTES = 10_080L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (messageEvent.path == "/tracking/command") {
            val payload = String(messageEvent.data, Charsets.UTF_8)
            try {
                val json = JSONObject(payload)
                val command = json.getString("command")
                handleCommand(command, json)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse or execute command", e)
            }
        }
    }

    private fun parseCategoriesFromPayload(json: JSONObject): Set<String> {
        val categoriesJson = json.optString("categories_json", "")
        if (categoriesJson.isNotBlank()) {
            try {
                val arr = JSONArray(categoriesJson)
                return buildSet {
                    for (i in 0 until arr.length()) {
                        val name = arr.optString(i, "")
                        if (name.isNotBlank()) add(name)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse categories_json; falling back to legacy CSV", e)
            }
        }
        val categoriesStr = json.optString("categories", "")
        return if (categoriesStr.isBlank()) emptySet() else categoriesStr.split(",").filter { it.isNotBlank() }.toSet()
    }

    private fun startTrackerSafely(ctx: Context, intent: Intent, foreground: Boolean) {
        try {
            if (foreground) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to dispatch TrackerService action=${intent.action} foreground=$foreground", e)
            if (foreground) {
                try {
                    ctx.startService(intent)
                } catch (fallbackErr: Exception) {
                    Log.w(TAG, "Fallback startService also failed for action=${intent.action}", fallbackErr)
                }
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
                    withContext(NonCancellable) {
                        val categoriesStr = json.optString("categories", "")
                        val categoryDisplays = json.optString("category_displays", "")
                        val note = json.optString("note", "")
                        val timerMinutes = json.optString("timer_minutes", "")
                        val goalId = json.optLong("goal_id", 0L).takeIf { it > 0L }
                        val planItemId = json.optLong("plan_item_id", 0L).takeIf { it > 0L }

                        val rawCategories = parseCategoriesFromPayload(json)
                        val validCategories = rawCategories.filter { name ->
                            val cat = repository.getCategoryByName(name)
                            cat == null || cat.entryType == "DURATION" || cat.entryType == "BOTH"
                        }.toSet()
                        if (validCategories.isEmpty()) {
                            Log.w(TAG, "Ignoring START with no duration-compatible categories: $rawCategories")
                            return@withContext
                        }

                        val timerSec = (timerMinutes.toLongOrNull() ?: 0L).coerceIn(0L, MAX_TIMER_MINUTES).toInt() * 60
                        val now = System.currentTimeMillis()
                        val joinedCsv = validCategories.joinToString(",")
                        val categoriesJson = JSONArray().apply { validCategories.forEach { put(it) } }.toString()

                        val state = ActiveTimerState(
                            status = ActiveTimerState.STATUS_RUNNING,
                            accumulatedSeconds = 0L,
                            resumedAtEpochMs = now,
                            startedWallClock = now,
                            targetSeconds = timerSec,
                            categories = validCategories,
                            categoryDisplays = categoryDisplays,
                            goalId = goalId,
                            planItemId = planItemId,
                            note = note
                        )
                        prefsRepo.saveActiveTimer(state)

                        val serviceIntent = Intent(ctx, TrackerService::class.java).apply {
                            action = TrackerService.ACTION_START
                            putExtra(TrackerService.EXTRA_NOTE, note)
                            putExtra(TrackerService.EXTRA_CATEGORIES, if (categoriesStr.isNotBlank() && validCategories == rawCategories) categoriesStr else joinedCsv)
                            putExtra(TrackerService.EXTRA_CATEGORIES_JSON, categoriesJson)
                            putExtra(TrackerService.EXTRA_CATEGORY_DISPLAYS, categoryDisplays)
                            putExtra(TrackerService.EXTRA_TARGET_SEC, timerSec)
                            putExtra(TrackerService.EXTRA_ACCUMULATED_SEC, 0L)
                            putExtra(TrackerService.EXTRA_RESUMED_AT_EPOCH, now)
                            putExtra(TrackerService.EXTRA_STARTED_WALL_CLOCK, now)
                            putExtra(TrackerService.EXTRA_STATUS, state.status)
                        }
                        startTrackerSafely(ctx, serviceIntent, foreground = true)
                        WearDataManager.syncTrackingState(ctx, state)
                        syncManager.refreshWidgets()
                    }
                }
            }

            "PAUSE" -> {
                serviceScope.launch {
                    withContext(NonCancellable) {
                        val state = prefsRepo.getActiveTimerOnce()
                        if (!state.isRunning) return@withContext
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
                        startTrackerSafely(ctx, intent, foreground = false)
                        WearDataManager.syncTrackingState(ctx, paused)
                        syncManager.refreshWidgets()
                    }
                }
            }

            "RESUME" -> {
                serviceScope.launch {
                    withContext(NonCancellable) {
                        val state = prefsRepo.getActiveTimerOnce()
                        if (!state.isPaused) return@withContext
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
                        startTrackerSafely(ctx, intent, foreground = true)
                        WearDataManager.syncTrackingState(ctx, resumed)
                        syncManager.refreshWidgets()
                    }
                }
            }

            "STOP" -> {
                serviceScope.launch {
                    withContext(NonCancellable) {
                        val state = prefsRepo.getActiveTimerOnce()
                        if (!state.isActive) return@withContext

                        val now = System.currentTimeMillis()
                        val elapsedSeconds = state.currentElapsedSeconds(now).coerceAtLeast(0L)
                        val startWallClock = if (state.startedWallClock > 0L) state.startedWallClock else (now - elapsedSeconds * 1000L)
                        val endWallClock = maxOf(now, startWallClock)

                        var firstInsertedId: Long? = null
                        if (elapsedSeconds > 0L && state.categories.isNotEmpty()) {
                            val userPrefs = prefsRepo.getPreferencesOnce()
                            val dayRange = Repository.getDayRange(startWallClock)
                            val loc = if (userPrefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(ctx)) {
                                runCatching { LocationHelper.getCurrentLocation(ctx) }.getOrNull()
                            } else null

                            state.categories.forEach { category ->
                                val catInfo = repository.getCategoryByName(category)
                                val displayName = catInfo?.displayName ?: category
                                val tempEntry = Entry(
                                    date = dayRange.first,
                                    category = category,
                                    minutes = (elapsedSeconds / 60L).toInt(),
                                    durationSeconds = elapsedSeconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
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
                                if (firstInsertedId == null) firstInsertedId = insertedId
                            }
                            if (state.planItemId != null && firstInsertedId != null) {
                                planUseCase.markDone(state.planItemId, firstInsertedId!!)
                            }
                        }

                        // Clear active timer only AFTER DB inserts succeed to prevent data loss on process death
                        startTrackerSafely(
                            ctx,
                            Intent(ctx, TrackerService::class.java).apply { action = TrackerService.ACTION_STOP },
                            foreground = false
                        )
                        prefsRepo.clearActiveTimer()
                        WearDataManager.syncTrackingState(ctx, ActiveTimerState())
                        syncTodaySummaryToWear(container)
                        syncManager.refreshWidgets()
                        if (firstInsertedId != null) {
                            syncManager.enqueueCloudSync()
                        }
                    }
                }
            }

            "CANCEL" -> {
                serviceScope.launch {
                    withContext(NonCancellable) {
                        startTrackerSafely(
                            ctx,
                            Intent(ctx, TrackerService::class.java).apply { action = TrackerService.ACTION_STOP },
                            foreground = false
                        )
                        prefsRepo.clearActiveTimer()
                        WearDataManager.syncTrackingState(ctx, ActiveTimerState())
                        syncManager.refreshWidgets()
                    }
                }
            }

            "ADD_ENTRY" -> {
                serviceScope.launch {
                    withContext(NonCancellable) {
                        val category = json.optString("category", "")
                        val requestedType = json.optString("entryType", "DURATION").let {
                            if (it in setOf("DURATION", "COUNT", "EVENT")) it else "DURATION"
                        }
                        val catInfo = repository.getCategoryByName(category)
                        val entryType = if (catInfo != null && catInfo.entryType != "BOTH" && requestedType != catInfo.entryType) {
                            catInfo.entryType
                        } else {
                            requestedType
                        }
                        val minutes = json.optInt("minutes", 0).coerceAtLeast(0)
                        val rawDuration = json.optLong("durationSeconds", minutes.toLong() * 60L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                        val count = json.optInt("count", if (entryType == "COUNT") 1 else 0).coerceAtLeast(0)
                        val note = json.optString("note", "")
                        val goalId = json.optLong("goal_id", 0L).takeIf { it > 0L }

                        val valid = category.isNotBlank() && when (entryType) {
                            "COUNT" -> count > 0
                            "EVENT" -> true
                            else -> rawDuration > 0
                        }
                        if (!valid) return@withContext

                        val userPrefs = prefsRepo.getPreferencesOnce()
                        val now = System.currentTimeMillis()
                        val dayRange = Repository.getDayRange(now)
                        val displayName = catInfo?.displayName ?: category

                        val loc = if (userPrefs.gpsDefaultEnabled && LocationHelper.hasLocationPermission(ctx)) {
                            runCatching { LocationHelper.getCurrentLocation(ctx) }.getOrNull()
                        } else null

                        val entry = Entry(
                            date = dayRange.first,
                            category = category,
                            minutes = if (entryType == "DURATION") rawDuration / 60 else 0,
                            durationSeconds = if (entryType == "DURATION") rawDuration else 0,
                            count = if (entryType == "COUNT") count else 0,
                            entryType = entryType,
                            note = note,
                            goalId = goalId,
                            startTime = if (entryType == "DURATION") now - rawDuration * 1000L else now,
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
    }

    private suspend fun syncTodaySummaryToWear(container: com.planner.tracker.domain.AppContainer) {
        val now = System.currentTimeMillis()
        val (todayStart, todayEnd) = Repository.getDayRange(now)
        val todayEntries = container.repository.getEntriesWithSpilloverOnce(todayStart, todayEnd)
        val totalSeconds = todayEntries.sumOf { entry ->
            if (entry.startTime > 0L && entry.endTime > entry.startTime) {
                val clipStart = maxOf(entry.startTime, todayStart)
                val clipEnd = minOf(entry.endTime, todayEnd)
                if (entry.startTime < todayStart || entry.endTime > todayEnd) {
                    ((clipEnd - clipStart) / 1000L).coerceAtLeast(0L).toInt()
                } else {
                    entry.effectiveDurationSeconds
                }
            } else {
                entry.effectiveDurationSeconds
            }
        }
        val activeGoals = container.repository.getActiveGoalsOnce()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val goalsForToday = activeGoals.filter { goal ->
            val range = container.goalProgressUseCase.resolveRange(goal, now, year, month)
            range.first <= todayEnd && range.second >= todayStart
        }
        val goalPct = if (goalsForToday.isNotEmpty()) {
            val allRanges = goalsForToday.map {
                container.goalProgressUseCase.resolveRange(it, now, year, month)
            }
            val entries = container.repository.getEntriesBetweenOnce(allRanges.minOf { it.first }, allRanges.maxOf { it.second })
            val avg = goalsForToday.map {
                container.goalProgressUseCase.calculateProgress(
                    it, entries, now, year, month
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
