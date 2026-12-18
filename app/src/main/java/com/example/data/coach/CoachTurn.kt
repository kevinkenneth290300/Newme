package com.example.data.coach

import com.example.data.coach.nlu.NutritionMetric
import com.example.data.repository.WeightTrend

enum class CoachChipLabel { PLAN, WORKOUT, DINNER, MISSED, WATER, WEIGHT, ADD_QUEST, LOG_WEIGHT, HELP, OK }

data class CoachChip(val label: CoachChipLabel, val utterance: String)

data class CoachTurn(
    val text: String,
    val cards: List<CoachCard> = emptyList(),
    val chips: List<CoachChip> = emptyList(),
    val proposed: ProposedAction? = null,
    val softMode: Boolean = false,
    val undoRequested: Boolean = false,
    val safety: Boolean = false
)

sealed interface CoachCard {
    data class Plan(val value: CoachPlan) : CoachCard
    data class Workout(val value: CoachWorkout) : CoachCard
    data class MealIdea(val name: String, val ingredients: String?, val servings: Float?, val kcal: Int?, val protein: Int?,
        val log: ProposedAction.LogFood?) : CoachCard
    data class Weight(val value: WeightTrend) : CoachCard
    data class Missed(val value: CoachMissed) : CoachCard
    data class Status(val metrics: Map<NutritionMetric, CoachMetric>, val partialCalories: Boolean) : CoachCard
    data class Streak(val value: CoachStreak) : CoachCard
    data class Confirmation(val action: ProposedAction) : CoachCard
}

sealed interface CoachFacts {
    data class Plan(val value: CoachPlan) : CoachFacts
    data class Workout(val value: CoachWorkout) : CoachFacts
    data class Meal(val value: CoachMealIdea) : CoachFacts
    data class Weight(val value: WeightTrend) : CoachFacts
    data class Missed(val value: CoachMissed) : CoachFacts
    data class Nutrition(val value: CoachNutrition, val metric: NutritionMetric?) : CoachFacts
    data class Streak(val value: CoachStreak) : CoachFacts
    data class Mood(val value: CoachMoodTrend) : CoachFacts
    data class Motivation(val quest: CoachQuest?) : CoachFacts
    data object Unknown : CoachFacts
    data object None : CoachFacts
}