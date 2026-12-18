package com.example.data.nutrition

import com.example.data.coach.DietPreference
import com.example.data.coach.DietPreference.*
import com.example.data.nutrition.MealSlot.*
import com.example.data.nutrition.Staple.*
import kotlin.math.roundToInt

enum class MealSlot(val stored: String, val time: String, val share: Double) {
    BREAKFAST("Morning", "08:00 AM", 0.25), LUNCH("Lunch", "01:00 PM", 0.35),
    DINNER("Dinner", "08:00 PM", 0.30), SNACK("Snack", "05:00 PM", 0.10);

    companion object {
        fun fromStored(value: String): MealSlot? = entries.firstOrNull {
            it.stored.equals(value.trim(), true) || it.name.equals(value.trim(), true)
        }
    }
}

data class CatalogMeal(val id: String, val name: String, val slot: MealSlot, val minDiet: DietPreference,
    val ingredients: Set<String>, val foods: String, val kcal: Int, val protein: Int, val carbs: Int, val fat: Int)

private enum class Staple(val label: String, val kcal: Int, val protein: Double, val carbs: Double, val fat: Double,
        val diet: DietPreference = VEGAN) {
        RICE("cooked rice", 130, 2.7, 28.2, 0.3), MILLET("cooked millet", 119, 3.5, 23.7, 1.0),
        WHEAT("whole wheat flour for roti", 340, 13.2, 72.6, 2.5), OATS("dry oats", 379, 13.2, 67.7, 6.5),
        POHA("dry poha", 350, 7.0, 77.0, 1.0), BESAN("besan", 387, 22.4, 57.8, 6.7),
        MOONG("cooked moong", 105, 7.0, 19.2, 0.4), LENTILS("cooked lentils", 116, 9.0, 20.1, 0.4),
        CHANA("cooked chickpeas", 164, 8.9, 27.4, 2.6), RAJMA("cooked kidney beans", 127, 8.7, 22.8, 0.5),
        TOFU("firm tofu", 144, 17.3, 2.8, 8.7), SOYA("dry soya chunks", 327, 51.5, 33.9, 1.2),
        VEG("mixed vegetables", 38, 2.0, 7.0, 0.3), POTATO("boiled potato", 87, 1.9, 20.1, 0.1),
        BANANA("banana", 89, 1.1, 22.8, 0.3), APPLE("apple", 52, 0.3, 13.8, 0.2),
        PEANUT("roasted peanuts", 587, 24.4, 21.3, 49.7), OIL("vegetable oil", 884, 0.0, 0.0, 100.0),
        PANEER("paneer", 265, 18.0, 2.0, 20.0, VEGETARIAN), CURD("plain curd", 61, 3.5, 4.7, 3.3, VEGETARIAN),
        EGG("whole egg", 143, 12.6, 0.7, 9.5, EGGETARIAN),
        CHICKEN("cooked chicken breast", 165, 31.0, 0.0, 3.6, NON_VEGETARIAN),
        FISH("cooked fish", 128, 26.2, 0.0, 2.7, NON_VEGETARIAN),
        MUTTON("cooked lean mutton", 206, 28.2, 0.0, 9.5, NON_VEGETARIAN)
}

/** Portion estimates based on USDA FoodData Central per-100 g staple values; actual ingredients and nutrition vary. */
object MealCatalogue {
    val all: List<CatalogMeal> = listOf(
            meal("moong-chilla", "Moong chilla and banana", BREAKFAST, MOONG to 120, BESAN to 46, OIL to 8, BANANA to 100, VEG to 60),
            meal("tofu-chilla", "Besan chilla with tofu", BREAKFAST, BESAN to 58, TOFU to 95, VEG to 80, OIL to 10),
            meal("millet-upma", "Millet and moong upma", BREAKFAST, MILLET to 180, MOONG to 100, VEG to 100, OIL to 7),
            meal("oats-tikki", "Oats and moong tikki", BREAKFAST, OATS to 55, POTATO to 110, MOONG to 90, VEG to 60, OIL to 4),
            meal("peanut-poha", "Peanut poha with moong", BREAKFAST, POHA to 72, MOONG to 80, PEANUT to 22, OIL to 8, VEG to 100),
            meal("soya-oats", "Masala oats with soya", BREAKFAST, OATS to 110, SOYA to 30, VEG to 150, OIL to 5),
            meal("sambar-rice", "Breakfast rice with sambar", BREAKFAST, RICE to 240, LENTILS to 180, VEG to 100, OIL to 5),
            meal("tofu-paratha", "Tofu-stuffed paratha", BREAKFAST, WHEAT to 95, TOFU to 150, VEG to 100, OIL to 8),
            meal("paneer-chilla", "Paneer besan chilla", BREAKFAST, BESAN to 70, PANEER to 85, VEG to 80, OIL to 7),
            meal("egg-oats", "Eggs, oats and fruit", BREAKFAST, EGG to 100, OATS to 65, BANANA to 100),
            meal("egg-bhurji", "Egg bhurji and roti", BREAKFAST, EGG to 150, WHEAT to 65, VEG to 120, OIL to 7),
            meal("egg-poha", "Egg masala poha", BREAKFAST, EGG to 100, POHA to 85, VEG to 110, OIL to 8),
            meal("chicken-dalia", "Chicken masala dalia", BREAKFAST, CHICKEN to 100, MILLET to 270, VEG to 120, OIL to 7),
            meal("fish-poha", "Fish and vegetable poha", BREAKFAST, FISH to 90, POHA to 95, VEG to 110, OIL to 8),
            meal("keema-roti", "Keema breakfast roti", BREAKFAST, MUTTON to 90, WHEAT to 95, VEG to 160, OIL to 5),
            meal("chicken-chilla", "Chicken-stuffed chilla", BREAKFAST, CHICKEN to 100, BESAN to 90, VEG to 130, OIL to 9),

            meal("dal-sabzi", "Dal bowl and sabzi", LUNCH, LENTILS to 210, RICE to 155, VEG to 200, OIL to 6),
            meal("rajma-chawal", "Rajma chawal", LUNCH, RAJMA to 190, RICE to 180, VEG to 100, OIL to 7),
            meal("chana-roti", "Chana masala and roti", LUNCH, CHANA to 160, WHEAT to 65, VEG to 100, OIL to 5),
            meal("tofu-millet", "Tofu and millet pulao", LUNCH, TOFU to 160, MILLET to 210, VEG to 150, OIL to 5),
            meal("soya-pulao", "Soya and vegetable pulao", LUNCH, SOYA to 68, RICE to 295, VEG to 180, OIL to 7),
            meal("tofu-dal-rice", "Tofu and dal with rice", LUNCH, TOFU to 180, LENTILS to 175, RICE to 175, VEG to 100),
            meal("aloo-chana", "Aloo chana and roti", LUNCH, CHANA to 180, WHEAT to 85, POTATO to 100, VEG to 100, OIL to 5),
            meal("rajma-millet", "Rajma and millet bowl", LUNCH, RAJMA to 235, MILLET to 275, VEG to 160, OIL to 7),
            meal("paneer-sabzi", "Paneer stir fry and roti", LUNCH, PANEER to 130, WHEAT to 85, VEG to 200, OIL to 6),
            meal("egg-veg-bhurji", "Egg and vegetable bhurji", LUNCH, EGG to 150, RICE to 240, VEG to 200, OIL to 8),
            meal("egg-dal", "Egg curry and dal rice", LUNCH, EGG to 100, LENTILS to 160, RICE to 235, VEG to 120, OIL to 6),
            meal("egg-millet", "Egg and millet pulao", LUNCH, EGG to 150, MILLET to 300, VEG to 170, OIL to 7),
            meal("grilled-chicken-sabzi", "Grilled chicken and sabzi", LUNCH, CHICKEN to 150, RICE to 260, VEG to 200, CURD to 40, OIL to 7),
            meal("fish-curry-rice", "Fish curry and rice", LUNCH, FISH to 170, RICE to 260, VEG to 150, OIL to 10),
            meal("mutton-dal", "Mutton dal and roti", LUNCH, MUTTON to 125, LENTILS to 140, WHEAT to 95, VEG to 110, OIL to 7),
            meal("chicken-millet", "Chicken and millet pulao", LUNCH, CHICKEN to 150, MILLET to 300, VEG to 170, OIL to 8),

            meal("tofu-roti", "Tofu tikka and roti", DINNER, TOFU to 130, WHEAT to 65, VEG to 130, OIL to 6),
            meal("dal-khichdi", "Vegetable dal khichdi", DINNER, LENTILS to 190, RICE to 175, VEG to 100, OIL to 5),
            meal("soya-rice", "Soya masala and rice", DINNER, SOYA to 43, RICE to 225, VEG to 140, OIL to 5),
            meal("chana-millet", "Chana sabzi and millet", DINNER, CHANA to 160, MILLET to 170, VEG to 120, OIL to 6),
            meal("soya-roti", "Soya keema and roti", DINNER, SOYA to 65, WHEAT to 110, VEG to 190, OIL to 6),
            meal("tofu-rice", "Tofu vegetable rice", DINNER, TOFU to 180, RICE to 275, VEG to 150, OIL to 6),
            meal("rajma-roti", "Rajma curry and roti", DINNER, RAJMA to 205, WHEAT to 105, VEG to 140, OIL to 5),
            meal("moong-millet", "Moong millet khichdi", DINNER, MOONG to 240, MILLET to 275, PEANUT to 12, VEG to 150),
            meal("paneer-veg", "Paneer, greens and phulka", DINNER, PANEER to 110, WHEAT to 100, VEG to 200, OIL to 5),
            meal("egg-greens", "Boiled eggs and steamed greens", DINNER, EGG to 100, WHEAT to 95, VEG to 200, OIL to 8),
            meal("egg-tomato", "Tomato egg curry and rice", DINNER, EGG to 150, RICE to 280, VEG to 160, OIL to 7),
            meal("egg-khichdi", "Egg and moong khichdi", DINNER, EGG to 100, MOONG to 180, RICE to 220, VEG to 110, OIL to 6),
            meal("grilled-chicken-greens", "Grilled chicken and steamed greens", DINNER, CHICKEN to 150, WHEAT to 100, VEG to 200, OIL to 6),
            meal("fish-tikka", "Fish tikka and rice", DINNER, FISH to 165, RICE to 300, VEG to 140, OIL to 9),
            meal("mutton-roti", "Mutton and vegetable roti", DINNER, MUTTON to 125, WHEAT to 110, VEG to 160, OIL to 6),
            meal("chicken-khichdi", "Chicken and lentil khichdi", DINNER, CHICKEN to 110, LENTILS to 180, RICE to 180, VEG to 90, OIL to 5),

            meal("chana-chaat", "Small chana chaat", SNACK, CHANA to 85, VEG to 50),
            meal("tofu-chaat", "Tofu and tomato chaat", SNACK, TOFU to 95, VEG to 75),
            meal("moong-chaat", "Moong and potato chaat", SNACK, MOONG to 110, POTATO to 60, VEG to 45),
            meal("apple-peanut", "Apple and roasted peanuts", SNACK, APPLE to 100, PEANUT to 20),
            meal("soya-chaat", "Soya and chickpea chaat", SNACK, SOYA to 35, CHANA to 105, VEG to 60),
            meal("banana-oats", "Banana and peanut oats", SNACK, BANANA to 110, OATS to 35, PEANUT to 15),
            meal("tofu-roti-roll", "Small tofu roti roll", SNACK, TOFU to 100, WHEAT to 45, VEG to 70),
            meal("rajma-tikki", "Rajma and potato tikki", SNACK, RAJMA to 135, POTATO to 110, VEG to 45, OIL to 5),
            meal("curd-chana", "Chana and curd bowl", SNACK, CHANA to 90, CURD to 155, VEG to 65)
    )

    fun idFor(name: String): String? = all.firstOrNull { it.name == name }?.id

    private fun meal(id: String, name: String, slot: MealSlot, vararg portions: Pair<Staple, Int>): CatalogMeal {
        fun total(value: (Staple) -> Double) = portions.sumOf { (food, grams) -> value(food) * grams / 100 }.roundToInt()
        return CatalogMeal(id, name, slot, portions.maxOf { it.first.diet }, portions.map { it.first.label }.toSet(),
            portions.joinToString(", ") { (food, grams) -> "$grams g ${food.label}" }, total { it.kcal.toDouble() },
            total { it.protein }, total { it.carbs }, total { it.fat })
    }
}