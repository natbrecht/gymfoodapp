package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*

/** Refined obsidian/crimson delete-mode toggle button. */
@Composable
fun TrashBinTarget(
    isDeleteModeActive: Boolean,
    onToggleDeleteMode: () -> Unit,
    modifier: Modifier = Modifier,
    haptics: HapticsHelper? = null
) {
    val shape = RoundedCornerShape(16.dp)

    val borderColor by animateColorAsState(
        targetValue = if (isDeleteModeActive) StatusCrimson else ObsidianHairline,
        label = "trashBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isDeleteModeActive) StatusCrimsonBg else ObsidianSurfaceHigh,
        label = "trashBg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isDeleteModeActive) StatusCrimson else InkSecondary,
        label = "trashIconColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(54.dp)
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(if (isDeleteModeActive) 1.3.dp else 0.9.dp, borderColor), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics?.standardClick()
                onToggleDeleteMode()
            }
    ) {
        Icon(
            imageVector = if (isDeleteModeActive) Icons.Rounded.DeleteSweep else Icons.Rounded.DeleteOutline,
            contentDescription = "Toggle Delete Mode",
            tint = iconColor,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Tappable item that reveals a crisp crimson delete badge in its corner while delete mode is active. */
@Composable
fun DeletableItem(
    onDelete: () -> Unit,
    onClick: (() -> Unit)? = null,
    showDeleteButton: Boolean = false,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = if (onClick != null) {
            modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
        } else {
            modifier
        }
    ) {
        content()

        if (showDeleteButton) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(StatusCrimson)
                    .border(BorderStroke(1.5.dp, ObsidianVoid), CircleShape)
                    .clickable {
                        haptics?.favoriteHold()
                        onDelete()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete item",
                    tint = InkPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
