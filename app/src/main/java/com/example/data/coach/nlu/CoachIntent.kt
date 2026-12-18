package com.example.data.coach.nlu

import com.example.data.coach.CoachMood
import com.example.data.model.ActivityKind
import com.example.data.nutrition.MealSlot
import com.example.data.repository.TrendWindow

enum class CoachIntent {
    TODAY_PLAN, WORKOUT_TODAY, MEAL_SUGGEST, WEIGHT_TREND, MISSED, STREAK_XP, NUTRITION_STATUS, MOOD_TREND, HELP, SMALLTALK,
    LOG_WATER, LOG_MOOD, LOG_SLEEP, LOG_FOOD, COMPLETE_QUEST, LOG_WORKOUT, LOG_ACTIVITY, ADD_TASK, UNDO, LOW_MOTIVATION, UNKNOWN;

    val requiresConfirmation: Boolean get() = name.startsWith("LOG_") || this == COMPLETE_QUEST || this == ADD_TASK
}

enum class DateSlot { TODAY, YESTERDAY, UNSUPPORTED }
enum class NutritionMetric { PROTEIN, CALORIES, WATER, SLEEP }
enum class MissingSlot { WATER, MOOD, MINUTES, FOOD, PROTEIN, QUEST, ACTIVITY, TITLE }

data class UserNames(val quests: List<String> = emptyList())

data class IntentSlots(
    val date: DateSlot? = null,
    val mealSlot: MealSlot? = null,
    val window: TrendWindow? = null,
    val days: Int? = null,
    val sinceMonday: Boolean = false,
    val metric: NutritionMetric? = null,
    val ml: Int? = null,
    val minutes: Int? = null,
    val mood: CoachMood? = null,
    val food: String? = null,
    val protein: Int? = null,
    val kcal: Int? = null,
    val quest: String? = null,
    val activity: ActivityKind? = null,
    val title: String? = null
)

data class Pending(val intent: CoachIntent, val missingSlot: MissingSlot, val slots: IntentSlots = IntentSlots(),
    val questOptions: List<String> = emptyList())

data class IntentMatch(val intent: CoachIntent, val slots: IntentSlots = IntentSlots(), val confidence: Double,
    val alternatives: List<CoachIntent> = emptyList(), val pending: Pending? = null)