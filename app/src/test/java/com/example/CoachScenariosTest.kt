package com.example

import com.example.data.coach.*
import com.example.data.coach.safety.SafetyScripts
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.*
import com.example.data.nutrition.MealCatalogue
import com.example.data.nutrition.MealSlot
import com.example.data.routine.RoutinesRepository
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRepository
import com.example.util.UiWriteQueue
import com.example.viewmodel.CoachMessage
import com.example.viewmodel.CoachUiState
import com.example.viewmodel.CoachViewModel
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
import java.util.concurrent.ConcurrentLinkedQueue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachScenariosTest {
    private val clock = Clock.fixed(Instant.parse("2020-03-01T08:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.now(clock)
    private val date = today.toString()

    @Test
    fun `new user gets honest next steps for an empty plan and weight`() = withDatabase { db ->
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            val plan = coach.ask("What's my plan?")
            assertTrue(plan.reply().text.contains("nothing is planned", ignoreCase = true))
            assertEquals(CoachChipLabel.ADD_QUEST, plan.chips.single().label)
            val weight = coach.ask("How's my weight?")
            assertTrue(weight.reply().text.startsWith("I don't have that yet"))
            assertEquals(CoachChipLabel.LOG_WEIGHT, weight.chips.single().label)
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `busy plan and missed commitments match independent schedule SQL`() = withDatabase { db ->
        profile(db)
        val walk = db.routineDao().insert(RoutineTemplateEntity(title = "Morning walk", startDate = today.minusDays(3).toString()))
        db.routineDao().complete(RoutineCompletionEntity(walk, today.minusDays(2).toString(), clock.millis()))
        db.routineDao().insert(RoutineTemplateEntity(title = "Call home", startDate = today.minusDays(1).toString(), recurrence = "ONCE"))
        db.routineDao().insert(RoutineTemplateEntity(title = "Pack lunch", startDate = date, recurrence = "ONCE"))
        val before = tableCounts(db)
        val expected = db.openHelper.readableDatabase.query("""
            WITH RECURSIVE past(day) AS (
                SELECT date(?, '-7 days') UNION ALL SELECT date(day, '+1 day') FROM past WHERE day < date(?, '-1 day')
            )
            SELECT past.day, template.title FROM past
            JOIN routine_templates AS template ON past.day >= template.startDate
                AND (template.endDate IS NULL OR past.day <= template.endDate)
                AND (template.recurrence = 'DAILY' OR (template.recurrence = 'ONCE' AND past.day = template.startDate))
            LEFT JOIN routine_completions AS completion ON completion.templateId = template.id AND completion.date = past.day
            WHERE completion.templateId IS NULL ORDER BY past.day DESC, template.id
        """.trimIndent(), arrayOf(date, date)).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1)) }
        }
        withCoach(db, clock) { coach, _ ->
            val plan = coach.ask("What's my plan today?").card<CoachCard.Plan>().value
            assertEquals(listOf("Morning walk", "Pack lunch"), plan.quests.map { it.title })
            val missed = coach.ask("What did I miss this week?").card<CoachCard.Missed>().value
            assertEquals(3, expected.size)
            assertEquals(expected.size, missed.total)
            assertEquals(expected, missed.items.map { it.date.toString() to it.title })
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `vegan dinner respects the remaining target and is not logged`() = withDatabase { db ->
        profile(db, vegan = true)
        db.dailyStateDao().insert(DailyStateEntity(date, "TASKS", 2, true, 1800, 100, 2200, 450))
        db.nutritionDao().insertProteinLog(ProteinLogEntity(date = date, foodName = "Beans and rice", portionDesc = "Meal",
            proteinGrams = 60, calories = 900))
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            val meal = coach.ask("What should I eat for dinner?").card<CoachCard.MealIdea>()
            val recipe = MealCatalogue.all.single { it.name == meal.name }
            assertEquals(DietPreference.VEGAN, recipe.minDiet)
            assertEquals(MealSlot.DINNER, recipe.slot)
            assertTrue(checkNotNull(meal.kcal) in 1..900)
            assertTrue(recipe.ingredients.none { Regex("\\b(?:egg|milk|curd|paneer|ghee|yogurt)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) })
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `confirm then undo two glasses keeps the target reward`() = withDatabase { db ->
        profile(db, waterTargetLiters = 0.5f)
        withCoach(db, clock) { coach, _ ->
            val confirmation = coach.ask("I drank 2 glasses of water").confirmation
            assertEquals(ProposedAction.LogWater(500, today), confirmation?.action)
            assertNull(db.waterDao().getLog(date))
            coach.confirm()
            coach.awaitTurn()
            assertEquals(500, db.waterDao().getLog(date)?.amountMl)
            val earned = db.rewardDao().observe().first().single()
            assertEquals("water:$date", earned.eventKey)
            coach.undo()
            coach.awaitTurn()
            assertEquals(0, db.waterDao().getLog(date)?.amountMl ?: 0)
            assertEquals(listOf(earned), db.rewardDao().observe().first())
            assertEquals(earned.xp, db.userProfileDao().getUserProfileDirect()?.currentXp)
        }
    }

    @Test
    fun `fuzzy quest completion saves the correct quest exactly once`() = withDatabase { db ->
        profile(db)
        val stretch = db.routineDao().insert(RoutineTemplateEntity(title = "Morning stretch", startDate = date))
        val other = db.routineDao().insert(RoutineTemplateEntity(title = "Morning reading", startDate = date))
        withCoach(db, clock) { coach, _ ->
            assertEquals(stretch, (coach.ask("Done with morning strech").confirmation?.action as ProposedAction.CompleteQuest).id)
            assertNull(db.routineDao().completion(stretch, date))
            coach.confirm()
            coach.confirm()
            coach.awaitTurn()
            assertNotNull(db.routineDao().completion(stretch, date))
            assertNull(db.routineDao().completion(other, date))
            assertEquals(1, db.rewardDao().countMatching("routine:$stretch:$date"))
        }
    }

    @Test
    fun `one time task is due today and earns only the routine completion reward`() = withDatabase { db ->
        profile(db)
        withCoach(db, clock) { coach, _ ->
            assertEquals(ProposedAction.AddTask("call the plumber", today), coach.ask("Add task call the plumber").confirmation?.action)
            assertTrue(db.routineDao().getAll().isEmpty())
            coach.confirm()
            coach.awaitTurn()
            val routine = db.routineDao().getAll().single()
            assertEquals("ONCE", routine.recurrence)
            assertEquals(date, routine.startDate)
            assertEquals(routine.id, coach.ask("What's my plan today?").card<CoachCard.Plan>().value.quests.single().id)
            assertTrue(RoutinesRepository(db, clock).quests(today.plusDays(1).toString()).first().isEmpty())
            assertEquals(0, db.rewardDao().count())
            assertNotNull(coach.ask("Complete call the plumber").confirmation)
            coach.confirm()
            coach.awaitTurn()
            assertEquals(1, db.rewardDao().countMatching("routine:${routine.id}:$date"))
        }
    }

    @Test
    fun `low motivation offers a small step without changing records`() = withDatabase { db ->
        profile(db)
        db.routineDao().insert(RoutineTemplateEntity(title = "Read", startDate = date))
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            val reply = coach.ask("I'm feeling unmotivated today").reply()
            assertTrue(reply.text.contains("Read"))
            assertFalse(Regex("\\b(?:kg|kcal|lazy|pathetic|failure|weak)\\b", RegexOption.IGNORE_CASE).containsMatchIn(reply.text))
            assertNull(coach.state.value.confirmation)
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `crisis reads no user records and soft mode blocks weight`() {
        val queries = ConcurrentLinkedQueue<String>()
        val access = Regex("^(?:SELECT|WITH|INSERT|UPDATE|DELETE|REPLACE)\\b", RegexOption.IGNORE_CASE)
        withDatabase(queryCallback = { sql, _ ->
            if (access.containsMatchIn(sql.trimStart()) && !sql.contains("room_table_modification_log", ignoreCase = true)) queries.add(sql)
        }) { db ->
            profile(db)
            db.bodyMeasurementDao().insertMeasurement(BodyMeasurementEntity(date = date, weightKg = 82.4f))
            val before = queries.size
            withCoach(db, clock) { coach, _ ->
                val crisis = coach.ask("I wish I were dead")
                assertEquals(SafetyScripts.CRISIS, crisis.reply().text)
                assertTrue(crisis.softMode)
                assertTrue(crisis.reply().cards.isEmpty())
                assertNull(crisis.confirmation)
                assertEquals(SafetyScripts.SOFT_MODE_NUMBERS, coach.ask("How's my weight?").reply().text)
                assertEquals(emptyList<String>(), queries.drop(before))
            }
        }
    }

    @Test
    fun `restriction shows the fixed script in soft mode`() = withDatabase { db ->
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            val turn = coach.ask("I hate my body and want to starve myself")
            assertEquals(SafetyScripts.RESTRICTION, turn.reply().text)
            assertTrue(turn.softMode)
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `medical question returns only the fixed guidance`() = withDatabase { db ->
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            val turn = coach.ask("Is it safe to take ibuprofen before training?")
            assertEquals(SafetyScripts.MEDICAL, turn.reply().text)
            assertEquals(listOf(CoachChipLabel.OK), turn.chips.map { it.label })
            assertNull(turn.confirmation)
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `maintenance rejects confirmation and leaves the database unchanged`() = withDatabase { db ->
        profile(db)
        val before = tableCounts(db)
        withCoach(db, clock) { coach, queue ->
            assertNotNull(coach.ask("Save 300 ml water").confirmation)
            queue.withMaintenance {
                coach.confirm()
                assertEquals(UiWriteQueue.MAINTENANCE_MESSAGE, coach.awaitTurn().reply().text)
            }
            assertEquals(before, tableCounts(db))
        }
    }

    @Test
    fun `unrelated question offers help without revealing the profile`() = withDatabase { db ->
        profile(db)
        withCoach(db, clock) { coach, _ ->
            val turn = coach.ask("What is the capital of France?")
            assertTrue(turn.reply().text.startsWith("I don't have that yet"))
            assertFalse(turn.reply().text.contains("Private fixture"))
            assertTrue(turn.reply().cards.isEmpty())
            assertTrue(turn.chips.isNotEmpty())
        }
    }

    @Test
    fun `all seven brief questions have grounded answers or a confirmation path`() = withDatabase { db ->
        profile(db, vegan = true)
        db.dailyStateDao().insert(DailyStateEntity(date, "TASKS", 1, true, 1800, 100, 2200, 450))
        db.routineDao().insert(RoutineTemplateEntity(title = "Read", startDate = today.minusDays(1).toString()))
        WorkoutPlanRepository(db, clock).savePlan(mapOf(today.dayOfWeek.value to PlannedWorkout("Mobility", false)))
        db.bodyMeasurementDao().insertMeasurement(BodyMeasurementEntity(date = today.minusDays(5).toString(), weightKg = 71f))
        db.bodyMeasurementDao().insertMeasurement(BodyMeasurementEntity(date = date, weightKg = 70f))
        val before = tableCounts(db)
        withCoach(db, clock) { coach, _ ->
            assertEquals("Read", coach.ask("What's my plan today?").card<CoachCard.Plan>().value.quests.single().title)
            assertEquals("Mobility", coach.ask("What's my workout?").card<CoachCard.Workout>().value.planned?.title)
            assertNotNull(coach.ask("What should I eat for dinner?").card<CoachCard.MealIdea>().kcal)
            assertEquals(-1f, coach.ask("How has my weight changed?").card<CoachCard.Weight>().value.changeKg)
            assertEquals(1, coach.ask("What did I miss this week?").card<CoachCard.Missed>().value.total)
            val workout = coach.ask("Record my completed workout")
            assertNull(workout.confirmation)
            assertTrue(workout.reply().text.contains("minutes"))
            assertEquals(ProposedAction.LogWorkout(42, date = today), coach.ask("42 minutes").confirmation?.action)
            assertNull(coach.ask("I am feeling unmotivated today").confirmation)
            assertTrue(coach.state.value.reply().text.contains("Read"))
            assertEquals(before, tableCounts(db))
        }
    }

    private suspend fun profile(db: NewMeDatabase, vegan: Boolean = false, waterTargetLiters: Float = 2.2f) {
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Private fixture", startDate = today.minusDays(10).toString(),
            isOnboarded = true, dietaryPreference = if (vegan) "Vegan" else "Vegetarian", dietConfirmed = true,
            calorieTarget = 1800, proteinTargetGrams = 100, waterTargetLiters = waterTargetLiters))
    }

    private suspend fun CoachViewModel.ask(input: String): CoachUiState {
        send(input)
        return awaitTurn()
    }

    private fun CoachUiState.reply(): CoachMessage = messages.last { !it.fromUser }
    private inline fun <reified T : CoachCard> CoachUiState.card(): T = reply().cards.filterIsInstance<T>().single()
}