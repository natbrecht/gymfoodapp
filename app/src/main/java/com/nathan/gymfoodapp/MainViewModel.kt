package com.nathan.gymfoodapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.data.repository.AppRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed class Screen {
    data object Home : Screen()
    data object Workout : Screen()
    data object WorkoutMenu : Screen()
    data class ExerciseDetail(val exerciseName: String, val defaultEquipment: String) : Screen()
    data class EditExercise(val dateIso: String, val exerciseName: String, val equipment: String) : Screen()
    data object Nutrition : Screen()
    data class AddFood(val defaultDateIso: String? = null) : Screen()
    data object FoodList : Screen()
    data object Analytics : Screen()
    data object Settings : Screen()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository = AppRepository(application.applicationContext)

    val settings: StateFlow<SettingsData> = repository.settings
    val workouts: StateFlow<List<WorkoutSession>> = repository.workouts
    val nutritionDays: StateFlow<List<NutritionDayLog>> = repository.nutritionDays
    val bodyweightLogs: StateFlow<List<BodyweightEntry>> = repository.bodyweightLogs
    val savedFoods: StateFlow<List<FoodItem>> = repository.savedFoods
    val ingredients: StateFlow<List<Ingredient>> = repository.ingredients
    val availableExercises: StateFlow<List<AvailableExercise>> = repository.availableExercises
    val supplementLogs: StateFlow<List<SupplementDayLog>> = repository.supplementLogs

    fun adjustSupplement(dateIso: String, supplement: Supplement, delta: Int) {
        repository.adjustSupplementCount(dateIso, supplement.id, delta, supplement.dosesPerDay)
    }

    private val _screenState = MutableStateFlow<Screen>(Screen.Home)
    val screenState: StateFlow<Screen> = _screenState.asStateFlow()

    private val _backStack = MutableStateFlow<List<Screen>>(emptyList())
    val backStack: StateFlow<List<Screen>> = _backStack.asStateFlow()

    private val _currentLoggedExercises = MutableStateFlow<List<LoggedExercise>>(emptyList())
    val currentLoggedExercises: StateFlow<List<LoggedExercise>> = _currentLoggedExercises.asStateFlow()

    private val _activeWorkoutDate = MutableStateFlow<LocalDate>(LocalDate.now())
    val activeWorkoutDate: StateFlow<LocalDate> = _activeWorkoutDate.asStateFlow()

    private val _activeWorkoutTimeRange = MutableStateFlow(SettingsData.DEFAULT_WORKOUT_TIME)
    val activeWorkoutTimeRange: StateFlow<String> = _activeWorkoutTimeRange.asStateFlow()

    /** Exercise whose sets were mid-entry (unsaved); persisted so it survives process death. */
    private var inProgressExercise: LoggedExercise? = null

    /** Set only after a cold start when an unfinished exercise was restored; drives the in-app "resume" banner. */
    private val _resumePrompt = MutableStateFlow<LoggedExercise?>(null)
    val resumePrompt: StateFlow<LoggedExercise?> = _resumePrompt.asStateFlow()

    private val _selectedFoodForAutofill = MutableStateFlow<FoodItem?>(null)
    val selectedFoodForAutofill: StateFlow<FoodItem?> = _selectedFoodForAutofill.asStateFlow()

    init {
        viewModelScope.launch {
            repository.isLoaded.first { it }

            val savedDraft = repository.activeWorkoutDraft.value
            if (savedDraft != null && _currentLoggedExercises.value.isEmpty()) {
                _activeWorkoutDate.value = runCatching { LocalDate.parse(savedDraft.dateIso) }.getOrDefault(LocalDate.now())
                _activeWorkoutTimeRange.value = savedDraft.timeRange.ifBlank { SettingsData.DEFAULT_WORKOUT_TIME }
                _currentLoggedExercises.value = savedDraft.exercises
                inProgressExercise = savedDraft.inProgress
                _resumePrompt.value = savedDraft.inProgress
            }

            val currentSettings = repository.settings.value
            if (currentSettings.rememberLastPage && _screenState.value is Screen.Home && _backStack.value.isEmpty()) {
                when (currentSettings.lastScreen) {
                    "workout" -> navigateTo(Screen.Workout)
                    "nutrition" -> navigateTo(Screen.Nutrition)
                    "analytics" -> navigateTo(Screen.Analytics)
                    "settings" -> navigateTo(Screen.Settings)
                }
            }
        }
    }

    private fun persistDraftState() {
        val exercises = _currentLoggedExercises.value
        repository.saveActiveWorkoutDraft(
            if (exercises.isEmpty() && inProgressExercise == null) null
            else ActiveWorkoutDraft(
                dateIso = _activeWorkoutDate.value.toString(),
                timeRange = _activeWorkoutTimeRange.value,
                exercises = exercises,
                inProgress = inProgressExercise
            )
        )
    }

    /** Called (debounced) while sets are being entered so a killed process doesn't lose them. */
    fun updateInProgressExercise(logged: LoggedExercise) {
        if (logged == inProgressExercise) return
        inProgressExercise = logged
        persistDraftState()
    }

    fun inProgressFor(exerciseName: String): LoggedExercise? =
        inProgressExercise?.takeIf { it.exerciseName.equals(exerciseName, ignoreCase = true) }

    fun dismissResumePrompt() {
        _resumePrompt.value = null
    }

    fun resumeInProgressExercise() {
        val ex = _resumePrompt.value ?: return
        _resumePrompt.value = null
        switchTab(Screen.Workout)
        navigateTo(Screen.WorkoutMenu)
        navigateTo(Screen.ExerciseDetail(exerciseName = ex.exerciseName, defaultEquipment = ex.equipment))
    }

    private fun setCurrentScreen(screen: Screen) {
        _screenState.value = screen
        val screenKey = when (screen) {
            is Screen.Workout, is Screen.WorkoutMenu, is Screen.ExerciseDetail, is Screen.EditExercise -> "workout"
            is Screen.Nutrition, is Screen.AddFood, is Screen.FoodList -> "nutrition"
            is Screen.Analytics -> "analytics"
            is Screen.Settings -> "settings"
            else -> "home"
        }
        if (repository.settings.value.lastScreen != screenKey) {
            repository.updateSettings { it.copy(lastScreen = screenKey) }
        }
    }

    fun navigateTo(screen: Screen, recordHistory: Boolean = true) {
        val current = _screenState.value
        if (current == screen) return
        if (recordHistory) _backStack.value = _backStack.value + current
        setCurrentScreen(screen)
    }

    fun switchTab(target: Screen) {
        if (_screenState.value == target) return
        _backStack.value = if (target is Screen.Home) emptyList() else listOf(Screen.Home)
        setCurrentScreen(target)
    }

    fun navigateBack(): Boolean {
        val stack = _backStack.value
        if (stack.isNotEmpty()) {
            _backStack.value = stack.dropLast(1)
            setCurrentScreen(stack.last())
            return true
        } else if (_screenState.value !is Screen.Home) {
            setCurrentScreen(Screen.Home)
            return true
        }
        return false
    }

    private fun navigateBackTo(target: Screen) {
        val stack = _backStack.value
        val index = stack.lastIndexOf(target)
        _backStack.value = if (index >= 0) {
            stack.take(index)
        } else if (target is Screen.Home) {
            emptyList()
        } else {
            listOf(Screen.Home)
        }
        setCurrentScreen(target)
    }

    fun startWorkoutSession() {
        if (_currentLoggedExercises.value.isNotEmpty()) {
            navigateTo(Screen.WorkoutMenu)
            return
        }

        val lastSession = repository.workouts.value.firstOrNull()
        val today = LocalDate.now()
        val settings = repository.settings.value

        val isScheduledGymDay = settings.workoutDays.contains(today.dayOfWeek.toWeekDay())
        val todaysSchedule = settings.workoutTimes[today.dayOfWeek.name]
        val timeRange = when {
            isScheduledGymDay && todaysSchedule != null && TimeRange.parseStart(todaysSchedule) != null -> todaysSchedule
            lastSession != null && TimeRange.parseStart(lastSession.timeRange) != null -> lastSession.timeRange
            todaysSchedule != null && TimeRange.parseStart(todaysSchedule) != null -> todaysSchedule
            else -> {
                val now = LocalTime.now()
                TimeRange.format(now, now.plusHours(1))
            }
        }

        _activeWorkoutDate.value = today
        _activeWorkoutTimeRange.value = timeRange
        _currentLoggedExercises.value = emptyList()
        inProgressExercise = null
        navigateTo(Screen.WorkoutMenu)
    }

    fun updateActiveWorkoutDateAndTime(newDate: LocalDate, newTimeRange: String) {
        _activeWorkoutDate.value = newDate
        _activeWorkoutTimeRange.value = newTimeRange
        persistDraftState()
    }

    fun saveLoggedExercise(logged: LoggedExercise) {
        val current = _currentLoggedExercises.value.toMutableList()
        val index = current.indexOfFirst {
            it.exerciseName.equals(logged.exerciseName, ignoreCase = true) &&
                it.equipment.equals(logged.equipment, ignoreCase = true)
        }
        if (index >= 0) current[index] = logged else current.add(logged)
        _currentLoggedExercises.value = current
        if (inProgressExercise?.exerciseName.equals(logged.exerciseName, ignoreCase = true)) inProgressExercise = null
        _resumePrompt.value = null
        persistDraftState()
        navigateBack()
    }

    fun discardActiveWorkoutSession() {
        _currentLoggedExercises.value = emptyList()
        inProgressExercise = null
        _resumePrompt.value = null
        repository.saveActiveWorkoutDraft(null)
    }

    fun applyWorkoutRoutineTemplate(template: WorkoutRoutineTemplate) {
        val history = repository.workouts.value
        val available = repository.availableExercises.value
        val current = _currentLoggedExercises.value.toMutableList()

        template.exercises.forEach { item ->
            val availMatch = available.find { it.name.equals(item.exerciseName, ignoreCase = true) }
            val preferredEquip = item.equipment.ifBlank { availMatch?.defaultEquipment ?: "Machine" }

            val historyExact = history.asSequence()
                .flatMap { it.exercises.asSequence() }
                .firstOrNull {
                    it.exerciseName.equals(item.exerciseName, ignoreCase = true) &&
                        it.equipment.equals(preferredEquip, ignoreCase = true)
                }
            val historyAny = historyExact ?: history.asSequence()
                .flatMap { it.exercises.asSequence() }
                .firstOrNull { it.exerciseName.equals(item.exerciseName, ignoreCase = true) }

            val prefilled = LoggedExercise(
                exerciseName = item.exerciseName,
                weightKg = historyAny?.weightKg ?: 40.0,
                equipment = preferredEquip,
                sets = historyAny?.sets?.takeIf { it.isNotEmpty() } ?: listOf(
                    ExerciseSet(1, reps = 10, repsInReserve = 2),
                    ExerciseSet(2, reps = 10, repsInReserve = 1),
                    ExerciseSet(3, reps = 8, repsInReserve = 1)
                )
            )

            val existingIdx = current.indexOfFirst { it.exerciseName.equals(item.exerciseName, ignoreCase = true) }
            if (existingIdx >= 0) current[existingIdx] = prefilled else current.add(prefilled)
        }

        _currentLoggedExercises.value = current
        persistDraftState()
    }

    fun saveRoutineTemplate(name: String, items: List<RoutineExerciseItem>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || items.isEmpty()) return
        repository.updateSettings { current ->
            val existingIdx = current.workoutTemplates.indexOfFirst { it.name.equals(trimmed, ignoreCase = true) }
            val updatedList = current.workoutTemplates.toMutableList()
            val newTemplate = WorkoutRoutineTemplate(
                id = if (existingIdx >= 0) updatedList[existingIdx].id else UUID.randomUUID().toString(),
                name = trimmed,
                exercises = items
            )
            if (existingIdx >= 0) updatedList[existingIdx] = newTemplate else updatedList.add(newTemplate)
            current.copy(workoutTemplates = updatedList)
        }
    }

    fun deleteRoutineTemplate(templateId: String) {
        repository.updateSettings { current ->
            current.copy(workoutTemplates = current.workoutTemplates.filterNot { it.id == templateId })
        }
    }

    fun finishWorkoutSession() {
        val logged = _currentLoggedExercises.value
        if (logged.isNotEmpty()) {
            val sessionDate = _activeWorkoutDate.value
            val dayName = sessionDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            val timeRange = _activeWorkoutTimeRange.value.ifEmpty { SettingsData.DEFAULT_WORKOUT_TIME }
            val durationMinutes = (TimeRange.durationMinutes(timeRange) ?: 60L).toInt()

            repository.saveWorkoutSession(
                WorkoutSession(
                    id = UUID.randomUUID().toString(),
                    dateIso = sessionDate.toString(),
                    dayName = dayName,
                    durationMinutes = durationMinutes,
                    timeRange = timeRange,
                    exercises = logged
                )
            )
        }
        _currentLoggedExercises.value = emptyList()
        inProgressExercise = null
        _resumePrompt.value = null
        repository.saveActiveWorkoutDraft(null)
        navigateBackTo(Screen.Workout)
    }

    fun addFoodEntry(dateIso: String, dayName: String, entry: FoodLogEntry, saveToFavoritesList: Boolean) {
        repository.addFoodLogEntry(dateIso, dayName, entry)
        if (saveToFavoritesList) {
            repository.saveFoodItem(
                FoodItem(
                    id = UUID.randomUUID().toString(),
                    name = entry.foodName,
                    calories = entry.calories,
                    protein = entry.protein
                )
            )
        }
        navigateBackTo(Screen.Nutrition)
    }

    fun saveEditedExercise(dateIso: String, oldName: String, oldEquipment: String, updated: LoggedExercise) {
        repository.updateLoggedExercise(dateIso, oldName, oldEquipment, updated)
        navigateBack()
    }

    fun selectFoodForAutofill(food: FoodItem) {
        _selectedFoodForAutofill.value = food
        navigateBack()
    }

    fun clearSelectedFoodForAutofill() {
        _selectedFoodForAutofill.value = null
    }

    // The three remaps below mirror what the repository does to the saved draft, including merging
    // entries that now share the same exercise + equipment (otherwise one of them is hidden later).

    fun renameEquipmentOption(exerciseName: String, oldEquipment: String, newEquipment: String) {
        repository.renameEquipmentOption(exerciseName, oldEquipment, newEquipment)
        _currentLoggedExercises.value = _currentLoggedExercises.value.map { ex ->
            if (ex.exerciseName.equals(exerciseName, ignoreCase = true) &&
                ex.equipment.equals(oldEquipment, ignoreCase = true)
            ) ex.copy(equipment = newEquipment.trim()) else ex
        }.consolidateDuplicates()
    }

    fun moveOrMergeMachineAndHistory(
        sourceExerciseName: String,
        sourceEquipment: String,
        targetExerciseName: String,
        targetEquipment: String,
        onResult: (Int) -> Unit = {}
    ) {
        repository.moveOrMergeMachineAndHistory(
            sourceExerciseName = sourceExerciseName,
            sourceEquipment = sourceEquipment,
            targetExerciseName = targetExerciseName,
            targetEquipment = targetEquipment,
            onResult = onResult
        )
        _currentLoggedExercises.value = _currentLoggedExercises.value.map { ex ->
            if (ex.exerciseName.equals(sourceExerciseName.trim(), ignoreCase = true) &&
                ex.equipment.equals(sourceEquipment.trim(), ignoreCase = true)
            ) ex.copy(exerciseName = targetExerciseName.trim(), equipment = targetEquipment.trim()) else ex
        }.consolidateDuplicates()
    }

    fun mergeEntireMuscleCategory(
        sourceExerciseName: String,
        targetExerciseName: String,
        deleteSourceCategory: Boolean = false,
        onResult: (Int) -> Unit = {}
    ) {
        repository.mergeEntireMuscleCategory(
            sourceExerciseName = sourceExerciseName,
            targetExerciseName = targetExerciseName,
            deleteSourceCategory = deleteSourceCategory,
            onResult = onResult
        )
        _currentLoggedExercises.value = _currentLoggedExercises.value.map { ex ->
            if (ex.exerciseName.equals(sourceExerciseName.trim(), ignoreCase = true)) {
                ex.copy(exerciseName = targetExerciseName.trim())
            } else ex
        }.consolidateDuplicates()
    }
}
