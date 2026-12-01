package com.nathan.gymfoodapp.data.model

import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/**
 * RIR-adjusted Epley 1RM formula: weight * (1 + (reps + rir) / 30.0).
 * Factors in Reps in Reserve so sub-maximal sets reflect true estimated max.
 */
fun calculateRirAdjusted1RM(weightKg: Double, reps: Int, rir: Int = 0): Double {
    if (weightKg <= 0.0 || reps <= 0) return 0.0
    val effectiveReps = (reps + rir.coerceAtLeast(0)).coerceAtMost(36)
    return if (effectiveReps == 1) weightKg else weightKg * (1.0 + effectiveReps / 30.0)
}

@Serializable
data class ExerciseSet(
    val setNumber: Int,
    val reps: Int,
    val repsInReserve: Int = 1,
    val weightKg: Double? = null
)

@Serializable
data class LoggedExercise(
    val exerciseName: String,
    val weightKg: Double,
    val equipment: String = "Machine",
    val sets: List<ExerciseSet> = emptyList()
) {
    /** Effective weight for [set], falling back to the exercise-level [weightKg] for older logs. */
    fun setWeight(set: ExerciseSet): Double = set.weightKg ?: weightKg

    /** Highest weight lifted across any set in this exercise. */
    val maxWeightKg: Double
        get() = sets.maxOfOrNull { setWeight(it) } ?: weightKg

    /** Total volume (sum of weight * reps across all sets). */
    val totalVolume: Long
        get() = sets.sumOf { (setWeight(it) * it.reps).roundToLong() }

    /** Best RIR-adjusted estimated 1RM across all sets in this exercise. */
    val estimated1RM: Double
        get() = sets.maxOfOrNull { calculateRirAdjusted1RM(setWeight(it), it.reps, it.repsInReserve) } ?: 0.0

    /** True if sets use varying weights (e.g. pyramid or drop sets). */
    val hasPerSetWeightVariation: Boolean
        get() = sets.map { setWeight(it) }.distinct().size > 1
}

@Serializable
data class WorkoutSession(
    val id: String,
    val dateIso: String,
    val dayName: String,
    val durationMinutes: Int,
    val timeRange: String,
    val exercises: List<LoggedExercise> = emptyList()
) {
    val totalVolume: Long
        get() = exercises.sumOf { it.totalVolume }
}

/** All sessions logged on one calendar date, merged into a single training day. */
data class WorkoutDay(
    val dateIso: String,
    val dayName: String,
    val sessionIds: List<String>,
    val timeRange: String,
    val durationMinutes: Int,
    val exercises: List<LoggedExercise>
) {
    val totalSets: Int get() = exercises.sumOf { it.sets.size }
    val totalVolume: Long get() = exercises.sumOf { it.totalVolume }
}

/**
 * Combines duplicate (exerciseName + equipment) entries by concatenating their sets in order (1..N)
 * and keeping the highest weightKg, so merging two styles that were both logged in one session never
 * loses a set.
 */
fun List<LoggedExercise>.consolidateDuplicates(): List<LoggedExercise> {
    val consolidated = LinkedHashMap<String, LoggedExercise>()
    for (ex in this) {
        val key = "${ex.exerciseName.trim().lowercase()}|${ex.equipment.trim().lowercase()}"
        val existing = consolidated[key]
        consolidated[key] = if (existing == null) {
            ex
        } else {
            val combinedSets = (
                existing.sets.map { s -> s.copy(weightKg = existing.setWeight(s)) } +
                    ex.sets.map { s -> s.copy(weightKg = ex.setWeight(s)) }
                ).mapIndexed { index, set -> set.copy(setNumber = index + 1) }
            existing.copy(weightKg = maxOf(existing.maxWeightKg, ex.maxWeightKg), sets = combinedSets)
        }
    }
    return consolidated.values.toList()
}

/** Groups sessions by date (newest day first). Same exercise + equipment on a day is kept once (latest log wins). */
fun List<WorkoutSession>.groupByDay(): List<WorkoutDay> =
    groupBy { it.dateIso }
        .map { (date, sessions) ->
            // sessions are newest-logged first; iterate oldest first so later logs override earlier ones
            val merged = LinkedHashMap<String, LoggedExercise>()
            sessions.asReversed().forEach { s ->
                s.exercises.forEach { ex ->
                    val key = "${ex.exerciseName.lowercase()}|${ex.equipment.lowercase()}"
                    merged.remove(key)
                    merged[key] = ex
                }
            }
            WorkoutDay(
                dateIso = date,
                dayName = sessions.first().dayName,
                sessionIds = sessions.map { it.id },
                timeRange = sessions.first().timeRange,
                durationMinutes = sessions.maxOf { it.durationMinutes },
                exercises = merged.values.toList()
            )
        }
        .sortedByDescending { it.dateIso }

@Serializable
data class AvailableExercise(
    val id: String,
    val name: String,
    val defaultEquipment: String = "Machine",
    val equipmentOptions: List<String> = emptyList(),
    val bodyRegion: String = "",
    val categories: List<String> = emptyList()
) {
    /** Options shown in the UI: the custom list, or the generic fallback list if none are stored. */
    val effectiveEquipmentOptions: List<String>
        get() = equipmentOptions.ifEmpty { FALLBACK_EQUIPMENT }

    /** Effective default equipment (always valid within effectiveEquipmentOptions). */
    val resolvedDefaultEquipment: String
        get() = if (defaultEquipment.isNotBlank() && effectiveEquipmentOptions.any { it.equals(defaultEquipment, ignoreCase = true) }) {
            defaultEquipment
        } else {
            effectiveEquipmentOptions.firstOrNull() ?: "Machine"
        }

    val resolvedBodyRegion: MuscleBodyRegion
        get() = MuscleBodyRegion.fromNameOrExercise(bodyRegion, name)

    /** Top-level category tabs this muscle tile belongs to (e.g. ["Push"], or ["Push", "Upper"]). */
    val effectiveCategories: List<String>
        get() = categories.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            .ifEmpty { listOf(MuscleBodyRegion.resolveCategoryLabel(bodyRegion, name)) }

    fun belongsToCategory(categoryName: String): Boolean =
        categoryName.equals("All", ignoreCase = true) ||
            effectiveCategories.any { it.equals(categoryName.trim(), ignoreCase = true) }

    companion object {
        val FALLBACK_EQUIPMENT = listOf("Machine", "Free weights", "Cables", "Bodyweight")
    }
}

enum class MuscleBodyRegion(val label: String) {
    ALL("All"),
    PUSH("Push"),
    PULL("Pull"),
    ARMS("Arms"),
    LEGS("Legs"),
    CORE("Core");

    companion object {
        fun fromNameOrExercise(regionCode: String, exerciseName: String): MuscleBodyRegion =
            entries.firstOrNull {
                it != ALL && (it.name.equals(regionCode, ignoreCase = true) || it.label.equals(regionCode, ignoreCase = true))
            } ?: CanonicalMuscleGroups.findRegionForExerciseName(exerciseName)

        fun resolveCategoryLabel(regionOrCategory: String, exerciseName: String): String {
            val trimmed = regionOrCategory.trim()
            if (trimmed.isEmpty()) return fromNameOrExercise("", exerciseName).label
            return entries.firstOrNull {
                it != ALL && (it.name.equals(trimmed, ignoreCase = true) || it.label.equals(trimmed, ignoreCase = true))
            }?.label ?: trimmed
        }
    }
}

data class CanonicalMuscleSpec(
    val idKey: String,
    val name: String,
    val region: MuscleBodyRegion,
    val recommendedWeeklySets: IntRange,
    val defaultEquipment: String,
    val equipmentOptions: List<String>,
    val aliases: Set<String> = emptySet()
)

object CanonicalMuscleGroups {
    val ALL: List<CanonicalMuscleSpec> = listOf(
        // PUSH (Chest & Anterior/Lateral Shoulders)
        CanonicalMuscleSpec(
            idKey = "chest", name = "Chest", region = MuscleBodyRegion.PUSH, recommendedWeeklySets = 10..18,
            defaultEquipment = "Bench press",
            equipmentOptions = listOf("Bench press", "Incline dumbbell press", "Chest press machine", "Pec deck fly", "Cable crossover", "Incline Smith press", "Dips"),
            aliases = setOf("pectorals", "pecs", "upper chest", "lower chest", "benchpress", "bench press")
        ),
        CanonicalMuscleSpec(
            idKey = "front_delts", name = "Shoulders (Press / Front)", region = MuscleBodyRegion.PUSH, recommendedWeeklySets = 6..14,
            defaultEquipment = "Overhead press",
            equipmentOptions = listOf("Overhead press", "Dumbbell shoulder press", "Shoulder press machine", "Smith machine OHP", "Arnold press", "Cable front raise", "Lateral raises"),
            aliases = setOf("shoulders", "front delts", "anterior delts", "delts", "deltoids")
        ),
        CanonicalMuscleSpec(
            idKey = "side_delts", name = "Side Delts", region = MuscleBodyRegion.PUSH, recommendedWeeklySets = 10..20,
            defaultEquipment = "Dumbbell lateral raises",
            equipmentOptions = listOf("Dumbbell lateral raises", "Cable lateral raise", "Lateral raise machine", "Behind-the-back cable raise", "Wide-grip upright row"),
            aliases = setOf("lateral delts", "medial delts", "middle delts")
        ),
        // PULL (Back, Lats, Rear Delts, Traps)
        CanonicalMuscleSpec(
            idKey = "lats", name = "Lats", region = MuscleBodyRegion.PULL, recommendedWeeklySets = 10..18,
            defaultEquipment = "Wide grip lat pulldown",
            equipmentOptions = listOf("Wide grip lat pulldown", "Close grip V-bar pulldown", "Single-arm cable pulldown", "Pull-ups / Chin-ups", "Lat pullover machine", "Underhand pulldown", "Straight-arm cable pulldown"),
            aliases = setOf("lat pulldown", "latissimus", "pull-ups", "pulldown")
        ),
        CanonicalMuscleSpec(
            idKey = "upper_back", name = "Upper / Mid Back", region = MuscleBodyRegion.PULL, recommendedWeeklySets = 10..18,
            defaultEquipment = "Seated cable row",
            equipmentOptions = listOf("Seated cable row", "Chest-supported T-bar row", "Iso-lateral machine row", "Barbell bent-over row", "Single-arm dumbbell row", "Pendlay row"),
            aliases = setOf("upper back", "mid back", "back", "rhomboids", "rows")
        ),
        CanonicalMuscleSpec(
            idKey = "rear_delts", name = "Rear Delts", region = MuscleBodyRegion.PULL, recommendedWeeklySets = 8..16,
            defaultEquipment = "Reverse pec deck",
            equipmentOptions = listOf("Reverse pec deck", "Rope face pulls", "Rear delt cable fly", "Incline rear delt dumbbell fly", "High cable rear delt row"),
            aliases = setOf("posterior delts", "rear shoulders")
        ),
        CanonicalMuscleSpec(
            idKey = "traps", name = "Traps", region = MuscleBodyRegion.PULL, recommendedWeeklySets = 6..14,
            defaultEquipment = "Dumbbell shrugs",
            equipmentOptions = listOf("Dumbbell shrugs", "Barbell shrugs", "Smith machine shrugs", "Trap bar shrugs", "Kelso shrugs", "Cable shrugs"),
            aliases = setOf("trapezius", "shrugs", "upper traps")
        ),
        CanonicalMuscleSpec(
            idKey = "lower_back", name = "Lower Back", region = MuscleBodyRegion.PULL, recommendedWeeklySets = 4..10,
            defaultEquipment = "Back hyperextension",
            equipmentOptions = listOf("Back hyperextension", "Conventional deadlift", "Seated back extension machine", "Rack pulls", "Good mornings"),
            aliases = setOf("erectors", "spinal erectors", "deadlift")
        ),
        // ARMS (Biceps, Triceps, Forearms)
        CanonicalMuscleSpec(
            idKey = "biceps", name = "Biceps", region = MuscleBodyRegion.ARMS, recommendedWeeklySets = 8..16,
            defaultEquipment = "Barbell curl",
            equipmentOptions = listOf("Barbell curl", "Incline dumbbell curl", "Preacher curl machine", "Hammer curl", "Bayesian cable curl", "EZ-bar curl", "Spider curl"),
            aliases = setOf("bicep", "arms")
        ),
        CanonicalMuscleSpec(
            idKey = "triceps", name = "Triceps", region = MuscleBodyRegion.ARMS, recommendedWeeklySets = 8..16,
            defaultEquipment = "Cable pushdown",
            equipmentOptions = listOf("Cable pushdown", "Overhead cable extension", "Skull crushers", "Tricep dip machine", "Close-grip bench press", "Single-arm cable pushdown", "Dips"),
            aliases = setOf("tricep")
        ),
        CanonicalMuscleSpec(
            idKey = "forearms", name = "Forearms", region = MuscleBodyRegion.ARMS, recommendedWeeklySets = 4..12,
            defaultEquipment = "Barbell wrist curl",
            equipmentOptions = listOf("Barbell wrist curl", "Reverse EZ-bar curl", "Behind-the-back wrist curl", "Cable wrist curl", "Farmer's walk", "Dead hang"),
            aliases = setOf("brachioradialis", "grip", "wrists")
        ),
        // LEGS (Quads, Hamstrings, Glutes, Adductors, Calves)
        CanonicalMuscleSpec(
            idKey = "quads", name = "Quads", region = MuscleBodyRegion.LEGS, recommendedWeeklySets = 8..16,
            defaultEquipment = "Hack squat machine",
            equipmentOptions = listOf("Hack squat machine", "Barbell back squat", "Leg press", "Leg extension machine", "Bulgarian split squat", "Pendulum squat", "Smith machine squat"),
            aliases = setOf("quadriceps", "legs", "squats")
        ),
        CanonicalMuscleSpec(
            idKey = "hamstrings", name = "Hamstrings", region = MuscleBodyRegion.LEGS, recommendedWeeklySets = 8..14,
            defaultEquipment = "Seated leg curl",
            equipmentOptions = listOf("Seated leg curl", "Lying leg curl", "Romanian deadlift (RDL)", "Stiff-leg deadlift", "Standing single-leg curl", "Nordic hamstring curl"),
            aliases = setOf("hams", "leg curl")
        ),
        CanonicalMuscleSpec(
            idKey = "glutes", name = "Glutes", region = MuscleBodyRegion.LEGS, recommendedWeeklySets = 6..14,
            defaultEquipment = "Barbell hip thrust",
            equipmentOptions = listOf("Barbell hip thrust", "Hip thrust machine", "Glute kickback machine", "Hip abductor machine", "Cable pull-through", "Walking lunges"),
            aliases = setOf("gluteus", "hip thrust", "abductors")
        ),
        CanonicalMuscleSpec(
            idKey = "adductors", name = "Adductors", region = MuscleBodyRegion.LEGS, recommendedWeeklySets = 4..10,
            defaultEquipment = "Seated hip adductor machine",
            equipmentOptions = listOf("Seated hip adductor machine", "Cable hip adduction", "Sumo squat", "Copenhagen plank"),
            aliases = setOf("inner thigh", "groin")
        ),
        CanonicalMuscleSpec(
            idKey = "calves", name = "Calves", region = MuscleBodyRegion.LEGS, recommendedWeeklySets = 8..16,
            defaultEquipment = "Standing calf raise machine",
            equipmentOptions = listOf("Standing calf raise machine", "Seated calf raise", "Leg press calf press", "Smith machine calf raise", "Donkey calf raise"),
            aliases = setOf("calf", "gastrocnemius", "soleus")
        ),
        // CORE (Abs & Obliques)
        CanonicalMuscleSpec(
            idKey = "abs", name = "Abs / Core", region = MuscleBodyRegion.CORE, recommendedWeeklySets = 6..14,
            defaultEquipment = "Cable crunch",
            equipmentOptions = listOf("Cable crunch", "Ab crunch machine", "Hanging leg raises", "Captain's chair knee raise", "Ab wheel rollout", "Rotary torso / Oblique machine", "Plank"),
            aliases = setOf("abs", "core", "abdominals", "obliques")
        )
    )

    private val byIdKey: Map<String, CanonicalMuscleSpec> = ALL.associateBy { it.idKey }

    private val byExactNameOrAlias: Map<String, CanonicalMuscleSpec> = buildMap {
        for (spec in ALL) {
            put(spec.idKey.lowercase(), spec)
            put(spec.name.lowercase(), spec)
            for (alias in spec.aliases) put(alias.lowercase(), spec)
        }
    }

    fun findSpecForExercise(exerciseName: String, equipment: String = ""): CanonicalMuscleSpec? {
        val normName = exerciseName.trim().lowercase()
        val normEquip = equipment.trim().lowercase()

        // Special smart disambiguation for legacy "Shoulders" and "Arms"
        if (normName == "shoulders") {
            return when {
                normEquip.contains("lateral") || normEquip.contains("side") -> byIdKey.getValue("side_delts")
                normEquip.contains("face") || normEquip.contains("rear") || normEquip.contains("reverse") -> byIdKey.getValue("rear_delts")
                else -> byIdKey.getValue("front_delts")
            }
        }
        if (normName == "arms") {
            return when {
                normEquip.contains("tricep") || normEquip.contains("dip") || normEquip.contains("pushdown") || normEquip.contains("extension") ->
                    byIdKey.getValue("triceps")
                normEquip.contains("wrist") || normEquip.contains("forearm") ->
                    byIdKey.getValue("forearms")
                else -> byIdKey.getValue("biceps")
            }
        }

        // O(1) exact name, idKey, or alias match
        byExactNameOrAlias[normName]?.let { return it }

        // Substring fallback
        return ALL.firstOrNull { spec ->
            normName.contains(spec.idKey.replace('_', ' ')) ||
                spec.aliases.any { alias -> normName.contains(alias) }
        }
    }

    fun findRegionForExerciseName(exerciseName: String): MuscleBodyRegion =
        findSpecForExercise(exerciseName)?.region ?: MuscleBodyRegion.PUSH
}

data class ExercisePrAchievement(
    val exerciseName: String,
    val equipment: String,
    val newMaxWeightKg: Double,
    val prevMaxWeightKg: Double,
    val newEst1RM: Double,
    val prevEst1RM: Double
) {
    val isWeightPr: Boolean get() = newMaxWeightKg > prevMaxWeightKg && newMaxWeightKg > 0.0
    val is1RmPr: Boolean get() = newEst1RM > prevEst1RM + 0.05 && newEst1RM > 0.0
}

data class WorkoutSessionRecap(
    val dateIso: String,
    val dayName: String,
    val timeRange: String,
    val durationMinutes: Int,
    val exercises: List<LoggedExercise>,
    val totalVolumeKg: Long,
    val previousSessionVolumeKg: Long?,
    val totalSets: Int,
    val totalReps: Int,
    val prAchievements: List<ExercisePrAchievement>,
    val muscleGroupSetCounts: List<Pair<String, Int>>
) {
    val volumeDeltaKg: Long?
        get() = previousSessionVolumeKg?.let { totalVolumeKg - it }
}

fun buildWorkoutSessionRecap(
    dateIso: String,
    dayName: String,
    timeRange: String,
    durationMinutes: Int,
    exercises: List<LoggedExercise>,
    historicalWorkouts: List<WorkoutSession>,
    excludeSessionIds: Set<String> = emptySet()
): WorkoutSessionRecap {
    val pastSessions = historicalWorkouts
        .filter { it.id !in excludeSessionIds && it.dateIso != dateIso && it.exercises.isNotEmpty() }
        .sortedByDescending { it.dateIso }

    val previousVolume = pastSessions.firstOrNull()?.totalVolume
    val totalVol = exercises.sumOf { it.totalVolume }
    val totalSets = exercises.sumOf { it.sets.size }
    val totalReps = exercises.sumOf { ex -> ex.sets.sumOf { it.reps } }

    val prs = exercises.mapNotNull { logged ->
        val pastMatches = pastSessions.flatMap { s ->
            s.exercises.filter {
                it.exerciseName.equals(logged.exerciseName, ignoreCase = true) &&
                    it.equipment.equals(logged.equipment, ignoreCase = true)
            }
        }
        val prevMaxW = pastMatches.maxOfOrNull { it.maxWeightKg } ?: 0.0
        val prevBest1RM = pastMatches.maxOfOrNull { it.estimated1RM } ?: 0.0
        val curMaxW = logged.maxWeightKg
        val cur1RM = logged.estimated1RM

        if (curMaxW > 0.0 && (curMaxW > prevMaxW || cur1RM > prevBest1RM + 0.05)) {
            ExercisePrAchievement(
                exerciseName = logged.exerciseName,
                equipment = logged.equipment,
                newMaxWeightKg = curMaxW,
                prevMaxWeightKg = prevMaxW,
                newEst1RM = cur1RM,
                prevEst1RM = prevBest1RM
            )
        } else null
    }

    val muscleCounts = LinkedHashMap<String, Int>()
    exercises.forEach { ex ->
        val canonicalName = CanonicalMuscleGroups.findSpecForExercise(ex.exerciseName, ex.equipment)?.name ?: ex.exerciseName
        muscleCounts[canonicalName] = (muscleCounts[canonicalName] ?: 0) + ex.sets.size
    }

    return WorkoutSessionRecap(
        dateIso = dateIso,
        dayName = dayName,
        timeRange = timeRange,
        durationMinutes = durationMinutes,
        exercises = exercises,
        totalVolumeKg = totalVol,
        previousSessionVolumeKg = previousVolume,
        totalSets = totalSets,
        totalReps = totalReps,
        prAchievements = prs,
        muscleGroupSetCounts = muscleCounts.entries.map { it.key to it.value }.sortedByDescending { it.second }
    )
}

@Serializable
data class ActiveWorkoutDraft(
    val dateIso: String,
    val timeRange: String,
    val exercises: List<LoggedExercise> = emptyList(),
    /** Exercise whose sets were being entered (not yet confirmed) - survives process death. */
    val inProgress: LoggedExercise? = null
)
