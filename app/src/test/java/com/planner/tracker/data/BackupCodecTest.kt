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
}
