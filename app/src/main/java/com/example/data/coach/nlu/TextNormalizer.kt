package com.example.data.coach.nlu

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val contractions = mapOf("what's" to "what is", "how's" to "how is", "where's" to "where is",
        "i'm" to "i am", "i've" to "i have", "i'd" to "i would", "can't" to "cannot", "don't" to "do not",
        "didn't" to "did not", "haven't" to "have not", "isn't" to "is not", "that's" to "that is", "it's" to "it is")
    private val contraction = Regex("\\b(${contractions.keys.joinToString("|")})\\b")
    private val others = Regex("[^\\p{L}\\p{M}\\p{N}.,\\s]+")
    private val prosePunctuation = Regex("(?<![0-9])[.,]|[.,](?![0-9])")
    private val fillers = Regex("\\b(?:pls|plz|please|kindly|na|yaar|sir|ok)\\b")
    private val whitespace = Regex("\\s+")
    private val numberWords = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty")
    private val numberWord = Regex("\\b(${numberWords.joinToString("|")})\\b")
    private val numberedHalf = Regex("""\b(\d+) and (?:a )?half\b""")

    fun normalize(input: String): String {
        val text = Normalizer.normalize(input, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
            .replace('\u2019', '\'').replace('\u2018', '\'')
        val expanded = contraction.replace(text) { contractions.getValue(it.value) }.replace("'", "")
        val words = whitespace.replace(fillers.replace(prosePunctuation.replace(others.replace(expanded, " "), " "), " "), " ")
        val numbers = numberWord.replace(words) { (numberWords.indexOf(it.value) + 1).toString() }
        return whitespace.replace(numbers
            .replace(Regex("\\ba couple of\\b"), "2")
            .replace(Regex("\\bhalf an hour\\b"), "30 minutes")
            .replace(Regex("\\ban hour\\b"), "60 minutes")
            .replace(numberedHalf) { "${it.groupValues[1]}.5" }
            .replace(Regex("\\b(?:a )?half(?: a)?\\b"), "0.5")
            .replace(Regex("\\ba (glass|litre|liter)\\b")) { "1 ${it.groupValues[1]}" }, " ").trim()
    }
}