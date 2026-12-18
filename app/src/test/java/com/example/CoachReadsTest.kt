package com.example

import com.example.data.coach.*
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.*
import com.example.data.nutrition.MealSlot
import com.example.data.repository.TrendWindow
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRepository
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachReadsTest {
    private val clock = Clock.fixed(Instant.parse("2020-03-01T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.now(clock)
    private val date = today.toString()

    @Test
    fun `every empty read is unknown and does not create records`() = withDatabase { db ->
        val reads = CoachReads(db, clock)
        val before = tableCounts(db)
        val results = listOf(reads.todayPlan(), reads.workout(), reads.mealIdea(), reads.weightTrend(TrendWindow.MONTH),
            reads.missed(), reads.streak(), reads.nutritionStatus(), reads.moodTrend())
        assertTrue(results.toString(), results.all { it is ToolResult.Unknown })
        assertEquals(before, tableCounts(db))
    }

    @Test
    fun `all populated reads stay grounded and do not write`() = withDatabase { db ->
        seedProfile(db)
        db.dailyStateDao().insert(DailyStateEntity(date, "TASKS", 1, true, 2000, 100, 2200, 420))
        db.routineDao().insert(RoutineTemplateEntity(title = "Morning walk", startDate = today.minusDays(1).toString()))
        db.nutritionDao().insertMeal(MealPlanEntity(date = date, slot = "Morning", name = "Oats", time = "08:00 AM", foodsDescription = "",
            approxCalories = 350, proteinGrams = 20, carbsGrams = 0, fatsGrams = 0, isCompleted = true))
        db.waterDao().insertOrUpdateWaterLog(WaterLogEntity(date, 900))
        db.sleepDao().insertOrUpdateSleepLog(SleepLogEntity(date, durationMinutes = 400))
        db.bodyMeasurementDao().insertMeasurement(BodyMeasurementEntity(date = date, weightKg = 73f))
        db.dailyCheckinDao().insertOrUpdateCheckin(DailyCheckinEntity(date = date, timeOfDay = "MORNING", mood = "Okay"))
        WorkoutPlanRepository(db, clock).savePlan(mapOf(7 to PlannedWorkout("", true)))
        val before = tableCounts(db)
        val reads = CoachReads(db, clock)
        val plan = found(reads.todayPlan())
        assertEquals(listOf("Morning walk"), plan.quests.map { it.title })
        assertEquals(1, plan.questsLeft)
        assertEquals(0, plan.mealsLeft)
        assertFalse(plan.workoutLeft)
        assertTrue(found(reads.workout()).restDay)
        assertEquals(MealSlot.LUNCH, found(reads.mealIdea()).suggestion.meal.slot)
        assertEquals(73f, found(reads.weightTrend(TrendWindow.MONTH)).latest?.kg)
        assertEquals(1, found(reads.missed()).total)
        assertEquals(CoachStreak(2, 4, 180, 2), found(reads.streak()))
        val nutrition = found(reads.nutritionStatus())
        assertEquals(CoachMetric(20, 100), nutrition.protein)
        assertEquals(CoachMetric(900, 2200), nutrition.water)
        assertEquals(CoachMetric(400, 420), nutrition.sleep)
        assertEquals(1650, nutrition.calories.remaining)
        assertEquals(CoachMoodTrend(mapOf(CoachMood.OKAY to 1), CoachMood.OKAY, today), found(reads.moodTrend()))
        assertEquals(before, tableCounts(db))
        assertNull(db.dailyStateDao().get(today.minusDays(1).toString()))
    }

    @Test
    fun `three unopened past days count and today does not`() = withDatabase { db ->
        seedProfile(db)
        db.routineDao().insert(RoutineTemplateEntity(title = "Read", startDate = today.minusDays(3).toString()))
        val result = found(CoachReads(db, clock).missed())
        assertEquals(3, result.total)
        assertEquals((1L..3L).map(today::minusDays), result.items.map { it.date })
        assertTrue(db.dailyStateDao().getAll().isEmpty())
    }

    @Test
    fun `misses respect onboarding archive and once dates and cap the list`() = withDatabase { db ->
        seedProfile(db, startDate = today.minusDays(3))
        db.routineDao().insert(RoutineTemplateEntity(title = "Archived", startDate = today.minusDays(10).toString(),
            isActive = false, endDate = today.minusDays(3).toString()))
        db.routineDao().insert(RoutineTemplateEntity(title = "Once", startDate = today.minusDays(1).toString(), recurrence = "ONCE"))
        db.routineDao().insert(RoutineTemplateEntity(title = "Future", startDate = today.plusDays(1).toString()))
        val reads = CoachReads(db, clock)
        assertEquals(listOf(MissedItem(today.minusDays(1), "Once", MissedKind.ROUTINE),
            MissedItem(today.minusDays(3), "Archived", MissedKind.ROUTINE)), found(reads.missed()).items)
        repeat(24) { db.routineDao().insert(RoutineTemplateEntity(title = "Extra $it", startDate = today.minusDays(1).toString())) }
        val capped = found(reads.missed())
        assertEquals(26, capped.total)
        assertEquals(20, capped.items.size)
    }

    @Test
    fun `historical workouts ignore rest and completed days and retain older plan versions`() = withDatabase { db ->
        seedProfile(db)
        val oldClock = Clock.fixed(Instant.parse("2020-02-24T12:00:00Z"), ZoneOffset.UTC)
        WorkoutPlanRepository(db, oldClock).savePlan(mapOf(2 to PlannedWorkout("Strength", false),
            3 to PlannedWorkout("", true), 4 to PlannedWorkout("Mobility", false)))
        db.workoutDao().insertOrUpdateWorkoutSession(WorkoutSessionEntity(date = "2020-02-25", isCompleted = true))
        val reads = CoachReads(db, clock)
        val expected = CoachMissed(listOf(MissedItem(LocalDate.parse("2020-02-27"), "Mobility", MissedKind.WORKOUT)), 1)
        assertEquals(expected, found(reads.missed()))
        WorkoutPlanRepository(db, clock).savePlan(mapOf(4 to PlannedWorkout("", true)))
        assertEquals(expected, found(reads.missed()))
    }

    @Test
    fun `meal ideas share dietary avoidance and use the remaining budget`() = withDatabase { db ->
        seedProfile(db, diet = "Vegan", avoided = "peanut")
        db.dailyStateDao().insert(DailyStateEntity(date, "TASKS", 1, true, 2000, 100, 2200, 420))
        db.nutritionDao().insertProteinLog(ProteinLogEntity(date = date, foodName = "Recorded food", portionDesc = "Meal",
            proteinGrams = 70, calories = 1650))
        val reads = CoachReads(db, clock)
        val idea = found(reads.mealIdea(MealSlot.LUNCH))
        assertFalse(idea.assumesVegetarian)
        assertEquals(DietPreference.VEGAN, idea.suggestion.meal.minDiet)
        assertTrue(idea.suggestion.meal.ingredients.none { it.contains("peanut", true) })
        assertTrue(idea.suggestion.kcal <= 350 + (idea.suggestion.meal.kcal * 0.25f).roundToInt())
        seedProfile(db, diet = "Non-vegetarian", confirmed = false)
        val fallback = found(reads.mealIdea(MealSlot.LUNCH))
        assertTrue(fallback.assumesVegetarian)
        assertTrue(fallback.suggestion.meal.minDiet <= DietPreference.VEGETARIAN)
    }

    private suspend fun seedProfile(db: NewMeDatabase, startDate: LocalDate = today.minusDays(10),
        diet: String = "Vegan", avoided: String = "", confirmed: Boolean = true) {
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Synthetic", startDate = startDate.toString(),
            isOnboarded = true, dietaryPreference = diet, dietConfirmed = confirmed, avoidedFoods = avoided,
            currentStreak = 2, longestStreak = 4, currentXp = 180, currentLevel = 2))
    }

    private fun <T> found(result: ToolResult<T>): T = when (result) {
        is ToolResult.Found -> result.value
        is ToolResult.Unknown -> error("Expected data: ${result.reason}")
    }
}