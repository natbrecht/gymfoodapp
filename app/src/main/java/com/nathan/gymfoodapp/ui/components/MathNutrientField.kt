package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.util.MathExpressionEvaluator
import java.util.Locale

/**
 * Math-compatible nutrient input field for Calories and Protein.
 * Displays the evaluated result as a champagne-gold badge on the left and the equation in light weight.
 * Supports brackets, divisions, multiplications, decimals, and quick math operator keys while focused.
 */
@Composable
fun MathNutrientField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    unit: String,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val isEquation = remember(value) { MathExpressionEvaluator.isEquation(value) }
    val evaluatedValue = remember(value) { MathExpressionEvaluator.evaluate(value) }
    val previewValue = remember(value, evaluatedValue) {
        evaluatedValue ?: MathExpressionEvaluator.evaluatePreview(value)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { str ->
                if (str.all { it.isDigit() || it in "+-*/xX×•÷:()[],. " }) {
                    onValueChange(str)
                }
            },
            label = {
                Text(label, fontFamily = OutfitFontFamily)
            },
            placeholder = {
                Text(
                    text = "e.g. 250 or 337 / 100 * 16",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.5.sp,
                    color = InkMuted
                )
            },
            prefix = if (isEquation && previewValue != null) {
                {
                    val rounded = MathExpressionEvaluator.roundToInteger(previewValue)
                    val isIncomplete = evaluatedValue == null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(GoldAuraBright)
                            .border(BorderStroke(0.8.dp, GoldChampagneRimBrush), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isIncomplete) "$rounded…" else "$rounded",
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            )
                        )
                        Text(
                            text = " =",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = GoldLuminous
                        )
                    }
                }
            } else null,
            textStyle = TextStyle(
                fontFamily = OutfitFontFamily,
                fontWeight = if (isEquation) FontWeight.Light else FontWeight.Medium,
                fontSize = 16.sp,
                color = InkPrimary,
                fontFeatureSettings = TABULAR_NUMS
            ),
            trailingIcon = if (value.isNotEmpty()) {
                {
                    IconButton(
                        onClick = {
                            haptics?.subtleClick()
                            onValueChange("")
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = InkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else null,
            supportingText = if (isEquation && evaluatedValue != null) {
                {
                    val rounded = MathExpressionEvaluator.roundToInteger(evaluatedValue)
                    val formattedExact = String.format(Locale.ENGLISH, "%.2f", evaluatedValue)
                    val text = if (evaluatedValue % 1.0 != 0.0) {
                        "Exact: $formattedExact $unit  ·  Saved as $rounded $unit"
                    } else {
                        "Evaluated result: $rounded $unit"
                    }
                    Text(
                        text = text,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkGold
                    )
                }
            } else null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GoldLuminous,
                unfocusedBorderColor = ObsidianHairline,
                focusedLabelColor = GoldLuminous,
                unfocusedLabelColor = InkSecondary,
                focusedContainerColor = ObsidianBase,
                unfocusedContainerColor = ObsidianBase,
                cursorColor = GoldLuminous
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                }
        )

        AnimatedVisibility(
            visible = isFocused,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val operators = listOf(
                    "(" to "(",
                    ")" to ")",
                    "×" to " * ",
                    "÷" to " / ",
                    "+" to " + ",
                    "−" to " - ",
                    "." to "."
                )

                operators.forEach { (opLabel, insertText) ->
                    val isGoldOp = opLabel == "×" || opLabel == "÷"
                    val pillShape = RoundedCornerShape(10.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(pillShape)
                            .background(if (isGoldOp) GoldAura else ObsidianSurfaceHigh)
                            .border(
                                BorderStroke(0.85.dp, if (isGoldOp) GoldChampagneRimBrush else ObsidianBevelRimBrush),
                                pillShape
                            )
                            .clickable {
                                haptics?.subtleClick()
                                onValueChange(value + insertText)
                            }
                    ) {
                        Text(
                            text = opLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isGoldOp) InkGold else InkPrimary
                        )
                    }
                }
            }
        }
    }
}
