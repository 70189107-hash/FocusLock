package com.ashannauman.focuslock.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionTest {
    private val hour = 3_600_000L
    private val day = 24 * hour
    private fun dayRange(n: Int) = n * day until (n + 1) * day

    /** Three days of focus from noon on day 0. */
    private val long = FocusSession(
        "a", 12 * hour, 12 * hour + 3 * day, SessionType.SIMPLE, true,
        listOf(PhaseEntry(PhaseType.FOCUS, 12 * hour, 12 * hour + 3 * day, 3 * day, 3 * day, true))
    )

    @Test
    fun longSessionIsSharedOverItsDays() {
        assertEquals(listOf(12L, 24L, 24L, 12L, 0L), (0..4).map { long.focusTimeIn(dayRange(it)) / hour })
        assertEquals(long.totalFocusTime, long.focusTimeIn(0 until 4 * day))
    }

    @Test
    fun longSessionIsListedOnEachOfItsDays() {
        assertTrue((0..3).all { long.overlaps(dayRange(it)) })
        assertFalse(long.overlaps(dayRange(4)))
    }

    @Test
    fun breaksDontCount() {
        val session = FocusSession(
            "b", 0, 2 * hour, SessionType.POMODORO, true,
            listOf(
                PhaseEntry(PhaseType.FOCUS, 0, hour, hour, hour, true),
                PhaseEntry(PhaseType.SHORT_BREAK, hour, 2 * hour, hour, hour, true)
            )
        )
        assertEquals(hour, session.focusTimeIn(dayRange(0)))
    }
}
