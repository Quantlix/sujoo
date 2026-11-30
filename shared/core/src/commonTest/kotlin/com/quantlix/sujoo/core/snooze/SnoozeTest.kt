package com.quantlix.sujoo.core.snooze

import com.quantlix.sujoo.core.utc
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The prayer-day model's worked example: Asr ends at 17:05. */
class SnoozeTest {
    private val end = utc(2026, 11, 26, 17, 5)

    @Test
    fun onlyDurationsThatEndBeforeTheWindowAreOffered() {
        assertEquals(listOf(10, 30, 60), snoozeOptions(utc(2026, 11, 26, 16, 0), end))
        assertEquals(listOf(10), snoozeOptions(utc(2026, 11, 26, 16, 40), end))
        assertEquals(emptyList(), snoozeOptions(utc(2026, 11, 26, 16, 55), end))
        // Exactly ten minutes left offers nothing; one millisecond more offers ten.
        assertEquals(emptyList(), snoozeOptions(end - 600_000, end))
        assertEquals(listOf(10), snoozeOptions(end - 600_001, end))
    }

    @Test
    fun aStaleTapIsDowngradedOrRefused() {
        assertEquals(30, resolveSnooze(utc(2026, 11, 26, 16, 0), 30, end))
        assertEquals(10, resolveSnooze(utc(2026, 11, 26, 16, 45), 30, end))
        assertNull(resolveSnooze(utc(2026, 11, 26, 16, 56), 10, end))
    }

    /** Whatever is tapped and whenever, nothing is ever scheduled at or after the window end. */
    @Test
    fun noDecisionEverReachesTheWindowEnd() {
        for (minutesLeft in 0..90) {
            for (seconds in listOf(0, 1, 59)) {
                val now = end - minutesLeft * 60_000L - seconds * 1000L
                for (requested in SNOOZE_MINUTES) {
                    val minutes = resolveSnooze(now, requested, end) ?: continue
                    assertTrue(now + minutes * 60_000L < end, "$minutesLeft min ${seconds}s left, tapped $requested")
                }
            }
        }
    }
}
