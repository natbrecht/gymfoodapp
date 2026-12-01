package com.nathan.gymfoodapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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

@Composable
private fun ObsidianModalDialog(
    onDismiss: () -> Unit,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 20.dp,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    ObsidianDialogShell(
        onDismiss = onDismiss,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
        spacing = spacing,
        content = content
    )
}

@Composable
private fun DialogActionRow(
    confirmText: String,
    confirmEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    haptics: HapticsHelper?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CapsuleButton(
            text = "CANCEL",
            onClick = onDismiss,
            haptics = haptics,
            isPrimary = false,
            height = 46.dp,
            fontSize = 12.5.sp,
            shapeRadius = 14.dp,
            modifier = Modifier.weight(0.9f)
        )
        GoldPrimaryButton(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            height = 46.dp,
            fontSize = 12.5.sp,
            cornerRadius = 14.dp,
            haptics = haptics,
            modifier = Modifier.weight(1.1f)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkoutMenuScreen(
    workoutDate: LocalDate,
    workoutTimeRange: String,
    onDateAndTimeChange: (LocalDate, String) -> Unit,
    availableExercises: List<AvailableExercise>,
    loggedExercises: List<LoggedExercise>,
    historicalWorkouts: List<WorkoutSession> = emptyList(),
    routineTemplates: List<WorkoutRoutineTemplate> = emptyList(),
    onApplyRoutineTemplate: (WorkoutRoutineTemplate) -> Unit = {},
    onSaveRoutineTemplate: (String, List<RoutineExerciseItem>) -> Unit = { _, _ -> },
    onDeleteRoutineTemplate: (String) -> Unit = {},
    onSelectExercise: (AvailableExercise) -> Unit,
    onAddExerciseToMenu: (String, String, String) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onAddEquipmentOption: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onRemoveEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onSetDefaultEquipment: (String, String) -> Unit = { _, _ -> },
    onRenameEquipmentOption: (String, String, String) -> Unit = { _, _, _ -> },
    onMoveOrMergeMachine: (String, String, String, String, (Int) -> Unit) -> Unit = { _, _, _, _, cb -> cb(0) },
    onMergeEntireCategory: (String, String, Boolean, (Int) -> Unit) -> Unit = { _, _, _, cb -> cb(0) },
    workoutCategories: List<String> = listOf("Push", "Pull", "Arms", "Legs", "Core"),
    onMoveExerciseTile: (String, Int, List<String>) -> Unit = { _, _, _ -> },
    onSetExerciseCategories: (String, List<String>) -> Unit = { _, _ -> },
    onAddWorkoutCategory: (String, Set<String>) -> Unit = { _, _ -> },
    onUpdateWorkoutCategory: (String, String, Set<String>) -> Unit = { _, _, _ -> },
    onMoveWorkoutCategory: (String, Int) -> Unit = { _, _ -> },
    onDeleteWorkoutCategory: (String) -> Unit = {},
    onRestoreCanonicalMuscles: () -> Unit = {},
    onFinishWorkout: () -> Unit,
    onNavigateBack: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val effectiveTopCategories = remember(workoutCategories, availableExercises) {
        val base = workoutCategories.ifEmpty { listOf("Push", "Pull", "Arms", "Legs", "Core") }.toMutableList()
        availableExercises.flatMap { it.effectiveCategories }.forEach { cat ->
            if (!cat.equals("All", ignoreCase = true) && base.none { it.equals(cat, ignoreCase = true) }) {
                base.add(cat)
            }
        }
        base
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var newExerciseName by remember { mutableStateOf("") }
    var newExerciseEquipment by remember { mutableStateOf("Machine") }
    var newExerciseCategory by remember(effectiveTopCategories) {
        mutableStateOf(effectiveTopCategories.firstOrNull() ?: "Push")
    }
    var isDeleteModeActive by remember { mutableStateOf(false) }
    var isLayoutEditMode by remember { mutableStateOf(false) }

    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var showCreateTopCategoryDialog by remember { mutableStateOf(false) }
    var editingTopCategoryName by remember { mutableStateOf<String?>(null) }
    var movingCategoriesForExercise by remember { mutableStateOf<AvailableExercise?>(null) }

    var customizingExerciseName by remember { mutableStateOf<String?>(null) }
    var showSessionRecapDialog by remember { mutableStateOf(false) }
    var showSaveRoutineDialog by remember { mutableStateOf(false) }
    var routineToDelete by remember { mutableStateOf<WorkoutRoutineTemplate?>(null) }

    var showPickerTab by remember { mutableStateOf<Int?>(null) }

    val dayName = remember(workoutDate) { workoutDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH) }
    val dateSubtitle = remember(workoutDate) { shortDateLabel(workoutDate) }
    val currentStart = remember(workoutTimeRange) { TimeRange.parseStart(workoutTimeRange) ?: LocalTime.of(13, 30) }

    LaunchedEffect(effectiveTopCategories) {
        if (!selectedCategoryFilter.equals("All", ignoreCase = true) &&
            effectiveTopCategories.none { it.equals(selectedCategoryFilter, ignoreCase = true) }
        ) {
            selectedCategoryFilter = "All"
        }
    }

    val filteredExercises = remember(availableExercises, selectedCategoryFilter) {
        if (selectedCategoryFilter.equals("All", ignoreCase = true)) {
            availableExercises
        } else {
            availableExercises.filter { it.belongsToCategory(selectedCategoryFilter) }
        }
    }

    ObsidianBackdrop(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = "Workout Session",
                subtitle = if (isLayoutEditMode) "Layout edit mode active" else "Select muscle group to log sets",
                onBackClick = onNavigateBack,
                haptics = haptics,
                trailingAction = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ObsidianIconCircle(
                            icon = Icons.Rounded.SwapVert,
                            contentDescription = "Reorder Tiles",
                            active = isLayoutEditMode,
                            onClick = { isLayoutEditMode = !isLayoutEditMode },
                            haptics = haptics
                        )
                        ObsidianIconCircle(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Mode",
                            dangerActive = isDeleteModeActive,
                            onClick = { isDeleteModeActive = !isDeleteModeActive },
                            haptics = haptics
                        )
                    }
                }
            )

            ObsidianDeleteModeBanner(
                visible = isDeleteModeActive,
                message = "Delete mode active — tap red icons to remove tiles",
                onDone = { isDeleteModeActive = false }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp)
            ) {
                // Date & Time Pill Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeaderPickerPill(
                        icon = Icons.Rounded.CalendarToday,
                        contentDescription = "Pick Date & Time",
                        text = "$dayName, $dateSubtitle",
                        onClick = {
                            haptics?.subtleClick()
                            showPickerTab = 0
                        },
                        modifier = Modifier.weight(1.15f)
                    )
                    HeaderPickerPill(
                        icon = Icons.Rounded.Schedule,
                        contentDescription = "Pick Time",
                        text = workoutTimeRange,
                        onClick = {
                            haptics?.subtleClick()
                            showPickerTab = 1
                        },
                        modifier = Modifier.weight(0.85f)
                    )
                }

                showPickerTab?.let { tab ->
                    AppUnifiedDateTimePickerDialog(
                        initialDate = workoutDate,
                        initialTime = currentStart,
                        initialTab = tab,
                        onConfirm = { date, time ->
                            onDateAndTimeChange(date, TimeRange.withNewStart(workoutTimeRange, time))
                            showPickerTab = null
                            haptics?.successBuzz()
                        },
                        onDismiss = { showPickerTab = null },
                        haptics = haptics
                    )
                }

                // Active Workout Live Progress HUD
                AnimatedVisibility(
                    visible = loggedExercises.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val totalSets = remember(loggedExercises) { loggedExercises.sumOf { it.sets.size } }
                    val totalVol = remember(loggedExercises) { loggedExercises.sumOf { ex -> ex.totalVolume } }
                    ObsidianSurfaceCard(
                        featured = true,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 11.dp),
                        onClick = {
                            haptics?.subtleClick()
                            showSessionRecapDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(StatusEmerald)
                                )
                                Text(
                                    text = "${loggedExercises.size} lifts  ·  $totalSets sets  ·  $totalVol kg",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = InkGold,
                                        fontFeatureSettings = TABULAR_NUMS
                                    )
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Receipt",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkPrimary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = GoldLuminous,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Category Filter Tabs Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allCategoriesWithAll = remember(effectiveTopCategories) {
                        listOf("All") + effectiveTopCategories
                    }
                    allCategoriesWithAll.forEachIndexed { catIdx, categoryName ->
                        val isAll = categoryName.equals("All", ignoreCase = true)
                        val isSelected = selectedCategoryFilter.equals(categoryName, ignoreCase = true)
                        val count = if (isAll) {
                            availableExercises.size
                        } else {
                            availableExercises.count { it.belongsToCategory(categoryName) }
                        }
                        val chipShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (isSelected) GoldAuraBright else ObsidianSurface)
                                .border(
                                    if (isSelected) BorderStroke(1.1.dp, GoldChampagneRimBrush)
                                    else BorderStroke(0.85.dp, ObsidianHairline),
                                    chipShape
                                )
                                .combinedClickable(
                                    onClick = {
                                        haptics?.subtleClick()
                                        if (isLayoutEditMode && !isAll && isSelected) {
                                            editingTopCategoryName = categoryName
                                        } else {
                                            selectedCategoryFilter = categoryName
                                        }
                                    },
                                    onLongClick = {
                                        haptics?.favoriteHold()
                                        if (!isAll) {
                                            editingTopCategoryName = categoryName
                                        } else {
                                            isLayoutEditMode = !isLayoutEditMode
                                        }
                                    }
                                )
                                .padding(horizontal = if (isLayoutEditMode && !isAll) 9.dp else 12.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isLayoutEditMode && !isAll && catIdx > 1) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronLeft,
                                        contentDescription = "Move Left",
                                        tint = GoldLuminous,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                haptics?.subtleClick()
                                                onMoveWorkoutCategory(categoryName, -1)
                                            }
                                    )
                                }
                                Text(
                                    text = "$categoryName ($count)",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) InkGold else InkSecondary,
                                        fontFeatureSettings = TABULAR_NUMS
                                    )
                                )
                                if (isLayoutEditMode && !isAll) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit Group",
                                        tint = GoldLuminous,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clickable {
                                                haptics?.subtleClick()
                                                editingTopCategoryName = categoryName
                                            }
                                    )
                                }
                                if (isLayoutEditMode && !isAll && catIdx < allCategoriesWithAll.lastIndex) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Move Right",
                                        tint = GoldLuminous,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                haptics?.subtleClick()
                                                onMoveWorkoutCategory(categoryName, 1)
                                            }
                                    )
                                }
                            }
                        }
                    }

                    val actionChipShape = RoundedCornerShape(12.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(actionChipShape)
                            .background(ObsidianSurfaceHigh)
                            .border(BorderStroke(0.85.dp, ObsidianBevelRimBrush), actionChipShape)
                            .clickable {
                                haptics?.subtleClick()
                                showCreateTopCategoryDialog = true
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = GoldLuminous, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Group",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkGold
                        )
                    }
                }

                // Layout Edit Mode Helper Banner
                AnimatedVisibility(
                    visible = isLayoutEditMode,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val bannerShape = RoundedCornerShape(13.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(bannerShape)
                            .background(GoldAura)
                            .border(BorderStroke(0.95.dp, GoldChampagneRimBrush), bannerShape)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tap arrows to reorder tiles · tap a tile to assign groups",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkGold,
                            modifier = Modifier.weight(1f)
                        )
                        if (!selectedCategoryFilter.equals("All", ignoreCase = true)) {
                            ObsidianPillBadge(
                                text = "Edit $selectedCategoryFilter",
                                icon = Icons.Rounded.Edit,
                                containerColor = ObsidianBase,
                                borderColor = GoldLuminous.copy(alpha = 0.5f),
                                contentColor = InkGold,
                                onClick = {
                                    haptics?.subtleClick()
                                    editingTopCategoryName = selectedCategoryFilter
                                }
                            )
                        }
                    }
                }

                // Routines Carousel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(16.dp)
                    )

                    routineTemplates.forEach { template ->
                        val chipShape = RoundedCornerShape(10.dp)
                        val allLoaded = template.exercises.isNotEmpty() && template.exercises.all { item ->
                            loggedExercises.any { it.exerciseName.equals(item.exerciseName, ignoreCase = true) }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (allLoaded) GoldAuraBright else ObsidianBase)
                                .border(
                                    if (allLoaded) BorderStroke(1.dp, GoldChampagneRimBrush)
                                    else BorderStroke(0.8.dp, ObsidianHairline),
                                    chipShape
                                )
                                .combinedClickable(
                                    onClick = {
                                        haptics?.successBuzz()
                                        onApplyRoutineTemplate(template)
                                    },
                                    onLongClick = {
                                        haptics?.heavyDeleteImpact()
                                        routineToDelete = template
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (allLoaded) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = GoldLuminous, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = "${template.name} (${template.exercises.size})",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (allLoaded) InkGold else InkPrimary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurface)
                            .border(BorderStroke(0.8.dp, ObsidianHairline), RoundedCornerShape(10.dp))
                            .clickable {
                                haptics?.subtleClick()
                                showSaveRoutineDialog = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = GoldLuminous, modifier = Modifier.size(13.dp))
                        Text(
                            text = if (loggedExercises.isNotEmpty()) "Save Routine" else "New Routine",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkGold
                        )
                    }
                }

                // 2-Column Sculpted Muscle Grid
                val visibleIds = remember(filteredExercises) { filteredExercises.map { it.id } }
                val loggedByExercise = remember(loggedExercises) {
                    loggedExercises.groupBy { it.exerciseName.lowercase(Locale.ROOT) }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(
                        items = filteredExercises,
                        key = { _, it -> it.id },
                        contentType = { _, _ -> "exercise_tile" }
                    ) { indexInGrid, exercise ->
                        val loggedForMuscle = loggedByExercise[exercise.name.lowercase(Locale.ROOT)].orEmpty()
                        DeletableItem(
                            onDelete = { onDeleteExercise(exercise.id) },
                            showDeleteButton = isDeleteModeActive,
                            haptics = haptics
                        ) {
                            ExerciseTile(
                                exercise = exercise,
                                loggedExercisesForMuscle = loggedForMuscle,
                                isLayoutEditMode = isLayoutEditMode,
                                canMoveEarlier = indexInGrid > 0,
                                canMoveLater = indexInGrid in 0 until visibleIds.lastIndex,
                                onMoveEarlier = {
                                    haptics?.subtleClick()
                                    onMoveExerciseTile(exercise.id, -1, visibleIds)
                                },
                                onMoveLater = {
                                    haptics?.subtleClick()
                                    onMoveExerciseTile(exercise.id, 1, visibleIds)
                                },
                                onEditCategories = {
                                    haptics?.subtleClick()
                                    movingCategoriesForExercise = exercise
                                },
                                onClick = {
                                    if (isLayoutEditMode) {
                                        haptics?.subtleClick()
                                        movingCategoriesForExercise = exercise
                                    } else {
                                        haptics?.standardClick()
                                        onSelectExercise(exercise)
                                    }
                                },
                                onCustomizeMachines = {
                                    haptics?.subtleClick()
                                    customizingExerciseName = exercise.name
                                }
                            )
                        }
                    }
                }
            }

            // Sticky Ergonomic Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianVoid)
                    .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), RoundedCornerShape(0.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianSecondaryButton(
                    text = "ADD MUSCLE",
                    icon = Icons.Rounded.Add,
                    onClick = { showAddDialog = true },
                    height = 52.dp,
                    fontSize = 12.5.sp,
                    haptics = haptics,
                    modifier = Modifier.weight(0.9f)
                )

                GoldPrimaryButton(
                    text = if (loggedExercises.isNotEmpty()) "FINISH (${loggedExercises.size})" else "DONE",
                    icon = Icons.Rounded.Check,
                    height = 52.dp,
                    fontSize = 13.5.sp,
                    haptics = haptics,
                    onClick = {
                        if (loggedExercises.isNotEmpty()) {
                            haptics?.successBuzz()
                            showSessionRecapDialog = true
                        } else {
                            onFinishWorkout()
                        }
                    },
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }

    // Dialogs (preserved 100% functionality with Obsidian Atelier polish)
    val activeCustomizingExercise = remember(availableExercises, customizingExerciseName) {
        customizingExerciseName?.let { target ->
            availableExercises.find { it.name.equals(target, ignoreCase = true) }
        }
    }
    if (activeCustomizingExercise != null) {
        CustomizeMuscleMachinesDialog(
            exercise = activeCustomizingExercise,
            allExercises = availableExercises,
            historicalWorkouts = historicalWorkouts,
            topCategories = effectiveTopCategories,
            onSetExerciseCategories = { cats ->
                onSetExerciseCategories(activeCustomizingExercise.id, cats)
            },
            onAddMachine = { machineName, makeDefault ->
                onAddEquipmentOption(activeCustomizingExercise.name, machineName, makeDefault)
            },
            onRemoveMachine = { machineName ->
                onRemoveEquipmentOption(activeCustomizingExercise.name, machineName)
            },
            onSetDefaultMachine = { machineName ->
                onSetDefaultEquipment(activeCustomizingExercise.name, machineName)
            },
            onRenameMachine = { oldName, newName ->
                onRenameEquipmentOption(activeCustomizingExercise.name, oldName, newName)
            },
            onMoveOrMergeMachine = { srcMachine, dstMuscle, dstMachine, onDone ->
                onMoveOrMergeMachine(activeCustomizingExercise.name, srcMachine, dstMuscle, dstMachine, onDone)
            },
            onMergeEntireCategory = { dstMuscle, deleteSource, onDone ->
                onMergeEntireCategory(activeCustomizingExercise.name, dstMuscle, deleteSource) { count ->
                    onDone(count)
                    if (deleteSource) {
                        customizingExerciseName = null
                    }
                }
            },
            onSelectAndLogWithMachine = { chosenMachine ->
                onSetDefaultEquipment(activeCustomizingExercise.name, chosenMachine)
                customizingExerciseName = null
                onSelectExercise(activeCustomizingExercise.copy(defaultEquipment = chosenMachine))
            },
            onDismiss = { customizingExerciseName = null },
            haptics = haptics
        )
    }

    if (showCreateTopCategoryDialog || editingTopCategoryName != null) {
        val initialCatName = editingTopCategoryName ?: ""
        val isCreating = editingTopCategoryName == null
        ManageTopCategoryDialog(
            initialCategoryName = initialCatName,
            isNewCategory = isCreating,
            allExercises = availableExercises,
            canDelete = !isCreating && effectiveTopCategories.size > 1,
            onSave = { finalCategoryName, selectedMuscleIds ->
                if (isCreating) {
                    onAddWorkoutCategory(finalCategoryName, selectedMuscleIds)
                    selectedCategoryFilter = finalCategoryName
                } else {
                    onUpdateWorkoutCategory(initialCatName, finalCategoryName, selectedMuscleIds)
                    if (selectedCategoryFilter.equals(initialCatName, ignoreCase = true)) {
                        selectedCategoryFilter = finalCategoryName
                    }
                }
                showCreateTopCategoryDialog = false
                editingTopCategoryName = null
                haptics?.successBuzz()
            },
            onDeleteCategory = {
                if (!isCreating) {
                    onDeleteWorkoutCategory(initialCatName)
                    if (selectedCategoryFilter.equals(initialCatName, ignoreCase = true)) {
                        selectedCategoryFilter = "All"
                    }
                }
                showCreateTopCategoryDialog = false
                editingTopCategoryName = null
                haptics?.favoriteHold()
            },
            onRestoreDefaultMuscles = {
                onRestoreCanonicalMuscles()
                haptics?.successBuzz()
            },
            onDismiss = {
                showCreateTopCategoryDialog = false
                editingTopCategoryName = null
            },
            haptics = haptics
        )
    }

    movingCategoriesForExercise?.let { movingCategoriesSnapshot ->
        val currentEx = availableExercises.find { it.id == movingCategoriesSnapshot.id } ?: movingCategoriesSnapshot
        AssignMuscleCategoriesDialog(
            exercise = currentEx,
            topCategories = effectiveTopCategories,
            onSaveCategories = { chosenCategories ->
                onSetExerciseCategories(currentEx.id, chosenCategories)
                movingCategoriesForExercise = null
                haptics?.successBuzz()
            },
            onOpenMachineCustomizer = {
                val exName = currentEx.name
                movingCategoriesForExercise = null
                customizingExerciseName = exName
            },
            onDismiss = { movingCategoriesForExercise = null },
            haptics = haptics
        )
    }

    if (showSessionRecapDialog && loggedExercises.isNotEmpty()) {
        val durationMin = (TimeRange.durationMinutes(workoutTimeRange) ?: 60L).toInt()
        val recap = remember(loggedExercises, workoutDate, workoutTimeRange, historicalWorkouts) {
            buildWorkoutSessionRecap(
                dateIso = workoutDate.toString(),
                dayName = dayName,
                timeRange = workoutTimeRange,
                durationMinutes = durationMin,
                exercises = loggedExercises,
                historicalWorkouts = historicalWorkouts
            )
        }
        WorkoutSessionRecapDialog(
            recap = recap,
            isFinishConfirmation = true,
            onConfirmFinish = {
                showSessionRecapDialog = false
                onFinishWorkout()
            },
            onDismiss = { showSessionRecapDialog = false },
            haptics = haptics
        )
    }

    if (showSaveRoutineDialog) {
        SaveWorkoutRoutineDialog(
            availableExercises = availableExercises,
            loggedExercises = loggedExercises,
            onSave = { name, items ->
                onSaveRoutineTemplate(name, items)
                showSaveRoutineDialog = false
                haptics?.successBuzz()
            },
            onDismiss = { showSaveRoutineDialog = false },
            haptics = haptics
        )
    }

    routineToDelete?.let { target ->
        ObsidianModalDialog(onDismiss = { routineToDelete = null }) {
            ObsidianEyebrow(text = "Delete Routine", icon = Icons.Rounded.DeleteOutline, color = StatusCrimson)
            Text(
                text = "Remove \"${target.name}\"?",
                fontFamily = OutfitFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
            Text(
                text = "This removes the saved routine (${target.exercises.size} exercises). Your workout history will not be affected.",
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                color = InkSecondary
            )
            DialogActionRow(
                confirmText = "DELETE",
                onDismiss = { routineToDelete = null },
                onConfirm = {
                    onDeleteRoutineTemplate(target.id)
                    routineToDelete = null
                    haptics?.heavyDeleteImpact()
                },
                haptics = haptics
            )
        }
    }

    if (showAddDialog) {
        ObsidianModalDialog(onDismiss = { showAddDialog = false }) {
            ObsidianEyebrow(text = "Exercise Library", icon = Icons.Rounded.Add)
            Text(
                text = "Add Muscle Group",
                fontFamily = OutfitFontFamily,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
            OutlinedTextField(
                value = newExerciseName,
                onValueChange = { newExerciseName = it },
                label = { Text("Muscle Group / Exercise (e.g. Chest)", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newExerciseEquipment,
                onValueChange = { newExerciseEquipment = it },
                label = { Text("Default Machine / Style", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "TOP CATEGORY GROUP",
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = InkSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                effectiveTopCategories.forEach { catLabel ->
                    val selected = newExerciseCategory.equals(catLabel, ignoreCase = true)
                    val pillShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (selected) GoldAuraBright else ObsidianBase)
                            .border(
                                if (selected) BorderStroke(0.95.dp, GoldChampagneRimBrush) else BorderStroke(0.95.dp, ObsidianHairline),
                                pillShape
                            )
                            .clickable {
                                haptics?.subtleClick()
                                newExerciseCategory = catLabel
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = catLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) InkGold else InkSecondary
                        )
                    }
                }
            }

            ObsidianSecondaryButton(
                text = "Restore Default Muscle Groups",
                icon = Icons.Rounded.RestartAlt,
                goldAccent = true,
                onClick = {
                    onRestoreCanonicalMuscles()
                    showAddDialog = false
                    haptics?.successBuzz()
                },
                height = 42.dp,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            DialogActionRow(
                confirmText = "ADD",
                confirmEnabled = newExerciseName.isNotBlank(),
                onDismiss = { showAddDialog = false },
                onConfirm = {
                    if (newExerciseName.isNotBlank()) {
                        onAddExerciseToMenu(
                            newExerciseName.trim(),
                            newExerciseEquipment.trim().ifBlank { "Machine" },
                            newExerciseCategory
                        )
                        newExerciseName = ""
                        newExerciseEquipment = "Machine"
                        showAddDialog = false
                        haptics?.successBuzz()
                    }
                },
                haptics = haptics
            )
        }
    }
}

@Composable
private fun HeaderPickerPill(
    icon: ImageVector,
    contentDescription: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(ObsidianSurface)
            .border(BorderStroke(0.9.dp, ObsidianBevelRimBrush), pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = GoldLuminous,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoveArrowBtn(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) GoldAuraBright else ObsidianBase.copy(alpha = 0.5f))
            .border(
                BorderStroke(0.85.dp, if (enabled) GoldLuminous.copy(alpha = 0.6f) else ObsidianHairline),
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) InkGold else InkMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseTile(
    exercise: AvailableExercise,
    loggedExercisesForMuscle: List<LoggedExercise>,
    isLayoutEditMode: Boolean = false,
    canMoveEarlier: Boolean = false,
    canMoveLater: Boolean = false,
    onMoveEarlier: () -> Unit = {},
    onMoveLater: () -> Unit = {},
    onEditCategories: () -> Unit = {},
    onClick: () -> Unit,
    onCustomizeMachines: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLogged = loggedExercisesForMuscle.isNotEmpty()
    val surfaceBrush = if (isLogged || isLayoutEditMode) ObsidianHeroSurfaceBrush else ObsidianSlabSurfaceBrush
    val borderStroke = if (isLogged || isLayoutEditMode) FeaturedGoldBorder else StandardBevelBorder
    val stylesCount = exercise.effectiveEquipmentOptions.size
    val categoriesBadgeText = remember(exercise.categories, exercise.bodyRegion) {
        exercise.effectiveCategories.joinToString(" · ")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isLayoutEditMode) 104.dp else 94.dp)
            .clip(Shape18)
            .background(surfaceBrush)
            .border(borderStroke, Shape18)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onCustomizeMachines
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (isLayoutEditMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoveArrowBtn(Icons.Rounded.ChevronLeft, "Move Earlier", canMoveEarlier, onMoveEarlier)
                Text(
                    text = "MOVE",
                    fontFamily = OutfitFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkMuted,
                    letterSpacing = 1.sp
                )
                MoveArrowBtn(Icons.Rounded.ChevronRight, "Move Later", canMoveLater, onMoveLater)
            }

            Text(
                text = exercise.name,
                fontFamily = OutfitFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = InkGold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 4.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBase)
                    .border(BorderStroke(0.8.dp, GoldLuminous.copy(alpha = 0.4f)), RoundedCornerShape(8.dp))
                    .clickable(onClick = onEditCategories)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = GoldLuminous, modifier = Modifier.size(11.dp))
                Text(
                    text = categoriesBadgeText,
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            // Top Row: Logged badge (left) + Tune icon (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLogged) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(GoldMetallicFillBrush)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Logged",
                            tint = InkOnGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else {
                    Text(
                        text = "$stylesCount styles",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkMuted,
                            fontFeatureSettings = TABULAR_NUMS
                        )
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(ObsidianBase.copy(alpha = 0.8f))
                        .border(BorderStroke(0.7.dp, ObsidianHairline), CircleShape)
                        .clickable(onClick = onCustomizeMachines)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Customize Machines",
                        tint = if (isLogged) GoldLuminous else InkSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Bottom Content: Muscle Name + Status / Default Machine
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = exercise.name,
                    fontFamily = OutfitFontFamily,
                    fontSize = 15.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLogged) InkGold else InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isLogged) {
                    val totalSets = loggedExercisesForMuscle.sumOf { it.sets.size }
                    val maxW = loggedExercisesForMuscle.maxOf { it.maxWeightKg }
                    val weightStr = formatWeightInput(maxW).ifEmpty { "0" }
                    Text(
                        text = "$totalSets sets  ·  ${weightStr}kg",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusEmerald,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = exercise.resolvedDefaultEquipment,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CustomizeMuscleMachinesDialog(
    exercise: AvailableExercise,
    allExercises: List<AvailableExercise> = emptyList(),
    historicalWorkouts: List<WorkoutSession> = emptyList(),
    topCategories: List<String> = emptyList(),
    onSetExerciseCategories: ((List<String>) -> Unit)? = null,
    onAddMachine: (String, Boolean) -> Unit,
    onRemoveMachine: (String) -> Unit,
    onSetDefaultMachine: (String) -> Unit,
    onRenameMachine: (String, String) -> Unit,
    onMoveOrMergeMachine: (sourceMachine: String, targetMuscle: String, targetMachine: String, onDone: (Int) -> Unit) -> Unit = { _, _, _, cb -> cb(0) },
    onMergeEntireCategory: (targetMuscle: String, deleteSourceCategory: Boolean, onDone: (Int) -> Unit) -> Unit = { _, _, cb -> cb(0) },
    onSelectAndLogWithMachine: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    var newMachineText by remember { mutableStateOf("") }
    var renamingTarget by remember { mutableStateOf<String?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var movingOrMergingMachine by remember { mutableStateOf<String?>(null) }
    var showMergeCategoryDialog by remember { mutableStateOf(false) }
    var migrationFeedback by remember { mutableStateOf<String?>(null) }

    val (options, sessionCountByMachine) = remember(exercise, historicalWorkouts) {
        val counts = mutableMapOf<String, Int>()
        val historicalMachines = mutableListOf<String>()
        historicalWorkouts.forEach { session ->
            val seenInSession = mutableSetOf<String>()
            session.exercises.forEach { ex ->
                if (ex.exerciseName.equals(exercise.name, ignoreCase = true)) {
                    val trimmed = ex.equipment.trim()
                    if (trimmed.isNotEmpty()) {
                        historicalMachines.add(trimmed)
                        val key = trimmed.lowercase()
                        if (seenInSession.add(key)) {
                            counts[key] = (counts[key] ?: 0) + 1
                        }
                    }
                }
            }
        }
        val mergedOptions = (exercise.effectiveEquipmentOptions + historicalMachines).distinctBy { it.lowercase() }
        mergedOptions to counts
    }
    val currentDefault = exercise.resolvedDefaultEquipment

    ObsidianModalDialog(onDismiss = onDismiss, contentPadding = 20.dp, spacing = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ObsidianEyebrow(text = "Dedicated Machines", icon = Icons.Rounded.Tune)
                Text(
                    text = exercise.name,
                    fontFamily = OutfitFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            ObsidianIconCircle(
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                onClick = onDismiss,
                size = 34.dp,
                iconSize = 18.dp
            )
        }

        if (topCategories.isNotEmpty() && onSetExerciseCategories != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CATEGORY GROUP",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkMuted,
                    letterSpacing = 1.1.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val activeCats = exercise.effectiveCategories
                    topCategories.forEach { catName ->
                        val isAssigned = activeCats.any { it.equals(catName, ignoreCase = true) }
                        val chipShape = RoundedCornerShape(9.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (isAssigned) GoldAuraBright else ObsidianBase)
                                .border(
                                    if (isAssigned) BorderStroke(0.9.dp, GoldChampagneRimBrush) else BorderStroke(0.9.dp, ObsidianHairline),
                                    chipShape
                                )
                                .clickable {
                                    haptics?.subtleClick()
                                    val updatedCats = if (isAssigned && activeCats.size > 1) {
                                        activeCats.filterNot { it.equals(catName, ignoreCase = true) }
                                    } else if (!isAssigned) {
                                        listOf(catName)
                                    } else {
                                        activeCats
                                    }
                                    onSetExerciseCategories(updatedCats)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = catName,
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isAssigned) InkGold else InkSecondary
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Star sets default · edit renames · Move/Merge migrates history seamlessly.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        migrationFeedback?.let { feedback ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusEmeraldBg)
                    .border(BorderStroke(0.9.dp, StatusEmerald.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = feedback,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StatusEmerald
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newMachineText,
                onValueChange = { if (it.length <= 42) newMachineText = it },
                label = { Text("Add machine / style", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GoldMetallicFillBrush)
                    .clickable {
                        val trimmed = newMachineText.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddMachine(trimmed, false)
                            newMachineText = ""
                            haptics?.successBuzz()
                        }
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add Machine",
                    tint = InkOnGold,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(options, key = { it }) { opt ->
                val isDefault = opt.equals(currentDefault, ignoreCase = true)
                val logsCount = sessionCountByMachine[opt.lowercase()] ?: 0
                val rowShape = RoundedCornerShape(14.dp)

                if (renamingTarget?.equals(opt, ignoreCase = true) == true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(ObsidianBase)
                            .border(BorderStroke(1.dp, GoldChampagneRimBrush), rowShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = renameDraft,
                            onValueChange = { if (it.length <= 42) renameDraft = it },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = goldTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "SAVE",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkGold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (renameDraft.isNotBlank()) {
                                        onRenameMachine(opt, renameDraft.trim())
                                        haptics?.successBuzz()
                                    }
                                    renamingTarget = null
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isDefault) GoldAura else ObsidianBase)
                            .border(
                                if (isDefault) BorderStroke(0.9.dp, GoldChampagneRimBrush) else BorderStroke(0.9.dp, ObsidianHairline),
                                rowShape
                            )
                            .clickable {
                                if (onSelectAndLogWithMachine != null) {
                                    haptics?.standardClick()
                                    onSelectAndLogWithMachine(opt)
                                } else {
                                    haptics?.subtleClick()
                                    onSetDefaultMachine(opt)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Set Default",
                                tint = if (isDefault) GoldLuminous else InkMuted,
                                modifier = Modifier
                                    .size(19.dp)
                                    .clickable {
                                        haptics?.subtleClick()
                                        onSetDefaultMachine(opt)
                                    }
                            )
                            Column {
                                Text(
                                    text = opt,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = if (isDefault) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isDefault) InkGold else InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subParts = buildList {
                                    if (isDefault) add("Default")
                                    add(if (logsCount == 1) "1 session" else "$logsCount sessions")
                                }
                                Text(
                                    text = subParts.joinToString(" · "),
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (logsCount > 0 || isDefault) InkGold.copy(alpha = 0.8f) else InkMuted
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ObsidianPillBadge(
                                text = "Move",
                                icon = Icons.Rounded.SwapHoriz,
                                contentColor = InkGold,
                                onClick = {
                                    haptics?.subtleClick()
                                    movingOrMergingMachine = opt
                                }
                            )

                            IconButton(
                                onClick = {
                                    haptics?.subtleClick()
                                    renamingTarget = opt
                                    renameDraft = opt
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename Machine",
                                    tint = InkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (options.size > 1) {
                                IconButton(
                                    onClick = {
                                        haptics?.favoriteHold()
                                        onRemoveMachine(opt)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete Machine",
                                        tint = StatusCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (allExercises.size > 1) {
            ObsidianSecondaryButton(
                text = "Merge Entire \"${exercise.name}\" Category...",
                icon = Icons.AutoMirrored.Rounded.MergeType,
                goldAccent = true,
                onClick = { showMergeCategoryDialog = true },
                height = 42.dp,
                fontSize = 12.sp,
                haptics = haptics,
                modifier = Modifier.fillMaxWidth()
            )
        }

        GoldPrimaryButton(
            text = "DONE",
            onClick = onDismiss,
            haptics = haptics,
            height = 46.dp,
            fontSize = 13.5.sp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }

    movingOrMergingMachine?.let { srcMachine ->
        MoveOrMergeMachineDialog(
            sourceMuscleName = exercise.name,
            sourceMachineName = srcMachine,
            allExercises = allExercises.ifEmpty { listOf(exercise) },
            historicalWorkouts = historicalWorkouts,
            onConfirmMoveOrMerge = { targetMuscle, targetMachine ->
                onMoveOrMergeMachine(srcMachine, targetMuscle, targetMachine) { migratedCount ->
                    migrationFeedback = if (targetMuscle.equals(exercise.name, ignoreCase = true)) {
                        "Merged \"$srcMachine\" into \"$targetMachine\" ($migratedCount sessions unified)"
                    } else if (targetMachine.equals(srcMachine, ignoreCase = true)) {
                        "Moved \"$srcMachine\" to $targetMuscle ($migratedCount sessions migrated)"
                    } else {
                        "Merged \"$srcMachine\" into $targetMuscle · \"$targetMachine\" ($migratedCount sessions)"
                    }
                }
                movingOrMergingMachine = null
                haptics?.successBuzz()
            },
            onDismiss = { movingOrMergingMachine = null },
            haptics = haptics
        )
    }

    if (showMergeCategoryDialog) {
        MergeEntireCategoryDialog(
            sourceMuscleName = exercise.name,
            allExercises = allExercises,
            historicalWorkouts = historicalWorkouts,
            onConfirmMergeCategory = { targetMuscle, deleteSource ->
                onMergeEntireCategory(targetMuscle, deleteSource) { migratedCount ->
                    migrationFeedback = "Merged all ${exercise.name} machines & $migratedCount sessions into $targetMuscle"
                }
                showMergeCategoryDialog = false
                haptics?.successBuzz()
            },
            onDismiss = { showMergeCategoryDialog = false },
            haptics = haptics
        )
    }
}

@Composable
private fun RowScope.RecapStatBox(
    weight: Float,
    label: String,
    valueText: String,
    subText: String?,
    isGoldHighlighted: Boolean = false,
    hasSubtleGoldBorder: Boolean = false,
    valueColor: Color = InkPrimary,
    subTextColor: Color = InkSecondary
) {
    val statShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .weight(weight)
            .clip(statShape)
            .background(if (isGoldHighlighted) GoldAuraBright else ObsidianBase)
            .border(
                when {
                    isGoldHighlighted -> BorderStroke(1.dp, GoldChampagneRimBrush)
                    hasSubtleGoldBorder -> BorderStroke(0.9.dp, GoldLuminous.copy(alpha = 0.45f))
                    else -> BorderStroke(0.8.dp, ObsidianHairline)
                },
                statShape
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = if (isGoldHighlighted) InkGold else InkMuted
        )
        Text(
            text = valueText,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                fontFeatureSettings = TABULAR_NUMS
            ),
            modifier = Modifier.padding(top = 2.dp)
        )
        if (subText != null) {
            Text(
                text = subText,
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    fontWeight = if (hasSubtleGoldBorder) FontWeight.SemiBold else FontWeight.Normal,
                    color = subTextColor,
                    fontFeatureSettings = TABULAR_NUMS
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WorkoutSessionRecapDialog(
    recap: WorkoutSessionRecap,
    isFinishConfirmation: Boolean,
    onConfirmFinish: () -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    ObsidianModalDialog(
        onDismiss = onDismiss,
        cornerRadius = 26.dp,
        contentPadding = 20.dp,
        spacing = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ObsidianEyebrow(text = "Session Receipt", icon = Icons.AutoMirrored.Rounded.ReceiptLong)
            Text(
                text = "${recap.dayName} · ${shortDateLabel(recap.dateIso)}",
                fontFamily = OutfitFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = "${recap.timeRange}  ·  ${recap.durationMinutes} min",
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.5.sp,
                    color = InkSecondary,
                    fontFeatureSettings = TABULAR_NUMS
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val delta = recap.volumeDeltaKg
            val deltaText = delta?.let { "${if (it >= 0) "+" else ""}$it kg vs last" }
            RecapStatBox(
                weight = 1.2f,
                label = "VOLUME",
                valueText = "${recap.totalVolumeKg} kg",
                subText = deltaText,
                hasSubtleGoldBorder = true,
                valueColor = InkGold,
                subTextColor = if (delta != null && delta >= 0) StatusEmerald else InkSecondary
            )
            RecapStatBox(
                weight = 0.9f,
                label = "SETS",
                valueText = "${recap.totalSets}",
                subText = "${recap.totalReps} reps"
            )
            val prCount = recap.prAchievements.size
            RecapStatBox(
                weight = 0.9f,
                label = "NEW PRs",
                valueText = "$prCount",
                subText = if (prCount > 0) "Beaten" else "Solid",
                isGoldHighlighted = prCount > 0,
                valueColor = if (prCount > 0) InkGold else InkPrimary,
                subTextColor = if (prCount > 0) InkGold else InkSecondary
            )
        }

        if (recap.prAchievements.isNotEmpty()) {
            val prBoxShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(prBoxShape)
                    .background(GoldAura)
                    .border(BorderStroke(1.dp, GoldChampagneRimBrush), prBoxShape)
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ObsidianEyebrow(text = "Personal Records Unlocked", icon = Icons.Rounded.EmojiEvents)
                recap.prAchievements.forEach { pr ->
                    val details = buildList {
                        if (pr.isWeightPr) {
                            val prevStr = if (pr.prevMaxWeightKg > 0) " (prev ${formatKg(pr.prevMaxWeightKg)})" else ""
                            add("Max ${formatKg(pr.newMaxWeightKg)}kg$prevStr")
                        }
                        if (pr.is1RmPr) {
                            add("1RM ${String.format(Locale.ENGLISH, "%.1f", pr.newEst1RM)}kg")
                        }
                    }.joinToString(" · ")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pr.exerciseName} (${pr.equipment})",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = details,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                    }
                }
            }
        }

        if (recap.muscleGroupSetCounts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                recap.muscleGroupSetCounts.forEach { (muscle, setCnt) ->
                    ObsidianPillBadge(
                        text = "$muscle: $setCnt sets",
                        containerColor = ObsidianBase,
                        borderColor = ObsidianHairline,
                        contentColor = InkGold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 190.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(recap.exercises) { ex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBase)
                        .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.exerciseName,
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary
                        )
                        Text(
                            text = ex.equipment,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                    val repsJoined = ex.sets.joinToString("/") { it.reps.toString() }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${formatKg(ex.maxWeightKg)} kg × ($repsJoined)",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                        Text(
                            text = "${ex.totalVolume} kg vol",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                color = InkMuted,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                    }
                }
            }
        }

        if (isFinishConfirmation) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "KEEP LOGGING",
                    onClick = onDismiss,
                    haptics = haptics,
                    isPrimary = false,
                    height = 48.dp,
                    fontSize = 12.sp,
                    shapeRadius = 14.dp,
                    modifier = Modifier.weight(0.95f)
                )
                GoldPrimaryButton(
                    text = "SAVE & FINISH",
                    icon = Icons.Rounded.Check,
                    onClick = onConfirmFinish,
                    haptics = haptics,
                    height = 48.dp,
                    fontSize = 12.5.sp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1.15f)
                )
            }
        } else {
            GoldPrimaryButton(
                text = "CLOSE RECEIPT",
                onClick = onDismiss,
                haptics = haptics,
                height = 46.dp,
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SaveWorkoutRoutineDialog(
    availableExercises: List<AvailableExercise>,
    loggedExercises: List<LoggedExercise>,
    onSave: (String, List<RoutineExerciseItem>) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    var routineName by remember { mutableStateOf("") }
    val selectedMuscles = remember {
        mutableStateListOf<String>().apply {
            loggedExercises.forEach { add(it.exerciseName) }
        }
    }

    ObsidianModalDialog(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Workout Routine", icon = Icons.Rounded.BookmarkAdd)
        Text(
            text = "Save Routine Template",
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Text(
            text = "Tap a saved routine anytime to pre-load its exercises and last working weights.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        OutlinedTextField(
            value = routineName,
            onValueChange = { if (it.length <= 28) routineName = it },
            label = { Text("Routine Name (e.g. Push Day)", fontFamily = OutfitFontFamily) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Push Day", "Pull Day", "Leg Day", "Upper Body", "Full Body").forEach { preset ->
                ObsidianPillBadge(
                    text = preset,
                    contentColor = InkGold,
                    onClick = {
                        routineName = preset
                        haptics?.subtleClick()
                    }
                )
            }
        }

        Text(
            text = "EXERCISES (${selectedMuscles.size} SELECTED)",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = InkMuted,
            letterSpacing = 1.sp
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 230.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(availableExercises, key = { it.id }) { ex ->
                val isSelected = selectedMuscles.any { it.equals(ex.name, ignoreCase = true) }
                val loggedMatch = loggedExercises.find { it.exerciseName.equals(ex.name, ignoreCase = true) }
                val equipLabel = loggedMatch?.equipment ?: ex.resolvedDefaultEquipment

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) GoldAura else ObsidianBase)
                        .border(
                            if (isSelected) BorderStroke(1.dp, GoldChampagneRimBrush)
                            else BorderStroke(0.8.dp, ObsidianHairline),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            if (isSelected) {
                                selectedMuscles.removeAll { it.equals(ex.name, ignoreCase = true) }
                            } else {
                                selectedMuscles.add(ex.name)
                            }
                            haptics?.subtleClick()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) InkGold else InkPrimary
                        )
                        Text(
                            text = equipLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                        contentDescription = null,
                        tint = if (isSelected) GoldLuminous else InkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        DialogActionRow(
            confirmText = "SAVE ROUTINE",
            confirmEnabled = routineName.isNotBlank() && selectedMuscles.isNotEmpty(),
            onDismiss = onDismiss,
            onConfirm = {
                val items = selectedMuscles.map { muscleName ->
                    val loggedMatch = loggedExercises.find { it.exerciseName.equals(muscleName, ignoreCase = true) }
                    val availMatch = availableExercises.find { it.name.equals(muscleName, ignoreCase = true) }
                    RoutineExerciseItem(
                        exerciseName = muscleName,
                        equipment = loggedMatch?.equipment ?: availMatch?.resolvedDefaultEquipment ?: "Machine"
                    )
                }
                onSave(routineName.trim(), items)
            },
            haptics = haptics
        )
    }
}

@Composable
fun MoveOrMergeMachineDialog(
    sourceMuscleName: String,
    sourceMachineName: String,
    allExercises: List<AvailableExercise>,
    historicalWorkouts: List<WorkoutSession>,
    onConfirmMoveOrMerge: (targetMuscleName: String, targetMachineName: String) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    var selectedTargetMuscle by remember(sourceMuscleName) { mutableStateOf(sourceMuscleName) }
    val targetExerciseObj = remember(selectedTargetMuscle, allExercises) {
        allExercises.find { it.name.equals(selectedTargetMuscle, ignoreCase = true) }
    }
    val targetMachineOptions = remember(targetExerciseObj, sourceMuscleName, selectedTargetMuscle, sourceMachineName) {
        val raw = targetExerciseObj?.effectiveEquipmentOptions ?: listOf("Machine")
        if (selectedTargetMuscle.equals(sourceMuscleName, ignoreCase = true)) {
            raw.filterNot { it.equals(sourceMachineName, ignoreCase = true) }
        } else {
            buildList {
                add(sourceMachineName)
                raw.forEach { opt ->
                    if (none { it.equals(opt, ignoreCase = true) }) add(opt)
                }
            }
        }
    }

    var selectedTargetMachine by remember(selectedTargetMuscle, targetMachineOptions) {
        mutableStateOf(targetMachineOptions.firstOrNull() ?: sourceMachineName)
    }
    var customTargetMachine by remember { mutableStateOf("") }
    var useCustomName by remember { mutableStateOf(false) }

    val sourceSessionCount = remember(historicalWorkouts, sourceMuscleName, sourceMachineName) {
        historicalWorkouts.count { session ->
            session.exercises.any {
                it.exerciseName.equals(sourceMuscleName, ignoreCase = true) &&
                    it.equipment.equals(sourceMachineName, ignoreCase = true)
            }
        }
    }

    val targetMachineSessionCounts = remember(historicalWorkouts, selectedTargetMuscle) {
        buildMap<String, Int> {
            historicalWorkouts.forEach { session ->
                session.exercises.asSequence()
                    .filter { it.exerciseName.equals(selectedTargetMuscle, ignoreCase = true) }
                    .map { it.equipment.trim().lowercase() }
                    .distinct()
                    .forEach { equipKey -> put(equipKey, (get(equipKey) ?: 0) + 1) }
            }
        }
    }

    val resolvedDestinationMachine = if (useCustomName && customTargetMachine.isNotBlank()) {
        customTargetMachine.trim()
    } else {
        selectedTargetMachine.trim()
    }

    val isNoOp = selectedTargetMuscle.equals(sourceMuscleName, ignoreCase = true) &&
        resolvedDestinationMachine.equals(sourceMachineName, ignoreCase = true)

    val targetSessionCount = if (isNoOp) {
        0
    } else {
        targetMachineSessionCounts[resolvedDestinationMachine.lowercase()] ?: 0
    }

    ObsidianModalDialog(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Move or Merge History", icon = Icons.Rounded.SwapHoriz)
        Text(
            text = "$sourceMuscleName · $sourceMachineName",
            fontFamily = OutfitFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Text(
            text = "$sourceSessionCount logged session(s) will migrate automatically to unify your history.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        Text(
            text = "1. DESTINATION MUSCLE",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = InkGold,
            letterSpacing = 1.sp
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(allExercises, key = { it.id }) { musc ->
                val isSelected = musc.name.equals(selectedTargetMuscle, ignoreCase = true)
                val isSameMuscle = musc.name.equals(sourceMuscleName, ignoreCase = true)
                val rowShape = RoundedCornerShape(11.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (isSelected) GoldAura else ObsidianBase)
                        .border(
                            if (isSelected) BorderStroke(1.dp, GoldChampagneRimBrush)
                            else BorderStroke(0.8.dp, ObsidianHairline),
                            rowShape
                        )
                        .clickable {
                            haptics?.subtleClick()
                            selectedTargetMuscle = musc.name
                            useCustomName = false
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = musc.name,
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) InkGold else InkPrimary
                        )
                        if (isSameMuscle) {
                            Text(
                                text = "(Current)",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                color = InkMuted
                            )
                        }
                    }
                    Text(
                        text = if (isSelected) "Selected" else "${musc.effectiveEquipmentOptions.size} styles",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) InkGold else InkSecondary
                    )
                }
            }
        }

        Text(
            text = "2. DESTINATION MACHINE IN ${selectedTargetMuscle.uppercase()}",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = InkGold,
            letterSpacing = 1.sp
        )

        if (targetMachineOptions.isEmpty() && !useCustomName) {
            Text(
                text = "No other machines in $selectedTargetMuscle yet. Type a new name below.",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = InkSecondary
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 130.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(targetMachineOptions, key = { it }) { machineOpt ->
                    val isSelected = !useCustomName && selectedTargetMachine.equals(machineOpt, ignoreCase = true)
                    val existingExistsInTarget = targetExerciseObj?.effectiveEquipmentOptions?.any {
                        it.equals(machineOpt, ignoreCase = true)
                    } == true
                    val optSessions = targetMachineSessionCounts[machineOpt.trim().lowercase()] ?: 0
                    val actionBadge = when {
                        selectedTargetMuscle.equals(sourceMuscleName, ignoreCase = true) -> "Merge ($optSessions)"
                        machineOpt.equals(sourceMachineName, ignoreCase = true) && !existingExistsInTarget -> "Move"
                        existingExistsInTarget -> "Merge ($optSessions)"
                        else -> "Move here"
                    }

                    val rowShape = RoundedCornerShape(11.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isSelected) GoldAura else ObsidianBase)
                            .border(
                                if (isSelected) BorderStroke(1.dp, GoldChampagneRimBrush)
                                else BorderStroke(0.8.dp, ObsidianHairline),
                                rowShape
                            )
                            .clickable {
                                haptics?.subtleClick()
                                useCustomName = false
                                selectedTargetMachine = machineOpt
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = machineOpt,
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) InkGold else InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = actionBadge,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) InkGold else InkSecondary
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = customTargetMachine,
            onValueChange = {
                if (it.length <= 32) {
                    customTargetMachine = it
                    useCustomName = it.isNotBlank()
                }
            },
            label = { Text("Or custom destination machine name", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (!isNoOp && resolvedDestinationMachine.isNotBlank()) {
            val combinedSessions = sourceSessionCount + targetSessionCount
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GoldAura)
                    .border(BorderStroke(0.9.dp, GoldChampagneRimBrush), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "\"$sourceMuscleName · $sourceMachineName\" → \"$selectedTargetMuscle · $resolvedDestinationMachine\" ($combinedSessions unified sessions)",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkGold
                )
            }
        }

        val canConfirm = !isNoOp && resolvedDestinationMachine.isNotBlank()
        DialogActionRow(
            confirmText = if (selectedTargetMuscle.equals(sourceMuscleName, ignoreCase = true)) "MERGE HISTORY" else "MOVE & MERGE",
            confirmEnabled = canConfirm,
            onDismiss = onDismiss,
            onConfirm = {
                if (canConfirm) {
                    onConfirmMoveOrMerge(selectedTargetMuscle, resolvedDestinationMachine)
                }
            },
            haptics = haptics
        )
    }
}

@Composable
fun MergeEntireCategoryDialog(
    sourceMuscleName: String,
    allExercises: List<AvailableExercise>,
    historicalWorkouts: List<WorkoutSession>,
    onConfirmMergeCategory: (targetMuscleName: String, deleteSourceCategory: Boolean) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    val destinationCandidates = remember(allExercises, sourceMuscleName) {
        allExercises.filterNot { it.name.equals(sourceMuscleName, ignoreCase = true) }
    }
    var selectedTargetMuscle by remember(destinationCandidates) {
        mutableStateOf(destinationCandidates.firstOrNull()?.name ?: "")
    }
    var removeSourceAfterMerge by remember { mutableStateOf(false) }

    val sourceSessionCount = remember(historicalWorkouts, sourceMuscleName) {
        historicalWorkouts.count { session ->
            session.exercises.any { it.exerciseName.equals(sourceMuscleName, ignoreCase = true) }
        }
    }

    ObsidianModalDialog(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Merge Entire Category", icon = Icons.AutoMirrored.Rounded.MergeType)
        Text(
            text = "Merge \"$sourceMuscleName\" Into...",
            fontFamily = OutfitFontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Text(
            text = "All machines and $sourceSessionCount logged session(s) under \"$sourceMuscleName\" will unify into the chosen muscle group.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 210.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(destinationCandidates, key = { it.id }) { cand ->
                val isSelected = cand.name.equals(selectedTargetMuscle, ignoreCase = true)
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (isSelected) GoldAura else ObsidianBase)
                        .border(
                            if (isSelected) BorderStroke(1.dp, GoldChampagneRimBrush)
                            else BorderStroke(0.8.dp, ObsidianHairline),
                            rowShape
                        )
                        .clickable {
                            haptics?.subtleClick()
                            selectedTargetMuscle = cand.name
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cand.name,
                        fontFamily = OutfitFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) InkGold else InkPrimary
                    )
                    Text(
                        text = if (isSelected) "Target" else "${cand.effectiveEquipmentOptions.size} styles",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) InkGold else InkSecondary
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianBase)
                .border(BorderStroke(0.8.dp, ObsidianHairline), RoundedCornerShape(12.dp))
                .clickable {
                    haptics?.subtleClick()
                    removeSourceAfterMerge = !removeSourceAfterMerge
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Remove \"$sourceMuscleName\" after merging",
                fontFamily = OutfitFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = InkPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = removeSourceAfterMerge,
                onCheckedChange = { removeSourceAfterMerge = it },
                colors = goldSwitchColors()
            )
        }

        DialogActionRow(
            confirmText = "MERGE ALL",
            confirmEnabled = selectedTargetMuscle.isNotBlank(),
            onDismiss = onDismiss,
            onConfirm = {
                if (selectedTargetMuscle.isNotBlank()) {
                    onConfirmMergeCategory(selectedTargetMuscle, removeSourceAfterMerge)
                }
            },
            haptics = haptics
        )
    }
}

@Composable
fun ManageTopCategoryDialog(
    initialCategoryName: String,
    isNewCategory: Boolean,
    allExercises: List<AvailableExercise>,
    canDelete: Boolean,
    onSave: (categoryName: String, selectedExerciseIds: Set<String>) -> Unit,
    onDeleteCategory: () -> Unit,
    onRestoreDefaultMuscles: () -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    var categoryName by remember(initialCategoryName) { mutableStateOf(initialCategoryName) }
    val selectedIds = remember(initialCategoryName, allExercises) {
        mutableStateListOf<String>().apply {
            if (!isNewCategory && initialCategoryName.isNotBlank()) {
                allExercises.filter { it.belongsToCategory(initialCategoryName) }.forEach { add(it.id) }
            }
        }
    }

    ObsidianModalDialog(onDismiss = onDismiss) {
        ObsidianEyebrow(
            text = if (isNewCategory) "New Category Tab" else "Customize Group Tab",
            icon = if (isNewCategory) Icons.Rounded.Add else Icons.Rounded.Edit
        )
        Text(
            text = if (isNewCategory) "Create Top Group" else "Edit \"$initialCategoryName\"",
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )

        OutlinedTextField(
            value = categoryName,
            onValueChange = { if (it.length <= 24) categoryName = it },
            label = { Text("Group Name (e.g. Push, Upper)", fontFamily = OutfitFontFamily) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "MUSCLE TILES IN THIS GROUP (${selectedIds.size})",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = InkGold,
            letterSpacing = 1.sp
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(allExercises, key = { it.id }) { ex ->
                val isChecked = ex.id in selectedIds
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (isChecked) GoldAura else ObsidianBase)
                        .border(
                            if (isChecked) BorderStroke(1.dp, GoldChampagneRimBrush)
                            else BorderStroke(0.8.dp, ObsidianHairline),
                            rowShape
                        )
                        .clickable {
                            haptics?.subtleClick()
                            if (isChecked) selectedIds.remove(ex.id) else selectedIds.add(ex.id)
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            fontFamily = OutfitFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isChecked) InkGold else InkPrimary
                        )
                        Text(
                            text = "Current: ${ex.effectiveCategories.joinToString(", ")}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                    Icon(
                        imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                        contentDescription = null,
                        tint = if (isChecked) GoldLuminous else InkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (allExercises.none { it.name.equals("Chest", ignoreCase = true) }) {
            ObsidianSecondaryButton(
                text = "Restore Missing Default Muscles",
                icon = Icons.Rounded.RestartAlt,
                goldAccent = true,
                onClick = onRestoreDefaultMuscles,
                height = 42.dp,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val validName = categoryName.isNotBlank() && !categoryName.trim().equals("All", ignoreCase = true)
        DialogActionRow(
            confirmText = if (isNewCategory) "CREATE GROUP" else "SAVE GROUP",
            confirmEnabled = validName,
            onDismiss = onDismiss,
            onConfirm = {
                val trimmed = categoryName.trim()
                if (trimmed.isNotEmpty() && !trimmed.equals("All", ignoreCase = true)) {
                    onSave(trimmed, selectedIds.toSet())
                }
            },
            haptics = haptics
        )

        if (!isNewCategory && canDelete) {
            Text(
                text = "Delete \"$initialCategoryName\" tab (keeps all muscle tiles)",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = StatusCrimson,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onDeleteCategory() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun AssignMuscleCategoriesDialog(
    exercise: AvailableExercise,
    topCategories: List<String>,
    onSaveCategories: (List<String>) -> Unit,
    onOpenMachineCustomizer: () -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    val selectedCats = remember(exercise) {
        mutableStateListOf<String>().apply {
            addAll(exercise.effectiveCategories)
        }
    }
    var customNewCategory by remember { mutableStateOf("") }

    ObsidianModalDialog(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Assign Group", icon = Icons.Rounded.FolderOpen)
        Text(
            text = exercise.name,
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Text(
            text = "Tap \"Only Here\" for a 1-tap move, or select multiple groups.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 210.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(topCategories, key = { it }) { catName ->
                val isIncluded = selectedCats.any { it.equals(catName, ignoreCase = true) }
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (isIncluded) GoldAura else ObsidianBase)
                        .border(
                            if (isIncluded) BorderStroke(1.dp, GoldChampagneRimBrush)
                            else BorderStroke(0.8.dp, ObsidianHairline),
                            rowShape
                        )
                        .clickable {
                            haptics?.subtleClick()
                            if (isIncluded && selectedCats.size > 1) {
                                selectedCats.removeAll { it.equals(catName, ignoreCase = true) }
                            } else if (!isIncluded) {
                                selectedCats.add(catName)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = catName,
                        fontFamily = OutfitFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isIncluded) InkGold else InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ObsidianPillBadge(
                        text = "Only Here",
                        contentColor = InkGold,
                        onClick = {
                            haptics?.successBuzz()
                            onSaveCategories(listOf(catName))
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = customNewCategory,
            onValueChange = { if (it.length <= 24) customNewCategory = it },
            label = { Text("Or create a new group name", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        ObsidianSecondaryButton(
            text = "Customize Machines for ${exercise.name}",
            icon = Icons.Rounded.Tune,
            goldAccent = true,
            onClick = onOpenMachineCustomizer,
            height = 42.dp,
            fontSize = 12.sp,
            haptics = haptics,
            modifier = Modifier.fillMaxWidth()
        )

        val canConfirm = selectedCats.isNotEmpty() || customNewCategory.isNotBlank()
        DialogActionRow(
            confirmText = "SAVE GROUPS",
            confirmEnabled = canConfirm,
            onDismiss = onDismiss,
            onConfirm = {
                val finalCats = if (customNewCategory.isNotBlank()) {
                    (selectedCats + customNewCategory.trim()).distinctBy { it.lowercase() }
                } else {
                    selectedCats.toList()
                }
                if (finalCats.isNotEmpty()) {
                    onSaveCategories(finalCats)
                }
            },
            haptics = haptics
        )
    }
}
