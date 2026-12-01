package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*

@Composable
fun CapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    haptics: HapticsHelper? = null,
    isPrimary: Boolean = true,
    fontSize: TextUnit = 14.sp,
    height: Dp = 52.dp,
    shapeRadius: Dp = 16.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.968f else 1.0f,
        animationSpec = spring(stiffness = 650f),
        label = "buttonScale"
    )

    val shape = RoundedCornerShape(shapeRadius)
    val bgModifier = if (isPrimary) {
        Modifier.background(GoldMetallicFillBrush)
    } else {
        Modifier.background(if (isPressed) ObsidianSurfacePressed else ObsidianSurfaceHigh)
    }
    val borderStroke = if (isPrimary) {
        BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.42f), GoldBurnished.copy(alpha = 0.35f))
            )
        )
    } else {
        BorderStroke(0.95.dp, ObsidianBevelRimBrush)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .height(height)
            .clip(shape)
            .then(bgModifier)
            .border(border = borderStroke, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (isPrimary) haptics?.standardClick() else haptics?.subtleClick()
                onClick()
            }
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = text,
            fontFamily = OutfitFontFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            color = if (isPrimary) InkOnGold else InkPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
