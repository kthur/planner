package com.planner.tracker.domain

import android.content.Context
import com.planner.tracker.data.AppDatabase
import com.planner.tracker.data.Repository
import com.planner.tracker.data.UserPreferencesRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val repository: Repository by lazy {
        Repository(
            entryDao = database.entryDao(),
            goalDao = database.goalDao(),
            categoryDao = database.categoryDao(),
            planItemDao = database.planItemDao(),
            reflectionDao = database.reflectionDao(),
            templateDao = database.templateDao()
        )
    }
    val goalProgressUseCase: GoalProgressUseCase by lazy { GoalProgressUseCase() }
    val planUseCase: PlanUseCase by lazy { PlanUseCase(database.planItemDao(), database.entryDao()) }
    val insightsUseCase: InsightsUseCase by lazy { InsightsUseCase(database.reflectionDao()) }
    val trackingManager: TrackingManager by lazy { TrackingManager(appContext, preferences) }
    val syncManager: SyncManager by lazy { SyncManager(appContext, database, preferences, goalProgressUseCase) }
}
