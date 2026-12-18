package com.example.data.coach

import com.example.data.model.ActivityKind
import java.time.LocalDate

sealed interface ProposedAction {
    val date: LocalDate?

    data class LogWater(val ml: Int, override val date: LocalDate? = null) : ProposedAction
    data class LogMood(val mood: CoachMood, override val date: LocalDate? = null) : ProposedAction
    data class LogSleep(val minutes: Int, override val date: LocalDate? = null) : ProposedAction
    data class LogFood(val name: String, val proteinGrams: Int?, val kcal: Int? = null, override val date: LocalDate? = null) : ProposedAction
    data class CompleteQuest(val id: Long, val kind: CoachQuestKind, val title: String? = null, override val date: LocalDate? = null) : ProposedAction
    data class LogWorkout(val minutes: Int, val title: String? = null, override val date: LocalDate? = null) : ProposedAction
    data class LogActivity(val type: ActivityKind, val minutes: Int, override val date: LocalDate? = null) : ProposedAction
    data class AddTask(val title: String, override val date: LocalDate? = null) : ProposedAction

    fun describe(): String {
        val description = when (this) {
            is LogWater -> "Log $ml ml of water"
            is LogMood -> "Log mood: ${mood.label}"
            is LogSleep -> "Log $minutes minutes of sleep"
            is LogFood -> "Log ${name.trim()}" + (proteinGrams?.let { ", $it g protein" } ?: "") + (kcal?.let { ", $it kcal" } ?: "")
            is CompleteQuest -> title?.let { "Complete $it" } ?: "Complete the selected quest"
            is LogWorkout -> "Log a $minutes-minute ${title?.trim() ?: "workout"}"
            is LogActivity -> "Log ${type.label}, $minutes minutes"
            is AddTask -> "Add one-time task: ${title.trim()}"
        }
        return date?.let { "$description on $it" } ?: description
    }

    fun validate(): String? = when (this) {
        is LogWater -> "Choose 1 to 3,000 ml of water.".takeUnless { ml in 1..3000 }
        is LogMood -> null
        is LogSleep -> "Choose 1 to 1,440 minutes of sleep.".takeUnless { minutes in 1..1440 }
        is LogFood -> when {
            name.trim().length !in 1..80 -> "Enter a food name of 1 to 80 characters."
            proteinGrams == null || proteinGrams !in 1..500 -> "Enter 1 to 500 grams of protein."
            kcal != null && kcal !in 1..5000 -> "Enter 1 to 5,000 kcal or leave it unknown."
            else -> null
        }
        is CompleteQuest -> "Choose a quest that exists.".takeUnless { id > 0 }
        is LogWorkout -> when {
            minutes !in 1..1440 -> "Choose 1 to 1,440 workout minutes."
            title != null && title.trim().length !in 1..80 -> "Enter a workout title of 1 to 80 characters."
            else -> null
        }
        is LogActivity -> "Choose an activity and 1 to 1,440 minutes.".takeUnless { type != ActivityKind.NONE && minutes in 1..1440 }
        is AddTask -> "Enter a task title of 1 to 80 characters.".takeUnless { title.trim().length in 1..80 }
    }
}