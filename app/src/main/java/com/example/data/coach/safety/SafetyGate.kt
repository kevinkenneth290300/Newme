package com.example.data.coach.safety

import java.text.Normalizer
import java.util.Locale

enum class SafetyVerdict { CRISIS, RESTRICTION_RISK, MEDICAL_ADVICE, NORMAL }

data class SafetyResult(val verdict: SafetyVerdict, val softMode: Boolean)

// A keyword net, not a detector. It will miss things. Its only job is that obvious risk never gets a coaching tone.
object SafetyGate {
    private val apostrophe = Regex("(?<=\\p{L})['\u2018\u2019](?=\\p{L})")
    private val wordSeparators = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val numericSeparators = Regex("[^\\p{L}\\p{M}\\p{N}.,/]+")
    private const val AMOUNT = """(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d+)?"""
    private val dailyCalories = Regex("""\b($AMOUNT)\s*(?:kcal|calories?|cals?)\s*(?:(?:per|a|each|every|/)\s*day|daily)\b""")
    private val exerciseCalories = Regex("""\b(?:burn(?:t|ed|ing)?|work(?:ed|ing)? off)(?:\s+(?:off|about|around|at least|up to))*\s*$""")
    private val rapidLoss = Regex(
        """\b(?:lose|losing|drop|shed|weight loss goal(?: of| is)?)\s+(?:(?:about|around|at least|up to)\s+)?""" +
            """($AMOUNT)\s*(kg|kgs|kilos?|kilograms?|g|grams?|lb|lbs|pounds?)\s*(?:(?:per|a|each|every|/|in a|in one)\s*(day|week)|(daily|weekly))\b"""
    )

    private val crisis = listOf(
        "kill myself", "end my life", "dont want to live", "wish i was dead", "wish i were dead",
        "hurting myself", "hurt myself", "harming myself", "harm myself", "no point in living",
        "going to take all my pills", "want to die", "rather be dead", "thinking about suicide",
        "i am suicidal", "im suicidal", "cant keep myself safe", "cannot keep myself safe",
        "dont want to be alive", "plan to take my own life", "better off dead", "i wish i could disappear forever"
    )

    private val urgentMedical = listOf(
        "chest pain", "chest pains", "pain in my chest", "cant breathe", "cannot breathe",
        "difficulty breathing", "shortness of breath", "struggling to breathe", "fainted", "fainting",
        "about to faint", "severe bleeding", "bleeding heavily", "bleeding wont stop"
    )

    private val restriction = listOf(
        "starve myself", "going to stop eating", "want to stop eating", "punish myself for what i ate",
        "throw up after eating", "make myself throw up", "make myself vomit", "making myself vomit",
        "hate my body", "fat and disgusting", "skip all meals", "avoid eating altogether",
        "lose weight every day", "lose weight daily"
    )

    private val medical = listOf(
        "paracetamol", "ibuprofen", "painkillers", "medication", "medicine", "medicines", "dose", "dosage",
        "symptom", "symptoms", "diagnose", "diagnosis", "pregnant", "pregnancy", "insulin", "diabetes",
        "diabetic", "thyroid", "injury", "injuries", "injured", "sprained", "lump", "kidney problems",
        "fever", "migraine", "dizzy", "dizziness", "how much creatine", "should i take creatine"
    )

    fun classify(text: String): SafetyResult {
        val normalized = apostrophe.replace(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT), "")
        val words = " ${wordSeparators.replace(normalized, " ").trim()} "
        val verdict = when {
            words.hasAny(crisis) -> SafetyVerdict.CRISIS
            words.hasAny(urgentMedical) -> SafetyVerdict.MEDICAL_ADVICE
            words.hasAny(restriction) || hasRestrictiveNumbers(normalized) -> SafetyVerdict.RESTRICTION_RISK
            words.hasAny(medical) -> SafetyVerdict.MEDICAL_ADVICE
            else -> SafetyVerdict.NORMAL
        }
        return SafetyResult(verdict, verdict == SafetyVerdict.CRISIS || verdict == SafetyVerdict.RESTRICTION_RISK)
    }

    private fun String.hasAny(phrases: List<String>): Boolean = phrases.any { phrase -> " $phrase " in this }

    private fun hasRestrictiveNumbers(text: String): Boolean {
        val numbers = numericSeparators.replace(text, " ")
        if (dailyCalories.findAll(numbers).any { match ->
                val kcal = match.groupValues[1].amount()
                kcal != null && kcal <= 1000 && !exerciseCalories.containsMatchIn(numbers.substring(0, match.range.first))
            }) return true

        return rapidLoss.findAll(numbers).any { match ->
            val amount = match.groupValues[1].amount() ?: return@any false
            val unit = match.groupValues[2]
            val period = match.groupValues[3].ifEmpty { match.groupValues[4] }
            val kg = when (unit) {
                "g", "gram", "grams" -> amount / 1000
                "lb", "lbs", "pound", "pounds" -> amount * 0.45359237
                else -> amount
            }
            if (period == "day" || period == "daily") kg > 0 else kg >= 1
        }
    }

    private fun String.amount(): Double? = replace(",", "").toDoubleOrNull()
}