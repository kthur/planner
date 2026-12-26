package com.planner.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.planner.tracker.MainActivity
import com.planner.tracker.PlannerApp
import com.planner.tracker.R
import com.planner.tracker.data.Repository
import com.planner.tracker.viewmodel.Streaks
import com.planner.tracker.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class GoalWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_DATE_CHANGED || intent.action == Intent.ACTION_TIME_CHANGED) {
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
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlannerApp
                val repository = app.container.repository
                val goalUseCase = app.container.goalProgressUseCase
                val timerState = app.container.preferences.getActiveTimerOnce()

                val now = System.currentTimeMillis()
                val cal = Calendar.getInstance().apply { timeInMillis = now }
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH) + 1

                val todayRange = Repository.getDayRange(now)
                val monthRange = Repository.getMonthRange(year, month)

                val todayEntries = repository.getEntriesBetweenOnce(todayRange.first, todayRange.second)
                val monthEntries = repository.getEntriesBetweenOnce(monthRange.first, monthRange.second)
                val todaySeconds = todayEntries.sumOf { it.effectiveDurationSeconds }
                val monthSeconds = monthEntries.sumOf { it.effectiveDurationSeconds }
                val streak = Streaks.calculate(repository.getDistinctDatesOnce()).current

                val activeGoals = repository.getActiveGoalsOnce()
                val topGoalInfo = if (activeGoals.isNotEmpty()) {
                    val ranges = activeGoals.map { goalUseCase.resolveRange(it, now, year, month) }
                    val entriesForGoals = repository.getEntriesBetweenOnce(
                        ranges.minOf { it.first },
                        ranges.maxOf { it.second }
                    )
                    val top = activeGoals.first()
                    val progress = goalUseCase.calculateProgress(top, entriesForGoals, now, year, month)
                    val pct = (progress.progressRatio * 100).toInt().coerceIn(0, 100)
                    val label = top.displayTitle.ifBlank { top.category }
                    Triple("목표: $label ($pct%)", pct, true)
                } else {
                    Triple("진행 중인 목표 없음", 0, false)
                }

                val timerText = when {
                    timerState.isRunning -> {
                        val elapsed = TimeUtils.formatTimerClock(timerState.currentElapsedSeconds(now))
                        val cat = timerState.categoryDisplays.ifBlank { "활동" }
                        "▶ $cat 측정 중 ($elapsed)"
                    }
                    timerState.isPaused -> {
                        val elapsed = TimeUtils.formatTimerClock(timerState.currentElapsedSeconds(now))
                        val cat = timerState.categoryDisplays.ifBlank { "활동" }
                        "⏸ $cat 일시정지 ($elapsed)"
                    }
                    else -> ""
                }

                for (appWidgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.goal_widget_layout)
                    views.setTextViewText(R.id.widget_title, "Planner")
                    views.setTextViewText(R.id.widget_streak, if (streak > 0) "🔥 ${streak}일" else "")
                    if (timerText.isNotEmpty()) {
                        views.setViewVisibility(R.id.widget_timer_status, View.VISIBLE)
                        views.setTextViewText(R.id.widget_timer_status, timerText)
                    } else {
                        views.setViewVisibility(R.id.widget_timer_status, View.GONE)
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
                        R.id.widget_title,
                        deepLinkPendingIntent(context, 100, "planner://today")
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_timer,
                        deepLinkPendingIntent(context, 101, "planner://timer")
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_record,
                        deepLinkPendingIntent(context, 102, "planner://record?mode=manual")
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_goals,
                        deepLinkPendingIntent(context, 103, "planner://goals")
                    )

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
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
