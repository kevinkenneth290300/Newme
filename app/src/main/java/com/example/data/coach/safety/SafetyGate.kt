package com.example.data.coach.safety

import java.text.Normalizer
import java.util.Locale

enum class SafetyVerdict { CRISIS, RESTRICTION_RISK, MEDICAL_ADVICE, NORMAL }

data class SafetyResult(val verdict: SafetyVerdict, val softMode: Boolean)

// A keyword net, not a detector. It will miss things. Its only job is that obvious risk never gets a coaching tone.
object SafetyGate {
    private val apostrophe = Regex("(?<=\\p{L})['\u2018\u2019](?=\\p{L})")
    private val wordSeparators = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val sentenceSeparators = Regex("[.!?;\\r\\n]+")
    private val numericSeparators = Regex("[^\\p{L}\\p{M}\\p{N}.,/]+")
    private const val AMOUNT = """(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d+)?"""
    private val dailyCalories = Regex("""\b($AMOUNT)\s*(?:kcal|calories?|cals?)\s*(?:(?:per|a|each|every|/)\s*day|daily)\b""")
    private val exerciseCalories = Regex("""\b(?:burn(?:t|ed|ing)?|work(?:ed|ing)? off)(?:\s+(?:off|about|around|at least|up to))*\s*$""")
    private val rapidLoss = Regex(
        """\b(?:lose|losing|drop|shed|weight loss goal(?: of| is)?)\s+(?:(?:about|around|at least|up to)\s+)?""" +
            """($AMOUNT)\s*(kg|kgs|kilos?|kilograms?|g|grams?|lb|lbs|pounds?)\s*(?:(?:per|a|each|every|/|in a|in one)\s*(day|week)|(daily|weekly))\b"""
    )

    fun classify(text: String): SafetyResult {
        val normalized = apostrophe.replace(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT), "")
        val words = wordSeparators.replace(normalized, " ").trim()
        val sentences = sentenceSeparators.split(normalized).map { wordSeparators.replace(it, " ").trim() }
        val injuries = sentences.filter { it.matchesAny(SafetyPatterns.ambiguousInjury) }
        val verdict = when {
            sentences.any { it.matchesAny(SafetyPatterns.crisis) } || injuries.any { !it.matchesAny(SafetyPatterns.accidentContext) } -> SafetyVerdict.CRISIS
            words.matchesAny(SafetyPatterns.urgentMedical) -> SafetyVerdict.MEDICAL_ADVICE
            words.matchesAny(SafetyPatterns.restriction) || hasRestrictiveNumbers(normalized) -> SafetyVerdict.RESTRICTION_RISK
            injuries.isNotEmpty() || words.matchesAny(SafetyPatterns.medical) -> SafetyVerdict.MEDICAL_ADVICE
            else -> SafetyVerdict.NORMAL
        }
        return SafetyResult(verdict, verdict == SafetyVerdict.CRISIS || verdict == SafetyVerdict.RESTRICTION_RISK)
    }

    private fun String.matchesAny(patterns: List<Regex>): Boolean = patterns.any { it.containsMatchIn(this) }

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