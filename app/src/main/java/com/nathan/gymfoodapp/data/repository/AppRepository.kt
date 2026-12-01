package com.nathan.gymfoodapp.data.repository

import android.content.Context
import android.util.Log
import com.nathan.gymfoodapp.data.StorageFiles
import com.nathan.gymfoodapp.data.db.AppDatabaseHelper
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.notifications.GymNotificationHelper
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AppFullBackup(
    val settings: SettingsData = SettingsData(),
    val workouts: List<WorkoutSession> = emptyList(),
    val nutritionDays: List<NutritionDayLog> = emptyList(),
    val bodyweightLogs: List<BodyweightEntry> = emptyList(),
    val savedFoods: List<FoodItem> = emptyList(),
    val availableExercises: List<AvailableExercise> = emptyList(),
    val supplementLogs: List<SupplementDayLog> = emptyList(),
    val ingredients: List<Ingredient> = emptyList()
)

class AppRepository(private val context: Context) {

    private companion object {
        const val TAG = "AppRepository"
        const val MAX_BACKUP_CHARS = 50_000_000
        val FOOD_COMPARATOR = compareByDescending<FoodItem> { it.isFavorite }.thenBy { it.name.lowercase() }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val dbHelper = AppDatabaseHelper(context)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** Completed once all files have been read; every mutation waits for it so it can't be overwritten by the initial load. */
    private val loaded = CompletableDeferred<Unit>()
    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val settingsFile = File(context.filesDir, StorageFiles.SETTINGS)
    private val workoutsFile = File(context.filesDir, StorageFiles.WORKOUTS)
    private val nutritionFile = File(context.filesDir, StorageFiles.NUTRITION)
    private val foodsFile = File(context.filesDir, StorageFiles.FOODS)
    private val ingredientsFile = File(context.filesDir, StorageFiles.INGREDIENTS)
    private val exercisesFile = File(context.filesDir, StorageFiles.EXERCISES)
    private val supplementLogFile = File(context.filesDir, StorageFiles.SUPPLEMENT_LOG)
    private val bodyweightFile = File(context.filesDir, StorageFiles.BODYWEIGHT)
    private val activeDraftFile = File(context.filesDir, StorageFiles.ACTIVE_DRAFT)

    private val _settings = MutableStateFlow(SettingsData())
    val settings: StateFlow<SettingsData> = _settings.asStateFlow()

    private val _workouts = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val workouts: StateFlow<List<WorkoutSession>> = _workouts.asStateFlow()

    private val _nutritionDays = MutableStateFlow<List<NutritionDayLog>>(emptyList())
    val nutritionDays: StateFlow<List<NutritionDayLog>> = _nutritionDays.asStateFlow()

    private val _savedFoods = MutableStateFlow<List<FoodItem>>(emptyList())
    val savedFoods: StateFlow<List<FoodItem>> = _savedFoods.asStateFlow()

    private val _ingredients = MutableStateFlow<List<Ingredient>>(emptyList())
    val ingredients: StateFlow<List<Ingredient>> = _ingredients.asStateFlow()

    private val _availableExercises = MutableStateFlow<List<AvailableExercise>>(emptyList())
    val availableExercises: StateFlow<List<AvailableExercise>> = _availableExercises.asStateFlow()

    private val _supplementLogs = MutableStateFlow<List<SupplementDayLog>>(emptyList())
    val supplementLogs: StateFlow<List<SupplementDayLog>> = _supplementLogs.asStateFlow()

    private val _bodyweightLogs = MutableStateFlow<List<BodyweightEntry>>(emptyList())
    val bodyweightLogs: StateFlow<List<BodyweightEntry>> = _bodyweightLogs.asStateFlow()

    private val _activeWorkoutDraft = MutableStateFlow<ActiveWorkoutDraft?>(null)
    val activeWorkoutDraft: StateFlow<ActiveWorkoutDraft?> = _activeWorkoutDraft.asStateFlow()

    init {
        loadAll()
    }

    private fun loadAll() {
        ioScope.launch {
            try {
                mutex.withLock {
                    _settings.value = readJsonFile(settingsFile) ?: SettingsData()
                    _activeWorkoutDraft.value = readJsonFile<ActiveWorkoutDraft>(activeDraftFile)
                        ?.takeIf { it.exercises.isNotEmpty() || it.inProgress != null }
                    syncRemindersIfChanged()

                    val dbWorkouts = runCatching { dbHelper.getAllWorkouts() }.getOrDefault(emptyList())
                    val jsonWorkouts = readJsonFile<List<WorkoutSession>>(workoutsFile)
                    val loadedWorkouts = sortWorkouts(pickSource("workouts", jsonWorkouts, dbWorkouts))
                    _workouts.value = loadedWorkouts
                    mirrorToDb("workouts") { dbHelper.replaceAllWorkouts(loadedWorkouts) }
                    if (jsonWorkouts == null) writeJsonFile(workoutsFile, loadedWorkouts)

                    val dbNutrition = runCatching { dbHelper.getAllNutritionDays() }.getOrDefault(emptyList())
                    val jsonNutrition = readJsonFile<List<NutritionDayLog>>(nutritionFile)
                    val loadedNutrition = pickSource("nutrition", jsonNutrition, dbNutrition)
                        .sortedByDescending { it.dateIso }
                    _nutritionDays.value = loadedNutrition
                    mirrorToDb("nutrition") { dbHelper.replaceAllNutritionDays(loadedNutrition) }
                    if (jsonNutrition == null && loadedNutrition.isNotEmpty()) writeJsonFile(nutritionFile, loadedNutrition)

                    val dbBw = runCatching { dbHelper.getAllBodyweightLogs() }.getOrDefault(emptyList())
                    val jsonBw = readJsonFile<List<BodyweightEntry>>(bodyweightFile)
                    val loadedBw = pickSource("bodyweight", jsonBw, dbBw).sortedByDescending { it.dateIso }
                    _bodyweightLogs.value = loadedBw
                    mirrorToDb("bodyweight") { dbHelper.replaceAllBodyweightLogs(loadedBw) }
                    if (jsonBw == null && loadedBw.isNotEmpty()) writeJsonFile(bodyweightFile, loadedBw)

                    _savedFoods.value = readJsonFile(foodsFile) ?: emptyList()
                    _ingredients.value = readJsonFile(ingredientsFile) ?: emptyList()
                    _supplementLogs.value = readJsonFile(supplementLogFile) ?: emptyList()
                    val loadedExercises = readJsonFile<List<AvailableExercise>>(exercisesFile)
                    val defaults = defaultExercises()
                    val baseList = if (loadedExercises.isNullOrEmpty() || loadedExercises.all { it.equipmentOptions.isEmpty() }) {
                        defaults
                    } else {
                        mergeWithCanonicalMuscleGroups(loadedExercises, defaults)
                    }
                    val syncedWithHistory = syncHistoricalExercisesAndEquipment(baseList, loadedWorkouts)
                    _availableExercises.value = syncedWithHistory
                    if (syncedWithHistory != loadedExercises) {
                        writeJsonFile(exercisesFile, syncedWithHistory)
                    }
                }
            } finally {
                loaded.complete(Unit)
                _isLoaded.value = true
            }
        }
    }

    /** Runs [block] on the IO scope after the initial load, serialized with all other writes. */
    private fun mutate(block: suspend () -> Unit) {
        ioScope.launch {
            loaded.await()
            mutex.withLock { block() }
        }
    }

    private inline fun <reified T> readJsonFile(file: File): T? {
        return try {
            if (file.exists()) json.decodeFromString<T>(file.readText()) else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read ${file.name}; keeping a .corrupt copy", e)
            runCatching { file.copyTo(File(file.parentFile, "${file.name}.corrupt"), overwrite = true) }
            null
        }
    }

    private inline fun <reified T> writeJsonFile(file: File, data: T) {
        try {
            val content = json.encodeToString(data)
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(content)
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write ${file.name}", e)
        }
    }

    /** Prefers the JSON copy; falls back to the SQLite mirror only if JSON is missing/unreadable. */
    private fun <T> pickSource(name: String, fromJson: List<T>?, fromDb: List<T>): List<T> {
        if (fromJson != null) return fromJson
        if (fromDb.isNotEmpty()) Log.w(TAG, "$name JSON missing or unreadable; restored ${fromDb.size} items from SQLite")
        return fromDb
    }

    /** Mirrors data into SQLite. Failures are logged (not fatal) since JSON is the source of truth. */
    private inline fun mirrorToDb(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e(TAG, "SQLite mirror of $name failed", e)
        }
    }

    /** Settings fields that influence scheduled alarms. */
    private fun SettingsData.reminderInputs(): List<Any> = listOf(
        gymRemindersEnabled, gymReminderMinutesBefore, workoutDays, workoutTimes,
        nutritionReminderEnabled, nutritionReminderHour
    )

    private var lastSyncedReminderInputs: List<Any>? = null

    /**
     * Reschedules alarms only when a reminder-related setting changed. Settings are written on every
     * keystroke and tab switch (lastScreen), which used to hit AlarmManager each time for nothing.
     * Must be called under [mutex].
     */
    private fun syncRemindersIfChanged() {
        val settings = _settings.value
        val inputs = settings.reminderInputs()
        if (inputs == lastSyncedReminderInputs) return
        runCatching { GymNotificationHelper.syncScheduledReminders(context, settings) }
            .onSuccess { lastSyncedReminderInputs = inputs }
            .onFailure { Log.e(TAG, "Failed to sync reminders", it) }
    }

    private fun persistWorkouts(list: List<WorkoutSession>) {
        val sorted = sortWorkouts(list)
        _workouts.value = sorted
        mirrorToDb("workouts") { dbHelper.replaceAllWorkouts(sorted) }
        writeJsonFile(workoutsFile, sorted)
    }

    private fun persistNutrition(list: List<NutritionDayLog>) {
        val sorted = list.sortedByDescending { it.dateIso }
        _nutritionDays.value = sorted
        mirrorToDb("nutrition") { dbHelper.replaceAllNutritionDays(sorted) }
        writeJsonFile(nutritionFile, sorted)
    }

    private fun persistBodyweight(list: List<BodyweightEntry>) {
        val sorted = list.sortedByDescending { it.dateIso }
        _bodyweightLogs.value = sorted
        mirrorToDb("bodyweight") { dbHelper.replaceAllBodyweightLogs(sorted) }
        writeJsonFile(bodyweightFile, sorted)
    }

    private fun persistExercises(list: List<AvailableExercise>) {
        _availableExercises.value = list
        writeJsonFile(exercisesFile, list)
    }

    private fun persistFoods(list: List<FoodItem>) {
        val sorted = list.sortedWith(FOOD_COMPARATOR)
        _savedFoods.value = sorted
        writeJsonFile(foodsFile, sorted)
    }

    private fun persistIngredients(list: List<Ingredient>) {
        val sorted = list.sortedBy { it.name.lowercase() }
        _ingredients.value = sorted
        writeJsonFile(ingredientsFile, sorted)
    }

    /** Stable id so default catalog entries keep the same id across launches. */
    private fun stableId(name: String): String =
        UUID.nameUUIDFromBytes("exercise:${name.trim().lowercase()}".toByteArray()).toString()

    /** Newest date first; sessions on the same date keep their relative order (newest logged first). */
    private fun sortWorkouts(list: List<WorkoutSession>): List<WorkoutSession> =
        list.sortedByDescending { it.dateIso }

    private fun defaultExercises(): List<AvailableExercise> =
        CanonicalMuscleGroups.ALL.map { spec ->
            AvailableExercise(
                id = stableId(spec.name),
                name = spec.name,
                defaultEquipment = spec.defaultEquipment,
                equipmentOptions = spec.equipmentOptions,
                bodyRegion = spec.region.name,
                categories = listOf(spec.region.label)
            )
        }

    private fun mergeWithCanonicalMuscleGroups(
        existing: List<AvailableExercise>,
        defaults: List<AvailableExercise>
    ): List<AvailableExercise> {
        val result = existing.map { ex ->
            val updatedRegion = ex.bodyRegion.ifBlank { ex.resolvedBodyRegion.name }
            val updatedCats = ex.categories.ifEmpty {
                val baseCats = ex.copy(bodyRegion = updatedRegion).effectiveCategories.toMutableList()
                if (ex.name.equals("Chest", ignoreCase = true) && baseCats.none { it.equals("Push", ignoreCase = true) }) {
                    baseCats.add(0, "Push")
                }
                baseCats
            }
            ex.copy(bodyRegion = updatedRegion, categories = updatedCats)
        }.toMutableList()

        defaults.forEach { def ->
            if (result.none { it.name.equals(def.name, ignoreCase = true) }) {
                if (def.name.equals("Chest", ignoreCase = true)) result.add(0, def) else result.add(def)
            }
        }
        return result
    }

    /**
     * Ensures every muscle group and machine/equipment ever logged in [workouts] is present in
     * the available exercises catalog so historical styles are always visible and can be moved/merged.
     */
    private fun syncHistoricalExercisesAndEquipment(
        exercises: List<AvailableExercise>,
        workouts: List<WorkoutSession>
    ): List<AvailableExercise> {
        val result = exercises.toMutableList()
        workouts.forEach { session ->
            session.exercises.forEach { logged ->
                val exName = logged.exerciseName.trim()
                val equipName = logged.equipment.trim()
                if (exName.isNotEmpty()) {
                    val idx = result.indexOfFirst { it.name.equals(exName, ignoreCase = true) }
                    if (idx >= 0) {
                        val existing = result[idx]
                        val opts = existing.effectiveEquipmentOptions
                        if (equipName.isNotEmpty() && opts.none { it.equals(equipName, ignoreCase = true) }) {
                            result[idx] = existing.copy(equipmentOptions = opts + equipName)
                        }
                    } else {
                        val eq = equipName.ifEmpty { "Machine" }
                        result.add(
                            AvailableExercise(
                                id = stableId(exName),
                                name = exName,
                                defaultEquipment = eq,
                                equipmentOptions = listOf(eq),
                                bodyRegion = CanonicalMuscleGroups.findRegionForExerciseName(exName).name
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    /**
     * Settings are updated in memory immediately (so text fields bound to them don't lag or drop
     * characters) and persisted in the background. Updates made before the initial load are queued.
     */
    fun updateSettings(update: (SettingsData) -> SettingsData) {
        val applyNow = loaded.isCompleted
        if (applyNow) _settings.update(update)
        mutate {
            if (!applyNow) _settings.update(update)
            writeJsonFile(settingsFile, _settings.value)
            syncRemindersIfChanged()
        }
    }

    fun saveActiveWorkoutDraft(draft: ActiveWorkoutDraft?) {
        val validDraft = draft?.takeIf { it.exercises.isNotEmpty() || it.inProgress != null }
        _activeWorkoutDraft.value = validDraft
        mutate {
            if (validDraft == null) {
                runCatching { if (activeDraftFile.exists()) activeDraftFile.delete() }
            } else {
                writeJsonFile(activeDraftFile, validDraft)
            }
        }
    }

    fun saveWorkoutSession(session: WorkoutSession) {
        mutate {
            val current = _workouts.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.id == session.id }
            if (existingIndex >= 0) current[existingIndex] = session else current.add(0, session)
            persistWorkouts(current)
        }
    }

    fun deleteWorkoutSession(id: String) {
        mutate {
            persistWorkouts(_workouts.value.filter { it.id != id })
        }
    }

    fun addFoodLogEntry(dateIso: String, dayName: String, entry: FoodLogEntry) {
        mutate {
            val days = _nutritionDays.value.toMutableList()
            val idx = days.indexOfFirst { it.dateIso == dateIso }
            if (idx >= 0) {
                val day = days[idx]
                days[idx] = day.copy(entries = (day.entries + entry).sortedBy { it.time })
            } else {
                days.add(NutritionDayLog(dateIso = dateIso, dayName = dayName, entries = listOf(entry)))
            }
            persistNutrition(days)
        }
    }

    fun deleteFoodLogEntry(dateIso: String, entryId: String) {
        mutate {
            val days = _nutritionDays.value.toMutableList()
            val idx = days.indexOfFirst { it.dateIso == dateIso }
            if (idx >= 0) {
                days[idx] = days[idx].copy(entries = days[idx].entries.filter { it.id != entryId })
                persistNutrition(days)
            }
        }
    }

    fun updateFoodLogEntry(dateIso: String, updatedEntry: FoodLogEntry) {
        mutate {
            val days = _nutritionDays.value.toMutableList()
            val idx = days.indexOfFirst { it.dateIso == dateIso }
            if (idx >= 0) {
                val updatedEntries = days[idx].entries
                    .map { if (it.id == updatedEntry.id) updatedEntry else it }
                    .sortedBy { it.time }
                days[idx] = days[idx].copy(entries = updatedEntries)
                persistNutrition(days)
            }
        }
    }

    fun copyNutritionDayEntries(sourceDateIso: String, targetDateIso: String, targetDayName: String) {
        mutate {
            val days = _nutritionDays.value.toMutableList()
            val sourceDay = days.find { it.dateIso == sourceDateIso } ?: return@mutate
            if (sourceDay.entries.isEmpty()) return@mutate
            val clonedEntries = sourceDay.entries.map { it.copy(id = UUID.randomUUID().toString()) }

            val targetIdx = days.indexOfFirst { it.dateIso == targetDateIso }
            if (targetIdx >= 0) {
                val targetDay = days[targetIdx]
                days[targetIdx] = targetDay.copy(entries = (targetDay.entries + clonedEntries).sortedBy { it.time })
            } else {
                days.add(NutritionDayLog(dateIso = targetDateIso, dayName = targetDayName, entries = clonedEntries.sortedBy { it.time }))
            }
            persistNutrition(days)
        }
    }

    fun exportFullBackupJson(): String = json.encodeToString(
        AppFullBackup(
            settings = _settings.value,
            workouts = _workouts.value,
            nutritionDays = _nutritionDays.value,
            bodyweightLogs = _bodyweightLogs.value,
            savedFoods = _savedFoods.value,
            availableExercises = _availableExercises.value,
            supplementLogs = _supplementLogs.value,
            ingredients = _ingredients.value
        )
    )

    fun importFullBackupJson(rawJson: String, onResult: (Boolean) -> Unit = {}) {
        try {
            require(rawJson.length <= MAX_BACKUP_CHARS) { "Backup file too large" }
            val imported = json.decodeFromString<AppFullBackup>(rawJson)
            mutate {
                val importedSettings = imported.settings.sanitized()
                _settings.value = importedSettings
                writeJsonFile(settingsFile, importedSettings)
                syncRemindersIfChanged()

                persistWorkouts((_workouts.value + imported.workouts).distinctBy { it.id })
                persistNutrition((_nutritionDays.value + imported.nutritionDays).distinctBy { it.dateIso })
                persistBodyweight((_bodyweightLogs.value + imported.bodyweightLogs).distinctBy { it.dateIso })

                if (imported.savedFoods.isNotEmpty()) {
                    persistFoods((_savedFoods.value + imported.savedFoods).distinctBy { it.name.trim().lowercase() })
                }
                if (imported.ingredients.isNotEmpty()) {
                    persistIngredients((_ingredients.value + imported.ingredients).distinctBy { it.name.trim().lowercase() })
                }
                if (imported.availableExercises.isNotEmpty()) {
                    persistExercises((_availableExercises.value + imported.availableExercises).distinctBy { it.name.trim().lowercase() })
                }
                if (imported.supplementLogs.isNotEmpty()) {
                    val mergedSup = (_supplementLogs.value + imported.supplementLogs)
                        .distinctBy { it.dateIso }
                        .sortedByDescending { it.dateIso }
                    _supplementLogs.value = mergedSup
                    writeJsonFile(supplementLogFile, mergedSup)
                }
            }
            onResult(true)
        } catch (e: Exception) {
            Log.e(TAG, "Backup import failed", e)
            onResult(false)
        }
    }

    /**
     * Saves a food. If a food with the same name already exists (and a different id), it is
     * updated in place instead of creating a duplicate; its favorite flag is kept.
     */
    fun saveFoodItem(item: FoodItem) {
        mutate {
            val current = _savedFoods.value.toMutableList()
            var index = current.indexOfFirst { it.id == item.id }
            var toSave = item
            if (index < 0) {
                index = current.indexOfFirst { it.name.trim().equals(item.name.trim(), ignoreCase = true) }
                if (index >= 0) {
                    val existing = current[index]
                    toSave = item.copy(id = existing.id, isFavorite = existing.isFavorite || item.isFavorite)
                }
            }
            if (index >= 0) current[index] = toSave else current.add(toSave)
            persistFoods(current)
        }
    }

    fun toggleFoodFavorite(itemId: String) {
        mutate {
            persistFoods(_savedFoods.value.map { if (it.id == itemId) it.copy(isFavorite = !it.isFavorite) else it })
        }
    }

    fun deleteFoodItem(itemId: String) {
        mutate {
            persistFoods(_savedFoods.value.filter { it.id != itemId })
        }
    }

    /**
     * Saves a meal-builder ingredient. A new one whose name matches an existing ingredient updates
     * that one instead of creating a duplicate; the remembered grams are kept either way.
     */
    fun saveIngredient(item: Ingredient) {
        mutate {
            val current = _ingredients.value.toMutableList()
            var index = current.indexOfFirst { it.id == item.id }
            if (index < 0) {
                index = current.indexOfFirst { it.name.trim().equals(item.name.trim(), ignoreCase = true) }
            }
            if (index >= 0) {
                val existing = current[index]
                current[index] = item.copy(id = existing.id, lastGrams = item.lastGrams ?: existing.lastGrams)
            } else {
                current.add(item)
            }
            persistIngredients(current)
        }
    }

    fun deleteIngredient(ingredientId: String) {
        mutate {
            persistIngredients(_ingredients.value.filter { it.id != ingredientId })
        }
    }

    /** Remembers how many grams of each ingredient (by id) were just used, to offer them next time. */
    fun rememberIngredientGrams(gramsById: Map<String, Int>) {
        if (gramsById.isEmpty()) return
        mutate {
            persistIngredients(
                _ingredients.value.map { ing ->
                    gramsById[ing.id]?.takeIf { it > 0 }?.let { ing.copy(lastGrams = it) } ?: ing
                }
            )
        }
    }

    fun addAvailableExercise(name: String, defaultEquipment: String = "Machine", bodyRegion: String = "") {
        mutate {
            val current = _availableExercises.value.toMutableList()
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) return@mutate
            val existingIdx = current.indexOfFirst { it.name.equals(trimmedName, ignoreCase = true) }
            val equipment = defaultEquipment.trim().ifBlank { "Machine" }
            val resolvedCategoryLabel = MuscleBodyRegion.resolveCategoryLabel(bodyRegion, trimmedName)
            if (existingIdx < 0) {
                current.add(
                    AvailableExercise(
                        id = UUID.randomUUID().toString(),
                        name = trimmedName,
                        defaultEquipment = equipment,
                        equipmentOptions = listOf(equipment),
                        bodyRegion = resolvedCategoryLabel,
                        categories = listOf(resolvedCategoryLabel)
                    )
                )
            } else {
                val existing = current[existingIdx]
                val nextCats = (existing.effectiveCategories + resolvedCategoryLabel).distinctBy { it.lowercase() }
                current[existingIdx] = existing.copy(bodyRegion = resolvedCategoryLabel, categories = nextCats)
            }
            persistExercises(current)
        }
    }

    fun deleteAvailableExercise(id: String) {
        mutate {
            persistExercises(_availableExercises.value.filter { it.id != id })
        }
    }

    /**
     * Moves a muscle tile ([exerciseId]) earlier ([delta] < 0) or later ([delta] > 0)
     * relative to the currently visible tiles ([visibleIds]), persisting the new grid order.
     */
    fun moveExerciseTile(exerciseId: String, delta: Int, visibleIds: List<String>) {
        if (delta == 0) return
        mutate {
            val fullList = _availableExercises.value.toMutableList()
            val visiblePos = visibleIds.indexOf(exerciseId)
            if (visiblePos < 0) return@mutate
            val targetVisiblePos = (visiblePos + delta).coerceIn(0, visibleIds.lastIndex)
            if (targetVisiblePos == visiblePos) return@mutate
            val neighborId = visibleIds[targetVisiblePos]

            val idxA = fullList.indexOfFirst { it.id == exerciseId }
            val idxB = fullList.indexOfFirst { it.id == neighborId }
            if (idxA >= 0 && idxB >= 0 && idxA != idxB) {
                val tmp = fullList[idxA]
                fullList[idxA] = fullList[idxB]
                fullList[idxB] = tmp
                persistExercises(fullList)
            }
        }
    }

    /**
     * Updates which top-level category tabs (e.g. "Push", "Pull", "Upper") a smaller muscle tile belongs to.
     */
    fun setExerciseCategories(exerciseId: String, newCategories: List<String>) {
        mutate {
            val cleaned = newCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            if (cleaned.isEmpty()) return@mutate
            val primary = cleaned.first()
            persistExercises(
                _availableExercises.value.map { ex ->
                    if (ex.id == exerciseId) ex.copy(bodyRegion = primary, categories = cleaned) else ex
                }
            )

            val curCats = _settings.value.workoutCategories.toMutableList()
            var settingsChanged = false
            cleaned.forEach { cat ->
                if (curCats.none { it.equals(cat, ignoreCase = true) }) {
                    curCats.add(cat)
                    settingsChanged = true
                }
            }
            if (settingsChanged) {
                _settings.update { it.copy(workoutCategories = curCats) }
                writeJsonFile(settingsFile, _settings.value)
            }
        }
    }

    /**
     * Creates a new top-level category tile on the Workout Log screen and assigns [memberExerciseIds] into it.
     */
    fun addWorkoutCategory(categoryName: String, memberExerciseIds: Set<String> = emptySet()) {
        val trimmed = categoryName.trim()
        if (trimmed.isEmpty() || trimmed.equals("All", ignoreCase = true)) return
        mutate {
            val curCats = _settings.value.workoutCategories.toMutableList()
            if (curCats.none { it.equals(trimmed, ignoreCase = true) }) {
                curCats.add(trimmed)
                _settings.update { it.copy(workoutCategories = curCats) }
                writeJsonFile(settingsFile, _settings.value)
            }
            if (memberExerciseIds.isNotEmpty()) {
                persistExercises(
                    _availableExercises.value.map { ex ->
                        if (ex.id in memberExerciseIds) {
                            ex.copy(categories = (ex.effectiveCategories + trimmed).distinctBy { it.lowercase() })
                        } else ex
                    }
                )
            }
        }
    }

    /**
     * Renames or updates a top-level category tile and syncs which smaller muscle tiles belong inside it.
     */
    fun updateWorkoutCategory(
        oldCategoryName: String,
        newCategoryName: String,
        memberExerciseIds: Set<String>
    ) {
        val oldTrimmed = oldCategoryName.trim()
        val newTrimmed = newCategoryName.trim().ifEmpty { oldTrimmed }
        if (oldTrimmed.isEmpty() || newTrimmed.equals("All", ignoreCase = true)) return
        mutate {
            val curCats = _settings.value.workoutCategories.map { cat ->
                if (cat.equals(oldTrimmed, ignoreCase = true)) newTrimmed else cat
            }.distinctBy { it.lowercase() }
            _settings.update { it.copy(workoutCategories = curCats) }
            writeJsonFile(settingsFile, _settings.value)

            val fallbackCat = curCats.firstOrNull() ?: "Push"
            persistExercises(
                _availableExercises.value.map { ex ->
                    val withoutOldOrNew = ex.effectiveCategories.filterNot {
                        it.equals(oldTrimmed, ignoreCase = true) || it.equals(newTrimmed, ignoreCase = true)
                    }
                    val finalCats = if (ex.id in memberExerciseIds) {
                        (withoutOldOrNew + newTrimmed).distinctBy { it.lowercase() }
                    } else {
                        withoutOldOrNew.ifEmpty { listOf(fallbackCat) }
                    }
                    ex.copy(bodyRegion = finalCats.first(), categories = finalCats)
                }
            )
        }
    }

    /**
     * Moves a top-level category chip left ([delta] < 0) or right ([delta] > 0) in the top bar.
     */
    fun moveWorkoutCategory(categoryName: String, delta: Int) {
        if (delta == 0) return
        mutate {
            val curCats = _settings.value.workoutCategories.toMutableList()
            val idx = curCats.indexOfFirst { it.equals(categoryName, ignoreCase = true) }
            if (idx < 0) return@mutate
            val targetIdx = (idx + delta).coerceIn(0, curCats.lastIndex)
            if (targetIdx == idx) return@mutate
            val tmp = curCats[idx]
            curCats[idx] = curCats[targetIdx]
            curCats[targetIdx] = tmp
            _settings.update { it.copy(workoutCategories = curCats) }
            writeJsonFile(settingsFile, _settings.value)
        }
    }

    /**
     * Deletes a top-level category chip without deleting the smaller muscle tiles inside it.
     */
    fun deleteWorkoutCategory(categoryName: String) {
        val trimmed = categoryName.trim()
        mutate {
            val curCats = _settings.value.workoutCategories.filterNot { it.equals(trimmed, ignoreCase = true) }
            if (curCats.isEmpty()) return@mutate
            _settings.update { it.copy(workoutCategories = curCats) }
            writeJsonFile(settingsFile, _settings.value)

            val fallbackCat = curCats.first()
            persistExercises(
                _availableExercises.value.map { ex ->
                    if (ex.belongsToCategory(trimmed)) {
                        val remaining = ex.effectiveCategories.filterNot { it.equals(trimmed, ignoreCase = true) }
                            .ifEmpty { listOf(fallbackCat) }
                        ex.copy(bodyRegion = remaining.first(), categories = remaining)
                    } else ex
                }
            )
        }
    }

    fun addEquipmentToExercise(exerciseName: String, equipment: String, makeDefault: Boolean = false) {
        mutate {
            val trimmed = equipment.trim()
            if (trimmed.isEmpty()) return@mutate
            persistExercises(
                _availableExercises.value.map { ex ->
                    if (ex.name.equals(exerciseName, ignoreCase = true)) {
                        val options = ex.effectiveEquipmentOptions
                        val updatedOptions = if (options.none { it.equals(trimmed, ignoreCase = true) }) options + trimmed else options
                        ex.copy(
                            defaultEquipment = if (makeDefault) trimmed else ex.defaultEquipment,
                            equipmentOptions = updatedOptions
                        )
                    } else ex
                }
            )
        }
    }

    fun removeEquipmentFromExercise(exerciseName: String, equipment: String) {
        mutate {
            persistExercises(
                _availableExercises.value.map { ex ->
                    if (ex.name.equals(exerciseName, ignoreCase = true)) {
                        val remaining = ex.effectiveEquipmentOptions.filterNot { it.equals(equipment, ignoreCase = true) }
                        val nextDefault = if (ex.defaultEquipment.equals(equipment, ignoreCase = true)) {
                            remaining.firstOrNull() ?: "Machine"
                        } else ex.defaultEquipment
                        ex.copy(defaultEquipment = nextDefault, equipmentOptions = remaining)
                    } else ex
                }
            )
        }
    }

    fun setDefaultEquipmentForExercise(exerciseName: String, defaultEquipment: String) {
        mutate {
            val trimmed = defaultEquipment.trim()
            if (trimmed.isEmpty()) return@mutate
            persistExercises(
                _availableExercises.value.map { ex ->
                    if (ex.name.equals(exerciseName, ignoreCase = true)) {
                        val options = ex.effectiveEquipmentOptions
                        val updatedOptions = if (options.none { it.equals(trimmed, ignoreCase = true) }) {
                            listOf(trimmed) + options
                        } else {
                            listOf(options.first { it.equals(trimmed, ignoreCase = true) }) +
                                options.filterNot { it.equals(trimmed, ignoreCase = true) }
                        }
                        ex.copy(defaultEquipment = trimmed, equipmentOptions = updatedOptions)
                    } else ex
                }
            )
        }
    }

    fun renameEquipmentOption(exerciseName: String, oldEquipment: String, newEquipment: String) {
        val trimmedNew = newEquipment.trim()
        if (trimmedNew.isEmpty()) return
        moveOrMergeMachineAndHistory(
            sourceExerciseName = exerciseName,
            sourceEquipment = oldEquipment,
            targetExerciseName = exerciseName,
            targetEquipment = trimmedNew
        )
    }

    /**
     * Rewrites workout sessions, active workout draft, and routine templates when an exercise or
     * equipment style is moved/merged. Returns the number of historical sessions migrated.
     */
    private fun rewriteExerciseHistory(
        remapLogged: (LoggedExercise) -> LoggedExercise?,
        remapRoutineItem: (RoutineExerciseItem) -> RoutineExerciseItem
    ): Int {
        var migratedSessionsCount = 0
        val updatedWorkouts = _workouts.value.map { session ->
            var sessionTouched = false
            val remapped = session.exercises.map { logged ->
                val next = remapLogged(logged)
                if (next != null) {
                    sessionTouched = true
                    next
                } else logged
            }
            if (sessionTouched) {
                migratedSessionsCount++
                session.copy(exercises = remapped.consolidateDuplicates())
            } else session
        }
        persistWorkouts(updatedWorkouts)

        _activeWorkoutDraft.value?.let { draft ->
            val newDraft = draft.copy(
                exercises = draft.exercises.map { remapLogged(it) ?: it }.consolidateDuplicates()
            )
            _activeWorkoutDraft.value = newDraft
            writeJsonFile(activeDraftFile, newDraft)
        }

        val curSettings = _settings.value
        if (curSettings.workoutTemplates.isNotEmpty()) {
            val updatedTemplates = curSettings.workoutTemplates.map { tpl ->
                val updatedItems = tpl.exercises
                    .map(remapRoutineItem)
                    .distinctBy { "${it.exerciseName.lowercase()}|${it.equipment.lowercase()}" }
                tpl.copy(exercises = updatedItems)
            }
            _settings.update { it.copy(workoutTemplates = updatedTemplates) }
            writeJsonFile(settingsFile, _settings.value)
        }
        return migratedSessionsCount
    }

    /**
     * Moves or merges a machine/style ([sourceExerciseName] + [sourceEquipment]) into
     * ([targetExerciseName] + [targetEquipment]) and migrates 100% of historical workout logs,
     * active drafts, and saved routines so the target has the complete unified exercise history.
     */
    fun moveOrMergeMachineAndHistory(
        sourceExerciseName: String,
        sourceEquipment: String,
        targetExerciseName: String,
        targetEquipment: String,
        onResult: (Int) -> Unit = {}
    ) {
        mutate {
            val srcEx = sourceExerciseName.trim()
            val srcEq = sourceEquipment.trim()
            val dstEx = targetExerciseName.trim()
            val dstEq = targetEquipment.trim()
            if (srcEx.isEmpty() || srcEq.isEmpty() || dstEx.isEmpty() || dstEq.isEmpty() ||
                (srcEx.equals(dstEx, ignoreCase = true) && srcEq.equals(dstEq, ignoreCase = true))
            ) {
                onResult(0)
                return@mutate
            }

            val migratedSessionsCount = rewriteExerciseHistory(
                remapLogged = { logged ->
                    if (logged.exerciseName.equals(srcEx, ignoreCase = true) &&
                        logged.equipment.equals(srcEq, ignoreCase = true)
                    ) logged.copy(exerciseName = dstEx, equipment = dstEq) else null
                },
                remapRoutineItem = { item ->
                    if (item.exerciseName.equals(srcEx, ignoreCase = true) &&
                        item.equipment.equals(srcEq, ignoreCase = true)
                    ) RoutineExerciseItem(exerciseName = dstEx, equipment = dstEq) else item
                }
            )

            persistExercises(
                _availableExercises.value.map { ex ->
                    when {
                        ex.name.equals(srcEx, ignoreCase = true) && srcEx.equals(dstEx, ignoreCase = true) -> {
                            val replaced = ex.effectiveEquipmentOptions.map { opt ->
                                if (opt.equals(srcEq, ignoreCase = true)) dstEq else opt
                            }.distinctBy { it.lowercase() }
                            val finalOpts = if (replaced.none { it.equals(dstEq, ignoreCase = true) }) replaced + dstEq else replaced
                            val nextDef = if (ex.defaultEquipment.equals(srcEq, ignoreCase = true)) dstEq else ex.defaultEquipment
                            ex.copy(defaultEquipment = nextDef, equipmentOptions = finalOpts)
                        }
                        ex.name.equals(srcEx, ignoreCase = true) -> {
                            val finalOpts = ex.effectiveEquipmentOptions
                                .filterNot { it.equals(srcEq, ignoreCase = true) }
                                .ifEmpty { listOf("Machine") }
                            val nextDef = if (ex.defaultEquipment.equals(srcEq, ignoreCase = true)) finalOpts.first() else ex.defaultEquipment
                            ex.copy(defaultEquipment = nextDef, equipmentOptions = finalOpts)
                        }
                        ex.name.equals(dstEx, ignoreCase = true) -> {
                            val opts = ex.effectiveEquipmentOptions
                            val finalOpts = if (opts.none { it.equals(dstEq, ignoreCase = true) }) opts + dstEq else opts
                            ex.copy(equipmentOptions = finalOpts)
                        }
                        else -> ex
                    }
                }
            )

            onResult(migratedSessionsCount)
        }
    }

    /**
     * Merges an entire muscle group category ([sourceExerciseName]) into another muscle group
     * ([targetExerciseName]), moving all of its machines/styles and rewriting 100% of its
     * historical workout sessions to [targetExerciseName].
     */
    fun mergeEntireMuscleCategory(
        sourceExerciseName: String,
        targetExerciseName: String,
        deleteSourceCategory: Boolean = false,
        onResult: (Int) -> Unit = {}
    ) {
        mutate {
            val srcEx = sourceExerciseName.trim()
            val dstEx = targetExerciseName.trim()
            if (srcEx.isEmpty() || dstEx.isEmpty() || srcEx.equals(dstEx, ignoreCase = true)) {
                onResult(0)
                return@mutate
            }

            val migratedSessionsCount = rewriteExerciseHistory(
                remapLogged = { logged ->
                    if (logged.exerciseName.equals(srcEx, ignoreCase = true)) logged.copy(exerciseName = dstEx) else null
                },
                remapRoutineItem = { item ->
                    if (item.exerciseName.equals(srcEx, ignoreCase = true)) item.copy(exerciseName = dstEx) else item
                }
            )

            val sourceOpts = _availableExercises.value
                .find { it.name.equals(srcEx, ignoreCase = true) }
                ?.effectiveEquipmentOptions ?: emptyList()

            var updatedExercises = _availableExercises.value.map { ex ->
                if (ex.name.equals(dstEx, ignoreCase = true)) {
                    ex.copy(equipmentOptions = (ex.effectiveEquipmentOptions + sourceOpts).distinctBy { it.lowercase() })
                } else ex
            }
            if (deleteSourceCategory) {
                updatedExercises = updatedExercises.filterNot { it.name.equals(srcEx, ignoreCase = true) }
            }
            persistExercises(updatedExercises)

            onResult(migratedSessionsCount)
        }
    }

    fun restoreMissingCanonicalMuscleGroups() {
        mutate {
            persistExercises(mergeWithCanonicalMuscleGroups(_availableExercises.value, defaultExercises()))
        }
    }

    /**
     * Replaces (or, when [updated] is null, removes) the logged exercise identified by
     * [exerciseName] + [equipment] on [dateIso]. Sessions left without exercises are dropped.
     */
    fun updateLoggedExercise(dateIso: String, exerciseName: String, equipment: String, updated: LoggedExercise?) {
        mutate {
            fun LoggedExercise.matches(name: String, equip: String) =
                this.exerciseName.equals(name, ignoreCase = true) && this.equipment.equals(equip, ignoreCase = true)

            val sessions = _workouts.value
            val owner = sessions.firstOrNull { s ->
                s.dateIso == dateIso && s.exercises.any { it.matches(exerciseName, equipment) }
            }?.id
            val result = sessions.mapNotNull { s ->
                if (s.dateIso != dateIso) return@mapNotNull s
                var exercises = s.exercises.filterNot {
                    it.matches(exerciseName, equipment) ||
                        (updated != null && it.matches(updated.exerciseName, updated.equipment))
                }
                if (updated != null && s.id == owner) {
                    val idx = s.exercises.indexOfFirst { it.matches(exerciseName, equipment) }
                    exercises = exercises.toMutableList().also { it.add(idx.coerceIn(0, it.size), updated) }
                }
                if (exercises.isEmpty()) null else s.copy(exercises = exercises)
            }
            persistWorkouts(result)
        }
    }

    /** Changes the taken-count of a supplement on [dateIso] by [delta], clamped to 0..[max]. */
    fun adjustSupplementCount(dateIso: String, supplementId: String, delta: Int, max: Int) {
        mutate {
            val logs = _supplementLogs.value.toMutableList()
            val index = logs.indexOfFirst { it.dateIso == dateIso }
            val existing = if (index >= 0) logs[index] else SupplementDayLog(dateIso)
            val newCount = ((existing.counts[supplementId] ?: 0) + delta).coerceIn(0, max.coerceAtLeast(0))
            val updated = existing.copy(counts = existing.counts + (supplementId to newCount))
            if (index >= 0) logs[index] = updated else logs.add(updated)
            val sorted = logs.sortedByDescending { it.dateIso }
            _supplementLogs.value = sorted
            writeJsonFile(supplementLogFile, sorted)
        }
    }

    /** Logs or updates morning bodyweight (in kg) for [dateIso] in both SQLite and JSON. */
    fun logBodyweight(dateIso: String, weightKg: Double) {
        mutate {
            val list = _bodyweightLogs.value.toMutableList()
            val index = list.indexOfFirst { it.dateIso == dateIso }
            val entry = BodyweightEntry(dateIso = dateIso, weightKg = weightKg)
            if (index >= 0) list[index] = entry else list.add(entry)
            persistBodyweight(list)
        }
    }
}
