package com.example.data.coach

import androidx.room.withTransaction
import com.example.data.companion.CompanionTone
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.UserProfileEntity
import com.example.data.nutrition.MacroBudget
import com.example.data.nutrition.MealSelector
import com.example.data.nutrition.MealSlot
import com.example.data.nutrition.MealSuggestion
import com.example.data.nutrition.foodPrefs
import com.example.data.nutrition.recentMealIds
import com.example.data.repository.DailyProgressRepository
import com.example.data.repository.DayRecords
import com.example.data.repository.TrendWindow
import com.example.data.repository.WeightTrend
import com.example.data.repository.WeightTrends
import com.example.data.routine.RoutineSchedule
import com.example.data.workout.WorkoutPlanRules
import com.example.util.DeviceClock
import java.time.Clock
import java.time.LocalDate

sealed interface ToolResult<out T> {
    data class Found<T>(val value: T) : ToolResult<T>
    data class Unknown(val reason: String) : ToolResult<Nothing>
}

data class CoachPlan(val quests: List<CoachQuest>, val meals: List<CoachMeal>, val workout: CoachWorkout) {
    val questsLeft: Int get() = quests.count { !it.done }
    val mealsLeft: Int get() = meals.count { !it.done }
    val workoutLeft: Boolean get() = workout.planned?.isRest == false && !workout.done
}

data class CoachMealIdea(val suggestion: MealSuggestion, val assumesVegetarian: Boolean, val partialCalories: Boolean)
enum class MissedKind { ROUTINE, WORKOUT }
data class MissedItem(val date: LocalDate, val title: String, val kind: MissedKind)
data class CoachMissed(val items: List<MissedItem>, val total: Int)
data class CoachMoodTrend(val counts: Map<CoachMood, Int>, val latest: CoachMood, val date: LocalDate)

class CoachReads(private val database: NewMeDatabase, private val clock: Clock = DeviceClock()) {
    private val context = CoachContextBuilder(database, clock)
    private val progress = DailyProgressRepository(database)

    internal suspend fun questChoices(date: LocalDate): List<CoachQuest> = database.withTransaction {
        context.quests(progress.records(date.toString()), date)
    }

    internal suspend fun savedTone(): CompanionTone = profile()?.let { CoachProfile.from(it, null).tone } ?: CompanionTone.BALANCED

    suspend fun todayPlan(): ToolResult<CoachPlan> = readToday { date, records ->
        val plan = CoachPlan(context.quests(records, date), coachMeals(records), context.workout(records, date))
        if (plan.quests.isEmpty() && plan.meals.isEmpty() && plan.workout.planned == null && !plan.workout.done) {
            ToolResult.Unknown("Nothing is planned or completed for today yet.")
        } else ToolResult.Found(plan)
    }

    suspend fun workout(): ToolResult<CoachWorkout> = readToday { date, records ->
        val workout = context.workout(records, date)
        if (workout.planned == null && records.movement.workout == null && workout.weekDone == 0 && workout.weekTarget == null) {
            ToolResult.Unknown("No workout plan or session recorded yet.")
        } else ToolResult.Found(workout)
    }

    suspend fun mealIdea(slot: MealSlot? = null): ToolResult<CoachMealIdea> = readToday { date, records ->
        val profile = profile()?.let { CoachProfile.from(it, database.settingsDao().get()) }
        val nutrition = nutrition(records)
        val remainingKcal = nutrition.calories.remaining
        val proteinTarget = nutrition.protein.target
        if (profile == null || remainingKcal == null || proteinTarget == null) {
            return@readToday ToolResult.Unknown("I don't have your calorie and protein targets yet.")
        }
        val filled = records.nutrition.meals.mapNotNull { MealSlot.fromStored(it.slot) }.toSet()
        val next = slot ?: MealSlot.entries.firstOrNull { it != MealSlot.SNACK && it !in filled }
            ?: return@readToday ToolResult.Unknown("All main meals are planned. Choose a meal for another idea.")
        val budget = MacroBudget(remainingKcal.coerceAtLeast(150), (proteinTarget - (nutrition.protein.logged ?: 0)).coerceAtLeast(5))
        val prefs = profile.foodPrefs()
        val recent = database.nutritionDao().recentMealIds(date)
        val excluded = hashSetOf<String>()
        var idea = MealSelector.suggest(next, budget, prefs, recent, date, excluded)
        while (idea != null && !MealSelector.fitsWithinOneStep(idea, budget)) {
            excluded += idea.meal.id
            idea = MealSelector.suggest(next, budget, prefs, recent, date, excluded)
        }
        if (idea == null) ToolResult.Unknown("No meal idea fits your preferences and remaining targets.")
        else ToolResult.Found(CoachMealIdea(idea, !profile.dietConfirmed, nutrition.calories.itemsWithoutCalories > 0))
    }

    suspend fun weightTrend(window: TrendWindow): ToolResult<WeightTrend> = database.withTransaction {
        val today = LocalDate.now(clock)
        val measurements = database.bodyMeasurementDao().getMeasurementsBetween(today.minusDays(window.days - 1L).toString(), today.toString())
        val trend = WeightTrends.compute(measurements, today, window, profile()?.targetWeightKg)
        if (trend.latest == null) ToolResult.Unknown("No weight logged yet") else ToolResult.Found(trend)
    }

    /** Derived on the fly. Release D's commitment ledger will replace the source, not this interface. */
    suspend fun missed(days: Int = 7): ToolResult<CoachMissed> = database.withTransaction {
        if (days !in 1..366) return@withTransaction ToolResult.Unknown("Choose a lookback of 1 to 366 days.")
        val start = profile()?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return@withTransaction ToolResult.Unknown("I don't know when you started yet.")
        val today = LocalDate.now(clock)
        val from = maxOf(start, today.minusDays(days.toLong()))
        val yesterday = today.minusDays(1)
        if (from > yesterday) return@withTransaction ToolResult.Found(CoachMissed(emptyList(), 0))
        val fromDate = from.toString()
        val toDate = yesterday.toString()
        val routines = database.routineDao().getAll()
        val completions = database.routineDao().completionsBetween(fromDate, toDate).groupBy({ it.date }, { it.templateId })
            .mapValues { (_, ids) -> ids.toHashSet() }
        val plans = database.workoutPlanDao().getAll()
        val workoutsDone = database.workoutDao().completedDatesBetween(fromDate, toDate).toHashSet()
        val items = mutableListOf<MissedItem>()
        var total = 0
        fun add(date: LocalDate, title: String, kind: MissedKind) {
            total++
            if (items.size < 20) items += MissedItem(date, title, kind)
        }
        var date = yesterday
        while (date >= from) {
            val stored = date.toString()
            val done = completions[stored].orEmpty()
            routines.filter { it.id !in done && RoutineSchedule.isDue(it, date) }.forEach { add(date, it.title, MissedKind.ROUTINE) }
            val plan = WorkoutPlanRules.plannedFor(plans, date)
            if (plan != null && !plan.isRest && stored !in workoutsDone) add(date, plan.title, MissedKind.WORKOUT)
            date = date.minusDays(1)
        }
        ToolResult.Found(CoachMissed(items, total))
    }

    suspend fun streak(): ToolResult<CoachStreak> = profile()?.let {
        ToolResult.Found(CoachStreak(it.currentStreak, it.longestStreak, it.currentXp, it.currentLevel))
    } ?: ToolResult.Unknown("No progress profile yet.")

    suspend fun nutritionStatus(): ToolResult<CoachNutrition> = readToday { _, records ->
        val nutrition = nutrition(records)
        if (listOf(nutrition.protein, nutrition.water, nutrition.sleep).none { it.logged != null || it.target != null } &&
            nutrition.calories.target == null && nutrition.calories.consumed == 0 && nutrition.calories.itemsWithoutCalories == 0) {
            ToolResult.Unknown("No nutrition targets or logs for today yet.")
        } else ToolResult.Found(nutrition)
    }

    suspend fun moodTrend(days: Int = 7): ToolResult<CoachMoodTrend> = database.withTransaction {
        if (days !in 1..366) return@withTransaction ToolResult.Unknown("Choose a lookback of 1 to 366 days.")
        val today = LocalDate.now(clock)
        val from = today.minusDays(days - 1L).toString()
        val end = today.toString()
        val moods = context.moods(from, end, database.daySummaryDao().between(from, end))
        val latest = moods.entries.lastOrNull() ?: return@withTransaction ToolResult.Unknown("No mood recorded in that window yet.")
        ToolResult.Found(CoachMoodTrend(moods.values.groupingBy { it }.eachCount(), latest.value, LocalDate.parse(latest.key)))
    }

    private suspend fun profile(): UserProfileEntity? = database.userProfileDao().getUserProfileDirect()?.takeIf { it.isOnboarded }

    private suspend fun <T> readToday(read: suspend (LocalDate, DayRecords) -> T): T = database.withTransaction {
        val date = LocalDate.now(clock)
        read(date, progress.records(date.toString()))
    }
}