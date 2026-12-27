package com.planner.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.planner.tracker.MainActivity
import com.planner.tracker.PlannerApp
import com.planner.tracker.R
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.viewmodel.Streaks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar

class GoalWidgetProvider : AppWidgetProvider() {
    companion object {
        private const val TAG = "GoalWidgetProvider"
        private const val UPDATE_TIMEOUT_MS = 8_000L
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GoalWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                onUpdate(context, mgr, ids)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                    val app = appContext as PlannerApp
                    val repository = app.container.repository
                    val goalUseCase = app.container.goalProgressUseCase
                    val timerState = app.container.preferences.getActiveTimerOnce()

                    val now = System.currentTimeMillis()
                    val cal = Calendar.getInstance().apply { timeInMillis = now }
                    val year = cal.get(Calendar.YEAR)
                    val month = cal.get(Calendar.MONTH) + 1

                    val todayRange = Repository.getDayRange(now)
                    val monthRange = Repository.getMonthRange(year, month)

                    val todayEntries = repository.getEntriesWithSpilloverOnce(todayRange.first, todayRange.second)
                    val monthEntries = repository.getEntriesBetweenOnce(monthRange.first, monthRange.second)
                    val todaySeconds = todayEntries.sumOf { entry ->
                        if (entry.startTime > 0L && entry.endTime > entry.startTime &&
                            (entry.startTime < todayRange.first || entry.endTime > todayRange.second)
                        ) {
                            val cs = maxOf(entry.startTime, todayRange.first)
                            val ce = minOf(entry.endTime, todayRange.second)
                            ((ce - cs) / 1000L).coerceAtLeast(0L).toInt()
                        } else {
                            entry.effectiveDurationSeconds
                        }
                    }
                    val monthSeconds = monthEntries.sumOf { it.effectiveDurationSeconds }
                    val streak = Streaks.calculate(repository.getDistinctDatesOnce()).current

                    val activeGoals = repository.getActiveGoalsOnce()
                    val topGoalInfo = if (activeGoals.isNotEmpty()) {
                        val top = activeGoals.first()
                        val topRange = goalUseCase.resolveRange(top, now, year, month)
                        val entriesForTop = repository.getEntriesBetweenOnce(topRange.first, topRange.second)
                        val progress = goalUseCase.calculateProgress(top, entriesForTop, now, year, month)
                        val pct = (progress.progressRatio * 100).toInt().coerceIn(0, 100)
                        val catDisplay = repository.getCategoryByName(top.category)?.displayName ?: top.category
                        val label = top.displayTitle.ifBlank { catDisplay }
                        Triple("$label ($pct%)", pct, true)
                    } else {
                        Triple("진행 중인 목표 없음", 0, false)
                    }

                    val elapsedMs = timerState.currentElapsedSeconds(now) * 1000L
                    val chronometerBase = SystemClock.elapsedRealtime() - elapsedMs

                    for (appWidgetId in appWidgetIds) {
                        val views = RemoteViews(appContext.packageName, R.layout.goal_widget_layout)
                        views.setTextViewText(R.id.widget_title, "Planner")

                        if (streak > 0) {
                            views.setViewVisibility(R.id.widget_streak, View.VISIBLE)
                            views.setTextViewText(R.id.widget_streak, "${streak}일 연속")
                        } else {
                            views.setViewVisibility(R.id.widget_streak, View.GONE)
                        }

                        when {
                            timerState.isRunning -> {
                                val cat = timerState.categoryDisplays.ifBlank { "활동" }
                                views.setViewVisibility(R.id.widget_timer_row, View.VISIBLE)
                                views.setTextViewText(R.id.widget_timer_status, "$cat 측정 중")
                                views.setViewVisibility(R.id.widget_timer_chronometer, View.VISIBLE)
                                views.setChronometer(R.id.widget_timer_chronometer, chronometerBase, null, true)
                            }
                            timerState.isPaused -> {
                                val elapsed = TimeUtils.formatTimerClock(timerState.currentElapsedSeconds(now))
                                val cat = timerState.categoryDisplays.ifBlank { "활동" }
                                views.setViewVisibility(R.id.widget_timer_row, View.VISIBLE)
                                views.setTextViewText(R.id.widget_timer_status, "$cat 일시정지 · $elapsed")
                                views.setChronometer(R.id.widget_timer_chronometer, chronometerBase, null, false)
                                views.setViewVisibility(R.id.widget_timer_chronometer, View.GONE)
                            }
                            else -> {
                                views.setChronometer(R.id.widget_timer_chronometer, chronometerBase, null, false)
                                views.setViewVisibility(R.id.widget_timer_row, View.GONE)
                            }
                        }

                        views.setTextViewText(R.id.widget_today, "오늘 ${TimeUtils.formatDurationSeconds(todaySeconds)}")
                        views.setTextViewText(R.id.widget_month_total, "이번 달 ${TimeUtils.formatDurationSeconds(monthSeconds)}")
                        views.setTextViewText(R.id.widget_goal_progress, topGoalInfo.first)
                        views.setProgressBar(R.id.widget_goal_bar, 100, topGoalInfo.second, false)
                        views.setViewVisibility(
                            R.id.widget_goal_bar,
                            if (topGoalInfo.third) View.VISIBLE else View.GONE
                        )

                        views.setOnClickPendingIntent(
                            R.id.widget_root,
                            deepLinkPendingIntent(appContext, 100, "planner://today")
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_timer,
                            deepLinkPendingIntent(appContext, 101, "planner://timer")
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_record,
                            deepLinkPendingIntent(appContext, 102, "planner://record?mode=manual")
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_goals,
                            deepLinkPendingIntent(appContext, 103, "planner://goals")
                        )

                        appWidgetManager.updateAppWidget(appWidgetId, views)
                    }
                } ?: Log.w(TAG, "Widget update timed out after ${UPDATE_TIMEOUT_MS}ms")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update GoalWidget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun deepLinkPendingIntent(context: Context, requestCode: Int, uri: String): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
