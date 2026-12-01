package com.nathan.gymfoodapp.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDataSanitizeTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun clampsAbsurdValues() {
        val s = SettingsData(
            userName = "x".repeat(1000),
            calorieGoal = Int.MAX_VALUE,
            proteinGoal = -5,
            minReps = 50,
            maxReps = 3,
            restTimerDefaultSeconds = 0,
            gymReminderMinutesBefore = 99_999,
            nutritionReminderHour = 99,
            portionMultipliers = listOf(-1.0, Double.NaN, 0.0)
        ).sanitized()

        assertEquals(100, s.userName.length)
        assertEquals(20_000, s.calorieGoal)
        assertEquals(0, s.proteinGoal)
        assertTrue(s.maxReps >= s.minReps)
        assertEquals(5, s.restTimerDefaultSeconds)
        assertEquals(1_440, s.gymReminderMinutesBefore)
        assertEquals(23, s.nutritionReminderHour)
        assertTrue(s.portionMultipliers.isNotEmpty() && s.portionMultipliers.all { it > 0 })
    }

    @Test
    fun leavesDefaultsUntouched() {
        val defaults = SettingsData()
        assertEquals(defaults, defaults.sanitized())
    }

    @Test
    fun ignoresRetiredMacroWidgetInLegacySettingsJson() {
        val legacyJson = """
            {
              "userName": "Alex",
              "homeWidgetOrder": ["DAILY_GLANCE", "MACRO_BREAKDOWN", "SUPPLEMENTS"],
              "enabledHomeWidgets": ["DAILY_GLANCE", "MACRO_BREAKDOWN"]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<SettingsData>(legacyJson)
        assertEquals(listOf(HomeWidgetType.DAILY_GLANCE, HomeWidgetType.SUPPLEMENTS), decoded.homeWidgetOrder)
        assertEquals(setOf(HomeWidgetType.DAILY_GLANCE), decoded.enabledHomeWidgets)
        assertFalse(decoded.effectiveWidgetOrder.isEmpty())
    }

    @Test
    fun ignoresRetiredHydrationWidgetAndWaterLogsInLegacySettingsJson() {
        val legacyJson = """
            {
              "homeWidgetOrder": ["HYDRATION_TRACKER", "DAILY_GLANCE"],
              "enabledHomeWidgets": ["HYDRATION_TRACKER", "SUPPLEMENTS"],
              "waterGoalMl": 3500,
              "dailyWaterLogsMl": { "2026-11-12": 1500 },
              "proteinGoal": 160
            }
        """.trimIndent()

        val decoded = json.decodeFromString<SettingsData>(legacyJson)
        assertEquals(listOf(HomeWidgetType.DAILY_GLANCE), decoded.homeWidgetOrder)
        assertEquals(setOf(HomeWidgetType.SUPPLEMENTS), decoded.enabledHomeWidgets)
        assertEquals(160, decoded.proteinGoal)
    }

    @Test
    fun ignoresLegacyFatAndCarbsFieldsInNutritionJson() {
        val legacyJson = """
            {
              "dateIso": "2026-11-12",
              "dayName": "Thursday",
              "entries": [
                {
                  "id": "1",
                  "time": "12:00",
                  "foodName": "Chicken & Rice",
                  "calories": 650,
                  "protein": 55,
                  "fat": 14,
                  "carbs": 75
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<NutritionDayLog>(legacyJson)
        assertEquals(650, decoded.totalCalories)
        assertEquals(55, decoded.totalProtein)
        assertEquals("Chicken & Rice", decoded.entries.single().foodName)
    }
}
