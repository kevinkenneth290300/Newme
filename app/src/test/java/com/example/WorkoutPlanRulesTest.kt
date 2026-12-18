package com.example

import com.example.data.local.entity.WorkoutPlanDayEntity
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRules
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WorkoutPlanRulesTest {
    @Test fun `weekday lookup chooses the latest applicable version`() {
        val monday = LocalDate.of(2020, 3, 2)
        val rows = listOf(WorkoutPlanDayEntity(1, "2020-03-05", "Upper body", false),
            WorkoutPlanDayEntity(3, "2020-02-01", "", true), WorkoutPlanDayEntity(1, "2020-02-24", "Full body", false))
        assertEquals(PlannedWorkout("Full body", false), WorkoutPlanRules.plannedFor(rows, monday))
        assertEquals(PlannedWorkout("Upper body", false), WorkoutPlanRules.plannedFor(rows, monday.plusWeeks(1)))
        assertEquals(PlannedWorkout("", true), WorkoutPlanRules.plannedFor(rows, monday.plusDays(2)))
        assertNull(WorkoutPlanRules.plannedFor(rows, monday.plusDays(1)))
        assertNull(WorkoutPlanRules.plannedFor(rows, monday.minusWeeks(2)))
        val cleared = rows + WorkoutPlanDayEntity(1, "2020-03-10", "", false)
        assertNull(WorkoutPlanRules.plannedFor(cleared, monday.plusWeeks(2)))
    }

    @Test fun `suggested layouts have exact training days and rest everywhere else`() {
        val expected = mapOf(2 to listOf(1, 4), 3 to listOf(1, 3, 5), 4 to listOf(1, 2, 4, 5),
            5 to listOf(1, 2, 3, 5, 6), 6 to listOf(1, 2, 3, 4, 5, 6))
        for ((target, trainingDays) in expected) {
            val actual = WorkoutPlanRules.suggestLayout(target)
            assertEquals((1..7).toSet(), actual.keys)
            assertEquals(trainingDays, actual.filterValues { !it.isRest }.keys.toList())
            assertTrue(actual.values.all { it.isRest == it.title.isEmpty() })
        }
        assertEquals(listOf("Push", "Pull", "Legs", "Upper body", "Lower body"),
            WorkoutPlanRules.suggestLayout(5).values.filterNot { it.isRest }.map { it.title })
        for (target in listOf(-1, 0, 1, 7, 8)) assertTrue(WorkoutPlanRules.suggestLayout(target).isEmpty())
    }
}