package com.example.data.nutrition

import com.example.data.coach.CoachProfile
import com.example.data.coach.DietPreference
import com.example.data.local.dao.NutritionDao
import java.time.LocalDate

internal fun CoachProfile.foodPrefs() = FoodPrefs(if (dietConfirmed) diet else DietPreference.VEGETARIAN, avoidedFoods)

internal suspend fun NutritionDao.recentMealIds(day: LocalDate): List<String> =
    getMealsBetween(day.minusDays(3).toString(), day.minusDays(1).toString()).mapNotNull { MealCatalogue.idFor(it.name) }