package com.example.data.coach

import androidx.room.withTransaction
import com.example.data.companion.RecoveryRules
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.DaySummaryEntity
import com.example.data.model.NutritionGoal
import com.example.data.repository.DailyGoalProgress
import com.example.data.repository.DailyProgressRepository
import com.example.data.repository.DailyProgressRules
import com.example.data.repository.DayRecords
import com.example.data.repository.TrendWindow
import com.example.data.repository.WeightTrends
import com.example.data.routine.RoutineSchedule
import com.example.data.workout.WorkoutPlanRepository
import com.example.util.DeviceClock
import java.time.Clock
import java.time.LocalDate

class CoachContextBuilder(private val database: NewMeDatabase, private val clock: Clock = DeviceClock()) {
    private val progress = DailyProgressRepository(database)
    private val planner = WorkoutPlanRepository(database, clock)

    suspend fun build(date: LocalDate = LocalDate.now(clock)): CoachContext = database.withTransaction {
        val today = date.toString()
        val from = date.minusDays(6).toString()
        val user = database.userProfileDao().getUserProfileDirect()?.takeIf { it.isOnboarded }
        val profile = user?.let { CoachProfile.from(it, database.settingsDao().get()) }
        val records = progress.records(today)
        val questList = quests(records, date)
        val nutrition = nutrition(records)
        val summaries = database.daySummaryDao().between(from, today)
        val moods = moods(from, today, summaries)
        val measurements = database.bodyMeasurementDao().getMeasurementsBetween(date.minusDays(29).toString(), today)
        val week = WeightTrends.compute(measurements, date, TrendWindow.WEEK, profile?.targetWeightKg)
        val month = WeightTrends.compute(measurements, date, TrendWindow.MONTH, profile?.targetWeightKg)
        val name = profile?.name?.trim()?.takeWhile { !it.isWhitespace() }?.take(80)?.takeIf(String::isNotEmpty)
        val savedGoal = user?.primaryGoal?.let { stored -> runCatching { NutritionGoal.fromStored(stored) }.getOrNull() }
        val signals = profile?.let {
            CoachSignals(if (it.dietConfirmed) it.diet else null, it.tone, savedGoal,
                fixedChoice(it.reason, "Health", "Energy", "Calm", "Growth"),
                fixedChoice(it.workType, "Physical", "Flexible"))
        }
        CoachContext(
            date, name, questList.take(25).map { it.copy(title = it.title.take(40)) }, questList.size, questList.count { !it.done },
            coachMeals(records),
            DailyProgressRules.goal(records).takeIf(DailyGoalProgress::available), nutrition, workout(records, date), week, month,
            user?.let { CoachStreak(it.currentStreak, it.longestStreak, it.currentXp, it.currentLevel) },
            summaries.map { CoachDay(it.date, it.goalMet, it.tasksDone, it.tasksTotal, it.xpEarned, moods[it.date]) },
            moods.values.groupingBy { it }.eachCount(), moods.values.lastOrNull(),
            user?.let { RecoveryRules.isActive(database.recoveryDao().getLog(today)) }, signals,
            buildList {
                if (name == null) add("name")
                if (month.latest == null) add("weight")
                if (moods.isEmpty()) add("mood")
                if (signals?.diet == null) add("diet")
                if (signals?.reason == null) add("reason")
                if (signals?.workType == null) add("work type")
                if (nutrition.calories.target == null) add("calorie target")
                if (nutrition.protein.target == null) add("protein target")
                if (nutrition.water.target == null) add("water target")
                if (nutrition.sleep.target == null) add("sleep target")
                add("wake time")
                add("bedtime")
            }
        )
    }

    internal suspend fun quests(records: DayRecords, date: LocalDate): List<CoachQuest> {
        val completed = database.routineDao().completions(date.toString()).mapTo(hashSetOf()) { it.templateId }
        val routines = database.routineDao().getAll().filter { RoutineSchedule.isDue(it, date) }
            .map { CoachQuest(it.id, CoachQuestKind.ROUTINE, it.title, it.id in completed) }
        return routines + records.tasks.map { CoachQuest(it.id, CoachQuestKind.CHECKLIST, it.title, it.isCompleted) }
    }

    internal suspend fun workout(records: DayRecords, date: LocalDate): CoachWorkout {
        val week = planner.weekProgress(date)
        val weekTarget = week.target.takeIf { it > 0 && database.userProfileDao().getUserProfileDirect()?.isOnboarded == true }
        return CoachWorkout(planner.plannedFor(date), records.movement.workout?.isCompleted == true,
            week.completed, weekTarget)
    }

    internal suspend fun moods(from: String, to: String, summaries: List<DaySummaryEntity>): Map<String, CoachMood> {
        val cached = summaries.mapNotNull { summary -> CoachMood.parse(summary.mood)?.let { summary.date to it } }
        val current = database.dailyCheckinDao().moodsBetween(from, to).mapNotNull { checkin ->
            CoachMood.parse(checkin.mood)?.let { checkin.date to it }
        }.distinctBy { it.first }
        return (cached + current).toMap().toSortedMap()
    }

    private fun fixedChoice(value: String?, vararg options: String): String? = options.firstOrNull { it.equals(value, ignoreCase = true) }
}

internal fun coachMeals(records: DayRecords): List<CoachMeal> = records.nutrition.meals.map {
    CoachMeal(it.slot.take(32), it.name.take(80), it.approxCalories.takeIf { kcal -> kcal > 0 }, it.isCompleted)
}

internal fun nutrition(records: DayRecords): CoachNutrition {
    val known = records.targets?.takeIf { it.targetsKnown }
    val proteinLogs = records.nutrition.protein
    val meals = records.nutrition.meals.filter { it.isCompleted }
    val protein = (proteinLogs.sumOf { it.proteinGrams.coerceAtLeast(0).toLong() } +
        meals.sumOf { it.proteinGrams.coerceAtLeast(0).toLong() }).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return CoachNutrition(
        CoachMetric(protein.takeIf { proteinLogs.isNotEmpty() || meals.isNotEmpty() }, known?.proteinTargetGrams?.takeIf { it > 0 }),
        CoachMetric(records.rest.water?.amountMl, known?.waterTargetMl?.takeIf { it > 0 }),
        CoachMetric(records.rest.sleep?.durationMinutes, known?.sleepTargetMinutes?.takeIf { it > 0 }),
        DailyProgressRules.calories(records)
    )
}