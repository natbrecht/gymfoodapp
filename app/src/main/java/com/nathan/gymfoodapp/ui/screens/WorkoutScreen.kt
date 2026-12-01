package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatKg
import com.nathan.gymfoodapp.ui.util.formatWeightInput
import com.nathan.gymfoodapp.ui.util.shortDateLabel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private fun formatKgGrouped(value: Long): String = formatIntFast(value)

@Composable
fun WorkoutScreen(
    settings: SettingsData,
    workouts: List<WorkoutSession>,
    activeDraftExercises: List<LoggedExercise> = emptyList(),
    onDiscardActiveDraft: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onNavigateLogWorkout: () -> Unit,
    onDeleteWorkoutSession: (String) -> Unit,
    onEditExercise: (String, LoggedExercise) -> Unit,
    onDeleteExercise: (String, LoggedExercise) -> Unit,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }
    val todayDayOfWeek = today.dayOfWeek
    val todayName = remember(todayDayOfWeek) { todayDayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH) }
    val todayShortDate = remember(today) { shortDateLabel(today).uppercase() }

    val currentWeekDay = todayDayOfWeek.toWeekDay()
    val isGymDay = settings.workoutDays.contains(currentWeekDay)
    val scheduledTime = settings.workoutTimes[currentWeekDay.name]
    val recentDays = remember(workouts) { workouts.groupByDay() }

    var toggledDays by remember { mutableStateOf(setOf<String>()) }
    var isDeleteModeActive by remember { mutableStateOf(false) }
    var inspectingReceiptDay by remember { mutableStateOf<WorkoutDay?>(null) }
    var showEditScheduleDialog by remember { mutableStateOf(false) }

    ObsidianBackdrop(modifier = modifier.statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ObsidianScreenHeader(
                eyebrow = "IRON LOG  ·  $todayShortDate",
                title = "Training"
            ) {
                ObsidianIconCircle(
                    icon = Icons.Rounded.Schedule,
                    contentDescription = "Edit Schedule",
                    onClick = { showEditScheduleDialog = true },
                    haptics = haptics
                )
                ObsidianIconCircle(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete Mode",
                    dangerActive = isDeleteModeActive,
                    onClick = { isDeleteModeActive = !isDeleteModeActive },
                    haptics = haptics
                )
                ObsidianIconCircle(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Start Workout",
                    active = true,
                    onClick = { onNavigateLogWorkout() },
                    haptics = haptics
                )
            }

            ObsidianDeleteModeBanner(
                visible = isDeleteModeActive,
                message = "Delete mode active — tap red icons to remove sessions or lifts",
                onDone = { isDeleteModeActive = false }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(
                    top = 6.dp,
                    bottom = 116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            ) {
                // Sculpted Today Hero Card
                item(key = "workout_today_hero", contentType = "hero") {
                    ObsidianSurfaceCard(
                        featured = isGymDay || activeDraftExercises.isNotEmpty(),
                        cornerRadius = 24.dp,
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            haptics?.subtleClick()
                                            showEditScheduleDialog = true
                                        }
                                ) {
                                    ObsidianEyebrow(
                                        text = if (isGymDay) "Scheduled Training Day" else "Rest & Recovery",
                                        icon = if (isGymDay) Icons.Rounded.Bolt else Icons.Rounded.Bedtime,
                                        color = if (isGymDay) InkGold else InkSecondary
                                    )
                                    Text(
                                        text = todayName,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 36.sp,
                                        lineHeight = 40.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.8).sp,
                                        color = if (isGymDay) InkGold else InkPrimary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(
                                        text = if (isGymDay && !scheduledTime.isNullOrEmpty()) {
                                            "Window: $scheduledTime  ·  tap to edit"
                                        } else if (isGymDay) {
                                            "Ready to train  ·  tap to set time"
                                        } else {
                                            "No gym scheduled  ·  bonus session welcome"
                                        },
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.sp,
                                        color = InkSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isGymDay) GoldAuraBright else ObsidianBase)
                                        .border(
                                            if (isGymDay) BorderStroke(0.9.dp, GoldChampagneRimBrush) else BorderStroke(0.9.dp, ObsidianHairline),
                                            CircleShape
                                        )
                                        .clickable {
                                            haptics?.subtleClick()
                                            showEditScheduleDialog = true
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit Day Schedule",
                                        tint = if (isGymDay) GoldLuminous else InkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Active Draft Auto-Save Strip OR Start Workout CTA
                            if (activeDraftExercises.isNotEmpty()) {
                                val draftSets = activeDraftExercises.sumOf { it.sets.size }
                                val draftNames = activeDraftExercises.joinToString(", ") { it.exerciseName }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ObsidianBase)
                                        .border(BorderStroke(1.dp, GoldChampagneRimBrush), RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ObsidianEyebrow(text = "Active Draft Saved", icon = Icons.Rounded.PlayArrow)
                                        Text(
                                            text = "Discard",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = StatusCrimson,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    haptics?.heavyDeleteImpact()
                                                    onDiscardActiveDraft()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = "${activeDraftExercises.size} exercises ($draftSets sets): $draftNames",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.sp,
                                        color = InkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    GoldPrimaryButton(
                                        text = "RESUME SESSION",
                                        icon = Icons.Rounded.PlayArrow,
                                        onClick = onNavigateLogWorkout,
                                        height = 46.dp,
                                        haptics = haptics,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                GoldPrimaryButton(
                                    text = if (isGymDay) "START WORKOUT" else "LOG BONUS WORKOUT",
                                    icon = Icons.Rounded.FitnessCenter,
                                    onClick = onNavigateLogWorkout,
                                    height = 50.dp,
                                    haptics = haptics,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Section Header for History
                if (recentDays.isNotEmpty()) {
                    item(key = "workout_history_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ObsidianEyebrow(text = "Session History", icon = Icons.Rounded.History, color = InkSecondary)
                            Text(
                                text = "${recentDays.size} logged days",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.5.sp,
                                    color = InkMuted,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                    }
                }

                // Training Days
                if (recentDays.isEmpty()) {
                    item(key = "workout_empty", contentType = "empty") {
                        ObsidianEmptyCard(
                            icon = Icons.Rounded.FitnessCenter,
                            title = "No Workouts Logged Yet",
                            subtitle = "Start your first training session to track working sets, estimated 1RMs, and volume PRs.",
                            actionLabel = "START FIRST WORKOUT",
                            onAction = onNavigateLogWorkout
                        )
                    }
                } else {
                    itemsIndexed(
                        items = recentDays,
                        key = { _, d -> d.dateIso },
                        contentType = { _, _ -> "workout_day" }
                    ) { index, day ->
                        val label = when {
                            day.dateIso == todayIso -> "TODAY"
                            index == 0 -> "LATEST SESSION"
                            index == 1 -> "PREVIOUS SESSION"
                            else -> "ARCHIVE"
                        }
                        val defaultExpanded = index < 2
                        val isExpanded = if (day.dateIso in toggledDays) !defaultExpanded else defaultExpanded
                        DeletableItem(
                            onDelete = { day.sessionIds.forEach(onDeleteWorkoutSession) },
                            onClick = {
                                haptics?.subtleClick()
                                toggledDays = if (day.dateIso in toggledDays) toggledDays - day.dateIso else toggledDays + day.dateIso
                            },
                            showDeleteButton = isDeleteModeActive,
                            haptics = haptics
                        ) {
                            WorkoutDayCard(
                                day = day,
                                label = label,
                                highlighted = index == 0,
                                expanded = isExpanded,
                                onEditExercise = { onEditExercise(day.dateIso, it) },
                                onDeleteExercise = { onDeleteExercise(day.dateIso, it) },
                                onOpenReceipt = {
                                    haptics?.subtleClick()
                                    inspectingReceiptDay = day
                                },
                                showDeleteButtons = isDeleteModeActive
                            )
                        }
                    }
                }
            }
        }
    }

    inspectingReceiptDay?.let { dayToInspect ->
        val recap = remember(dayToInspect, workouts) {
            val earlierSessions = workouts.filter {
                it.dateIso < dayToInspect.dateIso && it.exercises.isNotEmpty()
            }
            buildWorkoutSessionRecap(
                dateIso = dayToInspect.dateIso,
                dayName = dayToInspect.dayName,
                timeRange = dayToInspect.timeRange,
                durationMinutes = dayToInspect.durationMinutes,
                exercises = dayToInspect.exercises,
                historicalWorkouts = earlierSessions,
                excludeSessionIds = dayToInspect.sessionIds.toSet()
            )
        }
        WorkoutSessionRecapDialog(
            recap = recap,
            isFinishConfirmation = false,
            onConfirmFinish = { inspectingReceiptDay = null },
            onDismiss = { inspectingReceiptDay = null },
            haptics = haptics
        )
    }

    if (showEditScheduleDialog) {
        var tempIsGymDay by remember(showEditScheduleDialog) { mutableStateOf(isGymDay) }
        var tempTime by remember(showEditScheduleDialog) { mutableStateOf(settings.workoutTimeFor(currentWeekDay)) }
        var showTimePickerDialog by remember { mutableStateOf(false) }

        ObsidianDialogShell(onDismiss = { showEditScheduleDialog = false }) {
            ObsidianEyebrow(text = "Weekly Schedule", icon = Icons.Rounded.Schedule)
            Text(
                text = "Edit $todayName",
                fontFamily = OutfitFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBase)
                    .border(BorderStroke(0.85.dp, ObsidianHairline), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Training Day", fontFamily = OutfitFontFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                    Text("Include $todayName in weekly schedule", fontFamily = OutfitFontFamily, fontSize = 11.5.sp, color = InkSecondary)
                }
                Switch(
                    checked = tempIsGymDay,
                    onCheckedChange = { checked ->
                        haptics?.subtleClick()
                        tempIsGymDay = checked
                    },
                    colors = goldSwitchColors()
                )
            }

            if (tempIsGymDay) {
                val cardShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(GoldAura)
                        .border(BorderStroke(1.dp, GoldChampagneRimBrush), cardShape)
                        .clickable {
                            haptics?.subtleClick()
                            showTimePickerDialog = true
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Scheduled Window", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkSecondary)
                        Text(
                            text = tempTime,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                    }
                    ObsidianPillBadge(text = "Pick Time", icon = Icons.Rounded.Schedule, contentColor = InkGold)
                }

                if (showTimePickerDialog) {
                    AppTimePickerDialog(
                        title = "SELECT WORKOUT TIME",
                        initialTime = TimeRange.parseStart(tempTime) ?: LocalTime.of(13, 30),
                        onTimeSelected = { time ->
                            tempTime = TimeRange.withNewStart(tempTime, time)
                            showTimePickerDialog = false
                            haptics?.successBuzz()
                        },
                        onDismiss = { showTimePickerDialog = false },
                        haptics = haptics
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "CANCEL",
                    onClick = { showEditScheduleDialog = false },
                    isPrimary = false,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
                CapsuleButton(
                    text = "SAVE",
                    onClick = {
                        val updatedDays = if (tempIsGymDay) settings.workoutDays + currentWeekDay else settings.workoutDays - currentWeekDay
                        val newTimes = if (tempIsGymDay) settings.workoutTimes + (currentWeekDay.name to tempTime) else settings.workoutTimes
                        onUpdateSettings { it.copy(workoutDays = updatedDays, workoutTimes = newTimes) }
                        showEditScheduleDialog = false
                        haptics?.successBuzz()
                    },
                    isPrimary = true,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutDayCard(
    day: WorkoutDay,
    label: String,
    highlighted: Boolean,
    expanded: Boolean,
    onEditExercise: (LoggedExercise) -> Unit,
    onDeleteExercise: (LoggedExercise) -> Unit,
    onOpenReceipt: () -> Unit = {},
    showDeleteButtons: Boolean,
    modifier: Modifier = Modifier
) {
    val dateLabel = remember(day.dateIso) {
        runCatching { LocalDate.parse(day.dateIso) }.getOrNull()?.let(::shortDateLabel) ?: day.dateIso
    }
    val collapsedSummary = remember(day.exercises) {
        day.exercises.joinToString(" · ") { it.exerciseName }.ifEmpty { "Workout" }
    }

    ObsidianSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        featured = highlighted,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(
                    text = label,
                    color = if (highlighted) InkGold else InkMuted
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ObsidianPillBadge(
                        text = "Receipt",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        containerColor = if (highlighted) GoldAuraBright else ObsidianBase,
                        borderColor = if (highlighted) GoldLuminous.copy(alpha = 0.45f) else ObsidianHairline,
                        contentColor = InkGold,
                        onClick = onOpenReceipt
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${day.dayName}, $dateLabel",
                    fontFamily = OutfitFontFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = InkPrimary
                )
                Text(
                    text = "${day.durationMinutes} min",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkGold,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianPillBadge(text = "${day.exercises.size} lifts", contentColor = InkPrimary)
                ObsidianPillBadge(text = "${day.totalSets} sets", icon = Icons.Rounded.Bolt, contentColor = InkSecondary)
                if (day.totalVolume > 0) {
                    ObsidianPillBadge(
                        text = "${formatKgGrouped(day.totalVolume)} kg",
                        icon = Icons.Rounded.FitnessCenter,
                        containerColor = GoldAura,
                        borderColor = GoldLuminous.copy(alpha = 0.4f),
                        contentColor = InkGold
                    )
                }
            }

            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.85.dp)

                    day.exercises.forEach { ex ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(Shape14)
                                .background(ObsidianBase)
                                .border(HairlineSoftBorder, Shape14)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onEditExercise(ex) }
                                .padding(horizontal = 13.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.exerciseName,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val est1rm = formatKg(ex.estimated1RM)
                                    Text(
                                        text = if (ex.estimated1RM > 0) "${ex.equipment}  ·  1RM $est1rm kg" else ex.equipment,
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.5.sp,
                                            color = InkSecondary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val w = formatWeightInput(ex.maxWeightKg).ifEmpty { "0" }
                                    Text(
                                        text = "$w kg",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                    if (showDeleteButtons) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(StatusCrimson)
                                                .clickable { onDeleteExercise(ex) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Delete exercise",
                                                tint = InkPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Edit exercise",
                                            tint = InkMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (ex.sets.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ex.sets.forEach { s ->
                                        val setLabel = if (ex.hasPerSetWeightVariation) {
                                            val sw = formatWeightInput(ex.setWeight(s)).ifEmpty { "0" }
                                            "${sw}kg×${s.reps}"
                                        } else {
                                            "${s.reps} reps"
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(Shape8)
                                                .background(ObsidianSurface)
                                                .border(HairlineBorder, Shape8)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = setLabel,
                                                style = TextStyle(
                                                    fontFamily = OutfitFontFamily,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = InkPrimary,
                                                    fontFeatureSettings = TABULAR_NUMS
                                                )
                                            )
                                            Text(
                                                text = "R${s.repsInReserve}",
                                                style = TextStyle(
                                                    fontFamily = OutfitFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = InkMuted,
                                                    fontFeatureSettings = TABULAR_NUMS
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!expanded) {
                Text(
                    text = collapsedSummary,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.5.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
