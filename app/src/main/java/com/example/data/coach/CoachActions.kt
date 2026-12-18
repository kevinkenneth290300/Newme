package com.example.data.coach

import androidx.room.withTransaction
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.ActivitySessionEntity
import com.example.data.local.entity.DailyCheckinEntity
import com.example.data.local.entity.RoutineTemplateEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.model.DayPart
import com.example.data.repository.NewMeRepository
import com.example.data.routine.RoutineSchedule
import com.example.data.routine.RoutinesRepository
import com.example.data.workout.WorkoutPlanRepository
import com.example.util.UiWriteQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

class UndoToken internal constructor(internal val actionId: String)

sealed interface ExecuteResult {
    data class Done(val undoToken: UndoToken) : ExecuteResult
    data class Rejected(val reason: String) : ExecuteResult
}

private typealias Rollback = suspend () -> Unit

class CoachActions(private val database: NewMeDatabase, private val clock: Clock, private val writes: UiWriteQueue) {
    private val repository = NewMeRepository(database, clock)
    private val routines = RoutinesRepository(database, clock)
    private val planner = WorkoutPlanRepository(database, clock)
    private val mutex = Mutex()
    private val actions = mutableMapOf<String, SavedAction>()

    private data class SavedAction(val result: ExecuteResult.Done, val date: LocalDate, var rollback: Rollback?)

    suspend fun execute(action: ProposedAction, actionId: String): ExecuteResult = queued { changed ->
        actions[actionId]?.let { return@queued it.result }
        if (actionId.isBlank()) return@queued ExecuteResult.Rejected("This confirmation is no longer available.")
        action.validate()?.let { return@queued ExecuteResult.Rejected(it) }
        val today = LocalDate.now(clock)
        val date = action.date ?: today
        requireRecent(date, today)
        require(action !is ProposedAction.AddTask || date == today) { "A one-time task can only be added for today." }
        val rollback = database.withTransaction {
            require(database.userProfileDao().getUserProfileDirect()?.isOnboarded == true) { "Finish setting up your profile first." }
            apply(action, date)
        }
        val result = ExecuteResult.Done(UndoToken(actionId))
        actions[actionId] = SavedAction(result, date, rollback)
        changed()
        result
    }

    suspend fun undo(token: UndoToken): ExecuteResult = queued { changed ->
        val action = actions[token.actionId]?.takeIf { it.result.undoToken === token }
        val rollback = action?.rollback ?: return@queued ExecuteResult.Rejected("That change is no longer available to undo.")
        requireRecent(action.date, LocalDate.now(clock))
        database.withTransaction { rollback() }
        action.rollback = null
        changed()
        action.result
    }

    private suspend fun apply(action: ProposedAction, day: LocalDate): Rollback {
        val date = day.toString()
        return when (action) {
            is ProposedAction.LogWater -> {
                val previous = database.waterDao().getLog(date)
                repository.addWater(date, action.ml)
                val saved = checkNotNull(database.waterDao().getLog(date))
                val rollback: Rollback = { repository.undoWaterAddition(saved, previous, action.ml) }
                rollback
            }
            is ProposedAction.LogMood -> logMood(action.mood, date)
            is ProposedAction.LogSleep -> {
                val previous = database.sleepDao().getLog(date)
                repository.logSleep(date, "", "", action.minutes, 3)
                val saved = checkNotNull(database.sleepDao().getLog(date))
                undoIfUnchanged(saved, { database.sleepDao().getLog(date) }) { repository.restoreSleepLog(date, previous) }
            }
            is ProposedAction.LogFood -> {
                val saved = repository.logProteinFoodEntry(date, action.name.trim(), "Logged in chat", checkNotNull(action.proteinGrams), action.kcal)
                undoIfUnchanged(saved, { database.nutritionDao().getProteinLogs(date).firstOrNull { it.id == saved.id } }) {
                    repository.deleteProteinLog(saved)
                }
            }
            is ProposedAction.CompleteQuest -> completeQuest(action, day)
            is ProposedAction.LogWorkout -> logWorkout(action, day)
            is ProposedAction.LogActivity -> {
                val id = repository.logActivitySession(ActivitySessionEntity(date = date, activityType = action.type.label,
                    title = action.type.label, durationMinutes = action.minutes, source = "Manual", externalRecordId = null))
                val saved = checkNotNull(database.activitySessionDao().getSession(id))
                undoIfUnchanged(saved, { database.activitySessionDao().getSession(id) }) { repository.deleteActivitySession(saved) }
            }
            is ProposedAction.AddTask -> {
                val id = routines.save(RoutineTemplateEntity(title = action.title.trim(), recurrence = "ONCE", startDate = date))
                val saved = checkNotNull(database.routineDao().get(id))
                undoIfUnchanged(saved, { database.routineDao().get(id) }) {
                    if (database.routineDao().hasCompletions(id)) routines.archive(id) else routines.deleteForever(id)
                }
            }
        }
    }

    private suspend fun logMood(mood: CoachMood, date: String): Rollback {
        val period = DayPart.at(LocalTime.now(clock).hour).checkinPeriod
        val previous = database.dailyCheckinDao().getCheckinDirect(date, period)
        val checkin = previous ?: DailyCheckinEntity(date = date, timeOfDay = period, timestamp = clock.millis())
        repository.saveDailyCheckin(checkin.copy(mood = mood.label, isCompleted = true))
        val saved = checkNotNull(database.dailyCheckinDao().getCheckinDirect(date, period))
        return undoIfUnchanged(saved, { database.dailyCheckinDao().getCheckinDirect(date, period) }) {
            repository.undoDailyCheckin(saved, previous)
        }
    }

    private suspend fun completeQuest(action: ProposedAction.CompleteQuest, day: LocalDate): Rollback {
        val date = day.toString()
        return when (action.kind) {
            CoachQuestKind.ROUTINE -> {
                val routine = requireNotNull(database.routineDao().get(action.id)) { "That quest no longer exists." }
                require(RoutineSchedule.isDue(routine, day)) { "That quest is not due on this date." }
                require(database.routineDao().completion(action.id, date) == null) { "That quest is already complete." }
                routines.complete(action.id, date, true)
                val saved = checkNotNull(database.routineDao().completion(action.id, date))
                undoIfUnchanged(saved, { database.routineDao().completion(action.id, date) }) { routines.complete(action.id, date, false) }
            }
            CoachQuestKind.CHECKLIST -> {
                val previous = requireNotNull(database.dailyChecklistDao().getItem(action.id)?.takeIf { it.date == date }) {
                    "That quest is not available on this date."
                }
                require(!previous.isCompleted) { "That quest is already complete." }
                repository.toggleChecklistItem(previous)
                val saved = checkNotNull(database.dailyChecklistDao().getItem(action.id))
                undoIfUnchanged(saved, { database.dailyChecklistDao().getItem(action.id) }) { repository.restoreChecklistItem(previous) }
            }
        }
    }

    private suspend fun logWorkout(action: ProposedAction.LogWorkout, day: LocalDate): Rollback {
        val date = day.toString()
        val previous = database.workoutDao().getSession(date)
        val title = action.title?.trim() ?: previous?.title ?: planner.plannedFor(day)?.takeUnless { it.isRest }?.title ?: "Workout"
        val session = previous ?: WorkoutSessionEntity(date = date, title = title, durationMinutes = action.minutes)
        repository.saveWorkoutSession(session.copy(title = title, durationMinutes = action.minutes, isCompleted = true))
        val saved = checkNotNull(database.workoutDao().getSession(date))
        return undoIfUnchanged(saved, { database.workoutDao().getSession(date) }) { repository.undoWorkoutSession(saved, previous) }
    }

    private fun <T> undoIfUnchanged(saved: T, current: suspend () -> T?, undo: Rollback): Rollback = {
        require(current() == saved) { "That record changed after it was saved and cannot be undone here." }
        undo()
    }

    private fun requireRecent(day: LocalDate, today: LocalDate) {
        require(day in today.minusDays(1)..today) { "You can only change records for today or yesterday here." }
    }

    private suspend fun queued(block: suspend (() -> Unit) -> ExecuteResult): ExecuteResult {
        if (writes.isMaintaining) return ExecuteResult.Rejected(UiWriteQueue.MAINTENANCE_MESSAGE)
        val result = CompletableDeferred<ExecuteResult>()
        var refresh = false
        val job = writes.launch(shouldRefresh = { refresh }) {
            val reply = mutex.withLock {
                try {
                    block { refresh = true }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (invalid: IllegalArgumentException) {
                    ExecuteResult.Rejected(invalid.message ?: UiWriteQueue.SAVE_ERROR)
                } catch (_: Exception) {
                    ExecuteResult.Rejected(UiWriteQueue.SAVE_ERROR)
                }
            }
            result.complete(reply)
        }
        job.invokeOnCompletion { cause ->
            if (cause != null) result.completeExceptionally(cause)
            else result.complete(ExecuteResult.Rejected(UiWriteQueue.MAINTENANCE_MESSAGE))
        }
        val reply = result.await()
        job.join()
        return reply
    }
}