package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.DailyMacroBudget
import com.nathan.gymfoodapp.data.model.FoodItem
import com.nathan.gymfoodapp.data.model.FoodLogEntry
import com.nathan.gymfoodapp.data.model.Ingredient
import com.nathan.gymfoodapp.data.model.NutritionDayLog
import com.nathan.gymfoodapp.data.model.mixName
import com.nathan.gymfoodapp.data.model.mixTotals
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
import kotlin.math.roundToInt

private val HH_MM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun AddFoodScreen(
    initialDateIso: String? = null,
    savedFoods: List<FoodItem> = emptyList(),
    ingredients: List<Ingredient> = emptyList(),
    nutritionDays: List<NutritionDayLog> = emptyList(),
    calorieGoal: Int = 0,
    calorieMaxThreshold: Int = 0,
    proteinGoal: Int = 0,
    onSaveIngredient: (Ingredient) -> Unit = {},
    onDeleteIngredient: (String) -> Unit = {},
    onRememberIngredientGrams: (Map<String, Int>) -> Unit = {},
    portionMultipliers: List<Double> = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0),
    onSaveFood: (dayIso: String, dayName: String, entry: FoodLogEntry, saveToFavoritesList: Boolean) -> Unit,
    onNavigateList: () -> Unit,
    onNavigateBack: () -> Unit,
    selectedFoodFromList: FoodItem?,
    onClearSelectedFood: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    var selectedDateIso by rememberSaveable(initialDateIso) {
        mutableStateOf(initialDateIso ?: LocalDate.now().toString())
    }
    var selectedTimeStr by rememberSaveable {
        mutableStateOf(LocalTime.now().format(HH_MM_FORMATTER))
    }
    var showPickerTab by remember { mutableStateOf<Int?>(null) }

    val selectedDate = remember(selectedDateIso) {
        runCatching { LocalDate.parse(selectedDateIso) }.getOrElse { LocalDate.now() }
    }
    val selectedTime = remember(selectedTimeStr) {
        runCatching { LocalTime.parse(selectedTimeStr, HH_MM_FORMATTER) }.getOrElse { LocalTime.now() }
    }

    var name by rememberSaveable { mutableStateOf("") }
    var calories by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }

    var baseCalories by rememberSaveable { mutableStateOf<Int?>(null) }
    var baseProtein by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedMultiplier by rememberSaveable { mutableDoubleStateOf(1.0) }
    var saveToSavedFoodsList by rememberSaveable { mutableStateOf(false) }

    var showMealBuilder by remember { mutableStateOf(false) }
    val builderGrams = remember { mutableStateMapOf<String, String>() }
    var autoMixName by rememberSaveable { mutableStateOf("") }

    fun applyFoodSelection(food: FoodItem) {
        name = food.name
        baseCalories = food.calories
        baseProtein = food.protein
        selectedMultiplier = 1.0
        calories = food.calories.toString()
        protein = food.protein?.toString() ?: ""
    }

    LaunchedEffect(selectedFoodFromList) {
        selectedFoodFromList?.let { food ->
            applyFoodSelection(food)
            onClearSelectedFood()
        }
    }

    val dateFormatted = remember(selectedDate) {
        val dayName = selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
        "$dayName, ${shortDateLabel(selectedDate)}"
    }
    val timeFormatted = remember(selectedTime) { selectedTime.format(HH_MM_FORMATTER) }

    ObsidianBackdrop(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = "Log Meal",
                subtitle = "$dateFormatted · $timeFormatted",
                onBackClick = onNavigateBack,
                haptics = haptics
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PickerTriggerCard(
                        icon = Icons.Rounded.CalendarToday,
                        contentDescription = "Pick Date & Time",
                        title = dateFormatted,
                        titleSize = 14.sp,
                        subtitle = "Date",
                        onClick = {
                            haptics?.subtleClick()
                            showPickerTab = 0
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                    PickerTriggerCard(
                        icon = Icons.Rounded.Schedule,
                        contentDescription = "Pick Time",
                        title = timeFormatted,
                        titleSize = 15.sp,
                        subtitle = "Time",
                        onClick = {
                            haptics?.subtleClick()
                            showPickerTab = 1
                        },
                        modifier = Modifier.weight(0.85f)
                    )
                }

                showPickerTab?.let { activeTab ->
                    AppUnifiedDateTimePickerDialog(
                        initialDate = selectedDate,
                        initialTime = selectedTime,
                        initialTab = activeTab,
                        onConfirm = { date, time ->
                            selectedDateIso = date.toString()
                            selectedTimeStr = time.format(HH_MM_FORMATTER)
                            showPickerTab = null
                            haptics?.successBuzz()
                        },
                        onDismiss = { showPickerTab = null },
                        haptics = haptics
                    )
                }

                // Quick Picks Carousel
                val quickPicks = remember(savedFoods) {
                    savedFoods.sortedWith(
                        compareByDescending<FoodItem> { it.isFavorite }.thenBy { it.name.lowercase(Locale.ROOT) }
                    )
                }

                if (quickPicks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ObsidianEyebrow(text = "Quick Picks", icon = Icons.Rounded.Star)
                            Text(
                                text = "1-tap autofill",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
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
                            val chipShape = RoundedCornerShape(12.dp)
                            quickPicks.forEach { food ->
                                val isFav = food.isFavorite
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(if (isFav) GoldAura else ObsidianSurface)
                                        .border(
                                            if (isFav) BorderStroke(0.95.dp, GoldChampagneRimBrush) else BorderStroke(0.8.dp, ObsidianHairline),
                                            chipShape
                                        )
                                        .clickable {
                                            applyFoodSelection(food)
                                            haptics?.subtleClick()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    if (isFav) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = GoldLuminous,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = food.name,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isFav) InkGold else InkPrimary
                                    )
                                    Text(
                                        text = "${food.calories}",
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
                    }
                }

                // Primary Meal Composer Slab
                ObsidianSurfaceCard(
                    featured = true,
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ObsidianEyebrow(text = "Meal Details", icon = Icons.Rounded.Restaurant)

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Food Name", fontFamily = OutfitFontFamily) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = goldTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        fun scaleFromBase(mult: Double) {
                            if (baseCalories == null) baseCalories = evalMacroInt(calories)
                            if (baseProtein == null) baseProtein = evalMacroInt(protein)

                            selectedMultiplier = mult
                            baseCalories?.let { calories = (it * mult).roundToInt().toString() }
                            baseProtein?.let { protein = (it * mult).roundToInt().toString() }
                        }

                        if (portionMultipliers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PORTION SCALE",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = InkMuted,
                                        letterSpacing = 1.1.sp
                                    )
                                    Text(
                                        text = "Customizable in Settings",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 10.5.sp,
                                        color = InkMuted
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val pillShape = RoundedCornerShape(11.dp)
                                    portionMultipliers.forEach { mult ->
                                        val isSelected = selectedMultiplier == mult
                                        val label = if (mult % 1.0 == 0.0) "${mult.toInt()}×" else "${mult}×"
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(pillShape)
                                                .then(
                                                    if (isSelected) Modifier.background(GoldMetallicFillBrush)
                                                    else Modifier
                                                        .background(ObsidianBase)
                                                        .border(BorderStroke(0.8.dp, ObsidianHairline), pillShape)
                                                )
                                                .clickable {
                                                    haptics?.subtleClick()
                                                    scaleFromBase(mult)
                                                }
                                                .padding(vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = TextStyle(
                                                    fontFamily = OutfitFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) InkOnGold else InkPrimary,
                                                    fontFeatureSettings = TABULAR_NUMS
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MathNutrientField(
                            value = calories,
                            onValueChange = {
                                calories = it
                                baseCalories = null
                                selectedMultiplier = 1.0
                            },
                            label = "Calories (kcal)",
                            unit = "kcal",
                            haptics = haptics
                        )

                        MathNutrientField(
                            value = protein,
                            onValueChange = {
                                protein = it
                                baseProtein = null
                                selectedMultiplier = 1.0
                            },
                            label = "Protein (g)",
                            unit = "g",
                            haptics = haptics
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBase)
                                .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), RoundedCornerShape(12.dp))
                                .clickable { saveToSavedFoodsList = !saveToSavedFoodsList }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Save to Quick Foods",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Reuse in 1 tap next time",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = InkMuted
                                )
                            }
                            Switch(
                                checked = saveToSavedFoodsList,
                                onCheckedChange = { saveToSavedFoodsList = it },
                                colors = goldSwitchColors()
                            )
                        }
                    }
                }

                // Meal Builder Launcher Card
                ObsidianSurfaceCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = {
                        haptics?.subtleClick()
                        showMealBuilder = true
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(GoldAura)
                                    .border(BorderStroke(0.9.dp, GoldChampagneRimBrush), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = GoldLuminous,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Meal Builder",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkGold
                                )
                                Text(
                                    text = "Combine ingredients by grams (${ingredients.size} saved)",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = InkSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Meal Builder",
                            tint = GoldLuminous,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Sticky Bottom Bar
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
                    text = "SAVED LIST",
                    icon = Icons.Rounded.Bookmarks,
                    onClick = onNavigateList,
                    height = 52.dp,
                    fontSize = 12.5.sp,
                    haptics = haptics,
                    modifier = Modifier.weight(0.9f)
                )

                GoldPrimaryButton(
                    text = "LOG MEAL",
                    icon = Icons.Rounded.Check,
                    enabled = name.isNotBlank(),
                    height = 52.dp,
                    fontSize = 13.5.sp,
                    haptics = haptics,
                    onClick = {
                        if (name.isNotBlank()) {
                            haptics?.successBuzz()
                            val dateIso = selectedDate.toString()
                            val dayName = selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                            val entry = FoodLogEntry(
                                id = UUID.randomUUID().toString(),
                                time = timeFormatted,
                                foodName = name.trim(),
                                calories = evalMacroInt(calories) ?: 0,
                                protein = evalMacroInt(protein)?.takeIf { it > 0 }
                            )
                            onSaveFood(dateIso, dayName, entry, saveToSavedFoodsList)
                        }
                    },
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }

    if (showMealBuilder) {
        val dailyBudget = remember(
            selectedDateIso,
            selectedDate,
            nutritionDays,
            calorieGoal,
            calorieMaxThreshold,
            proteinGoal
        ) {
            val today = LocalDate.now()
            val dayLabel = when (selectedDate) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> shortDateLabel(selectedDate)
            }
            val dayLog = nutritionDays.find { it.dateIso == selectedDateIso }
            DailyMacroBudget(
                dayLabel = dayLabel,
                loggedCalories = dayLog?.totalCalories ?: 0,
                loggedProtein = dayLog?.totalProtein ?: 0,
                calorieGoal = calorieGoal,
                calorieMaxThreshold = calorieMaxThreshold,
                proteinGoal = proteinGoal
            )
        }
        MealBuilderDialog(
            ingredients = ingredients,
            gramsById = builderGrams,
            dailyBudget = dailyBudget,
            onSaveIngredient = onSaveIngredient,
            onDeleteIngredient = onDeleteIngredient,
            onUseMix = { parts ->
                val totals = parts.mixTotals()
                val mixName = parts.mixName()
                if (name.isBlank() || name == autoMixName) {
                    name = mixName
                    autoMixName = mixName
                }
                baseCalories = totals.calories
                baseProtein = totals.protein
                selectedMultiplier = 1.0
                calories = totals.calories.toString()
                protein = if (totals.protein > 0) totals.protein.toString() else ""
                onRememberIngredientGrams(parts.associate { it.ingredient.id to it.grams })
                showMealBuilder = false
                haptics?.successBuzz()
            },
            onDismiss = { showMealBuilder = false },
            haptics = haptics
        )
    }
}

@Composable
private fun PickerTriggerCard(
    icon: ImageVector,
    contentDescription: String,
    title: String,
    titleSize: TextUnit,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ObsidianSurfaceCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = GoldLuminous,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = subtitle.uppercase(),
                    fontFamily = OutfitFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = InkMuted
                )
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = titleSize,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
