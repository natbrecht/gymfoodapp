package com.nathan.gymfoodapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatNumber
import com.nathan.gymfoodapp.ui.util.shortDateLabel
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class ChartCategory(val label: String) {
    EXERCISES("Lifts"),
    WORKOUTS("Sessions"),
    NUTRITION("Fuel"),
    BODYWEIGHT("Weight")
}

enum class ChartTimeRange(val label: String, val days: Long?) {
    DAYS_7("7D", 7L),
    DAYS_30("30D", 30L),
    DAYS_90("90D", 90L),
    ALL("ALL", null)
}

enum class ExerciseMetric(val label: String, val unit: String) {
    MAX_WEIGHT("Max Weight", "kg"),
    EST_1RM("Est. 1RM", "kg"),
    VOLUME("Volume", "kg"),
    TOTAL_REPS("Total Reps", "reps")
}

enum class WorkoutMetric(val label: String, val unit: String) {
    VOLUME("Session Volume", "kg"),
    SETS("Total Sets", "sets"),
    DURATION("Duration", "min")
}

enum class NutritionMetric(val label: String, val unit: String) {
    CALORIES("Calories", "kcal"),
    PROTEIN("Protein", "g")
}

data class ChartDataPoint(
    val dateIso: String,
    val label: String,
    val value: Double,
    val subtitle: String = ""
)

data class ExercisePRRecord(
    val exerciseName: String,
    val equipment: String,
    val best1RM: Double,
    val maxWeight: Double,
    val bestVolume: Long,
    val dateIso: String
)

data class GymConsistencySummary(
    val attendedScheduled: Int,
    val missedScheduled: Int,
    val bonusSessions: Int,
    val attendanceRatePercent: Int,
    val currentStreak: Int,
    val missedDates: List<LocalDate>,
    val last14DaysStatus: List<Pair<LocalDate, DayGymStatus>>
)

enum class DayGymStatus {
    ATTENDED,
    MISSED,
    EXCUSED,
    REST_LOGGED,
    REST,
    UPCOMING_TODAY
}

data class MilestoneItem(
    val title: String,
    val subtitle: String,
    val current: Long,
    val target: Long,
    val unit: String,
    val icon: String
) {
    val achieved: Boolean get() = current >= target
    val progress: Float get() = if (target <= 0L) 1f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

private fun milestoneIconVector(title: String): ImageVector = when {
    title.contains("First", true) -> Icons.Rounded.Bolt
    title.contains("Dedicated", true) -> Icons.Rounded.FitnessCenter
    title.contains("Centurion", true) -> Icons.Rounded.WorkspacePremium
    title.contains("50-Ton", true) -> Icons.Rounded.LocalFireDepartment
    title.contains("250-Ton", true) -> Icons.Rounded.EmojiEvents
    title.contains("1,000,000", true) -> Icons.Rounded.Diamond
    title.contains("Volume", true) -> Icons.Rounded.Layers
    title.contains("Protein", true) -> Icons.Rounded.Restaurant
    else -> Icons.Rounded.Whatshot
}

@Composable
fun AnalyticsScreen(
    settings: SettingsData,
    workouts: List<WorkoutSession>,
    nutritionDays: List<NutritionDayLog>,
    bodyweightLogs: List<BodyweightEntry>,
    availableExercises: List<AvailableExercise>,
    onAddEquipmentOption: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onRemoveEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onSetDefaultEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onRenameEquipmentOption: (String, String, String) -> Unit = { _, _, _ -> },
    onMoveOrMergeMachine: (sourceMuscle: String, sourceMachine: String, targetMuscle: String, targetMachine: String, onDone: (Int) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onMergeEntireCategory: (sourceMuscle: String, targetMuscle: String, deleteSource: Boolean, onDone: (Int) -> Unit) -> Unit = { _, _, _, _ -> },
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit = {},
    onNavigateBack: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(ChartCategory.EXERCISES) }
    var selectedTimeRange by remember { mutableStateOf(ChartTimeRange.ALL) }
    var customizingMuscleName by remember { mutableStateOf<String?>(null) }

    val allWorkoutDays = remember(workouts) { workouts.groupByDay() }

    val activeWorkoutDays = remember(allWorkoutDays, settings.trackingStartDateIso, settings.excludedSessionDates) {
        allWorkoutDays.filter { day -> settings.doesWorkoutSessionCount(day.dateIso) }
    }

    val activeNutritionDays = remember(nutritionDays, settings.trackingStartDateIso) {
        nutritionDays.filter { day -> settings.isDateWithinTrackingWindow(day.dateIso) }
    }

    val activeBodyweightLogs = remember(bodyweightLogs, settings.trackingStartDateIso) {
        bodyweightLogs.filter { entry -> settings.isDateWithinTrackingWindow(entry.dateIso) }
    }

    val allExerciseNames = remember(activeWorkoutDays, availableExercises) {
        val loggedNames = activeWorkoutDays.flatMap { s -> s.exercises.map { it.exerciseName } }.distinct()
        val menuNames = availableExercises.map { it.name }
        (loggedNames + menuNames).distinctBy { it.lowercase() }
    }

    var exerciseChoice by remember { mutableStateOf<String?>(null) }
    var styleChoice by remember { mutableStateOf<String?>(null) }
    fun selectExercise(name: String, style: String? = null) {
        exerciseChoice = name
        styleChoice = style
    }

    val selectedExerciseName = exerciseChoice ?: allExerciseNames.firstOrNull() ?: "Chest"

    val equipmentStylesForExercise = remember(activeWorkoutDays, availableExercises, selectedExerciseName) {
        val loggedStyles = activeWorkoutDays.flatMap { s ->
            s.exercises.filter { it.exerciseName.equals(selectedExerciseName, ignoreCase = true) }
                .map { it.equipment }
        }.distinctBy { it.lowercase() }

        val configuredStyles = availableExercises
            .find { it.name.equals(selectedExerciseName, ignoreCase = true) }
            ?.effectiveEquipmentOptions
            ?: emptyList()

        val combined = (loggedStyles + configuredStyles).distinctBy { it.lowercase() }
        if (combined.isEmpty()) listOf("All Styles") else combined + "All Styles"
    }

    val selectedEquipmentStyle = styleChoice
        ?.let { choice -> equipmentStylesForExercise.firstOrNull { it.equals(choice, ignoreCase = true) } }
        ?: equipmentStylesForExercise.firstOrNull()
        ?: "All Styles"

    var selectedExerciseMetric by remember { mutableStateOf(ExerciseMetric.MAX_WEIGHT) }
    var selectedWorkoutMetric by remember { mutableStateOf(WorkoutMetric.VOLUME) }
    var selectedNutritionMetric by remember { mutableStateOf(NutritionMetric.PROTEIN) }
    var consistencyWindowAllTime by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val cutoffIso = remember(selectedTimeRange, today) {
        selectedTimeRange.days?.let { today.minusDays(it - 1).toString() }
    }

    val (chartPoints, chartUnit, goalValue) = remember(
        selectedCategory,
        cutoffIso,
        selectedExerciseName,
        selectedEquipmentStyle,
        selectedExerciseMetric,
        selectedWorkoutMetric,
        selectedNutritionMetric,
        activeWorkoutDays,
        activeNutritionDays,
        activeBodyweightLogs,
        settings
    ) {
        when (selectedCategory) {
            ChartCategory.EXERCISES -> {
                val pts = activeWorkoutDays
                    .filter { cutoffIso == null || it.dateIso >= cutoffIso }
                    .sortedBy { it.dateIso }
                    .mapNotNull { day ->
                        val matching = day.exercises.filter { ex ->
                            ex.exerciseName.equals(selectedExerciseName, ignoreCase = true) &&
                                (selectedEquipmentStyle == "All Styles" || ex.equipment.equals(selectedEquipmentStyle, ignoreCase = true))
                        }
                        if (matching.isEmpty()) return@mapNotNull null
                        val value = when (selectedExerciseMetric) {
                            ExerciseMetric.EST_1RM -> matching.maxOf { it.estimated1RM }
                            ExerciseMetric.MAX_WEIGHT -> matching.maxOf { it.maxWeightKg }
                            ExerciseMetric.VOLUME -> matching.sumOf { it.totalVolume }.toDouble()
                            ExerciseMetric.TOTAL_REPS -> matching.sumOf { ex -> ex.sets.sumOf { it.reps } }.toDouble()
                        }
                        val bestEx = matching.maxByOrNull { it.estimated1RM } ?: matching.first()
                        val wStr = formatNumber(bestEx.maxWeightKg)
                        val repsStr = bestEx.sets.joinToString("/") { it.reps.toString() }
                        ChartDataPoint(
                            dateIso = day.dateIso,
                            label = shortDateLabel(day.dateIso),
                            value = value,
                            subtitle = "${bestEx.equipment} · ${wStr}kg ($repsStr)"
                        )
                    }
                Triple(pts, selectedExerciseMetric.unit, null as Double?)
            }

            ChartCategory.WORKOUTS -> {
                val pts = activeWorkoutDays
                    .filter { cutoffIso == null || it.dateIso >= cutoffIso }
                    .sortedBy { it.dateIso }
                    .map { day ->
                        val value = when (selectedWorkoutMetric) {
                            WorkoutMetric.VOLUME -> day.totalVolume.toDouble()
                            WorkoutMetric.SETS -> day.totalSets.toDouble()
                            WorkoutMetric.DURATION -> day.durationMinutes.toDouble()
                        }
                        ChartDataPoint(
                            dateIso = day.dateIso,
                            label = shortDateLabel(day.dateIso),
                            value = value,
                            subtitle = "${day.exercises.size} lifts · ${day.totalSets} sets"
                        )
                    }
                Triple(pts, selectedWorkoutMetric.unit, null as Double?)
            }

            ChartCategory.NUTRITION -> {
                val pts = activeNutritionDays
                    .filter { cutoffIso == null || it.dateIso >= cutoffIso }
                    .sortedBy { it.dateIso }
                    .map { day ->
                        val value = when (selectedNutritionMetric) {
                            NutritionMetric.CALORIES -> day.totalCalories.toDouble()
                            NutritionMetric.PROTEIN -> day.totalProtein.toDouble()
                        }
                        ChartDataPoint(
                            dateIso = day.dateIso,
                            label = shortDateLabel(day.dateIso),
                            value = value,
                            subtitle = "${day.totalCalories} kcal · ${day.totalProtein}g P"
                        )
                    }
                val goal = when (selectedNutritionMetric) {
                    NutritionMetric.CALORIES -> settings.calorieGoal.toDouble()
                    NutritionMetric.PROTEIN -> settings.proteinGoal.toDouble()
                }
                Triple(pts, selectedNutritionMetric.unit, goal)
            }

            ChartCategory.BODYWEIGHT -> {
                val pts = activeBodyweightLogs
                    .filter { cutoffIso == null || it.dateIso >= cutoffIso }
                    .sortedBy { it.dateIso }
                    .map { entry ->
                        ChartDataPoint(
                            dateIso = entry.dateIso,
                            label = shortDateLabel(entry.dateIso),
                            value = entry.weightKg,
                            subtitle = "Morning Bodyweight"
                        )
                    }
                Triple(pts, "kg", null as Double?)
            }
        }
    }

    val consistencySummary = remember(
        activeWorkoutDays,
        settings.workoutDays,
        settings.trackingStartDateIso,
        settings.ignoredGymDates,
        consistencyWindowAllTime,
        today
    ) {
        calculateGymConsistency(
            workoutDays = activeWorkoutDays,
            scheduledWeekDays = settings.workoutDays,
            allTime = consistencyWindowAllTime,
            trackingStartDateIso = settings.trackingStartDateIso,
            ignoredGymDates = settings.ignoredGymDates,
            today = today
        )
    }

    val milestones = remember(activeWorkoutDays, activeNutritionDays, settings, consistencySummary) {
        buildMilestones(activeWorkoutDays, activeNutritionDays, settings, consistencySummary)
    }

    val prRecords = remember(activeWorkoutDays) {
        computeExercisePRs(activeWorkoutDays)
    }

    ObsidianBackdrop(modifier = modifier.statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ObsidianScreenHeader(
                eyebrow = "PERFORMANCE VAULT",
                title = "Analytics"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = 116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            ) {
                item(key = "cat_selector", contentType = "selector") {
                    ObsidianSegmentedBar(
                        items = ChartCategory.entries,
                        selected = selectedCategory,
                        labelOf = { it.label },
                        onSelect = { selectedCategory = it },
                        haptics = haptics,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item(key = "interactive_chart", contentType = "chart") {
                    InteractiveChartCard(
                        category = selectedCategory,
                        timeRange = selectedTimeRange,
                        onTimeRangeChange = {
                            haptics?.subtleClick()
                            selectedTimeRange = it
                        },
                        allExerciseNames = allExerciseNames,
                        selectedExerciseName = selectedExerciseName,
                        onSelectExerciseName = {
                            haptics?.subtleClick()
                            selectExercise(it)
                        },
                        equipmentStyles = equipmentStylesForExercise,
                        selectedEquipmentStyle = selectedEquipmentStyle,
                        onSelectEquipmentStyle = {
                            haptics?.subtleClick()
                            styleChoice = it
                        },
                        selectedExerciseMetric = selectedExerciseMetric,
                        onSelectExerciseMetric = {
                            haptics?.subtleClick()
                            selectedExerciseMetric = it
                        },
                        selectedWorkoutMetric = selectedWorkoutMetric,
                        onSelectWorkoutMetric = {
                            haptics?.subtleClick()
                            selectedWorkoutMetric = it
                        },
                        selectedNutritionMetric = selectedNutritionMetric,
                        onSelectNutritionMetric = {
                            haptics?.subtleClick()
                            selectedNutritionMetric = it
                        },
                        points = chartPoints,
                        unit = chartUnit,
                        goalValue = goalValue,
                        maxThresholdValue = if (selectedCategory == ChartCategory.NUTRITION && selectedNutritionMetric == NutritionMetric.CALORIES) {
                            settings.effectiveCalorieMax.toDouble()
                        } else null,
                        onManageMuscleStyles = {
                            haptics?.subtleClick()
                            customizingMuscleName = selectedExerciseName
                        },
                        haptics = haptics
                    )
                }

                item(key = "muscle_heatmap", contentType = "heatmap") {
                    AnatomicalMuscleHeatmapCard(
                        activeWorkoutDays = activeWorkoutDays,
                        availableExercises = availableExercises,
                        onSelectMuscleForChart = { muscleName ->
                            haptics?.subtleClick()
                            selectedCategory = ChartCategory.EXERCISES
                            selectExercise(muscleName)
                        },
                        onCustomizeMuscleMachines = { muscleName ->
                            haptics?.subtleClick()
                            customizingMuscleName = muscleName
                        },
                        haptics = haptics
                    )
                }

                item(key = "gym_attendance", contentType = "attendance") {
                    MissedGymTrackerCard(
                        summary = consistencySummary,
                        allWorkoutDays = allWorkoutDays,
                        settings = settings,
                        allTime = consistencyWindowAllTime,
                        onToggleWindow = {
                            haptics?.subtleClick()
                            consistencyWindowAllTime = !consistencyWindowAllTime
                        },
                        onUpdateSettings = onUpdateSettings,
                        haptics = haptics
                    )
                }

                // Milestones & Trophies (lazy per-item rows so scrolling stays 120Hz)
                item(key = "milestones_header", contentType = "section_header") {
                    val unlockedCount = remember(milestones) { milestones.count { it.achieved } }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ObsidianEyebrow(text = "Milestones & Trophies", icon = Icons.Rounded.EmojiEvents)
                        ObsidianPillBadge(
                            text = "$unlockedCount / ${milestones.size} Unlocked",
                            containerColor = GoldAura,
                            borderColor = GoldLuminous.copy(alpha = 0.45f),
                            contentColor = InkGold
                        )
                    }
                }

                items(
                    items = milestones,
                    key = { "ms_${it.title}" },
                    contentType = { "milestone_row" }
                ) { m ->
                    MilestoneItemRow(m = m)
                }

                if (prRecords.isNotEmpty()) {
                    item(key = "prs_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ObsidianEyebrow(text = "All-Time Personal Records", icon = Icons.Rounded.EmojiEvents)
                            Text("Tap to chart", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkMuted)
                        }
                    }

                    items(
                        items = prRecords,
                        key = { "pr_${it.exerciseName}_${it.equipment}" },
                        contentType = { "pr_row" }
                    ) { pr ->
                        PersonalRecordItemRow(
                            pr = pr,
                            onSelectForChart = {
                                haptics?.subtleClick()
                                selectedCategory = ChartCategory.EXERCISES
                                selectExercise(pr.exerciseName, pr.equipment)
                            }
                        )
                    }
                }
            }
        }
    }

    customizingMuscleName?.let { targetMuscleName ->
        val matchedSpec = CanonicalMuscleGroups.findSpecForExercise(targetMuscleName)
        val currentExercise = availableExercises.find {
            it.name.equals(targetMuscleName, ignoreCase = true)
        } ?: AvailableExercise(
            id = targetMuscleName.lowercase(),
            name = targetMuscleName,
            defaultEquipment = matchedSpec?.defaultEquipment ?: "Standard",
            equipmentOptions = matchedSpec?.equipmentOptions ?: listOf("Standard")
        )
        CustomizeMuscleMachinesDialog(
            exercise = currentExercise,
            onDismiss = { customizingMuscleName = null },
            onSelectAndLogWithMachine = { chosenEquip ->
                customizingMuscleName = null
                selectedCategory = ChartCategory.EXERCISES
                selectExercise(currentExercise.name, chosenEquip)
            },
            onAddMachine = { newEquip, makeDef ->
                onAddEquipmentOption(currentExercise.name, newEquip, makeDef)
            },
            onRemoveMachine = { remEquip ->
                onRemoveEquipmentOption(currentExercise.name, remEquip)
            },
            onSetDefaultMachine = { defEquip ->
                onSetDefaultEquipmentOption(currentExercise.name, defEquip)
            },
            onRenameMachine = { oldEquip, newEquip ->
                onRenameEquipmentOption(currentExercise.name, oldEquip, newEquip)
                if (selectedEquipmentStyle.equals(oldEquip, ignoreCase = true)) {
                    styleChoice = newEquip.trim()
                }
            },
            allExercises = availableExercises,
            historicalWorkouts = workouts,
            onMoveOrMergeMachine = { srcEquip, targetMuscle, targetEquip, onDone ->
                onMoveOrMergeMachine(currentExercise.name, srcEquip, targetMuscle, targetEquip) { cnt ->
                    onDone(cnt)
                    selectExercise(targetMuscle, targetEquip)
                }
            },
            onMergeEntireCategory = { targetMuscle, deleteSource, onDone ->
                onMergeEntireCategory(currentExercise.name, targetMuscle, deleteSource) { cnt ->
                    onDone(cnt)
                    selectExercise(targetMuscle)
                    if (deleteSource) customizingMuscleName = null
                }
            },
            haptics = haptics
        )
    }
}

@Composable
private fun InteractiveChartCard(
    category: ChartCategory,
    timeRange: ChartTimeRange,
    onTimeRangeChange: (ChartTimeRange) -> Unit,
    allExerciseNames: List<String>,
    selectedExerciseName: String,
    onSelectExerciseName: (String) -> Unit,
    equipmentStyles: List<String>,
    selectedEquipmentStyle: String,
    onSelectEquipmentStyle: (String) -> Unit,
    selectedExerciseMetric: ExerciseMetric,
    onSelectExerciseMetric: (ExerciseMetric) -> Unit,
    selectedWorkoutMetric: WorkoutMetric,
    onSelectWorkoutMetric: (WorkoutMetric) -> Unit,
    selectedNutritionMetric: NutritionMetric,
    onSelectNutritionMetric: (NutritionMetric) -> Unit,
    points: List<ChartDataPoint>,
    unit: String,
    goalValue: Double?,
    maxThresholdValue: Double? = null,
    onManageMuscleStyles: () -> Unit = {},
    haptics: HapticsHelper?
) {
    var selectedPointIndex by remember(points) {
        mutableIntStateOf(if (points.isNotEmpty()) points.lastIndex else -1)
    }

    ObsidianSurfaceCard(
        featured = true,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(text = "Progression", icon = Icons.AutoMirrored.Rounded.ShowChart)

                ObsidianSegmentedBar(
                    items = ChartTimeRange.entries,
                    selected = timeRange,
                    labelOf = { it.label },
                    onSelect = onTimeRangeChange,
                    compact = true,
                    haptics = haptics,
                    modifier = Modifier.width(168.dp)
                )
            }

            when (category) {
                ChartCategory.EXERCISES -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        allExerciseNames.forEach { name ->
                            SelectorChip(
                                text = name,
                                selected = name.equals(selectedExerciseName, ignoreCase = true),
                                onClick = { onSelectExerciseName(name) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        equipmentStyles.forEach { style ->
                            SelectorChip(
                                text = style,
                                selected = style.equals(selectedEquipmentStyle, ignoreCase = true),
                                onClick = { onSelectEquipmentStyle(style) },
                                compact = true
                            )
                        }
                        ObsidianPillBadge(
                            text = "Move / Merge",
                            icon = Icons.Rounded.SwapHoriz,
                            contentColor = InkGold,
                            onClick = onManageMuscleStyles
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExerciseMetric.entries.forEach { metric ->
                            SelectorChip(
                                text = metric.label,
                                selected = selectedExerciseMetric == metric,
                                onClick = { onSelectExerciseMetric(metric) },
                                compact = true
                            )
                        }
                    }
                }

                ChartCategory.WORKOUTS -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        WorkoutMetric.entries.forEach { metric ->
                            SelectorChip(
                                text = metric.label,
                                selected = selectedWorkoutMetric == metric,
                                onClick = { onSelectWorkoutMetric(metric) }
                            )
                        }
                    }
                }

                ChartCategory.NUTRITION -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        NutritionMetric.entries.forEach { metric ->
                            SelectorChip(
                                text = metric.label,
                                selected = selectedNutritionMetric == metric,
                                onClick = { onSelectNutritionMetric(metric) }
                            )
                        }
                    }
                }

                ChartCategory.BODYWEIGHT -> {
                    Text(
                        text = "Morning Bodyweight Log (kg)",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkSecondary
                    )
                }
            }

            if (points.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBase)
                        .border(BorderStroke(0.85.dp, ObsidianHairline), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No counted data points in the active range.\nLog sessions or adjust your tracking start date below.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                val safeIndex = selectedPointIndex.coerceIn(0, points.lastIndex)
                val activePoint = points[safeIndex]
                val isActiveOvershot = maxThresholdValue != null && activePoint.value > maxThresholdValue

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBase)
                        .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activePoint.label}  ·  ${activePoint.dateIso}",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = InkSecondary,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                        if (activePoint.subtitle.isNotEmpty()) {
                            Text(
                                text = activePoint.subtitle,
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.5.sp,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${formatNumber(activePoint.value)} $unit",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isActiveOvershot) StatusCrimson else InkGold,
                            fontFeatureSettings = TABULAR_NUMS
                        )
                    )
                }

                val values = points.map { it.value }
                val rawMin = listOfNotNull(values.min(), goalValue).min()
                val rawMax = listOfNotNull(values.max(), goalValue, maxThresholdValue).max()
                val span = (rawMax - rawMin).let { if (it < 0.001) max(1.0, rawMax * 0.1) else it }
                val yMin = (rawMin - span * 0.14).coerceAtLeast(0.0)
                val yMax = rawMax + span * 0.14
                val yRange = (yMax - yMin).coerceAtLeast(1.0)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .clip(Shape16)
                        .background(ObsidianBase)
                        .border(HairlineBorder, Shape16)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    if (points.size == 1) {
                                        selectedPointIndex = 0
                                    } else {
                                        val stepX = size.width.toFloat() / (points.size - 1).coerceAtLeast(1)
                                        val idx = (offset.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                                        if (idx != selectedPointIndex) {
                                            haptics?.subtleClick()
                                            selectedPointIndex = idx
                                        }
                                    }
                                }
                            }
                            .pointerInput(points) {
                                detectHorizontalDragGestures { change, _ ->
                                    if (points.size > 1) {
                                        val stepX = size.width.toFloat() / (points.size - 1).coerceAtLeast(1)
                                        val idx = (change.position.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                                        if (idx != selectedPointIndex) {
                                            haptics?.subtleClick()
                                            selectedPointIndex = idx
                                        }
                                    }
                                }
                            }
                            .drawWithCache {
                                val w = size.width
                                val h = size.height
                                val padX = 9.dp.toPx()
                                val usableW = (w - padX * 2f).coerceAtLeast(1f)
                                val padY = 11.dp.toPx()
                                val usableH = (h - padY * 2f).coerceAtLeast(1f)

                                val offsets = points.mapIndexed { idx, pt ->
                                    val x = if (points.size == 1) w / 2f else padX + idx.toFloat() / (points.size - 1) * usableW
                                    val normY = ((pt.value - yMin) / yRange).toFloat().coerceIn(0f, 1f)
                                    val y = h - (normY * usableH) - padY
                                    Offset(x, y)
                                }

                                val linePath = if (offsets.size >= 2) {
                                    Path().apply {
                                        moveTo(offsets.first().x, offsets.first().y)
                                        for (i in 0 until offsets.lastIndex) {
                                            val p0 = offsets[i]
                                            val p1 = offsets[i + 1]
                                            val midX = (p0.x + p1.x) / 2f
                                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                        }
                                    }
                                } else null

                                val fillPath = if (linePath != null) {
                                    Path().apply {
                                        addPath(linePath)
                                        lineTo(offsets.last().x, h)
                                        lineTo(offsets.first().x, h)
                                        close()
                                    }
                                } else null

                                val fillBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        GoldLuminous.copy(alpha = 0.28f),
                                        GoldBurnished.copy(alpha = 0.06f),
                                        Color.Transparent
                                    )
                                )
                                val splineBrush = Brush.horizontalGradient(
                                    listOf(GoldBurnished, GoldLuminous, ChampagneHighlight)
                                )
                                val haloColor = GoldLuminous.copy(alpha = 0.22f)
                                val haloStroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                val lineStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                val goalDash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                val maxDash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                                val cursorDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                val gridStrokePx = 0.85.dp.toPx()
                                val refStrokePx = 1.4.dp.toPx()
                                val cursorStrokePx = 1.1.dp.toPx()
                                val selHaloR = 10.dp.toPx()
                                val selOuterR = 6.dp.toPx()
                                val normOuterR = 3.5.dp.toPx()
                                val selInnerR = 4.4.dp.toPx()
                                val normInnerR = 2.5.dp.toPx()
                                val goalY = if (goalValue != null && goalValue in yMin..yMax) {
                                    (h - ((goalValue - yMin) / yRange).toFloat() * h).coerceIn(0f, h)
                                } else null
                                val maxY = if (maxThresholdValue != null && maxThresholdValue in yMin..yMax) {
                                    (h - ((maxThresholdValue - yMin) / yRange).toFloat() * h).coerceIn(0f, h)
                                } else null

                                onDrawBehind {
                                    for (i in 0..3) {
                                        val y = h * (i.toFloat() / 3f)
                                        drawLine(
                                            color = ObsidianHairlineSoft,
                                            start = Offset(0f, y),
                                            end = Offset(w, y),
                                            strokeWidth = gridStrokePx
                                        )
                                    }

                                    if (goalY != null) {
                                        drawLine(
                                            color = StatusEmerald.copy(alpha = 0.7f),
                                            start = Offset(0f, goalY),
                                            end = Offset(w, goalY),
                                            strokeWidth = refStrokePx,
                                            pathEffect = goalDash
                                        )
                                    }

                                    if (maxY != null) {
                                        drawLine(
                                            color = StatusCrimson.copy(alpha = 0.75f),
                                            start = Offset(0f, maxY),
                                            end = Offset(w, maxY),
                                            strokeWidth = refStrokePx,
                                            pathEffect = maxDash
                                        )
                                    }

                                    if (fillPath != null && linePath != null) {
                                        drawPath(path = fillPath, brush = fillBrush)
                                        drawPath(path = linePath, color = haloColor, style = haloStroke)
                                        drawPath(path = linePath, brush = splineBrush, style = lineStroke)
                                    }

                                    val currentSelIdx = selectedPointIndex.coerceIn(0, offsets.lastIndex)
                                    val selOffset = offsets[currentSelIdx]
                                    drawLine(
                                        color = ChampagneHighlight.copy(alpha = 0.42f),
                                        start = Offset(selOffset.x, 0f),
                                        end = Offset(selOffset.x, h),
                                        strokeWidth = cursorStrokePx,
                                        pathEffect = cursorDash
                                    )

                                    offsets.forEachIndexed { idx, center ->
                                        val isSelected = idx == currentSelIdx
                                        val isPtOvershot = maxThresholdValue != null && points[idx].value > maxThresholdValue
                                        if (isSelected) {
                                            drawCircle(
                                                color = (if (isPtOvershot) StatusCrimson else GoldLuminous).copy(alpha = 0.25f),
                                                radius = selHaloR,
                                                center = center
                                            )
                                        }
                                        drawCircle(
                                            color = ObsidianBase,
                                            radius = if (isSelected) selOuterR else normOuterR,
                                            center = center
                                        )
                                        drawCircle(
                                            color = when {
                                                isPtOvershot -> StatusCrimson
                                                isSelected -> ChampagneHighlight
                                                else -> GoldLuminous
                                            },
                                            radius = if (isSelected) selInnerR else normInnerR,
                                            center = center
                                        )
                                    }
                                }
                            }
                    )

                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatNumber(rawMax)} $unit",
                            style = TextStyle(fontFamily = OutfitFontFamily, fontSize = 10.sp, color = InkMuted, fontFeatureSettings = TABULAR_NUMS)
                        )
                        Text(
                            text = "${formatNumber(rawMin)} $unit",
                            style = TextStyle(fontFamily = OutfitFontFamily, fontSize = 10.sp, color = InkMuted, fontFeatureSettings = TABULAR_NUMS)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(points.first().label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkSecondary)
                    Text("Tap or drag to scrub (${points.size} pts)", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkMuted)
                    Text(points.last().label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkSecondary)
                }

                val firstVal = points.first().value
                val lastVal = points.last().value
                val peakVal = points.maxOf { it.value }
                val diff = lastVal - firstVal
                val sign = if (diff >= 0) "+" else ""

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartStatPill(label = "START", value = "${formatNumber(firstVal)} $unit", modifier = Modifier.weight(1f))
                    ChartStatPill(label = "LATEST", value = "${formatNumber(lastVal)} $unit", modifier = Modifier.weight(1f))
                    ChartStatPill(label = "PEAK", value = "${formatNumber(peakVal)} $unit", gold = true, modifier = Modifier.weight(1f))
                    ChartStatPill(label = "DELTA", value = "$sign${formatNumber(diff)}", gold = diff > 0, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MissedGymTrackerCard(
    summary: GymConsistencySummary,
    allWorkoutDays: List<WorkoutDay>,
    settings: SettingsData,
    allTime: Boolean,
    onToggleWindow: () -> Unit,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit,
    haptics: HapticsHelper?
) {
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showSessionManager by remember { mutableStateOf(false) }

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ObsidianEyebrow(text = "Gym Attendance", icon = Icons.Rounded.EventAvailable)
                    val windowSub = if (settings.trackingStartDateIso != null) {
                        "From ${shortDateLabel(settings.trackingStartDateIso)}"
                    } else if (allTime) {
                        "Since your first logged workout"
                    } else {
                        "Last 30 days vs. your schedule"
                    }
                    Text(
                        text = windowSub,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                ObsidianPillBadge(
                    text = if (allTime) "ALL TIME" else "LAST 30D",
                    containerColor = GoldAura,
                    borderColor = GoldLuminous.copy(alpha = 0.5f),
                    contentColor = InkGold,
                    onClick = onToggleWindow
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConsistencyMetricBox(
                    label = "ATTENDED",
                    value = "${summary.attendedScheduled + summary.bonusSessions}",
                    subtitle = if (summary.bonusSessions > 0) "+${summary.bonusSessions} bonus" else "on plan",
                    valueColor = StatusEmerald,
                    modifier = Modifier.weight(1f)
                )
                ConsistencyMetricBox(
                    label = "MISSED",
                    value = "${summary.missedScheduled}",
                    subtitle = if (summary.missedScheduled == 0) "Clean" else "tap to excuse",
                    valueColor = if (summary.missedScheduled == 0) InkGold else StatusCrimson,
                    modifier = Modifier.weight(1f)
                )
                ConsistencyMetricBox(
                    label = "RATE",
                    value = "${summary.attendanceRatePercent}%",
                    subtitle = "consistency",
                    valueColor = InkGold,
                    modifier = Modifier.weight(1f)
                )
                ConsistencyMetricBox(
                    label = "STREAK",
                    value = "${summary.currentStreak}",
                    subtitle = "in a row",
                    valueColor = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "LAST 14 DAYS (TAP ANY DAY TO EXCUSE / INCLUDE)",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkMuted,
                    letterSpacing = 0.9.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    summary.last14DaysStatus.forEach { (date, status) ->
                        val dateIso = date.toString()
                        val (bgColor, borderColor, iconVec) = when (status) {
                            DayGymStatus.ATTENDED, DayGymStatus.REST_LOGGED -> Triple(StatusEmeraldBg, StatusEmerald, Icons.Rounded.Check)
                            DayGymStatus.MISSED -> Triple(StatusCrimsonBg, StatusCrimson, Icons.Rounded.Close)
                            DayGymStatus.EXCUSED -> Triple(StatusStoneBg, StatusStoneBorder, Icons.Rounded.Remove)
                            DayGymStatus.UPCOMING_TODAY -> Triple(StatusStoneBg, GoldLuminous.copy(alpha = 0.5f), null)
                            DayGymStatus.REST -> Triple(Color.Transparent, Color.Transparent, null)
                        }
                        val tint = when (status) {
                            DayGymStatus.MISSED -> StatusCrimson
                            DayGymStatus.ATTENDED, DayGymStatus.REST_LOGGED -> StatusEmerald
                            else -> InkSecondary
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    haptics?.subtleClick()
                                    onUpdateSettings { s ->
                                        val updatedIgnored = if (dateIso in s.ignoredGymDates) {
                                            s.ignoredGymDates - dateIso
                                        } else {
                                            s.ignoredGymDates + dateIso
                                        }
                                        s.copy(ignoredGymDates = updatedIgnored)
                                    }
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            if (status == DayGymStatus.REST) {
                                Spacer(modifier = Modifier.size(21.dp))
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .clip(CircleShape)
                                        .background(bgColor)
                                        .border(1.1.dp, borderColor, CircleShape)
                                ) {
                                    if (iconVec != null) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 9.sp,
                                    color = InkMuted,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                    }
                }
            }

            if (summary.missedDates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Missed slots (tap to excuse):",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.missedDates.take(10).forEach { missedDate ->
                            val dIso = missedDate.toString()
                            val label = "${missedDate.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH)} ${shortDateLabel(missedDate)}"
                            ObsidianPillBadge(
                                text = "Excuse $label",
                                icon = Icons.Rounded.Close,
                                containerColor = StatusCrimsonBg,
                                borderColor = StatusCrimson.copy(alpha = 0.55f),
                                contentColor = InkPrimary,
                                onClick = {
                                    haptics?.subtleClick()
                                    onUpdateSettings { s ->
                                        s.copy(ignoredGymDates = s.ignoredGymDates + dIso)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.85.dp)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianEyebrow(text = "Tracking Window (Records Kept Safe)", icon = Icons.Rounded.FilterList, color = InkSecondary)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    FilterActionPill(
                        text = if (settings.trackingStartDateIso != null) {
                            "Start: ${shortDateLabel(settings.trackingStartDateIso)}"
                        } else {
                            "Set Start Date"
                        },
                        icon = Icons.Rounded.CalendarToday,
                        highlighted = settings.trackingStartDateIso != null,
                        onClick = {
                            haptics?.subtleClick()
                            showStartDatePicker = true
                        }
                    )

                    val todayIso = LocalDate.now().toString()
                    FilterActionPill(
                        text = "Start Fresh Today",
                        icon = Icons.Rounded.Bolt,
                        highlighted = settings.trackingStartDateIso == todayIso,
                        onClick = {
                            haptics?.successBuzz()
                            onUpdateSettings { s -> s.copy(trackingStartDateIso = todayIso) }
                        }
                    )

                    val excludedCount = settings.excludedSessionDates.size + settings.ignoredGymDates.size
                    FilterActionPill(
                        text = if (excludedCount > 0) "Sessions ($excludedCount ignored)" else "Filter Sessions",
                        icon = Icons.Rounded.Tune,
                        highlighted = showSessionManager || excludedCount > 0,
                        onClick = {
                            haptics?.subtleClick()
                            showSessionManager = !showSessionManager
                        }
                    )

                    if (settings.trackingStartDateIso != null || settings.ignoredGymDates.isNotEmpty() || settings.excludedSessionDates.isNotEmpty()) {
                        FilterActionPill(
                            text = "Include All",
                            icon = Icons.Rounded.RestartAlt,
                            highlighted = false,
                            onClick = {
                                haptics?.subtleClick()
                                onUpdateSettings { s ->
                                    s.copy(
                                        trackingStartDateIso = null,
                                        ignoredGymDates = emptySet(),
                                        excludedSessionDates = emptySet()
                                    )
                                }
                            }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showSessionManager,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianBase)
                            .border(BorderStroke(0.85.dp, ObsidianHairline), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Toggle which logged days count toward Analytics, PRs & Attendance (ignored sessions are never deleted):",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            color = InkSecondary
                        )

                        if (allWorkoutDays.isEmpty()) {
                            Text(
                                text = "No logged workout sessions yet.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = InkMuted
                            )
                        } else {
                            allWorkoutDays.forEach { day ->
                                val counts = settings.doesWorkoutSessionCount(day.dateIso)
                                val beforeCutoff = !settings.isDateWithinTrackingWindow(day.dateIso)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${day.dayName}, ${shortDateLabel(day.dateIso)} (${day.dateIso})",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (counts) InkPrimary else InkMuted
                                        )
                                        Text(
                                            text = when {
                                                beforeCutoff -> "Before start date · Disregarded"
                                                counts -> "${day.exercises.size} lifts · ${day.totalVolume} kg · Counted"
                                                else -> "Disregarded"
                                            },
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = if (counts) InkGold else InkSecondary
                                        )
                                    }

                                    Switch(
                                        checked = counts,
                                        onCheckedChange = { shouldCount ->
                                            haptics?.subtleClick()
                                            onUpdateSettings { s ->
                                                val newExcluded = if (shouldCount) {
                                                    s.excludedSessionDates - day.dateIso
                                                } else {
                                                    s.excludedSessionDates + day.dateIso
                                                }
                                                val newCutoff = if (shouldCount && s.trackingStartDateIso != null && day.dateIso < s.trackingStartDateIso) {
                                                    day.dateIso
                                                } else s.trackingStartDateIso
                                                s.copy(
                                                    excludedSessionDates = newExcluded,
                                                    trackingStartDateIso = newCutoff
                                                )
                                            }
                                        },
                                        colors = goldSwitchColors()
                                    )
                                }
                            }
                        }

                        if (settings.ignoredGymDates.isNotEmpty()) {
                            HorizontalDivider(color = ObsidianHairlineSoft)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Excused missed days: ${settings.ignoredGymDates.size}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.5.sp,
                                    color = InkSecondary
                                )
                                Text(
                                    text = "Clear Excused",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkGold,
                                    modifier = Modifier.clickable {
                                        haptics?.subtleClick()
                                        onUpdateSettings { it.copy(ignoredGymDates = emptySet()) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStartDatePicker) {
        val initial = settings.trackingStartDateIso?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: LocalDate.now()

        AppDatePickerDialog(
            initialDate = initial,
            onDateSelected = { pickedDate ->
                onUpdateSettings { s -> s.copy(trackingStartDateIso = pickedDate.toString()) }
                showStartDatePicker = false
                haptics?.successBuzz()
            },
            onDismiss = { showStartDatePicker = false },
            haptics = haptics
        )
    }
}

@Composable
private fun FilterActionPill(
    text: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    ObsidianPillBadge(
        text = text,
        icon = icon,
        containerColor = if (highlighted) GoldAuraBright else ObsidianBase,
        borderColor = if (highlighted) GoldLuminous.copy(alpha = 0.6f) else ObsidianHairline,
        contentColor = if (highlighted) InkGold else InkSecondary,
        onClick = onClick
    )
}

@Composable
private fun MilestoneItemRow(m: MilestoneItem) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shape16)
            .background(if (m.achieved) ObsidianHeroSurfaceBrush else ObsidianSlabSurfaceBrush)
            .border(
                if (m.achieved) GoldAccentBorder else StandardBevelBorder,
                Shape16
            )
            .padding(horizontal = 15.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .then(
                                if (m.achieved) Modifier.background(GoldMetallicFillBrush)
                                else Modifier
                                    .background(ObsidianBase)
                                    .border(HairlineBorder, CircleShape)
                            )
                    ) {
                        Icon(
                            imageVector = milestoneIconVector(m.title),
                            contentDescription = null,
                            tint = if (m.achieved) InkOnGold else InkSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column {
                        Text(
                            text = m.title,
                            fontFamily = OutfitFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (m.achieved) InkGold else InkPrimary
                        )
                        Text(
                            text = m.subtitle,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                }
                Text(
                    text = if (m.achieved) "UNLOCKED" else "${m.current}/${m.target}",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (m.achieved) InkGold else InkSecondary,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
            }

            ObsidianLinearGauge(
                progress = m.progress,
                height = 5.dp,
                fillBrush = if (m.achieved) GoldMetallicFillBrush else GoldProgressBrush
            )
        }
    }
}

@Composable
private fun PersonalRecordItemRow(
    pr: ExercisePRRecord,
    onSelectForChart: () -> Unit
) {
    val dateText = remember(pr.dateIso) { shortDateLabel(pr.dateIso) }
    ObsidianSurfaceCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp),
        onClick = onSelectForChart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pr.exerciseName,
                    fontFamily = OutfitFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pr.equipment} · $dateText",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.5.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                ObsidianPillBadge(
                    text = "1RM ${formatNumber(pr.best1RM)} kg",
                    icon = Icons.Rounded.EmojiEvents,
                    containerColor = GoldAura,
                    borderColor = GoldLuminous.copy(alpha = 0.45f),
                    contentColor = InkGold
                )
                Text(
                    text = "Max ${formatNumber(pr.maxWeight)} kg · Vol ${formatIntFast(pr.bestVolume)} kg",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.5.sp,
                        color = InkMuted,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectorChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) GoldAuraBright else ObsidianBase)
            .border(
                if (selected) BorderStroke(1.dp, GoldChampagneRimBrush) else BorderStroke(0.8.dp, ObsidianHairline),
                shape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 11.dp else 13.dp,
                vertical = if (compact) 6.dp else 8.dp
            )
    ) {
        Text(
            text = text,
            fontFamily = OutfitFontFamily,
            fontSize = if (compact) 11.5.sp else 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) InkGold else InkSecondary
        )
    }
}

@Composable
private fun ChartStatPill(
    label: String,
    value: String,
    gold: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (gold) GoldAura else ObsidianBase)
            .border(BorderStroke(0.85.dp, if (gold) GoldLuminous.copy(alpha = 0.45f) else ObsidianHairlineSoft), shape)
            .padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = InkMuted
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (gold) InkGold else InkPrimary,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun ConsistencyMetricBox(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(ObsidianBase)
            .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), shape)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = InkMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                fontFeatureSettings = TABULAR_NUMS
            ),
            modifier = Modifier.padding(vertical = 2.dp)
        )
        Text(
            text = subtitle,
            fontFamily = OutfitFontFamily,
            fontSize = 9.5.sp,
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun calculateGymConsistency(
    workoutDays: List<WorkoutDay>,
    scheduledWeekDays: Set<WeekDay>,
    allTime: Boolean,
    trackingStartDateIso: String? = null,
    ignoredGymDates: Set<String> = emptySet(),
    today: LocalDate = LocalDate.now()
): GymConsistencySummary {
    val loggedDateSet = workoutDays
        .filter { it.exercises.isNotEmpty() }
        .mapNotNull { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() }
        .toSet()

    val customCutoff = trackingStartDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val earliestLog = loggedDateSet.minOrNull()

    val baseStartDate = if (allTime) {
        earliestLog ?: today
    } else {
        val thirtyDaysAgo = today.minusDays(29)
        if (earliestLog != null && earliestLog.isAfter(thirtyDaysAgo)) earliestLog else thirtyDaysAgo
    }

    val startDate = when {
        customCutoff != null && customCutoff.isAfter(baseStartDate) -> customCutoff
        customCutoff != null && allTime -> customCutoff
        else -> baseStartDate
    }.let { if (it.isAfter(today)) today else it }

    var attendedScheduled = 0
    var missedScheduled = 0
    var bonusSessions = 0
    val missedDates = mutableListOf<LocalDate>()

    val totalDays = ChronoUnit.DAYS.between(startDate, today).coerceAtLeast(0L)
    for (offset in 0..totalDays) {
        val date = startDate.plusDays(offset)
        val dateIso = date.toString()
        val isScheduled = scheduledWeekDays.contains(date.dayOfWeek.toWeekDay())
        val isLogged = date in loggedDateSet
        val isIgnored = dateIso in ignoredGymDates

        if (isScheduled) {
            if (isLogged) {
                attendedScheduled++
            } else if (date.isBefore(today) && !isIgnored) {
                missedScheduled++
                missedDates.add(date)
            }
        } else if (isLogged) {
            bonusSessions++
        }
    }

    val totalScheduledOpportunities = attendedScheduled + missedScheduled
    val attendanceRate = if (totalScheduledOpportunities > 0) {
        ((attendedScheduled.toDouble() / totalScheduledOpportunities.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else {
        100
    }

    var streak = 0
    var cursor = today
    var daysChecked = 0
    while (daysChecked < 365 && !cursor.isBefore(startDate)) {
        val cursorIso = cursor.toString()
        val isSched = scheduledWeekDays.contains(cursor.dayOfWeek.toWeekDay())
        val isLog = cursor in loggedDateSet
        val isIgnored = cursorIso in ignoredGymDates
        if (isSched) {
            if (isLog) {
                streak++
            } else if (cursor.isBefore(today) && !isIgnored) {
                break
            }
        } else if (isLog) {
            streak++
        }
        cursor = cursor.minusDays(1)
        daysChecked++
    }

    val last14 = (13 downTo 0).map { daysAgo ->
        val d = today.minusDays(daysAgo.toLong())
        val dIso = d.toString()
        val isBeforeCutoff = customCutoff != null && d.isBefore(customCutoff)
        val isIgnored = dIso in ignoredGymDates || isBeforeCutoff
        val isSched = scheduledWeekDays.contains(d.dayOfWeek.toWeekDay())
        val isLog = d in loggedDateSet && !isBeforeCutoff
        val status = when {
            isLog && isSched -> DayGymStatus.ATTENDED
            isLog && !isSched -> DayGymStatus.REST_LOGGED
            isIgnored && isSched && d.isBefore(today) -> DayGymStatus.EXCUSED
            !isLog && isSched && d == today -> DayGymStatus.UPCOMING_TODAY
            !isLog && isSched && d.isBefore(today) -> DayGymStatus.MISSED
            else -> DayGymStatus.REST
        }
        d to status
    }

    return GymConsistencySummary(
        attendedScheduled = attendedScheduled,
        missedScheduled = missedScheduled,
        bonusSessions = bonusSessions,
        attendanceRatePercent = attendanceRate,
        currentStreak = streak,
        missedDates = missedDates.sortedDescending(),
        last14DaysStatus = last14
    )
}

private fun buildMilestones(
    workoutDays: List<WorkoutDay>,
    nutritionDays: List<NutritionDayLog>,
    settings: SettingsData,
    consistency: GymConsistencySummary
): List<MilestoneItem> {
    val totalSessions = workoutDays.count { it.exercises.isNotEmpty() }.toLong()
    val totalVolumeKg = workoutDays.sumOf { it.totalVolume }
    val totalSets = workoutDays.sumOf { it.totalSets }.toLong()
    val proteinGoalDays = nutritionDays.count { it.totalProtein >= settings.proteinGoal && settings.proteinGoal > 0 }.toLong()

    return listOf(
        MilestoneItem("First Iron Logged", "Complete your very first logged workout day", totalSessions, 1L, "workouts", "bolt"),
        MilestoneItem("Dedicated Lifter", "Log 25 training days in the gym", totalSessions, 25L, "workouts", "gym"),
        MilestoneItem("Centurion Club", "Complete 100 logged gym workouts", totalSessions, 100L, "workouts", "crown"),
        MilestoneItem("50-Ton Mover", "Move 50,000 kg of cumulative training volume", totalVolumeKg, 50_000L, "kg", "fire"),
        MilestoneItem("250-Ton Titan", "Move 250,000 kg of cumulative training volume", totalVolumeKg, 250_000L, "kg", "trophy"),
        MilestoneItem("1,000,000 kg Legend", "Move 1 Million kg of lifetime iron", totalVolumeKg, 1_000_000L, "kg", "diamond"),
        MilestoneItem("Volume Machine (500 Sets)", "Complete 500 working sets across all exercises", totalSets, 500L, "sets", "layers"),
        MilestoneItem("Protein Master", "Hit your daily protein target (${settings.proteinGoal}g) 14 times", proteinGoalDays, 14L, "days", "protein"),
        MilestoneItem("Unstoppable Streak", "Reach a 10-session gym consistency streak", consistency.currentStreak.toLong(), 10L, "streak", "streak")
    )
}

private fun computeExercisePRs(workoutDays: List<WorkoutDay>): List<ExercisePRRecord> {
    data class Key(val nameLower: String, val equipLower: String)
    val map = LinkedHashMap<Key, ExercisePRRecord>()

    workoutDays.sortedBy { it.dateIso }.forEach { day ->
        day.exercises.forEach { ex ->
            if (ex.sets.isEmpty()) return@forEach
            val key = Key(ex.exerciseName.lowercase(), ex.equipment.lowercase())
            val est1rm = ex.estimated1RM
            val maxW = ex.maxWeightKg
            val vol = ex.totalVolume

            val existing = map[key]
            if (existing == null || est1rm >= existing.best1RM) {
                map[key] = ExercisePRRecord(
                    exerciseName = ex.exerciseName,
                    equipment = ex.equipment,
                    best1RM = maxOf(est1rm, existing?.best1RM ?: 0.0),
                    maxWeight = maxOf(maxW, existing?.maxWeight ?: 0.0),
                    bestVolume = maxOf(vol, existing?.bestVolume ?: 0L),
                    dateIso = day.dateIso
                )
            } else {
                map[key] = existing.copy(
                    maxWeight = maxOf(maxW, existing.maxWeight),
                    bestVolume = maxOf(vol, existing.bestVolume)
                )
            }
        }
    }

    return map.values.sortedByDescending { it.best1RM }
}

private enum class HeatmapWindow(val label: String, val days: Long?) {
    DAYS_7("7D", 7L),
    DAYS_30("30D", 30L),
    ALL("ALL", null)
}

private data class MuscleGroupHeatStats(
    val spec: CanonicalMuscleSpec,
    val totalSets: Int,
    val totalVolumeKg: Long,
    val sessionsHit: Int,
    val topMachinesUsed: List<String>,
    val configuredMachinesCount: Int,
    val defaultMachine: String
)

@Composable
private fun AnatomicalMuscleHeatmapCard(
    activeWorkoutDays: List<WorkoutDay>,
    availableExercises: List<AvailableExercise>,
    onSelectMuscleForChart: (String) -> Unit,
    onCustomizeMuscleMachines: (String) -> Unit,
    haptics: HapticsHelper?
) {
    var selectedWindow by remember { mutableStateOf(HeatmapWindow.DAYS_7) }
    var selectedRegion by remember { mutableStateOf(MuscleBodyRegion.ALL) }
    var selectedMuscleName by remember { mutableStateOf<String?>("Chest") }
    var showAllMusclesList by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val windowedDays = remember(activeWorkoutDays, selectedWindow, today) {
        val cutoffIso = selectedWindow.days?.let { today.minusDays(it - 1).toString() }
        if (cutoffIso == null) activeWorkoutDays else activeWorkoutDays.filter { it.dateIso >= cutoffIso }
    }

    val scaleMultiplier = when (selectedWindow) {
        HeatmapWindow.DAYS_7 -> 1
        HeatmapWindow.DAYS_30 -> 4
        HeatmapWindow.ALL -> 8
    }

    val muscleStatsList = remember(windowedDays, availableExercises) {
        class Accum(
            var sets: Int = 0,
            var volume: Long = 0L,
            var sessions: Int = 0,
            val machinesFreq: MutableMap<String, Int> = mutableMapOf()
        )
        val accumByMuscle = mutableMapOf<String, Accum>()
        windowedDays.forEach { day ->
            val hitInDay = mutableSetOf<String>()
            day.exercises.forEach { ex ->
                val resolvedName = CanonicalMuscleGroups.findSpecForExercise(ex.exerciseName, ex.equipment)?.name
                    ?: ex.exerciseName
                val key = resolvedName.lowercase(Locale.ROOT)
                val acc = accumByMuscle.getOrPut(key) { Accum() }
                if (hitInDay.add(key)) acc.sessions++
                acc.sets += ex.sets.size
                acc.volume += ex.totalVolume
                if (ex.equipment.isNotBlank()) {
                    acc.machinesFreq[ex.equipment] = (acc.machinesFreq[ex.equipment] ?: 0) + ex.sets.size
                }
            }
        }

        val availByName = availableExercises.associateBy { it.name.lowercase(Locale.ROOT) }
        CanonicalMuscleGroups.ALL.map { spec ->
            val key = spec.name.lowercase(Locale.ROOT)
            val acc = accumByMuscle[key]
            val avail = availByName[key]
            val topMachines = acc?.machinesFreq?.entries
                ?.sortedByDescending { it.value }
                ?.map { it.key }
                ?.take(3)
                .orEmpty()
            MuscleGroupHeatStats(
                spec = spec,
                totalSets = acc?.sets ?: 0,
                totalVolumeKg = acc?.volume ?: 0L,
                sessionsHit = acc?.sessions ?: 0,
                topMachinesUsed = topMachines,
                configuredMachinesCount = avail?.effectiveEquipmentOptions?.size ?: spec.equipmentOptions.size,
                defaultMachine = avail?.resolvedDefaultEquipment ?: spec.defaultEquipment
            )
        }
    }

    val statsByName = remember(muscleStatsList) {
        muscleStatsList.associateBy { it.spec.name }
    }

    val filteredMuscleStats = remember(muscleStatsList, selectedRegion) {
        if (selectedRegion == MuscleBodyRegion.ALL) {
            muscleStatsList
        } else {
            muscleStatsList.filter { it.spec.region == selectedRegion }
        }
    }

    val trainedMusclesCount = remember(muscleStatsList) {
        muscleStatsList.count { it.totalSets > 0 }
    }
    val totalWindowSets = remember(muscleStatsList) {
        muscleStatsList.sumOf { it.totalSets }
    }

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ObsidianEyebrow(text = "Muscle Volume Targets", icon = Icons.Rounded.AccessibilityNew)
                    Text(
                        text = "$trainedMusclesCount / ${CanonicalMuscleGroups.ALL.size} active  ·  $totalWindowSets sets",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = InkSecondary,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                ObsidianSegmentedBar(
                    items = HeatmapWindow.entries,
                    selected = selectedWindow,
                    labelOf = { it.label },
                    onSelect = { selectedWindow = it },
                    compact = true,
                    haptics = haptics,
                    modifier = Modifier.width(128.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeatmapLegendDot(color = ObsidianHairline, label = "Rest")
                HeatmapLegendDot(color = StatusAmber, label = "Warmup")
                HeatmapLegendDot(color = GoldLuminous, label = "Target")
                HeatmapLegendDot(color = StatusEmerald, label = "Peak")
            }

            // Spotlight Panel
            val spotlightStats = selectedMuscleName?.let { statsByName[it] } ?: muscleStatsList.first()
            val minTarget = spotlightStats.spec.recommendedWeeklySets.first * scaleMultiplier
            val maxTarget = spotlightStats.spec.recommendedWeeklySets.last * scaleMultiplier
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianBase)
                    .border(BorderStroke(0.95.dp, GoldChampagneRimBrush), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = spotlightStats.spec.name,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkGold
                                )
                                ObsidianPillBadge(
                                    text = spotlightStats.spec.region.label.uppercase(),
                                    containerColor = ObsidianSurface,
                                    contentColor = InkMuted
                                )
                            }
                            Text(
                                text = "Default: ${spotlightStats.defaultMachine} (${spotlightStats.configuredMachinesCount} styles)",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.5.sp,
                                color = InkSecondary,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${spotlightStats.totalSets} sets",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = resolveHeatColor(spotlightStats.totalSets, minTarget, maxTarget, forText = true),
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                            Text(
                                text = "Target $minTarget–$maxTarget",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.5.sp,
                                    color = InkMuted,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                    }

                    if (spotlightStats.topMachinesUsed.isNotEmpty()) {
                        Text(
                            text = "Top: ${spotlightStats.topMachinesUsed.joinToString(" · ")}  ·  ${spotlightStats.totalVolumeKg} kg",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            color = InkPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ObsidianSecondaryButton(
                            text = "Machines (${spotlightStats.configuredMachinesCount})",
                            icon = Icons.Rounded.Tune,
                            goldAccent = true,
                            onClick = { onCustomizeMuscleMachines(spotlightStats.spec.name) },
                            height = 40.dp,
                            cornerRadius = 11.dp,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        ObsidianSecondaryButton(
                            text = "View Chart",
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            onClick = { onSelectMuscleForChart(spotlightStats.spec.name) },
                            height = 40.dp,
                            cornerRadius = 11.dp,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MuscleBodyRegion.entries.forEach { region ->
                    SelectorChip(
                        text = region.label,
                        selected = selectedRegion == region,
                        onClick = {
                            haptics?.subtleClick()
                            selectedRegion = region
                        },
                        compact = true
                    )
                }
            }

            val displayedStats = if (showAllMusclesList || selectedRegion != MuscleBodyRegion.ALL) {
                filteredMuscleStats
            } else {
                filteredMuscleStats.sortedByDescending { it.totalSets }.take(8)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rowShape = RoundedCornerShape(13.dp)
                displayedStats.forEach { item ->
                    val itemMin = item.spec.recommendedWeeklySets.first * scaleMultiplier
                    val itemMax = item.spec.recommendedWeeklySets.last * scaleMultiplier
                    val isSelectedRow = item.spec.name.equals(selectedMuscleName, ignoreCase = true)
                    val progress = (item.totalSets.toFloat() / itemMax.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val barColor = resolveHeatColor(item.totalSets, itemMin, itemMax, forText = false)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isSelectedRow) GoldAura else ObsidianBase)
                            .border(
                                if (isSelectedRow) BorderStroke(1.dp, GoldChampagneRimBrush) else BorderStroke(0.75.dp, ObsidianHairlineSoft),
                                rowShape
                            )
                            .clickable {
                                haptics?.subtleClick()
                                selectedMuscleName = item.spec.name
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.spec.name,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelectedRow) InkGold else InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.defaultMachine,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 10.5.sp,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${item.totalSets} / $itemMin–$itemMax",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = resolveHeatColor(item.totalSets, itemMin, itemMax, forText = true),
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianSurface)
                                            .border(BorderStroke(0.75.dp, ObsidianHairline), CircleShape)
                                            .clickable { onCustomizeMuscleMachines(item.spec.name) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Customize",
                                            tint = GoldLuminous,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            ObsidianLinearGauge(
                                progress = progress,
                                height = 5.dp,
                                fillBrush = Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.7f), barColor))
                            )
                        }
                    }
                }
            }

            if (selectedRegion == MuscleBodyRegion.ALL && filteredMuscleStats.size > 8) {
                ObsidianSecondaryButton(
                    text = if (showAllMusclesList) "Show Top 8 Muscles" else "Show All ${filteredMuscleStats.size} Muscle Groups",
                    icon = if (showAllMusclesList) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    goldAccent = true,
                    onClick = { showAllMusclesList = !showAllMusclesList },
                    height = 42.dp,
                    cornerRadius = 12.dp,
                    fontSize = 12.sp,
                    haptics = haptics,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 10.5.sp,
            color = InkSecondary
        )
    }
}

private fun resolveHeatColor(sets: Int, minSets: Int, maxSets: Int, forText: Boolean): Color {
    return when {
        sets <= 0 -> if (forText) InkMuted else ObsidianHairline
        sets < minSets -> StatusAmber
        sets <= maxSets -> GoldLuminous
        else -> StatusEmerald
    }
}
