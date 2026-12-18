package com.example.data.workout

import com.example.data.local.entity.WorkoutPlanDayEntity
import java.time.LocalDate

data class PlannedWorkout(val title: String, val isRest: Boolean)

object WorkoutPlanRules {
    fun plannedFor(rows: List<WorkoutPlanDayEntity>, date: LocalDate): PlannedWorkout? {
        val dateKey = date.toString()
        return rows.filter { it.weekday == date.dayOfWeek.value && it.effectiveFrom <= dateKey }
            .maxByOrNull { it.effectiveFrom }?.let(::asWorkout)
    }

    internal fun asWorkout(row: WorkoutPlanDayEntity): PlannedWorkout? =
        if (row.isRest || row.title.isNotBlank()) PlannedWorkout(row.title, row.isRest) else null

    fun suggestLayout(workoutsPerWeek: Int): Map<Int, PlannedWorkout> {
        val sessions = when (workoutsPerWeek) {
            2 -> mapOf(1 to "Full body", 4 to "Full body")
            3 -> mapOf(1 to "Full body", 3 to "Full body", 5 to "Full body")
            4 -> mapOf(1 to "Upper body", 2 to "Lower body", 4 to "Upper body", 5 to "Lower body")
            5 -> mapOf(1 to "Push", 2 to "Pull", 3 to "Legs", 5 to "Upper body", 6 to "Lower body")
            6 -> mapOf(1 to "Push", 2 to "Pull", 3 to "Legs", 4 to "Push", 5 to "Pull", 6 to "Legs")
            else -> return emptyMap()
        }
        return (1..7).associateWith { weekday -> sessions[weekday]?.let { PlannedWorkout(it, false) } ?: PlannedWorkout("", true) }
    }

    internal fun monday(date: LocalDate): LocalDate = date.minusDays(date.dayOfWeek.value - 1L)
}