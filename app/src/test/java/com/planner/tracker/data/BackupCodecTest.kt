package com.planner.tracker.data

import org.junit.Assert.*
import org.junit.Test

class BackupCodecTest {
    private val entry = Entry(id = 1, date = 5, category = "운동", note = "따옴표 \"\n", legacyId = 1)
    private val goal = Goal(id = 2, yearMonth = "2026-12", category = "운동", targetMinutes = 30)
    private val legacy = """{"entries":[{"id":1,"date":5,"category":"운동","minutes":0}]}"""

    @Test fun roundTrip() {
        val data = listOf(entry) to listOf(goal)
        assertEquals(data, BackupCodec.decode(BackupCodec.encode(data.first, data.second)))
    }

    @Test fun acceptsLegacyWithoutGoals() {
        val (rows, goals) = BackupCodec.decode(legacy)
        assertEquals("운동", rows.single().category)
        assertNull(rows.single().legacyId)
        assertTrue(goals.isEmpty())
    }

    @Test fun rejectsInvalidValuesAndPaths() {
        for (value in listOf("-1", "2147483648", "0.5", "null", "\"1\"")) {
            assertThrows(Exception::class.java) { BackupCodec.decode(legacy.replace(":0", ":$value")) }
        }
        assertThrows(Exception::class.java) {
            BackupCodec.decode(BackupCodec.encode(listOf(entry.copy(photoUri = "../a.jpg")), emptyList()))
        }
    }

    @Test fun rejectsDuplicateKeysAndCorruptGoals() {
        assertThrows(Exception::class.java) {
            BackupCodec.decode(BackupCodec.encode(listOf(entry, entry.copy(id = 2)), emptyList()))
        }
        assertThrows(Exception::class.java) {
            BackupCodec.decode(legacy.dropLast(1) + ""","goals":[{}]}""")
        }
        assertThrows(Exception::class.java) { BackupCodec.decode(legacy + "oops") }
    }

    @Test fun roundTripV3() {
        val data = BackupDataV3(
            categories = listOf(
                CategoryEntity(name = "exercise", displayName = "운동", colorHex = "FF4CAF50", isDefault = true, entryType = "DURATION", sortOrder = 0, isArchived = false)
            ),
            goals = listOf(
                Goal(
                    id = 10,
                    yearMonth = "2026-12",
                    category = "exercise",
                    description = "매일 달리기",
                    title = "매일 달리기",
                    periodType = "DAILY",
                    periodKey = "2026-12-26",
                    startDate = 100L,
                    endDate = 200L,
                    targetType = "DURATION",
                    targetMinutes = 30,
                    autoComplete = true,
                    status = "ACTIVE",
                    createdAt = 50L
                )
            ),
            templates = listOf(
                Template(
                    id = 5,
                    name = "아침 조깅",
                    category = "exercise",
                    note = "한강",
                    durationMinutes = 30,
                    latitude = 37.5,
                    longitude = 127.0,
                    goalId = 10,
                    sortOrder = 1,
                    createdAt = 50L
                )
            ),
            entries = listOf(
                Entry(
                    id = 7,
                    date = 100L,
                    category = "exercise",
                    minutes = 0,
                    durationSeconds = 45,
                    goalId = 10,
                    planItemId = 3,
                    updatedAt = 150L
                )
            ),
            planItems = listOf(
                PlanItem(
                    id = 3,
                    date = 100L,
                    goalId = 10,
                    category = "exercise",
                    title = "조깅하기",
                    plannedMinutes = 30,
                    status = "DONE",
                    linkedEntryId = 7,
                    sortOrder = 0,
                    createdAt = 90L
                )
            ),
            reflections = listOf(
                Reflection(
                    id = 2,
                    periodType = "WEEKLY",
                    periodKey = "2026-W52",
                    rating = 4,
                    wins = "꾸준히 실행",
                    blockers = "늦잠",
                    nextAction = "알람 30분 앞당기기",
                    createdAt = 100L,
                    updatedAt = 200L
                )
            )
        )
        assertEquals(data, BackupCodec.decodeV3(BackupCodec.encodeV3(data)))
    }

    @Test fun v2UpgradesToV3WithDurationSeconds() {
        val v2 = BackupCodec.encode(
            listOf(Entry(id = 1, date = 100L, category = "exercise", minutes = 25)),
            listOf(Goal(id = 2, yearMonth = "2026-12", category = "exercise", targetMinutes = 60, isCompleted = true))
        )
        val decoded = BackupCodec.decodeV3(v2)
        assertEquals(1500, decoded.entries.single().durationSeconds)
        assertEquals("COMPLETED", decoded.goals.single().status)
        assertEquals("DURATION", decoded.goals.single().targetType)
        assertTrue(decoded.categories.isEmpty())
    }

    @Test fun rejectsDuplicateV3Tables() {
        val dup = BackupDataV3(
            categories = listOf(
                CategoryEntity("dup", "A", "FF000000"),
                CategoryEntity("dup", "B", "FFFFFFFF")
            )
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(dup)) }
    }

    @Test fun rejectsDuplicateReflectionPeriodAndInvalidRating() {
        val dupPeriod = BackupDataV3(
            reflections = listOf(
                Reflection(id = 1, periodType = "WEEKLY", periodKey = "2026-W52", rating = 3),
                Reflection(id = 2, periodType = "WEEKLY", periodKey = "2026-W52", rating = 4)
            )
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(dupPeriod)) }

        for (badRating in listOf(0, 6)) {
            val bad = BackupDataV3(
                reflections = listOf(Reflection(id = 1, periodType = "DAILY", periodKey = "2026-12-26", rating = badRating))
            )
            assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(bad)) }
        }
    }

    @Test fun rejectsInvalidCategoryAndPartialCoordinatesAndOverflow() {
        val commaCat = BackupDataV3(
            categories = listOf(CategoryEntity("a,b", "Bad", "FF000000"))
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(commaCat)) }

        val badTypeCat = BackupDataV3(
            categories = listOf(CategoryEntity("bad", "Bad", "FF000000", entryType = "INVALID"))
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(badTypeCat)) }

        val partialCoords = BackupDataV3(
            entries = listOf(Entry(id = 1, date = 100L, category = "exercise", latitude = 37.5, longitude = null))
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(partialCoords)) }

        val overflowMinutes = BackupCodec.encode(
            listOf(Entry(id = 1, date = 100L, category = "exercise", minutes = 40_000_000)),
            emptyList()
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(overflowMinutes) }
    }

    @Test fun roundTripsPhotoUrlAndRejectsUnsafeScheme() {
        val withUrl = BackupDataV3(
            entries = listOf(Entry(id = 1, date = 100L, category = "exercise", photoUrl = "https://example.com/p.jpg"))
        )
        assertEquals("https://example.com/p.jpg", BackupCodec.decodeV3(BackupCodec.encodeV3(withUrl)).entries.single().photoUrl)

        val unsafe = BackupDataV3(
            entries = listOf(Entry(id = 1, date = 100L, category = "exercise", photoUrl = "javascript:alert(1)"))
        )
        assertThrows(Exception::class.java) { BackupCodec.decodeV3(BackupCodec.encodeV3(unsafe)) }
    }
}
