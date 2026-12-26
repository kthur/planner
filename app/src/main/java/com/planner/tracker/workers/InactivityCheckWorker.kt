package com.planner.tracker.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.planner.tracker.MainActivity
import com.planner.tracker.PlannerApp
import com.planner.tracker.R
import com.planner.tracker.data.Repository
import com.planner.tracker.viewmodel.Streaks
import com.planner.tracker.domain.PaceStatus
import com.planner.tracker.domain.TimeUtils
import java.util.Calendar
import java.util.concurrent.TimeUnit

class InactivityCheckWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val WORK_NAME = "daily_reminder_exact"
        private const val LEGACY_WORK_NAME = "inactivity_check"
        private const val CHANNEL_INACTIVITY = "inactivity_check"
        private const val CHANNEL_GOAL = "goal_reminder"

        fun scheduleNext(context: Context, hour: Int, minute: Int = 0) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(LEGACY_WORK_NAME)
            val delayMs = TimeUtils.nextDayDelayMs(hour, minute)
            val request = OneTimeWorkRequestBuilder<InactivityCheckWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(LEGACY_WORK_NAME)
            wm.cancelUniqueWork(WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        val app = context.applicationContext as PlannerApp
        val prefsRepo = app.container.preferences
        val prefs = prefsRepo.getPreferencesOnce()
        if (!prefs.reminderEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val todayKey = TimeUtils.periodKeyFor("DAILY", now)
        val repository = app.container.repository
        val (todayStart, todayEnd) = Repository.getDayRange(now)
        val todayEntries = repository.getEntriesBetweenOnce(todayStart, todayEnd)

        // 1. Streak protection / daily inactivity reminder
        if (todayEntries.isEmpty() && prefs.lastInactivityNotifiedKey != todayKey) {
            val streakResult = Streaks.calculate(repository.getDistinctDatesOnce())
            if (prefs.streakProtectionEnabled && streakResult.current > 0) {
                sendNotification(
                    channelId = CHANNEL_INACTIVITY,
                    channelName = "비활성 및 연속 기록 알림",
                    notifId = 2001,
                    title = "🔥 ${streakResult.current}일 연속 기록이 끊길 위기예요",
                    body = "오늘 1분만 투자해서 연속 기록을 지켜보세요!",
                    deepLink = "planner://record?mode=manual"
                )
            } else {
                sendNotification(
                    channelId = CHANNEL_INACTIVITY,
                    channelName = "비활성 및 연속 기록 알림",
                    notifId = 2001,
                    title = "오늘 기록이 없어요 📝",
                    body = "잠깐 시간을 내서 오늘 활동을 기록해볼까요?",
                    deepLink = "planner://record?mode=manual"
                )
            }
            prefsRepo.setLastInactivityNotifiedKey(todayKey)
        }

        // 2. Goal pace nudge (deduplicated per day)
        if (prefs.lastGoalNotifiedKey != todayKey) {
            val activeGoals = repository.getActiveGoalsOnce()
            if (activeGoals.isNotEmpty()) {
                val cal = Calendar.getInstance().apply { timeInMillis = now }
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH) + 1
                val useCase = app.container.goalProgressUseCase
                val ranges = activeGoals.map { useCase.resolveRange(it, now, year, month) }
                val minStart = ranges.minOf { it.first }
                val maxEnd = ranges.maxOf { it.second }
                val entries = repository.getEntriesBetweenOnce(minStart, maxEnd)
                val behindGoal = activeGoals.firstOrNull { goal ->
                    val progress = useCase.calculateProgress(goal, entries, now, year, month)
                    !progress.isAchieved && (
                        progress.paceStatus == PaceStatus.BEHIND ||
                            (goal.periodType == "DAILY" && progress.paceStatus == PaceStatus.NOT_STARTED)
                        )
                }
                if (behindGoal != null) {
                    val progress = useCase.calculateProgress(behindGoal, entries, now, year, month)
                    val titleText = behindGoal.displayTitle.ifBlank { behindGoal.category }
                    sendNotification(
                        channelId = CHANNEL_GOAL,
                        channelName = "목표 페이스 알림",
                        notifId = 2002,
                        title = "목표 점검: $titleText",
                        body = progress.paceMessage,
                        deepLink = "planner://goal/${behindGoal.id}"
                    )
                    prefsRepo.setLastGoalNotifiedKey(todayKey)
                }
            }
        }

        // Reschedule next day's exact-time check
        scheduleNext(context, prefs.reminderHour, prefs.reminderMinute)
        return Result.success()
    }

    private fun sendNotification(
        channelId: String,
        channelName: String,
        notifId: Int,
        title: String,
        body: String,
        deepLink: String
    ) {
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
        notifManager.createNotificationChannel(channel)

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notifManager.notify(notifId, notification)
    }
}
