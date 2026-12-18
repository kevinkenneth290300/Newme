package com.example

import com.example.data.coach.nlu.CoachIntent
import com.example.data.coach.nlu.IntentRouter
import com.example.data.coach.nlu.UserNames
import org.junit.Assert.*
import org.junit.Test

class IntentRouterExamTest {
    @Test
    fun `held out utterances meet intent and slot gates`() {
        val rows = coachUtterances("exam_utterances.tsv")
        assertEquals(63, rows.size)
        val training = coachUtterances("training_utterances.tsv").mapTo(hashSetOf()) { it.text.lowercase() }
        assertTrue(rows.none { it.text.lowercase() in training })
        val router = IntentRouter()
        val names = UserNames(listOf("Make bed", "Morning stretch", "Plan my priorities", "Charge phone", "Clear desk"))
        var correctIntents = 0
        var correctSlots = 0
        for (row in rows) {
            val match = router.route(row.text, names)
            val routed = match.intent == row.intent && (row.intent == CoachIntent.UNKNOWN || match.confidence >= IntentRouter.ACT)
            val misses = slotMisses(row.slots, match)
            if (routed) correctIntents++
            if (routed && row.slots.isNotEmpty() && misses.isEmpty()) correctSlots++
            if (!routed || misses.isNotEmpty()) println("${row.text} | expected ${row.intent}, got ${match.intent} (${match.confidence}) ${misses.joinToString()}")
        }
        val slotRows = rows.count { it.slots.isNotEmpty() }
        val result = "Exam: $correctIntents/${rows.size} intents, $correctSlots/$slotRows slots"
        println(result)
        assertTrue(result, correctIntents >= 57 && correctSlots * 100 >= slotRows * 85)
    }
}