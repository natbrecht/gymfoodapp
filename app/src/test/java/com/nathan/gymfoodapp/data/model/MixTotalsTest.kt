package com.nathan.gymfoodapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MixTotalsTest {

    private val quark = Ingredient(id = "q", name = "Quark", kcalPer100g = 67.0, proteinPer100g = 12.0)
    private val whey = Ingredient(id = "w", name = "Protein powder", kcalPer100g = 380.0, proteinPer100g = 78.0)
    private val milk = Ingredient(id = "m", name = " Milk ", kcalPer100g = 47.0, proteinPer100g = 3.4)

    @Test
    fun totalsScaleEachIngredientByItsGrams() {
        val totals = listOf(MixPart(quark, 250), MixPart(whey, 30), MixPart(milk, 200)).mixTotals()

        // 167.5 + 114 + 94 = 375.5 kcal; 30 + 23.4 + 6.8 = 60.2 g protein
        assertEquals(MixTotals(grams = 480, calories = 376, protein = 60), totals)
    }

    @Test
    fun roundingHappensOnTheTotalNotPerIngredient() {
        // Each part is 0.4 g protein (rounds to 0 alone), together 1.2 g.
        val trace = Ingredient(id = "t", name = "Trace", kcalPer100g = 4.0, proteinPer100g = 0.4)
        val totals = List(3) { MixPart(trace, 100) }.mixTotals()

        assertEquals(1, totals.protein)
        assertEquals(12, totals.calories)
    }

    @Test
    fun emptyMixIsZero() {
        assertEquals(MixTotals(grams = 0, calories = 0, protein = 0), emptyList<MixPart>().mixTotals())
    }

    @Test
    fun mixNameListsIngredientsWithGrams() {
        val name = listOf(MixPart(quark, 250), MixPart(milk, 200)).mixName()

        assertEquals("Quark 250g + Milk 200g", name)
    }

    @Test
    fun projectedBudgetTracksRemainingMacrosUnderGoal() {
        val budget = DailyMacroBudget(
            dayLabel = "Today",
            loggedCalories = 1800,
            loggedProtein = 90,
            calorieGoal = 2400,
            calorieMaxThreshold = 2700,
            proteinGoal = 145
        )
        val projected = budget.projectedWith(MixTotals(grams = 400, calories = 350, protein = 40))

        assertEquals(2150, projected.projectedCalories)
        assertEquals(130, projected.projectedProtein)
        assertEquals(250, projected.caloriesRemainingToGoal)
        assertEquals(15, projected.proteinRemainingToGoal)
        assertEquals(CalorieBudgetStatus.UNDER_GOAL, projected.calorieStatus)
        assertEquals(ProteinBudgetStatus.UNDER_GOAL, projected.proteinStatus)
    }

    @Test
    fun projectedBudgetRecognizesTargetZoneAndProteinHit() {
        val budget = DailyMacroBudget(
            dayLabel = "Today",
            loggedCalories = 2000,
            loggedProtein = 110,
            calorieGoal = 2400,
            calorieMaxThreshold = 2700,
            proteinGoal = 145
        )
        val projected = budget.projectedWith(MixTotals(grams = 500, calories = 450, protein = 45))

        assertEquals(2450, projected.projectedCalories)
        assertEquals(0, projected.caloriesRemainingToGoal)
        assertEquals(50, projected.caloriesOverGoal)
        assertEquals(250, projected.caloriesBufferToMax)
        assertEquals(0, projected.caloriesOverMax)
        assertEquals(CalorieBudgetStatus.IN_ZONE, projected.calorieStatus)
        assertEquals(0, projected.proteinRemainingToGoal)
        assertEquals(10, projected.proteinOverGoal)
        assertEquals(ProteinBudgetStatus.GOAL_MET, projected.proteinStatus)
    }

    @Test
    fun projectedBudgetFlagsOverMaxCap() {
        val budget = DailyMacroBudget(
            dayLabel = "Today",
            loggedCalories = 2300,
            loggedProtein = 120,
            calorieGoal = 2400,
            calorieMaxThreshold = 2700,
            proteinGoal = 145
        )
        val projected = budget.projectedWith(MixTotals(grams = 400, calories = 550, protein = 25))

        assertEquals(2850, projected.projectedCalories)
        assertEquals(150, projected.caloriesOverMax)
        assertEquals(0, projected.caloriesBufferToMax)
        assertEquals(CalorieBudgetStatus.OVER_MAX, projected.calorieStatus)
        assertEquals(ProteinBudgetStatus.GOAL_MET, projected.proteinStatus)
        assertEquals(0, projected.proteinOverGoal)
    }

    @Test
    fun projectedBudgetHandlesDisabledGoals() {
        val budget = DailyMacroBudget(
            dayLabel = "Today",
            loggedCalories = 500,
            loggedProtein = 30,
            calorieGoal = 0,
            calorieMaxThreshold = 0,
            proteinGoal = 0
        )
        val projected = budget.projectedWith(MixTotals(grams = 100, calories = 200, protein = 20))

        assertEquals(700, projected.projectedCalories)
        assertEquals(50, projected.projectedProtein)
        assertEquals(CalorieBudgetStatus.NO_GOAL, projected.calorieStatus)
        assertEquals(ProteinBudgetStatus.NO_GOAL, projected.proteinStatus)
    }
}
