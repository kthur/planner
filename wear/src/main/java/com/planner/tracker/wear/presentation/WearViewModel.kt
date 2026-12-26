package com.planner.tracker.wear.presentation

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WearCategory(
    val name: String,
    val displayName: String,
    val colorHex: String,
    val entryType: String
)

class WearViewModel(application: Application) : AndroidViewModel(application), DataClient.OnDataChangedListener {
    companion object {
        private const val TAG = "WearViewModel"
        const val STATUS_IDLE = "IDLE"
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_PAUSED = "PAUSED"
    }

    private val _categories = MutableStateFlow<List<WearCategory>>(emptyList())
    val categories: StateFlow<List<WearCategory>> = _categories

    private val _timerStatus = MutableStateFlow(STATUS_IDLE)
    val timerStatus: StateFlow<String> = _timerStatus

    private val _accumulatedSeconds = MutableStateFlow(0L)
    val accumulatedSeconds: StateFlow<Long> = _accumulatedSeconds

    private val _resumedAtEpochMs = MutableStateFlow(0L)
    val resumedAtEpochMs: StateFlow<Long> = _resumedAtEpochMs

    private val _targetSec = MutableStateFlow(0)
    val targetSec: StateFlow<Int> = _targetSec

    private val _note = MutableStateFlow("")
    val note: StateFlow<String> = _note

    private val _activeCategories = MutableStateFlow<Set<String>>(emptySet())
    val activeCategories: StateFlow<Set<String>> = _activeCategories

    private val _categoryDisplays = MutableStateFlow("")
    val categoryDisplays: StateFlow<String> = _categoryDisplays

    private val _todaySeconds = MutableStateFlow(0)
    val todaySeconds: StateFlow<Int> = _todaySeconds

    private val _goalPercent = MutableStateFlow(0)
    val goalPercent: StateFlow<Int> = _goalPercent

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak

    private val _selectedCategory = MutableStateFlow<WearCategory?>(null)
    val selectedCategory: StateFlow<WearCategory?> = _selectedCategory

    fun selectCategory(category: WearCategory) {
        _selectedCategory.value = category
    }

    init {
        Wearable.getDataClient(application).addListener(this)
        loadInitialState()
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    private fun parseActiveCategories(dataMap: DataMap): Set<String> {
        val jsonStr = dataMap.getString("categories_json", "")
        if (jsonStr.isNotBlank()) {
            try {
                val arr = JSONArray(jsonStr)
                return buildSet {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i, "")
                        if (item.isNotBlank()) add(item)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse categories_json; falling back to legacy CSV", e)
            }
        }
        val catStr = dataMap.getString("categories", "")
        return if (catStr.isBlank()) emptySet() else catStr.split(",").filter { it.isNotBlank() }.toSet()
    }

    private fun applyTrackingState(dataMap: DataMap) {
        val legacyTracking = dataMap.getBoolean("is_tracking", false)
        val rawStatus = dataMap.getString("timer_status", "")
        val status = when {
            rawStatus == STATUS_RUNNING || rawStatus == STATUS_PAUSED || rawStatus == STATUS_IDLE -> rawStatus
            legacyTracking -> STATUS_RUNNING
            else -> STATUS_IDLE
        }
        val acc = dataMap.getLong("accumulated_seconds", 0L)
        val resumedEpoch = dataMap.getLong("resumed_at_epoch_ms", 0L)
        val fallbackEpoch = if (resumedEpoch == 0L && status == STATUS_RUNNING) {
            dataMap.getLong("started_wall_clock", 0L)
        } else resumedEpoch

        _timerStatus.value = status
        _accumulatedSeconds.value = acc
        _resumedAtEpochMs.value = fallbackEpoch
        _targetSec.value = dataMap.getInt("target_sec", 0)
        _note.value = dataMap.getString("note", "")
        _activeCategories.value = parseActiveCategories(dataMap)
        _categoryDisplays.value = dataMap.getString("category_displays", "")
    }

    private fun applyTodaySummary(dataMap: DataMap) {
        val remoteDayKey = dataMap.getString("day_key", "")
        if (remoteDayKey.isNotEmpty() && remoteDayKey != todayKey()) {
            _todaySeconds.value = 0
            _goalPercent.value = 0
            _currentStreak.value = dataMap.getInt("current_streak", 0)
            return
        }
        val secs = dataMap.getInt("total_seconds", dataMap.getInt("total_minutes", 0) * 60)
        _todaySeconds.value = secs.coerceAtLeast(0)
        _goalPercent.value = dataMap.getInt("goal_percent", 0).coerceIn(0, 100)
        _currentStreak.value = dataMap.getInt("current_streak", 0).coerceAtLeast(0)
    }

    private fun loadInitialState() {
        val dataClient = Wearable.getDataClient(getApplication<Application>())

        dataClient.getDataItem(Uri.Builder().scheme("wear").path("/tracking_state").build())
            .addOnSuccessListener { item ->
                if (item != null) applyTrackingState(DataMapItem.fromDataItem(item).dataMap)
            }
            .addOnFailureListener { e -> Log.w(TAG, "Failed to load /tracking_state", e) }

        dataClient.getDataItem(Uri.Builder().scheme("wear").path("/categories").build())
            .addOnSuccessListener { item ->
                if (item != null) {
                    val json = DataMapItem.fromDataItem(item).dataMap.getString("json", "[]")
                    _categories.value = parseCategories(json)
                }
            }
            .addOnFailureListener { e -> Log.w(TAG, "Failed to load /categories", e) }

        dataClient.getDataItem(Uri.Builder().scheme("wear").path("/today_total_minutes").build())
            .addOnSuccessListener { item ->
                if (item != null) applyTodaySummary(DataMapItem.fromDataItem(item).dataMap)
            }
            .addOnFailureListener { e -> Log.w(TAG, "Failed to load /today_total_minutes", e) }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val item = event.dataItem
                when (item.uri.path) {
                    "/tracking_state" -> applyTrackingState(DataMapItem.fromDataItem(item).dataMap)
                    "/categories" -> {
                        val json = DataMapItem.fromDataItem(item).dataMap.getString("json", "[]")
                        _categories.value = parseCategories(json)
                    }
                    "/today_total_minutes" -> applyTodaySummary(DataMapItem.fromDataItem(item).dataMap)
                }
            }
        }
    }

    private fun parseCategories(jsonStr: String): List<WearCategory> {
        val list = mutableListOf<WearCategory>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val displayName = obj.optString("displayName", name).ifBlank { name }
                val colorHex = obj.optString("colorHex", "FFFFFF").ifBlank { "FFFFFF" }
                val entryType = obj.optString("entryType", "DURATION").ifBlank { "DURATION" }
                list.add(
                    WearCategory(
                        name = name,
                        displayName = displayName,
                        colorHex = colorHex,
                        entryType = entryType
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse categories JSON", e)
        }
        return list
    }

    fun startTracking(categories: Set<String>, categoryDisplays: String, note: String, timerMinutes: String) {
        val categoriesJson = JSONArray().apply { categories.forEach { put(it) } }
        sendCommand(JSONObject().apply {
            put("command", "START")
            put("categories", categories.joinToString(","))
            put("categories_json", categoriesJson.toString())
            put("category_displays", categoryDisplays)
            put("note", note)
            put("timer_minutes", timerMinutes)
        })
    }

    fun pauseTracking() {
        sendCommand(JSONObject().apply { put("command", "PAUSE") })
    }

    fun resumeTracking() {
        sendCommand(JSONObject().apply { put("command", "RESUME") })
    }

    fun stopTracking() {
        sendCommand(JSONObject().apply { put("command", "STOP") })
    }

    fun cancelTracking() {
        sendCommand(JSONObject().apply { put("command", "CANCEL") })
    }

    fun quickLog(category: String, minutes: Int, note: String = "") {
        sendCommand(JSONObject().apply {
            put("command", "ADD_ENTRY")
            put("entryType", "DURATION")
            put("category", category)
            put("minutes", minutes)
            put("durationSeconds", minutes * 60)
            put("note", note)
        })
    }

    fun quickLogCount(category: String, count: Int, note: String = "") {
        sendCommand(JSONObject().apply {
            put("command", "ADD_ENTRY")
            put("entryType", "COUNT")
            put("category", category)
            put("count", count.coerceAtLeast(1))
            put("note", note)
        })
    }

    fun quickLogEvent(category: String, note: String = "") {
        sendCommand(JSONObject().apply {
            put("command", "ADD_ENTRY")
            put("entryType", "EVENT")
            put("category", category)
            put("note", note)
        })
    }

    private fun sendCommand(payload: JSONObject) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nodes = Tasks.await(Wearable.getNodeClient(getApplication<Application>()).connectedNodes)
                if (nodes.isEmpty()) {
                    Log.w(TAG, "No connected phone node for command=${payload.optString("command")}")
                    return@launch
                }
                val bytes = payload.toString().toByteArray(Charsets.UTF_8)
                for (node in nodes) {
                    Wearable.getMessageClient(getApplication<Application>())
                        .sendMessage(node.id, "/tracking/command", bytes)
                        .addOnFailureListener { e ->
                            Log.e(TAG, "Failed sending command to node ${node.id}", e)
                        }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in sendCommand", e)
            }
        }
    }

    override fun onCleared() {
        Wearable.getDataClient(getApplication<Application>()).removeListener(this)
        super.onCleared()
    }
}
