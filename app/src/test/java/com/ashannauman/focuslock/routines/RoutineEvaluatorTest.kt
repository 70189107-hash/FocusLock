package com.ashannauman.focuslock.routines

import com.ashannauman.focuslock.data.Routine
import com.ashannauman.focuslock.data.RoutineSchedule
import com.ashannauman.focuslock.data.RoutineSchedule.ScheduleType
import com.ashannauman.focuslock.services.routines.RoutineEvaluator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class RoutineEvaluatorTest {
    private val noon = LocalDateTime.of(2026, 1, 5, 12, 0)

    private fun routine(id: String, enabled: Boolean = true, type: ScheduleType = ScheduleType.DAILY, to: Int = 17) =
        Routine(id, id, enabled, RoutineSchedule(type, 9, 0, to, 0), emptyList())

    @Test
    fun `starts only what is due, switched on and not already running`() {
        val routines = listOf(
            routine("due"), routine("off", enabled = false), routine("manual", type = ScheduleType.MANUAL),
            routine("over", to = 11), routine("running")
        )
        val started = RoutineEvaluator.findRoutinesToActivate(routines, setOf("running"), noon)
        assertEquals(listOf("due"), started.map { it.routine.id })
    }
}
