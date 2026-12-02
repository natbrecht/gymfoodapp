package com.nathan.gymfoodapp

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.AvailableExercise
import com.nathan.gymfoodapp.ui.components.FeaturedGoldBorder
import com.nathan.gymfoodapp.ui.components.GoldThinBorder
import com.nathan.gymfoodapp.ui.components.Shape18
import com.nathan.gymfoodapp.ui.components.Shape20
import com.nathan.gymfoodapp.ui.components.Shape26
import com.nathan.gymfoodapp.ui.components.StandardBevelBorder
import com.nathan.gymfoodapp.ui.haptics.rememberHaptics
import com.nathan.gymfoodapp.ui.screens.*
import com.nathan.gymfoodapp.ui.theme.*
import java.time.LocalDate

private val DockScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        ObsidianVoid.copy(alpha = 0.86f),
        ObsidianVoid
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            GymFoodAppTheme {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

private fun Screen.stateKey(): String = toString()

private fun Screen.isTopLevelTab(): Boolean = when (this) {
    is Screen.Home,
    is Screen.Workout,
    is Screen.Nutrition,
    is Screen.Analytics,
    is Screen.Settings -> true
    else -> false
}

@Composable
fun MainAppContent(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val screenState by viewModel.screenState.collectAsState()
    val backStack by viewModel.backStack.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val workouts by viewModel.workouts.collectAsState()
    val nutritionDays by viewModel.nutritionDays.collectAsState()
    val bodyweightLogs by viewModel.bodyweightLogs.collectAsState()
    val savedFoods by viewModel.savedFoods.collectAsState()
    val ingredients by viewModel.ingredients.collectAsState()
    val availableExercises by viewModel.availableExercises.collectAsState()
    val supplementLogs by viewModel.supplementLogs.collectAsState()
    val loggedExercises by viewModel.currentLoggedExercises.collectAsState()
    val activeWorkoutDate by viewModel.activeWorkoutDate.collectAsState()
    val activeWorkoutTimeRange by viewModel.activeWorkoutTimeRange.collectAsState()
    val selectedFoodForAutofill by viewModel.selectedFoodForAutofill.collectAsState()
    val resumePrompt by viewModel.resumePrompt.collectAsState()

    val haptics = rememberHaptics(enabled = settings.hapticsEnabled)

    val saveableStateHolder = rememberSaveableStateHolder()
    val trackedKeys = rememberSaveable { ArrayList<String>() }
    val activeKeys = remember(backStack, screenState) {
        (backStack + screenState).map { it.stateKey() }.toSet()
    }
    LaunchedEffect(activeKeys) {
        trackedKeys.filter { it !in activeKeys }.forEach { saveableStateHolder.removeState(it) }
        trackedKeys.clear()
        trackedKeys.addAll(activeKeys)
    }

    BackHandler(enabled = screenState !is Screen.Home) {
        viewModel.navigateBack()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = ObsidianVoid
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = screenState,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180)))
                        .togetherWith(fadeOut(tween(130)))
                },
                label = "screenTransition",
                modifier = Modifier.fillMaxSize()
            ) { targetScreen ->
                saveableStateHolder.SaveableStateProvider(key = targetScreen.stateKey()) {
                    when (targetScreen) {
                        is Screen.Home -> {
                            val today = remember { LocalDate.now() }
                            val todayIso = remember(today) { today.toString() }
                            val yesterdayIso = remember(today) { today.minusDays(1).toString() }
                            val todayNutrition = remember(nutritionDays, todayIso) {
                                nutritionDays.find { it.dateIso == todayIso }
                            }
                            val todaySupplementCounts = remember(supplementLogs, todayIso) {
                                supplementLogs.find { it.dateIso == todayIso }?.counts ?: emptyMap()
                            }
                            val yesterdaySupplementCounts = remember(supplementLogs, yesterdayIso) {
                                supplementLogs.find { it.dateIso == yesterdayIso }?.counts ?: emptyMap()
                            }
                            HomeScreen(
                                settings = settings,
                                workouts = workouts,
                                nutritionDays = nutritionDays,
                                todayNutrition = todayNutrition,
                                bodyweightLogs = bodyweightLogs,
                                todaySupplementCounts = todaySupplementCounts,
                                yesterdaySupplementCounts = yesterdaySupplementCounts,
                                onSupplementAdjust = { supplement, delta -> viewModel.adjustSupplement(todayIso, supplement, delta) },
                                onYesterdaySupplementAdjust = { supplement, delta -> viewModel.adjustSupplement(yesterdayIso, supplement, delta) },
                                onLogBodyweight = repo::logBodyweight,
                                onUpdateSettings = repo::updateSettings,
                                onNavigateWorkout = { viewModel.switchTab(Screen.Workout) },
                                onStartWorkoutNow = viewModel::startWorkoutSession,
                                onNavigateNutrition = { viewModel.switchTab(Screen.Nutrition) },
                                onNavigateAnalytics = { viewModel.switchTab(Screen.Analytics) },
                                onNavigateSettings = { viewModel.switchTab(Screen.Settings) },
                                haptics = haptics
                            )
                        }

                        is Screen.Workout -> {
                            WorkoutScreen(
                                settings = settings,
                                workouts = workouts,
                                activeDraftExercises = loggedExercises,
                                onDiscardActiveDraft = viewModel::discardActiveWorkoutSession,
                                onNavigateBack = { viewModel.navigateBack() },
                                onNavigateLogWorkout = viewModel::startWorkoutSession,
                                onDeleteWorkoutSession = repo::deleteWorkoutSession,
                                onEditExercise = { dateIso, ex ->
                                    viewModel.navigateTo(Screen.EditExercise(dateIso, ex.exerciseName, ex.equipment))
                                },
                                onDeleteExercise = { dateIso, ex ->
                                    repo.updateLoggedExercise(dateIso, ex.exerciseName, ex.equipment, null)
                                },
                                onUpdateSettings = repo::updateSettings,
                                haptics = haptics
                            )
                        }

                        is Screen.WorkoutMenu -> {
                            WorkoutMenuScreen(
                                workoutDate = activeWorkoutDate,
                                workoutTimeRange = activeWorkoutTimeRange,
                                onDateAndTimeChange = viewModel::updateActiveWorkoutDateAndTime,
                                availableExercises = availableExercises,
                                loggedExercises = loggedExercises,
                                historicalWorkouts = workouts,
                                routineTemplates = settings.workoutTemplates,
                                onApplyRoutineTemplate = viewModel::applyWorkoutRoutineTemplate,
                                onSaveRoutineTemplate = viewModel::saveRoutineTemplate,
                                onDeleteRoutineTemplate = viewModel::deleteRoutineTemplate,
                                onSelectExercise = { exercise ->
                                    viewModel.navigateTo(
                                        Screen.ExerciseDetail(
                                            exerciseName = exercise.name,
                                            defaultEquipment = exercise.resolvedDefaultEquipment
                                        )
                                    )
                                },
                                onAddExerciseToMenu = repo::addAvailableExercise,
                                onDeleteExercise = repo::deleteAvailableExercise,
                                onAddEquipmentOption = repo::addEquipmentToExercise,
                                onRemoveEquipmentOption = repo::removeEquipmentFromExercise,
                                onSetDefaultEquipment = repo::setDefaultEquipmentForExercise,
                                onRenameEquipmentOption = viewModel::renameEquipmentOption,
                                onMoveOrMergeMachine = viewModel::moveOrMergeMachineAndHistory,
                                onMergeEntireCategory = viewModel::mergeEntireMuscleCategory,
                                onRestoreCanonicalMuscles = repo::restoreMissingCanonicalMuscleGroups,
                                workoutCategories = settings.workoutCategories,
                                onMoveExerciseTile = repo::moveExerciseTile,
                                onSetExerciseCategories = repo::setExerciseCategories,
                                onAddWorkoutCategory = repo::addWorkoutCategory,
                                onUpdateWorkoutCategory = repo::updateWorkoutCategory,
                                onMoveWorkoutCategory = repo::moveWorkoutCategory,
                                onDeleteWorkoutCategory = repo::deleteWorkoutCategory,
                                onFinishWorkout = viewModel::finishWorkoutSession,
                                onNavigateBack = { viewModel.navigateBack() },
                                haptics = haptics
                            )
                        }

                        is Screen.ExerciseDetail, is Screen.EditExercise -> {
                            val editScreen = targetScreen as? Screen.EditExercise
                            val detailScreen = targetScreen as? Screen.ExerciseDetail
                            val exerciseName = editScreen?.exerciseName ?: detailScreen?.exerciseName.orEmpty()
                            val targetExercise = availableExercises.find { it.name.equals(exerciseName, ignoreCase = true) }
                            val baseOptions = targetExercise?.effectiveEquipmentOptions ?: AvailableExercise.FALLBACK_EQUIPMENT

                            val existingLogged = if (editScreen == null) {
                                viewModel.inProgressFor(exerciseName)
                                    ?: loggedExercises.find { it.exerciseName.equals(exerciseName, ignoreCase = true) }
                            } else null
                            val lastLoggedFromHistory = if (editScreen == null && existingLogged == null) {
                                workouts.firstNotNullOfOrNull { session ->
                                    session.exercises.lastOrNull { it.exerciseName.equals(exerciseName, ignoreCase = true) }
                                }
                            } else null
                            val editOriginal = editScreen?.let { ed ->
                                workouts.asSequence()
                                    .filter { it.dateIso == ed.dateIso }
                                    .firstNotNullOfOrNull { session ->
                                        session.exercises.lastOrNull {
                                            it.exerciseName.equals(ed.exerciseName, ignoreCase = true) &&
                                                it.equipment.equals(ed.equipment, ignoreCase = true)
                                        }
                                    }
                            }

                            val equipmentList = if (editScreen != null && baseOptions.none { it.equals(editScreen.equipment, ignoreCase = true) }) {
                                baseOptions + editScreen.equipment
                            } else {
                                baseOptions
                            }
                            val resolvedDefault = editScreen?.equipment
                                ?: targetExercise?.resolvedDefaultEquipment
                                ?: detailScreen?.defaultEquipment.orEmpty()

                            ExerciseDetailScreen(
                                exerciseName = exerciseName,
                                initialExercise = if (editScreen != null) editOriginal else (existingLogged ?: lastLoggedFromHistory),
                                defaultEquipment = resolvedDefault,
                                findInCurrentSession = { equipment ->
                                    if (editScreen != null) null
                                    else loggedExercises.find {
                                        it.exerciseName.equals(exerciseName, ignoreCase = true) &&
                                            it.equipment.equals(equipment, ignoreCase = true)
                                    }
                                },
                                findPrevious = { equipment ->
                                    workouts.firstNotNullOfOrNull { session ->
                                        session.exercises.lastOrNull {
                                            it.exerciseName.equals(exerciseName, ignoreCase = true) &&
                                                it.equipment.equals(equipment, ignoreCase = true)
                                        }
                                    }
                                },
                                getHistoryForEquipment = { equipment ->
                                    workouts
                                        .filter { editScreen == null || it.dateIso != editScreen.dateIso }
                                        .sortedBy { it.dateIso }
                                        .mapNotNull { session ->
                                            session.exercises.lastOrNull {
                                                it.exerciseName.equals(exerciseName, ignoreCase = true) &&
                                                    it.equipment.equals(equipment, ignoreCase = true)
                                            }?.let { session.dateIso to it }
                                        }
                                },
                                equipmentOptions = equipmentList,
                                onAddEquipmentOption = { repo.addEquipmentToExercise(exerciseName, it) },
                                onRemoveEquipmentOption = { repo.removeEquipmentFromExercise(exerciseName, it) },
                                onSetDefaultEquipmentOption = { repo.setDefaultEquipmentForExercise(exerciseName, it) },
                                onRenameEquipmentOption = { oldEq, newEq -> viewModel.renameEquipmentOption(exerciseName, oldEq, newEq) },
                                allExercises = availableExercises,
                                historicalWorkouts = workouts,
                                onMoveOrMergeMachine = { srcEquip, targetMuscle, targetEquip, onDone ->
                                    viewModel.moveOrMergeMachineAndHistory(exerciseName, srcEquip, targetMuscle, targetEquip, onDone)
                                },
                                onMergeEntireCategory = { targetMuscle, deleteSource, onDone ->
                                    viewModel.mergeEntireMuscleCategory(exerciseName, targetMuscle, deleteSource, onDone)
                                },
                                settings = settings,
                                onProgressChanged = if (editScreen == null) viewModel::updateInProgressExercise else null,
                                onSaveExercise = { logged ->
                                    if (editScreen != null) {
                                        viewModel.saveEditedExercise(editScreen.dateIso, editScreen.exerciseName, editScreen.equipment, logged)
                                    } else {
                                        viewModel.saveLoggedExercise(logged)
                                    }
                                },
                                onNavigateBack = { viewModel.navigateBack() },
                                haptics = haptics
                            )
                        }

                        is Screen.Nutrition -> {
                            NutritionScreen(
                                settings = settings,
                                nutritionDays = nutritionDays,
                                onNavigateBack = { viewModel.navigateBack() },
                                onNavigateAddFood = { targetDateIso ->
                                    viewModel.navigateTo(Screen.AddFood(defaultDateIso = targetDateIso))
                                },
                                onDeleteEntry = repo::deleteFoodLogEntry,
                                onUpdateEntry = repo::updateFoodLogEntry,
                                onDuplicateEntry = repo::addFoodLogEntry,
                                onCopyDayEntries = repo::copyNutritionDayEntries,
                                haptics = haptics
                            )
                        }

                        is Screen.AddFood -> {
                            AddFoodScreen(
                                initialDateIso = targetScreen.defaultDateIso,
                                savedFoods = savedFoods,
                                ingredients = ingredients,
                                nutritionDays = nutritionDays,
                                calorieGoal = settings.calorieGoal,
                                calorieMaxThreshold = settings.effectiveCalorieMax,
                                proteinGoal = settings.proteinGoal,
                                onSaveIngredient = repo::saveIngredient,
                                onDeleteIngredient = repo::deleteIngredient,
                                onRememberIngredientGrams = repo::rememberIngredientGrams,
                                portionMultipliers = settings.portionMultipliers,
                                onSaveFood = viewModel::addFoodEntry,
                                onNavigateList = { viewModel.navigateTo(Screen.FoodList) },
                                onNavigateBack = { viewModel.navigateBack() },
                                selectedFoodFromList = selectedFoodForAutofill,
                                onClearSelectedFood = viewModel::clearSelectedFoodForAutofill,
                                haptics = haptics
                            )
                        }

                        is Screen.FoodList -> {
                            FoodListScreen(
                                savedFoods = savedFoods,
                                onSelectFood = viewModel::selectFoodForAutofill,
                                onToggleFavorite = repo::toggleFoodFavorite,
                                onAddFoodItem = repo::saveFoodItem,
                                onDeleteFoodItem = repo::deleteFoodItem,
                                onNavigateBack = { viewModel.navigateBack() },
                                haptics = haptics
                            )
                        }

                        is Screen.Analytics -> {
                            AnalyticsScreen(
                                settings = settings,
                                workouts = workouts,
                                nutritionDays = nutritionDays,
                                bodyweightLogs = bodyweightLogs,
                                availableExercises = availableExercises,
                                onAddEquipmentOption = repo::addEquipmentToExercise,
                                onRemoveEquipmentOption = repo::removeEquipmentFromExercise,
                                onSetDefaultEquipmentOption = repo::setDefaultEquipmentForExercise,
                                onRenameEquipmentOption = viewModel::renameEquipmentOption,
                                onMoveOrMergeMachine = viewModel::moveOrMergeMachineAndHistory,
                                onMergeEntireCategory = viewModel::mergeEntireMuscleCategory,
                                onUpdateSettings = repo::updateSettings,
                                onNavigateBack = { viewModel.navigateBack() },
                                haptics = haptics
                            )
                        }

                        is Screen.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                onUpdateSettings = repo::updateSettings,
                                onNavigateBack = { viewModel.navigateBack() },
                                onExportBackupJson = repo::exportFullBackupJson,
                                onImportBackupJson = repo::importFullBackupJson,
                                availableExercises = availableExercises,
                                historicalWorkouts = workouts,
                                onAddEquipmentOption = { exName, equip -> repo.addEquipmentToExercise(exName, equip) },
                                onRemoveEquipmentOption = repo::removeEquipmentFromExercise,
                                onSetDefaultEquipmentOption = repo::setDefaultEquipmentForExercise,
                                onRenameEquipmentOption = viewModel::renameEquipmentOption,
                                onMoveOrMergeMachine = viewModel::moveOrMergeMachineAndHistory,
                                onMergeEntireCategory = viewModel::mergeEntireMuscleCategory,
                                haptics = haptics
                            )
                        }
                    }
                }
            }

            val pendingResume = resumePrompt
            val showDock = screenState.isTopLevelTab()
            val showResume = pendingResume != null && screenState !is Screen.ExerciseDetail

            if (showDock || showResume) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(DockScrimBrush)
                        .navigationBarsPadding()
                        .padding(top = 18.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pendingResume != null && screenState !is Screen.ExerciseDetail) {
                        ResumeExerciseBanner(
                            exerciseName = pendingResume.exerciseName,
                            onResume = viewModel::resumeInProgressExercise,
                            onDismiss = viewModel::dismissResumePrompt
                        )
                    }

                    if (showDock) {
                        ObsidianFloatingDock(
                            currentScreen = screenState,
                            onSelectTab = { target ->
                                haptics.subtleClick()
                                viewModel.switchTab(target)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeExerciseBanner(
    exerciseName: String,
    onResume: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(Shape18)
            .background(ObsidianHeroSurfaceBrush)
            .border(FeaturedGoldBorder, Shape18)
            .clickable(onClick = onResume)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(GoldMetallicFillBrush)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = InkOnGold,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "UNFINISHED SET · $exerciseName",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.7.sp,
                color = InkGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to resume right where you left off",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = InkSecondary
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ObsidianBase)
                .clickable(onClick = onDismiss)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = InkSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private data class NavTabItem(
    val label: String,
    val icon: ImageVector,
    val screen: Screen
)

@Composable
private fun ObsidianFloatingDock(
    currentScreen: Screen,
    onSelectTab: (Screen) -> Unit
) {
    val items = remember {
        listOf(
            NavTabItem("Charts", Icons.AutoMirrored.Rounded.ShowChart, Screen.Analytics),
            NavTabItem("Workout", Icons.Rounded.FitnessCenter, Screen.Workout),
            NavTabItem("Home", Icons.Rounded.Home, Screen.Home),
            NavTabItem("Nutrition", Icons.Rounded.Restaurant, Screen.Nutrition),
            NavTabItem("Settings", Icons.Rounded.Settings, Screen.Settings)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(Shape26)
            .background(ObsidianGlass)
            .border(StandardBevelBorder, Shape26)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val isSelected = currentScreen == item.screen
            val fg by animateColorAsState(
                targetValue = if (isSelected) InkGold else InkMuted,
                label = "dockFg"
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) GoldAuraBright else Color.Transparent,
                label = "dockBg"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(Shape20)
                    .background(bg)
                    .then(
                        if (isSelected) Modifier.border(GoldThinBorder, Shape20)
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectTab(item.screen) }
                    .padding(vertical = 7.dp)
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = fg,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = item.label,
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
