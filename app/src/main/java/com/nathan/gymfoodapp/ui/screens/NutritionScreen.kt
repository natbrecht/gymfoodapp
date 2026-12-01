package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.FoodLogEntry
import com.nathan.gymfoodapp.data.model.NutritionDayLog
import com.nathan.gymfoodapp.data.model.SettingsData
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.shortDateLabel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import java.util.UUID

private val NUTRITION_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatInt(value: Int): String = formatIntFast(value)

@Composable
fun NutritionScreen(
    settings: SettingsData,
    nutritionDays: List<NutritionDayLog>,
    onNavigateBack: () -> Unit,
    onNavigateAddFood: (String?) -> Unit,
    onDeleteEntry: (dateIso: String, entryId: String) -> Unit,
    onUpdateEntry: (dateIso: String, updated: FoodLogEntry) -> Unit = { _, _ -> },
    onDuplicateEntry: (dateIso: String, dayName: String, clone: FoodLogEntry) -> Unit = { _, _, _ -> },
    onCopyDayEntries: (sourceDateIso: String, targetDateIso: String, targetDayName: String) -> Unit = { _, _, _ -> },
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }
    val todayShort = remember(today) { shortDateLabel(today) }
    val todayTitle = "Today · $todayShort"

    val nutritionByDate = remember(nutritionDays) {
        nutritionDays.associateBy { it.dateIso }
    }

    val todayLog = remember(nutritionByDate, todayIso, todayTitle) {
        (nutritionByDate[todayIso] ?: NutritionDayLog(
            dateIso = todayIso,
            dayName = todayTitle,
            entries = emptyList()
        )).copy(dayName = todayTitle)
    }

    val historicalDays = remember(nutritionDays, nutritionByDate, today) {
        val past13 = (1..13).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val dateIso = date.toString()
            val formattedDate = shortDateLabel(date)
            val title = when (daysAgo) {
                1 -> "Yesterday · $formattedDate"
                else -> "${date.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)} · $formattedDate"
            }
            nutritionByDate[dateIso]?.copy(dayName = title) ?: NutritionDayLog(
                dateIso = dateIso,
                dayName = title,
                entries = emptyList()
            )
        }
        val cutoffIso = today.minusDays(13).toString()
        val older = nutritionDays
            .filter { it.dateIso < cutoffIso && it.entries.isNotEmpty() }
            .sortedByDescending { it.dateIso }
        past13 + older
    }

    var isDeleteModeActive by remember { mutableStateOf(false) }
    var editingContext by remember { mutableStateOf<Pair<NutritionDayLog, FoodLogEntry>?>(null) }

    val yesterdayIso = remember(today) { today.minusDays(1).toString() }
    val yesterdayHasEntries = remember(nutritionByDate, yesterdayIso) {
        nutritionByDate[yesterdayIso]?.entries?.isNotEmpty() == true
    }

    ObsidianBackdrop(modifier = modifier.statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ObsidianScreenHeader(
                eyebrow = "FUEL & MACROS  ·  ${todayShort.uppercase()}",
                title = "Nutrition"
            ) {
                ObsidianIconCircle(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete Mode",
                    dangerActive = isDeleteModeActive,
                    onClick = { isDeleteModeActive = !isDeleteModeActive },
                    haptics = haptics
                )
                ObsidianIconCircle(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Log Meal",
                    active = true,
                    onClick = { onNavigateAddFood(null) },
                    haptics = haptics
                )
            }

            ObsidianDeleteModeBanner(
                visible = isDeleteModeActive,
                message = "Delete mode active — tap red icons to remove logged meals",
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
                // Today's Fuel Hero Monolith
                item(key = "today_fuel_hero", contentType = "hero") {
                    TodayFuelHeroCard(
                        dayLog = todayLog,
                        proteinGoal = settings.proteinGoal,
                        calorieGoal = settings.calorieGoal,
                        calorieMaxThreshold = settings.effectiveCalorieMax,
                        isDeleteModeActive = isDeleteModeActive,
                        canCopyYesterday = yesterdayHasEntries,
                        onCopyYesterday = {
                            haptics?.successBuzz()
                            val dayName = today.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                            onCopyDayEntries(yesterdayIso, todayIso, dayName)
                        },
                        onEditEntry = { entry ->
                            haptics?.subtleClick()
                            editingContext = todayLog to entry
                        },
                        onDeleteEntry = { entryId -> onDeleteEntry(todayLog.dateIso, entryId) },
                        onAddMeal = { onNavigateAddFood(todayLog.dateIso) },
                        haptics = haptics
                    )
                }

                item(key = "past_days_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ObsidianEyebrow(text = "Past Days", icon = Icons.Rounded.History, color = InkSecondary)
                        Text(
                            text = "Tap any day to inspect or add",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            color = InkMuted
                        )
                    }
                }

                items(
                    items = historicalDays,
                    key = { it.dateIso },
                    contentType = { "day_nutrition_tile" }
                ) { dayLog ->
                    DayNutritionTile(
                        dayLog = dayLog,
                        proteinGoal = settings.proteinGoal,
                        calorieGoal = settings.calorieGoal,
                        calorieMaxThreshold = settings.effectiveCalorieMax,
                        isToday = false,
                        isDeleteModeActive = isDeleteModeActive,
                        onEditEntry = { entry ->
                            haptics?.subtleClick()
                            editingContext = dayLog to entry
                        },
                        onDeleteEntry = { entryId -> onDeleteEntry(dayLog.dateIso, entryId) },
                        onAddMealForDay = { onNavigateAddFood(dayLog.dateIso) },
                        haptics = haptics
                    )
                }
            }
        }
    }

    editingContext?.let { (dayLog, entry) ->
        EditFoodEntryDialog(
            entry = entry,
            isToday = dayLog.dateIso == todayIso,
            onSaveEdit = { updated ->
                onUpdateEntry(dayLog.dateIso, updated)
                editingContext = null
                haptics?.successBuzz()
            },
            onDuplicateSameDay = {
                val nowStr = LocalTime.now().format(NUTRITION_TIME_FORMATTER)
                val clone = entry.copy(
                    id = UUID.randomUUID().toString(),
                    time = if (dayLog.dateIso == todayIso) nowStr else entry.time
                )
                onDuplicateEntry(dayLog.dateIso, dayLog.dayName, clone)
                editingContext = null
                haptics?.successBuzz()
            },
            onLogToToday = {
                val nowStr = LocalTime.now().format(NUTRITION_TIME_FORMATTER)
                val dayName = today.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                val clone = entry.copy(
                    id = UUID.randomUUID().toString(),
                    time = nowStr
                )
                onDuplicateEntry(todayIso, dayName, clone)
                editingContext = null
                haptics?.successBuzz()
            },
            onDelete = {
                onDeleteEntry(dayLog.dateIso, entry.id)
                editingContext = null
                haptics?.favoriteHold()
            },
            onDismiss = { editingContext = null },
            haptics = haptics
        )
    }
}

@Composable
private fun TodayFuelHeroCard(
    dayLog: NutritionDayLog,
    proteinGoal: Int,
    calorieGoal: Int,
    calorieMaxThreshold: Int,
    isDeleteModeActive: Boolean,
    canCopyYesterday: Boolean,
    onCopyYesterday: () -> Unit,
    onEditEntry: (FoodLogEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAddMeal: () -> Unit,
    haptics: HapticsHelper?
) {
    val isCalOver = dayLog.totalCalories > calorieMaxThreshold
    val isCalMet = calorieGoal > 0 && dayLog.totalCalories in calorieGoal..calorieMaxThreshold
    val isProtMet = proteinGoal > 0 && dayLog.totalProtein >= proteinGoal

    val calProgress = (dayLog.totalCalories.toFloat() / calorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val protProgress = (dayLog.totalProtein.toFloat() / proteinGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    val calAccent = when {
        isCalOver -> StatusCrimson
        isCalMet -> StatusEmerald
        else -> GoldLuminous
    }
    val calEndAccent = when {
        isCalOver -> Color(0xFFFF9394)
        isCalMet -> Color(0xFF86EFAC)
        else -> ChampagneHighlight
    }

    val (statusLabel, statusColor, statusBg) = when {
        isCalOver -> Triple("Over Max (+${dayLog.totalCalories - calorieMaxThreshold})", StatusCrimson, StatusCrimsonBg)
        isCalMet && isProtMet -> Triple("All Targets Hit", StatusEmerald, StatusEmeraldBg)
        isCalMet -> Triple("Calorie Zone Locked", InkGold, GoldAuraBright)
        else -> Triple("${(calorieGoal - dayLog.totalCalories).coerceAtLeast(0)} kcal left", InkGold, ObsidianBase)
    }

    ObsidianSurfaceCard(
        featured = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(text = dayLog.dayName, icon = Icons.Rounded.Restaurant)
                ObsidianPillBadge(
                    text = statusLabel,
                    containerColor = statusBg,
                    borderColor = statusColor.copy(alpha = 0.5f),
                    contentColor = statusColor
                )
            }

            // Dual Precision Chronograph Rings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    PrecisionArcGauge(
                        progress = calProgress,
                        size = 128.dp,
                        strokeWidth = 9.dp,
                        accentColor = calAccent,
                        accentEndColor = calEndAccent
                    ) {
                        Text(
                            text = "CALORIES",
                            fontFamily = OutfitFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = InkMuted
                        )
                        Text(
                            text = formatInt(dayLog.totalCalories),
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCalOver) StatusCrimson else InkPrimary,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                        Text(
                            text = "/ ${formatInt(calorieGoal)} kcal",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                color = InkSecondary,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                    }
                    val room = calorieMaxThreshold - dayLog.totalCalories
                    Text(
                        text = when {
                            isCalOver -> "Cap ${formatInt(calorieMaxThreshold)} exceeded"
                            isCalMet -> "$room kcal buffer to max"
                            else -> "Max cap ${formatInt(calorieMaxThreshold)}"
                        },
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = if (isCalOver) StatusCrimson else InkMuted,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(0.85.dp)
                        .height(94.dp)
                        .background(ObsidianHairlineSoft)
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    PrecisionArcGauge(
                        progress = protProgress,
                        size = 128.dp,
                        strokeWidth = 9.dp,
                        accentColor = if (isProtMet) StatusEmerald else GoldSatin,
                        accentEndColor = if (isProtMet) Color(0xFF86EFAC) else ChampagneHighlight
                    ) {
                        Text(
                            text = "PROTEIN",
                            fontFamily = OutfitFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = InkMuted
                        )
                        Text(
                            text = "${dayLog.totalProtein}g",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isProtMet) StatusEmerald else InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                        Text(
                            text = "/ ${proteinGoal}g goal",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                color = InkSecondary,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                    }
                    val pDiff = proteinGoal - dayLog.totalProtein
                    Text(
                        text = if (pDiff > 0) "${pDiff}g remaining" else "Goal met (+${-pDiff}g)",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pDiff <= 0) StatusEmerald else InkGold,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Primary Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoldPrimaryButton(
                    text = "LOG MEAL",
                    icon = Icons.Rounded.Add,
                    onClick = onAddMeal,
                    height = 48.dp,
                    haptics = haptics,
                    modifier = Modifier.weight(1.15f)
                )
                if (canCopyYesterday) {
                    ObsidianSecondaryButton(
                        text = "YESTERDAY",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = onCopyYesterday,
                        height = 48.dp,
                        fontSize = 12.sp,
                        haptics = haptics,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }

            HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.85.dp)

            // Today's Logged Meals List
            if (dayLog.entries.isEmpty()) {
                Text(
                    text = "No meals logged today yet. Tap Log Meal above to record your first entry.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = InkSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ObsidianEyebrow(text = "Today's Meals", color = InkSecondary)
                        Text(
                            text = "${dayLog.entries.size} entries · tap to edit",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = InkMuted
                        )
                    }
                    dayLog.entries.forEach { entry ->
                        FoodEntryRow(
                            entry = entry,
                            isDeleteModeActive = isDeleteModeActive,
                            onClick = { onEditEntry(entry) },
                            onDelete = {
                                haptics?.favoriteHold()
                                onDeleteEntry(entry.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DayNutritionTile(
    dayLog: NutritionDayLog,
    proteinGoal: Int,
    calorieGoal: Int,
    calorieMaxThreshold: Int = calorieGoal,
    isToday: Boolean,
    isDeleteModeActive: Boolean,
    canCopyYesterday: Boolean = false,
    onCopyYesterday: () -> Unit = {},
    onEditEntry: (FoodLogEntry) -> Unit = {},
    onDeleteEntry: (String) -> Unit,
    onAddMealForDay: () -> Unit,
    haptics: HapticsHelper?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(isToday) }

    val isCalorieOvershoot = dayLog.totalCalories > calorieMaxThreshold
    val isCalorieGoalMet = calorieGoal > 0 && dayLog.totalCalories in calorieGoal..calorieMaxThreshold

    val calProgress = (dayLog.totalCalories.toFloat() / calorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val proteinProgress = (dayLog.totalProtein.toFloat() / proteinGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val calBarBrush = when {
        isCalorieOvershoot -> CrimsonBarBrush
        isCalorieGoalMet -> EmeraldBarBrush
        else -> GoldProgressBrush
    }

    ObsidianSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        featured = isToday,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
        onClick = {
            haptics?.subtleClick()
            expanded = !expanded
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val titleParts = remember(dayLog.dayName) {
                    val parts = dayLog.dayName.split(" · ", limit = 2)
                    parts.first() to parts.getOrNull(1)
                }
                val mealCountLabel = when (dayLog.entries.size) {
                    0 -> "No logs"
                    1 -> "1 meal"
                    else -> "${dayLog.entries.size} meals"
                }
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = titleParts.first,
                        fontFamily = OutfitFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isToday) InkGold else InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (titleParts.second != null) "${titleParts.second} · $mealCountLabel" else mealCountLabel,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1.25f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Cal",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                color = if (isCalorieOvershoot) StatusCrimson else InkMuted
                            )
                            Text(
                                text = "${formatInt(dayLog.totalCalories)}/${formatInt(calorieGoal)}",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        isCalorieOvershoot -> StatusCrimson
                                        isCalorieGoalMet -> StatusEmerald
                                        else -> InkPrimary
                                    },
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                        ObsidianLinearGauge(progress = calProgress, height = 5.dp, fillBrush = calBarBrush)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Protein", fontFamily = OutfitFontFamily, fontSize = 10.5.sp, color = InkMuted)
                            Text(
                                text = "${dayLog.totalProtein}/${proteinGoal}g",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkGold,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                        ObsidianLinearGauge(progress = proteinProgress, height = 5.dp, fillBrush = GoldProgressBrush)
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = InkMuted,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(20.dp)
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = ObsidianHairlineSoft, thickness = 0.85.dp)

                    if (dayLog.entries.isEmpty()) {
                        Text(
                            text = "No meals logged for this day.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = InkMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            dayLog.entries.forEach { entry ->
                                FoodEntryRow(
                                    entry = entry,
                                    isDeleteModeActive = isDeleteModeActive,
                                    onClick = { onEditEntry(entry) },
                                    onDelete = {
                                        haptics?.favoriteHold()
                                        onDeleteEntry(entry.id)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isToday && canCopyYesterday) Arrangement.SpaceBetween else Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isToday && canCopyYesterday) {
                            ObsidianPillBadge(
                                text = "Copy Yesterday",
                                icon = Icons.Rounded.ContentCopy,
                                onClick = onCopyYesterday
                            )
                        }

                        ObsidianPillBadge(
                            text = "Add Meal",
                            icon = Icons.Rounded.Add,
                            containerColor = GoldAura,
                            borderColor = GoldLuminous.copy(alpha = 0.45f),
                            contentColor = InkGold,
                            onClick = {
                                haptics?.subtleClick()
                                onAddMealForDay()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FoodEntryRow(
    entry: FoodLogEntry,
    isDeleteModeActive: Boolean = false,
    onClick: () -> Unit = {},
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianBase)
            .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianSurface)
                    .border(BorderStroke(0.7.dp, ObsidianHairline), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = entry.time,
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkGold,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
            }
            Text(
                text = entry.foodName,
                fontFamily = OutfitFontFamily,
                fontSize = 14.5.sp,
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.calories} kcal",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
                if (entry.protein != null && entry.protein > 0) {
                    Text(
                        text = "${entry.protein}g P",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkGold,
                            fontFeatureSettings = TABULAR_NUMS
                        )
                    )
                }
            }

            if (isDeleteModeActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(StatusCrimson)
                        .clickable(onClick = onDelete)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = InkPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditFoodEntryDialog(
    entry: FoodLogEntry,
    isToday: Boolean,
    onSaveEdit: (FoodLogEntry) -> Unit,
    onDuplicateSameDay: () -> Unit,
    onLogToToday: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    var name by remember { mutableStateOf(entry.foodName) }
    var time by remember { mutableStateOf(entry.time) }
    var calText by remember { mutableStateOf(entry.calories.toString()) }
    var protText by remember { mutableStateOf(entry.protein?.toString() ?: "") }

    ObsidianDialogShell(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Edit or Repeat Meal", icon = Icons.Rounded.Restaurant)
        Text(
            text = entry.foodName,
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Food Name", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                value = time,
                onValueChange = { if (it.length <= 5) time = it },
                label = { Text("Time", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(0.75f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = calText,
                onValueChange = { if (it.all(Char::isDigit)) calText = it },
                label = { Text("Calories (kcal)", fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = protText,
                onValueChange = { if (it.all(Char::isDigit)) protText = it },
                label = { Text("Protein (g)", fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ObsidianSecondaryButton(
                text = "+1 SAME DAY",
                icon = Icons.Rounded.ContentCopy,
                onClick = onDuplicateSameDay,
                height = 42.dp,
                fontSize = 11.5.sp,
                cornerRadius = 12.dp,
                haptics = haptics,
                modifier = Modifier.weight(1f)
            )
            if (!isToday) {
                ObsidianSecondaryButton(
                    text = "LOG TODAY",
                    icon = Icons.Rounded.Today,
                    goldAccent = true,
                    onClick = onLogToToday,
                    height = 42.dp,
                    fontSize = 11.5.sp,
                    cornerRadius = 12.dp,
                    haptics = haptics,
                    modifier = Modifier.weight(1f)
                )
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
            CapsuleButton(
                text = "SAVE",
                onClick = {
                    if (name.isNotBlank()) {
                        onSaveEdit(
                            entry.copy(
                                foodName = name.trim(),
                                time = time.trim().ifEmpty { entry.time },
                                calories = calText.toIntOrNull() ?: entry.calories,
                                protein = protText.toIntOrNull()?.takeIf { it > 0 }
                            )
                        )
                    }
                },
                haptics = haptics,
                isPrimary = true,
                height = 48.dp,
                fontSize = 13.sp,
                shapeRadius = 14.dp,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "Delete this meal",
            fontFamily = OutfitFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = StatusCrimson,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
