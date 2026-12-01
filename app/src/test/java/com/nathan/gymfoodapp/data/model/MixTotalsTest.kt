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
}
