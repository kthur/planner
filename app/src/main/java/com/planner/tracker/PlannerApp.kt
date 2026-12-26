package com.planner.tracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.planner.tracker.data.AppDatabase
import com.planner.tracker.domain.AppContainer
import com.planner.tracker.workers.InactivityCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PlannerApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
    val database: AppDatabase get() = container.database

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        appScope.launch {
            val hasExistingData = try {
                container.database.entryDao().getDistinctDatesOnce().isNotEmpty() ||
                    container.database.goalDao().allForBackup().isNotEmpty()
            } catch (_: Exception) {
                false
            }
            container.preferences.migrateFromLegacyPrefsIfNeeded(hasExistingData)
            val prefs = container.preferences.getPreferencesOnce()
            if (prefs.reminderEnabled) {
                InactivityCheckWorker.scheduleNext(this@PlannerApp, prefs.reminderHour, prefs.reminderMinute)
            } else {
                InactivityCheckWorker.cancel(this@PlannerApp)
            }
        }
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel("tracking_channel", "활동 측정 중", NotificationManager.IMPORTANCE_LOW).apply {
                description = "타이머 진행 상태 알림"
            },
            NotificationChannel("timer_alarm", "타이머 완료 알림", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "설정한 타이머가 끝났을 때 알려줍니다"
            },
            NotificationChannel("inactivity_check", "비활성 및 연속 기록 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "오늘 기록이 없을 때 알려줍니다"
            },
            NotificationChannel("goal_reminder", "목표 페이스 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "목표 달성이 지연될 때 알려줍니다"
            },
            NotificationChannel("fcm_group", "그룹 알림", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "그룹 멤버의 새 기록 및 응원 알림"
            }
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }
}
