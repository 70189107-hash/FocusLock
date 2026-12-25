package com.ashannauman.focuslock.routines

import com.ashannauman.focuslock.data.RoutineSchedule
import com.ashannauman.focuslock.data.RoutineSchedule.ScheduleType
import com.ashannauman.focuslock.services.routines.RoutineTimeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class RoutineTimeCalculatorTest {
    private fun schedule(type: ScheduleType, from: Int, to: Int, vararg days: DayOfWeek) =
        RoutineSchedule(type, from, 0, to, 0, days.toSet())

    // 5 January 2026 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 1, day, hour, minute)

    private fun LocalDateTime.ms() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `daily routine includes its start and excludes its end`() {
        val work = schedule(ScheduleType.DAILY, 9, 17)
        assertFalse(RoutineTimeCalculator.isActiveAt(work, at(5, 8, 59)))
        assertTrue(RoutineTimeCalculator.isActiveAt(work, at(5, 9)))
        assertTrue(RoutineTimeCalculator.isActiveAt(work, at(5, 16, 59)))
        assertFalse(RoutineTimeCalculator.isActiveAt(work, at(5, 17)))
    }

    @Test
    fun `overnight routine runs across midnight`() {
        val night = schedule(ScheduleType.DAILY, 22, 6)
        val window = RoutineTimeCalculator.getSessionWindow(night, at(6, 2))!!
        assertEquals(at(5, 22).ms(), window.startEpochMs)
        assertEquals(at(6, 6).ms(), window.endEpochMs)
        assertFalse(RoutineTimeCalculator.isActiveAt(night, at(6, 12)))
    }

    @Test
    fun `weekly overnight routine belongs to the day it starts on`() {
        val monday = schedule(ScheduleType.WEEKLY, 22, 6, DayOfWeek.MONDAY)
        assertTrue(RoutineTimeCalculator.isActiveAt(monday, at(5, 23)))
        assertTrue(RoutineTimeCalculator.isActiveAt(monday, at(6, 3)))
        assertFalse(RoutineTimeCalculator.isActiveAt(monday, at(5, 3)))
        assertFalse(RoutineTimeCalculator.isActiveAt(monday, at(6, 23)))
    }

    @Test
    fun `next start skips to the following chosen day`() {
        val monday = schedule(ScheduleType.WEEKLY, 9, 17, DayOfWeek.MONDAY)
        assertEquals(at(5, 9).ms(), RoutineTimeCalculator.getNextWindowStartMs(monday, at(5, 8)))
        assertEquals(at(12, 9).ms(), RoutineTimeCalculator.getNextWindowStartMs(monday, at(5, 9)))
        assertNull(
            RoutineTimeCalculator.getNextWindowStartMs(schedule(ScheduleType.WEEKLY, 9, 17), at(5, 8))
        )
    }

    @Test
    fun `manual routine never starts by itself`() {
        val manual = schedule(ScheduleType.MANUAL, 9, 17)
        assertFalse(RoutineTimeCalculator.isActiveAt(manual, at(5, 12)))
        assertNull(RoutineTimeCalculator.getNextWindowStartMs(manual, at(5, 8)))
    }

    @Test
    fun `length of a routine counts across midnight`() {
        val hour = 60 * 60 * 1000L
        assertEquals(8 * hour, RoutineTimeCalculator.getDurationMs(schedule(ScheduleType.DAILY, 9, 17)))
        assertEquals(8 * hour, RoutineTimeCalculator.getDurationMs(schedule(ScheduleType.DAILY, 22, 6)))
    }
}
