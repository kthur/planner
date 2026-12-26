package com.planner.tracker.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

object WearDataManager {
    private const val TAG = "WearDataManager"
    private const val SYNC_TIMEOUT_MS = 5_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    fun syncCategories(context: Context, categories: List<CategoryEntity>) {
        val appContext = context.applicationContext
        val activeList = categories.filter { !it.isArchived }
        scope.launch {
            syncMutex.withLock {
                try {
                    val jsonArray = JSONArray()
                    activeList.forEach { category ->
                        val obj = JSONObject().apply {
                            put("name", category.name)
                            put("displayName", category.displayName)
                            put("colorHex", category.colorHex)
                            put("entryType", category.entryType)
                            put("sortOrder", category.sortOrder)
                        }
                        jsonArray.put(obj)
                    }

                    val request = PutDataMapRequest.create("/categories").apply {
                        dataMap.putString("json", jsonArray.toString())
                        dataMap.putLong("timestamp", System.currentTimeMillis())
                    }

                    val result = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                        Wearable.getDataClient(appContext).putDataItem(request.asPutDataRequest().setUrgent()).await()
                    }
                    if (result != null) {
                        Log.d(TAG, "Synced active categories: ${jsonArray.length()} items")
                    } else {
                        Log.w(TAG, "Timed out syncing categories to wear")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing categories to wear", e)
                }
            }
        }
    }

    /**
     * Sync tracking state using Wall-Clock Epoch (`resumed_at_epoch_ms` + `accumulated_seconds` + `status`)
     * to eliminate phone-watch boot clock skew, while keeping legacy keys for older Watch builds.
     */
    fun syncTrackingState(context: Context, state: ActiveTimerState) {
        val appContext = context.applicationContext
        scope.launch {
            syncMutex.withLock {
                try {
                    val categoriesJson = JSONArray().apply {
                        state.categories.forEach { put(it) }
                    }
                    val request = PutDataMapRequest.create("/tracking_state").apply {
                        dataMap.putBoolean("is_tracking", state.isActive)
                        dataMap.putString("timer_status", state.status)
                        dataMap.putLong("accumulated_seconds", state.accumulatedSeconds)
                        dataMap.putLong("resumed_at_epoch_ms", state.resumedAtEpochMs)
                        dataMap.putLong("started_wall_clock", state.startedWallClock)
                        dataMap.putInt("target_sec", state.targetSeconds)
                        dataMap.putString("note", state.note)
                        dataMap.putString("categories", state.categories.joinToString(","))
                        dataMap.putString("categories_json", categoriesJson.toString())
                        dataMap.putString("category_displays", state.categoryDisplays)
                        dataMap.putString("photo_uri", state.photoUri ?: "")
                        dataMap.putLong("goal_id", state.goalId ?: 0L)
                        dataMap.putLong("plan_item_id", state.planItemId ?: 0L)
                        dataMap.putLong("timestamp", System.currentTimeMillis())
                    }

                    val result = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                        Wearable.getDataClient(appContext).putDataItem(request.asPutDataRequest().setUrgent()).await()
                    }
                    if (result != null) {
                        Log.d(TAG, "Synced tracking state: status=${state.status}")
                    } else {
                        Log.w(TAG, "Timed out syncing tracking state to wear")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing tracking state to wear", e)
                }
            }
        }
    }

    fun syncTodaySummary(
        context: Context,
        totalSeconds: Int,
        goalPercent: Int = 0,
        currentStreak: Int = 0,
        dayKey: String = ""
    ) {
        val appContext = context.applicationContext
        scope.launch {
            syncMutex.withLock {
                try {
                    val request = PutDataMapRequest.create("/today_total_minutes").apply {
                        dataMap.putInt("total_minutes", totalSeconds / 60)
                        dataMap.putInt("total_seconds", totalSeconds)
                        dataMap.putInt("goal_percent", goalPercent.coerceIn(0, 100))
                        dataMap.putInt("current_streak", currentStreak.coerceAtLeast(0))
                        dataMap.putString("day_key", dayKey)
                        dataMap.putLong("timestamp", System.currentTimeMillis())
                    }
                    val result = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                        Wearable.getDataClient(appContext).putDataItem(request.asPutDataRequest().setUrgent()).await()
                    }
                    if (result != null) {
                        Log.d(TAG, "Synced today summary: ${totalSeconds}s, goal=$goalPercent%, streak=$currentStreak")
                    } else {
                        Log.w(TAG, "Timed out syncing today summary to wear")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Error syncing today summary to wear", e)
                }
            }
        }
    }

    fun syncTodayTotalMinutes(context: Context, totalMinutes: Int) {
        syncTodaySummary(context, totalMinutes * 60)
    }
}
