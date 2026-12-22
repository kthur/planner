package com.planner.tracker.data

import org.json.JSONArray
import org.json.JSONObject

internal object BackupCodec {
    fun encode(entries: List<Entry>, allGoals: List<Goal>): String {
        val entriesArray = JSONArray()
        entries.forEach { e ->
            val obj = JSONObject().apply {
                put("id", e.id)
                put("syncId", e.syncId)
                put("legacyId", e.legacyId ?: JSONObject.NULL)
                put("date", e.date)
                put("category", e.category)
                put("minutes", e.minutes)
                put("note", e.note)
                put("startTime", e.startTime)
                put("endTime", e.endTime)
                put("entryType", e.entryType)
                put("count", e.count)
                if (e.photoUri != null) put("photoUri", e.photoUri) else put("photoUri", JSONObject.NULL)
                if (e.latitude != null) put("latitude", e.latitude) else put("latitude", JSONObject.NULL)
                if (e.longitude != null) put("longitude", e.longitude) else put("longitude", JSONObject.NULL)
                if (e.locationName != null) put("locationName", e.locationName) else put("locationName", JSONObject.NULL)
            }
            entriesArray.put(obj)
        }

        val goalsArray = JSONArray()
        allGoals.forEach { g ->
            val obj = JSONObject().apply {
                put("id", g.id)
                put("yearMonth", g.yearMonth)
                put("category", g.category)
                put("description", g.description)
                put("targetMinutes", g.targetMinutes)
                put("targetCount", g.targetCount)
                put("periodType", g.periodType)
                put("deadline", g.deadline)
                put("isCompleted", g.isCompleted)
            }
            goalsArray.put(obj)
        }

        val root = JSONObject().apply {
            put("version", 2)
            put("entries", entriesArray)
            put("goals", goalsArray)
        }
        return root.toString(2)
    }

    private fun JSONObject.number(key: String, default: Long? = null): Long {
        if (!has(key) && default != null) return default
        val value = get(key)
        require(value is Int || value is Long) { "정수 형식 오류 ($key)" }
        return (value as Number).toLong()
    }

    private fun JSONObject.quantity(key: String, default: Long? = null): Int {
        val n = number(key, default)
        require(n in 0L..Int.MAX_VALUE.toLong()) { "범위 오류 ($key)" }
        return n.toInt()
    }

    private fun JSONObject.text(key: String, default: String? = null): String {
        if (!has(key) && default != null) return default
        return get(key) as? String ?: error("문자열 형식 오류 ($key)")
    }

    private fun JSONObject.coordinate(key: String, limit: Double): Double? {
        if (isNull(key)) return null
        val n = (get(key) as? Number)?.toDouble() ?: error("좌표 오류")
        require(n in -limit..limit)
        return n
    }

    fun decode(json: String): Pair<List<Entry>, List<Goal>> {
        val parser = org.json.JSONTokener(json)
        val root = parser.nextValue() as JSONObject
        require(parser.nextClean() == '\u0000')
        val version = root.number("version", 1)
        require(version in 1L..2L) { "지원하지 않는 백업 버전" }
        val entriesArray = root.getJSONArray("entries")
        val entries = List(entriesArray.length()) { i ->
            val obj = entriesArray.getJSONObject(i)
            val key = if (version == 1L) java.util.UUID.randomUUID().toString() else obj.text("syncId")
            require(Regex("[a-f0-9]{32}|[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}").matches(key))
            val file = if (obj.isNull("photoUri")) null else obj.text("photoUri").ifEmpty { null }
            require(file == null || Regex("[A-Za-z0-9_-]+[.](jpg|jpeg|png|webp)", RegexOption.IGNORE_CASE).matches(file))
            Entry(
                syncId = key,
                legacyId = if (version == 1L || obj.isNull("legacyId")) null else obj.number("legacyId"),
                id = obj.number("id"),
                date = obj.number("date"),
                category = obj.text("category"),
                minutes = obj.quantity("minutes"),
                note = obj.text("note", ""),
                startTime = obj.number("startTime", 0L),
                endTime = obj.number("endTime", 0L),
                entryType = obj.text("entryType", "DURATION"),
                count = obj.quantity("count", 0),
                photoUri = file,
                latitude = obj.coordinate("latitude", 90.0),
                longitude = obj.coordinate("longitude", 180.0),
                locationName = if (obj.isNull("locationName")) null else obj.text("locationName")
            ).also {
                require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
                require(it.legacyId == null || it.legacyId == it.id)
            }
        }
        val array = if (version == 1L && !root.has("goals")) JSONArray() else root.getJSONArray("goals")
        val goals = List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            Goal(
                id = obj.number("id"),
                yearMonth = obj.text("yearMonth"),
                category = obj.text("category"),
                description = obj.text("description", ""),
                targetMinutes = obj.quantity("targetMinutes", 0),
                targetCount = obj.quantity("targetCount", 0),
                periodType = obj.text("periodType", "MONTHLY"),
                deadline = obj.number("deadline", 0L),
                isCompleted = if (obj.has("isCompleted")) obj.get("isCompleted") as Boolean else false
            ).also {
                require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
            }
        }
        require(entries.map { it.syncId }.toSet().size == entries.size) { "중복 동기화 ID" }
        require(entries.map { it.id }.toSet().size == entries.size && goals.map { it.id }.toSet().size == goals.size) {
            "백업 내 중복 ID"
        }
        return entries to goals
    }
}
