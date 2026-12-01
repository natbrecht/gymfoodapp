package com.nathan.gymfoodapp.data.model

import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data class FoodItem(
    val id: String,
    val name: String,
    val calories: Int,
    val protein: Int? = null,
    val isFavorite: Boolean = false
)

@Serializable
data class FoodLogEntry(
    val id: String,
    val time: String,
    val foodName: String,
    val calories: Int,
    val protein: Int? = null
)

@Serializable
data class NutritionDayLog(
    val dateIso: String,
    val dayName: String,
    val entries: List<FoodLogEntry> = emptyList()
) {
    val totalCalories: Int get() = entries.sumOf { it.calories }
    val totalProtein: Int get() = entries.sumOf { it.protein ?: 0 }
}

/** A meal-builder ingredient with nutrition values per 100 g (e.g. quark, protein powder, milk). */
@Serializable
data class Ingredient(
    val id: String,
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double = 0.0,
    /** Grams used the last time this ingredient went into a mix; offered again on the next tap. */
    val lastGrams: Int? = null
)

/** One ingredient and how many grams of it go into a mix. */
data class MixPart(val ingredient: Ingredient, val grams: Int)

data class MixTotals(val grams: Int, val calories: Int, val protein: Int)

/** Sums the exact per-gram values first and rounds only the totals, so small ingredients don't vanish. */
fun List<MixPart>.mixTotals(): MixTotals = MixTotals(
    grams = sumOf { it.grams },
    calories = sumOf { it.ingredient.kcalPer100g * it.grams / 100.0 }.roundToInt(),
    protein = sumOf { it.ingredient.proteinPer100g * it.grams / 100.0 }.roundToInt()
)

/** Default meal name for a mix, e.g. "Quark 250g + Protein powder 30g". */
fun List<MixPart>.mixName(): String = joinToString(" + ") { "${it.ingredient.name.trim()} ${it.grams}g" }

@Serializable
data class BodyweightEntry(
    val dateIso: String,
    val weightKg: Double
)
