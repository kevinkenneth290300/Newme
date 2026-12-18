package com.example

import com.example.data.coach.*
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.*
import com.example.data.model.ActivityKind
import com.example.data.repository.NewMeRepository
import com.example.data.routine.RoutinesRepository
import com.example.util.UiWriteQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachActionsTest {
    private val clock = Clock.fixed(Instant.parse("2020-03-01T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.now(clock)
    private val date = today.toString()

    @Test
    fun `food entry returns the exact persisted row for undo`() = withDatabase { db ->
        val repository = NewMeRepository(db, clock)
        repository.completeOnboarding(UserProfileEntity(name = "Synthetic"))
        val first = repository.logProteinFoodEntry(date, "Dal", "Logged in chat", 20, 200)
        assertTrue(first.id > 0)
        assertEquals(first, db.nutritionDao().getProteinLogs(date).single())
        val reward = db.rewardDao().observe().first().single()
        assertEquals("protein:${first.id}", reward.eventKey)
        assertEquals(10, reward.xp)
        repository.deleteProteinLog(first)
        assertTrue(db.nutritionDao().getProteinLogs(date).isEmpty())
        assertEquals(listOf(reward), db.rewardDao().observe().first())
        assertEquals(10, db.userProfileDao().getUserProfileDirect()?.currentXp)
    }

    @Test
    fun `invalid values and dates never change records`() = withDatabase { db ->
        seed(db)
        val actions = actions(db)
        val invalid = listOf(ProposedAction.LogWater(3001), ProposedAction.LogWater(0), ProposedAction.LogSleep(0),
            ProposedAction.LogFood("Dal", null), ProposedAction.LogFood("Dal", 501), ProposedAction.LogFood("Dal", 10, 0),
            ProposedAction.CompleteQuest(0, CoachQuestKind.ROUTINE), ProposedAction.LogWorkout(-1), ProposedAction.LogWorkout(20, ""),
            ProposedAction.LogActivity(ActivityKind.NONE, 15), ProposedAction.LogActivity(ActivityKind.WALKING, 1441), ProposedAction.AddTask(" "))
        val before = tableCounts(db)
        for ((index, action) in invalid.withIndex()) {
            assertNotNull(action.validate())
            assertTrue(actions.execute(action, "invalid-$index") is ExecuteResult.Rejected)
        }
        for (day in listOf(today.plusDays(1), today.minusDays(2))) {
            val wrongDate = listOf(ProposedAction.LogWater(250, day), ProposedAction.LogMood(CoachMood.OKAY, day),
                ProposedAction.LogSleep(420, day), ProposedAction.LogFood("Dal", 10, date = day),
                ProposedAction.CompleteQuest(1, CoachQuestKind.ROUTINE, date = day), ProposedAction.LogWorkout(25, date = day),
                ProposedAction.LogActivity(ActivityKind.WALKING, 25, day), ProposedAction.AddTask("Read", day))
            for ((index, action) in wrongDate.withIndex()) assertTrue(actions.execute(action, "$day-$index") is ExecuteResult.Rejected)
        }
        assertTrue(actions.execute(ProposedAction.AddTask("Read", today.minusDays(1)), "past-task") is ExecuteResult.Rejected)
        assertEquals(before, tableCounts(db))
    }

    @Test
    fun `water undo restores the amount and its date reward stays once`() = withDatabase { db ->
        seed(db)
        val old = WaterLogEntity(date, 125, "Imported")
        db.waterDao().insertOrUpdateWaterLog(old)
        verifyUndo(db, ProposedAction.LogWater(3000), xp = 15, repeatsWithoutReward = true,
            after = { assertEquals(3125, db.waterDao().getLog(date)?.amountMl) },
            restored = { assertEquals(old, db.waterDao().getLog(date)) })
    }

    @Test
    fun `mood preserves existing checkin text and repeat keeps the ledger unchanged`() = withDatabase { db ->
        seed(db)
        val old = DailyCheckinEntity(date = date, timeOfDay = "MIDDAY", mood = "Okay", reflectionText = "Existing text",
            isCompleted = false, timestamp = clock.millis())
        val id = db.dailyCheckinDao().insertOrUpdateCheckin(old)
        verifyUndo(db, ProposedAction.LogMood(CoachMood.GOOD), xp = 20, repeatsWithoutReward = true,
            after = { assertEquals(old.copy(id = id, mood = "Good", isCompleted = true), db.dailyCheckinDao().getCheckinDirect(date, "MIDDAY")) },
            restored = { assertEquals(old.copy(id = id), db.dailyCheckinDao().getCheckinDirect(date, "MIDDAY")) })
    }

    @Test
    fun `sleep can restore a previous row or remove a new one`() = withDatabase { db ->
        seed(db)
        val action = ProposedAction.LogSleep(480)
        verifyUndo(db, action, xp = 20, repeatsWithoutReward = true,
            after = { assertEquals(SleepLogEntity(date, "", "", 480, 3), db.sleepDao().getLog(date)) },
            restored = { assertNull(db.sleepDao().getLog(date)) })
        val old = SleepLogEntity(date, "10:00 PM", "05:00 AM", 420, 4, "Existing")
        db.sleepDao().insertOrUpdateSleepLog(old)
        verifyUndo(db, action, xp = 0, repeatsWithoutReward = true,
            after = { assertEquals(480, db.sleepDao().getLog(date)?.durationMinutes) },
            restored = { assertEquals(old, db.sleepDao().getLog(date)) })
    }

    @Test
    fun `food undo removes only the confirmed entry and keeps its reward`() = withDatabase { db ->
        seed(db)
        val original = ProteinLogEntity(date = date, foodName = "Existing food", portionDesc = "Bowl", proteinGrams = 8)
        val originalId = db.nutritionDao().insertProteinLog(original)
        verifyUndo(db, ProposedAction.LogFood("Dal", 20, 200), xp = 10,
            after = {
                val entries = db.nutritionDao().getProteinLogs(date)
                assertEquals(2, entries.size)
                val entry = entries.single { it.id != originalId }
                assertEquals("Dal", entry.foodName)
                assertEquals(20, entry.proteinGrams)
                assertEquals(200, entry.calories)
            }, restored = { assertEquals(listOf(original.copy(id = originalId)), db.nutritionDao().getProteinLogs(date)) })
    }

    @Test
    fun `both quest kinds can be undone and cannot award twice for the same date`() = withDatabase { db ->
        seed(db)
        val routine = db.routineDao().insert(RoutineTemplateEntity(title = "Stretch", startDate = date))
        val item = DailyChecklistItemEntity(date = date, section = "MORNING", title = "Clear desk", xpReward = 15)
        val checklist = db.dailyChecklistDao().insertItem(item)
        verifyUndo(db, ProposedAction.CompleteQuest(routine, CoachQuestKind.ROUTINE), xp = 10, repeatsWithoutReward = true,
            after = { assertNotNull(db.routineDao().completion(routine, date)) }, restored = { assertNull(db.routineDao().completion(routine, date)) })
        verifyUndo(db, ProposedAction.CompleteQuest(checklist, CoachQuestKind.CHECKLIST), xp = 15, repeatsWithoutReward = true,
            after = { assertTrue(db.dailyChecklistDao().getItem(checklist)!!.isCompleted) },
            restored = { assertEquals(item.copy(id = checklist), db.dailyChecklistDao().getItem(checklist)) })
    }

    @Test
    fun `workout undo restores an unfinished session with its exercises`() = withDatabase { db ->
        seed(db)
        val previous = WorkoutSessionEntity(date = date, title = "Original", durationMinutes = 0, notes = "Existing notes")
        val id = db.workoutDao().insertOrUpdateWorkoutSession(previous)
        val exerciseId = db.workoutDao().insertExercise(ExerciseLogEntity(sessionId = id, exerciseName = "Squat", category = "Strength", setsSummary = "1 set"))
        verifyUndo(db, ProposedAction.LogWorkout(40), xp = 30, repeatsWithoutReward = true,
            after = { assertEquals(previous.copy(id = id, durationMinutes = 40, isCompleted = true), db.workoutDao().getSession(date)) },
            restored = {
                assertEquals(previous.copy(id = id), db.workoutDao().getSession(date))
                assertEquals(exerciseId, db.workoutDao().getExercisesForSession(id).first().single().id)
            })
    }

    @Test
    fun `a new workout and a yesterday activity undo without changing XP`() = withDatabase { db ->
        seed(db)
        verifyUndo(db, ProposedAction.LogWorkout(35, "Strength"), xp = 30, repeatsWithoutReward = true,
            after = { assertEquals("Strength", db.workoutDao().getSession(date)?.title) },
            restored = { assertNull(db.workoutDao().getSession(date)) })
        val yesterday = today.minusDays(1)
        verifyUndo(db, ProposedAction.LogActivity(ActivityKind.WALKING, 25, yesterday), xp = 25,
            after = {
                val entry = db.activitySessionDao().getActivitySessionsForDateDirect(yesterday.toString()).single()
                assertEquals(25, entry.durationMinutes)
                assertEquals(ActivityKind.WALKING.label, entry.activityType)
                assertTrue(db.activitySessionDao().getActivitySessionsForDateDirect(date).isEmpty())
            }, restored = { assertTrue(db.activitySessionDao().getActivitySessionsForDateDirect(yesterday.toString()).isEmpty()) })
    }

    @Test
    fun `added task appears in Today data and undo never erases a completion`() = withDatabase { db ->
        seed(db)
        val routines = RoutinesRepository(db, clock)
        val action = ProposedAction.AddTask("Read")
        verifyUndo(db, action, xp = 0,
            after = {
                val quest = routines.quests(date).first().single()
                assertEquals("ONCE", quest.template.recurrence)
                assertTrue(routines.quests(today.plusDays(1).toString()).first().isEmpty())
                val plan = CoachReads(db, clock).todayPlan() as ToolResult.Found<CoachPlan>
                assertEquals(quest.template.id, plan.value.quests.single().id)
            }, restored = { assertTrue(routines.quests(date).first().isEmpty()) })

        val actions = actions(db)
        val token = (actions.execute(action, "add-and-complete") as ExecuteResult.Done).undoToken
        val id = routines.quests(date).first().single().template.id
        routines.complete(id, date, true)
        assertTrue(actions.undo(token) is ExecuteResult.Done)
        assertFalse(db.routineDao().get(id)!!.isActive)
        assertNotNull(db.routineDao().completion(id, date))
        assertEquals(10, db.userProfileDao().getUserProfileDirect()?.currentXp)
    }

    @Test
    fun `maintenance rejects and concurrent confirmation writes and refreshes once`() = withDatabase { db ->
        seed(db)
        val errors = mutableListOf<String>()
        var refreshes = 0
        val queue = UiWriteQueue(CoroutineScope(currentCoroutineContext()), errors::add) { refreshes++ }
        val actions = CoachActions(db, clock, queue)
        val action = ProposedAction.LogWater(250)
        queue.withMaintenance {
            assertEquals(ExecuteResult.Rejected(UiWriteQueue.MAINTENANCE_MESSAGE), actions.execute(action, "one"))
        }
        assertNull(db.waterDao().getLog(date))
        coroutineScope {
            val first = async { actions.execute(action, "one") }
            val second = async { actions.execute(action, "one") }
            assertEquals(first.await(), second.await())
        }
        assertEquals(250, db.waterDao().getLog(date)?.amountMl)
        assertEquals(1, refreshes)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `undo refuses to overwrite a locally edited sleep log`() = withDatabase { db ->
        seed(db)
        val actions = actions(db)
        val token = (actions.execute(ProposedAction.LogSleep(480), "sleep") as ExecuteResult.Done).undoToken
        val edited = SleepLogEntity(date, durationMinutes = 360)
        db.sleepDao().insertOrUpdateSleepLog(edited)
        assertTrue(actions.undo(token) is ExecuteResult.Rejected)
        assertEquals(edited, db.sleepDao().getLog(date))
        assertEquals(20, db.userProfileDao().getUserProfileDirect()?.currentXp)
    }

    private suspend fun seed(db: NewMeDatabase) = NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic"))

    private suspend fun actions(db: NewMeDatabase) = CoachActions(db, clock,
        UiWriteQueue(CoroutineScope(currentCoroutineContext()), { error(it) }))

    private suspend fun verifyUndo(db: NewMeDatabase, action: ProposedAction, xp: Int, repeatsWithoutReward: Boolean = false,
        after: suspend () -> Unit, restored: suspend () -> Unit) {
        val actions = actions(db)
        val beforeXp = checkNotNull(db.userProfileDao().getUserProfileDirect()).currentXp
        val beforeRewards = db.rewardDao().count()
        val result = actions.execute(action, "confirmed")
        assertTrue(result.toString(), result is ExecuteResult.Done)
        assertEquals(result, actions.execute(action, "confirmed"))
        after()
        assertEquals(beforeXp + xp, db.userProfileDao().getUserProfileDirect()?.currentXp)
        val earned = db.rewardDao().observe().first()
        assertEquals(beforeRewards + if (xp > 0) 1 else 0, earned.size)
        assertTrue(actions.undo((result as ExecuteResult.Done).undoToken) is ExecuteResult.Done)
        restored()
        assertEquals(result, actions.execute(action, "confirmed"))
        restored()
        assertEquals(earned, db.rewardDao().observe().first())
        assertEquals(beforeXp + xp, db.userProfileDao().getUserProfileDirect()?.currentXp)
        if (repeatsWithoutReward) {
            assertTrue(actions.execute(action, "new-confirmation") is ExecuteResult.Done)
            after()
            assertEquals(earned, db.rewardDao().observe().first())
            assertEquals(beforeXp + xp, db.userProfileDao().getUserProfileDirect()?.currentXp)
        }
    }
}