package com.example.data.nutrition

import com.example.data.coach.DietPreference
import com.example.data.local.entity.MealPlanEntity
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class FoodPrefs(val diet: DietPreference, val avoided: List<String> = emptyList())
data class MacroBudget(val kcal: Int, val protein: Int)

data class MealSuggestion(val meal: CatalogMeal, val servings: Float) {
    val kcal: Int get() = (meal.kcal * servings).roundToInt()
    val protein: Int get() = (meal.protein * servings).roundToInt()

    fun toEntity(date: String): MealPlanEntity = MealPlanEntity(
        date = date, slot = meal.slot.stored, name = meal.name, time = meal.slot.time,
        foodsDescription = "${servings.toString().removeSuffix(".0")} servings (per serving: ${meal.foods})",
        approxCalories = kcal, proteinGrams = protein, carbsGrams = (meal.carbs * servings).roundToInt(),
        fatsGrams = (meal.fat * servings).roundToInt(), source = SUGGESTED_PLAN
    )

    companion object {
        const val SUGGESTED_PLAN = "Suggested Plan"
    }
}

object MealSelector {
    private val servingSizes = listOf(0.75f, 1f, 1.25f, 1.5f)

    internal fun fitsWithinOneStep(suggestion: MealSuggestion, budget: MacroBudget): Boolean =
        suggestion.kcal <= budget.kcal.toLong() + (suggestion.meal.kcal * (servingSizes[1] - servingSizes[0])).roundToInt()

    fun suggest(slot: MealSlot, budget: MacroBudget, prefs: FoodPrefs, recentIds: List<String>, date: LocalDate,
        exclude: Set<String> = emptySet()): MealSuggestion? {
        val scored = candidates(slot, prefs, recentIds, exclude).map { meal ->
            val closest = closestServing(meal, budget)
            closest to score(closest, budget)
        }
        val best = scored.minOfOrNull { it.second } ?: return null
        val comparable = scored.filter { it.second <= best * 1.10 + 1e-8 }.sortedBy { it.first.meal.id }
        return comparable[Math.floorMod(date.toEpochDay(), comparable.size.toLong()).toInt()].first
    }

    fun planDay(date: LocalDate, calorieTarget: Int, proteinTarget: Int, prefs: FoodPrefs, recentIds: List<String>): List<MealSuggestion> {
        if (calorieTarget <= 0) return emptyList()
        val planned = MealSlot.entries.filterNot { it == MealSlot.SNACK }.mapNotNull { slot ->
            suggest(slot, MacroBudget((calorieTarget * slot.share).roundToInt(), (proteinTarget * slot.share).roundToInt()), prefs, recentIds, date)
        }.toMutableList()
        if (planned.sumOf { it.protein } < proteinTarget * 0.9) {
            suggest(MealSlot.SNACK, MacroBudget((calorieTarget * MealSlot.SNACK.share).roundToInt(),
                (proteinTarget - planned.sumOf { it.protein }).coerceAtLeast(0)), prefs, recentIds, date)?.let(planned::add)
        }
        if (planned.isEmpty()) return emptyList()
        val fitted = fitDailyBudget(planned, calorieTarget, proteinTarget)
        fun error(meals: List<MealSuggestion>) = abs(meals.sumOf { it.kcal }.toLong() - calorieTarget)
        if (error(fitted) <= 0.10 * calorieTarget) return fitted

        var best = fitted
        for ((index, nominal) in planned.withIndex()) {
            val slot = nominal.meal.slot
            val budget = MacroBudget((calorieTarget * slot.share).roundToInt(), (proteinTarget * slot.share).roundToInt())
            val alternatives = candidates(slot, prefs, recentIds).filterNot { it.id == nominal.meal.id }
                .map { closestServing(it, budget) }.sortedBy { score(it, budget) }
            for (alternative in alternatives) {
                val adjusted = planned.toMutableList().apply { set(index, alternative) }
                val replacement = fitDailyBudget(adjusted, calorieTarget, proteinTarget)
                if (error(replacement) <= 0.10 * calorieTarget) return replacement
                if (error(replacement) < error(best)) best = replacement
            }
        }
        return best
    }

    private fun candidates(slot: MealSlot, prefs: FoodPrefs, recentIds: List<String>, exclude: Set<String> = emptySet()): List<CatalogMeal> {
        val avoided = prefs.avoided.map { it.trim() }.filter(String::isNotEmpty)
        val eligible = MealCatalogue.all.filter { meal ->
            meal.slot == slot && meal.minDiet <= prefs.diet && meal.id !in exclude && avoided.none { word ->
                meal.name.contains(word, ignoreCase = true) || meal.ingredients.any { it.contains(word, ignoreCase = true) }
            }
        }
        val recent = recentIds.toSet()
        return eligible.filterNot { it.id in recent }.ifEmpty { eligible }
    }

    private fun closestServing(meal: CatalogMeal, budget: MacroBudget): MealSuggestion =
        servingSizes.map { MealSuggestion(meal, it) }.minBy { score(it, budget) }

    private fun score(suggestion: MealSuggestion, budget: MacroBudget): Double =
        abs(suggestion.kcal.toDouble() - budget.kcal) / budget.kcal.coerceAtLeast(100) +
            0.22 * (budget.protein - suggestion.protein).coerceAtLeast(0) / budget.protein.coerceAtLeast(1)

    private fun fitDailyBudget(planned: List<MealSuggestion>, calorieTarget: Int, proteinTarget: Int): List<MealSuggestion> {
        val selected = mutableListOf<MealSuggestion>()
        var best = planned.toList()
        var bestScore = Double.POSITIVE_INFINITY
        fun visit(index: Int, kcal: Int, protein: Int, servingChange: Float) {
            if (index == planned.size) {
                val difference = abs(kcal.toDouble() - calorieTarget) / calorieTarget
                val candidateScore = (if (difference > 0.1) 10 else 0) + difference +
                    0.25 * (proteinTarget - protein).coerceAtLeast(0) / proteinTarget.coerceAtLeast(1) + 0.045 * servingChange
                if (candidateScore < bestScore) {
                    best = selected.toList()
                    bestScore = candidateScore
                }
                return
            }
            val nominal = planned[index]
            for (servings in servingSizes) {
                val suggestion = nominal.copy(servings = servings)
                selected.add(suggestion)
                visit(index + 1, kcal + suggestion.kcal, protein + suggestion.protein, servingChange + abs(nominal.servings - servings))
                selected.removeAt(selected.lastIndex)
            }
        }
        visit(0, 0, 0, 0f)
        return best
    }
}