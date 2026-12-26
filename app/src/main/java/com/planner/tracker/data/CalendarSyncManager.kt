package com.planner.tracker.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import android.util.Log
import java.util.TimeZone

object CalendarSyncManager {
    private const val TAG = "CalendarSyncManager"

    fun getGoogleAccounts(context: Context): List<String> {
        val projection = arrayOf(
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE
        )
        val uri = CalendarContract.Calendars.CONTENT_URI
        val accounts = mutableListOf<String>()
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val typeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx) ?: continue
                    val type = cursor.getString(typeIdx) ?: continue
                    if (type == "com.google" && !accounts.contains(name)) {
                        accounts.add(name)
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing calendar permission while querying accounts", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying Google accounts", e)
        }
        return accounts
    }

    fun getCalendarsForAccount(context: Context, accountName: String): List<Pair<Long, String>> {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME
        )
        val uri = CalendarContract.Calendars.CONTENT_URI
        val selection = "${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND ${CalendarContract.Calendars.ACCOUNT_TYPE} = ?"
        val selectionArgs = arrayOf(accountName, "com.google")
        val list = mutableListOf<Pair<Long, String>>()
        try {
            context.contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendar" }
                    list.add(Pair(cursor.getLong(idIdx), displayName))
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing calendar permission while querying calendars", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying calendars for $accountName", e)
        }
        return list
    }

    fun createCustomCalendar(context: Context, accountName: String, calendarName: String): Long? {
        val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, accountName)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, "com.google")
            .build()

        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, accountName)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, "com.google")
            put(CalendarContract.Calendars.NAME, calendarName)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, calendarName)
            put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF4CAF50.toInt())
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, accountName)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().id)
            put(CalendarContract.Calendars.CAN_ORGANIZER_RESPOND, 1)
        }

        return try {
            val newUri = context.contentResolver.insert(uri, values)
            newUri?.lastPathSegment?.toLongOrNull()
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission creating custom calendar", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating custom calendar", e)
            null
        }
    }

    private fun isCalendarValid(context: Context, calendarId: Long): Boolean {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        val uri = ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, calendarId)
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) return true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed validating calendarId=$calendarId", e)
        }
        return false
    }

    fun getTargetCalendarId(context: Context): Long {
        val prefs = context.getSharedPreferences("calendar_prefs", Context.MODE_PRIVATE)
        val savedId = prefs.getLong("calendar_id", -1L)
        if (savedId != -1L) {
            if (isCalendarValid(context, savedId)) {
                return savedId
            }
        }
        return getPrimaryCalendarId(context)
    }

    fun getPrimaryCalendarId(context: Context): Long {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE
        )
        val uri = CalendarContract.Calendars.CONTENT_URI
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                var fallbackId = -1L
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val isPrimary = cursor.getInt(1) != 0
                    val accountType = cursor.getString(3) ?: continue

                    if (isPrimary && accountType == "com.google") {
                        return id
                    }
                    if (fallbackId == -1L && accountType == "com.google") {
                        fallbackId = id
                    }
                }
                if (fallbackId != -1L) return fallbackId
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission querying primary calendar", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying primary calendar", e)
        }
        return -1L
    }

    private fun resolveEventBounds(entry: Entry): Pair<Long, Long> {
        val start = if (entry.startTime > 0L) entry.startTime else entry.date
        val durMs = entry.effectiveDurationSeconds.coerceAtLeast(0).toLong() * 1000L
        val end = when {
            entry.endTime > start -> entry.endTime
            durMs > 0L -> start + durMs.coerceAtLeast(60_000L)
            else -> start + 60_000L
        }
        return start to end
    }

    fun addEvent(context: Context, entry: Entry, categoryDisplay: String): Long? {
        val calendarId = getTargetCalendarId(context)
        if (calendarId <= 0L) return null
        val (start, finalEnd) = resolveEventBounds(entry)

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, start)
            put(CalendarContract.Events.DTEND, finalEnd)
            put(CalendarContract.Events.TITLE, categoryDisplay)
            put(CalendarContract.Events.DESCRIPTION, entry.note)
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            uri?.lastPathSegment?.toLongOrNull()
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission adding calendar event", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed adding calendar event", e)
            null
        }
    }

    fun updateEvent(context: Context, eventId: Long, entry: Entry, categoryDisplay: String): Boolean {
        val (start, finalEnd) = resolveEventBounds(entry)

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, start)
            put(CalendarContract.Events.DTEND, finalEnd)
            put(CalendarContract.Events.TITLE, categoryDisplay)
            put(CalendarContract.Events.DESCRIPTION, entry.note)
        }

        val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return try {
            val rows = context.contentResolver.update(updateUri, values, null, null)
            rows > 0
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission updating calendar event", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating calendar event $eventId", e)
            false
        }
    }

    fun deleteEvent(context: Context, eventId: Long): Boolean {
        val deleteUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
        return try {
            val rows = context.contentResolver.delete(deleteUri, null, null)
            rows > 0
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission deleting calendar event", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting calendar event $eventId", e)
            false
        }
    }
}
