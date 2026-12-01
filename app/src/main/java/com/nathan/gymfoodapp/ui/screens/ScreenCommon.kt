package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.util.MathExpressionEvaluator

// Small helpers shared by several screens.

/** Evaluates a calories/protein field ("16 * 3.37", "250") to a non-negative Int, or null if invalid. */
internal fun evalMacroInt(text: String): Int? =
    MathExpressionEvaluator.evaluate(text)?.let(MathExpressionEvaluator::roundToInteger)

@Composable
internal fun goldTextFieldColors(focusColor: Color = GoldLuminous) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusColor,
    unfocusedBorderColor = ObsidianHairline,
    focusedLabelColor = focusColor,
    unfocusedLabelColor = InkSecondary,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    focusedContainerColor = ObsidianBase,
    unfocusedContainerColor = ObsidianBase,
    cursorColor = focusColor
)

@Composable
internal fun goldSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = InkOnGold,
    checkedTrackColor = GoldLuminous,
    checkedBorderColor = ChampagneHighlight.copy(alpha = 0.6f),
    uncheckedThumbColor = InkSecondary,
    uncheckedTrackColor = ObsidianBase,
    uncheckedBorderColor = ObsidianHairline
)

@Composable
internal fun BoxScope.GoldAddFab(
    contentDescription: String,
    onClick: () -> Unit,
    bottomPadding: Dp = 24.dp
) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 20.dp, bottom = bottomPadding)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .shadow(16.dp, CircleShape, ambientColor = GoldLuminous, spotColor = GoldLuminous)
                .clip(CircleShape)
                .background(GoldMetallicFillBrush)
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), GoldBurnished.copy(alpha = 0.4f)))
                    ),
                    CircleShape
                )
                .clickable(onClick = onClick)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = contentDescription,
                tint = InkOnGold,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
