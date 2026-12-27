package com.ashannauman.focuslock.ui

import com.ashannauman.focuslock.ui.kit.DialUnit
import com.ashannauman.focuslock.ui.kit.MAX_SESSION_MINUTES
import com.ashannauman.focuslock.ui.kit.clockText
import com.ashannauman.focuslock.ui.kit.minutesLeft
import com.ashannauman.focuslock.ui.whitelist.canToggle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationsTest {
    @Test
    fun clockAddsHoursOnlyWhenNeeded() {
        assertEquals("00:05", clockText(5_900))
        assertEquals("59:59", clockText(3_599_000))
        assertEquals("1:00:00", clockText(3_600_000))
        assertEquals("23:59:59", clockText(86_399_000))
    }

    @Test
    fun minutesRoundUp() {
        assertEquals(0, minutesLeft(0))
        assertEquals(1, minutesLeft(1))
        assertEquals(10_080, minutesLeft(MAX_SESSION_MINUTES * 60_000L))
    }

    @Test
    fun dialMovesInWholeStepsAndKeepsSmallerUnits() {
        val max = MAX_SESSION_MINUTES
        assertEquals(31, DialUnit.MINUTES.snap(30, 31.2f, max))
        assertEquals(90 + 120, DialUnit.HOURS.snap(90, 90 + 125f, max))
        assertEquals(1740 + 2 * 1440, DialUnit.DAYS.snap(1740, 1740 + 2 * 1440 + 100f, max))
    }

    @Test
    fun lessThanOneStepIsDropped() {
        val max = MAX_SESSION_MINUTES
        assertEquals(1440, DialUnit.DAYS.move(30, 1, max))
        assertEquals(60, DialUnit.HOURS.move(30, 1, max))
        assertEquals(0, DialUnit.DAYS.move(30, -1, max))
        assertEquals(30, DialUnit.DAYS.snap(30, 200f, max))
    }

    @Test
    fun dialStopsAtBothEnds() {
        val max = MAX_SESSION_MINUTES
        assertEquals(7 * 24 * 60, DialUnit.DAYS.snap(90, max.toFloat(), max))
        assertEquals(0, DialUnit.HOURS.snap(30, 0f - 60f, max))
    }

    @Test
    fun strictSessionsOnlyAllowRemoving() {
        assertTrue(canToggle(isWhitelisted = true, isEssential = false, isStrictSession = true))
        assertFalse(canToggle(isWhitelisted = false, isEssential = false, isStrictSession = true))
        assertTrue(canToggle(isWhitelisted = true, isEssential = false, isStrictSession = false))
        assertTrue(canToggle(isWhitelisted = false, isEssential = false, isStrictSession = false))
    }

    @Test
    fun strictSessionsKeepWhatThePhoneNeeds() {
        assertFalse(canToggle(isWhitelisted = true, isEssential = true, isStrictSession = true))
        assertTrue(canToggle(isWhitelisted = true, isEssential = true, isStrictSession = false))
    }
}
