package com.nathan.gymfoodapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutModelsTest {

    @Test
    fun consolidateDuplicatesMergesSetsOfSameExerciseAndEquipment() {
        val a = LoggedExercise(
            exerciseName = "Chest",
            weightKg = 60.0,
            equipment = "Bench press",
            sets = listOf(ExerciseSet(1, reps = 8), ExerciseSet(2, reps = 6, weightKg = 65.0))
        )
        val other = LoggedExercise(exerciseName = "Lats", weightKg = 50.0, sets = listOf(ExerciseSet(1, reps = 10)))
        val b = LoggedExercise(
            exerciseName = "chest ",
            weightKg = 70.0,
            equipment = "bench press",
            sets = listOf(ExerciseSet(1, reps = 5))
        )

        val result = listOf(a, other, b).consolidateDuplicates()

        assertEquals(listOf("Chest", "Lats"), result.map { it.exerciseName })
        val chest = result.first()
        assertEquals(listOf(1, 2, 3), chest.sets.map { it.setNumber })
        assertEquals(listOf(8, 6, 5), chest.sets.map { it.reps })
        // Exercise-level fallback weights are baked into each set so nothing is lost.
        assertEquals(listOf(60.0, 65.0, 70.0), chest.sets.map { it.weightKg })
        assertEquals(70.0, chest.weightKg, 1e-9)
    }

    @Test
    fun consolidateDuplicatesLeavesDistinctEntriesUntouched() {
        val list = listOf(
            LoggedExercise("Chest", 60.0, "Bench press", listOf(ExerciseSet(1, reps = 8))),
            LoggedExercise("Chest", 30.0, "Pec deck fly", listOf(ExerciseSet(1, reps = 12)))
        )
        assertEquals(list, list.consolidateDuplicates())
    }

    @Test
    fun workoutTimeFallsBackToSharedDefault() {
        val settings = SettingsData(workoutTimes = mapOf(WeekDay.MONDAY.name to "07:00-08:00"))
        assertEquals("07:00-08:00", settings.workoutTimeFor(WeekDay.MONDAY))
        assertEquals(SettingsData.DEFAULT_WORKOUT_TIME, settings.workoutTimeFor(WeekDay.FRIDAY))
    }
}
