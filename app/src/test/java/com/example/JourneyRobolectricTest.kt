package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.backup.BackupStore
import com.example.data.coach.DietPreference
import com.example.data.local.DatabaseMigrations
import com.example.data.local.NewMeDatabase
import com.example.data.local.SummaryTracking
import com.example.data.local.entity.*
import com.example.data.moment.MomentsRepository
import com.example.data.nutrition.MealCatalogue
import com.example.data.repository.*
import com.example.data.routine.RoutinesRepository
import com.example.data.reminder.ReminderRepository
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRepository
import com.example.data.workout.WorkoutWeekProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JourneyRobolectricTest {
    @get:Rule val migration = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), NewMeDatabase::class.java)
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2020-03-01T12:00:00Z"), ZoneOffset.UTC)
    private val summaryTables = listOf("daily_state", "daily_checklist", "meal_plans", "protein_logs", "water_logs", "sleep_logs",
        "workout_sessions", "activity_sessions", "cardio_logs", "daily_checkins", "reward_ledger", "routine_completions", "tracking_day_totals")

    private fun syntheticValues(fields: org.json.JSONArray): List<Any?> = List(fields.length()) { index ->
        val field = fields.getJSONObject(index)
        val column = field.getString("columnName")
        when {
            column == "sessionKey" -> "synthetic-session"
            column == "date" || column == "startDate" || column == "prepDate" -> "2020-01-01"
            column == "startEpochMillis" -> 1L
            column == "timeOfDay" -> "MORNING"
            column == "status" -> "PAUSED"
            column == "currentXp" -> 1240L
            column == "currentLevel" -> 3L
            column == "age" -> 30L
            column == "heightCm" -> 170.0
            !field.optBoolean("notNull") -> null
            field.getString("affinity") == "INTEGER" -> 1L
            field.getString("affinity") == "REAL" -> 70.0
            else -> "synthetic_$column"
        }
    }

    @Test
    fun `schema six upgrade preserves synthetic values in every released table`() =
        verifyMigration(6, 7, DatabaseMigrations.MIGRATION_6_7)

    @Test
    fun `schema seven upgrade preserves every value and adds a null end date`() =
        verifyMigration(7, 8, DatabaseMigrations.MIGRATION_7_8)

    @Test
    fun `schema eight upgrade preserves every value and adds plan and diet defaults`() =
        verifyMigration(8, 9, DatabaseMigrations.MIGRATION_8_9)

    private fun verifyMigration(fromVersion: Int, toVersion: Int, vararg migrations: androidx.room.migration.Migration) {
        val schema = context.assets.open("com.example.data.local.NewMeDatabase/$fromVersion.json").bufferedReader()
            .use { JSONObject(it.readText()).getJSONObject("database") }
        val entities = schema.getJSONArray("entities")
        val name = "synthetic-journey-$fromVersion-$toVersion.db"
        val old = migration.createDatabase(name, fromVersion)
        val columns = mutableMapOf<String, List<String>>()
        val before = mutableMapOf<String, List<String?>>()
        old.execSQL("PRAGMA defer_foreign_keys = ON")
        for (index in 0 until entities.length()) {
            val entity = entities.getJSONObject(index)
            val table = entity.getString("tableName")
            val fields = entity.getJSONArray("fields")
            val names = List(fields.length()) { fields.getJSONObject(it).getString("columnName") }
            val values = syntheticValues(fields)
            old.execSQL("INSERT INTO `$table` (${names.joinToString(",") { "`$it`" }}) VALUES (${names.joinToString(",") { "?" }})", values.toTypedArray())
            columns[table] = names
            old.query("SELECT * FROM `$table`").use { cursor -> cursor.moveToFirst(); before[table] = names.indices.map { if (cursor.isNull(it)) null else cursor.getString(it) } }
        }
        old.close()
        val upgraded = migration.runMigrationsAndValidate(name, toVersion, true, *migrations)
        for ((table, names) in columns) upgraded.query("SELECT ${names.joinToString(",") { "`$it`" }} FROM `$table`").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Changed released records in $table", before[table], names.indices.map { if (cursor.isNull(it)) null else cursor.getString(it) })
        }
        if (fromVersion == 6) upgraded.query("SELECT dashboardSetupDone, enabledModules FROM app_settings").use { cursor ->
            cursor.moveToFirst(); assertEquals(0, cursor.getInt(0)); assertTrue(cursor.getString(1).contains("ROUTINES"))
        }
        if (fromVersion == 7) upgraded.query("SELECT endDate FROM routine_templates").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0))
        }
        if (fromVersion == 8) {
            upgraded.query("SELECT calories FROM protein_logs").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
            }
            upgraded.query("SELECT dietConfirmed FROM user_profile").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            upgraded.query("SELECT * FROM workout_plan_day").use { cursor -> assertFalse(cursor.moveToFirst()) }
            SummaryTracking.install(upgraded)
            upgraded.query("SELECT name FROM sqlite_master WHERE type = 'trigger' AND tbl_name = 'workout_plan_day'").use { cursor ->
                assertFalse(cursor.moveToFirst())
            }
        }
        upgraded.close()
    }

    @Test
    fun `meal preferences save the latest profile and survive backup`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", dietType = "Original diet type"))
            val original = checkNotNull(db.userProfileDao().getUserProfileDirect())
            assertFalse(original.dietConfirmed)
            repository.saveMealPreferences(DietPreference.VEGAN, listOf(" Coconut ", "coconut", " milk"), true)
            val expected = original.copy(dietaryPreference = "Vegan", dietConfirmed = true, avoidedFoods = "coconut,milk", usesRecommendedPlan = true)
            assertEquals(expected, db.userProfileDao().getUserProfileDirect())
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.saveMealPreferences(DietPreference.VEGETARIAN, listOf("a".repeat(41)), false) }
            }
            assertEquals(expected, db.userProfileDao().getUserProfileDirect())
            val store = BackupStore(db, context)
            val password = "synthetic-test-password".toCharArray()
            val prepared = store.prepare(store.export(password), password)
            repository.resetAllData()
            store.restore(prepared)
            assertEquals(expected, db.userProfileDao().getUserProfileDirect())
        } finally { db.close() }
    }

    @Test
    fun `workout plan versions and rest days survive backup`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val mondayClock = Clock.offset(clock, Duration.ofDays(1))
            val wednesdayClock = Clock.offset(clock, Duration.ofDays(3))
            val monday = LocalDate.now(mondayClock)
            val repository = NewMeRepository(db, wednesdayClock)
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", startDate = monday.toString(), weeklyWorkoutsTarget = 4))
            val initial = WorkoutPlanRepository(db, mondayClock)
            val fullBody = PlannedWorkout("Full body", false)
            initial.savePlan(mapOf(1 to fullBody, 3 to PlannedWorkout("", true)))
            assertTrue(db.workoutPlanDao().getAll().all { it.effectiveFrom == monday.toString() })
            assertEquals(fullBody, initial.plannedFor(monday))
            val plan = WorkoutPlanRepository(db, wednesdayClock)
            plan.savePlan(mapOf(1 to PlannedWorkout("Upper body", false), 3 to null))
            plan.savePlan(mapOf(1 to PlannedWorkout("Upper body", false)))
            assertEquals(4, db.workoutPlanDao().getAll().size)
            assertEquals(fullBody, plan.plannedFor(monday))
            assertEquals(PlannedWorkout("Upper body", false), plan.plannedFor(monday.plusWeeks(1)))
            assertTrue(checkNotNull(plan.plannedFor(monday.plusDays(2))).isRest)
            assertNull(plan.plannedFor(monday.plusDays(9)))
            assertTrue(db.workoutPlanDao().getAll().filter { it.effectiveFrom != monday.toString() }.all { it.effectiveFrom == monday.plusDays(3).toString() })
            repository.addExercise(monday.toString(), "Synthetic press", "Chest", "2 sets", "")
            assertEquals("Full body", db.workoutDao().getSession(monday.toString())?.title)
            assertFalse(checkNotNull(db.workoutDao().getSession(monday.toString())).isCompleted)
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.addExercise(ExerciseLogEntity(sessionId = 9999, exerciseName = "Orphan", category = "Chest", setsSummary = "", previousPerformance = "")) }
            }
            for ((day, completed) in listOf(monday.minusDays(1) to true, monday.plusDays(1) to true, monday.plusDays(2) to false)) {
                db.workoutDao().insertOrUpdateWorkoutSession(WorkoutSessionEntity(date = day.toString(), isCompleted = completed))
            }
            assertEquals(WorkoutWeekProgress(1, 4), plan.weekProgress(monday))
            assertEquals(WorkoutWeekProgress(1, 4), plan.weekProgress(monday.minusDays(1)))
            assertEquals(WorkoutWeekProgress(0, 4), plan.weekProgress(monday.plusWeeks(1)))
            val expected = db.workoutPlanDao().getAll()
            val store = BackupStore(db, context)
            val password = "synthetic-test-password".toCharArray()
            val backup = store.prepare(store.export(password), password)
            repository.resetAllData()
            store.restore(backup)
            assertEquals(expected, db.workoutPlanDao().getAll())
        } finally { db.close() }
    }

    @Test
    fun `food logging stores optional calories and backup keeps them`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            val today = LocalDate.now(clock).toString()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            repository.logProteinFood(today, "Cooked beans", "One bowl", 18, 320)
            repository.logProteinFood(today, "Other food", "One serving", 12)
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.logProteinFood(today, "Invalid", "Serving", 12, 5001) } }
            val expected = mapOf("Cooked beans" to 320, "Other food" to null)
            assertEquals(expected, db.nutritionDao().getProteinLogs(today).associate { it.foodName to it.calories })
            val store = BackupStore(db, context)
            val password = "synthetic-test-password".toCharArray()
            val prepared = store.prepare(store.export(password), password)
            repository.resetAllData()
            store.restore(prepared)
            assertEquals(expected, db.nutritionDao().getProteinLogs(today).associate { it.foodName to it.calories })
        } finally { db.close() }
    }

    @Test
    fun `opening an unrecorded past day never creates suggested meals`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            val yesterday = LocalDate.now(clock).minusDays(1).toString()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", usesRecommendedPlan = true, startDate = yesterday))
            assertTrue(db.nutritionDao().getMealsForDateDirect(yesterday).isEmpty())
            repository.ensureDateInitialized(yesterday)
            assertTrue("Browsing yesterday must not invent a meal plan", db.nutritionDao().getMealsForDateDirect(yesterday).isEmpty())
        } finally { db.close() }
    }

    @Test
    fun `only opted-in today seeds a confirmed vegan menu`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            val today = LocalDate.now(clock)
            val vegan = UserProfileEntity(name = "Synthetic User", dietaryPreference = "Vegan", dietConfirmed = true, avoidedFoods = "tofu")
            repository.completeOnboarding(vegan)
            assertTrue(db.nutritionDao().getMealsForDateDirect(today.toString()).isEmpty())
            repository.resetAllData()
            repository.completeOnboarding(vegan.copy(usesRecommendedPlan = true))
            val meals = db.nutritionDao().getMealsForDateDirect(today.toString())
            assertTrue(meals.size >= 3)
            assertTrue(meals.all { row -> MealCatalogue.all.any { it.name == row.name && it.minDiet == DietPreference.VEGAN && "firm tofu" !in it.ingredients } })
            assertFalse(repository.planMeals(today.toString()))
            assertEquals(meals, db.nutritionDao().getMealsForDateDirect(today.toString()))
            val tomorrow = today.plusDays(1).toString()
            repository.ensureDateInitialized(tomorrow)
            assertTrue(db.nutritionDao().getMealsForDateDirect(tomorrow).isEmpty())
        } finally { db.close() }
    }

    @Test
    fun `meal swap preserves slot and cannot replace manual or completed rows`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            val today = LocalDate.now(clock).toString()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", usesRecommendedPlan = true))
            val original = db.nutritionDao().getMealsForDateDirect(today).first { it.slot == "Lunch" }
            val manual = original.copy(id = 0, name = "My lunch", source = "Manual")
            val manualId = repository.addMeal(manual)
            assertFalse(repository.swapMeal(manual.copy(id = manualId)))
            assertEquals(manual.copy(id = manualId), db.nutritionDao().getMeal(manualId))
            assertTrue(repository.swapMeal(original))
            val swapped = checkNotNull(db.nutritionDao().getMeal(original.id))
            assertEquals(original.slot, swapped.slot)
            assertNotEquals(original.name, swapped.name)
            repository.toggleMealCompleted(swapped)
            assertFalse(repository.swapMeal(swapped))
            assertEquals(swapped.copy(isCompleted = true), db.nutritionDao().getMeal(original.id))
        } finally { db.close() }
    }

    @Test
    fun `quick weight logging keeps optional measurements and notes`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            val today = LocalDate.now(clock).toString()
            val earlier = LocalDate.now(clock).minusDays(1).toString()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", startDate = earlier))
            repository.saveMeasurement(BodyMeasurementEntity(date = today, weightKg = 70f, bodyFatPercent = 25f,
                skeletalMuscleKg = 32f, waistCm = 83f, bmi = 24f, notes = "Synthetic note"))
            val original = checkNotNull(db.bodyMeasurementDao().getMeasurementForDateDirect(today))
            repository.logWeight(today, 69f)
            assertEquals(original.copy(weightKg = 69f), db.bodyMeasurementDao().getMeasurementForDateDirect(today))
            assertEquals(69f, db.userProfileDao().getUserProfileDirect()?.currentWeightKg)
            repository.logWeight(earlier, 72f)
            assertEquals(72f, db.bodyMeasurementDao().getMeasurementForDateDirect(earlier)?.weightKg)
            assertEquals(69f, db.userProfileDao().getUserProfileDirect()?.currentWeightKg)
            val error = assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.logWeight(today, 20f) } }
            assertEquals("Enter a weight from 30 to 300 kg.", error.message)
            assertEquals(original.copy(weightKg = 69f), db.bodyMeasurementDao().getMeasurementForDateDirect(today))
        } finally { db.close() }
    }

    @Test
    fun `routine rewards archive and backup persist`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val routines = RoutinesRepository(db, clock)
            assertTrue(db.routineDao().getAll().isEmpty())
            db.settingsDao().save(AppSettingsEntity(enabledModules = "WATER"))
            routines.applyPacks(context, setOf("morning"))
            assertEquals(5, db.routineDao().getAll().size)
            assertEquals(setOf("WATER", "ROUTINES"), db.settingsDao().get()!!.enabledModules.split(',').toSet())
            val routine = db.routineDao().getAll().first()
            repeat(3) { routines.complete(routine.id, "2020-03-01", true) }
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            routines.complete(routine.id, "2020-03-01", false)
            routines.complete(routine.id, "2020-03-01", true)
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            ReminderRepository(db, clock).save("routine:${routine.id}", 13 * 60, true, false, routineId = routine.id)
            assertTrue(ReminderRepository(db, clock).plan().any { it.key == "routine:${routine.id}" })
            // Archiving must retain completions so past days cannot be rewritten by removal.
            routines.archive(routine.id)
            routines.applyPacks(context, setOf("morning"))
            assertEquals(5, db.routineDao().getAll().size)
            assertFalse(db.routineDao().get(routine.id)!!.isActive)
            assertNotNull(db.routineDao().completion(routine.id, "2020-03-01"))
            assertNull(db.reminderDao().get("routine:${routine.id}"))
            val retained = db.routineDao().getAll().first { it.isActive }.copy(endDate = "2020-03-10")
            db.routineDao().update(retained)
            val backup = BackupStore(db, context)
            val password = "synthetic-test-password".toCharArray()
            val prepared = backup.prepare(backup.export(password), password)
            NewMeRepository(db, clock).resetAllData()
            backup.restore(prepared)
            assertEquals(5, db.routineDao().getAll().size)
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            assertEquals(retained, db.routineDao().get(retained.id))
        } finally { db.close() }
    }

    @Test
    fun `archive undo and restore keep past quests rewards and reminders safe`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save(AppSettingsEntity(enabledModules = "WATER"))
            val routines = RoutinesRepository(db, clock)
            val today = LocalDate.now(clock)
            val past = (1L..3L).map { today.minusDays(it).toString() }
            val id = routines.save(RoutineTemplateEntity(title = "Synthetic history", startDate = past.last()))
            assertEquals(setOf("WATER", "ROUTINES"), db.settingsDao().get()!!.enabledModules.split(',').toSet())
            for (date in past) routines.complete(id, date, true)
            val original = db.routineDao().get(id)!!
            val history = past.associateWith { date -> routines.quests(date).first().map { it.template.id to it.completed } }
            val xp = db.userProfileDao().getUserProfileDirect()!!.currentXp
            val reminders = ReminderRepository(db, clock)
            reminders.save("routine:$id", 13 * 60, true, false, routineId = id)
            assertTrue(reminders.plan().any { it.key == "routine:$id" })
            val archive = routines.archive(id)
            assertEquals(today.minusDays(1).toString(), db.routineDao().get(id)!!.endDate)
            assertFalse(db.routineDao().get(id)!!.isActive)
            assertNull(db.reminderDao().get("routine:$id"))
            assertTrue(reminders.plan().none { it.key == "routine:$id" })
            for (date in past) assertEquals(history[date], routines.quests(date).first().map { it.template.id to it.completed })
            assertEquals(xp, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            routines.undoArchive(archive)
            assertEquals(original, db.routineDao().get(id))
            assertTrue(reminders.plan().any { it.key == "routine:$id" })
            routines.archive(id)
            val restoredId = routines.restore(id)
            assertNotEquals(id, restoredId)
            val restored = db.routineDao().get(restoredId)!!
            assertEquals(today.toString(), restored.startDate)
            assertNull(restored.endDate)
            assertTrue(restored.isActive)
            assertTrue(db.routineDao().get(id)!!.isActive)
            assertEquals(today.minusDays(1).toString(), db.routineDao().get(id)!!.endDate)
            for (date in past) assertEquals(history[date], routines.quests(date).first().map { it.template.id to it.completed })
            assertThrows(IllegalArgumentException::class.java) { runBlocking { routines.deleteForever(id) } }
            assertNotNull(db.routineDao().get(id))
            val unused = routines.save(RoutineTemplateEntity(title = "Synthetic unused", startDate = today.toString()))
            routines.archive(unused)
            routines.deleteForever(unused)
            assertNull(db.routineDao().get(unused))
            assertEquals(xp, db.userProfileDao().getUserProfileDirect()!!.currentXp)
        } finally { db.close() }
    }

    @Test
    fun `same day archive retains its completion and restore starts tomorrow`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val routines = RoutinesRepository(db, clock)
            val today = LocalDate.now(clock)
            val id = routines.save(RoutineTemplateEntity(title = "Synthetic same day", startDate = today.toString()))
            routines.complete(id, today.toString(), true)
            val original = db.routineDao().get(id)!!
            routines.archive(id)
            assertEquals(today.toString(), db.routineDao().get(id)!!.endDate)
            assertEquals(listOf(id), routines.quests(today.toString()).first().filter { it.completed }.map { it.template.id })
            assertNotNull(db.routineDao().completion(id, today.toString()))
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            val restoredId = routines.restore(id)
            val restored = db.routineDao().get(restoredId)!!
            assertEquals(original.copy(id = restoredId, startDate = today.plusDays(1).toString(), createdAt = clock.millis()), restored)
            assertEquals(listOf(id), routines.quests(today.toString()).first().map { it.template.id })
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
        } finally { db.close() }
    }

    @Test
    fun `schedule edits preserve history and move reminders to tomorrow row`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Unconfined)
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val routines = RoutinesRepository(db, clock)
            val today = LocalDate.now(clock)
            val past = (1L..3L).map { today.minusDays(it).toString() }
            val id = routines.save(RoutineTemplateEntity(title = "Synthetic schedule", startDate = past.last(), sortOrder = 42, source = "STARTER:synthetic"))
            for (date in past + today.toString()) routines.complete(id, date, true)
            val history = past.associateWith { date -> routines.quests(date).first().map { it.template.id to it.completed } }
            ReminderRepository(db, clock).save("routine:$id", 13 * 60, true, false, routineId = id)
            val errors = mutableListOf<String>()
            val writes = com.example.util.UiWriteQueue(scope, errors::add)
            val model = com.example.viewmodel.RoutinesViewModel(db, ApplicationProvider.getApplicationContext<android.app.Application>(), clock, scope, writes)
            var saved = false
            model.save(db.routineDao().get(id)!!.copy(recurrence = "WEEKLY", daysOfWeekMask = 1), true, 14 * 60, false) { saved = true }
            writes.awaitIdle()
            assertTrue(saved)
            assertTrue(errors.toString(), errors.isEmpty())
            val rows = db.routineDao().getAll()
            assertEquals(2, rows.size)
            val replacement = rows.single { it.id != id }
            assertEquals(today.toString(), db.routineDao().get(id)!!.endDate)
            assertEquals(today.plusDays(1).toString(), replacement.startDate)
            assertEquals("WEEKLY", replacement.recurrence)
            assertEquals("STARTER:synthetic", replacement.source)
            assertEquals(42, replacement.sortOrder)
            assertNull(db.reminderDao().get("routine:$id"))
            assertEquals(14 * 60, db.reminderDao().get("routine:${replacement.id}")!!.minuteOfDay)
            for (date in past) assertEquals(history[date], routines.quests(date).first().map { it.template.id to it.completed })
            assertEquals(listOf(id), routines.quests(today.toString()).first().map { it.template.id })
            assertEquals(listOf(replacement.id), routines.quests(today.plusDays(1).toString()).first().map { it.template.id })
            assertEquals(40, db.userProfileDao().getUserProfileDirect()!!.currentXp)

            val tomorrowClock = Clock.offset(clock, Duration.ofDays(1))
            val tomorrowRoutines = RoutinesRepository(db, tomorrowClock)
            repeat(2) { tomorrowRoutines.complete(replacement.id, today.plusDays(1).toString(), true) }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { tomorrowRoutines.complete(id, today.plusDays(1).toString(), true) } }
            assertEquals(50, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            tomorrowRoutines.save(RoutineTemplateEntity(title = "Synthetic neighbor", startDate = today.plusDays(1).toString(), sortOrder = 99))
            tomorrowRoutines.move(replacement.id, 1)
            assertEquals(42, db.routineDao().get(id)!!.sortOrder)
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            db.close()
        }
    }

    @Test
    fun `only protected schedules create versions and cosmetic edits keep identity`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val routines = RoutinesRepository(db, clock)
            val today = LocalDate.now(clock)
            val pendingId = routines.save(RoutineTemplateEntity(title = "Synthetic pending", startDate = today.toString()))
            assertEquals(pendingId, routines.save(db.routineDao().get(pendingId)!!.copy(recurrence = "ONCE", startDate = today.plusDays(1).toString())))
            assertEquals(1, db.routineDao().getAll().size)
            val completedId = routines.save(RoutineTemplateEntity(title = "Synthetic completed", startDate = today.toString()))
            routines.complete(completedId, today.toString(), true)
            val completedReplacement = routines.save(db.routineDao().get(completedId)!!.copy(recurrence = "ONCE"))
            assertNotEquals(completedId, completedReplacement)
            assertEquals(today.toString(), db.routineDao().get(completedId)!!.endDate)

            for (field in listOf("recurrence", "weekdays", "monthday", "start")) {
                val id = routines.save(RoutineTemplateEntity(title = "Synthetic $field", startDate = today.minusDays(3).toString()))
                val original = db.routineDao().get(id)!!
                val edited = when (field) {
                    "recurrence" -> original.copy(recurrence = "MONTHLY")
                    "weekdays" -> original.copy(daysOfWeekMask = 31)
                    "monthday" -> original.copy(dayOfMonth = 15)
                    else -> original.copy(startDate = today.toString())
                }
                val replacement = routines.save(edited)
                assertNotEquals("$field must preserve the started row", id, replacement)
                assertEquals(original.copy(endDate = today.toString()), db.routineDao().get(id))
                assertEquals(today.plusDays(1).toString(), db.routineDao().get(replacement)!!.startDate)
            }
            val before = db.routineDao().getAll().size
            val cosmetic = db.routineDao().get(completedReplacement)!!.copy(title = "Synthetic renamed", iconKey = "moon", category = "CUSTOM", source = "changed")
            assertEquals(completedReplacement, routines.save(cosmetic))
            assertEquals(before, db.routineDao().getAll().size)
            assertEquals(cosmetic.copy(source = "USER"), db.routineDao().get(completedReplacement))
            assertEquals(10, db.userProfileDao().getUserProfileDirect()!!.currentXp)
        } finally { db.close() }
    }

    @Test
    fun `summary streak matches pure rules and write query count stays constant with two thousand cached days`() = runBlocking {
        val queries = AtomicInteger()
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.trimStart().startsWith("SELECT", ignoreCase = true) && !sql.contains("room_table_modification_log")) queries.incrementAndGet()
            }, Executor { command -> command.run() }).build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val summaries = DaySummaryRepository(db, clock)
            summaries.sync()
            queries.set(0)
            summaries.sync()
            val smallCount = queries.get()
            assertTrue(smallCount > 0)
            val today = LocalDate.now(clock)
            val qualifying = mutableSetOf<LocalDate>()
            db.withTransaction {
                val current = db.dailyStateDao().get(today.toString())!!
                for (offset in 1..2000) {
                    val date = today.minusDays(offset.toLong())
                    val met = offset % 3 != 0
                    if (met) qualifying.add(date)
                    db.dailyStateDao().insert(current.copy(date = date.toString()))
                    db.daySummaryDao().save(DaySummaryEntity(date.toString(), met, if (met) 3 else 0, 3, 0, 0, clock.millis()))
                    db.daySummaryDao().clearDirty(date.toString())
                }
            }
            queries.set(0)
            summaries.sync()
            assertEquals(smallCount, queries.get())
            assertEquals(DailyProgressRules.streak(today, qualifying), db.daySummaryDao().streak(today.toString()))
        } finally { db.close() }
    }

    @Test
    fun `moment partial answers survive restart and completion rewards once without overriding manual sleep`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val morning = Clock.fixed(Instant.parse("2020-03-01T08:00:00Z"), ZoneOffset.UTC)
            NewMeRepository(db, morning).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save((db.settingsDao().get() ?: AppSettingsEntity()).copy(dashboardSetupDone = true, momentTypes = "sleep,mood,focus"))
            val repository = com.example.data.moment.MomentsRepository(db, morning)
            var prepared = repository.prepare()!!
            assertEquals(0, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            prepared = repository.answer(prepared.candidate, "sleep", "450:4")!!
            prepared = com.example.data.moment.MomentsRepository(db, morning).prepare()!!
            assertEquals("450:4", prepared.answers["sleep"])
            prepared = repository.answer(prepared.candidate, "mood", "Good")!!
            val candidate = prepared.candidate
            assertNull(repository.answer(candidate, "focus", "Move"))
            assertEquals("Moment", db.sleepDao().getLog("2020-03-01")!!.source)
            assertEquals(450, db.sleepDao().getLog("2020-03-01")!!.durationMinutes)
            assertEquals("Good", db.dailyCheckinDao().getCheckinDirect("2020-03-01", "MORNING")!!.mood)
            assertEquals(20, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            assertNull(repository.answer(candidate, "focus", "Move"))
            assertEquals(20, db.userProfileDao().getUserProfileDirect()!!.currentXp)
            assertNull(repository.prepare())
            NewMeRepository(db, morning).resetAllData()
            NewMeRepository(db, morning).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save(AppSettingsEntity(dashboardSetupDone = true, momentTypes = "sleep,mood,focus"))
            val manual = SleepLogEntity("2020-03-01", bedtime = "22:30", wakeTime = "05:30", durationMinutes = 420, qualityRating = 2)
            db.sleepDao().insertOrUpdateSleepLog(manual)
            val withManual = repository.prepare()!!
            assertEquals("mood", withManual.card!!.type)
            val focused = repository.answer(withManual.candidate, "mood", "Good")!!
            assertNull(repository.answer(focused.candidate, "focus", "Move"))
            assertEquals(manual, db.sleepDao().getLog("2020-03-01"))
        } finally { db.close() }
    }

    @Test
    fun `summary trigger installation replaces legacy names and then performs no writes`() {
        val reads = AtomicInteger()
        val writes = AtomicInteger()
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.trimStart().startsWith("SELECT", ignoreCase = true) && sql.contains("sqlite_master")) reads.incrementAndGet()
                if (sql.startsWith("CREATE TRIGGER", ignoreCase = true) || sql.startsWith("DROP TRIGGER", ignoreCase = true)) writes.incrementAndGet()
            }, Executor { command -> command.run() }).build()
        try {
            val sql = db.openHelper.writableDatabase
            sql.execSQL("CREATE TRIGGER summary_daily_state_insert AFTER INSERT ON daily_state BEGIN INSERT OR IGNORE INTO summary_dirty(date) VALUES (NEW.date); END")
            val expected = summaryTables.flatMap { table -> listOf("insert", "update", "delete").map { event -> "summary_v2_${table}_$event" } }.toSet()
            fun triggerNames(): Set<String> = sql.query("SELECT name FROM sqlite_master WHERE type = 'trigger' AND name GLOB 'summary_*'").use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
            fun dirtyDates(): Set<String> = sql.query("SELECT date FROM summary_dirty").use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
            SummaryTracking.install(sql)
            assertEquals(expected, triggerNames())
            val installedWrites = writes.get()
            reads.set(0)
            SummaryTracking.install(sql)
            assertEquals(1, reads.get())
            assertEquals(installedWrites, writes.get())
            assertEquals(expected, triggerNames())
            sql.execSQL("CREATE TABLE summary_extra (date TEXT NOT NULL)")
            val extended = expected + setOf("summary_v2_summary_extra_insert", "summary_v2_summary_extra_update", "summary_v2_summary_extra_delete")
            SummaryTracking.install(sql, listOf("summary_extra"))
            assertEquals(extended, triggerNames())
            val extendedWrites = writes.get()
            reads.set(0)
            SummaryTracking.install(sql, listOf("summary_extra"))
            assertEquals(1, reads.get())
            assertEquals(extendedWrites, writes.get())
            sql.execSQL("INSERT INTO summary_extra(date) VALUES ('2020-01-01')")
            assertEquals(setOf("2020-01-01"), dirtyDates())
            sql.execSQL("DELETE FROM summary_dirty")
            sql.execSQL("UPDATE summary_extra SET date = '2020-01-02'")
            assertEquals(setOf("2020-01-01", "2020-01-02"), dirtyDates())
            sql.execSQL("DELETE FROM summary_dirty")
            sql.execSQL("DELETE FROM summary_extra")
            assertEquals(setOf("2020-01-02"), dirtyDates())
            SummaryTracking.install(sql)
            assertEquals(expected, triggerNames())
            assertThrows(android.database.sqlite.SQLiteException::class.java) {
                SummaryTracking.install(sql, listOf("missing_summary_source"))
            }
            assertEquals(expected, triggerNames())
        } finally { db.close() }
    }

    @Test
    fun `every summary source marks its date dirty`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val schema = context.assets.open("com.example.data.local.NewMeDatabase/7.json").bufferedReader()
                .use { JSONObject(it.readText()).getJSONObject("database") }
            val entities = schema.getJSONArray("entities")
            val covered = mutableSetOf<String>()
            db.withTransaction {
                val sql = db.openHelper.writableDatabase
                SummaryTracking.install(sql)
                sql.execSQL("PRAGMA defer_foreign_keys = ON")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    val table = entity.getString("tableName")
                    if (table == "summary_dirty") continue
                    val fields = entity.getJSONArray("fields")
                    val names = List(fields.length()) { fields.getJSONObject(it).getString("columnName") }
                    sql.execSQL("DELETE FROM summary_dirty")
                    sql.execSQL("INSERT INTO `$table` (${names.joinToString(",") { "`$it`" }}) VALUES (${names.joinToString(",") { "?" }})", syntheticValues(fields).toTypedArray())
                    if (table in summaryTables) {
                        assertEquals("Dirty date missing after writing $table", listOf("2020-01-01"), db.daySummaryDao().dirty(2))
                        covered.add(table)
                    }
                }
            }
            assertEquals(summaryTables.toSet(), covered)
        } finally { db.close() }
    }

    @Test
    fun `one refresh catches up 120 missing days and streaks`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save((db.settingsDao().get() ?: AppSettingsEntity()).copy(goalChosen = true))
            val today = LocalDate.now(clock)
            val targets = db.dailyStateDao().get(today.toString())!!.copy(goalType = "TASKS", goalTarget = 1, goalEnabled = true)
            val routineId = db.routineDao().insert(RoutineTemplateEntity(title = "Synthetic catch-up routine", startDate = today.minusDays(119).toString()))
            db.withTransaction {
                repeat(120) { offset ->
                    val date = today.minusDays(offset.toLong()).toString()
                    db.dailyStateDao().insert(targets.copy(date = date))
                    db.routineDao().complete(RoutineCompletionEntity(routineId, date, clock.millis()))
                }
                db.openHelper.writableDatabase.execSQL("UPDATE daily_state SET goalType = 'TASKS', goalTarget = 1, goalEnabled = 1")
                db.openHelper.writableDatabase.execSQL("DELETE FROM day_summary")
                db.openHelper.writableDatabase.execSQL("DELETE FROM summary_dirty")
            }
            assertEquals(120, db.daySummaryDao().missing(120).size)
            val gamification = GamificationRepository(db, clock)
            var calls = 0
            var missingAfterFirst = 0
            do {
                gamification.refresh()
                calls++
                if (calls == 1) missingAfterFirst = db.daySummaryDao().missing(120).size
            } while (db.daySummaryDao().hasMissing() && calls < 10)
            println("120-day catch-up: missing after first refresh=$missingAfterFirst; refresh calls=$calls")
            assertFalse(db.daySummaryDao().hasMissing())
            assertEquals(StreakSummary(120, 120, 120), db.daySummaryDao().streak(today.toString()))
            val profile = db.userProfileDao().getUserProfileDirect()!!
            assertEquals(120, profile.currentStreak)
            assertEquals(120, profile.longestStreak)
            assertEquals(120, profile.perfectDays)
            assertEquals("All missing summaries and streaks must catch up in one refresh", 1, calls)
        } finally { db.close() }
    }

    @Test
    fun `restore rebuilds three day summaries and streak`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repository = NewMeRepository(db, clock)
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save((db.settingsDao().get() ?: AppSettingsEntity()).copy(goalChosen = true))
            val summaries = DaySummaryRepository(db, clock)
            summaries.sync()
            val today = LocalDate.now(clock)
            val dates = (2L downTo 0L).map { today.minusDays(it).toString() }
            db.openHelper.writableDatabase.execSQL("UPDATE daily_state SET goalType = 'TASKS', goalTarget = 1, goalEnabled = 1")
            val targets = db.dailyStateDao().get(today.toString())!!
            val routineId = db.routineDao().insert(RoutineTemplateEntity(title = "Synthetic restore routine", startDate = dates.first()))
            for ((index, date) in dates.withIndex()) {
                db.dailyStateDao().insert(targets.copy(date = date, goalType = "TASKS", goalTarget = 1, goalEnabled = true))
                db.waterDao().insertOrUpdateWaterLog(WaterLogEntity(date, if (index == 1) 250 else 3000))
                db.sleepDao().insertOrUpdateSleepLog(SleepLogEntity(date, bedtime = "22:00", wakeTime = "06:00", durationMinutes = if (index == 1) 360 else 480, qualityRating = 3))
                if (index != 1) RoutinesRepository(db, clock).complete(routineId, date, true)
            }
            GamificationRepository(db, clock).refresh()
            val expected = db.daySummaryDao().getAll(today.toString())
            assertEquals(listOf(true, false, true), expected.map { it.goalMet })
            assertEquals(listOf(1, 0, 1), expected.map { it.routineDone })
            val expectedStreak = db.daySummaryDao().streak(today.toString())
            assertEquals(StreakSummary(1, 1, 2), expectedStreak)
            val expectedProfileStreak = db.userProfileDao().getUserProfileDirect()!!.currentStreak
            val backup = BackupStore(db, context)
            val password = "synthetic-test-password".toCharArray()
            val prepared = backup.prepare(backup.export(password), password)
            repository.resetAllData()
            backup.restore(prepared)
            summaries.sync()
            val restored = db.daySummaryDao().getAll(today.toString())
            db.openHelper.writableDatabase.execSQL("DELETE FROM day_summary")
            summaries.sync()
            assertEquals(expected, restored)
            assertEquals(restored, db.daySummaryDao().getAll(today.toString()))
            assertEquals(expectedStreak, db.daySummaryDao().streak(today.toString()))
            GamificationRepository(db, clock).refresh()
            assertEquals(expectedProfileStreak, db.userProfileDao().getUserProfileDirect()!!.currentStreak)
        } finally { db.close() }
    }

    @Test
    fun `comeback is offered once per absence after skip answer or three snoozes`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        fun momentsOn(day: Long) = MomentsRepository(db, Clock.offset(clock, Duration.ofDays(day)))
        suspend fun rewardOn(day: Long) {
            val rewardClock = Clock.offset(clock, Duration.ofDays(day))
            assertTrue(GamificationRepository(db, rewardClock).reward("synthetic:comeback:$day", LocalDate.now(rewardClock).toString(), 10))
        }
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            db.settingsDao().save(AppSettingsEntity(dashboardSetupDone = true, momentTypes = "comeback"))
            rewardOn(0)
            val first = momentsOn(3).prepare()!!.candidate
            assertEquals("COMEBACK", first.type)
            val initialXp = db.userProfileDao().getUserProfileDirect()!!.currentXp
            momentsOn(3).skip(first)
            assertNull(momentsOn(4).prepare())
            assertNull(momentsOn(5).prepare())
            assertEquals(initialXp, db.userProfileDao().getUserProfileDirect()!!.currentXp)

            rewardOn(5)
            val second = momentsOn(8).prepare()!!.candidate
            assertEquals("COMEBACK", second.type)
            assertNotEquals(first.key, second.key)
            for (day in 8L..10L) {
                val candidate = momentsOn(day).prepare()!!.candidate
                assertEquals(second.key, candidate.key)
                momentsOn(day).later(candidate)
            }
            assertEquals("SKIPPED", db.momentDao().get(second.key)!!.status)
            assertEquals(3, db.momentDao().get(second.key)!!.snoozeCount)
            assertNull(momentsOn(11).prepare())

            rewardOn(11)
            val third = momentsOn(14).prepare()!!.candidate
            assertEquals("COMEBACK", third.type)
            val beforeAnswerXp = db.userProfileDao().getUserProfileDirect()!!.currentXp
            assertNull(momentsOn(14).answer(third, "comeback", "tiny"))
            assertEquals("ANSWERED", db.momentDao().get(third.key)!!.status)
            assertNull(momentsOn(15).prepare())
            assertEquals(beforeAnswerXp, db.userProfileDao().getUserProfileDirect()!!.currentXp)
        } finally { db.close() }
    }

    @Test
    fun `routine form failure rolls back both writes`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, NewMeDatabase::class.java).allowMainThreadQueries().build()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Unconfined)
        try {
            NewMeRepository(db, clock).completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val errors = mutableListOf<String>()
            val writes = com.example.util.UiWriteQueue(scope, errors::add)
            val model = com.example.viewmodel.RoutinesViewModel(db, ApplicationProvider.getApplicationContext<android.app.Application>(), clock, scope, writes)
            var saved = false
            model.save(RoutineTemplateEntity(title = "Synthetic routine", startDate = "2020-03-01"), true, -1, false) { saved = true }
            writes.awaitIdle()
            assertFalse(saved)
            assertEquals(1, errors.size)
            assertTrue(db.routineDao().getAll().isEmpty())
            assertTrue(db.reminderDao().getAll().isEmpty())
            val id = RoutinesRepository(db, clock).save(RoutineTemplateEntity(title = "Synthetic protected", startDate = "2020-02-29"))
            ReminderRepository(db, clock).save("routine:$id", 13 * 60, true, false, routineId = id)
            val original = db.routineDao().get(id)!!
            val reminder = db.reminderDao().get("routine:$id")!!
            model.save(original.copy(recurrence = "ONCE"), true, -1, false) { saved = true }
            writes.awaitIdle()
            assertFalse(saved)
            assertEquals(2, errors.size)
            assertEquals(listOf(original), db.routineDao().getAll())
            assertEquals(listOf(reminder), db.reminderDao().getAll())
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            db.close()
        }
    }
}