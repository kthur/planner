package com.planner.tracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Entry::class, Goal::class, CategoryEntity::class, Template::class, PendingDelete::class], version = 14, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun goalDao(): GoalDao
    abstract fun categoryDao(): CategoryDao
    abstract fun templateDao(): TemplateDao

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
                db.execSQL("CREATE TABLE pending_deletes (syncId TEXT NOT NULL, legacyId INTEGER, uid TEXT NOT NULL, groupId TEXT NOT NULL, PRIMARY KEY(syncId, uid, groupId))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_date ON entries(date)")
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
                .build()
                .also { INSTANCE = it }
            }
        }

    }
}
