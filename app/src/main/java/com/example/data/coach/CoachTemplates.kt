package com.example.data.coach

import com.example.data.coach.CoachSituation.*
import com.example.data.coach.nlu.CoachIntent
import com.example.data.coach.nlu.CoachIntent.*
import com.example.data.coach.nlu.MissingSlot
import com.example.data.coach.nlu.Pending
import com.example.data.companion.CompanionTone
import com.example.data.companion.CompanionTone.*
import java.time.LocalDate

internal enum class CoachSituation(val intent: CoachIntent) {
    PLAN_EMPTY(TODAY_PLAN), PLAN_OPEN(TODAY_PLAN), PLAN_DONE(TODAY_PLAN),
    WORKOUT_PLANNED(WORKOUT_TODAY), WORKOUT_REST(WORKOUT_TODAY), WORKOUT_NONE(WORKOUT_TODAY),
    WEIGHT_SPARSE(WEIGHT_TREND), WEIGHT_UP(WEIGHT_TREND), WEIGHT_DOWN(WEIGHT_TREND), WEIGHT_STEADY(WEIGHT_TREND),
    MISSED_NONE(MISSED), MISSED_FEW(MISSED), MISSED_MANY(MISSED),
    NUTRITION_UNDER(NUTRITION_STATUS), NUTRITION_NEAR(NUTRITION_STATUS), NUTRITION_OVER(NUTRITION_STATUS),
    MOTIVATION(LOW_MOTIVATION)
}

object ComposerConstants {
    const val SMALL_STEP_MINUTES = 2
    val allowedNumbers = setOf(SMALL_STEP_MINUTES.toString())
}

internal object CoachTemplates {
    private fun tones(calm: Pair<String, String>, direct: Pair<String, String>, strict: Pair<String, String>, balanced: Pair<String, String>) =
        mapOf(CALM to calm, DIRECT to direct, STRICT to strict, BALANCED to balanced)

    val variants = mapOf(
            PLAN_EMPTY to tones("Today is still open." to "There's space to start small.", "The plan is empty." to "No plan is recorded.",
                "Choose what to commit to." to "Set a commitment when ready.", "Nothing is planned for today." to "Your plan is open today."),
            PLAN_OPEN to tones("Take the remaining items at your pace." to "You can start with one open item.", "Here's what remains." to "These items are still open.",
                "Pick one of your open commitments." to "Start with a commitment you can finish.", "Here's what is left in your plan." to "You still have a few choices today."),
            PLAN_DONE to tones("You can leave the plan here for now." to "Take a moment to note what is done.", "Nothing on today's plan is open." to "The recorded plan is complete.",
                "Your planned commitments are complete." to "Today's open list is cleared.", "You've completed today's planned items." to "Everything on today's plan is done."),
            WORKOUT_PLANNED to tones("Here's the session you planned." to "This is on your workout plan.", "Workout plan for today:" to "Today's scheduled session:",
                "This is the session you scheduled." to "Here's today's training commitment.", "You have a session on the calendar." to "Here's today's workout plan."),
            WORKOUT_REST to tones("Your plan leaves today for rest." to "Rest is on today's plan.", "Today is planned as rest." to "The calendar marks a rest day.",
                "Rest is what you scheduled." to "Today is your scheduled rest day.", "It's a rest day in your plan." to "Today is marked for rest."),
            WORKOUT_NONE to tones("There's no session on the plan today." to "Your plan is open for movement today.", "No workout is scheduled today." to "There's no scheduled session.",
                "You haven't scheduled a session today." to "There's no workout commitment today.", "No workout is planned today." to "Today has no planned workout."),
            WEIGHT_SPARSE to tones("There isn't enough history to describe a change." to "The records don't show a trend yet.", "More records are needed for a trend." to "The trend is not established.",
                "The recorded history doesn't establish a trend." to "There's not enough recorded history to compare.", "There isn't enough data for a trend yet." to "There aren't enough entries to compare over this window."),
            WEIGHT_UP to tones("The recorded change is upward." to "The latest recorded value is higher in this window.", "The recorded value rose." to "The trend shows an increase.",
                "The records show an upward change." to "The recorded value is higher.", "The latest entry is higher over this window." to "The recorded values moved upward."),
            WEIGHT_DOWN to tones("The recorded change is downward." to "The latest recorded value is lower in this window.", "The recorded value fell." to "The trend shows a decrease.",
                "The records show a downward change." to "The recorded value is lower.", "The latest entry is lower over this window." to "The recorded values moved downward."),
            WEIGHT_STEADY to tones("The recorded values are close together." to "The records show little change.", "The recorded change is small." to "The trend is roughly flat.",
                "There is little movement in the recorded values." to "The records are roughly level.", "The recorded values are roughly steady." to "This window shows little recorded change."),
            MISSED_NONE to tones("There are no misses in that window." to "The records don't show any missed commitments there.", "No commitments were missed." to "There are no missed items to list.",
                "No misses are recorded for that window." to "Your recent commitments show no misses.", "Nothing is marked as missed for those dates." to "No missed commitments came up."),
            MISSED_FEW to tones("Here are the commitments that stayed open." to "You can look at what was missed without judging yourself.", "These commitments were missed." to "Here are the unfinished commitments.",
                "Review the commitments that stayed open." to "Choose what to keep on your schedule.", "These are the items that didn't get done." to "Here's what stayed open on past days."),
            MISSED_MANY to tones("Start wherever it feels manageable." to "You don't have to catch up all at once.", "Review the commitments before deciding what to keep." to "Look at the missed items and choose a next step.",
                "Pick a commitment you made and do the ${ComposerConstants.SMALL_STEP_MINUTES}-minute version." to "Start your next commitment with a ${ComposerConstants.SMALL_STEP_MINUTES}-minute step.",
                "Keep one commitment today. Try the ${ComposerConstants.SMALL_STEP_MINUTES}-minute version." to "Pick a commitment you still want, and start with ${ComposerConstants.SMALL_STEP_MINUTES} minutes."),
            NUTRITION_UNDER to tones("Your logged total is below the saved target." to "The records are below the saved target for now.", "Logged total is below target." to "The recorded total is under target.",
                "The logged amount is below the saved target." to "The recorded amount has not reached the target.", "The logged amount is below target." to "The entries so far are below your saved target."),
            NUTRITION_NEAR to tones("Your logged total is close to the saved target." to "Your record is near the target.", "The logged total is near target." to "The total is close to target.",
                "The recorded amount is close to the saved target." to "You're near the saved target based on recorded entries.", "The current logs are close to target." to "Your recorded amount is near its target."),
            NUTRITION_OVER to tones("Your logged total is beyond the saved target." to "The recorded amount is above target.", "Logged total is above target." to "The recorded total is over target.",
                "The saved target is below the logged amount." to "The recorded amount exceeds the saved target.", "The entries put the total above target." to "Your recorded amount is above its target."),
            MOTIVATION to tones("You can make the next step smaller." to "You don't have to do the whole thing now.", "Start with one manageable step." to "Keep the next step short.",
                "Choose one small part to start." to "Keep this to one manageable action.", "A small start is enough for now." to "Let's make the next step easier to start.")
    )

    fun line(situation: CoachSituation, tone: CompanionTone, date: LocalDate): String {
        val (first, second) = variants.getValue(situation).getValue(tone)
        return if (Math.floorMod(date.toEpochDay(), 2L) == 0L) first else second
    }

    const val UNKNOWN = "I don't have that yet."
    const val HELP_TEXT = "I can check your plan and logs, suggest a meal, or prepare a change for you to confirm."
    const val VEGETARIAN_ASSUMPTION = "I'm assuming vegetarian; you can change it in Meal preferences."
    const val PARTIAL_CALORIES = "Some entries don't have calories, so this total is partial."
    const val SAVED = "Saved to your records."
    const val UNDONE = "Undone. Your earned XP stays."
    const val CONFIRM = "Review this before saving."
    const val UNSUPPORTED_DATE = "You can only log records for today or yesterday here."
    const val TASK_TODAY = "A one-time task can only be added for today."
    const val QUEST_NOT_FOUND = "I don't have an unambiguous quest by that name. Check today's quests and try its full title."

    val plan = CoachChip(CoachChipLabel.PLAN, "What's my plan today?")
    val workout = CoachChip(CoachChipLabel.WORKOUT, "What's my workout?")
    val dinner = CoachChip(CoachChipLabel.DINNER, "What should I eat for dinner?")
    val missed = CoachChip(CoachChipLabel.MISSED, "What did I miss this week?")
    val water = CoachChip(CoachChipLabel.WATER, "Log water")
    val weight = CoachChip(CoachChipLabel.WEIGHT, "How's my weight?")
    val addQuest = CoachChip(CoachChipLabel.ADD_QUEST, "Add a quest")
    val logWeight = CoachChip(CoachChipLabel.LOG_WEIGHT, "")
    val help = CoachChip(CoachChipLabel.HELP, "Help")
    val acknowledge = CoachChip(CoachChipLabel.OK, "")

    fun clarify(pending: Pending): String = when (pending.missingSlot) {
        MissingSlot.WATER -> "How much water in ml? A bottle can be different sizes."
        MissingSlot.MOOD -> "Which mood: Tired, Stressed, Okay, Good, or Great?"
        MissingSlot.MINUTES -> "How many minutes should I log?"
        MissingSlot.FOOD -> "What food should I log?"
        MissingSlot.PROTEIN -> "How many grams of protein did you log for that food?"
        MissingSlot.QUEST -> if (pending.questOptions.size == 2) "Did you mean ${pending.questOptions[0]} or ${pending.questOptions[1]}?"
            else "Which quest? Use the title from your plan."
        MissingSlot.ACTIVITY -> "What activity did you do?"
        MissingSlot.TITLE -> "What should I call the one-time task?"
    }

    fun clarify(options: List<CoachIntent>): String = if (options.size >= 2) {
        "Did you mean ${intentLabel(options[0])} or ${intentLabel(options[1])}?"
    } else "Could you say what you want to check or log?"

    private fun intentLabel(intent: CoachIntent): String = when (intent) {
        TODAY_PLAN -> "see today's plan"
        WORKOUT_TODAY -> "see your workout plan"
        NUTRITION_STATUS -> "check your nutrition or water logs"
        LOG_WATER -> "log water"
        MEAL_SUGGEST -> "get a meal idea"
        HELP -> "see what I can do"
        else -> intent.name.lowercase(java.util.Locale.ROOT).replace('_', ' ')
    }
}