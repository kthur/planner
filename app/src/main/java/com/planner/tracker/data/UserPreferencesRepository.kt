package com.planner.tracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

data class UserPreferences(
    val themeMode: String = "DARK", // SYSTEM, LIGHT, DARK
    val dynamicColorEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val gpsDefaultEnabled: Boolean = true,
    val shareLocationEnabled: Boolean = true,
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val streakProtectionEnabled: Boolean = true,
    val defaultCalendarId: Long? = null,
    val lastSyncedAt: Long = 0L,
    val lastGoalNotifiedKey: String = "",
    val lastInactivityNotifiedKey: String = ""
)

data class ActiveTimerState(
    val status: String = STATUS_IDLE, // IDLE, RUNNING, PAUSED
    val accumulatedSeconds: Long = 0L,
    val resumedAtEpochMs: Long = 0L,
    val startedWallClock: Long = 0L,
    val targetSeconds: Int = 0,
    val categories: Set<String> = emptySet(),
    val categoryDisplays: String = "",
    val goalId: Long? = null,
    val planItemId: Long? = null,
    val note: String = "",
    val photoUri: String? = null
) {
    val isActive: Boolean get() = status == STATUS_RUNNING || status == STATUS_PAUSED
    val isRunning: Boolean get() = status == STATUS_RUNNING
    val isPaused: Boolean get() = status == STATUS_PAUSED

    fun currentElapsedSeconds(nowEpochMs: Long = System.currentTimeMillis()): Long {
        return when (status) {
            STATUS_RUNNING -> {
                val delta = if (resumedAtEpochMs > 0L) ((nowEpochMs - resumedAtEpochMs) / 1000L).coerceAtLeast(0L) else 0L
                val raw = accumulatedSeconds + delta
                if (targetSeconds > 0) raw.coerceAtMost(targetSeconds.toLong()) else raw
            }
            STATUS_PAUSED -> {
                if (targetSeconds > 0) accumulatedSeconds.coerceAtMost(targetSeconds.toLong()) else accumulatedSeconds
            }
            else -> 0L
        }
    }

    companion object {
        const val STATUS_IDLE = "IDLE"
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_PAUSED = "PAUSED"
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val MIGRATED_V1 = booleanPreferencesKey("prefs_migrated_v1")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GPS_DEFAULT_ENABLED = booleanPreferencesKey("gps_default_enabled")
        val SHARE_LOCATION_ENABLED = booleanPreferencesKey("share_location_enabled")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val STREAK_PROTECTION_ENABLED = booleanPreferencesKey("streak_protection_enabled")
        val DEFAULT_CALENDAR_ID = longPreferencesKey("default_calendar_id")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val LAST_GOAL_NOTIFIED_KEY = stringPreferencesKey("last_goal_notified_key")
        val LAST_INACTIVITY_NOTIFIED_KEY = stringPreferencesKey("last_inactivity_notified_key")

        // ActiveTimerState keys
        val TIMER_STATUS = stringPreferencesKey("timer_status")
        val TIMER_ACCUMULATED_SEC = longPreferencesKey("timer_accumulated_sec")
        val TIMER_RESUMED_AT_EPOCH = longPreferencesKey("timer_resumed_at_epoch_ms")
        val TIMER_STARTED_WALL = longPreferencesKey("timer_started_wall_clock")
        val TIMER_TARGET_SEC = intPreferencesKey("timer_target_sec")
        val TIMER_CATEGORIES = stringPreferencesKey("timer_categories")
        val TIMER_CATEGORY_DISPLAYS = stringPreferencesKey("timer_category_displays")
        val TIMER_GOAL_ID = longPreferencesKey("timer_goal_id")
        val TIMER_PLAN_ITEM_ID = longPreferencesKey("timer_plan_item_id")
        val TIMER_NOTE = stringPreferencesKey("timer_note")
        val TIMER_PHOTO_URI = stringPreferencesKey("timer_photo_uri")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPrefsDataStore.data.map { p ->
        UserPreferences(
            themeMode = p[Keys.THEME_MODE] ?: "DARK",
            dynamicColorEnabled = p[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            gpsDefaultEnabled = p[Keys.GPS_DEFAULT_ENABLED] ?: true,
            shareLocationEnabled = p[Keys.SHARE_LOCATION_ENABLED] ?: true,
            reminderEnabled = p[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = p[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = p[Keys.REMINDER_MINUTE] ?: 0,
            streakProtectionEnabled = p[Keys.STREAK_PROTECTION_ENABLED] ?: true,
            defaultCalendarId = p[Keys.DEFAULT_CALENDAR_ID]?.takeIf { it > 0L },
            lastSyncedAt = p[Keys.LAST_SYNCED_AT] ?: 0L,
            lastGoalNotifiedKey = p[Keys.LAST_GOAL_NOTIFIED_KEY] ?: "",
            lastInactivityNotifiedKey = p[Keys.LAST_INACTIVITY_NOTIFIED_KEY] ?: ""
        )
    }

    val activeTimerFlow: Flow<ActiveTimerState> = context.userPrefsDataStore.data.map { p ->
        val catStr = p[Keys.TIMER_CATEGORIES].orEmpty()
        ActiveTimerState(
            status = p[Keys.TIMER_STATUS] ?: ActiveTimerState.STATUS_IDLE,
            accumulatedSeconds = p[Keys.TIMER_ACCUMULATED_SEC] ?: 0L,
            resumedAtEpochMs = p[Keys.TIMER_RESUMED_AT_EPOCH] ?: 0L,
            startedWallClock = p[Keys.TIMER_STARTED_WALL] ?: 0L,
            targetSeconds = p[Keys.TIMER_TARGET_SEC] ?: 0,
            categories = if (catStr.isBlank()) emptySet() else catStr.split(",").filter { it.isNotBlank() }.toSet(),
            categoryDisplays = p[Keys.TIMER_CATEGORY_DISPLAYS].orEmpty(),
            goalId = p[Keys.TIMER_GOAL_ID]?.takeIf { it > 0L },
            planItemId = p[Keys.TIMER_PLAN_ITEM_ID]?.takeIf { it > 0L },
            note = p[Keys.TIMER_NOTE].orEmpty(),
            photoUri = p[Keys.TIMER_PHOTO_URI]?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun getActiveTimerOnce(): ActiveTimerState = activeTimerFlow.first()

    suspend fun migrateFromLegacyPrefsIfNeeded(hasExistingData: Boolean) {
        val current = context.userPrefsDataStore.data.first()
        if (current[Keys.MIGRATED_V1] == true) return

        val settingsPrefs = context.getSharedPreferences("planner_settings", Context.MODE_PRIVATE)
        val gpsPrefs = context.getSharedPreferences("gps_prefs", Context.MODE_PRIVATE)
        val calendarPrefs = context.getSharedPreferences("calendar_prefs", Context.MODE_PRIVATE)
        val goalReminderPrefs = context.getSharedPreferences("goal_reminder_prefs", Context.MODE_PRIVATE)
        val trackerPrefs = context.getSharedPreferences("tracker_prefs", Context.MODE_PRIVATE)

        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.MIGRATED_V1] = true
            if (settingsPrefs.contains("dark_mode")) {
                prefs[Keys.THEME_MODE] = if (settingsPrefs.getBoolean("dark_mode", true)) "DARK" else "LIGHT"
            }
            if (settingsPrefs.contains("inactivity_reminder_enabled")) {
                prefs[Keys.REMINDER_ENABLED] = settingsPrefs.getBoolean("inactivity_reminder_enabled", true)
            }
            if (settingsPrefs.contains("inactivity_reminder_hour")) {
                prefs[Keys.REMINDER_HOUR] = settingsPrefs.getInt("inactivity_reminder_hour", 20)
            }
            if (gpsPrefs.contains("gps_default_enabled")) {
                prefs[Keys.GPS_DEFAULT_ENABLED] = gpsPrefs.getBoolean("gps_default_enabled", true)
            }
            val savedCalId = calendarPrefs.getLong("calendar_id", -1L)
            if (savedCalId > 0L) {
                prefs[Keys.DEFAULT_CALENDAR_ID] = savedCalId
            }
            val lastGoalKey = goalReminderPrefs.getString("last_notified_key", "").orEmpty()
            if (lastGoalKey.isNotEmpty()) {
                prefs[Keys.LAST_GOAL_NOTIFIED_KEY] = lastGoalKey
            }
            // Existing users who already have entries/goals shouldn't be forced through onboarding
            if (hasExistingData) {
                prefs[Keys.ONBOARDING_COMPLETED] = true
            }
            // Preserve in-flight timer if one was running in legacy tracker_prefs
            if (trackerPrefs.getBoolean("is_tracking", false)) {
                val nowWall = System.currentTimeMillis()
                val startElapsed = trackerPrefs.getLong("start_elapsed", 0L)
                val elapsedMs = if (startElapsed > 0L) (android.os.SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L) else 0L
                prefs[Keys.TIMER_STATUS] = ActiveTimerState.STATUS_RUNNING
                prefs[Keys.TIMER_ACCUMULATED_SEC] = 0L
                prefs[Keys.TIMER_RESUMED_AT_EPOCH] = nowWall - elapsedMs
                prefs[Keys.TIMER_STARTED_WALL] = nowWall - elapsedMs
                prefs[Keys.TIMER_TARGET_SEC] = trackerPrefs.getInt("target_sec", 0)
                prefs[Keys.TIMER_CATEGORIES] = trackerPrefs.getString("categories", "").orEmpty()
                prefs[Keys.TIMER_CATEGORY_DISPLAYS] = trackerPrefs.getString("category_displays", "").orEmpty()
                prefs[Keys.TIMER_NOTE] = trackerPrefs.getString("note", "").orEmpty()
                trackerPrefs.getString("photo_uri", null)?.let { prefs[Keys.TIMER_PHOTO_URI] = it }
            }
        }
    }

    suspend fun setThemeMode(mode: String) {
        val safeMode = if (mode in setOf("SYSTEM", "LIGHT", "DARK")) mode else "DARK"
        context.userPrefsDataStore.edit { it[Keys.THEME_MODE] = safeMode }
        context.getSharedPreferences("planner_settings", Context.MODE_PRIVATE)
            .edit().putString("theme_mode", safeMode).apply()
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGpsDefaultEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.GPS_DEFAULT_ENABLED] = enabled }
        context.getSharedPreferences("gps_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("gps_default_enabled", enabled).apply()
    }

    suspend fun setShareLocationEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.SHARE_LOCATION_ENABLED] = enabled }
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int = 0) {
        context.userPrefsDataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
        context.getSharedPreferences("planner_settings", Context.MODE_PRIVATE).edit()
            .putBoolean("inactivity_reminder_enabled", enabled)
            .putInt("inactivity_reminder_hour", hour.coerceIn(0, 23))
            .putInt("inactivity_reminder_minute", minute.coerceIn(0, 59))
            .apply()
    }

    suspend fun setStreakProtectionEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.STREAK_PROTECTION_ENABLED] = enabled }
    }

    suspend fun setDefaultCalendarId(calendarId: Long?) {
        context.userPrefsDataStore.edit {
            if (calendarId != null && calendarId > 0L) it[Keys.DEFAULT_CALENDAR_ID] = calendarId
            else it.remove(Keys.DEFAULT_CALENDAR_ID)
        }
        context.getSharedPreferences("calendar_prefs", Context.MODE_PRIVATE).edit().apply {
            if (calendarId != null && calendarId > 0L) putLong("calendar_id", calendarId)
            else remove("calendar_id")
        }.apply()
    }

    suspend fun setLastSyncedAt(epochMs: Long) {
        context.userPrefsDataStore.edit { it[Keys.LAST_SYNCED_AT] = epochMs }
    }

    suspend fun setLastGoalNotifiedKey(key: String) {
        context.userPrefsDataStore.edit { it[Keys.LAST_GOAL_NOTIFIED_KEY] = key }
    }

    suspend fun setLastInactivityNotifiedKey(key: String) {
        context.userPrefsDataStore.edit { it[Keys.LAST_INACTIVITY_NOTIFIED_KEY] = key }
    }

    suspend fun saveActiveTimer(state: ActiveTimerState) {
        context.userPrefsDataStore.edit { p ->
            p[Keys.TIMER_STATUS] = state.status
            p[Keys.TIMER_ACCUMULATED_SEC] = state.accumulatedSeconds
            p[Keys.TIMER_RESUMED_AT_EPOCH] = state.resumedAtEpochMs
            p[Keys.TIMER_STARTED_WALL] = state.startedWallClock
            p[Keys.TIMER_TARGET_SEC] = state.targetSeconds
            p[Keys.TIMER_CATEGORIES] = state.categories.joinToString(",")
            p[Keys.TIMER_CATEGORY_DISPLAYS] = state.categoryDisplays
            if (state.goalId != null && state.goalId > 0L) p[Keys.TIMER_GOAL_ID] = state.goalId else p.remove(Keys.TIMER_GOAL_ID)
            if (state.planItemId != null && state.planItemId > 0L) p[Keys.TIMER_PLAN_ITEM_ID] = state.planItemId else p.remove(Keys.TIMER_PLAN_ITEM_ID)
            p[Keys.TIMER_NOTE] = state.note
            if (!state.photoUri.isNullOrBlank()) p[Keys.TIMER_PHOTO_URI] = state.photoUri else p.remove(Keys.TIMER_PHOTO_URI)
        }
    }

    suspend fun clearActiveTimer() = saveActiveTimer(ActiveTimerState())
}
