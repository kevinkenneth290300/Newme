package com.example

import com.example.data.local.entity.DailyStateEntity
import com.example.data.local.entity.MealPlanEntity
import com.example.data.local.entity.ProteinLogEntity
import com.example.data.repository.*
import org.junit.Assert.assertEquals
import org.junit.Test

class CalorieProgressTest {
    private val date = "2026-03-10"
    private val targets = DailyStateEntity(date, "TASKS", 3, true, 2000, 90, 2500, 450)
    private val meal = MealPlanEntity(date = date, slot = "Lunch", name = "Lunch", time = "12:00", foodsDescription = "Rice",
        approxCalories = 520, proteinGrams = 25, carbsGrams = 70, fatsGrams = 12, isCompleted = true)
    private val log = ProteinLogEntity(date = date, foodName = "Beans", portionDesc = "Bowl", proteinGrams = 16, calories = 260)
    private fun records(target: DailyStateEntity?, meals: List<MealPlanEntity> = emptyList(), logs: List<ProteinLogEntity> = emptyList()) =
        DayRecords(target, DayNutrition(meals, logs), DayMovement(null, emptyList(), emptyList()), DayRest(null, null), emptyList())

    @Test fun `only completed meals and calorie logs count`() {
        assertEquals(CalorieProgress(780, 0, 2000, 1220), DailyProgressRules.calories(records(targets, listOf(meal, meal.copy(isCompleted = false)), listOf(log))))
    }

    @Test fun `missing calories are counted separately from the logged total`() {
        assertEquals(CalorieProgress(260, 2, 2000, 1740), DailyProgressRules.calories(records(targets, logs = listOf(log, log.copy(calories = null), log.copy(calories = null)))))
    }

    @Test fun `target is unknown if missing disabled by history or zero`() {
        for (target in listOf(null, targets.copy(targetsKnown = false), targets.copy(calorieTarget = 0))) {
            assertEquals(CalorieProgress(260, 0, null, null), DailyProgressRules.calories(records(target, logs = listOf(log))))
        }
    }

    @Test fun `remaining calories do not become negative`() {
        assertEquals(CalorieProgress(520, 0, 500, 0), DailyProgressRules.calories(records(targets.copy(calorieTarget = 500), listOf(meal))))
    }
}