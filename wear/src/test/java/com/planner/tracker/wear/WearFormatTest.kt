package com.planner.tracker.wear

import com.planner.tracker.wear.presentation.formatDurationShort
import org.junit.Assert.assertEquals
import org.junit.Test

class WearFormatTest {
    @Test fun formatsShortDurations() {
        assertEquals("0분", formatDurationShort(-10))
        assertEquals("0분", formatDurationShort(0))
        assertEquals("45초", formatDurationShort(45))
        assertEquals("1분", formatDurationShort(60))
        assertEquals("1시간", formatDurationShort(3600))
        assertEquals("1시간 5분", formatDurationShort(3900))
    }
}
