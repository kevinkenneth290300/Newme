package com.example.ui.coach

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.coach.CoachCard
import com.example.data.coach.CoachWorkout
import com.example.data.coach.ProposedAction
import com.example.data.coach.coachNumber
import com.example.data.coach.nlu.NutritionMetric
import com.example.data.coach.unit

@Composable
internal fun CoachResultCard(card: CoachCard, logMeal: (ProposedAction.LogFood) -> Unit, enabled: Boolean) {
    val content = when (card) {
        is CoachCard.Plan -> {
            val quests = card.value.quests.take(25).map { recordLine(it.title, it.done) }
            val meals = card.value.meals.take(8).map { recordLine(it.name, it.done) }
            val workout = card.value.workout.planned?.let { plan ->
                if (plan.isRest) stringResource(R.string.coach_rest_day) else recordLine(plan.title, card.value.workout.done)
            }
            CardContent(R.string.coach_card_plan, quests + meals + listOfNotNull(workout), "coach_plan")
        }
        is CoachCard.Workout -> CardContent(R.string.coach_card_workout, workoutLines(card.value), "coach_workout")
        is CoachCard.MealIdea -> {
            val estimates = if (card.kcal != null && card.protein != null) stringResource(R.string.coach_meal_estimate,
                coachNumber(card.kcal), coachNumber(card.protein)) else null
            val portions = card.servings?.let { stringResource(R.string.coach_meal_servings, coachNumber(it, 2)) }
            CardContent(R.string.coach_card_meal, listOfNotNull(card.name, portions, card.ingredients, estimates), "coach_meal")
        }
        is CoachCard.Weight -> CardContent(R.string.weight_trend_title, listOfNotNull(
            card.value.latest?.let { stringResource(R.string.weight_latest, it.kg) },
            card.value.changeKg?.let { stringResource(R.string.weight_change, it) },
            card.value.weeklyRateKg?.let { stringResource(R.string.weight_weekly_rate, it) }
        ), "coach_weight")
        is CoachCard.Missed -> CardContent(R.string.coach_card_missed,
            card.value.items.map { stringResource(R.string.coach_record_date, it.date.toString(), it.title) }, "coach_missed")
        is CoachCard.Status -> {
            val metrics = card.metrics.map { (metric, entry) ->
                val label = stringResource(metric.labelRes())
                val logged = entry.logged?.let { stringResource(R.string.coach_record_unit, coachNumber(it), metric.unit()) }
                    ?: stringResource(R.string.coach_no_log)
                entry.target?.let { stringResource(R.string.coach_metric_target, label, logged, coachNumber(it), metric.unit()) }
                    ?: stringResource(R.string.coach_metric, label, logged)
            }
            CardContent(R.string.coach_card_status, metrics + listOfNotNull(if (card.partialCalories) stringResource(R.string.coach_partial_calories) else null), "coach_status")
        }
        is CoachCard.Streak -> CardContent(R.string.coach_card_streak, with(card.value) {
            listOf(stringResource(R.string.coach_streak_days, coachNumber(current), coachNumber(longest)),
                stringResource(R.string.coach_xp_level, coachNumber(xp), coachNumber(level)))
        }, "coach_streak")
        is CoachCard.Confirmation -> return
    }
    CoachCardFrame(content) {
        if (card is CoachCard.MealIdea && card.log != null) {
            TextButton(onClick = { logMeal(card.log) }, enabled = enabled, modifier = Modifier.testTag("coach_log_meal")) {
                Text(stringResource(R.string.coach_log_this))
            }
        }
    }
}

@Composable
internal fun CoachConfirmationCard(action: ProposedAction, enabled: Boolean, confirm: () -> Unit, cancel: () -> Unit) {
    CoachCardFrame(CardContent(R.string.coach_confirm_title, listOf(action.describe()), "coach_confirmation")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = confirm, enabled = enabled, modifier = Modifier.weight(1f).testTag("coach_confirm")) {
                Text(stringResource(R.string.coach_confirm))
            }
            OutlinedButton(onClick = cancel, enabled = enabled, modifier = Modifier.weight(1f).testTag("coach_cancel")) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

private data class CardContent(val title: Int, val lines: List<String>, val tag: String)

@Composable
private fun CoachCardFrame(content: CardContent, actions: @Composable () -> Unit) {
    val title = stringResource(content.title)
    val description = stringResource(R.string.coach_says, (listOf(title) + content.lines).joinToString(". "))
    OutlinedCard(Modifier.fillMaxWidth().testTag(content.tag).semantics(mergeDescendants = true) { contentDescription = description },
        shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            for (line in content.lines) Text(line, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

@Composable
private fun recordLine(title: String, done: Boolean): String = stringResource(if (done) R.string.coach_record_done else R.string.coach_record_open, title)

@Composable
private fun workoutLines(workout: CoachWorkout): List<String> = listOfNotNull(
    if (workout.restDay) stringResource(R.string.coach_rest_day)
    else workout.planned?.let { recordLine(it.title, workout.done) } ?: stringResource(R.string.coach_unplanned_workout),
    workout.weekTarget?.let { stringResource(R.string.coach_week_workouts, coachNumber(workout.weekDone), coachNumber(it)) }
)

private fun NutritionMetric.labelRes(): Int = when (this) {
    NutritionMetric.PROTEIN -> R.string.coach_protein
    NutritionMetric.WATER -> R.string.coach_water
    NutritionMetric.SLEEP -> R.string.coach_sleep
    NutritionMetric.CALORIES -> R.string.coach_calories
}