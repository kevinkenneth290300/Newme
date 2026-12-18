package com.example

import com.example.data.coach.DietPreference
import com.example.data.coach.DietPreference.*
import com.example.data.nutrition.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class MealSelectorTest {
    private val date = LocalDate.of(2026, 1, 1)
    private val mainSlots = MealSlot.entries - MealSlot.SNACK
    private val meat = setOf("chicken", "fish", "mutton")
    private val eggs = meat + "egg"
    private val dairy = eggs + setOf("paneer", "curd", "milk", "ghee", "butter", "cheese", "whey")

    @Test
    fun `catalogue portions and ingredient tags are consistent`() {
        val meals = MealCatalogue.all
        assertTrue(meals.size >= 36)
        assertEquals(meals.size, meals.map { it.id }.toSet().size)
        assertEquals(meals.size, meals.map { it.name }.toSet().size)
        for (meal in meals) {
            assertTrue(meal.name.isNotBlank() && meal.foods.isNotBlank() && meal.ingredients.isNotEmpty())
            assertTrue("Energy mismatch for ${meal.id}", abs(meal.kcal - (4 * meal.protein + 4 * meal.carbs + 9 * meal.fat)) <= 0.15 * meal.kcal)
            assertAllowed(meal, meal.minDiet, emptyList())
        }
        for (slot in mainSlots) {
            val options = meals.filter { it.slot == slot }
            assertTrue(options.size >= 6)
            assertTrue(options.count { it.minDiet == VEGAN } >= 4)
            assertTrue(options.count { it.minDiet == EGGETARIAN } >= 3)
            assertTrue(options.count { it.minDiet == NON_VEGETARIAN } >= 4)
        }
        assertTrue(meals.count { it.slot == MealSlot.SNACK } >= 4)
    }

    @Test
    fun `every diet and target fits and rotates over two weeks`() {
        for (diet in DietPreference.entries) for (target in listOf(1300, 1500, 1800, 2000, 2400, 3000)) {
            val prefs = FoodPrefs(diet, avoided = listOf("whey", "ghee", " mutton "))
            val recent = ArrayDeque<List<String>>()
            val coverage = mutableListOf<Int>()
            val dinners = mutableListOf<String>()
            for (offset in 0L..13L) {
                val day = date.plusDays(offset)
                val used = recent.flatten()
                val ideas = MealSelector.planDay(day, target, 90, prefs, used)
                val kcal = ideas.sumOf { it.kcal }
                val protein = ideas.sumOf { it.protein }
                assertEquals(ideas, MealSelector.planDay(day, target, 90, prefs, used))
                assertEquals(mainSlots.toSet(), ideas.map { it.meal.slot }.filterNot { it == MealSlot.SNACK }.toSet())
                assertTrue("$diet / $target, $day: ${ideas.map { it.meal.id to it.kcal }} totals $kcal", abs(kcal - target) <= 0.10 * target)
                if (diet == VEGETARIAN && target == 2000) assertTrue("Default protein coverage $protein/90 on $day", protein >= 0.85 * 90)
                for (idea in ideas) {
                    assertAllowed(idea.meal, diet, prefs.avoided)
                    assertFalse("Repeated ${idea.meal.id} in $diet / $target on $day", idea.meal.id in used)
                }
                coverage += protein * 100 / 90
                dinners += ideas.single { it.meal.slot == MealSlot.DINNER }.meal.id
                recent.addLast(ideas.map { it.meal.id })
                if (recent.size > 3) recent.removeFirst()
            }
            assertTrue(dinners.take(7).distinct().size > 1)
            println("Protein coverage $diet / $target kcal: min ${coverage.min()}%, mean ${coverage.average().toInt()}% of 90 g")
        }
    }

    @Test
    fun `avoidance and explicit exclusions never relax`() {
        val prefs = FoodPrefs(VEGAN, listOf("  TOFU  ", "chickpea"))
        val first = checkNotNull(MealSelector.suggest(MealSlot.LUNCH, MacroBudget(600, 25), prefs, emptyList(), date))
        assertAllowed(first.meal, VEGAN, prefs.avoided)
        val second = checkNotNull(MealSelector.suggest(MealSlot.LUNCH, MacroBudget(600, 25), prefs, emptyList(), date, setOf(first.meal.id)))
        assertNotEquals(first.meal.id, second.meal.id)
        val avoidAll = FoodPrefs(VEGAN, MealCatalogue.all.flatMap { it.ingredients })
        assertTrue(MealSelector.planDay(date, 2000, 90, avoidAll, emptyList()).isEmpty())
    }

    @Test
    fun `snacks are optional and entity portions preserve the slot`() {
        val prefs = FoodPrefs(VEGAN)
        assertTrue(MealSelector.planDay(date, 1800, 1, prefs, emptyList()).none { it.meal.slot == MealSlot.SNACK })
        val snack = MealSelector.planDay(date, 1800, 400, prefs, emptyList()).single { it.meal.slot == MealSlot.SNACK }
        val row = snack.toEntity(date.toString())
        assertEquals("Snack", row.slot)
        assertEquals("Suggested Plan", row.source)
        assertEquals(snack.kcal, row.approxCalories)
        assertEquals(snack.protein, row.proteinGrams)
        assertTrue(row.foodsDescription.contains("servings"))
    }

    private fun assertAllowed(meal: CatalogMeal, diet: DietPreference, avoided: List<String>) {
        assertTrue(meal.minDiet <= diet)
        val forbidden = when (diet) {
            VEGAN -> dairy
            VEGETARIAN -> eggs
            EGGETARIAN -> meat
            NON_VEGETARIAN -> emptySet()
        } + avoided.map(String::trim)
        assertTrue("${meal.id} has a forbidden ingredient", forbidden.none { word ->
            val ingredientPattern = Regex("\\b${Regex.escape(word)}s?\\b", RegexOption.IGNORE_CASE)
            meal.ingredients.any(ingredientPattern::containsMatchIn) || ingredientPattern.containsMatchIn(meal.name)
        })
    }
}