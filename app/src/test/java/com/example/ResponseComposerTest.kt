package com.example

import com.example.data.coach.*
import com.example.data.coach.nlu.CoachIntent
import com.example.data.coach.nlu.CoachIntent.*
import com.example.data.coach.nlu.NutritionMetric
import com.example.data.coach.safety.SafetyScripts
import com.example.data.companion.CompanionTone
import com.example.data.nutrition.MealCatalogue
import com.example.data.nutrition.MealSuggestion
import com.example.data.repository.CalorieProgress
import com.example.data.repository.TrendWindow
import com.example.data.repository.WeightPoint
import com.example.data.repository.WeightTrend
import com.example.data.workout.PlannedWorkout
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

class ResponseComposerTest {
    private val date = LocalDate.of(2020, 3, 1)
    private val number = Regex("""\d+(?:[,.]\d+)*""")

    @Test
    fun `every number in 240 seeded reply fixtures is grounded`() {
        val random = Random(23)
        repeat(240) { index ->
            val tone = CompanionTone.entries[index % CompanionTone.entries.size]
            val day = date.plusDays(index.toLong())
            val total = random.nextInt(1, 21)
            val quests = List(total) { CoachQuest(it.toLong(), CoachQuestKind.ROUTINE, "Read", it % 2 == 0) }
            val workout = CoachWorkout(PlannedWorkout("Mobility", false), false, random.nextInt(1, 6), random.nextInt(1, 6))
            val plan = CoachPlan(quests, emptyList(), workout)
            verifyNumbers(TODAY_PLAN, CoachFacts.Plan(plan), tone, day, plan.questsLeft, total)
            verifyNumbers(WORKOUT_TODAY, CoachFacts.Workout(workout), tone, day, workout.weekDone, checkNotNull(workout.weekTarget))
            val meal = MealSuggestion(MealCatalogue.all[index % MealCatalogue.all.size], 1f)
            verifyNumbers(MEAL_SUGGEST, CoachFacts.Meal(CoachMealIdea(meal, true, true)), tone, day, meal.kcal, meal.protein)
            val kg = random.nextInt(450, 1200) / 10f
            val delta = random.nextInt(-35, 36) / 10f
            val point = WeightPoint(day, kg)
            val weight = WeightTrend(TrendWindow.MONTH, listOf(point), point, delta, null, emptyList(), null)
            verifyNumbers(WEIGHT_TREND, CoachFacts.Weight(weight), tone, day, kg, abs(delta))
            verifyNumbers(MISSED, CoachFacts.Missed(CoachMissed(emptyList(), total)), tone, day, total)
            val kcal = random.nextInt(230, 2350)
            val status = CoachNutrition(CoachMetric(null, null), CoachMetric(null, null), CoachMetric(null, null), CalorieProgress(kcal, 1, 2100))
            verifyNumbers(NUTRITION_STATUS, CoachFacts.Nutrition(status, NutritionMetric.CALORIES), tone, day, kcal, 2100)
            val xp = random.nextInt(100, 5500)
            verifyNumbers(STREAK_XP, CoachFacts.Streak(CoachStreak(total, total + 3, xp, 7)), tone, day, total, total + 3, xp, 7)
            verifyNumbers(MOOD_TREND, CoachFacts.Mood(CoachMoodTrend(mapOf(CoachMood.GOOD to total), CoachMood.GOOD, day)), tone, day, total)
            verifyNumbers(LOW_MOTIVATION, CoachFacts.Motivation(null), tone, day)
        }
    }

    @Test
    fun `tone cells have distinct variants and no shame or body judgements`() {
        val banned = Regex("""\b(?:lazy|fat|pathetic|failure|disgusting|weak|useless|worthless|should be ashamed)\b""", RegexOption.IGNORE_CASE)
        assertEquals(CoachSituation.entries.toSet(), CoachTemplates.variants.keys)
        for ((situation, tones) in CoachTemplates.variants) {
            assertEquals(CompanionTone.entries.toSet(), tones.keys)
            assertEquals(8, tones.values.flatMap { it.toList() }.distinct().size)
            for ((tone, variants) in tones) {
                assertFalse(banned.containsMatchIn(variants.first))
                assertFalse(banned.containsMatchIn(variants.second))
                assertNotEquals(CoachTemplates.line(situation, tone, date), CoachTemplates.line(situation, tone, date.plusDays(1)))
            }
        }
        for (tone in listOf(CompanionTone.STRICT, CompanionTone.BALANCED)) {
            assertTrue(CoachTemplates.variants.getValue(CoachSituation.MISSED_MANY).getValue(tone).toList().all { "commitment" in it })
        }
    }

    @Test
    fun `soft mode removes body numbers and firm phrasing from replies and cards`() {
        val tone = CompanionTone.STRICT
        val nutrition = CoachNutrition(CoachMetric(32, 90), CoachMetric(500, 2200), CoachMetric(420, 450), CalorieProgress(432, 0, 1234))
        val calories = ResponseComposer.compose(NUTRITION_STATUS, CoachFacts.Nutrition(nutrition, NutritionMetric.CALORIES), tone, true, date)
        assertEquals(SafetyScripts.SOFT_MODE_NUMBERS, calories.text)
        assertTrue(calories.cards.isEmpty())
        val mixed = ResponseComposer.compose(NUTRITION_STATUS, CoachFacts.Nutrition(nutrition, null), tone, true, date)
        assertFalse("432" in mixed.text || "1,234" in mixed.text)
        assertFalse(NutritionMetric.CALORIES in (mixed.cards.single() as CoachCard.Status).metrics)
        val meal = MealSuggestion(MealCatalogue.all.first(), 1f)
        val suggestion = ResponseComposer.compose(MEAL_SUGGEST, CoachFacts.Meal(CoachMealIdea(meal, false, false)), tone, true, date)
        assertNull((suggestion.cards.single() as CoachCard.MealIdea).kcal)
        assertNull((suggestion.cards.single() as CoachCard.MealIdea).log)
        assertFalse(number.containsMatchIn(suggestion.text))
        val missed = CoachFacts.Missed(CoachMissed(emptyList(), 6))
        assertEquals(ResponseComposer.compose(MISSED, missed, CompanionTone.CALM, false, date).text,
            ResponseComposer.compose(MISSED, missed, tone, true, date).text)
        assertEquals(SafetyScripts.SOFT_MODE_NUMBERS, ResponseComposer.compose(WEIGHT_TREND, CoachFacts.Unknown, tone, true, date).text)
    }

    private fun verifyNumbers(intent: CoachIntent, facts: CoachFacts, tone: CompanionTone, date: LocalDate, vararg values: Number) {
        val allowed = values.map { coachNumber(it, if (it is Float) 1 else 0) }.toSet() + ComposerConstants.allowedNumbers
        val text = ResponseComposer.compose(intent, facts, tone, false, date).text
        assertTrue("$text had a number not in $allowed", number.findAll(text).all { it.value in allowed })
    }
}