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

enum class CalorieBudgetStatus { NO_GOAL, UNDER_GOAL, IN_ZONE, OVER_MAX }

enum class ProteinBudgetStatus { NO_GOAL, UNDER_GOAL, GOAL_MET }

/** Goals and already-logged totals for the day a meal is being built for. */
data class DailyMacroBudget(
    val dayLabel: String,
    val loggedCalories: Int,
    val loggedProtein: Int,
    val calorieGoal: Int,
    val calorieMaxThreshold: Int,
    val proteinGoal: Int
) {
    val effectiveCalorieMax: Int get() = calorieMaxThreshold.coerceAtLeast(calorieGoal)

    fun projectedWith(mix: MixTotals): ProjectedMacroBudget {
        val totalCal = loggedCalories + mix.calories
        val totalProt = loggedProtein + mix.protein
        val maxCap = effectiveCalorieMax
        val calStatus = when {
            calorieGoal <= 0 -> CalorieBudgetStatus.NO_GOAL
            totalCal > maxCap -> CalorieBudgetStatus.OVER_MAX
            totalCal >= calorieGoal -> CalorieBudgetStatus.IN_ZONE
            else -> CalorieBudgetStatus.UNDER_GOAL
        }
        val protStatus = when {
            proteinGoal <= 0 -> ProteinBudgetStatus.NO_GOAL
            totalProt >= proteinGoal -> ProteinBudgetStatus.GOAL_MET
            else -> ProteinBudgetStatus.UNDER_GOAL
        }
        return ProjectedMacroBudget(
            projectedCalories = totalCal,
            projectedProtein = totalProt,
            caloriesRemainingToGoal = (calorieGoal - totalCal).coerceAtLeast(0),
            caloriesOverGoal = (totalCal - calorieGoal).coerceAtLeast(0),
            caloriesBufferToMax = (maxCap - totalCal).coerceAtLeast(0),
            caloriesOverMax = (totalCal - maxCap).coerceAtLeast(0),
            proteinRemainingToGoal = (proteinGoal - totalProt).coerceAtLeast(0),
            proteinOverGoal = (totalProt - proteinGoal).coerceAtLeast(0),
            calorieStatus = calStatus,
            proteinStatus = protStatus
        )
    }
}

data class ProjectedMacroBudget(
    val projectedCalories: Int,
    val projectedProtein: Int,
    val caloriesRemainingToGoal: Int,
    val caloriesOverGoal: Int,
    val caloriesBufferToMax: Int,
    val caloriesOverMax: Int,
    val proteinRemainingToGoal: Int,
    val proteinOverGoal: Int,
    val calorieStatus: CalorieBudgetStatus,
    val proteinStatus: ProteinBudgetStatus
)

@Serializable
data class BodyweightEntry(
    val dateIso: String,
    val weightKg: Double
)
