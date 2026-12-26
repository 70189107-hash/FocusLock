package com.ashannauman.focuslock.data

import kotlinx.serialization.Serializable

@Serializable
enum class SessionType { SIMPLE, POMODORO }

@Serializable
enum class PhaseType { FOCUS, SHORT_BREAK, LONG_BREAK }

@Serializable
data class BlockEvent(
    val packageName: String,
    val timestamp: Long,
    val reason: String
)

@Serializable
data class PhaseEntry(
    val type: PhaseType,
    val startTimestamp: Long,
    val endTimestamp: Long = 0L,
    val plannedDuration: Long,
    val actualDuration: Long = 0L,
    val isCompleted: Boolean = false,
    val blockEvents: List<BlockEvent> = emptyList()
)

@Serializable
data class FocusSession(
    val id: String,
    val startTimestamp: Long,
    val endTimestamp: Long = 0L,
    val sessionType: SessionType,
    val isCompleted: Boolean = false,
    val phases: List<PhaseEntry> = emptyList()
) {
    val totalFocusTime: Long
        get() = phases.filter { it.type == PhaseType.FOCUS }.sumOf { it.actualDuration }

    /** The part of the focus time that falls inside [range], for sessions that run past midnight. */
    fun focusTimeIn(range: LongRange): Long = phases.filter { it.type == PhaseType.FOCUS }.sumOf {
        val from = maxOf(it.startTimestamp, range.first)
        val to = minOf(it.startTimestamp + it.actualDuration, range.last + 1)
        (to - from).coerceAtLeast(0L)
    }

    fun overlaps(range: LongRange): Boolean =
        startTimestamp <= range.last && maxOf(startTimestamp, endTimestamp) >= range.first

    val totalBlockEvents: Int
        get() = phases.sumOf { it.blockEvents.size }

    val completedCycles: Int
        get() = phases.count { it.type == PhaseType.FOCUS && it.isCompleted }
}
