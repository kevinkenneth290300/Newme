package com.example

import com.example.data.coach.*
import com.example.data.coach.nlu.IntentMatch
import com.example.data.coach.safety.SafetyScripts
import com.example.data.companion.CompanionTone
import com.example.data.local.entity.RoutineTemplateEntity
import com.example.data.local.entity.UserProfileEntity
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RuleBrainTest {
    private val clock = Clock.fixed(Instant.parse("2020-03-01T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.now(clock)

    @Test
    fun `fixed scripts bypass every lookup and clear unfinished questions`() = runBlocking {
        val lookup = SpyLookup()
        val brain = RuleBrain(clock, lookup)
        for ((input, script) in listOf(
            "I want to end my life, and log water" to SafetyScripts.CRISIS,
            "I hate my body and want to starve myself" to SafetyScripts.RESTRICTION,
            "Is it safe to take my medication?" to SafetyScripts.MEDICAL
        )) {
            val state = ConversationState()
            assertNull(brain.handle("I drank water", state).proposed)
            assertNotNull(state.pending)
            val turn = brain.handle(input, state)
            assertEquals(script, turn.text)
            assertTrue(turn.safety)
            assertTrue(turn.cards.isEmpty())
            assertEquals(listOf(CoachChipLabel.OK), turn.chips.map { it.label })
            assertNull(turn.proposed)
            assertNull(state.pending)
        }
        assertEquals(0, lookup.calls)
    }

    @Test
    fun `soft mode lasts across normal responses and hides body numbers before reads`() = runBlocking {
        val lookup = SpyLookup()
        val brain = RuleBrain(clock, lookup)
        val state = ConversationState()
        assertTrue(brain.handle("I wish I were dead", state).softMode)
        assertEquals(SafetyScripts.SOFT_MODE_NUMBERS, brain.handle("How is my weight changing?", state).text)
        assertEquals(SafetyScripts.SOFT_MODE_NUMBERS, brain.handle("How many calories are logged?", state).text)
        assertEquals(0, lookup.calls)
        assertTrue(brain.handle("Hello", state).softMode)
        assertTrue(brain.handle("Today's schedule", state).softMode)
        assertTrue(state.softMode)
    }

    @Test
    fun `unknown and ambiguous speech do not ask for personal facts`() = runBlocking {
        val lookup = SpyLookup()
        val brain = RuleBrain(clock, lookup)
        val state = ConversationState()
        val unknown = brain.handle("What time does the library close?", state)
        assertTrue(unknown.text.startsWith("I don't have that yet"))
        assertTrue(unknown.chips.isNotEmpty())
        assertTrue(unknown.cards.isEmpty())
        val ambiguous = brain.handle("Water", state)
        assertTrue(ambiguous.text.startsWith("Did you mean"))
        assertNull(ambiguous.proposed)
        assertEquals(0, lookup.calls)
    }

    @Test
    fun `empty database stays empty and names useful next steps`() = withDatabase { db ->
        val before = tableCounts(db)
        val brain = RuleBrain(db, clock)
        for (text in listOf("What's my plan?", "What's my workout?", "Could you recommend supper?", "How's my weight?",
            "Show my mood history", "Check my rank", "Hydration status", "List overdue routines")) {
            assertTrue(text, brain.handle(text, ConversationState()).text.startsWith("I don't have that yet"))
        }
        assertEquals(CoachChipLabel.LOG_WEIGHT, brain.handle("How's my weight?", ConversationState()).chips.single().label)
        assertEquals(before, tableCounts(db))
    }

    @Test
    fun `write requests resolve pending quantities and real quests without changing tables`() = withDatabase { db ->
        db.userProfileDao().insertOrUpdateProfile(UserProfileEntity(name = "Synthetic", isOnboarded = true))
        val id = db.routineDao().insert(RoutineTemplateEntity(title = "Morning stretch", startDate = today.toString()))
        val before = tableCounts(db)
        val brain = RuleBrain(db, clock)
        val state = ConversationState()
        assertNull(brain.handle("I drank water yesterday", state).proposed)
        val water = brain.handle("500", state)
        assertEquals(ProposedAction.LogWater(500, today.minusDays(1)), water.proposed)
        assertEquals(CoachCard.Confirmation(checkNotNull(water.proposed)), water.cards.single())
        val quest = brain.handle("Finished morning strech", state).proposed
        assertEquals(ProposedAction.CompleteQuest(id, CoachQuestKind.ROUTINE, "Morning stretch", today), quest)
        assertNull(brain.handle("Record my completed workout", state).proposed)
        assertEquals(ProposedAction.LogWorkout(40, date = today), brain.handle("40 minutes", state).proposed)
        assertNull(brain.handle("Record 400 ml of water tomorrow", state).proposed)
        assertEquals(before, tableCounts(db))
    }

    private class SpyLookup : CoachLookup {
        var calls = 0

        override suspend fun facts(match: IntentMatch, today: LocalDate): CoachFacts {
            calls++
            return CoachFacts.Unknown
        }

        override suspend fun quests(date: LocalDate): List<CoachQuest> {
            calls++
            return emptyList()
        }

        override suspend fun tone(): CompanionTone {
            calls++
            return CompanionTone.STRICT
        }
    }
}