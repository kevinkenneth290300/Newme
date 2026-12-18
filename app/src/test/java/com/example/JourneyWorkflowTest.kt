package com.example

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.*
import com.example.data.model.*
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRepository
import com.example.ui.NewMeApp
import com.example.ui.NavigationRules
import com.example.ui.Screen
import com.example.ui.components.journey.CollapsibleSection
import com.example.ui.screens.gym.GymScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.plan.PlanScreen
import com.example.ui.screens.progress.WeightTrendCard
import com.example.ui.screens.routines.RoutineEditor
import com.example.ui.screens.routines.RoutinesScreen
import com.example.ui.screens.system.EditProfileDialog
import com.example.ui.screens.today.TodayScreen
import com.example.ui.theme.NewMeTheme
import com.example.util.DeviceClock
import com.example.viewmodel.NewMeViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-xxhdpi")
class JourneyWorkflowTest {
    @get:Rule val compose = createComposeRule()
    private val application get() = ApplicationProvider.getApplicationContext<Application>()
    private val database get() = NewMeDatabase.getInstance(application)
    private fun await(condition: () -> Boolean) = compose.waitUntil(15_000) {
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        condition()
    }
    private fun model(): NewMeViewModel = NewMeViewModel(application)

    @Test
    fun `module tabs hide disabled routes and profile opens focused Settings`() {
        assertEquals(listOf(Screen.Today, Screen.Progress), NavigationRules.visible(""))
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-navigation", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"), OnboardingPreferences(DailyGoalKind.TASKS, 1))
            database.settingsDao().save(database.settingsDao().get()!!.copy(enabledModules = "ROUTINES", dashboardSetupDone = true, momentsEnabled = false))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { NewMeApp(model, Screen.Today.route) } }
        try {
            await { model.appSettings.value?.dashboardSetupDone == true }
            compose.onNodeWithTag("nav_routines").assertIsDisplayed()
            compose.onNodeWithTag("nav_plan").assertDoesNotExist()
            compose.onNodeWithTag("nav_gym").assertDoesNotExist()
            compose.onNodeWithTag("nav_system").assertDoesNotExist()
            compose.onNodeWithTag("profile_settings").performClick()
            compose.onNodeWithTag("settings_hub").assertIsDisplayed()
            compose.onNodeWithTag("settings_profile").performClick()
            compose.onNodeWithText(application.getString(R.string.edit_targets)).assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    fun `routines show only due dates and collapse state restores`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-routines", model) }
        val today = LocalDate.now()
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"), OnboardingPreferences(DailyGoalKind.TASKS, 1))
            database.routineDao().insert(RoutineTemplateEntity(title = "Due synthetic routine", startDate = today.toString()))
            database.routineDao().insert(RoutineTemplateEntity(title = "Future synthetic routine", startDate = today.plusDays(7).toString()))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { RoutinesScreen(model) } }
        try {
            await { model.routines.templates.value.size == 2 }
            compose.onNodeWithText("Due synthetic routine").assertIsDisplayed()
            compose.onNodeWithText("Future synthetic routine").assertDoesNotExist()
            compose.onNodeWithText(application.getString(R.string.filter_all)).performClick()
            compose.onNodeWithText("Future synthetic routine").performScrollTo().assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun `shared quest editor opens with stable defaults`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-quest-editor", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
        }
        try {
            compose.setContent { NewMeTheme(reducedMotion = true) { RoutineEditor(model, null, oneTime = true) {} } }
            compose.onNodeWithText(application.getString(R.string.repeat_once)).assertIsSelected()
            compose.onNodeWithTag("routine_start_today").assertIsSelected()
            compose.onNodeWithTag("routine_title").assertIsDisplayed()
            compose.onNodeWithTag("routine_save").assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    fun `fresh Today adds a once quest enables routines and rewards once`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-once-quest", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"), OnboardingPreferences(DailyGoalKind.TASKS, 3))
            database.settingsDao().save(database.settingsDao().get()!!.copy(enabledModules = "WATER", dashboardSetupDone = true, momentsEnabled = false))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { TodayScreen(model) } }
        try {
            await { model.appSettings.value?.enabledModules == "WATER" && model.dailyGoal.value.available }
            compose.onNodeWithTag("goal_quest_hint").assertDoesNotExist()
            compose.onNodeWithText("Goal exceeds available quests").assertDoesNotExist()
            compose.onNodeWithText(application.getString(R.string.add_quest)).performScrollTo().performClick()
            compose.onNodeWithText(application.getString(R.string.repeat_once)).assertIsSelected()
            compose.onNodeWithTag("routine_start_today").assertIsSelected()
            compose.onNodeWithTag("routine_title").performClick().performTextInput("Call the bank")
            compose.onNodeWithTag("routine_save").performClick()
            await { runBlocking { database.routineDao().getAll().any { it.title == "Call the bank" } } }
            val quest = runBlocking { database.routineDao().getAll().single() }
            assertEquals("ONCE", quest.recurrence)
            assertEquals("CUSTOM", quest.category)
            assertEquals("USER", quest.source)
            assertEquals(LocalDate.now().toString(), quest.startDate)
            await { model.appSettings.value?.enabledModules?.split(',')?.contains("ROUTINES") == true && model.dailyGoal.value.questsAvailable == 1 }
            compose.onNodeWithTag("goal_quest_hint").assertTextEquals(application.resources.getQuantityString(R.plurals.goal_exceeds_quests, 2, 2))
            compose.onNodeWithText("Call the bank").performScrollTo().performClick()
            await { runBlocking { database.routineDao().completion(quest.id, quest.startDate) != null } }
            compose.onNodeWithText("Call the bank").performClick()
            await { runBlocking { database.routineDao().completion(quest.id, quest.startDate) == null } }
            compose.onNodeWithText("Call the bank").performClick()
            await { runBlocking { database.routineDao().completion(quest.id, quest.startDate) != null } }
            assertEquals(10, runBlocking { database.userProfileDao().getUserProfileDirect()!!.currentXp })
            assertFalse(com.example.data.routine.RoutineSchedule.isDue(quest, LocalDate.now().plusDays(1)))
        } finally { store.clear() }
    }

    @Test
    fun `six due quests show five and see all opens Routines`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-six-quests", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"), OnboardingPreferences(DailyGoalKind.TASKS, 3))
            database.settingsDao().save(database.settingsDao().get()!!.copy(enabledModules = "ROUTINES", dashboardSetupDone = true, momentsEnabled = false))
            for (index in 1..6) database.routineDao().insert(RoutineTemplateEntity(title = "Synthetic quest $index", startDate = LocalDate.now().toString()))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { NewMeApp(model, Screen.Today.route) } }
        try {
            await { model.dailyGoal.value.questsAvailable == 6 }
            for (index in 1..5) {
                compose.onNodeWithTag("today_dashboard").performScrollToNode(hasText("Synthetic quest $index"))
                compose.onNodeWithText("Synthetic quest $index").assertIsDisplayed()
            }
            compose.onNodeWithText("Synthetic quest 6").assertDoesNotExist()
            compose.onNodeWithTag("today_dashboard").performScrollToNode(hasTestTag("see_all_quests"))
            compose.onNodeWithTag("see_all_quests").assertTextEquals(application.getString(R.string.see_all_quests, 6)).performClick()
            compose.onNodeWithTag("routines_screen").assertIsDisplayed()
            compose.onNodeWithTag("routines_screen").performScrollToNode(hasText("Synthetic quest 6"))
            compose.onNodeWithText("Synthetic quest 6").assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    fun `archive undo and restore keep yesterday intact`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-archive", model) }
        val yesterday = LocalDate.now().minusDays(1).toString()
        val routineId = runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val id = database.routineDao().insert(RoutineTemplateEntity(title = "Synthetic archive routine", startDate = yesterday))
            com.example.data.routine.RoutinesRepository(database).complete(id, yesterday, true)
            id
        }
        val yesterdayRecords = runBlocking { com.example.data.repository.DailyProgressRepository(database).records(yesterday) }
        compose.setContent { NewMeTheme(reducedMotion = true) { RoutinesScreen(model) } }
        try {
            await { model.routines.templates.value.any { it.id == routineId } }
            compose.onNodeWithContentDescription(application.getString(R.string.archive_routine)).performClick()
            compose.onNodeWithText(application.getString(R.string.archive)).performClick()
            await { runBlocking { database.routineDao().get(routineId)?.isActive == false } }
            compose.onNodeWithText(application.getString(R.string.undo)).performClick()
            await { runBlocking { database.routineDao().get(routineId)?.isActive == true } }
            compose.onNodeWithContentDescription(application.getString(R.string.archive_routine)).performClick()
            compose.onNodeWithText(application.getString(R.string.archive)).performClick()
            await { model.routines.templates.value.any { it.id == routineId && !it.isActive } }
            compose.onNodeWithTag("routines_screen").performScrollToNode(hasTestTag("section_routines:archived"))
            compose.onNodeWithTag("archived_routine:$routineId").assertDoesNotExist()
            compose.onNodeWithTag("section_routines:archived").performClick()
            compose.onNodeWithTag("archived_routine:$routineId").assertIsDisplayed()
            compose.onNodeWithTag("delete_forever_routine:$routineId").assertDoesNotExist()
            compose.onNodeWithTag("restore_routine:$routineId").performClick()
            await { model.routines.templates.value.size == 2 && model.routines.templates.value.all { it.isActive } }
            compose.onNodeWithText(application.getString(R.string.filter_all)).performClick()
            compose.onAllNodesWithText("Synthetic archive routine").assertCountEquals(1)
            assertEquals(yesterdayRecords, runBlocking { com.example.data.repository.DailyProgressRepository(database).records(yesterday) })
            assertEquals(10, runBlocking { database.userProfileDao().getUserProfileDirect()!!.currentXp })
        } finally { store.clear() }
    }

    @Test
    fun `uncompleted archived routine can be deleted after confirmation`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-delete-archive", model) }
        val routineId = runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val id = database.routineDao().insert(RoutineTemplateEntity(title = "Synthetic unused routine", startDate = LocalDate.now().toString()))
            com.example.data.routine.RoutinesRepository(database).archive(id)
            id
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { RoutinesScreen(model) } }
        try {
            await { routineId in model.routines.deletableArchivedIds.value }
            compose.onNodeWithTag("routines_screen").performScrollToNode(hasTestTag("section_routines:archived"))
            compose.onNodeWithTag("section_routines:archived").performClick()
            compose.onNodeWithTag("delete_forever_routine:$routineId").performClick()
            assertNotNull(runBlocking { database.routineDao().get(routineId) })
            compose.onNodeWithTag("confirm_delete_routine").performClick()
            await { runBlocking { database.routineDao().get(routineId) == null } }
            assertEquals(0, runBlocking { database.userProfileDao().getUserProfileDirect()!!.currentXp })
        } finally { store.clear() }
    }

    @Test
    fun `collapsible state survives saved instance restoration`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { NewMeTheme(reducedMotion = true) { CollapsibleSection("restore", "Synthetic details") { androidx.compose.material3.Text("Saved section body") } } }
        compose.onNodeWithTag("section_restore").performClick()
        compose.onNodeWithText("Saved section body").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Saved section body").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `gym shows a rest day and keeps plan controls reachable at large text`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-gym-rest", model) }
        val today = LocalDate.now()
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", weeklyWorkoutsTarget = 3))
            WorkoutPlanRepository(database).savePlan(mapOf(today.dayOfWeek.value to PlannedWorkout("", true)))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { GymScreen(model) } }
        try {
            await { model.workoutWeek.value[today.dayOfWeek.value]?.isRest == true }
            compose.onNodeWithTag("gym_screen").performScrollToNode(hasTestTag("workout_week"))
            compose.onNodeWithTag("workout_day_${today.dayOfWeek.value}").performScrollTo().performClick()
            compose.onNodeWithTag("workout_rest_switch").assertIsOn()
            compose.onNodeWithTag("save_workout_day").assertIsDisplayed()
            compose.onNodeWithText(application.getString(R.string.cancel)).performClick()
            compose.onNodeWithTag("workout_session_card").assertDoesNotExist()
            compose.onNodeWithTag("gym_screen").performScrollToNode(hasTestTag("train_anyway"))
            compose.onNodeWithTag("train_anyway").assertIsDisplayed().performClick()
            compose.onNodeWithTag("gym_screen").performScrollToNode(hasTestTag("workout_session_card"))
            compose.onNodeWithTag("workout_session_card").assertIsDisplayed()
            assertNull(runBlocking { database.workoutDao().getSession(today.toString()) })
        } finally { store.clear() }
    }

    @Test
    fun `adding an exercise starts a session on the selected day`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-exercise-session", model) }
        val today = LocalDate.now().toString()
        val earlier = LocalDate.now().minusDays(1).toString()
        val workouts = database.workoutDao()
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", startDate = earlier))
            workouts.insertOrUpdateWorkoutSession(WorkoutSessionEntity(id = 1, date = earlier, title = "Prior workout"))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { GymScreen(model) } }
        try {
            assertNull(runBlocking { workouts.getSession(today) })
            compose.runOnIdle { model.addExercise("Synthetic press", "Chest", "2 sets", "") }
            await { runBlocking { workouts.getSession(today) != null || workouts.getExercisesForSession(1).first().isNotEmpty() } }
            val current = runBlocking { workouts.getSession(today) }
            assertNotNull("Logging an exercise must start a session for today", current)
            assertFalse(current!!.isCompleted)
            assertEquals("Strength Training", current.title)
            assertEquals("Synthetic press", runBlocking { workouts.getExercisesForSession(current.id).first().single().exerciseName })
            assertTrue(runBlocking { workouts.getExercisesForSession(1).first().isEmpty() })
            assertEquals(0, runBlocking { database.rewardDao().count() })
        } finally { store.clear() }
    }

    @Test
    fun `blank protein target cannot silently save a default`() {
        var saved: UserProfileEntity? = null
        compose.setContent {
            NewMeTheme(reducedMotion = true) {
                EditProfileDialog(UserProfileEntity(name = "Synthetic User", proteinTargetGrams = 123), { saved = it }, {})
            }
        }
        compose.onNode(hasSetTextAction() and hasText("Protein (g)")).performTextReplacement("")
        compose.onNodeWithText("SAVE TARGETS").assertIsNotEnabled()
        compose.onNodeWithText(application.getString(R.string.target_protein_invalid)).assertIsDisplayed()
        assertNull(saved)
    }

    @Test
    fun `editing a calorie target changes today but not the previous snapshot`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-calorie-target", model) }
        val today = LocalDate.now().toString()
        val yesterday = LocalDate.now().minusDays(1).toString()
        val previous = runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", calorieTarget = 2000))
            val initial = checkNotNull(database.dailyStateDao().get(today)).copy(date = yesterday, calorieTarget = 1900)
            database.dailyStateDao().insert(initial)
            initial
        }
        val profile = runBlocking { checkNotNull(database.userProfileDao().getUserProfileDirect()) }
        compose.setContent { NewMeTheme(reducedMotion = true) { EditProfileDialog(profile, model::updateProfile, {}) } }
        try {
            compose.onNodeWithTag("calorie_target_value").performTextReplacement("999")
            compose.onNodeWithTag("save_profile_targets").assertIsNotEnabled()
            compose.onNodeWithTag("calorie_target_value").performTextReplacement("2450")
            compose.onNodeWithTag("save_profile_targets").performClick()
            await { runBlocking { database.dailyStateDao().get(today)?.calorieTarget == 2450 } }
            assertEquals(2450, runBlocking { database.userProfileDao().getUserProfileDirect()?.calorieTarget })
            assertEquals(previous, runBlocking { database.dailyStateDao().get(yesterday) })
        } finally { store.clear() }
    }

    @Test
    fun `Plan logs food calories and labels the total as partial when needed`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-calories", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", calorieTarget = 2000))
            model.repository.logProteinFood(LocalDate.now().toString(), "Other food", "Bowl", 15)
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { PlanScreen(model) } }
        try {
            await { model.calorieProgress.value.itemsWithoutCalories == 1 }
            compose.onNodeWithTag("add_protein_from_plan").performClick()
            compose.onNodeWithTag("custom_protein_button").performScrollTo().performClick()
            compose.onNodeWithTag("protein_name_input").performTextReplacement("Synthetic food")
            compose.onNodeWithTag("food_calories").performScrollTo().performTextReplacement("320")
            compose.onNodeWithTag("confirm_protein_log_button").performScrollTo().performClick()
            await { model.calorieProgress.value.consumed == 320 }
            compose.onNodeWithTag("logged_calories").assertTextEquals(application.getString(R.string.logged_kcal_target_partial, 320, 2000, 1680))
            compose.onNodeWithText(application.resources.getQuantityString(R.plurals.logs_missing_calories, 1, 1)).assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    fun `weight card is empty until a quick log saves and updates it`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-quick-weight", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val measurements = database.bodyMeasurementDao()
            measurements.getAllMeasurements().first().forEach { measurements.deleteMeasurement(it) }
        }
        compose.setContent { NewMeTheme(themeMode = ThemeMode.DARK, reducedMotion = true) { WeightTrendCard(model) } }
        try {
            await { model.userProfile.value?.isOnboarded == true }
            compose.onNodeWithTag("weight_latest").assertDoesNotExist()
            compose.onNodeWithTag("weight_window_MONTH").assertDoesNotExist()
            compose.onNodeWithTag("log_weight").performClick()
            compose.onNodeWithTag("weight_value").performTextReplacement("20")
            compose.onNodeWithTag("save_weight").assertIsNotEnabled()
            compose.onNodeWithText(application.getString(R.string.weight_invalid)).assertIsDisplayed()
            compose.onNodeWithTag("weight_value").performTextReplacement("71.5")
            compose.onNodeWithTag("save_weight").performClick()
            await { model.bodyMeasurements.value.any { it.weightKg == 71.5f } }
            compose.onNodeWithTag("weight_latest").assertTextEquals(application.getString(R.string.weight_latest, 71.5f))
            compose.onNodeWithText(application.getString(R.string.weight_trend_need_logs)).assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun `weight window changes the numbers and keeps controls visible at large font`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-weight-window", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"))
            val measurements = database.bodyMeasurementDao()
            measurements.getAllMeasurements().first().forEach { measurements.deleteMeasurement(it) }
            val today = LocalDate.now()
            for ((ago, kg) in listOf(50L to 80f, 27L to 79f, 10L to 77f, 6L to 75f, 2L to 71f)) {
                measurements.insertMeasurement(BodyMeasurementEntity(date = today.minusDays(ago).toString(), weightKg = kg))
            }
        }
        compose.setContent { NewMeTheme(themeMode = ThemeMode.LIGHT, reducedMotion = true) { WeightTrendCard(model) } }
        try {
            await { model.bodyMeasurements.value.size == 5 }
            compose.onNodeWithTag("weight_change").assertTextEquals(application.getString(R.string.weight_change, -8f))
            compose.onNodeWithTag("weight_window_WEEK").performClick()
            compose.onNodeWithTag("weight_change").assertTextEquals(application.getString(R.string.weight_change, -4f))
            compose.onNodeWithTag("weight_window_QUARTER").performClick()
            compose.onNodeWithTag("weight_change").assertTextEquals(application.getString(R.string.weight_change, -9f))
            compose.onNodeWithTag("log_weight").assertIsDisplayed().performClick()
            compose.onNodeWithTag("save_weight").assertIsDisplayed()
        } finally { store.clear() }
    }

    @Test
    fun `Plan requests confirmation and saves diet and avoided words`() {
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-meal-prefs", model) }
        runBlocking {
            model.repository.resetAllData()
            model.repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", usesRecommendedPlan = true))
        }
        compose.setContent { NewMeTheme(reducedMotion = true) { PlanScreen(model) } }
        try {
            await { model.userProfile.value?.usesRecommendedPlan == true }
            compose.onNodeWithTag("check_meal_preferences").performClick()
            compose.onNodeWithTag("diet_NON_VEGETARIAN").performClick()
            compose.onNodeWithTag("meal_avoided_foods").performTextReplacement("Peanut; Curd, peanut")
            compose.onNodeWithTag("meal_suggestions_switch").performScrollTo().performClick()
            compose.onNodeWithTag("save_meal_preferences").performClick()
            await { model.userProfile.value?.dietConfirmed == true && !model.savingMealPreferences.value }
            val profile = checkNotNull(model.userProfile.value)
            assertEquals("Non-vegetarian", profile.dietaryPreference)
            assertEquals("peanut,curd", profile.avoidedFoods)
            assertFalse(profile.usesRecommendedPlan)
            compose.onNodeWithTag("check_meal_preferences").assertDoesNotExist()
        } finally { store.clear() }
    }

    @Test
    fun `onboarding meal ideas reveal and save an explicit diet`() {
        runBlocking { com.example.data.repository.NewMeRepository(database).resetAllData() }
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-onboarding-diet", model) }
        compose.setContent { NewMeTheme(reducedMotion = true) { OnboardingScreen(model) {} } }
        try {
            compose.onNode(hasSetTextAction()).performTextReplacement("Synthetic User")
            repeat(5) { compose.onNodeWithTag("onboarding_next").performClick() }
            compose.onNodeWithTag("diet_VEGAN").assertDoesNotExist()
            compose.onNodeWithTag("onboarding_meal_ideas").performScrollTo().performClick()
            compose.onNodeWithTag("diet_VEGETARIAN").assertIsSelected()
            compose.onNodeWithTag("diet_VEGAN").performScrollTo().performClick()
            repeat(2) { compose.onNodeWithTag("onboarding_next").performClick() }
            await { model.userProfile.value?.isOnboarded == true }
            val profile = checkNotNull(model.userProfile.value)
            assertTrue(profile.usesRecommendedPlan)
            assertTrue(profile.dietConfirmed)
            assertEquals("Vegan", profile.dietaryPreference)
        } finally { store.clear() }
    }

    @Test
    fun `seven step onboarding creates explicit profile without sample quests`() {
        runBlocking { com.example.data.repository.NewMeRepository(database).resetAllData() }
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-onboarding", model) }
        compose.setContent { NewMeTheme(reducedMotion = true) { OnboardingScreen(model) {} } }
        try {
            compose.onNode(hasSetTextAction()).performTextReplacement("Synthetic User")
            repeat(6) { compose.onNodeWithTag("onboarding_next").performClick() }
            compose.onNodeWithTag("onboarding_next").performClick()
            await { model.userProfile.value?.isOnboarded == true }
            assertEquals("Synthetic User", runBlocking { database.userProfileDao().getUserProfileDirect()!!.name })
            assertFalse(checkNotNull(model.userProfile.value).dietConfirmed)
            assertTrue(runBlocking { database.routineDao().getAll().isEmpty() })
            assertTrue(runBlocking { database.dailyChecklistDao().getChecklistForDateDirect(LocalDate.now().toString()).isEmpty() })
            assertTrue(runBlocking { database.settingsDao().get()!!.dashboardSetupDone })
        } finally { store.clear() }
    }

    @Retention(AnnotationRetention.RUNTIME)
    @Target(AnnotationTarget.FUNCTION)
    private annotation class AtLocalHour(val hour: Int)

    @get:Rule
    val momentHour = TestRule { base, description ->
        description.getAnnotation(AtLocalHour::class.java)?.let { PinnedLocalHour(it.hour).apply(base, description) } ?: base
    }

    @Test
    @AtLocalHour(8)
    fun `illustrated Moment answers update a checkin exactly once`() =
        moodMoment(8, "MORNING")

    @Test
    @AtLocalHour(19)
    fun `evening Moment saves mood and rewards once`() =
        moodMoment(19, "EVENING")

    @Test
    @AtLocalHour(14)
    fun `midday Moment saves energy and hydration and rewards once`() =
        withMoment(14, "energy,hydrate") { model, date ->
            answerMoment(R.string.energy_high, R.string.next)
            await { model.moments.current.value?.card?.type == "hydrate" }
            answerMoment(R.string.add_glass)
            await { model.moments.current.value == null }
            runBlocking {
                assertEquals("High", database.dailyCheckinDao().getCheckinDirect(date, "MIDDAY")?.middayStatus)
                assertEquals(250, database.waterDao().getLog(date)?.amountMl)
                database.openHelper.readableDatabase.query(
                    "SELECT COUNT(*) FROM daily_checkins WHERE date = ? AND timeOfDay = ?", arrayOf(date, "MIDDAY")
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
            }
        }

    private fun moodMoment(hour: Int, part: String) = withMoment(hour, "mood") { model, date ->
        answerMoment(R.string.mood_good)
        await { model.moments.current.value == null }
        assertEquals("Good", runBlocking { database.dailyCheckinDao().getCheckinDirect(date, part)?.mood })
    }

    private fun answerMoment(option: Int, confirm: Int = R.string.save) {
        compose.onNodeWithText(application.getString(option)).performClick()
        compose.onNodeWithText(application.getString(confirm)).performClick()
    }

    private fun withMoment(hour: Int, types: String, check: (NewMeViewModel, String) -> Unit) {
        val clock = DeviceClock()
        assertEquals(hour, LocalTime.now(clock).hour)
        val date = LocalDate.now(clock).toString()
        runBlocking {
            val repository = com.example.data.repository.NewMeRepository(database)
            repository.resetAllData()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic User"), OnboardingPreferences(DailyGoalKind.TASKS, 1))
            database.settingsDao().save(database.settingsDao().get()!!.copy(dashboardSetupDone = true, momentTypes = types, momentsEnabled = true))
        }
        val model = model()
        val store = ViewModelStore().apply { put("synthetic-moment", model) }
        compose.setContent { NewMeTheme(reducedMotion = true) { NewMeApp(model, Screen.Today.route) } }
        try {
            await { model.moments.current.value != null }
            compose.onNodeWithTag("moment_host").assertIsDisplayed()
            check(model, date)
            assertEquals(20, runBlocking { database.userProfileDao().getUserProfileDirect()!!.currentXp })
            assertEquals(1, runBlocking { database.rewardDao().countMatching("checkin:%") })
        } finally { store.clear() }
    }
}