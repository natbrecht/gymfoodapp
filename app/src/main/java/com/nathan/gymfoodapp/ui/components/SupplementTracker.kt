package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.data.model.Supplement
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*

/**
 * Tactile Obsidian Atelier daily supplement ritual tracker.
 * Tap a lozenge to log a dose, long-press to undo. Includes a clean Today / Yesterday switch.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SupplementTracker(
    supplements: List<Supplement>,
    counts: Map<String, Int>,
    onAdjust: (Supplement, Int) -> Unit,
    onSetup: () -> Unit,
    isYesterdaySelected: Boolean = false,
    onToggleYesterday: () -> Unit = {},
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    if (supplements.isEmpty()) {
        ObsidianSurfaceCard(
            modifier = modifier,
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = {
                haptics?.subtleClick()
                onSetup()
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GoldAura)
                            .border(BorderStroke(0.9.dp, GoldChampagneRimBrush), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Medication,
                            contentDescription = null,
                            tint = GoldLuminous,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Daily Supplements",
                            fontFamily = OutfitFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary
                        )
                        Text(
                            text = "Tap to configure creatine, vitamins & doses",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Setup",
                    tint = GoldLuminous,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    val totalTarget = supplements.sumOf { it.dosesPerDay }.coerceAtLeast(1)
    val totalTaken = supplements.sumOf { (counts[it.id] ?: 0).coerceAtMost(it.dosesPerDay) }
    val allDone = totalTaken >= totalTarget
    val progress = (totalTaken.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f)

    ObsidianSurfaceCard(
        modifier = modifier,
        featured = allDone || isYesterdaySelected,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(
                    text = if (isYesterdaySelected) "Supplements · Yesterday" else "Supplements",
                    icon = Icons.Rounded.Medication,
                    color = if (isYesterdaySelected) InkGold else InkSecondary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ObsidianPillBadge(
                        text = if (allDone) "Complete" else "$totalTaken / $totalTarget",
                        icon = if (allDone) Icons.Rounded.Check else null,
                        containerColor = if (allDone) StatusEmeraldBg else ObsidianBase,
                        borderColor = if (allDone) StatusEmerald.copy(alpha = 0.6f) else ObsidianHairline,
                        contentColor = if (allDone) StatusEmerald else InkGold
                    )
                }
            }

            ObsidianLinearGauge(
                progress = progress,
                height = 5.dp,
                fillBrush = if (allDone) {
                    Brush.horizontalGradient(listOf(StatusEmerald.copy(alpha = 0.7f), StatusEmerald))
                } else {
                    GoldProgressBrush
                }
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                supplements.forEach { supplement ->
                    val taken = counts[supplement.id] ?: 0
                    SupplementChip(
                        supplement = supplement,
                        taken = taken,
                        onAdd = {
                            if (taken < supplement.dosesPerDay) {
                                haptics?.let { if (taken + 1 >= supplement.dosesPerDay) it.successBuzz() else it.standardClick() }
                                onAdjust(supplement, 1)
                            } else {
                                haptics?.subtleClick()
                            }
                        },
                        onUndo = {
                            if (taken > 0) {
                                haptics?.favoriteHold()
                                onAdjust(supplement, -1)
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap to log  ·  Hold to undo",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = InkMuted
                )

                val toggleShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .clip(toggleShape)
                        .background(ObsidianBase)
                        .border(BorderStroke(0.85.dp, ObsidianHairline), toggleShape)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "Today", true to "Yesterday").forEach { (isYest, label) ->
                        val active = isYesterdaySelected == isYest
                        Box(
                            modifier = Modifier
                                .clip(toggleShape)
                                .background(if (active) GoldAuraBright else Color.Transparent)
                                .then(
                                    if (active) Modifier.border(BorderStroke(0.8.dp, GoldChampagneRimBrush), toggleShape)
                                    else Modifier
                                )
                                .clickable {
                                    if (!active) {
                                        haptics?.subtleClick()
                                        onToggleYesterday()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) InkGold else InkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SupplementChip(
    supplement: Supplement,
    taken: Int,
    onAdd: () -> Unit,
    onUndo: () -> Unit
) {
    val target = supplement.dosesPerDay
    val done = taken >= target
    val shape = RoundedCornerShape(14.dp)
    val bgColor by animateColorAsState(
        targetValue = if (done) GoldAuraBright else ObsidianBase,
        label = "suppChipBg"
    )

    Column(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(
                if (done) BorderStroke(1.1.dp, GoldChampagneRimBrush) else BorderStroke(0.85.dp, ObsidianHairline),
                shape
            )
            .combinedClickable(onClick = onAdd, onLongClick = onUndo)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = supplement.name,
                fontFamily = OutfitFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (done) InkGold else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = GoldLuminous,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (target <= 6) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(target) { i ->
                    val filled = i < taken
                    Box(
                        modifier = Modifier
                            .size(if (target <= 3) 9.dp else 7.5.dp)
                            .clip(CircleShape)
                            .background(if (filled) GoldLuminous else ObsidianHairline)
                    )
                }
            }
        } else {
            Text(
                text = "$taken / $target",
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (done) InkGold else InkSecondary,
                    fontFeatureSettings = TABULAR_NUMS
                )
            )
        }
    }
}
