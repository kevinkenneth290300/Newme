package com.example.data.coach

import com.example.data.companion.CompanionEngine
import com.example.data.companion.CompanionTone
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.model.ActivityKind
import com.example.data.model.NutritionGoal
import com.example.data.model.ProfileSex
import com.example.data.routine.AppModule
import kotlin.math.roundToInt

enum class DietPreference(val label: String) {
    VEGAN("Vegan"), VEGETARIAN("Vegetarian"), EGGETARIAN("Eggetarian"), NON_VEGETARIAN("Non-vegetarian");

    companion object {
        fun parse(stored: String?): DietPreference = entries.firstOrNull {
            it.label.equals(stored?.trim(), ignoreCase = true) || it.name.equals(stored?.trim(), ignoreCase = true)
        } ?: VEGETARIAN
    }
}

/** Includes collected profile signals only; unasked schedule defaults and cycle data are not coach inputs. */
data class CoachProfile(
    val name: String,
    val age: Int,
    val sex: ProfileSex,
    val heightCm: Float,
    val weightKg: Float,
    val targetWeightKg: Float?,
    val goal: NutritionGoal,
    val activity: ActivityKind,
    val calorieTarget: Int,
    val proteinTargetGrams: Int,
    val waterTargetMl: Int,
    val sleepTargetMinutes: Int,
    val weeklyWorkouts: Int,
    val diet: DietPreference,
    val dietConfirmed: Boolean,
    val avoidedFoods: List<String>,
    val suggestsMeals: Boolean,
    val tone: CompanionTone,
    val workType: String?,
    val commonFoods: String?,
    val identity: String?,
    val reason: String?,
    val enabledModules: Set<AppModule>
) {
    companion object {
        fun from(profile: UserProfileEntity, settings: AppSettingsEntity?): CoachProfile = CoachProfile(
            name = profile.name,
            age = profile.age,
            sex = runCatching { ProfileSex.fromStored(profile.sex.trim()) }.getOrDefault(ProfileSex.OTHER),
            heightCm = profile.heightCm,
            weightKg = profile.currentWeightKg,
            targetWeightKg = profile.targetWeightKg,
            goal = runCatching { NutritionGoal.fromStored(profile.primaryGoal.trim()) }.getOrDefault(NutritionGoal.GENERAL_HEALTH),
            activity = ActivityKind.fromStored(profile.primaryActivityType.trim()),
            calorieTarget = profile.calorieTarget,
            proteinTargetGrams = profile.proteinTargetGrams,
            waterTargetMl = profile.waterTargetLiters.takeIf(Float::isFinite)?.times(1000)?.roundToInt() ?: 0,
            sleepTargetMinutes = profile.sleepTargetHours.takeIf(Float::isFinite)?.times(60)?.roundToInt() ?: 0,
            weeklyWorkouts = profile.weeklyWorkoutsTarget,
            diet = DietPreference.parse(profile.dietaryPreference),
            dietConfirmed = profile.dietConfirmed,
            avoidedFoods = parseAvoidedFoods(profile.avoidedFoods),
            suggestsMeals = profile.usesRecommendedPlan,
            tone = CompanionEngine.parseCompanionTone(profile.companionTone),
            workType = profile.workType.nonBlank()?.takeUnless { it.equals("Office", ignoreCase = true) },
            commonFoods = profile.commonFoods.nonBlank(),
            identity = profile.identityTraits.nonBlank(),
            reason = profile.startingReason.nonBlank(),
            enabledModules = settings?.enabledModules.orEmpty().split(',').mapNotNull { name ->
                AppModule.entries.firstOrNull { it != AppModule.CYCLE && it.name == name.trim() }
            }.toSet()
        )

        fun parseAvoidedFoods(text: String): List<String> = avoidedFoodWords(text)
            .map { it.take(FOOD_WORD_LENGTH).trimEnd() }.distinct().take(FOOD_WORD_COUNT)

        internal fun validateAvoidedFoods(text: String): List<String> = avoidedFoodWords(text).also { words ->
            require(words.size <= FOOD_WORD_COUNT && words.all { it.length <= FOOD_WORD_LENGTH }) {
                "Enter up to 10 foods to avoid, with at most 40 characters each."
            }
        }

        private const val FOOD_WORD_COUNT = 10
        private const val FOOD_WORD_LENGTH = 40

        private fun avoidedFoodWords(text: String): List<String> = text.split(',', ';', '\n')
            .map { it.trim().lowercase() }.filter(String::isNotEmpty).distinct()

        private fun String.nonBlank(): String? = trim().takeIf(String::isNotEmpty)
    }
}