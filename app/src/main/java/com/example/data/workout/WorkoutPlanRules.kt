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
}