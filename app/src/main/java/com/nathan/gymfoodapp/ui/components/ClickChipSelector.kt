package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*

@Composable
fun ClickChipSelector(
    minVal: Int,
    maxVal: Int,
    selectedValue: Int?,
    onValueSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    haptics: HapticsHelper? = null,
    labelPrefix: String = ""
) {
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val baseMin = minOf(minVal, maxVal)
        val baseMax = maxOf(minVal, maxVal)
        val range = if (selectedValue != null) {
            minOf(baseMin, selectedValue)..maxOf(baseMax, selectedValue)
        } else {
            baseMin..baseMax
        }
        val shape = RoundedCornerShape(14.dp)

        for (value in range) {
            val isSelected = selectedValue == value
            val textColor by animateColorAsState(
                targetValue = if (isSelected) InkOnGold else InkSecondary,
                label = "chipText"
            )
            val chipScale by animateFloatAsState(
                targetValue = if (isSelected) 1.03f else 1f,
                animationSpec = spring(stiffness = 550f),
                label = "chipScale"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .scale(chipScale)
                    .height(48.dp)
                    .defaultMinSize(minWidth = 52.dp)
                    .clip(shape)
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(GoldMetallicFillBrush)
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.5f), GoldBurnished.copy(alpha = 0.35f))
                                        )
                                    ),
                                    shape
                                )
                        } else {
                            Modifier
                                .background(ObsidianBase)
                                .border(BorderStroke(0.85.dp, ObsidianHairline), shape)
                        }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics?.subtleClick()
                        onValueSelected(value)
                    }
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = if (labelPrefix.isNotEmpty()) "$labelPrefix$value" else "$value",
                    style = TextStyle(
                        color = textColor,
                        fontFamily = OutfitFontFamily,
                        fontSize = 17.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
            }
        }
    }
}
