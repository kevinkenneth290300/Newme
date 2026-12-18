package com.example

import com.example.data.coach.CoachMood
import com.example.data.coach.nlu.*
import com.example.data.coach.nlu.CoachIntent.*
import org.junit.Assert.*
import org.junit.Test

class IntentRouterTest {
    private val router = IntentRouter()
    private val names = UserNames(listOf("Morning stretch", "Evening stretch", "Pack lunch bag", "Clear desk drawer"))

    @Test
    fun `normalizes full width numbers contractions and en IN fillers`() {
        assertEquals("what is 2 glasses 0.5 litre", TextNormalizer.normalize("WHAT'S \uFF12 glasses, half litre! pls yaar \uD83D\uDCA7"))
        assertEquals("5.5 hours", TextNormalizer.normalize("Five and a half hours"))
        assertEquals("30 minutes", TextNormalizer.normalize("half an hour"))
        assertEquals("2 glasses", TextNormalizer.normalize("a couple of glasses"))
        assertEquals("60 minutes 1,250 ml", TextNormalizer.normalize("an hour 1,250 ml"))
    }

    @Test
    fun `routes confidence bands without proposing an ambiguous write`() {
        val clear = router.route("Record 250 ml of water")
        assertEquals(LOG_WATER, clear.intent)
        assertTrue(clear.confidence >= IntentRouter.ACT)
        val vague = router.route("water")
        assertTrue(vague.confidence in IntentRouter.CLARIFY..<IntentRouter.ACT)
        assertEquals(listOf(NUTRITION_STATUS, LOG_WATER), vague.alternatives)
        val unknown = router.route("when does the library close")
        assertEquals(UNKNOWN, unknown.intent)
        assertTrue(unknown.confidence < IntentRouter.CLARIFY)
    }

    @Test
    fun `fuzzy quest matching corrects a typo and refuses a tie`() {
        assertEquals("Morning stretch", router.route("Completed morning strech", names).slots.quest)
        val tie = router.route("Done with stretching", names)
        assertNull(tie.slots.quest)
        assertEquals(MissingSlot.QUEST, tie.pending?.missingSlot)
        assertEquals(listOf("Evening stretch", "Morning stretch"), tie.pending?.questOptions)
        assertEquals("Morning stretch", router.route("Morning stretch", names, tie.pending).slots.quest)
    }

    @Test
    fun `pending water accepts an answer but not a new request and bottles are ambiguous`() {
        val first = router.route("I drank water")
        assertEquals(MissingSlot.WATER, first.pending?.missingSlot)
        val answer = router.route("500", pending = first.pending)
        assertEquals(LOG_WATER, answer.intent)
        assertEquals(500, answer.slots.ml)
        assertNull(answer.pending)
        assertEquals(HELP, router.route("show me the commands", pending = first.pending).intent)
        val bottle = router.route("I drank a bottle of water")
        assertNull(bottle.slots.ml)
        assertEquals(MissingSlot.WATER, bottle.pending?.missingSlot)
        assertEquals(750, router.route("three glasses", pending = first.pending).slots.ml)
    }

    @Test
    fun `low motivation and loggable moods remain separate`() {
        assertEquals(LOW_MOTIVATION, router.route("I am feeling unmotivated this afternoon").intent)
        for (mood in listOf(CoachMood.TIRED, CoachMood.GREAT, CoachMood.STRESSED)) {
            val match = router.route("I am feeling ${mood.label}")
            assertEquals(LOG_MOOD, match.intent)
            assertEquals(mood, match.slots.mood)
        }
    }

    @Test
    fun `original training cases match every intent and requested slot`() {
        val rows = coachUtterances("training_utterances.tsv")
        assertTrue(rows.size >= 150)
        val coverage = rows.groupingBy { it.intent }.eachCount()
        for (intent in CoachIntent.entries) assertTrue("$intent needs at least six rows", coverage.getOrDefault(intent, 0) >= 6)
        assertEquals(rows.size, rows.map { it.text }.toSet().size)
        val misses = rows.mapNotNull { row ->
            val match = router.route(row.text, names)
            val slots = slotMisses(row.slots, match)
            if (match.intent != row.intent || (row.intent != UNKNOWN && match.confidence < IntentRouter.ACT) || slots.isNotEmpty()) {
                "${row.text} | expected ${row.intent}, got ${match.intent} (${match.confidence}) ${slots.joinToString()}"
            } else null
        }
        println("Training: ${rows.size - misses.size}/${rows.size} correct across ${coverage.size} intents")
        assertTrue(misses.joinToString("\n"), misses.isEmpty())
    }
}

internal data class CoachUtterance(val text: String, val intent: CoachIntent, val slots: Map<String, String>)

internal fun coachUtterances(filename: String): List<CoachUtterance> =
    checkNotNull(IntentRouterTest::class.java.getResourceAsStream("/coach/$filename")).bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() && !it.startsWith('#') }.map { line ->
            val columns = line.split('\t', limit = 3)
            val expected = columns.getOrElse(2) { "" }.split(';').filter(String::isNotBlank).associate { field ->
                val (name, value) = field.split('=', limit = 2)
                name to value
            }
            CoachUtterance(columns[0], CoachIntent.valueOf(columns[1]), expected)
        }.toList()
    }

internal fun slotMisses(expected: Map<String, String>, match: IntentMatch): List<String> = expected.mapNotNull { (name, value) ->
    val slots = match.slots
    val actual = when (name) {
        "date" -> slots.date?.name
        "slot" -> slots.mealSlot?.name
        "window" -> slots.window?.name
        "days" -> slots.days?.toString()
        "sinceMonday" -> slots.sinceMonday.toString()
        "metric" -> slots.metric?.name
        "ml" -> slots.ml?.toString()
        "minutes" -> slots.minutes?.toString()
        "mood" -> slots.mood?.label
        "food", "name" -> slots.food
        "protein" -> slots.protein?.toString()
        "kcal" -> slots.kcal?.toString()
        "quest" -> slots.quest
        "type" -> slots.activity?.name
        "title", "task" -> slots.title
        else -> error("Unknown fixture slot: $name")
    }
    val missingSlot = when (name) {
        "ml" -> MissingSlot.WATER
        "minutes" -> MissingSlot.MINUTES
        "mood" -> MissingSlot.MOOD
        "food", "name" -> MissingSlot.FOOD
        "protein" -> MissingSlot.PROTEIN
        "quest" -> MissingSlot.QUEST
        "type" -> MissingSlot.ACTIVITY
        "title", "task" -> MissingSlot.TITLE
        else -> null
    }
    val correct = if (value == "missing") actual == null && missingSlot != null && match.pending?.missingSlot == missingSlot
        else value.equals(actual, ignoreCase = true)
    if (correct) null else "$name=$value expected, got $actual (pending ${match.pending?.missingSlot})"
}