package com.example.data.coach

import com.example.data.coach.CoachSituation.*
import com.example.data.coach.nlu.CoachIntent
import com.example.data.coach.nlu.CoachIntent.*
import com.example.data.coach.nlu.NutritionMetric
import com.example.data.coach.nlu.NutritionMetric.*
import com.example.data.coach.safety.SafetyScripts
import com.example.data.companion.CompanionTone
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

object ResponseComposer {
    fun compose(intent: CoachIntent, results: CoachFacts, tone: CompanionTone, softMode: Boolean, date: LocalDate): CoachTurn {
        if (softMode && (intent == WEIGHT_TREND || (results is CoachFacts.Nutrition && results.metric == CALORIES))) return softNumbers()
        fun line(situation: CoachSituation) = CoachTemplates.line(situation, if (softMode) CompanionTone.CALM else tone, date)
        fun turn(text: String, card: CoachCard? = null, chips: List<CoachChip> = emptyList()) =
            CoachTurn(text, listOfNotNull(card), chips, softMode = softMode)

        return when (results) {
            is CoachFacts.Plan -> {
                val value = results.value
                val plan = if (softMode) value.copy(meals = value.meals.map { it.copy(kcal = null) }) else value
                val open = plan.questsLeft > 0 || plan.mealsLeft > 0 || plan.workoutLeft
                val parts = buildList {
                    if (value.quests.isNotEmpty()) add("Quests left: ${coachNumber(value.questsLeft)} of ${coachNumber(value.quests.size)}.")
                    if (value.meals.isNotEmpty()) add("Meals left: ${coachNumber(value.mealsLeft)} of ${coachNumber(value.meals.size)}.")
                    if (value.workoutLeft) add("A planned workout is still open.")
                }
                turn((listOf(line(if (open) PLAN_OPEN else PLAN_DONE)) + parts).joinToString(" "), CoachCard.Plan(plan))
            }
            is CoachFacts.Workout -> {
                val workout = results.value
                val situation = when { workout.restDay -> WORKOUT_REST; workout.planned == null -> WORKOUT_NONE; else -> WORKOUT_PLANNED }
                val text = buildList {
                    add(line(situation))
                    workout.planned?.takeUnless { it.isRest }?.let { add("${it.title}.") }
                    if (workout.done) add("A completed workout is recorded for today.")
                    if (workout.weekTarget != null) add("This week: ${coachNumber(workout.weekDone)} of ${coachNumber(workout.weekTarget)} workouts.")
                }.joinToString(" ")
                turn(text, CoachCard.Workout(workout))
            }
            is CoachFacts.Meal -> {
                val idea = results.value
                val meal = idea.suggestion
                val text = buildList {
                    add("An idea: ${meal.meal.name}.")
                    if (!softMode) add("Estimated ${coachNumber(meal.kcal)} kcal and ${coachNumber(meal.protein)} g protein.")
                    if (idea.assumesVegetarian) add(CoachTemplates.VEGETARIAN_ASSUMPTION)
                    if (idea.partialCalories && !softMode) add(CoachTemplates.PARTIAL_CALORIES)
                }.joinToString(" ")
                val card = if (softMode) CoachCard.MealIdea(meal.meal.name, null, null, null, null, null) else
                    CoachCard.MealIdea(meal.meal.name, meal.meal.foods, meal.servings, meal.kcal, meal.protein,
                        ProposedAction.LogFood(meal.meal.name, meal.protein, meal.kcal, date).takeIf { it.validate() == null })
                turn(text, card)
            }
            is CoachFacts.Weight -> {
                val trend = results.value
                val latest = trend.latest ?: return turn(unknown(WEIGHT_TREND, ::line))
                val delta = trend.changeKg
                val situation = when { delta == null -> WEIGHT_SPARSE; delta >= 0.05f -> WEIGHT_UP; delta <= -0.05f -> WEIGHT_DOWN; else -> WEIGHT_STEADY }
                val change = delta?.let { " Recorded difference: ${coachNumber(abs(it), 1)} kg." }.orEmpty()
                turn("${line(situation)} Latest logged: ${coachNumber(latest.kg, 1)} kg.$change", CoachCard.Weight(trend))
            }
            is CoachFacts.Missed -> {
                val value = results.value
                val situation = when { value.total == 0 -> MISSED_NONE; value.total < 3 -> MISSED_FEW; else -> MISSED_MANY }
                turn("${line(situation)} Missed commitments: ${coachNumber(value.total)}.", CoachCard.Missed(value))
            }
            is CoachFacts.Nutrition -> composeNutrition(results, softMode, ::line)
            is CoachFacts.Streak -> with(results.value) {
                turn("Current streak: ${coachNumber(current)} days. Longest: ${coachNumber(longest)} days. ${coachNumber(xp)} XP, level ${coachNumber(level)}.", CoachCard.Streak(this))
            }
            is CoachFacts.Mood -> with(results.value) {
                val counts = CoachMood.entries.mapNotNull { state -> this.counts[state]?.let { "${state.label}: ${coachNumber(it)}" } }
                turn("Latest recorded mood: ${latest.label}. ${counts.joinToString(", ")}.")
            }
            is CoachFacts.Motivation -> {
                val next = results.quest?.let { "Pick one small part of ${it.title}." }
                    ?: "Try a ${ComposerConstants.SMALL_STEP_MINUTES}-minute version of something you want to do, or leave it for now."
                turn("${line(MOTIVATION)} $next", chips = listOf(CoachTemplates.plan))
            }
            CoachFacts.Unknown -> turn(unknown(intent, ::line), chips = when (intent) {
                TODAY_PLAN, MISSED -> listOf(CoachTemplates.addQuest)
                WEIGHT_TREND -> listOf(CoachTemplates.logWeight)
                WORKOUT_TODAY, MEAL_SUGGEST -> listOf(CoachTemplates.plan)
                else -> emptyList()
            })
            CoachFacts.None -> when (intent) {
                HELP -> turn(CoachTemplates.HELP_TEXT, chips = helpChips())
                SMALLTALK -> turn("I'm here. What would you like to check?", chips = helpChips())
                else -> turn("${CoachTemplates.UNKNOWN} ${CoachTemplates.HELP_TEXT}", chips = helpChips())
            }
        }
    }

    private fun composeNutrition(facts: CoachFacts.Nutrition, softMode: Boolean, line: (CoachSituation) -> String): CoachTurn {
        val value = facts.value
        val metrics = linkedMapOf(PROTEIN to value.protein, WATER to value.water, SLEEP to value.sleep)
        val calories = value.calories
        if (!softMode && (calories.target != null || calories.consumed > 0 || calories.itemsWithoutCalories > 0)) {
            metrics[CALORIES] = CoachMetric(calories.consumed, calories.target)
        }
        val visible = metrics.filter { (metric, entry) -> (facts.metric == null || facts.metric == metric) && (entry.logged != null || entry.target != null) }
        if (visible.isEmpty()) return CoachTurn(unknown(NUTRITION_STATUS, line), softMode = softMode)
        val partial = CALORIES in visible && calories.itemsWithoutCalories > 0
        val amounts = visible.map { (metric, entry) ->
            val saved = entry.logged?.let { "${coachNumber(it)} ${metric.unit()} logged" } ?: "nothing logged yet"
            val target = entry.target?.let { " of ${coachNumber(it)} ${metric.unit()}" }.orEmpty()
            "${metric.label()}: $saved$target."
        }
        val requested = facts.metric?.let { visible[it] }
        val logged = requested?.logged
        val target = requested?.target
        val situation = if (logged == null || target == null || partial) null else when {
            logged > target -> NUTRITION_OVER
            logged >= target * 0.9 -> NUTRITION_NEAR
            else -> NUTRITION_UNDER
        }
        val text = (listOfNotNull(situation?.let(line)) + amounts + listOfNotNull(CoachTemplates.PARTIAL_CALORIES.takeIf { partial })).joinToString(" ")
        return CoachTurn(text, listOf(CoachCard.Status(visible, partial)), softMode = softMode)
    }

    internal fun softNumbers() = CoachTurn(SafetyScripts.SOFT_MODE_NUMBERS, chips = listOf(CoachTemplates.plan), softMode = true)

    private fun helpChips() = listOf(CoachTemplates.plan, CoachTemplates.workout, CoachTemplates.water)

    private fun unknown(intent: CoachIntent, line: (CoachSituation) -> String): String = CoachTemplates.UNKNOWN + " " + when (intent) {
        TODAY_PLAN -> line(PLAN_EMPTY)
        WORKOUT_TODAY -> "Open Gym to choose a workout plan."
        MEAL_SUGGEST -> "Check your nutrition targets and Meal preferences in Plan."
        WEIGHT_TREND -> "You can log a weight in Progress."
        MISSED -> "Add a quest to start a plan."
        STREAK_XP -> "Finish your profile to track progress."
        MOOD_TREND -> "You can log how you're feeling today."
        NUTRITION_STATUS -> "You can log what you have recorded today."
        else -> CoachTemplates.HELP_TEXT
    }
}

internal fun coachNumber(value: Number, digits: Int = 0): String = NumberFormat.getNumberInstance(Locale.US).apply {
    maximumFractionDigits = digits
    minimumFractionDigits = digits
}.format(value)

internal fun NutritionMetric.label() = when (this) { PROTEIN -> "Protein"; CALORIES -> "Calories"; WATER -> "Water"; SLEEP -> "Sleep" }
internal fun NutritionMetric.unit() = when (this) { PROTEIN -> "g"; CALORIES -> "kcal"; WATER -> "ml"; SLEEP -> "min" }