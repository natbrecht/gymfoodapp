package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.CalorieBudgetStatus
import com.nathan.gymfoodapp.data.model.DailyMacroBudget
import com.nathan.gymfoodapp.data.model.Ingredient
import com.nathan.gymfoodapp.data.model.MixPart
import com.nathan.gymfoodapp.data.model.ProjectedMacroBudget
import com.nathan.gymfoodapp.data.model.ProteinBudgetStatus
import com.nathan.gymfoodapp.data.model.mixTotals
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatNumber
import java.util.UUID

private const val DEFAULT_INGREDIENT_GRAMS = 100

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MealBuilderDialog(
    ingredients: List<Ingredient>,
    gramsById: SnapshotStateMap<String, String>,
    dailyBudget: DailyMacroBudget? = null,
    onSaveIngredient: (Ingredient) -> Unit,
    onDeleteIngredient: (String) -> Unit,
    onUseMix: (List<MixPart>) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper?
) {
    var showAddIngredient by remember { mutableStateOf(false) }
    var editingIngredient by remember { mutableStateOf<Ingredient?>(null) }

    val parts = ingredients.mapNotNull { ingredient ->
        gramsById[ingredient.id]?.toIntOrNull()?.takeIf { it > 0 }?.let { MixPart(ingredient, it) }
    }
    val totals = parts.mixTotals()

    ObsidianDialogShell(onDismiss = onDismiss, contentPadding = 18.dp, spacing = 10.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    ObsidianEyebrow(text = "Meal Builder", icon = Icons.Rounded.Science)
                    Text(
                        text = "Mix Ingredients by Weight",
                        fontFamily = OutfitFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                ObsidianPillBadge(
                    text = "Add",
                    icon = Icons.Rounded.Add,
                    containerColor = GoldAura,
                    borderColor = GoldLuminous.copy(alpha = 0.45f),
                    contentColor = InkGold,
                    onClick = {
                        haptics?.subtleClick()
                        showAddIngredient = true
                    }
                )
            }
            Text(
                text = "Tap an ingredient to add · type grams · hold to edit",
                fontFamily = OutfitFontFamily,
                fontSize = 11.5.sp,
                color = InkSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        if (dailyBudget != null) {
            DailyRemainingCard(
                budget = dailyBudget,
                projected = dailyBudget.projectedWith(totals),
                hasMix = parts.isNotEmpty()
            )
        }

        if (ingredients.isEmpty()) {
            Text(
                text = "No ingredients saved yet.\nAdd staples like quark, protein powder, or oats with macros per 100 g.",
                fontFamily = OutfitFontFamily,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = InkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ingredients, key = { it.id }) { ingredient ->
                    IngredientRow(
                        ingredient = ingredient,
                        gramsText = gramsById[ingredient.id].orEmpty(),
                        onGramsChange = { text ->
                            if (text.isEmpty()) gramsById.remove(ingredient.id) else gramsById[ingredient.id] = text
                        },
                        onToggle = {
                            haptics?.subtleClick()
                            val current = gramsById[ingredient.id]?.toIntOrNull() ?: 0
                            if (current > 0) {
                                gramsById.remove(ingredient.id)
                            } else {
                                gramsById[ingredient.id] =
                                    (ingredient.lastGrams ?: DEFAULT_INGREDIENT_GRAMS).toString()
                            }
                        },
                        onEdit = {
                            haptics?.favoriteHold()
                            editingIngredient = ingredient
                        }
                    )
                }
            }
        }

        val totalShape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(totalShape)
                .background(ObsidianBase)
                .border(
                    BorderStroke(0.95.dp, if (parts.isEmpty()) ObsidianHairline else GoldLuminous.copy(alpha = 0.7f)),
                    totalShape
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (parts.isEmpty()) "MIX TOTAL" else "MIX TOTAL · ${totals.grams} g",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkMuted,
                        letterSpacing = 1.sp,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
                Text(
                    text = "${totals.calories} kcal  ·  ${totals.protein}g protein",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (parts.isEmpty()) InkSecondary else InkGold,
                        fontFeatureSettings = TABULAR_NUMS
                    ),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (parts.isNotEmpty()) {
                Text(
                    text = "Clear",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            haptics?.subtleClick()
                            gramsById.clear()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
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
                modifier = Modifier.weight(0.95f)
            )
            GoldPrimaryButton(
                text = "USE MIX",
                icon = Icons.Rounded.Check,
                enabled = parts.isNotEmpty(),
                onClick = { if (parts.isNotEmpty()) onUseMix(parts) },
                haptics = haptics,
                height = 48.dp,
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                modifier = Modifier.weight(1.1f)
            )
        }
    }

    if (showAddIngredient) {
        IngredientEditDialog(
            existing = null,
            onSave = { ingredient ->
                onSaveIngredient(ingredient)
                showAddIngredient = false
                haptics?.successBuzz()
            },
            onDelete = {},
            onDismiss = { showAddIngredient = false }
        )
    }

    editingIngredient?.let { target ->
        IngredientEditDialog(
            existing = target,
            onSave = { ingredient ->
                onSaveIngredient(ingredient)
                editingIngredient = null
                haptics?.successBuzz()
            },
            onDelete = {
                gramsById.remove(target.id)
                onDeleteIngredient(target.id)
                editingIngredient = null
                haptics?.heavyDeleteImpact()
            },
            onDismiss = { editingIngredient = null }
        )
    }
}

@Composable
private fun DailyRemainingCard(
    budget: DailyMacroBudget,
    projected: ProjectedMacroBudget,
    hasMix: Boolean
) {
    val shape = RoundedCornerShape(14.dp)
    val allHit = projected.calorieStatus == CalorieBudgetStatus.IN_ZONE &&
        (projected.proteinStatus == ProteinBudgetStatus.GOAL_MET || projected.proteinStatus == ProteinBudgetStatus.NO_GOAL)
    val borderColor = when {
        projected.calorieStatus == CalorieBudgetStatus.OVER_MAX -> StatusCrimson.copy(alpha = 0.55f)
        allHit -> StatusEmerald.copy(alpha = 0.55f)
        else -> ObsidianHairline
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianBase)
            .border(BorderStroke(0.9.dp, borderColor), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${budget.dayLabel.uppercase()} REMAINING",
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = InkMuted
                )
            )
            Text(
                text = if (hasMix) "after this mix" else "logged so far",
                fontFamily = OutfitFontFamily,
                fontSize = 10.5.sp,
                fontWeight = if (hasMix) FontWeight.SemiBold else FontWeight.Medium,
                color = if (hasMix) InkGold else InkMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (calLabel, calValue, calSub, calAccent, calBrush, calProgress) = when (projected.calorieStatus) {
                CalorieBudgetStatus.UNDER_GOAL -> MacroMetricDisplay(
                    label = "CALORIES LEFT",
                    value = "${formatIntFast(projected.caloriesRemainingToGoal)} kcal",
                    subtext = "${formatIntFast(projected.projectedCalories)} / ${formatIntFast(budget.calorieGoal)}",
                    accent = InkGold,
                    brush = GoldProgressBrush,
                    progress = projected.projectedCalories.toFloat() / budget.calorieGoal.coerceAtLeast(1)
                )
                CalorieBudgetStatus.IN_ZONE -> {
                    val exact = projected.caloriesOverGoal == 0
                    val maxCap = budget.effectiveCalorieMax
                    MacroMetricDisplay(
                        label = if (exact) "CALORIES HIT" else "IN CAL ZONE",
                        value = if (exact) "0 kcal left" else "+${formatIntFast(projected.caloriesOverGoal)} kcal",
                        subtext = if (maxCap > budget.calorieGoal) {
                            "${formatIntFast(projected.caloriesBufferToMax)} to max"
                        } else {
                            "${formatIntFast(projected.projectedCalories)} / ${formatIntFast(budget.calorieGoal)}"
                        },
                        accent = StatusEmerald,
                        brush = EmeraldBarBrush,
                        progress = 1f
                    )
                }
                CalorieBudgetStatus.OVER_MAX -> MacroMetricDisplay(
                    label = "OVER MAX",
                    value = "+${formatIntFast(projected.caloriesOverMax)} kcal",
                    subtext = "${formatIntFast(projected.projectedCalories)} / ${formatIntFast(budget.effectiveCalorieMax)} max",
                    accent = StatusCrimson,
                    brush = CrimsonBarBrush,
                    progress = 1f
                )
                CalorieBudgetStatus.NO_GOAL -> MacroMetricDisplay(
                    label = "DAY CALORIES",
                    value = "${formatIntFast(projected.projectedCalories)} kcal",
                    subtext = "No goal set",
                    accent = InkPrimary,
                    brush = null,
                    progress = 0f
                )
            }

            val (protLabel, protValue, protSub, protAccent, protBrush, protProgress) = when (projected.proteinStatus) {
                ProteinBudgetStatus.UNDER_GOAL -> MacroMetricDisplay(
                    label = "PROTEIN LEFT",
                    value = "${formatIntFast(projected.proteinRemainingToGoal)}g",
                    subtext = "${formatIntFast(projected.projectedProtein)} / ${formatIntFast(budget.proteinGoal)}g",
                    accent = InkGold,
                    brush = GoldProgressBrush,
                    progress = projected.projectedProtein.toFloat() / budget.proteinGoal.coerceAtLeast(1)
                )
                ProteinBudgetStatus.GOAL_MET -> {
                    val exact = projected.proteinOverGoal == 0
                    MacroMetricDisplay(
                        label = "PROTEIN HIT",
                        value = if (exact) "0g left" else "+${formatIntFast(projected.proteinOverGoal)}g",
                        subtext = "${formatIntFast(projected.projectedProtein)} / ${formatIntFast(budget.proteinGoal)}g",
                        accent = StatusEmerald,
                        brush = EmeraldBarBrush,
                        progress = 1f
                    )
                }
                ProteinBudgetStatus.NO_GOAL -> MacroMetricDisplay(
                    label = "DAY PROTEIN",
                    value = "${formatIntFast(projected.projectedProtein)}g",
                    subtext = "No goal set",
                    accent = InkPrimary,
                    brush = null,
                    progress = 0f
                )
            }

            RemainingMacroColumn(
                label = calLabel,
                value = calValue,
                subtext = calSub,
                accentColor = calAccent,
                labelColor = if (projected.calorieStatus == CalorieBudgetStatus.UNDER_GOAL || projected.calorieStatus == CalorieBudgetStatus.NO_GOAL) InkMuted else calAccent,
                subtextColor = if (projected.calorieStatus == CalorieBudgetStatus.OVER_MAX) StatusCrimson.copy(alpha = 0.85f) else InkSecondary,
                barBrush = calBrush,
                progress = calProgress,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .height(44.dp)
                    .background(ObsidianHairlineSoft)
            )

            RemainingMacroColumn(
                label = protLabel,
                value = protValue,
                subtext = protSub,
                accentColor = protAccent,
                labelColor = if (projected.proteinStatus == ProteinBudgetStatus.GOAL_MET) StatusEmerald else InkMuted,
                subtextColor = InkSecondary,
                barBrush = protBrush,
                progress = protProgress,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private data class MacroMetricDisplay(
    val label: String,
    val value: String,
    val subtext: String,
    val accent: Color,
    val brush: Brush?,
    val progress: Float
)

@Composable
private fun RemainingMacroColumn(
    label: String,
    value: String,
    subtext: String,
    accentColor: Color,
    labelColor: Color,
    subtextColor: Color,
    barBrush: Brush?,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (barBrush != null) {
            ObsidianLinearGauge(
                progress = progress,
                height = 4.dp,
                fillBrush = barBrush,
                trackColor = ObsidianSurfaceHigh,
                animate = true
            )
        }
        Text(
            text = subtext,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 10.5.sp,
                color = subtextColor,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IngredientRow(
    ingredient: Ingredient,
    gramsText: String,
    onGramsChange: (String) -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val grams = gramsText.toIntOrNull() ?: 0
    val isActive = grams > 0
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isActive) GoldAura else ObsidianBase)
            .border(
                if (isActive) BorderStroke(1.dp, GoldChampagneRimBrush) else BorderStroke(0.8.dp, ObsidianHairline),
                shape
            )
            .combinedClickable(onClick = onToggle, onLongClick = onEdit)
            .padding(start = 13.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ingredient.name,
                fontFamily = OutfitFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) InkGold else InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatNumber(ingredient.kcalPer100g)} kcal · ${formatNumber(ingredient.proteinPer100g)}g P / 100g",
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = InkSecondary,
                    fontFeatureSettings = TABULAR_NUMS
                )
            )
            if (isActive) {
                val rowTotals = listOf(MixPart(ingredient, grams)).mixTotals()
                Text(
                    text = "= ${rowTotals.calories} kcal · ${rowTotals.protein}g P",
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

        OutlinedTextField(
            value = gramsText,
            onValueChange = { text ->
                if (text.length <= 4 && text.all(Char::isDigit)) onGramsChange(text)
            },
            placeholder = {
                Text(
                    text = (ingredient.lastGrams ?: DEFAULT_INGREDIENT_GRAMS).toString(),
                    fontFamily = OutfitFontFamily,
                    fontSize = 15.sp,
                    color = InkMuted
                )
            },
            suffix = { Text("g", fontFamily = OutfitFontFamily, fontSize = 13.sp, color = InkSecondary) },
            textStyle = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
                textAlign = TextAlign.End,
                fontFeatureSettings = TABULAR_NUMS
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(11.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.width(102.dp)
        )
    }
}

private fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

private fun formatExact(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

private fun isDecimalInput(text: String): Boolean =
    text.length <= 7 && text.all { it.isDigit() || it == '.' || it == ',' }

@Composable
private fun IngredientEditDialog(
    existing: Ingredient?,
    onSave: (Ingredient) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var kcalText by remember { mutableStateOf(existing?.let { formatExact(it.kcalPer100g) }.orEmpty()) }
    var proteinText by remember {
        mutableStateOf(existing?.takeIf { it.proteinPer100g > 0.0 }?.let { formatExact(it.proteinPer100g) }.orEmpty())
    }

    val kcal = parseDecimal(kcalText)
    val protein = if (proteinText.isBlank()) 0.0 else parseDecimal(proteinText)
    val isValid = name.isNotBlank() && kcal != null && protein != null

    ObsidianDialogShell(onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Ingredient Macros", icon = Icons.Rounded.Science)
        Text(
            text = if (existing == null) "New Ingredient" else "Edit Ingredient",
            fontFamily = OutfitFontFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary
        )

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 60) name = it },
            label = { Text("Ingredient name", fontFamily = OutfitFontFamily) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = goldTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = kcalText,
                onValueChange = { if (isDecimalInput(it)) kcalText = it },
                label = { Text("kcal / 100g", fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = proteinText,
                onValueChange = { if (isDecimalInput(it)) proteinText = it },
                label = { Text("Protein / 100g", fontFamily = OutfitFontFamily) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = goldTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CapsuleButton(
                text = "CANCEL",
                onClick = onDismiss,
                isPrimary = false,
                height = 46.dp,
                modifier = Modifier.weight(1f)
            )
            GoldPrimaryButton(
                text = "SAVE",
                enabled = isValid,
                height = 46.dp,
                onClick = {
                    if (isValid) {
                        onSave(
                            Ingredient(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                kcalPer100g = kcal.coerceAtMost(1000.0),
                                proteinPer100g = protein.coerceAtMost(100.0),
                                lastGrams = existing?.lastGrams
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (existing != null) {
            Text(
                text = "Delete ingredient",
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = StatusCrimson,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
