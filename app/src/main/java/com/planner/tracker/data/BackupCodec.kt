package com.planner.tracker.data

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.UUID

data class BackupDataV3(
    val categories: List<CategoryEntity> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val templates: List<Template> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val planItems: List<PlanItem> = emptyList(),
    val reflections: List<Reflection> = emptyList()
)

internal object BackupCodec {
    private const val MAX_JSON_CHARS = 25 * 1024 * 1024
    private val VALID_ENTRY_TYPES = setOf("DURATION", "COUNT", "EVENT")
    private val VALID_PERIOD_TYPES = setOf("DAILY", "WEEKLY", "MONTHLY", "CUSTOM")
    private val VALID_TARGET_TYPES = setOf("DURATION", "COUNT", "BOTH")
    private val VALID_GOAL_STATUSES = setOf("ACTIVE", "COMPLETED", "ARCHIVED")
    private val VALID_PLAN_STATUSES = setOf("PENDING", "IN_PROGRESS", "DONE", "SKIPPED")
    private val VALID_REFLECTION_TYPES = setOf("DAILY", "WEEKLY", "MONTHLY")

    fun encode(entries: List<Entry>, allGoals: List<Goal>): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("entries", encodeEntries(entries, includeV3Fields = false))
            put("goals", encodeGoals(allGoals, includeV3Fields = false))
        }
        return root.toString(2)
    }

    fun encodeV3(data: BackupDataV3): String {
        val root = JSONObject().apply {
            put("version", 3)
            put("categories", encodeCategories(data.categories))
            put("goals", encodeGoals(data.goals, includeV3Fields = true))
            put("templates", encodeTemplates(data.templates))
            put("entries", encodeEntries(data.entries, includeV3Fields = true))
            put("planItems", encodePlanItems(data.planItems))
            put("reflections", encodeReflections(data.reflections))
        }
        return root.toString(2)
    }

    private fun encodeCategories(categories: List<CategoryEntity>): JSONArray = JSONArray().apply {
        categories.forEach { c ->
            put(JSONObject().apply {
                put("name", c.name)
                put("displayName", c.displayName)
                put("colorHex", c.colorHex)
                put("isDefault", c.isDefault)
                put("entryType", c.entryType)
                put("sortOrder", c.sortOrder)
                put("isArchived", c.isArchived)
            })
        }
    }

    private fun encodeEntries(entries: List<Entry>, includeV3Fields: Boolean): JSONArray = JSONArray().apply {
        entries.forEach { e ->
            put(JSONObject().apply {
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
                put("photoUri", e.photoUri ?: JSONObject.NULL)
                put("photoUrl", e.photoUrl ?: JSONObject.NULL)
                put("latitude", e.latitude ?: JSONObject.NULL)
                put("longitude", e.longitude ?: JSONObject.NULL)
                put("locationName", e.locationName ?: JSONObject.NULL)
                if (includeV3Fields) {
                    put("goalId", e.goalId ?: JSONObject.NULL)
                    put("planItemId", e.planItemId ?: JSONObject.NULL)
                    put("durationSeconds", e.effectiveDurationSeconds)
                    put("updatedAt", e.updatedAt)
                }
            })
        }
    }

    private fun encodeGoals(allGoals: List<Goal>, includeV3Fields: Boolean): JSONArray = JSONArray().apply {
        allGoals.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id)
                put("yearMonth", g.yearMonth)
                put("category", g.category)
                put("description", g.description)
                put("targetMinutes", g.targetMinutes)
                put("targetCount", g.targetCount)
                put("periodType", g.periodType)
                put("deadline", g.deadline)
                put("isCompleted", g.isCompleted)
                if (includeV3Fields) {
                    put("title", g.title)
                    put("periodKey", g.periodKey)
                    put("startDate", g.startDate)
                    put("endDate", g.endDate)
                    put("targetType", g.targetType)
                    put("autoComplete", g.autoComplete)
                    put("status", g.status)
                    put("completedAt", g.completedAt ?: JSONObject.NULL)
                    put("createdAt", g.createdAt)
                }
            })
        }
    }

    private fun encodeTemplates(templates: List<Template>): JSONArray = JSONArray().apply {
        templates.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("category", t.category)
                put("note", t.note)
                put("durationMinutes", t.durationMinutes)
                put("entryType", t.entryType)
                put("defaultCount", t.defaultCount)
                put("locationName", t.locationName ?: JSONObject.NULL)
                put("latitude", t.latitude ?: JSONObject.NULL)
                put("longitude", t.longitude ?: JSONObject.NULL)
                put("goalId", t.goalId ?: JSONObject.NULL)
                put("sortOrder", t.sortOrder)
                put("usageCount", t.usageCount)
                put("createdAt", t.createdAt)
            })
        }
    }

    private fun encodePlanItems(items: List<PlanItem>): JSONArray = JSONArray().apply {
        items.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("date", p.date)
                put("goalId", p.goalId ?: JSONObject.NULL)
                put("category", p.category)
                put("title", p.title)
                put("plannedMinutes", p.plannedMinutes)
                put("plannedCount", p.plannedCount)
                put("scheduledStartTime", p.scheduledStartTime ?: JSONObject.NULL)
                put("scheduledEndTime", p.scheduledEndTime ?: JSONObject.NULL)
                put("status", p.status)
                put("linkedEntryId", p.linkedEntryId ?: JSONObject.NULL)
                put("sortOrder", p.sortOrder)
                put("createdAt", p.createdAt)
            })
        }
    }

    private fun encodeReflections(reflections: List<Reflection>): JSONArray = JSONArray().apply {
        reflections.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("periodType", r.periodType)
                put("periodKey", r.periodKey)
                put("rating", r.rating)
                put("wins", r.wins)
                put("blockers", r.blockers)
                put("nextAction", r.nextAction)
                put("createdAt", r.createdAt)
                put("updatedAt", r.updatedAt)
            })
        }
    }

    private fun JSONObject.number(key: String, default: Long? = null): Long {
        if (!has(key) && default != null) return default
        val value = get(key)
        require(value is Int || value is Long) { "정수 형식 오류 ($key)" }
        return (value as Number).toLong()
    }

    private fun JSONObject.nullableNumber(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return number(key)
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

    private fun JSONObject.nullableText(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return text(key)
    }

    private fun JSONObject.bool(key: String, default: Boolean): Boolean {
        if (!has(key) || isNull(key)) return default
        return get(key) as? Boolean ?: error("불리언 형식 오류 ($key)")
    }

    private fun JSONObject.coordinate(key: String, limit: Double): Double? {
        if (!has(key) || isNull(key)) return null
        val n = (get(key) as? Number)?.toDouble() ?: error("좌표 오류")
        require(n in -limit..limit)
        return n
    }

    private fun validatePhotoUri(file: String?) {
        require(file == null || Regex("[A-Za-z0-9_-]+[.](jpg|jpeg|png|webp)", RegexOption.IGNORE_CASE).matches(file)) {
            "유효하지 않은 사진 경로"
        }
    }

    fun decode(json: String): Pair<List<Entry>, List<Goal>> {
        val data = decodeInternal(json, maxSupportedVersion = 3L, keepV2Defaults = true)
        return data.entries to data.goals
    }

    fun decodeV3(json: String): BackupDataV3 {
        return decodeInternal(json, maxSupportedVersion = 3L, keepV2Defaults = false)
    }

    private fun validatePhotoUrl(url: String?) {
        require(url == null || url.isEmpty() || (url.length <= 2048 && (url.startsWith("https://") || url.startsWith("http://")))) {
            "유효하지 않은 사진 URL"
        }
    }

    private fun decodeInternal(json: String, maxSupportedVersion: Long, keepV2Defaults: Boolean): BackupDataV3 {
        require(json.length <= MAX_JSON_CHARS) { "백업 파일이 너무 큽니다 (최대 25MB)" }
        val parser = JSONTokener(json)
        val root = parser.nextValue() as? JSONObject ?: error("올바른 JSON 객체가 아닙니다")
        require(parser.nextClean() == '\u0000')
        val version = root.number("version", 1)
        require(version in 1L..maxSupportedVersion) { "지원하지 않는 백업 버전" }

        val entriesArray = root.getJSONArray("entries")
        val entries = List(entriesArray.length()) { i ->
            val obj = entriesArray.getJSONObject(i)
            val key = if (version == 1L) UUID.randomUUID().toString() else obj.text("syncId")
            require(Regex("[a-f0-9]{32}|[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}").matches(key)) { "잘못된 syncId" }
            val file = obj.nullableText("photoUri")?.ifEmpty { null }
            validatePhotoUri(file)
            val photoUrl = obj.nullableText("photoUrl")?.ifEmpty { null }
            validatePhotoUrl(photoUrl)
            val mins = obj.quantity("minutes")
            val durSec = if (version >= 3L && obj.has("durationSeconds") && !obj.isNull("durationSeconds")) {
                obj.quantity("durationSeconds")
            } else {
                if (keepV2Defaults && version < 3L) {
                    0
                } else {
                    val computed = mins.toLong() * 60L
                    require(computed <= Int.MAX_VALUE.toLong()) { "시간 범위 초과 (minutes)" }
                    computed.toInt()
                }
            }
            val startTime = obj.number("startTime", 0L)
            val endTime = obj.number("endTime", 0L)
            val date = obj.number("date")
            val lat = obj.coordinate("latitude", 90.0)
            val lng = obj.coordinate("longitude", 180.0)
            require((lat == null) == (lng == null)) { "불완전한 좌표 정보" }
            val entryType = obj.text("entryType", "DURATION")
            require(entryType in VALID_ENTRY_TYPES) { "유효하지 않은 entryType" }
            val updatedAt = if (version >= 3L) obj.number("updatedAt", 0L) else 0L
            require(date >= 0L && startTime >= 0L && endTime >= 0L && updatedAt >= 0L) { "음수 타임스탬프 오류" }
            Entry(
                syncId = key,
                legacyId = if (version == 1L || obj.isNull("legacyId")) null else obj.number("legacyId"),
                id = obj.number("id"),
                date = date,
                category = obj.text("category"),
                minutes = mins,
                note = obj.text("note", ""),
                startTime = startTime,
                endTime = endTime,
                entryType = entryType,
                count = obj.quantity("count", 0),
                photoUri = file,
                photoUrl = photoUrl,
                latitude = lat,
                longitude = lng,
                locationName = obj.nullableText("locationName"),
                goalId = if (version >= 3L) obj.nullableNumber("goalId") else null,
                planItemId = if (version >= 3L) obj.nullableNumber("planItemId") else null,
                durationSeconds = durSec,
                updatedAt = updatedAt
            ).also {
                require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
                require(it.legacyId == null || it.legacyId == it.id)
            }
        }

        val goalsArray = if (version == 1L && !root.has("goals")) JSONArray() else root.getJSONArray("goals")
        val goals = List(goalsArray.length()) { i ->
            val obj = goalsArray.getJSONObject(i)
            val ym = obj.text("yearMonth", "")
            val periodType = obj.text("periodType", "MONTHLY")
            val targetMin = obj.quantity("targetMinutes", 0)
            val targetCnt = obj.quantity("targetCount", 0)
            val desc = obj.text("description", "")
            val isCompleted = obj.bool("isCompleted", false)
            val inferredTargetType = when {
                targetMin > 0 && targetCnt > 0 -> "BOTH"
                targetCnt > 0 && targetMin == 0 -> "COUNT"
                else -> "DURATION"
            }
            val targetType = if (version >= 3L) obj.text("targetType", inferredTargetType) else if (keepV2Defaults) "DURATION" else inferredTargetType
            val status = if (version >= 3L) obj.text("status", if (isCompleted) "COMPLETED" else "ACTIVE") else if (keepV2Defaults) "ACTIVE" else if (isCompleted) "COMPLETED" else "ACTIVE"
            val startDate = if (version >= 3L) obj.number("startDate", 0L) else 0L
            val endDate = if (version >= 3L) obj.number("endDate", 0L) else 0L
            require(periodType in VALID_PERIOD_TYPES) { "유효하지 않은 periodType" }
            require(targetType in VALID_TARGET_TYPES) { "유효하지 않은 targetType" }
            require(status in VALID_GOAL_STATUSES) { "유효하지 않은 goal status" }
            require(startDate >= 0L && endDate >= 0L && (endDate == 0L || endDate >= startDate)) { "목표 기간 범위 오류" }
            Goal(
                id = obj.number("id"),
                yearMonth = ym,
                category = obj.text("category"),
                description = desc,
                targetMinutes = targetMin,
                targetCount = targetCnt,
                periodType = periodType,
                deadline = obj.number("deadline", 0L),
                isCompleted = isCompleted,
                title = if (version >= 3L) obj.text("title", desc) else if (keepV2Defaults) "" else desc,
                periodKey = if (version >= 3L) obj.text("periodKey", if (periodType == "MONTHLY") ym else "") else if (keepV2Defaults) "" else if (periodType == "MONTHLY") ym else "",
                startDate = startDate,
                endDate = endDate,
                targetType = targetType,
                autoComplete = if (version >= 3L) obj.bool("autoComplete", true) else true,
                status = status,
                completedAt = if (version >= 3L) obj.nullableNumber("completedAt") else null,
                createdAt = if (version >= 3L) obj.number("createdAt", 0L) else 0L
            ).also {
                require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
            }
        }

        val categories = if (version >= 3L && root.has("categories")) {
            val arr = root.getJSONArray("categories")
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                CategoryEntity(
                    name = obj.text("name"),
                    displayName = obj.text("displayName"),
                    colorHex = obj.text("colorHex"),
                    isDefault = obj.bool("isDefault", false),
                    entryType = obj.text("entryType", "DURATION"),
                    sortOrder = obj.quantity("sortOrder", 0),
                    isArchived = obj.bool("isArchived", false)
                ).also {
                    require(it.name.isNotBlank() && !it.name.contains(',') && it.displayName.isNotBlank())
                    require(it.entryType in VALID_ENTRY_TYPES) { "유효하지 않은 카테고리 entryType" }
                }
            }
        } else emptyList()

        val templates = if (version >= 3L && root.has("templates")) {
            val arr = root.getJSONArray("templates")
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                Template(
                    id = obj.number("id"),
                    name = obj.text("name"),
                    category = obj.text("category"),
                    note = obj.text("note", ""),
                    durationMinutes = obj.quantity("durationMinutes", 0),
                    entryType = obj.text("entryType", "DURATION"),
                    defaultCount = obj.quantity("defaultCount", 1),
                    locationName = obj.nullableText("locationName"),
                    latitude = obj.coordinate("latitude", 90.0),
                    longitude = obj.coordinate("longitude", 180.0),
                    goalId = obj.nullableNumber("goalId"),
                    sortOrder = obj.quantity("sortOrder", 0),
                    usageCount = obj.quantity("usageCount", 0),
                    createdAt = obj.number("createdAt", 0L)
                ).also {
                    require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
                }
            }
        } else emptyList()

        val planItems = if (version >= 3L && root.has("planItems")) {
            val arr = root.getJSONArray("planItems")
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                PlanItem(
                    id = obj.number("id"),
                    date = obj.number("date"),
                    goalId = obj.nullableNumber("goalId"),
                    category = obj.text("category"),
                    title = obj.text("title"),
                    plannedMinutes = obj.quantity("plannedMinutes", 0),
                    plannedCount = obj.quantity("plannedCount", 0),
                    scheduledStartTime = obj.nullableNumber("scheduledStartTime"),
                    scheduledEndTime = obj.nullableNumber("scheduledEndTime"),
                    status = obj.text("status", "PENDING"),
                    linkedEntryId = obj.nullableNumber("linkedEntryId"),
                    sortOrder = obj.quantity("sortOrder", 0),
                    createdAt = obj.number("createdAt", 0L)
                ).also {
                    require(it.id > 0 && it.id < Long.MAX_VALUE && it.category.isNotBlank())
                    require(it.status in VALID_PLAN_STATUSES) { "유효하지 않은 계획 status" }
                }
            }
        } else emptyList()

        val reflections = if (version >= 3L && root.has("reflections")) {
            val arr = root.getJSONArray("reflections")
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val rating = obj.quantity("rating", 3)
                require(rating in 1..5) { "회고 만족도 범위 오류 (1..5)" }
                Reflection(
                    id = obj.number("id"),
                    periodType = obj.text("periodType"),
                    periodKey = obj.text("periodKey"),
                    rating = rating,
                    wins = obj.text("wins", ""),
                    blockers = obj.text("blockers", ""),
                    nextAction = obj.text("nextAction", ""),
                    createdAt = obj.number("createdAt", 0L),
                    updatedAt = obj.number("updatedAt", 0L)
                ).also {
                    require(it.id > 0 && it.id < Long.MAX_VALUE && it.periodType in VALID_REFLECTION_TYPES && it.periodKey.isNotBlank())
                }
            }
        } else emptyList()

        require(entries.map { it.syncId }.toSet().size == entries.size) { "중복 동기화 ID" }
        require(entries.map { it.id }.toSet().size == entries.size && goals.map { it.id }.toSet().size == goals.size) {
            "백업 내 중복 ID"
        }
        require(templates.map { it.id }.toSet().size == templates.size) { "백업 내 중복 템플릿 ID" }
        require(planItems.map { it.id }.toSet().size == planItems.size) { "백업 내 중복 계획 ID" }
        require(reflections.map { it.id }.toSet().size == reflections.size) { "백업 내 중복 회고 ID" }
        require(reflections.map { it.periodType to it.periodKey }.toSet().size == reflections.size) { "백업 내 중복 회고 기간" }
        require(categories.map { it.name }.toSet().size == categories.size) { "백업 내 중복 카테고리" }

        return BackupDataV3(
            categories = categories,
            goals = goals,
            templates = templates,
            entries = entries,
            planItems = planItems,
            reflections = reflections
        )
    }
}
