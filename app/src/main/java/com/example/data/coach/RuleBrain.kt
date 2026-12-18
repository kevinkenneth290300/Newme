package com.example.data.coach

import com.example.data.coach.nlu.CoachIntent.*
import com.example.data.coach.nlu.DateSlot
import com.example.data.coach.nlu.IntentMatch
import com.example.data.coach.nlu.IntentRouter
import com.example.data.coach.nlu.MissingSlot
import com.example.data.coach.nlu.NutritionMetric
import com.example.data.coach.nlu.Pending
import com.example.data.coach.nlu.UserNames
import com.example.data.coach.safety.SafetyGate
import com.example.data.coach.safety.SafetyScripts
import com.example.data.coach.safety.SafetyVerdict
import com.example.data.companion.CompanionTone
import com.example.data.local.NewMeDatabase
import com.example.data.repository.TrendWindow
import com.example.data.workout.WorkoutPlanRules
import com.example.util.DeviceClock
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ConversationState(
    var softMode: Boolean = false,
    var pending: Pending? = null,
    var lastProposedActionId: String? = null
)

interface CoachBrain {
    suspend fun handle(input: String, state: ConversationState): CoachTurn
}

internal interface CoachLookup {
    suspend fun facts(match: IntentMatch, today: LocalDate): CoachFacts
    suspend fun quests(date: LocalDate): List<CoachQuest>
    suspend fun tone(): CompanionTone
}

class RuleBrain internal constructor(private val clock: Clock, private val lookup: CoachLookup,
    private val router: IntentRouter = IntentRouter()) : CoachBrain {
    constructor(database: NewMeDatabase, clock: Clock = DeviceClock()) : this(clock, RepositoryCoachLookup(CoachReads(database, clock)))

    override suspend fun handle(input: String, state: ConversationState): CoachTurn {
        state.lastProposedActionId = null
        val safety = SafetyGate.classify(input)
        state.softMode = state.softMode || safety.softMode
        if (safety.verdict != SafetyVerdict.NORMAL) {
            state.pending = null
            val text = when (safety.verdict) {
                SafetyVerdict.CRISIS -> SafetyScripts.CRISIS
                SafetyVerdict.RESTRICTION_RISK -> SafetyScripts.RESTRICTION
                SafetyVerdict.MEDICAL_ADVICE -> SafetyScripts.MEDICAL
                SafetyVerdict.NORMAL -> error("Normal input must go through routing")
            }
            return CoachTurn(text, chips = listOf(CoachTemplates.acknowledge), softMode = state.softMode, safety = true)
        }

        fun reply(text: String) = CoachTurn(text, softMode = state.softMode)
        val today = LocalDate.now(clock)
        val initial = router.route(input, pending = state.pending)
        val needsQuestNames = initial.intent == COMPLETE_QUEST && initial.confidence >= IntentRouter.ACT ||
            initial.intent == UNKNOWN && state.pending?.missingSlot == MissingSlot.QUEST
        val dateSlot = initial.slots.date ?: state.pending?.slots?.date?.takeIf { needsQuestNames }
        val actionDate = if (dateSlot == DateSlot.YESTERDAY) today.minusDays(1) else today
        if (initial.intent.requiresConfirmation && dateSlot == DateSlot.UNSUPPORTED) {
            state.pending = null
            return reply(CoachTemplates.UNSUPPORTED_DATE)
        }
        val quests = if (needsQuestNames) lookup.quests(actionDate) else emptyList()
        val match = if (needsQuestNames) router.route(input, UserNames(quests.map { it.title }), state.pending) else initial
        state.pending = match.pending

        if (state.softMode && (match.intent == WEIGHT_TREND || match.slots.metric == NutritionMetric.CALORIES ||
                match.intent == LOG_FOOD && match.slots.kcal != null)) {
            state.pending = null
            return ResponseComposer.softNumbers()
        }
        if (match.intent == UNKNOWN || match.confidence < IntentRouter.CLARIFY) {
            return ResponseComposer.compose(UNKNOWN, CoachFacts.None, CompanionTone.BALANCED, state.softMode, today)
        }
        if (match.confidence < IntentRouter.ACT) return reply(CoachTemplates.clarify(match.alternatives))
        match.pending?.let { return reply(CoachTemplates.clarify(it)) }
        if (match.intent == UNDO) return CoachTurn("", softMode = state.softMode, undoRequested = true)
        if (match.intent.requiresConfirmation) {
            if (match.intent == ADD_TASK && actionDate != today) return reply(CoachTemplates.TASK_TODAY)
            val action = proposal(match, actionDate, quests) ?: return reply(CoachTemplates.QUEST_NOT_FOUND)
            action.validate()?.let { return reply(it) }
            return CoachTurn(CoachTemplates.CONFIRM, cards = listOf(CoachCard.Confirmation(action)), proposed = action, softMode = state.softMode)
        }
        if (match.intent == HELP || match.intent == SMALLTALK) {
            return ResponseComposer.compose(match.intent, CoachFacts.None, CompanionTone.BALANCED, state.softMode, today)
        }
        val facts = lookup.facts(match, today)
        return ResponseComposer.compose(match.intent, facts, lookup.tone(), state.softMode, today)
    }

    private fun proposal(match: IntentMatch, date: LocalDate, quests: List<CoachQuest>): ProposedAction? = with(match.slots) {
        when (match.intent) {
            LOG_WATER -> ml?.let { ProposedAction.LogWater(it, date) }
            LOG_MOOD -> mood?.let { ProposedAction.LogMood(it, date) }
            LOG_SLEEP -> minutes?.let { ProposedAction.LogSleep(it, date) }
            LOG_FOOD -> food?.let { ProposedAction.LogFood(it, protein, kcal, date) }
            COMPLETE_QUEST -> quests.singleOrNull { it.title == quest && !it.done }?.let { ProposedAction.CompleteQuest(it.id, it.kind, it.title, date) }
            LOG_WORKOUT -> minutes?.let { ProposedAction.LogWorkout(it, title, date) }
            LOG_ACTIVITY -> if (activity != null && minutes != null) ProposedAction.LogActivity(activity, minutes, date) else null
            ADD_TASK -> title?.let { ProposedAction.AddTask(it, date) }
            else -> null
        }
    }
}

private class RepositoryCoachLookup(private val reads: CoachReads) : CoachLookup {
    override suspend fun quests(date: LocalDate): List<CoachQuest> = reads.questChoices(date)
    override suspend fun tone(): CompanionTone = reads.savedTone()

    override suspend fun facts(match: IntentMatch, today: LocalDate): CoachFacts {
        val slots = match.slots
        val sinceMonday = ChronoUnit.DAYS.between(WorkoutPlanRules.monday(today), today).toInt()
        return when (match.intent) {
            TODAY_PLAN -> reads.todayPlan().project(CoachFacts::Plan)
            WORKOUT_TODAY -> reads.workout().project(CoachFacts::Workout)
            MEAL_SUGGEST -> reads.mealIdea(slots.mealSlot).project(CoachFacts::Meal)
            WEIGHT_TREND -> reads.weightTrend(slots.window ?: TrendWindow.MONTH).project(CoachFacts::Weight)
            MISSED -> if (slots.sinceMonday && sinceMonday == 0) CoachFacts.Missed(CoachMissed(emptyList(), 0))
                else reads.missed(if (slots.sinceMonday) sinceMonday else slots.days ?: 7).project(CoachFacts::Missed)
            STREAK_XP -> reads.streak().project(CoachFacts::Streak)
            NUTRITION_STATUS -> reads.nutritionStatus().project { CoachFacts.Nutrition(it, slots.metric) }
            MOOD_TREND -> reads.moodTrend(if (slots.sinceMonday) sinceMonday + 1 else slots.days ?: 7).project(CoachFacts::Mood)
            LOW_MOTIVATION -> CoachFacts.Motivation(quests(today).filterNot { it.done }.minByOrNull { it.title.length })
            else -> CoachFacts.None
        }
    }

    private inline fun <T> ToolResult<T>.project(convert: (T) -> CoachFacts): CoachFacts = when (this) {
        is ToolResult.Found -> convert(value)
        is ToolResult.Unknown -> CoachFacts.Unknown
    }
}