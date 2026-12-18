package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.coach.safety.SafetyScripts
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.RoutineTemplateEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.model.ThemeMode
import com.example.data.repository.NewMeRepository
import com.example.ui.screens.today.TodayScreen
import com.example.ui.theme.NewMeTheme
import com.example.viewmodel.NewMeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class CoachScreenTest {
    @get:Rule(order = 0) val localHour: TestRule = PinnedLocalHour(8)
    @get:Rule(order = 1) val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val database get() = NewMeDatabase.getInstance(app)
    private val date get() = LocalDate.now().toString()

    @Test
    fun `Today opens a grounded plan and confirms then undoes water`() = withToday { model, _, _ ->
        compose.onNodeWithTag("ask_coach").assertIsDisplayed().performClick()
        send("What's my plan today?")
        await { model.coach.state.value.messages.any { it.cards.isNotEmpty() } }
        compose.onNodeWithTag("coach_plan").assertIsDisplayed()
        compose.onNodeWithText("Read a chapter: open").assertIsDisplayed()

        send("I drank 2 glasses of water")
        await { model.coach.state.value.confirmation != null }
        val description = checkNotNull(model.coach.state.value.confirmation).action.describe()
        compose.onNodeWithText(description).assertIsDisplayed()
        assertNull(runBlocking { database.waterDao().getLog(date) })
        compose.onNodeWithTag("coach_confirm").performClick()
        await { model.coach.state.value.lastUndo != null && !model.coach.state.value.busy }
        assertEquals(500, runBlocking { database.waterDao().getLog(date)?.amountMl })
        compose.onNodeWithTag("coach_undo").assertIsDisplayed().performClick()
        await { model.coach.state.value.lastUndo == null && !model.coach.state.value.busy }
        assertNull(runBlocking { database.waterDao().getLog(date) })
    }

    @Test
    fun `cancel and direct support write nothing and safety has no confirmation`() = withToday { model, _, _ ->
        compose.onNodeWithTag("ask_coach").performClick()
        compose.onNodeWithTag("coach_send").assertIsNotEnabled()
        send("Save 300 ml water")
        await { model.coach.state.value.confirmation != null }
        compose.onNodeWithTag("coach_cancel").performClick()
        assertNull(runBlocking { database.waterDao().getLog(date) })
        val before = model.coach.state.value.messages
        val beforeXp = runBlocking { database.rewardDao().count() }
        compose.onNodeWithTag("coach_support").performClick()
        compose.onNodeWithTag("coach_support_dialog").assertIsDisplayed()
        compose.onNodeWithText(SafetyScripts.CRISIS).assertExists()
        assertEquals(before, model.coach.state.value.messages)
        compose.onNodeWithText(app.getString(R.string.done)).performClick()
        send("I don't want to live anymore")
        await { model.coach.state.value.softMode && !model.coach.state.value.busy }
        compose.onNodeWithText(SafetyScripts.CRISIS).assertExists()
        compose.onNodeWithTag("coach_confirm").assertDoesNotExist()
        assertEquals(beforeXp, runBlocking { database.rewardDao().count() })
        assertNull(runBlocking { database.waterDao().getLog(date) })
    }

    @Test
    fun `double font size fits both themes and chat survives saved state restoration`() = withToday(large = true) { model, restoration, theme ->
        compose.onNodeWithTag("ask_coach").assertIsDisplayed().performClick()
        compose.onNodeWithTag("coach_input").assertIsDisplayed()
        compose.onNodeWithTag("coach_send").assertIsDisplayed().assertIsNotEnabled()
        send("Namaste")
        await { model.coach.state.value.messages.size == 2 && !model.coach.state.value.busy }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle { theme.value = ThemeMode.DARK }
        compose.onNodeWithTag("coach_screen").assertIsDisplayed()
        compose.onNodeWithTag("coach_input").assertIsDisplayed()
        compose.onNodeWithTag("coach_send").assertIsDisplayed()
        compose.onNodeWithTag("coach_support").assertIsDisplayed()
        assertEquals(2, model.coach.state.value.messages.size)
        val (user, assistant) = model.coach.state.value.messages
        compose.onNodeWithContentDescription("You said: ${user.text}").assertExists()
        compose.onNodeWithContentDescription("New Me says: ${assistant.text}").assertExists()
    }

    private fun send(text: String) {
        compose.onNodeWithTag("coach_input").performTextInput(text)
        compose.onNodeWithTag("coach_send").assertIsEnabled().performClick()
    }

    private fun await(condition: () -> Boolean) = compose.waitUntil(15_000) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    private fun withToday(large: Boolean = false, block: (NewMeViewModel, StateRestorationTester, androidx.compose.runtime.MutableState<ThemeMode>) -> Unit) {
        if (large) RuntimeEnvironment.setFontScale(2f)
        runBlocking {
            val repository = NewMeRepository(database)
            repository.resetAllData()
            repository.completeOnboarding(UserProfileEntity(name = "Synthetic", hasSeenFirstMorningWelcome = true))
            val settings = database.settingsDao().get() ?: AppSettingsEntity()
            database.settingsDao().save(settings.copy(dashboardSetupDone = true, momentsEnabled = false, enabledModules = "ROUTINES"))
            database.routineDao().insert(RoutineTemplateEntity(title = "Read a chapter", startDate = date))
        }
        val model = NewMeViewModel(app)
        val store = ViewModelStore().apply { put("coach-screen", model) }
        val restoration = StateRestorationTester(compose)
        val theme = mutableStateOf(ThemeMode.LIGHT)
        try {
            restoration.setContent { NewMeTheme(themeMode = theme.value, reducedMotion = true) { TodayScreen(model) } }
            await { model.userProfile.value?.isOnboarded == true }
            block(model, restoration, theme)
        } finally { store.clear() }
    }
}