package com.nathan.gymfoodapp.ui.screens

import android.Manifest
import android.content.ClipData
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.BuildConfig
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.notifications.GymNotificationHelper
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatWeightInput
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: SettingsData,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit,
    onNavigateBack: () -> Unit,
    onExportBackupJson: () -> String = { "" },
    onImportBackupJson: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    availableExercises: List<AvailableExercise> = emptyList(),
    historicalWorkouts: List<WorkoutSession> = emptyList(),
    onAddEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onRemoveEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onSetDefaultEquipmentOption: (String, String) -> Unit = { _, _ -> },
    onRenameEquipmentOption: (String, String, String) -> Unit = { _, _, _ -> },
    onMoveOrMergeMachine: (sourceMuscle: String, sourceMachine: String, targetMuscle: String, targetMachine: String, onDone: (Int) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onMergeEntireCategory: (sourceMuscle: String, targetMuscle: String, deleteSource: Boolean, onDone: (Int) -> Unit) -> Unit = { _, _, _, _ -> },
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingDayTime by remember { mutableStateOf<WeekDay?>(null) }
    var editingSupplement by remember { mutableStateOf<Supplement?>(null) }
    var showTrackingDatePicker by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var managingMuscleInSettings by remember { mutableStateOf<AvailableExercise?>(null) }
    var notifStatusText by remember { mutableStateOf<String?>(null) }
    var sendTestAfterGrant by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            GymNotificationHelper.syncScheduledReminders(context, settings)
            if (sendTestAfterGrant) {
                GymNotificationHelper.sendTestNotification(context, settings)
                notifStatusText = "Test notification sent"
            } else {
                notifStatusText = "Notifications enabled"
            }
        } else {
            notifStatusText = "Notification permission denied in system settings"
        }
        sendTestAfterGrant = false
    }

    fun requestNotifPermissionIfNeeded(andSendTest: Boolean = false) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !GymNotificationHelper.hasNotificationPermission(context)) {
            sendTestAfterGrant = andSendTest
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (andSendTest) {
            val ok = GymNotificationHelper.sendTestNotification(context, settings)
            notifStatusText = if (ok) "Test notification sent" else "Enable notifications in Android Settings"
        }
    }

    var proteinText by remember(settings.proteinGoal) { mutableStateOf(settings.proteinGoal.toString()) }
    var calorieText by remember(settings.calorieGoal) { mutableStateOf(settings.calorieGoal.toString()) }
    var calorieMaxText by remember(settings.calorieMaxThreshold) { mutableStateOf(settings.calorieMaxThreshold.toString()) }
    var minRepsText by remember(settings.minReps) { mutableStateOf(settings.minReps.toString()) }
    var maxRepsText by remember(settings.maxReps) { mutableStateOf(settings.maxReps.toString()) }
    var minRirText by remember(settings.minRir) { mutableStateOf(settings.minRir.toString()) }
    var maxRirText by remember(settings.maxRir) { mutableStateOf(settings.maxRir.toString()) }

    val sessionCountByExercise = remember(historicalWorkouts) {
        val counts = mutableMapOf<String, Int>()
        historicalWorkouts.forEach { session ->
            session.exercises
                .map { it.exerciseName.lowercase(Locale.ROOT) }
                .distinct()
                .forEach { key -> counts[key] = (counts[key] ?: 0) + 1 }
        }
        counts
    }

    ObsidianBackdrop(modifier = modifier.statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ObsidianScreenHeader(
                eyebrow = "PREFERENCES  ·  v${BuildConfig.VERSION_NAME}",
                title = "Settings"
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = 116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            ) {
                // 1. PROFILE
                item(key = "settings_profile") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ObsidianEyebrow(text = "Profile", icon = Icons.Rounded.Person)
                            OutlinedTextField(
                                value = settings.userName,
                                onValueChange = { newName ->
                                    onUpdateSettings { it.copy(userName = newName) }
                                },
                                label = { Text("Display Name", fontFamily = OutfitFontFamily) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = goldTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 2. TRAINING SCHEDULE
                item(key = "settings_schedule") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ObsidianEyebrow(text = "Training Schedule", icon = Icons.Rounded.CalendarMonth)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                WeekDay.entries.forEach { day ->
                                    val isSelected = settings.workoutDays.contains(day)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isSelected) Modifier.background(GoldMetallicFillBrush)
                                                else Modifier
                                                    .background(ObsidianBase)
                                                    .border(BorderStroke(0.85.dp, ObsidianHairline), CircleShape)
                                            )
                                            .clickable {
                                                haptics?.subtleClick()
                                                val newDays = if (isSelected) settings.workoutDays - day else settings.workoutDays + day
                                                onUpdateSettings { it.copy(workoutDays = newDays) }
                                            }
                                    ) {
                                        Text(
                                            text = day.shortLabel,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) InkOnGold else InkSecondary
                                        )
                                    }
                                }
                            }

                            if (settings.workoutDays.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val shape = RoundedCornerShape(13.dp)
                                    settings.workoutDays.sortedBy { it.ordinal }.forEach { day ->
                                        val time = settings.workoutTimeFor(day)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(shape)
                                                .background(ObsidianBase)
                                                .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), shape)
                                                .clickable {
                                                    haptics?.subtleClick()
                                                    editingDayTime = day
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = day.fullName,
                                                fontFamily = OutfitFontFamily,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = InkPrimary
                                            )
                                            ObsidianPillBadge(
                                                text = time,
                                                icon = Icons.Rounded.Schedule,
                                                containerColor = GoldAura,
                                                borderColor = GoldLuminous.copy(alpha = 0.45f),
                                                contentColor = InkGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. SMART REMINDERS
                item(key = "settings_reminders") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ObsidianEyebrow(text = "Notifications & Reminders", icon = Icons.Rounded.Notifications)

                            ReminderToggleRow(
                                icon = Icons.Rounded.FitnessCenter,
                                title = "Gym Session Reminder",
                                subtitle = "Alerts before your scheduled workout if not logged",
                                checked = settings.gymRemindersEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.subtleClick()
                                    if (enabled) requestNotifPermissionIfNeeded(false)
                                    onUpdateSettings { it.copy(gymRemindersEnabled = enabled) }
                                }
                            )

                            if (settings.gymRemindersEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(0 to "At start", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                                        ReminderChoicePill(
                                            label = label,
                                            selected = settings.gymReminderMinutesBefore == mins,
                                            onClick = {
                                                haptics?.subtleClick()
                                                onUpdateSettings { it.copy(gymReminderMinutesBefore = mins) }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.8.dp)

                            ReminderToggleRow(
                                icon = Icons.Rounded.Restaurant,
                                title = "Evening Fuel Check-In",
                                subtitle = "Shows remaining kcal & protein for the day",
                                checked = settings.nutritionReminderEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.subtleClick()
                                    if (enabled) requestNotifPermissionIfNeeded(false)
                                    onUpdateSettings { it.copy(nutritionReminderEnabled = enabled) }
                                }
                            )

                            if (settings.nutritionReminderEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(18, 19, 20, 21, 22).forEach { hr ->
                                        ReminderChoicePill(
                                            label = "$hr:00",
                                            selected = settings.nutritionReminderHour == hr,
                                            onClick = {
                                                haptics?.subtleClick()
                                                onUpdateSettings { it.copy(nutritionReminderHour = hr) }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.8.dp)

                            ReminderToggleRow(
                                icon = Icons.Rounded.Timer,
                                title = "Rest Timer Alert",
                                subtitle = "Notifies at 00:00 even when screen is off",
                                checked = settings.restTimerNotificationsEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.subtleClick()
                                    if (enabled) requestNotifPermissionIfNeeded(false)
                                    onUpdateSettings { it.copy(restTimerNotificationsEnabled = enabled) }
                                }
                            )

                            ObsidianSecondaryButton(
                                text = "SEND TEST NOTIFICATION",
                                icon = Icons.Rounded.NotificationsActive,
                                goldAccent = true,
                                onClick = {
                                    haptics?.successBuzz()
                                    requestNotifPermissionIfNeeded(andSendTest = true)
                                },
                                height = 44.dp,
                                fontSize = 12.sp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (notifStatusText != null) {
                                Text(
                                    text = notifStatusText.orEmpty(),
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkGold
                                )
                            }
                        }
                    }
                }

                // 4. NUTRITION TARGETS
                item(key = "settings_nutrition") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ObsidianEyebrow(text = "Daily Nutrition Targets", icon = Icons.Rounded.Restaurant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = proteinText,
                                    onValueChange = { str ->
                                        if (str.length <= 4 && (str.isEmpty() || str.all(Char::isDigit))) {
                                            proteinText = str
                                            str.toIntOrNull()?.let { num ->
                                                onUpdateSettings { it.copy(proteinGoal = num) }
                                            }
                                        }
                                    },
                                    label = { Text("Protein (g)", fontFamily = OutfitFontFamily) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = goldTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = calorieText,
                                    onValueChange = { str ->
                                        if (str.length <= 5 && (str.isEmpty() || str.all(Char::isDigit))) {
                                            calorieText = str
                                            str.toIntOrNull()?.let { num ->
                                                onUpdateSettings { s ->
                                                    val nextMax = if (s.calorieMaxThreshold < num) num + 300 else s.calorieMaxThreshold
                                                    s.copy(calorieGoal = num, calorieMaxThreshold = nextMax)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text("Target (kcal)", fontFamily = OutfitFontFamily) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = goldTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianBase)
                                    .border(BorderStroke(0.85.dp, StatusCrimson.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ObsidianEyebrow(
                                    text = "Red Overshoot Ceiling",
                                    icon = Icons.Rounded.WarningAmber,
                                    color = StatusCrimson
                                )
                                Text(
                                    text = "Target zone: ${settings.calorieGoal}–${settings.effectiveCalorieMax} kcal. Exceeding ${settings.effectiveCalorieMax} kcal alerts crimson.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = InkSecondary
                                )

                                OutlinedTextField(
                                    value = calorieMaxText,
                                    onValueChange = { str ->
                                        if (str.length <= 5 && (str.isEmpty() || str.all(Char::isDigit))) {
                                            calorieMaxText = str
                                            str.toIntOrNull()?.let { num ->
                                                onUpdateSettings { it.copy(calorieMaxThreshold = num) }
                                            }
                                        }
                                    },
                                    label = { Text("Max Ceiling (kcal)", fontFamily = OutfitFontFamily) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = goldTextFieldColors(StatusCrimson),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Buffer:", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkMuted)
                                    listOf(150, 250, 400, 500).forEach { buffer ->
                                        val targetVal = settings.calorieGoal + buffer
                                        val isCurrent = settings.effectiveCalorieMax == targetVal
                                        ObsidianPillBadge(
                                            text = "+$buffer",
                                            containerColor = if (isCurrent) GoldAuraBright else ObsidianSurface,
                                            borderColor = if (isCurrent) GoldLuminous else ObsidianHairline,
                                            contentColor = if (isCurrent) InkGold else InkSecondary,
                                            onClick = {
                                                haptics?.subtleClick()
                                                calorieMaxText = targetVal.toString()
                                                onUpdateSettings { it.copy(calorieMaxThreshold = targetVal) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. PORTION SCALERS
                item(key = "settings_portions") {
                    val currentMultipliers = settings.portionMultipliers
                    val defaultPool = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 2.5, 3.0)
                    val textStates = remember(currentMultipliers.size) {
                        mutableStateListOf<String>().apply {
                            currentMultipliers.forEach { mult ->
                                add(formatWeightInput(mult).ifEmpty { mult.toString() })
                            }
                        }
                    }

                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ObsidianEyebrow(text = "Portion Multipliers", icon = Icons.Rounded.Scale)
                                Text(
                                    text = "Reset",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkGold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptics?.subtleClick()
                                            onUpdateSettings { it.copy(portionMultipliers = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0)) }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Quick Buttons", fontFamily = OutfitFontFamily, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                                    Text(
                                        text = if (currentMultipliers.isEmpty()) "Hidden" else "${currentMultipliers.size} active scalers in Log Meal",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.5.sp,
                                        color = InkSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StepperButton("−") {
                                        if (currentMultipliers.isNotEmpty()) {
                                            haptics?.subtleClick()
                                            onUpdateSettings { s -> s.copy(portionMultipliers = currentMultipliers.dropLast(1)) }
                                        }
                                    }
                                    Text(
                                        text = "${currentMultipliers.size}",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = InkGold,
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                    StepperButton("+") {
                                        if (currentMultipliers.size < 8) {
                                            haptics?.subtleClick()
                                            val nextVal = defaultPool.firstOrNull { cand ->
                                                currentMultipliers.none { abs(it - cand) < 0.01 }
                                            } ?: ((currentMultipliers.maxOrNull() ?: 1.0) + 0.5)
                                            onUpdateSettings { s -> s.copy(portionMultipliers = currentMultipliers + nextVal) }
                                        }
                                    }
                                }
                            }

                            if (currentMultipliers.isNotEmpty()) {
                                currentMultipliers.indices.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        pair.forEach { idx ->
                                            val multVal = currentMultipliers.getOrElse(idx) { 1.0 }
                                            val pct = (multVal * 100.0).roundToInt()
                                            val txtVal = textStates.getOrElse(idx) { multVal.toString() }
                                            OutlinedTextField(
                                                value = txtVal,
                                                onValueChange = { raw ->
                                                    val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                                                    if (filtered.length <= 5 && filtered.count { it == '.' } <= 1) {
                                                        if (idx < textStates.size) textStates[idx] = filtered
                                                        val parsed = filtered.toDoubleOrNull()
                                                        if (parsed != null && parsed in 0.05..20.0) {
                                                            val updated = currentMultipliers.toMutableList()
                                                            if (idx < updated.size) {
                                                                updated[idx] = parsed
                                                                onUpdateSettings { it.copy(portionMultipliers = updated) }
                                                            }
                                                        }
                                                    }
                                                },
                                                label = { Text("Btn #${idx + 1} (${pct}%)", fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                                                suffix = { Text("×", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = InkGold) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(13.dp),
                                                colors = goldTextFieldColors(),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. MUSCLE & MACHINE LIBRARY
                if (availableExercises.isNotEmpty()) {
                    item(key = "settings_muscles") {
                        val exercisePairs = remember(availableExercises) { availableExercises.chunked(2) }
                        ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ObsidianEyebrow(text = "Muscle & Machine Library", icon = Icons.Rounded.SwapHoriz)
                                Text(
                                    text = "Tap any muscle to rename, customize machines, or move/merge history seamlessly.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = InkSecondary
                                )

                                exercisePairs.forEach { rowPair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowPair.forEach { ex ->
                                            val sessionCnt = sessionCountByExercise[ex.name.lowercase(Locale.ROOT)] ?: 0
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(Shape12)
                                                    .background(ObsidianBase)
                                                    .border(HairlineSoftBorder, Shape12)
                                                    .clickable {
                                                        haptics?.subtleClick()
                                                        managingMuscleInSettings = ex
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Column {
                                                    Text(
                                                        text = ex.name,
                                                        fontFamily = OutfitFontFamily,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = InkGold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${ex.effectiveEquipmentOptions.size} styles · $sessionCnt logs",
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
                                        if (rowPair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. SUPPLEMENTS
                item(key = "settings_supplements") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ObsidianEyebrow(text = "Daily Supplements", icon = Icons.Rounded.Medication)
                            Text(
                                text = "Configure creatine, vitamins or powders shown as quick-tap cards on Home.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = InkSecondary
                            )

                            val rowShape = RoundedCornerShape(13.dp)
                            settings.supplements.forEach { supplement ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(ObsidianBase)
                                        .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), rowShape)
                                        .clickable {
                                            haptics?.subtleClick()
                                            editingSupplement = supplement
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = supplement.name,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = InkPrimary
                                        )
                                        if (supplement.dose.isNotBlank()) {
                                            Text(
                                                text = supplement.dose,
                                                fontFamily = OutfitFontFamily,
                                                fontSize = 12.sp,
                                                color = InkSecondary
                                            )
                                        }
                                    }
                                    ObsidianPillBadge(
                                        text = "${supplement.dosesPerDay}× / day",
                                        containerColor = GoldAura,
                                        borderColor = GoldLuminous.copy(alpha = 0.45f),
                                        contentColor = InkGold
                                    )
                                }
                            }

                            ObsidianSecondaryButton(
                                text = "ADD SUPPLEMENT",
                                icon = Icons.Rounded.Add,
                                goldAccent = true,
                                onClick = {
                                    editingSupplement = Supplement(id = UUID.randomUUID().toString(), name = "")
                                },
                                height = 46.dp,
                                fontSize = 13.sp,
                                cornerRadius = 13.dp,
                                haptics = haptics,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 8. HOME DASHBOARD WIDGETS
                item(key = "settings_widgets") {
                    val orderedWidgets = settings.effectiveWidgetOrder
                    val enabledSet = settings.enabledHomeWidgets
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ObsidianEyebrow(text = "Home Dashboard", icon = Icons.Rounded.Dashboard)
                                Text(
                                    text = "Reset",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkGold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptics?.subtleClick()
                                            onUpdateSettings { s ->
                                                s.copy(
                                                    homeWidgetOrder = HomeWidgetType.entries.toList(),
                                                    enabledHomeWidgets = HomeWidgetType.entries.filter { it.defaultEnabled }.toSet()
                                                )
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            orderedWidgets.forEachIndexed { index, widget ->
                                WidgetReorderControlBar(
                                    widgetType = widget,
                                    isEnabled = widget in enabledSet,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < orderedWidgets.lastIndex,
                                    onMoveUp = {
                                        haptics?.subtleClick()
                                        moveWidgetInOrder(orderedWidgets, index, index - 1, onUpdateSettings)
                                    },
                                    onMoveDown = {
                                        haptics?.subtleClick()
                                        moveWidgetInOrder(orderedWidgets, index, index + 1, onUpdateSettings)
                                    },
                                    onToggleEnabled = { checked ->
                                        haptics?.subtleClick()
                                        toggleWidgetEnabled(widget, checked, onUpdateSettings)
                                    },
                                    compact = false
                                )
                            }
                        }
                    }
                }

                // 9. TRACKING START DATE
                item(key = "settings_tracking_start") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ObsidianEyebrow(text = "Tracking Window", icon = Icons.Rounded.FilterList)
                            Text(
                                text = "Choose when official analytics begin. Earlier logs stay safely saved but are ignored in charts & streaks.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = InkSecondary
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(ObsidianBase)
                                    .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), RoundedCornerShape(13.dp))
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Active Start Date", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = InkMuted)
                                    Text(
                                        text = settings.trackingStartDateIso ?: "All Records Included",
                                        style = TextStyle(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (settings.trackingStartDateIso != null) InkGold else InkPrimary,
                                            fontFeatureSettings = TABULAR_NUMS
                                        )
                                    )
                                }
                                if (settings.ignoredGymDates.isNotEmpty() || settings.excludedSessionDates.isNotEmpty()) {
                                    ObsidianPillBadge(
                                        text = "${settings.ignoredGymDates.size + settings.excludedSessionDates.size} ignored",
                                        contentColor = InkGold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GoldPrimaryButton(
                                    text = "PICK DATE",
                                    onClick = { showTrackingDatePicker = true },
                                    haptics = haptics,
                                    height = 44.dp,
                                    fontSize = 12.sp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                ObsidianSecondaryButton(
                                    text = "START TODAY",
                                    onClick = {
                                        onUpdateSettings { it.copy(trackingStartDateIso = LocalDate.now().toString()) }
                                    },
                                    haptics = haptics,
                                    height = 44.dp,
                                    fontSize = 12.sp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (settings.trackingStartDateIso != null || settings.ignoredGymDates.isNotEmpty() || settings.excludedSessionDates.isNotEmpty()) {
                                ObsidianSecondaryButton(
                                    text = "INCLUDE ALL RECORDS",
                                    icon = Icons.Rounded.RestartAlt,
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(
                                                trackingStartDateIso = null,
                                                ignoredGymDates = emptySet(),
                                                excludedSessionDates = emptySet()
                                            )
                                        }
                                    },
                                    haptics = haptics,
                                    height = 42.dp,
                                    fontSize = 12.sp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // 10. LOGGING PREFERENCES (Ranges, Haptics, Remember Page)
                item(key = "settings_logging_prefs") {
                    ObsidianSurfaceCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ObsidianEyebrow(text = "Logging Preferences", icon = Icons.Rounded.Tune)

                            ReminderToggleRow(
                                icon = Icons.Rounded.History,
                                title = "Remember Last Page",
                                subtitle = "Reopens app where you left off",
                                checked = settings.rememberLastPage,
                                onCheckedChange = { isChecked ->
                                    haptics?.subtleClick()
                                    onUpdateSettings { it.copy(rememberLastPage = isChecked) }
                                }
                            )

                            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.8.dp)

                            ReminderToggleRow(
                                icon = Icons.Rounded.Vibration,
                                title = "Vibrations & Haptics",
                                subtitle = "Tactile feedback on taps, scrubbing & saves",
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { isChecked ->
                                    haptics?.subtleClick()
                                    onUpdateSettings { it.copy(hapticsEnabled = isChecked) }
                                }
                            )

                            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.8.dp)

                            MinMaxRangeSection(
                                title = "Reps Selector Range (${settings.minReps}–${settings.maxReps})",
                                minText = minRepsText,
                                maxText = maxRepsText,
                                minLabel = "Min Reps",
                                maxLabel = "Max Reps",
                                maxDigits = 3,
                                allowZero = false,
                                onMinChange = { str, num ->
                                    minRepsText = str
                                    if (num != null) onUpdateSettings { it.copy(minReps = num) }
                                },
                                onMaxChange = { str, num ->
                                    maxRepsText = str
                                    if (num != null) onUpdateSettings { it.copy(maxReps = num) }
                                }
                            )

                            MinMaxRangeSection(
                                title = "RIR Selector Range (${settings.minRir}–${settings.maxRir})",
                                minText = minRirText,
                                maxText = maxRirText,
                                minLabel = "Min RIR",
                                maxLabel = "Max RIR",
                                maxDigits = 2,
                                allowZero = true,
                                onMinChange = { str, num ->
                                    minRirText = str
                                    if (num != null) onUpdateSettings { it.copy(minRir = num) }
                                },
                                onMaxChange = { str, num ->
                                    maxRirText = str
                                    if (num != null) onUpdateSettings { it.copy(maxRir = num) }
                                }
                            )
                        }
                    }
                }

                // 11. DATA BACKUP & RESTORE
                item(key = "settings_backup") {
                    ObsidianSurfaceCard(
                        featured = true,
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(18.dp),
                        onClick = {
                            haptics?.subtleClick()
                            showBackupDialog = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(GoldAuraBright)
                                        .border(BorderStroke(0.95.dp, GoldChampagneRimBrush), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backup,
                                        contentDescription = null,
                                        tint = GoldLuminous,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Data Backup & Restore",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = InkGold
                                    )
                                    Text(
                                        text = "Export or restore full JSON + SQLite snapshot",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 12.sp,
                                        color = InkSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open Backup",
                                tint = GoldLuminous,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                item(key = "settings_footer") {
                    Text(
                        text = "IRON & FUEL  ·  v${BuildConfig.VERSION_NAME}",
                        fontFamily = OutfitFontFamily,
                        color = InkMuted,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.6.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }

    editingDayTime?.let { day ->
        val currentTime = settings.workoutTimeFor(day)
        val initialTime = TimeRange.parseStart(currentTime) ?: LocalTime.of(13, 30)

        AppTimePickerDialog(
            title = "SET ${day.fullName.uppercase()} TIME",
            initialTime = initialTime,
            onTimeSelected = { time ->
                val newRange = TimeRange.withNewStart(currentTime, time)
                onUpdateSettings { it.copy(workoutTimes = it.workoutTimes + (day.name to newRange)) }
                editingDayTime = null
                haptics?.successBuzz()
            },
            onDismiss = { editingDayTime = null },
            haptics = haptics
        )
    }

    editingSupplement?.let { draft ->
        SupplementEditDialog(
            initial = draft,
            isNew = settings.supplements.none { it.id == draft.id },
            onSave = { saved ->
                onUpdateSettings { s ->
                    val exists = s.supplements.any { it.id == saved.id }
                    s.copy(
                        supplements = if (exists) s.supplements.map { if (it.id == saved.id) saved else it }
                        else s.supplements + saved
                    )
                }
                editingSupplement = null
                haptics?.successBuzz()
            },
            onDelete = {
                onUpdateSettings { s -> s.copy(supplements = s.supplements.filter { it.id != draft.id }) }
                editingSupplement = null
            },
            onDismiss = { editingSupplement = null },
            haptics = haptics
        )
    }

    if (showTrackingDatePicker) {
        val initialDate = settings.trackingStartDateIso?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: LocalDate.now()
        AppDatePickerDialog(
            initialDate = initialDate,
            onDateSelected = { picked ->
                onUpdateSettings { it.copy(trackingStartDateIso = picked.toString()) }
                showTrackingDatePicker = false
                haptics?.successBuzz()
            },
            onDismiss = { showTrackingDatePicker = false },
            haptics = haptics
        )
    }

    if (showBackupDialog) {
        BackupRestoreDialog(
            onExportBackupJson = onExportBackupJson,
            onImportBackupJson = onImportBackupJson,
            onDismiss = { showBackupDialog = false },
            haptics = haptics
        )
    }

    managingMuscleInSettings?.let { managingMuscleSnapshot ->
        val currentMuscle = availableExercises.find {
            it.name.equals(managingMuscleSnapshot.name, ignoreCase = true)
        } ?: managingMuscleSnapshot

        CustomizeMuscleMachinesDialog(
            exercise = currentMuscle,
            onDismiss = { managingMuscleInSettings = null },
            onSelectAndLogWithMachine = { managingMuscleInSettings = null },
            onAddMachine = { newEquip, makeDef ->
                onAddEquipmentOption(currentMuscle.name, newEquip)
                if (makeDef) onSetDefaultEquipmentOption(currentMuscle.name, newEquip)
            },
            onRemoveMachine = { remEquip ->
                onRemoveEquipmentOption(currentMuscle.name, remEquip)
            },
            onSetDefaultMachine = { defEquip ->
                onSetDefaultEquipmentOption(currentMuscle.name, defEquip)
            },
            onRenameMachine = { oldEquip, newEquip ->
                onRenameEquipmentOption(currentMuscle.name, oldEquip, newEquip)
            },
            allExercises = availableExercises,
            historicalWorkouts = historicalWorkouts,
            onMoveOrMergeMachine = { srcEquip, targetMuscle, targetEquip, onDone ->
                onMoveOrMergeMachine(currentMuscle.name, srcEquip, targetMuscle, targetEquip, onDone)
            },
            onMergeEntireCategory = { targetMuscle, deleteSource, onDone ->
                onMergeEntireCategory(currentMuscle.name, targetMuscle, deleteSource) { cnt ->
                    onDone(cnt)
                    if (deleteSource) managingMuscleInSettings = null
                }
            },
            haptics = haptics
        )
    }
}

@Composable
private fun ReminderToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (checked) GoldAura else ObsidianBase)
                    .border(BorderStroke(0.8.dp, if (checked) GoldLuminous.copy(alpha = 0.45f) else ObsidianHairline), CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) GoldLuminous else InkMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.padding(end = 8.dp)) {
                Text(
                    text = title,
                    fontFamily = OutfitFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary
                )
                Text(
                    text = subtitle,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.5.sp,
                    color = InkSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = goldSwitchColors()
        )
    }
}

@Composable
private fun ReminderChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) GoldAuraBright else ObsidianBase)
            .border(
                if (selected) BorderStroke(0.9.dp, GoldChampagneRimBrush) else BorderStroke(0.9.dp, ObsidianHairline),
                shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) InkGold else InkSecondary,
                fontFeatureSettings = TABULAR_NUMS
            )
        )
    }
}

@Composable
private fun MinMaxRangeSection(
    title: String,
    minText: String,
    maxText: String,
    minLabel: String,
    maxLabel: String,
    maxDigits: Int,
    allowZero: Boolean,
    onMinChange: (String, Int?) -> Unit,
    onMaxChange: (String, Int?) -> Unit
) {
    fun filterAndParse(str: String): Pair<String, Int?>? {
        if (str.length > maxDigits || (str.isNotEmpty() && !str.all(Char::isDigit))) return null
        val parsed = str.toIntOrNull()?.takeIf { if (allowZero) it >= 0 else it > 0 }
        return str to parsed
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontFamily = OutfitFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = minText,
                onValueChange = { raw -> filterAndParse(raw)?.let { (s, n) -> onMinChange(s, n) } },
                label = { Text(minLabel, fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = maxText,
                onValueChange = { raw -> filterAndParse(raw)?.let { (s, n) -> onMaxChange(s, n) } },
                label = { Text(maxLabel, fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BackupRestoreDialog(
    onExportBackupJson: () -> String,
    onImportBackupJson: (String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var jsonText by remember { mutableStateOf(onExportBackupJson()) }
    var statusMessage by remember { mutableStateOf<Pair<String, Color>?>(null) }

    ObsidianDialogShell(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Data Backup & Restore", icon = Icons.Rounded.Backup)
        Text(
            text = "Full App Snapshot",
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )
        Text(
            text = "Copy the JSON below to back up your entire history, or paste a snapshot and tap Restore.",
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = InkSecondary
        )

        OutlinedTextField(
            value = jsonText,
            onValueChange = { jsonText = it },
            label = { Text("Backup JSON", fontFamily = OutfitFontFamily) },
            maxLines = 8,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        )

        statusMessage?.let { (msg, col) ->
            Text(
                text = msg,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = col
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ObsidianSecondaryButton(
                text = "COPY JSON",
                icon = Icons.Rounded.ContentCopy,
                goldAccent = true,
                onClick = {
                    val fresh = onExportBackupJson()
                    jsonText = fresh
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Iron & Fuel backup", fresh)))
                    }
                    statusMessage = "Copied full backup JSON to clipboard" to StatusEmerald
                    haptics?.successBuzz()
                },
                height = 46.dp,
                fontSize = 12.sp,
                cornerRadius = 13.dp,
                haptics = haptics,
                modifier = Modifier.weight(1f)
            )
            GoldPrimaryButton(
                text = "RESTORE",
                icon = Icons.Rounded.Restore,
                onClick = {
                    if (jsonText.isNotBlank()) {
                        onImportBackupJson(jsonText.trim()) { ok ->
                            if (ok) {
                                statusMessage = "Backup restored into SQLite & JSON" to StatusEmerald
                                haptics?.successBuzz()
                            } else {
                                statusMessage = "Invalid backup JSON format" to StatusCrimson
                                haptics?.favoriteHold()
                            }
                        }
                    }
                },
                height = 46.dp,
                fontSize = 12.sp,
                cornerRadius = 13.dp,
                haptics = haptics,
                modifier = Modifier.weight(1f)
            )
        }

        CapsuleButton(
            text = "CLOSE",
            onClick = onDismiss,
            haptics = haptics,
            isPrimary = false,
            height = 44.dp,
            fontSize = 12.5.sp,
            shapeRadius = 13.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SupplementEditDialog(
    initial: Supplement,
    isNew: Boolean,
    onSave: (Supplement) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    var name by remember { mutableStateOf(initial.name) }
    var dose by remember { mutableStateOf(initial.dose) }
    var perDay by remember { mutableIntStateOf(initial.dosesPerDay) }

    ObsidianDialogShell(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Daily Supplement", icon = Icons.Rounded.Medication)
        Text(
            text = if (isNew) "Add Supplement" else "Edit Supplement",
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 24) name = it },
            label = { Text("Name (e.g. Creatine, Vitamin D)", fontFamily = OutfitFontFamily) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = dose,
            onValueChange = { if (it.length <= 16) dose = it },
            label = { Text("Dose (optional, e.g. 5 g, 1 pill)", fontFamily = OutfitFontFamily) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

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
            Text(
                text = "Doses per day",
                fontFamily = OutfitFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepperButton("−") {
                    haptics?.subtleClick()
                    perDay = (perDay - 1).coerceAtLeast(1)
                }
                Text(
                    text = perDay.toString(),
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkGold,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    modifier = Modifier.widthIn(min = 24.dp),
                    textAlign = TextAlign.Center
                )
                StepperButton("+") {
                    haptics?.subtleClick()
                    perDay = (perDay + 1).coerceAtMost(20)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CapsuleButton(
                text = "CANCEL",
                onClick = onDismiss,
                haptics = haptics,
                isPrimary = false,
                height = 48.dp,
                fontSize = 13.sp,
                shapeRadius = 14.dp,
                modifier = Modifier.weight(1f)
            )
            GoldPrimaryButton(
                text = "SAVE",
                enabled = name.isNotBlank(),
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(initial.copy(name = name.trim(), dose = dose.trim(), dosesPerDay = perDay))
                    }
                },
                haptics = haptics,
                height = 48.dp,
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.weight(1f)
            )
        }

        if (!isNew) {
            Text(
                text = "Delete supplement",
                fontFamily = OutfitFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = StatusCrimson,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        haptics?.favoriteHold()
                        onDelete()
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StepperButton(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(shape)
            .background(ObsidianSurfaceHigh)
            .border(BorderStroke(0.9.dp, ObsidianBevelRimBrush), shape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = InkGold
        )
    }
}
