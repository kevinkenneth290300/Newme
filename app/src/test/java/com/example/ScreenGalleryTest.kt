package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NewMeDatabase
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.RoutineTemplateEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.model.DailyGoalKind
import com.example.data.model.OnboardingPreferences
import com.example.data.model.ThemeMode
import com.example.data.repository.NewMeRepository
import com.example.ui.NewMeApp
import com.example.ui.Screen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.today.FallingOffMinimumViableDayDialog
import com.example.ui.theme.NewMeTheme
import com.example.viewmodel.NewMeViewModel
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Renders every main screen in both themes at font scale 1.0 and 2.0 and checks that no text leaves the screen sideways or overlaps other text.
 * Images go to app/build/outputs/roborazzi/gallery and are written only when roborazzi.test.record is true; the checks always run.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h1700dp-xxhdpi")
class ScreenGalleryTest {
    @get:Rule(order = 0) val localHour: TestRule = PinnedLocalHour(8)
    @get:Rule(order = 1) val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val database get() = NewMeDatabase.getInstance(app)
    private val themeMode = mutableStateOf(ThemeMode.DARK)
    // null = the scale comes from the Robolectric configuration, which is the only way a Dialog window sees it.
    private val fontScale = mutableStateOf<Float?>(1f)

    @Test fun today() = tab("today", Screen.Today.route)
    @Test fun routines() = tab("routines", Screen.Routines.route)
    @Test fun plan() = tab("plan", Screen.Plan.route)
    @Test fun gym() = tab("gym", Screen.Gym.route)
    @Test fun progress() = tab("progress", Screen.Progress.route)
    @Test fun settings() = tab("settings", Screen.System.route)

    // The Plan note, the Gym session button and the minimum-day button use fixed-looking colours that V2 moved to theme roles.
    @Test
    fun planSupplements() = withApp(Screen.Plan.route) {
        compose.onNodeWithText("Supplements").performClick()
        compose.onNodeWithText("Supplements should not replace", substring = true).assertIsDisplayed()
        shoot("plan_supplements")
    }

    @Test
    fun gymLogged() = withApp(Screen.Gym.route) {
        // Seeded directly: the repository refuses to complete a session of 0 minutes and the Gym screen has no control for minutes.
        runBlocking {
            database.workoutDao().insertOrUpdateWorkoutSession(WorkoutSessionEntity(date = LocalDate.now().toString(), durationMinutes = 30, isCompleted = true))
        }
        await { compose.onAllNodesWithText("SESSION LOGGED (+30 XP)").fetchSemanticsNodes().isNotEmpty() }
        shoot("gym_logged")
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun roughDay() = roughDayAt(1f)

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun roughDayLarge() = roughDayAt(2f)

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun splash() {
        setContent { SplashScreen(userProfile = null, onNavigateToOnboarding = {}, onNavigateToToday = {}, isLoading = true) }
        compose.onNodeWithTag("splash_screen").assertIsDisplayed()
        shoot("splash")
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun onboarding() {
        seed(onboarded = false)
        val model = NewMeViewModel(app)
        val store = ViewModelStore().apply { put("gallery-onboarding", model) }
        setContent { NewMeApp(model, Screen.Onboarding.route) }
        try {
            compose.onNodeWithTag("onboarding_next").assertIsDisplayed()
            shoot("onboarding_1")
            compose.onNode(hasSetTextAction()).performTextReplacement("Synthetic User")
            repeat(3) { compose.onNodeWithTag("onboarding_next").performClick() }
            shoot("onboarding_4")
        } finally { store.clear() }
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun askNewMe() = askNewMeAt(1f)

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun askNewMeLarge() = askNewMeAt(2f)

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun moment() = momentAt(1f)

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun momentLarge() = momentAt(2f)

    private fun askNewMeAt(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        fontScale.value = null
        withApp(Screen.Today.route) { model ->
            compose.onNodeWithTag("ask_coach").assertIsDisplayed().performClick()
            compose.onNodeWithTag("coach_screen").assertIsDisplayed()
            shoot("coach_empty", "coach_screen", scale)
            compose.onNodeWithTag("coach_input").performTextInput("What's my plan today?")
            compose.onNodeWithTag("coach_send").performClick()
            await { model.coach.state.value.messages.any { it.cards.isNotEmpty() } }
            shoot("coach_chat", "coach_screen", scale)
        }
    }

    private fun roughDayAt(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        fontScale.value = null
        setContent { FallingOffMinimumViableDayDialog(onDismiss = {}, onApplyMinimumViableDay = {}) }
        compose.onNodeWithTag("apply_minimum_viable_day_button").assertIsDisplayed()
        shoot("today_rough_day", "apply_minimum_viable_day_button", scale)
    }

    private fun momentAt(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        fontScale.value = null
        withApp(Screen.Today.route, moments = true) { model ->
            await { model.moments.current.value != null }
            compose.onNodeWithTag("moment_host").assertIsDisplayed()
            shoot("moment", "moment_host", scale)
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun `overflow detector sees an ellipsized text and ignores a short one`() {
        setContent {
            Column {
                Text("A long sentence that cannot fit on one line of this narrow box", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(80.dp).testTag("long"))
                Text("Short", modifier = Modifier.testTag("short"))
            }
        }
        compose.waitForIdle()
        assertTrue(overflows(compose.onNodeWithTag("long").fetchSemanticsNode()))
        assertTrue(!overflows(compose.onNodeWithTag("short").fetchSemanticsNode()))
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-xxhdpi")
    fun `overlap detector sees stacked texts and ignores texts in a column`() {
        setContent {
            Column {
                Box { Text("Stacked one"); Text("Stacked two") }
                Text("Below")
            }
        }
        compose.waitForIdle()
        val found = overlapping(compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes())
        assertEquals(1, found.size)
        assertTrue(found.single().contains("Stacked one") && found.single().contains("Stacked two"))
    }

    private fun tab(name: String, route: String) = withApp(route) {
        if (route != Screen.System.route) compose.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
        shoot(name)
    }

    private fun withApp(route: String, moments: Boolean = false, block: (NewMeViewModel) -> Unit) {
        seed(onboarded = true, moments = moments)
        val model = NewMeViewModel(app)
        val store = ViewModelStore().apply { put("gallery-$route", model) }
        setContent { NewMeApp(model, route) }
        try {
            await { model.userProfile.value?.isOnboarded == true }
            block(model)
        } finally { store.clear() }
    }

    private fun seed(onboarded: Boolean, moments: Boolean = false) = runBlocking {
        val repository = NewMeRepository(database)
        repository.resetAllData()
        if (!onboarded) return@runBlocking
        repository.completeOnboarding(UserProfileEntity(name = "Synthetic User", hasSeenFirstMorningWelcome = true), OnboardingPreferences(DailyGoalKind.TASKS, 3))
        val settings = database.settingsDao().get() ?: AppSettingsEntity()
        database.settingsDao().save(settings.copy(dashboardSetupDone = true, momentsEnabled = moments, momentTypes = "mood"))
        val today = LocalDate.now().toString()
        listOf("MORNING" to "Morning stretch", "LEAVING_HOME" to "Pack the bag", "AFTER_WORK" to "Walk after work", "BEFORE_SLEEP" to "Read a chapter")
            .forEachIndexed { index, (category, title) ->
                database.routineDao().insert(RoutineTemplateEntity(title = title, category = category, startDate = today, sortOrder = index))
            }
    }

    private fun setContent(content: @Composable () -> Unit) = compose.setContent {
        val density = LocalDensity.current
        val scale = fontScale.value
        CompositionLocalProvider(LocalDensity provides if (scale == null) density else Density(density.density, scale)) {
            NewMeTheme(themeMode = themeMode.value, reducedMotion = true) { content() }
        }
    }

    private fun await(condition: () -> Boolean) = compose.waitUntil(15_000) {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    /** Captures [name] in both themes at 1.0 and 2.0 font scale, or only at [configScale] when the scale comes from the configuration; [scopeTag] limits the checks to one dialog. */
    private fun shoot(name: String, scopeTag: String? = null, configScale: Float? = null) {
        for (scale in if (configScale == null) listOf(1f, 2f) else listOf(configScale)) for (theme in listOf(ThemeMode.DARK, ThemeMode.LIGHT)) {
            compose.runOnIdle { themeMode.value = theme; if (configScale == null) fontScale.value = scale }
            compose.waitForIdle()
            val label = "$name ${theme.name.lowercase()} ${scale.toInt()}x"
            val target: SemanticsNodeInteraction = if (scopeTag == null) compose.onRoot() else compose.onNodeWithTag(scopeTag)
            val bounds = target.fetchSemanticsNode().boundsInRoot
            val inScope: SemanticsMatcher = if (scopeTag == null) hasText("", substring = true) else hasText("", substring = true) and hasAnyAncestor(hasTestTag(scopeTag))
            val texts = compose.onAllNodes(inScope, useUnmergedTree = true).fetchSemanticsNodes().filter { it.boundsInRoot.overlaps(bounds) }
            texts.forEach { node ->
                assertTrue("$label: text escaped the screen sideways: ${textOf(node)}", node.boundsInRoot.left >= bounds.left - 1f && node.boundsInRoot.right <= bounds.right + 1f)
            }
            texts.filter { overflows(it) }.forEach { println("OVERFLOW $label: ${textOf(it)}") }
            val overlapping = overlapping(texts)
            assertTrue("$label: text overlaps other text: $overlapping", overlapping.isEmpty())
            target.captureRoboImage("build/outputs/roborazzi/gallery/${name}_${theme.name.lowercase()}_${scale.toInt()}x.png")
        }
    }

    private fun textOf(node: SemanticsNode) = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()

    /** Pairs of visible texts whose bounds share more than a sliver. An empty field's invisible text node shares its bounds with its own label, so blank texts are skipped. */
    private fun overlapping(nodes: List<SemanticsNode>): List<String> {
        val visible = nodes.filter { textOf(it).isNotBlank() }
        return visible.indices.flatMap { i ->
            (i + 1 until visible.size).mapNotNull { j ->
                val shared = visible[i].boundsInRoot.intersect(visible[j].boundsInRoot)
                if (shared.width > 2f && shared.height > 2f) "'${textOf(visible[i])}' with '${textOf(visible[j])}'" else null
            }
        }
    }

    private fun overflows(node: SemanticsNode): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return false
        return read(layouts) && layouts.any { it.didOverflowHeight || (it.lineCount > 0 && it.isLineEllipsized(it.lineCount - 1)) }
    }
}
