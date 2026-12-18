package com.example.data.coach

import com.example.data.companion.CompanionTone
import com.example.data.model.NutritionGoal
import com.example.data.repository.CalorieProgress
import com.example.data.repository.DailyGoalProgress
import com.example.data.repository.WeightTrend
import com.example.data.workout.PlannedWorkout
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class CoachQuestKind { ROUTINE, CHECKLIST }

data class CoachQuest(val id: Long, val kind: CoachQuestKind, val title: String, val done: Boolean)
data class CoachMeal(val slot: String, val name: String, val kcal: Int?, val done: Boolean)
data class CoachMetric(val logged: Int?, val target: Int?)
data class CoachNutrition(val protein: CoachMetric, val water: CoachMetric, val sleep: CoachMetric, val calories: CalorieProgress)
data class CoachWorkout(val planned: PlannedWorkout?, val done: Boolean, val weekDone: Int, val weekTarget: Int?) {
    val restDay: Boolean get() = planned?.isRest == true
}
data class CoachStreak(val current: Int, val longest: Int, val xp: Int, val level: Int)
data class CoachDay(val date: String, val goalMet: Boolean, val tasksDone: Int, val tasksTotal: Int, val xp: Int, val mood: CoachMood?)
data class CoachSignals(val diet: DietPreference?, val tone: CompanionTone, val goal: NutritionGoal?, val reason: String?, val workType: String?)

enum class CoachMood(val label: String) {
    TIRED("Tired"), STRESSED("Stressed"), OKAY("Okay"), GOOD("Good"), GREAT("Great");

    companion object {
        fun parse(stored: String?): CoachMood? = entries.firstOrNull { it.label.equals(stored?.trim(), ignoreCase = true) }
    }
}

/** Projects only coach-readable facts; private health tracking, journal text and unconfirmed defaults are not inputs. */
data class CoachContext(
    val date: LocalDate,
    val firstName: String?,
    val quests: List<CoachQuest>,
    val questsTotal: Int,
    val questsLeft: Int,
    val meals: List<CoachMeal>,
    val goal: DailyGoalProgress?,
    val nutrition: CoachNutrition,
    val workout: CoachWorkout,
    val weightWeek: WeightTrend,
    val weightMonth: WeightTrend,
    val streak: CoachStreak?,
    val recentDays: List<CoachDay>,
    val moodCounts: Map<CoachMood, Int>,
    val latestMood: CoachMood?,
    val recovering: Boolean?,
    val signals: CoachSignals?,
    val unknown: List<String>
) {
    val approxTokens: Int get() = toJson().length / 4

    fun toJson(): String = json(
        "date" to date.toString(), "firstName" to firstName,
        "quests" to JSONArray(quests.map { json("title" to it.title, "done" to it.done) }),
        "questsTotal" to questsTotal, "questsLeft" to questsLeft,
        "meals" to JSONArray(meals.map { json("slot" to it.slot, "name" to it.name, "kcal" to it.kcal, "done" to it.done) }),
        "goal" to goal?.let { json("kind" to it.kind.name, "current" to it.current, "target" to it.target, "met" to it.met) },
        "protein" to nutrition.protein.toJson(), "water" to nutrition.water.toJson(), "sleep" to nutrition.sleep.toJson(),
        "calories" to nutrition.calories.let {
            json("consumed" to it.consumed, "itemsWithoutCalories" to it.itemsWithoutCalories, "target" to it.target, "remaining" to it.remaining)
        },
        "workout" to json("planned" to workout.planned?.let { json("title" to it.title, "rest" to it.isRest) },
            "done" to workout.done, "weekDone" to workout.weekDone, "weekTarget" to workout.weekTarget),
        "weightWeek" to weightWeek.toJson(), "weightMonth" to weightMonth.toJson(),
        "streak" to streak?.let { json("current" to it.current, "longest" to it.longest, "xp" to it.xp, "level" to it.level) },
        "recentDays" to JSONArray(recentDays.map {
            json("date" to it.date, "goalMet" to it.goalMet, "tasksDone" to it.tasksDone, "tasksTotal" to it.tasksTotal, "xp" to it.xp, "mood" to it.mood?.label)
        }),
        "moodCounts" to json(*CoachMood.entries.mapNotNull { mood -> moodCounts[mood]?.let { mood.label to it } }.toTypedArray()),
        "latestMood" to latestMood?.label, "recovering" to recovering,
        "signals" to signals?.let {
            json("diet" to it.diet?.name, "tone" to it.tone.name, "goal" to it.goal?.name, "reason" to it.reason, "workType" to it.workType)
        },
        "unknown" to JSONArray(unknown)
    ).toString()
}

private fun CoachMetric.toJson(): JSONObject = json("logged" to logged, "target" to target)
private fun WeightTrend.toJson(): JSONObject? = latest?.let {
    json("date" to it.date.toString(), "kg" to it.kg, "changeKg" to changeKg, "weeklyRateKg" to weeklyRateKg)
}

private fun json(vararg entries: Pair<String, Any?>): JSONObject = JSONObject().apply {
    entries.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
}