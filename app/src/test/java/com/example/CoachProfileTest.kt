package com.example

import com.example.data.coach.CoachProfile
import com.example.data.coach.DietPreference
import com.example.data.companion.CompanionTone
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.model.ActivityKind
import com.example.data.model.NutritionGoal
import com.example.data.model.ProfileSex
import com.example.data.routine.AppModule
import org.junit.Assert.*
import org.junit.Test

class CoachProfileTest {
    @Test
    fun `diet accepts stored descriptions and enum names`() {
        for (diet in DietPreference.entries) {
            assertEquals(diet, DietPreference.parse(" ${diet.label.lowercase()} "))
            assertEquals(diet, DietPreference.parse(diet.name))
        }
        for (unknown in listOf(null, "", "   ", "Custom", "unknown")) {
            assertEquals(DietPreference.VEGETARIAN, DietPreference.parse(unknown))
        }
    }

    @Test
    fun `avoided foods normalize separators duplicates and unicode`() {
        assertEquals(listOf("egg", "curd", "\u0926\u0942\u0927", "caf\u00e9"),
            CoachProfile.parseAvoidedFoods(" Egg, Curd; EGG\n\u0926\u0942\u0927, ;CAF\u00c9"))
        assertEquals(10, CoachProfile.parseAvoidedFoods((1..14).joinToString { "food $it" }).size)
        assertEquals(listOf("a".repeat(40)), CoachProfile.parseAvoidedFoods("a".repeat(41)))
        assertThrows(IllegalArgumentException::class.java) { CoachProfile.validateAvoidedFoods("a".repeat(41)) }
        assertThrows(IllegalArgumentException::class.java) {
            CoachProfile.validateAvoidedFoods((1..11).joinToString { "food $it" })
        }
    }

    @Test
    fun `defaults are unconfirmed and invalid legacy values have typed fallbacks`() {
        val defaults = CoachProfile.from(UserProfileEntity(sex = "unknown", primaryGoal = "unknown"), null)
        assertEquals(ProfileSex.OTHER, defaults.sex)
        assertEquals(NutritionGoal.GENERAL_HEALTH, defaults.goal)
        assertFalse(defaults.dietConfirmed)
        assertFalse(defaults.suggestsMeals)
        assertEquals(DietPreference.VEGETARIAN, defaults.diet)
        assertEquals(CompanionTone.BALANCED, defaults.tone)
        assertEquals(2500, defaults.waterTargetMl)
        assertEquals(450, defaults.sleepTargetMinutes)
        assertNull(defaults.workType)
        assertNull(defaults.commonFoods)
        assertNull(defaults.identity)
        assertNull(defaults.reason)
        assertTrue(defaults.enabledModules.isEmpty())
    }

    @Test
    fun `confirmed preferences and collected signals survive the projection`() {
        val profile = CoachProfile.from(UserProfileEntity(name = "Synthetic", sex = "Female", primaryGoal = "fat-loss goal",
            primaryActivityType = "walk", workType = " Flexible ", commonFoods = "Beans", identityTraits = "Curious",
            startingReason = "Energy", dietaryPreference = "VEGAN", dietConfirmed = true, usesRecommendedPlan = true,
            avoidedFoods = "lentils", companionTone = "CALM", weeklyWorkoutsTarget = 4),
            AppSettingsEntity(enabledModules = "ROUTINES, GYM, INVALID,CYCLE"))
        assertEquals("Synthetic", profile.name)
        assertEquals(ProfileSex.FEMALE, profile.sex)
        assertEquals(NutritionGoal.FAT_LOSS, profile.goal)
        assertEquals(ActivityKind.WALKING, profile.activity)
        assertEquals("Flexible", profile.workType)
        assertEquals("Beans", profile.commonFoods)
        assertEquals("Curious", profile.identity)
        assertEquals("Energy", profile.reason)
        assertEquals(DietPreference.VEGAN, profile.diet)
        assertTrue(profile.dietConfirmed)
        assertTrue(profile.suggestsMeals)
        assertEquals(listOf("lentils"), profile.avoidedFoods)
        assertEquals(4, profile.weeklyWorkouts)
        assertEquals(CompanionTone.CALM, profile.tone)
        assertEquals(setOf(AppModule.ROUTINES, AppModule.GYM), profile.enabledModules)
    }

    @Test
    fun `profile has no private or unasked field`() {
        val names = CoachProfile::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(names.none { name -> listOf("cycle", "journal", "wake", "sleeptimeslot").any(name::contains) })
        assertTrue(names.none { it in setOf("difficulttimeofday", "trainingfrequency", "cookingsituation", "mealprephabit", "diettype") })
    }
}