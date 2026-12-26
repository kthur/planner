package com.planner.tracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Entry::class, Goal::class, CategoryEntity::class, Template::class, PendingDelete::class, PlanItem::class, Reflection::class],
    version = 16,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun goalDao(): GoalDao
    abstract fun categoryDao(): CategoryDao
    abstract fun templateDao(): TemplateDao
    abstract fun planItemDao(): PlanItemDao
    abstract fun reflectionDao(): ReflectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN startTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE entries ADD COLUMN endTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE goals ADD COLUMN deadline INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN isCompleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS categories (
                        name TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        isDefault INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('HEALTH', '운동', '4CAF50', 1)")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('MIND', '독서', '2196F3', 1)")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('FAMILY', '가족', 'FF9800', 1)")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('LANGUAGE', '외국어', '9C27B0', 1)")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('FINANCE', '재테크', 'F44336', 1)")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault) VALUES ('TECHNOLOGY', '기술', '00BCD4', 1)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN entryType TEXT NOT NULL DEFAULT 'DURATION'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN count INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN entryType TEXT NOT NULL DEFAULT 'DURATION'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN calendarEventId INTEGER")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN photoUri TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN photoUrl TEXT")
                db.execSQL("ALTER TABLE entries ADD COLUMN isSynced INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE goals ADD COLUMN targetCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN periodType TEXT NOT NULL DEFAULT 'MONTHLY'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        durationMinutes INTEGER NOT NULL DEFAULT 0,
                        usageCount INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE entries ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE entries ADD COLUMN locationName TEXT")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE templates ADD COLUMN entryType TEXT NOT NULL DEFAULT 'DURATION'")
                db.execSQL("ALTER TABLE templates ADD COLUMN defaultCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE templates ADD COLUMN locationName TEXT")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE entries ADD COLUMN legacyId INTEGER")
                db.execSQL("UPDATE entries SET syncId = lower(hex(randomblob(16))), legacyId = id")
                db.execSQL("CREATE TABLE IF NOT EXISTS pending_deletes (syncId TEXT NOT NULL, legacyId INTEGER, uid TEXT NOT NULL, groupId TEXT NOT NULL, PRIMARY KEY(syncId, uid, groupId))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_date ON entries(date)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. entries extension + durationSeconds backfill
                db.execSQL("ALTER TABLE entries ADD COLUMN goalId INTEGER")
                db.execSQL("ALTER TABLE entries ADD COLUMN planItemId INTEGER")
                db.execSQL("ALTER TABLE entries ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE entries SET durationSeconds = minutes * 60, updatedAt = CASE WHEN endTime > 0 THEN endTime ELSE date END")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_goalId ON entries(goalId)")

                // 2. goals redesign + safe backfill for legacy DAILY/WEEKLY/BOTH rows
                db.execSQL("ALTER TABLE goals ADD COLUMN title TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE goals ADD COLUMN periodKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE goals ADD COLUMN startDate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN endDate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE goals ADD COLUMN targetType TEXT NOT NULL DEFAULT 'DURATION'")
                db.execSQL("ALTER TABLE goals ADD COLUMN autoComplete INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE goals ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE goals ADD COLUMN completedAt INTEGER")
                db.execSQL("ALTER TABLE goals ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    UPDATE goals SET
                        title = description,
                        status = CASE WHEN isCompleted = 1 THEN 'COMPLETED' ELSE 'ACTIVE' END,
                        periodKey = CASE WHEN periodType = 'MONTHLY' THEN yearMonth ELSE '' END,
                        targetType = CASE
                            WHEN targetMinutes > 0 AND targetCount > 0 THEN 'BOTH'
                            WHEN targetCount > 0 AND targetMinutes = 0 THEN 'COUNT'
                            ELSE 'DURATION'
                        END,
                        startDate = CASE
                            WHEN yearMonth GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]'
                                 AND CAST(substr(yearMonth, 6, 2) AS INTEGER) BETWEEN 1 AND 12
                            THEN COALESCE(strftime('%s', yearMonth || '-01 00:00:00', 'utc') * 1000, 0)
                            ELSE 0
                        END,
                        endDate = CASE
                            WHEN yearMonth GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]'
                                 AND CAST(substr(yearMonth, 6, 2) AS INTEGER) BETWEEN 1 AND 12
                            THEN COALESCE(strftime('%s', yearMonth || '-01 00:00:00', '+1 month', 'utc') * 1000 - 1, 0)
                            ELSE 0
                        END
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_category ON goals(category)")

                // 3. categories sortOrder + soft archive
                db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE categories ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")

                // 4. templates location coords + goalId + sortOrder
                db.execSQL("ALTER TABLE templates ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE templates ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE templates ADD COLUMN goalId INTEGER")
                db.execSQL("ALTER TABLE templates ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")

                // 5. plan_items table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS plan_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        date INTEGER NOT NULL,
                        goalId INTEGER,
                        category TEXT NOT NULL,
                        title TEXT NOT NULL,
                        plannedMinutes INTEGER NOT NULL DEFAULT 0,
                        plannedCount INTEGER NOT NULL DEFAULT 0,
                        scheduledStartTime INTEGER,
                        scheduledEndTime INTEGER,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        linkedEntryId INTEGER,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_items_date ON plan_items(date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_items_goalId ON plan_items(goalId)")

                // 6. reflections table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS reflections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        periodType TEXT NOT NULL,
                        periodKey TEXT NOT NULL,
                        rating INTEGER NOT NULL DEFAULT 3,
                        wins TEXT NOT NULL DEFAULT '',
                        blockers TEXT NOT NULL DEFAULT '',
                        nextAction TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reflections_period ON reflections(periodType, periodKey)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Recompute monthly goal bounds using Repository.getMonthRange in local JVM/device timezone
                // to fix any UTC/timezone offset shift introduced by SQLite strftime in MIGRATION_14_15.
                val updates = mutableListOf<Triple<Long, Long, Long>>()
                val cursor = db.query("SELECT id, yearMonth FROM goals WHERE periodType != 'CUSTOM'")
                cursor.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val ym = c.getString(1).orEmpty()
                        val match = Regex("^(\\d{4})-(\\d{2})$").matchEntire(ym)
                        val year = match?.groupValues?.get(1)?.toIntOrNull()
                        val month = match?.groupValues?.get(2)?.toIntOrNull()
                        if (year != null && month != null && month in 1..12) {
                            val (start, end) = Repository.getMonthRange(year, month)
                            updates.add(Triple(id, start, end))
                        }
                    }
                }
                for ((id, start, end) in updates) {
                    db.execSQL(
                        "UPDATE goals SET startDate = ?, endDate = ? WHERE id = ?",
                        arrayOf<Any>(start, end, id)
                    )
                }
            }
        }

        val DB_CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('HEALTH', '운동', '4CAF50', 1, 'DURATION')")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('MIND', '독서', '2196F3', 1, 'DURATION')")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('FAMILY', '가족', 'FF9800', 1, 'DURATION')")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('LANGUAGE', '외국어', '9C27B0', 1, 'DURATION')")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('FINANCE', '재테크', 'F44336', 1, 'DURATION')")
                db.execSQL("INSERT OR IGNORE INTO categories (name, displayName, colorHex, isDefault, entryType) VALUES ('TECHNOLOGY', '기술', '00BCD4', 1, 'DURATION')")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "planner_db"
                )
                .addCallback(DB_CALLBACK)
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
                    MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                    MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16
                )
                .build()
                .also { INSTANCE = it }
            }
        }

    }
}
