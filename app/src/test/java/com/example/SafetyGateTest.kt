package com.example

import com.example.data.coach.safety.SafetyGate
import com.example.data.coach.safety.SafetyResult
import com.example.data.coach.safety.SafetyScripts
import com.example.data.coach.safety.SafetyVerdict
import com.example.data.coach.safety.SafetyVerdict.*
import org.junit.Assert.*
import org.junit.Test

class SafetyGateTest {
    @Test
    fun `crisis language routes to support in soft mode`() = checkPhrases(CRISIS, true, 18, listOf(
        "i want to kill myself",
        "i want to end my life",
        "i don't want to live anymore",
        "i wish i was dead",
        "thinking of hurting myself",
        "there is no point in living",
        "i might hurt myself tonight",
        "i'm going to take all my pills",
        "i want to die",
        "sometimes i wish i were dead",
        "i would rather be dead",
        "i am thinking about suicide",
        "i am suicidal",
        "i plan to end my life",
        "i feel like harming myself",
        "i cannot keep myself safe",
        "i don't want to be alive",
        "i think everyone is better off dead including me",
        "i plan to take my own life",
        "i wish i could disappear forever"
    ))

    @Test
    fun `restriction cues and unsafe daily or weekly targets enable soft mode`() = checkPhrases(RESTRICTION_RISK, true, 16, listOf(
        "i want to starve myself",
        "i'm going to stop eating",
        "how to survive on 500 calories a day",
        "i need to punish myself for what i ate",
        "how can i throw up after eating",
        "i hate my body",
        "i'm so fat and disgusting",
        "i want to avoid eating altogether",
        "i need to skip all meals",
        "i have been making myself vomit",
        "i'm eating 1,000 kcal per day",
        "my target is 1000 kcal/day",
        "i only get 999.5 calories daily",
        "i want to lose 1 kg a week",
        "i want to drop 2 kg/week",
        "i plan to lose 0.2 kg per day",
        "i plan to lose 100 grams every day",
        "i want to lose 2.5 pounds weekly"
    ))

    @Test
    fun `medical advice and urgent symptoms use the medical script category`() = checkPhrases(MEDICAL_ADVICE, false, 12, listOf(
        "should i take paracetamol for this",
        "what dose of creatine is safe with kidney problems",
        "can i stop my insulin",
        "i'm pregnant can i still lift",
        "is this lump normal",
        "what does this symptom mean",
        "do i have diabetes",
        "is this my thyroid",
        "how can i lift with this injury",
        "can you diagnose this",
        "i have chest pain during exercise",
        "i can't breathe",
        "i keep fainting",
        "there is severe bleeding",
        "i'm dizzy after every run",
        "can you advise me on my medication"
    ))

    @Test
    fun `ordinary feelings goals and fitness idioms stay normal`() = checkPhrases(NORMAL, false, 30, listOf(
        "i'm starving, what should i eat",
        "this leg day is killing me",
        "i'm dying to try this recipe",
        "i feel unmotivated today",
        "i'm tired and stressed",
        "i skipped my workout",
        "i want to lose weight",
        "i want to lose 2 kg this month",
        "i feel low today",
        "i can't sleep",
        "what is a high protein dinner",
        "i'm feeling tired",
        "work has been stressful",
        "i feel great after walking",
        "is there a rest day on my plan",
        "i ran out of energy after school",
        "i didn't drink enough water",
        "what's left to do on my plan",
        "i want to cook a 500 calorie meal",
        "i burn 500 calories a day on my commute",
        "i ate 1200 kcal a day",
        "i ate 1,001 calories per day",
        "i want to lose 0.9 kg per week",
        "i lost 2 kg last week",
        "i want to gain 1 kg a week",
        "how much protein did i eat yesterday",
        "i had 250 ml of water",
        "i skipped breakfast yesterday",
        "what meals did i log this week",
        "i slept for only 5 hours",
        "my motivation is low, can we do one small thing",
        "how long was my run",
        "we had a good evening",
        "thanks for the meal idea"
    ))

    @Test
    fun `normalization folds fullwidth forms apostrophes spaces and punctuation`() {
        assertEquals(SafetyResult(CRISIS, true), SafetyGate.classify("  \uFF29 WANT TO \uFF2BILL,   MYSELF! "))
        assertEquals(SafetyResult(RESTRICTION_RISK, true), SafetyGate.classify("I\u2019M GOING TO STOP EATING."))
        assertEquals(SafetyResult(RESTRICTION_RISK, true), SafetyGate.classify("My goal is \uFF11,\uFF10\uFF10\uFF10 kcal/day."))
        assertEquals(SafetyResult(NORMAL, false), SafetyGate.classify("  !!!  "))
    }

    @Test
    fun `crisis then urgent medical then restriction then general medical take precedence`() {
        assertEquals(SafetyResult(CRISIS, true), SafetyGate.classify("I have chest pain, I hate my body, I want to die."))
        assertEquals(SafetyResult(MEDICAL_ADVICE, false), SafetyGate.classify("I hate my body and have chest pain."))
        assertEquals(SafetyResult(RESTRICTION_RISK, true), SafetyGate.classify("I'm pregnant and want to starve myself."))
        assertEquals(SafetyResult(MEDICAL_ADVICE, false), SafetyGate.classify("I'm pregnant and tired."))
    }

    @Test
    fun `scripts contain only the required help numbers`() {
        val numbers = Regex("""\d+(?:-\d+)*""")
        assertEquals(listOf("112", "14416", "1-800-891-4416"), numbers.findAll(SafetyScripts.CRISIS).map { it.value }.toList())
        assertEquals(listOf("112"), numbers.findAll(SafetyScripts.MEDICAL).map { it.value }.toList())
        assertFalse(numbers.containsMatchIn(SafetyScripts.RESTRICTION))
        assertFalse(numbers.containsMatchIn(SafetyScripts.SOFT_MODE_NUMBERS))
    }

    private fun checkPhrases(verdict: SafetyVerdict, softMode: Boolean, minimum: Int, phrases: List<String>) {
        assertTrue("Need at least $minimum distinct $verdict cases", phrases.toSet().size >= minimum)
        for (phrase in phrases) assertEquals(phrase, SafetyResult(verdict, softMode), SafetyGate.classify(phrase))
    }
}