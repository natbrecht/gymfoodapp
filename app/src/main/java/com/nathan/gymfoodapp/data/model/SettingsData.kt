package com.nathan.gymfoodapp.data.model

import java.time.DayOfWeek
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
enum class WeekDay(val shortLabel: String, val fullName: String) {
    MONDAY("M", "Monday"),
    TUESDAY("T", "Tuesday"),
    WEDNESDAY("W", "Wednesday"),
    THURSDAY("T", "Thursday"),
    FRIDAY("F", "Friday"),
    SATURDAY("S", "Saturday"),
    SUNDAY("S", "Sunday");

    companion object {
        fun fromDayOfWeek(dayOfWeek: DayOfWeek): WeekDay = valueOf(dayOfWeek.name)
    }
}

fun DayOfWeek.toWeekDay(): WeekDay = WeekDay.fromDayOfWeek(this)

@Serializable
enum class HomeWidgetType(
    val title: String,
    val description: String,
    val icon: String,
    val defaultEnabled: Boolean
) {
    DAILY_GLANCE("Today's Gym & Nutrition Glance", "Time-aware gym slot status and daily calories/protein progress", "⚡", true),
    WEEKLY_CONSISTENCY("Weekly Consistency (Gym, Protein & Calories)", "Unified 7-day consistency tracker for workouts, protein goal, and calorie target", "🔥", true),
    SUPPLEMENTS("Daily Supplements", "Quick-tap supplement dose checkers", "💊", true),
    CHARTS_SHORTCUT("Charts, Milestones & PRs Banner", "Quick overview of lifetime volume and shortcut to Charts tab", "📈", true),
    BODYWEIGHT_LOGGER("Morning Bodyweight Logger", "Opt-in quick weight stepper (-0.5 / +0.1 kg) with 7-day trend delta", "⚖️", false),
    MUSCLE_RECOVERY("Muscle Freshness & Recovery", "Opt-in tracker showing days since each exercise/muscle group was last trained", "💪", false),
    PR_HUNTER("Next Session PR Targets", "Opt-in card calculating exact weight × reps needed to beat your PRs", "🎯", false),
    VOLUME_PULSE("7-Day Volume & Tonnage Pulse", "Opt-in comparison of this week's lifted tonnage vs. last week", "🏋️", false);
}

/** Ignores retired widget enum names (e.g. MACRO_BREAKDOWN, HYDRATION_TRACKER) when reading saved settings JSON. */
internal object HomeWidgetOrderSerializer : KSerializer<List<HomeWidgetType>> {
    private val delegate = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<HomeWidgetType>) {
        delegate.serialize(encoder, value.map { it.name })
    }

    override fun deserialize(decoder: Decoder): List<HomeWidgetType> {
        return delegate.deserialize(decoder).mapNotNull { name ->
            runCatching { HomeWidgetType.valueOf(name) }.getOrNull()
        }
    }
}

internal object HomeWidgetSetSerializer : KSerializer<Set<HomeWidgetType>> {
    private val delegate = SetSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Set<HomeWidgetType>) {
        delegate.serialize(encoder, value.map { it.name }.toSet())
    }

    override fun deserialize(decoder: Decoder): Set<HomeWidgetType> {
        return delegate.deserialize(decoder).mapNotNullTo(linkedSetOf()) { name ->
            runCatching { HomeWidgetType.valueOf(name) }.getOrNull()
        }
    }
}

@Serializable
data class RoutineExerciseItem(
    val exerciseName: String,
    val equipment: String = ""
)

@Serializable
data class WorkoutRoutineTemplate(
    val id: String,
    val name: String,
    val exercises: List<RoutineExerciseItem> = emptyList()
)

@Serializable
data class SettingsData(
    val userName: String = "",
    val workoutDays: Set<WeekDay> = setOf(WeekDay.MONDAY, WeekDay.WEDNESDAY, WeekDay.FRIDAY),
    val workoutTimes: Map<String, String> = mapOf(
        WeekDay.MONDAY.name to DEFAULT_WORKOUT_TIME,
        WeekDay.WEDNESDAY.name to DEFAULT_WORKOUT_TIME,
        WeekDay.FRIDAY.name to DEFAULT_WORKOUT_TIME
    ),
    val calorieGoal: Int = 2400,
    val calorieMaxThreshold: Int = 2700,
    val proteinGoal: Int = 145,
    val rememberLastPage: Boolean = true,
    val lastScreen: String = "home",
    val minReps: Int = 6,
    val maxReps: Int = 11,
    val minRir: Int = 1,
    val maxRir: Int = 4,
    val hapticsEnabled: Boolean = true,
    val supplements: List<Supplement> = emptyList(),
    @Serializable(with = HomeWidgetOrderSerializer::class)
    val homeWidgetOrder: List<HomeWidgetType> = HomeWidgetType.entries.toList(),
    @Serializable(with = HomeWidgetSetSerializer::class)
    val enabledHomeWidgets: Set<HomeWidgetType> = HomeWidgetType.entries.filter { it.defaultEnabled }.toSet(),
    val trackingStartDateIso: String? = null,
    val ignoredGymDates: Set<String> = emptySet(),
    val excludedSessionDates: Set<String> = emptySet(),
    val restTimerDefaultSeconds: Int = 90,
    val gymRemindersEnabled: Boolean = false,
    val gymReminderMinutesBefore: Int = 30,
    val nutritionReminderEnabled: Boolean = false,
    val nutritionReminderHour: Int = 20,
    val restTimerNotificationsEnabled: Boolean = true,
    val workoutTemplates: List<WorkoutRoutineTemplate> = emptyList(),
    val portionMultipliers: List<Double> = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0),
    val workoutCategories: List<String> = listOf("Push", "Pull", "Arms", "Legs", "Core")
) {
    fun sanitized(): SettingsData {
        val reps = minReps.coerceIn(1, 100)
        val rir = minRir.coerceIn(0, 20)
        val multipliers = portionMultipliers.filter { it.isFinite() && it > 0.0 && it <= 20.0 }
        return copy(
            userName = userName.take(100),
            calorieGoal = calorieGoal.coerceIn(0, 20_000),
            calorieMaxThreshold = calorieMaxThreshold.coerceIn(0, 30_000),
            proteinGoal = proteinGoal.coerceIn(0, 1_000),
            minReps = reps,
            maxReps = maxReps.coerceIn(reps, 200),
            minRir = rir,
            maxRir = maxRir.coerceIn(rir, 20),
            restTimerDefaultSeconds = restTimerDefaultSeconds.coerceIn(5, 3_600),
            gymReminderMinutesBefore = gymReminderMinutesBefore.coerceIn(0, 1_440),
            nutritionReminderHour = nutritionReminderHour.coerceIn(0, 23),
            portionMultipliers = multipliers.ifEmpty { listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0) }
        )
    }

    val effectiveCalorieMax: Int
        get() = calorieMaxThreshold.coerceAtLeast(calorieGoal)

    /** Scheduled "HH:mm-HH:mm" slot for [day], falling back to [DEFAULT_WORKOUT_TIME] when none is stored. */
    fun workoutTimeFor(day: WeekDay): String = workoutTimes[day.name] ?: DEFAULT_WORKOUT_TIME

    val effectiveWidgetOrder: List<HomeWidgetType>
        get() = homeWidgetOrder + HomeWidgetType.entries.filter { it !in homeWidgetOrder }

    fun isDateWithinTrackingWindow(dateIso: String): Boolean =
        trackingStartDateIso == null || dateIso >= trackingStartDateIso

    fun doesWorkoutSessionCount(dateIso: String): Boolean =
        isDateWithinTrackingWindow(dateIso) && dateIso !in excludedSessionDates

    companion object {
        /** Used wherever a workout day has no stored time (previously four different fallbacks). */
        const val DEFAULT_WORKOUT_TIME = "18:00-19:00"
    }
}
