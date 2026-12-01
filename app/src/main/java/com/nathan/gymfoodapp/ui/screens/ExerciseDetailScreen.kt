package com.nathan.gymfoodapp.ui.screens

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.notifications.GymNotificationHelper
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatWeightInput
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

@OptIn(ExperimentalFoundationApi::class, kotlinx.coroutines.FlowPreview::class)
@Composable
fun ExerciseDetailScreen(
    exerciseName: String,
    initialExercise: LoggedExercise?,
    defaultEquipment: String = "",
    findInCurrentSession: (String) -> LoggedExercise? = { null },
    findPrevious: (String) -> LoggedExercise? = { null },
    getHistoryForEquipment: (String) -> List<Pair<String, LoggedExercise>> = { emptyList() },
    equipmentOptions: List<String>,
    onAddEquipmentOption: (String) -> Unit,
    onRemoveEquipmentOption: (String) -> Unit,
    onSetDefaultEquipmentOption: (String) -> Unit = {},
    onRenameEquipmentOption: (String, String) -> Unit = { _, _ -> },
    allExercises: List<AvailableExercise> = emptyList(),
    historicalWorkouts: List<WorkoutSession> = emptyList(),
    onMoveOrMergeMachine: (sourceMachine: String, targetMuscle: String, targetMachine: String, onDone: (Int) -> Unit) -> Unit = { _, _, _, _ -> },
    onMergeEntireCategory: (targetMuscle: String, deleteSource: Boolean, onDone: (Int) -> Unit) -> Unit = { _, _, _ -> },
    settings: SettingsData,
    onProgressChanged: ((LoggedExercise) -> Unit)? = null,
    onSaveExercise: (LoggedExercise) -> Unit,
    onNavigateBack: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showManageMachinesDialog by remember { mutableStateOf(false) }

    fun buildSeededSets(seed: LoggedExercise?, fallbackWeight: Double = seed?.weightKg ?: 0.0, count: Int = 3): List<ExerciseSet> {
        if (seed != null && seed.sets.isNotEmpty()) {
            return seed.sets.mapIndexed { idx, s -> s.copy(setNumber = idx + 1, weightKg = s.weightKg ?: seed.weightKg) }
        }
        val minReps = minOf(settings.minReps, settings.maxReps)
        val maxReps = maxOf(settings.minReps, settings.maxReps)
        val minRir = minOf(settings.minRir, settings.maxRir)
        val maxRir = maxOf(settings.minRir, settings.maxRir)
        val defaultReps = (minReps + 2).coerceIn(minReps, maxReps)
        val defaultRir = (minRir + 1).coerceIn(minRir, maxRir)
        return (1..count).map {
            ExerciseSet(setNumber = it, reps = defaultReps, repsInReserve = defaultRir, weightKg = fallbackWeight)
        }
    }

    var equipment by remember(exerciseName) {
        val initialEquip = initialExercise?.equipment
            ?: defaultEquipment.takeIf { it.isNotBlank() && equipmentOptions.any { opt -> opt.equals(it, ignoreCase = true) } }
            ?: equipmentOptions.firstOrNull()
            ?: defaultEquipment.ifBlank { "Standard" }
        mutableStateOf(initialEquip)
    }

    val setsData = remember(exerciseName) {
        mutableStateListOf<ExerciseSet>().apply { addAll(buildSeededSets(initialExercise)) }
    }

    var activeSetIndex by remember(exerciseName) { mutableIntStateOf(0) }

    var weightText by remember(exerciseName) {
        val firstSetWeight = setsData.firstOrNull()?.weightKg ?: initialExercise?.weightKg ?: 0.0
        mutableStateOf(formatWeightInput(firstSetWeight))
    }

    fun updateActiveSetWeight(newText: String) {
        weightText = newText
        val parsed = newText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
        if (activeSetIndex in setsData.indices) {
            val oldWeight = setsData[activeSetIndex].weightKg ?: 0.0
            setsData[activeSetIndex] = setsData[activeSetIndex].copy(weightKg = parsed)
            for (i in (activeSetIndex + 1) until setsData.size) {
                val w = setsData[i].weightKg ?: 0.0
                if (w == 0.0 || w == oldWeight) {
                    setsData[i] = setsData[i].copy(weightKg = parsed)
                }
            }
        }
    }

    fun selectSetTab(index: Int) {
        activeSetIndex = index
        weightText = formatWeightInput(setsData.getOrNull(index)?.weightKg ?: 0.0)
    }

    fun selectEquipment(opt: String) {
        equipment = opt
        val inSession = findInCurrentSession(opt)
        val prev = findPrevious(opt)
        val seed = inSession ?: prev
        setsData.clear()
        setsData.addAll(buildSeededSets(seed, prev?.weightKg ?: 0.0, 3))
        activeSetIndex = 0
        weightText = formatWeightInput(setsData.firstOrNull()?.weightKg ?: seed?.weightKg ?: 0.0)
    }

    var showAddEquipmentDialog by remember { mutableStateOf(false) }
    var newEquipmentName by remember { mutableStateOf("") }
    var equipmentToDelete by remember { mutableStateOf<String?>(null) }

    // Gym Rest Timer State
    var timerSecondsRemaining by remember { mutableIntStateOf(0) }
    var timerTotalSeconds by remember { mutableIntStateOf(settings.restTimerDefaultSeconds) }
    var timerRunning by remember { mutableStateOf(false) }
    var timerEndElapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(timerRunning, timerEndElapsedMs) {
        while (timerRunning) {
            val remainingMs = timerEndElapsedMs - SystemClock.elapsedRealtime()
            if (remainingMs <= 0L) {
                timerSecondsRemaining = 0
                timerRunning = false
                haptics?.successBuzz()
                if (settings.restTimerNotificationsEnabled) {
                    val activeW = weightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                    GymNotificationHelper.notifyRestTimerComplete(
                        context = context,
                        exerciseName = exerciseName,
                        equipment = equipment,
                        weightKg = activeW
                    )
                }
                break
            }
            timerSecondsRemaining = ((remainingMs + 999L) / 1000L).toInt()
            delay(200L)
        }
    }

    if (onProgressChanged != null) {
        val baseline = remember(exerciseName) { setsData.toList() to equipment }
        LaunchedEffect(exerciseName) {
            snapshotFlow { setsData.toList() to equipment }
                .drop(1)
                .filter { it != baseline }
                .debounce(300L)
                .collect { (sets, equip) ->
                    val fallback = weightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                    val normalized = sets.mapIndexed { i, s -> s.copy(setNumber = i + 1, weightKg = s.weightKg ?: fallback) }
                    onProgressChanged(
                        LoggedExercise(
                            exerciseName = exerciseName,
                            weightKg = normalized.maxOfOrNull { it.weightKg ?: 0.0 } ?: fallback,
                            equipment = equip,
                            sets = normalized
                        )
                    )
                }
        }
    }

    val historyForStyle = remember(equipment, getHistoryForEquipment) {
        getHistoryForEquipment(equipment)
    }

    val historicalBest1RM = remember(historyForStyle) {
        historyForStyle.maxOfOrNull { it.second.estimated1RM } ?: 0.0
    }

    val currentSetsSnapshot = setsData.toList()
    val totalVolume = remember(currentSetsSnapshot) {
        currentSetsSnapshot.sumOf { set -> ((set.weightKg ?: 0.0) * set.reps).roundToLong() }
    }
    val bestSetFor1RM = remember(currentSetsSnapshot) {
        currentSetsSnapshot.maxByOrNull { set ->
            calculateRirAdjusted1RM(set.weightKg ?: 0.0, set.reps, set.repsInReserve)
        }
    }
    val estimated1RM = remember(bestSetFor1RM) {
        bestSetFor1RM?.let { calculateRirAdjusted1RM(it.weightKg ?: 0.0, it.reps, it.repsInReserve) } ?: 0.0
    }
    val isNewPr = estimated1RM > 0.0 && historicalBest1RM > 0.0 && (estimated1RM - historicalBest1RM) >= 0.05

    val scrollState = rememberScrollState()

    ObsidianBackdrop(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = exerciseName,
                subtitle = equipment,
                onBackClick = onNavigateBack,
                haptics = haptics,
                trailingAction = {
                    ObsidianIconCircle(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Customize Machines",
                        onClick = { showManageMachinesDialog = true },
                        haptics = haptics
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Progression Sparkline
                if (historyForStyle.isNotEmpty()) {
                    ExerciseProgressionSparklineCard(
                        history = historyForStyle.takeLast(EXERCISE_TREND_MAX_POINTS),
                        live1RM = estimated1RM,
                        liveVolume = totalVolume,
                        haptics = haptics
                    )
                }

                // Dedicated Machine / Style Strip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ObsidianEyebrow(text = "Machine / Style", icon = Icons.Rounded.FitnessCenter, color = InkSecondary)
                        Text(
                            text = "Hold chip to remove",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.5.sp,
                            color = InkMuted
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        equipmentOptions.forEach { opt ->
                            val isSelected = equipment.equals(opt, ignoreCase = true)
                            val isDefaultOpt = defaultEquipment.equals(opt, ignoreCase = true)
                            val chipShape = RoundedCornerShape(12.dp)
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) GoldAuraBright else ObsidianSurface,
                                label = "equipBg"
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(bg)
                                    .border(
                                        border = if (isSelected) BorderStroke(1.15.dp, GoldChampagneRimBrush) else BorderStroke(0.85.dp, ObsidianHairline),
                                        shape = chipShape
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            haptics?.subtleClick()
                                            if (!isSelected) selectEquipment(opt)
                                        },
                                        onLongClick = {
                                            haptics?.favoriteHold()
                                            equipmentToDelete = opt
                                        }
                                    )
                                    .padding(horizontal = 13.dp, vertical = 9.dp)
                            ) {
                                if (isDefaultOpt) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Default",
                                        tint = GoldLuminous,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = opt,
                                    fontFamily = OutfitFontFamily,
                                    color = if (isSelected) InkGold else InkSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp
                                )
                            }
                        }

                        val addShape = RoundedCornerShape(12.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(addShape)
                                .background(ObsidianSurfaceHigh)
                                .border(BorderStroke(0.85.dp, ObsidianBevelRimBrush), addShape)
                                .clickable {
                                    haptics?.subtleClick()
                                    showAddEquipmentDialog = true
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add equipment style",
                                tint = GoldLuminous,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Style",
                                fontFamily = OutfitFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = InkGold
                            )
                        }
                    }
                }

                // UNIFIED WORKING SETS COCKPIT (The Core In-Gym Interface)
                ObsidianSurfaceCard(
                    featured = true,
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Sets Header & +/- Count
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                ObsidianEyebrow(text = "Working Sets", icon = Icons.Rounded.Layers)
                                Text(
                                    text = "Editing Set ${activeSetIndex + 1} of ${setsData.size}",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.sp,
                                        color = InkSecondary,
                                        fontFeatureSettings = TABULAR_NUMS
                                    ),
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val btnShape = RoundedCornerShape(12.dp)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(btnShape)
                                        .background(ObsidianBase)
                                        .border(BorderStroke(0.85.dp, ObsidianHairline), btnShape)
                                        .clickable {
                                            if (setsData.size > 1) {
                                                setsData.removeAt(setsData.lastIndex)
                                                if (activeSetIndex > setsData.lastIndex) {
                                                    selectSetTab(setsData.lastIndex)
                                                }
                                                haptics?.subtleClick()
                                            }
                                        }
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Remove Set", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(btnShape)
                                        .background(GoldAuraBright)
                                        .border(BorderStroke(1.dp, GoldChampagneRimBrush), btnShape)
                                        .clickable {
                                            val prevSet = setsData.lastOrNull()
                                            setsData.add(
                                                ExerciseSet(
                                                    setNumber = setsData.size + 1,
                                                    reps = prevSet?.reps ?: settings.minReps,
                                                    repsInReserve = prevSet?.repsInReserve ?: settings.minRir,
                                                    weightKg = prevSet?.weightKg ?: (weightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0)
                                                )
                                            )
                                            selectSetTab(setsData.lastIndex)
                                            haptics?.subtleClick()
                                        }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add Set", tint = GoldLuminous, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Horizontal Set Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (i in setsData.indices) {
                                val isSelected = activeSetIndex == i
                                val setObj = setsData.getOrNull(i)
                                val currentSetReps = setObj?.reps ?: settings.minReps
                                val currentSetRir = setObj?.repsInReserve ?: settings.minRir
                                val weightLabel = formatWeightInput(setObj?.weightKg ?: 0.0)
                                val tabShape = RoundedCornerShape(14.dp)

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(tabShape)
                                        .background(if (isSelected) GoldAuraBright else ObsidianBase)
                                        .border(
                                            border = if (isSelected) BorderStroke(1.2.dp, GoldChampagneRimBrush) else BorderStroke(0.85.dp, ObsidianHairline),
                                            shape = tabShape
                                        )
                                        .clickable {
                                            haptics?.subtleClick()
                                            selectSetTab(i)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = "SET ${i + 1}",
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.sp,
                                        color = if (isSelected) InkGold else InkMuted
                                    )
                                    Text(
                                        text = if (weightLabel.isNotEmpty()) "${weightLabel}kg × $currentSetReps" else "$currentSetReps reps",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        ),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Text(
                                        text = "RIR $currentSetRir",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 10.5.sp,
                                            color = if (isSelected) InkGold.copy(alpha = 0.85f) else InkSecondary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                }
                            }
                        }

                        // Weight Entry + Quick Steppers
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Load (Set ${activeSetIndex + 1})",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "Auto-fills blank following sets",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.5.sp,
                                        color = InkMuted
                                    )
                                }

                                OutlinedTextField(
                                    value = weightText,
                                    onValueChange = { updateActiveSetWeight(it) },
                                    label = { Text("kg", fontFamily = OutfitFontFamily) },
                                    textStyle = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = InkGold,
                                        fontFeatureSettings = TABULAR_NUMS
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = goldTextFieldColors(),
                                    modifier = Modifier.width(136.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(-5.0, -2.5, +2.5, +5.0, +10.0).forEach { delta ->
                                    val pillShape = RoundedCornerShape(11.dp)
                                    val numStr = if (delta % 1 == 0.0) delta.toInt().toString() else delta.toString()
                                    val label = if (delta > 0) "+$numStr" else numStr
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(pillShape)
                                            .background(if (delta > 0) GoldAura else ObsidianBase)
                                            .border(
                                                BorderStroke(0.85.dp, if (delta > 0) GoldLuminous.copy(alpha = 0.45f) else ObsidianHairline),
                                                pillShape
                                            )
                                            .clickable {
                                                val current = weightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                                                val updated = (current + delta).coerceAtLeast(0.0)
                                                updateActiveSetWeight(formatWeightInput(updated).ifEmpty { "0" })
                                                haptics?.subtleClick()
                                            }
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = TextStyle(
                                                fontFamily = OutfitFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (delta > 0) InkGold else InkSecondary,
                                                fontFeatureSettings = TABULAR_NUMS
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Copy Previous Set
                        if (activeSetIndex > 0) {
                            val prevSet = setsData.getOrNull(activeSetIndex - 1)
                            if (prevSet != null) {
                                val prevW = formatWeightInput(prevSet.weightKg ?: 0.0)
                                val wSummary = if (prevW.isNotEmpty()) "${prevW}kg · " else ""
                                ObsidianSecondaryButton(
                                    text = "Copy Set $activeSetIndex ($wSummary${prevSet.reps} reps · RIR ${prevSet.repsInReserve})",
                                    icon = Icons.Rounded.ContentCopy,
                                    goldAccent = true,
                                    onClick = {
                                        setsData[activeSetIndex] = setsData[activeSetIndex].copy(
                                            reps = prevSet.reps,
                                            repsInReserve = prevSet.repsInReserve,
                                            weightKg = prevSet.weightKg
                                        )
                                        weightText = prevW
                                        haptics?.successBuzz()
                                    },
                                    height = 42.dp,
                                    cornerRadius = 12.dp,
                                    fontSize = 12.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.85.dp)

                        // Reps & RIR Keycaps
                        val currentSet = setsData.getOrNull(activeSetIndex)
                        val currentReps = currentSet?.reps ?: settings.minReps
                        MetricChipSelectorSection(
                            title = "Reps (Set ${activeSetIndex + 1})",
                            valueLabel = "$currentReps reps",
                            minVal = settings.minReps,
                            maxVal = settings.maxReps,
                            selectedValue = currentReps,
                            onValueSelected = { selectedRep ->
                                if (activeSetIndex < setsData.size) {
                                    setsData[activeSetIndex] = setsData[activeSetIndex].copy(reps = selectedRep)
                                }
                            },
                            haptics = haptics
                        )

                        val currentRir = currentSet?.repsInReserve ?: settings.minRir
                        MetricChipSelectorSection(
                            title = "Reps in Reserve (RIR)",
                            valueLabel = "$currentRir RIR",
                            minVal = settings.minRir,
                            maxVal = settings.maxRir,
                            selectedValue = currentRir,
                            onValueSelected = { selectedRir ->
                                if (activeSetIndex < setsData.size) {
                                    setsData[activeSetIndex] = setsData[activeSetIndex].copy(repsInReserve = selectedRir)
                                }
                            },
                            haptics = haptics
                        )
                    }
                }

                // Live Telemetry Strip: Est. 1RM (+ PR Badge) & Total Volume
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ObsidianSurfaceCard(
                        featured = isNewPr,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(15.dp),
                        modifier = Modifier.weight(1.15f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "EST. 1RM",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    color = InkMuted
                                )
                                if (isNewPr) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(GoldMetallicFillBrush)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = InkOnGold, modifier = Modifier.size(11.dp))
                                        Text(
                                            text = "NEW PR",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = InkOnGold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (estimated1RM > 0) "${String.format(Locale.ENGLISH, "%.1f", estimated1RM)} kg" else "-- kg",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkGold,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                            if (bestSetFor1RM != null && (bestSetFor1RM.weightKg ?: 0.0) > 0) {
                                val subText = if (historicalBest1RM > 0) {
                                    "Prev best ${String.format(Locale.ENGLISH, "%.1f", historicalBest1RM)} kg"
                                } else {
                                    "${formatWeightInput(bestSetFor1RM.weightKg ?: 0.0)}kg × ${bestSetFor1RM.reps} (+${bestSetFor1RM.repsInReserve})"
                                }
                                Text(
                                    text = subText,
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = InkSecondary,
                                        fontFeatureSettings = TABULAR_NUMS
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    ObsidianSurfaceCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(15.dp),
                        modifier = Modifier.weight(0.85f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "VOLUME",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                color = InkMuted
                            )
                            Text(
                                text = if (totalVolume > 0) "$totalVolume kg" else "-- kg",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                            Text(
                                text = "${setsData.size} sets logged",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = InkSecondary,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                    }
                }

                // Chronograph Rest Timer Card
                val timerProgress = if (timerTotalSeconds > 0 && timerSecondsRemaining > 0) {
                    (timerSecondsRemaining.toFloat() / timerTotalSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f
                ObsidianSurfaceCard(
                    featured = timerRunning,
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                ObsidianEyebrow(
                                    text = if (timerRunning) "Rest Active" else "Rest Chronograph",
                                    icon = Icons.Rounded.Timer,
                                    color = if (timerRunning) InkGold else InkSecondary
                                )
                                val timerDisplay = String.format(Locale.ENGLISH, "%02d:%02d", timerSecondsRemaining / 60, timerSecondsRemaining % 60)
                                Text(
                                    text = if (timerSecondsRemaining > 0) timerDisplay else "00:00",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (timerRunning) InkGold else InkPrimary,
                                        fontFeatureSettings = TABULAR_NUMS
                                    ),
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (timerSecondsRemaining > 0 || timerRunning) {
                                    ObsidianIconCircle(
                                        icon = Icons.Rounded.Refresh,
                                        contentDescription = "Reset Timer",
                                        onClick = {
                                            timerRunning = false
                                            timerSecondsRemaining = 0
                                            timerEndElapsedMs = 0L
                                        },
                                        size = 42.dp,
                                        haptics = haptics
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(GoldMetallicFillBrush)
                                        .clickable {
                                            if (timerRunning) {
                                                val remainingMs = (timerEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                                                timerSecondsRemaining = ((remainingMs + 999L) / 1000L).toInt()
                                                timerRunning = false
                                            } else {
                                                if (timerSecondsRemaining == 0) {
                                                    timerSecondsRemaining = timerTotalSeconds
                                                }
                                                timerEndElapsedMs = SystemClock.elapsedRealtime() + timerSecondsRemaining * 1000L
                                                timerRunning = true
                                            }
                                            haptics?.standardClick()
                                        }
                                ) {
                                    Icon(
                                        imageVector = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (timerRunning) "Pause" else "Start",
                                        tint = InkOnGold,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        ObsidianLinearGauge(
                            progress = timerProgress,
                            height = 5.dp,
                            fillBrush = GoldProgressBrush
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(60 to "60s", 90 to "90s", 120 to "2m", 180 to "3m").forEach { (secs, label) ->
                                val chipShape = RoundedCornerShape(10.dp)
                                val isSelectedPreset = timerTotalSeconds == secs
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chipShape)
                                        .background(if (isSelectedPreset) GoldAuraBright else ObsidianBase)
                                        .border(
                                            if (isSelectedPreset) BorderStroke(0.95.dp, GoldChampagneRimBrush) else BorderStroke(0.8.dp, ObsidianHairline),
                                            chipShape
                                        )
                                        .clickable {
                                            timerTotalSeconds = secs
                                            timerSecondsRemaining = secs
                                            timerEndElapsedMs = SystemClock.elapsedRealtime() + secs * 1000L
                                            timerRunning = true
                                            haptics?.subtleClick()
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelectedPreset) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelectedPreset) InkGold else InkSecondary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Ergonomic Bottom Save Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianVoid)
                    .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), RoundedCornerShape(0.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                GoldPrimaryButton(
                    text = "SAVE EXERCISE",
                    icon = Icons.Rounded.Check,
                    enabled = setsData.isNotEmpty(),
                    height = 54.dp,
                    haptics = haptics,
                    onClick = {
                        haptics?.successBuzz()
                        val fallbackWeight = weightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                        val normalizedSets = setsData.mapIndexed { idx, s ->
                            s.copy(setNumber = idx + 1, weightKg = s.weightKg ?: fallbackWeight)
                        }
                        val topWeight = normalizedSets.maxOfOrNull { it.weightKg ?: 0.0 } ?: fallbackWeight
                        onSaveExercise(
                            LoggedExercise(
                                exerciseName = exerciseName,
                                weightKg = topWeight,
                                equipment = equipment,
                                sets = normalizedSets
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showAddEquipmentDialog) {
        ObsidianDialogShell(onDismiss = { showAddEquipmentDialog = false }) {
            ObsidianEyebrow(text = "New Machine or Style", icon = Icons.Rounded.Add)
            Text(
                text = "Add style for $exerciseName",
                fontFamily = OutfitFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
            OutlinedTextField(
                value = newEquipmentName,
                onValueChange = { newEquipmentName = it },
                label = { Text("Equipment / Exercise Style", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "CANCEL",
                    onClick = { showAddEquipmentDialog = false },
                    isPrimary = false,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
                CapsuleButton(
                    text = "ADD",
                    onClick = {
                        if (newEquipmentName.isNotBlank()) {
                            val trimmed = newEquipmentName.trim()
                            onAddEquipmentOption(trimmed)
                            selectEquipment(trimmed)
                            newEquipmentName = ""
                            showAddEquipmentDialog = false
                            haptics?.successBuzz()
                        }
                    },
                    isPrimary = true,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    equipmentToDelete?.let { target ->
        ObsidianDialogShell(onDismiss = { equipmentToDelete = null }) {
            ObsidianEyebrow(text = "Remove Style", icon = Icons.Rounded.DeleteOutline, color = StatusCrimson)
            Text(
                text = "Remove \"$target\"?",
                fontFamily = OutfitFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
            Text(
                text = "This removes \"$target\" from $exerciseName style options. Existing logged history stays intact.",
                fontFamily = OutfitFontFamily,
                color = InkSecondary,
                fontSize = 13.5.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "CANCEL",
                    onClick = { equipmentToDelete = null },
                    isPrimary = false,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
                CapsuleButton(
                    text = "REMOVE",
                    onClick = {
                        onRemoveEquipmentOption(target)
                        if (equipment.equals(target, ignoreCase = true)) {
                            val fallback = equipmentOptions.firstOrNull { !it.equals(target, ignoreCase = true) } ?: "Standard"
                            selectEquipment(fallback)
                        }
                        equipmentToDelete = null
                        haptics?.favoriteHold()
                    },
                    isPrimary = true,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showManageMachinesDialog) {
        val currentExerciseModel = AvailableExercise(
            id = exerciseName.lowercase(),
            name = exerciseName,
            defaultEquipment = defaultEquipment.ifBlank { equipmentOptions.firstOrNull() ?: "Standard" },
            equipmentOptions = equipmentOptions
        )
        CustomizeMuscleMachinesDialog(
            exercise = currentExerciseModel,
            onDismiss = { showManageMachinesDialog = false },
            onSelectAndLogWithMachine = { chosenEquip ->
                showManageMachinesDialog = false
                selectEquipment(chosenEquip)
            },
            onAddMachine = { newEquip, makeDef ->
                onAddEquipmentOption(newEquip)
                if (makeDef) onSetDefaultEquipmentOption(newEquip)
                selectEquipment(newEquip)
            },
            onRemoveMachine = { remEquip ->
                onRemoveEquipmentOption(remEquip)
                if (equipment.equals(remEquip, ignoreCase = true)) {
                    val fallback = equipmentOptions.firstOrNull { !it.equals(remEquip, ignoreCase = true) } ?: "Standard"
                    selectEquipment(fallback)
                }
            },
            onSetDefaultMachine = { defEquip ->
                onSetDefaultEquipmentOption(defEquip)
            },
            onRenameMachine = { oldEquip, newEquip ->
                onRenameEquipmentOption(oldEquip, newEquip)
                if (equipment.equals(oldEquip, ignoreCase = true)) {
                    equipment = newEquip
                }
            },
            allExercises = allExercises,
            historicalWorkouts = historicalWorkouts,
            onMoveOrMergeMachine = { srcEquip, targetMuscle, targetEquip, onDone ->
                onMoveOrMergeMachine(srcEquip, targetMuscle, targetEquip, onDone)
                if (equipment.equals(srcEquip, ignoreCase = true)) {
                    if (targetMuscle.equals(exerciseName, ignoreCase = true)) {
                        selectEquipment(targetEquip)
                    } else {
                        val fallback = equipmentOptions.firstOrNull { !it.equals(srcEquip, ignoreCase = true) } ?: "Standard"
                        selectEquipment(fallback)
                    }
                }
            },
            onMergeEntireCategory = { targetMuscle, deleteSource, onDone ->
                onMergeEntireCategory(targetMuscle, deleteSource, onDone)
            },
            haptics = haptics
        )
    }
}

@Composable
private fun MetricChipSelectorSection(
    title: String,
    valueLabel: String,
    minVal: Int,
    maxVal: Int,
    selectedValue: Int,
    onValueSelected: (Int) -> Unit,
    haptics: HapticsHelper?
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary
            )
            ObsidianPillBadge(
                text = valueLabel,
                containerColor = GoldAura,
                borderColor = GoldLuminous.copy(alpha = 0.45f),
                contentColor = InkGold
            )
        }
        ClickChipSelector(
            minVal = minVal,
            maxVal = maxVal,
            selectedValue = selectedValue,
            onValueSelected = onValueSelected,
            haptics = haptics
        )
    }
}

internal const val EXERCISE_TREND_MAX_POINTS = 5

internal fun buildTrendPoints(
    pastPoints: List<Double>,
    livePoint: Double,
    maxPoints: Int = EXERCISE_TREND_MAX_POINTS
): List<Double> {
    val combined = if (livePoint > 0.0) pastPoints + livePoint else pastPoints
    return combined.takeLast(maxPoints)
}

@Composable
private fun ExerciseProgressionSparklineCard(
    history: List<Pair<String, LoggedExercise>>,
    live1RM: Double,
    liveVolume: Long,
    haptics: HapticsHelper?
) {
    var showVolume by remember { mutableStateOf(false) }

    val pastPoints = remember(history, showVolume) {
        history.map { (_, ex) ->
            if (showVolume) ex.totalVolume.toDouble() else ex.estimated1RM
        }
    }
    val livePoint = if (showVolume) liveVolume.toDouble() else live1RM
    val allPoints = remember(pastPoints, livePoint) {
        buildTrendPoints(pastPoints, livePoint, EXERCISE_TREND_MAX_POINTS)
    }

    if (allPoints.isEmpty()) return

    val firstVal = allPoints.firstOrNull() ?: 0.0
    val compareVal = allPoints.lastOrNull() ?: 0.0
    val delta = compareVal - firstVal
    val deltaSign = if (delta >= 0) "+" else ""
    val unit = if (showVolume) "kg" else "kg"

    ObsidianSurfaceCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        onClick = {
            haptics?.subtleClick()
            showVolume = !showVolume
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(
                    text = if (showVolume) "Volume Trend (Last ${allPoints.size})" else "Est. 1RM Trend (Last ${allPoints.size})",
                    icon = Icons.AutoMirrored.Rounded.TrendingUp
                )
                if (allPoints.size >= 2 && compareVal > 0) {
                    val formattedDelta = if (showVolume) "${delta.toLong()}" else String.format(Locale.ENGLISH, "%.1f", delta)
                    ObsidianPillBadge(
                        text = "$deltaSign$formattedDelta $unit",
                        containerColor = if (delta >= 0) StatusEmeraldBg else ObsidianBase,
                        borderColor = if (delta >= 0) StatusEmerald.copy(alpha = 0.5f) else ObsidianHairline,
                        contentColor = if (delta >= 0) StatusEmerald else InkSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val trailText = allPoints.mapIndexed { idx, v ->
                    val numStr = if (showVolume) "${v.toLong()}" else String.format(Locale.ENGLISH, "%.1f", v)
                    if (idx == allPoints.lastIndex && livePoint > 0.0) "Now $numStr" else numStr
                }.joinToString(" → ")

                Text(
                    text = trailText,
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        color = InkSecondary,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.2f)
                )

                if (allPoints.size >= 2) {
                    Canvas(
                        modifier = Modifier
                            .weight(0.85f)
                            .height(34.dp)
                    ) {
                        val minV = (allPoints.minOrNull() ?: 0.0) * 0.94
                        val maxV = ((allPoints.maxOrNull() ?: 1.0) * 1.06).coerceAtLeast(minV + 1.0)
                        val span = (maxV - minV).coerceAtLeast(1.0)

                        val pts = allPoints.mapIndexed { i, v ->
                            val x = 4.dp.toPx() + (i.toFloat() / (allPoints.size - 1).coerceAtLeast(1)) * (size.width - 8.dp.toPx())
                            val y = size.height - 4.dp.toPx() - (((v - minV) / span).toFloat() * (size.height - 8.dp.toPx()))
                            Offset(x, y.coerceIn(3f, size.height - 3f))
                        }

                        // Smooth Cubic Bezier Spline
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 0 until pts.lastIndex) {
                                val p0 = pts[i]
                                val p1 = pts[i + 1]
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(path)
                            lineTo(pts.last().x, size.height)
                            lineTo(pts.first().x, size.height)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(GoldLuminous.copy(alpha = 0.30f), Color.Transparent)
                            )
                        )

                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(listOf(GoldBurnished, GoldLuminous, ChampagneHighlight)),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        pts.forEachIndexed { idx, pt ->
                            val isLast = idx == pts.lastIndex
                            if (isLast) {
                                drawCircle(color = GoldLuminous.copy(alpha = 0.25f), radius = 6.5.dp.toPx(), center = pt)
                            }
                            drawCircle(
                                color = if (isLast) ChampagneHighlight else GoldLuminous,
                                radius = if (isLast) 3.5.dp.toPx() else 2.2.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }
            }
        }
    }
}
