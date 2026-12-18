package com.example.data.workout

import androidx.room.withTransaction
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.WorkoutPlanDayEntity
import com.example.util.DeviceClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

data class WorkoutWeekProgress(val completed: Int, val target: Int)

class WorkoutPlanRepository(private val database: NewMeDatabase, private val clock: Clock = DeviceClock()) {
    private val dao = database.workoutPlanDao()
    val plan: Flow<List<WorkoutPlanDayEntity>> = dao.observeAll().map(::latestRows)

    suspend fun plannedFor(date: LocalDate): PlannedWorkout? = WorkoutPlanRules.plannedFor(dao.getAll(), date)

    fun observeWeek(date: LocalDate): Flow<Map<Int, PlannedWorkout>> = dao.observeAll().map { rows ->
        val monday = WorkoutPlanRules.monday(date)
        (1..7).mapNotNull { weekday ->
            WorkoutPlanRules.plannedFor(rows, monday.plusDays(weekday - 1L))?.let { weekday to it }
        }.toMap()
    }

    suspend fun savePlan(days: Map<Int, PlannedWorkout?>) = database.withTransaction {
        require(days.keys.all { it in 1..7 }) { "Choose a valid weekday." }
        require(days.values.all { it == null || it.isRest || it.title.trim().length in 1..80 }) { "Enter a workout title of 1 to 80 characters." }
        val latest = latestRows(dao.getAll()).associateBy { it.weekday }
        val today = LocalDate.now(clock)
        val effective = if (latest.isEmpty()) today else today.plusDays(1)
        for ((weekday, proposed) in days.toSortedMap()) {
            val workout = proposed?.let { if (it.isRest) PlannedWorkout("", true) else it.copy(title = it.title.trim()) }
            val previous = latest[weekday]?.let(WorkoutPlanRules::asWorkout)
            if (workout != previous) {
                dao.insert(WorkoutPlanDayEntity(weekday, effective.toString(), workout?.title.orEmpty(), workout?.isRest == true))
            }
        }
    }

    suspend fun weekProgress(date: LocalDate): WorkoutWeekProgress = database.withTransaction {
        val monday = WorkoutPlanRules.monday(date)
        val count = database.workoutDao().completedDatesBetween(monday.toString(), monday.plusDays(6).toString()).size
        WorkoutWeekProgress(count, database.userProfileDao().getUserProfileDirect()?.weeklyWorkoutsTarget ?: 0)
    }

    private fun latestRows(rows: List<WorkoutPlanDayEntity>): List<WorkoutPlanDayEntity> =
        rows.groupBy { it.weekday }.values.map { versions -> versions.maxBy { it.effectiveFrom } }.sortedBy { it.weekday }
}