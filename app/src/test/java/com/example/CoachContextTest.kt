package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.coach.CoachContextBuilder
import com.example.data.coach.CoachMood
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoachContextTest {
    private val clock = Clock.fixed(Instant.parse("2020-03-01T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.now(clock)
    private val date = today.toString()

    @Test
    fun `empty context matches golden and leaves weight and targets unknown`() = withDatabase { db ->
        val context = CoachContextBuilder(db, clock).build()
        assertNull(context.weightMonth.latest)
        assertTrue("weight" in context.unknown)
        assertNull(context.nutrition.calories.target)
        assertNull(context.recovering)
        assertEquals(golden("empty"), context.toJson())
    }

    @Test
    fun `recovery belongs to the saved date not the legacy profile flag`() = withDatabase { db ->
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Synthetic", isOnboarded = true, isRecoveryActive = true))
        val builder = CoachContextBuilder(db, clock)
        assertEquals(false, builder.build().recovering)
        val yesterday = today.minusDays(1)
        db.recoveryDao().insertOrUpdateRecovery(RecoveryLogEntity(date = yesterday.toString(), obstacleReason = "Obstacle", planSelected = "Plan"))
        assertEquals(false, builder.build().recovering)
        assertEquals(true, builder.build(yesterday).recovering)
        db.recoveryDao().insertOrUpdateRecovery(RecoveryLogEntity(date = date, obstacleReason = "Obstacle", planSelected = "Plan"))
        assertEquals(true, builder.build().recovering)
    }

    @Test
    fun `busy context matches golden and stays within the size budget`() = withDatabase { db ->
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Synthetic Person", isOnboarded = true,
            primaryGoal = "Muscle gain", startingReason = "Energy", workType = "Flexible", dietaryPreference = "Vegan",
            dietConfirmed = true, currentStreak = 4, longestStreak = 6, currentXp = 320, currentLevel = 2))
        db.recoveryDao().insertOrUpdateRecovery(RecoveryLogEntity(date = date, obstacleReason = "Obstacle", planSelected = "Plan"))
        db.dailyStateDao().insert(DailyStateEntity(date, "TASKS", 1, true, 2000, 100, 2000, 480))
        for (number in 1..26) {
            val title = if (number == 1) "Quest 1 " + "0123456789".repeat(6) else "Quest $number"
            val id = db.routineDao().insert(RoutineTemplateEntity(title = title, startDate = date))
            if (number == 1) db.routineDao().complete(RoutineCompletionEntity(id, date, clock.millis()))
        }
        db.nutritionDao().insertMeals(listOf(
            meal("Morning", "Oats", 400, 24, true), meal("Lunch", "Dal", 500, 25),
            meal("Dinner", "Tofu", 600, 30), meal("Snack", "Nuts", 180, 9, true)
        ))
        db.nutritionDao().insertProteinLog(ProteinLogEntity(date = date, foodName = "Beans", portionDesc = "Bowl", proteinGrams = 20, calories = 150))
        db.nutritionDao().insertProteinLog(ProteinLogEntity(date = date, foodName = "Yogurt", portionDesc = "Bowl", proteinGrams = 10))
        db.waterDao().insertOrUpdateWaterLog(WaterLogEntity(date, 1250))
        db.sleepDao().insertOrUpdateSleepLog(SleepLogEntity(date, durationMinutes = 440))
        db.workoutPlanDao().insert(WorkoutPlanDayEntity(7, date, "Strength", false))
        db.workoutDao().insertOrUpdateWorkoutSession(WorkoutSessionEntity(date = date, title = "Strength", isCompleted = true))
        for (weeks in 0..2) {
            db.bodyMeasurementDao().insertMeasurement(BodyMeasurementEntity(date = today.minusWeeks(weeks.toLong()).toString(), weightKg = 70f + weeks))
        }
        for (offset in 0L..7L) {
            val mood = when (offset) { 0L -> "Okay"; 1L -> "Tired"; 7L -> "Stressed"; else -> "" }
            db.daySummaryDao().save(DaySummaryEntity(today.minusDays(offset).toString(), offset == 0L,
                if (offset == 0L) 1 else 0, 26, 0, if (offset == 0L) 15 else 0, clock.millis(), mood = mood))
        }
        db.dailyCheckinDao().insertOrUpdateCheckin(DailyCheckinEntity(date = date, timeOfDay = "EVENING", mood = "Great"))

        val context = CoachContextBuilder(db, clock).build()
        assertEquals(25, context.quests.size)
        assertEquals(40, context.quests.first().title.length)
        assertEquals(7, context.recentDays.size)
        assertEquals(golden("busy"), context.toJson())
        val fullyEscaped = context.copy(quests = context.quests.map { it.copy(title = "\"".repeat(40)) },
            meals = context.meals.map { it.copy(name = "\"".repeat(80)) })
        assertTrue("Context exceeds 6000 characters", fullyEscaped.toJson().length <= 6000)
        assertEquals(context.toJson().length / 4, context.approxTokens)
    }

    @Test
    fun `unopened dates and private records stay out of context without writes`() = withDatabase { db ->
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Synthetic Person", isOnboarded = true,
            goalDescription = "hidden goal notes", startingReason = "hidden motivation", workType = "hidden work notes"))
        db.cycleDao().insert(CycleEntryEntity(startDate = date, symptoms = "hidden private tracking"))
        db.momentDao().save(MomentLogEntity("synthetic", date, "MORNING", "CHECKIN", updatedAt = clock.millis(),
            answers = "{\"profile\":\"hidden answer\"}"))
        db.dailyCheckinDao().insertOrUpdateCheckin(DailyCheckinEntity(date = date, timeOfDay = "MORNING", mood = "Good",
            reflectionText = "hidden reflection", timestamp = clock.millis()))
        val before = tableCounts(db)
        val builder = CoachContextBuilder(db, clock)
        val context = builder.build()
        val unopened = builder.build(today.minusDays(2))
        assertEquals(before, tableCounts(db))
        assertNull(db.dailyStateDao().get(unopened.date.toString()))
        assertEquals("Synthetic", context.firstName)
        assertEquals(CoachMood.GOOD, context.latestMood)
        assertNull(context.signals?.reason)
        assertNull(context.signals?.workType)
        for (excluded in listOf("cycle", "period", "symptom", "journal", "hidden", "Person")) {
            assertFalse(excluded, context.toJson().contains(excluded, ignoreCase = true))
        }
    }

    private fun golden(name: String): String = checkNotNull(javaClass.getResourceAsStream("/coach/context_$name.json"))
        .bufferedReader().use { it.readText().trimEnd() }

    private fun meal(slot: String, name: String, kcal: Int, protein: Int, done: Boolean = false) =
        MealPlanEntity(date = date, slot = slot, name = name, time = "", foodsDescription = "",
            approxCalories = kcal, proteinGrams = protein, carbsGrams = 0, fatsGrams = 0, isCompleted = done)

}

internal fun withDatabase(queryCallback: RoomDatabase.QueryCallback? = null, block: suspend (NewMeDatabase) -> Unit) = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(app, NewMeDatabase::class.java).apply {
        if (queryCallback != null) setQueryCallback(queryCallback, Executor(Runnable::run))
    }.build()
    try { block(db) } finally { db.close() }
}

internal fun tableCounts(db: NewMeDatabase): Map<String, Int> {
    val sql = db.openHelper.readableDatabase
    val names = sql.query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }
    return names.associateWith { table -> sql.query("SELECT COUNT(*) FROM `${table.replace("`", "``")}`").use { cursor ->
        check(cursor.moveToFirst())
        cursor.getInt(0)
    } }
}