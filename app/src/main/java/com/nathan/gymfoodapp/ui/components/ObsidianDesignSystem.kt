package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =============================================================================
// Pre-allocated Shapes, Borders & Brushes (zero per-item GC churn during scroll)
// =============================================================================

val Shape6 = RoundedCornerShape(6.dp)
val Shape8 = RoundedCornerShape(8.dp)
val Shape10 = RoundedCornerShape(10.dp)
val Shape11 = RoundedCornerShape(11.dp)
val Shape12 = RoundedCornerShape(12.dp)
val Shape14 = RoundedCornerShape(14.dp)
val Shape16 = RoundedCornerShape(16.dp)
val Shape18 = RoundedCornerShape(18.dp)
val Shape20 = RoundedCornerShape(20.dp)
val Shape22 = RoundedCornerShape(22.dp)
val Shape24 = RoundedCornerShape(24.dp)
val Shape26 = RoundedCornerShape(26.dp)
val PillShape = RoundedCornerShape(999.dp)

fun cachedRoundedShape(radius: Dp): RoundedCornerShape = when (radius) {
    6.dp -> Shape6
    8.dp -> Shape8
    10.dp -> Shape10
    11.dp -> Shape11
    12.dp -> Shape12
    14.dp -> Shape14
    16.dp -> Shape16
    18.dp -> Shape18
    20.dp -> Shape20
    22.dp -> Shape22
    24.dp -> Shape24
    26.dp -> Shape26
    else -> RoundedCornerShape(radius)
}

val FeaturedGoldBorder = BorderStroke(1.15.dp, GoldChampagneRimBrush)
val StandardBevelBorder = BorderStroke(0.85.dp, ObsidianBevelRimBrush)
val HairlineBorder = BorderStroke(0.85.dp, ObsidianHairline)
val HairlineSoftBorder = BorderStroke(0.75.dp, ObsidianHairlineSoft)
val GoldThinBorder = BorderStroke(0.95.dp, GoldChampagneRimBrush)
val GoldAccentBorder = BorderStroke(1.dp, GoldChampagneRimBrush)
val CrimsonActiveBorder = BorderStroke(1.1.dp, StatusCrimson.copy(alpha = 0.7f))

private val GoldPrimaryButtonBorder = BorderStroke(
    1.dp,
    Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.45f),
            GoldBurnished.copy(alpha = 0.4f)
        )
    )
)

val CrimsonBarBrush = Brush.horizontalGradient(
    listOf(StatusCrimson.copy(alpha = 0.7f), StatusCrimson)
)

val EmeraldBarBrush = Brush.horizontalGradient(
    listOf(StatusEmerald.copy(alpha = 0.7f), StatusEmerald)
)

/**
 * Allocation-light comma-separated integer formatter (e.g. 12450 -> "12,450").
 * Avoids `NumberFormat.getIntegerInstance()` ICU allocations inside LazyColumn items.
 */
fun formatIntFast(value: Long): String {
    val negative = value < 0
    val digits = (if (negative) -value else value).toString()
    val len = digits.length
    if (len <= 3) return if (negative) "-$digits" else digits
    val sb = StringBuilder(len + len / 3 + 1)
    if (negative) sb.append('-')
    val firstGroup = len % 3
    if (firstGroup > 0) {
        sb.append(digits, 0, firstGroup)
        if (len > firstGroup) sb.append(',')
    }
    var i = firstGroup
    while (i < len) {
        sb.append(digits, i, i + 3)
        i += 3
        if (i < len) sb.append(',')
    }
    return sb.toString()
}

fun formatIntFast(value: Int): String = formatIntFast(value.toLong())

/**
 * Full-screen jet obsidian canvas with a cached ambient gold atmospheric glow
 * radiating subtly from the top edge. Uses [drawWithCache] so the RadialGradient shader
 * is created once per layout size rather than every frame.
 */
@Composable
fun ObsidianBackdrop(
    modifier: Modifier = Modifier,
    glowIntensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .drawWithCache {
                val radius = size.width * 0.95f
                val center = Offset(size.width * 0.55f, -size.width * 0.18f)
                val radialBrush = Brush.radialGradient(
                    colors = listOf(
                        GoldLuminous.copy(alpha = 0.085f * glowIntensity),
                        GoldBurnished.copy(alpha = 0.03f * glowIntensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius.coerceAtLeast(1f)
                )
                onDrawBehind {
                    drawCircle(
                        brush = radialBrush,
                        radius = radius,
                        center = center
                    )
                }
            },
        content = content
    )
}

/**
 * Precision-milled obsidian slab container with directional top-lit bevel rim.
 * Engineered for zero per-item coroutine/animation overhead inside fast-scrolling lists.
 */
@Composable
fun ObsidianSurfaceCard(
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = cachedRoundedShape(cornerRadius)
    val surfaceBrush = if (featured) ObsidianHeroSurfaceBrush else ObsidianSlabSurfaceBrush
    val borderStroke = if (featured) FeaturedGoldBorder else StandardBevelBorder

    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceBrush)
            .border(borderStroke, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Solid molten 24K gold primary call-to-action button with deep obsidian ink text.
 */
@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    cornerRadius: Dp = 16.dp,
    fontSize: TextUnit = 14.sp,
    haptics: HapticsHelper? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = 650f),
        label = "goldBtnScale"
    )
    val shape = cachedRoundedShape(cornerRadius)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(GoldMetallicFillBrush)
            .border(GoldPrimaryButtonBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptics?.standardClick()
                onClick()
            }
            .padding(horizontal = 20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = InkOnGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                fontFamily = OutfitFontFamily,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = InkOnGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tactile secondary obsidian button with subtle bevel rim.
 */
@Composable
fun ObsidianSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    goldAccent: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    cornerRadius: Dp = 16.dp,
    fontSize: TextUnit = 13.sp,
    haptics: HapticsHelper? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = 650f),
        label = "secBtnScale"
    )
    val shape = cachedRoundedShape(cornerRadius)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(shape)
            .background(if (isPressed) ObsidianSurfacePressed else ObsidianSurfaceHigh)
            .border(if (goldAccent) GoldAccentBorder else StandardBevelBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptics?.subtleClick()
                onClick()
            }
            .padding(horizontal = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (goldAccent) GoldLuminous else InkSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = text,
                fontFamily = OutfitFontFamily,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = if (goldAccent) InkGold else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sculpted circular obsidian icon button for headers and toolbars.
 */
@Composable
fun ObsidianIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    dangerActive: Boolean = false,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    haptics: HapticsHelper? = null
) {
    val bg = when {
        dangerActive -> StatusCrimsonBg
        active -> GoldAuraBright
        else -> ObsidianSurfaceHigh
    }
    val tint = when {
        dangerActive -> StatusCrimson
        active -> GoldLuminous
        else -> InkSecondary
    }
    val borderStroke = when {
        dangerActive -> CrimsonActiveBorder
        active -> FeaturedGoldBorder
        else -> StandardBevelBorder
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(borderStroke, CircleShape)
            .clickable {
                haptics?.subtleClick()
                onClick()
            }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Editorial top-level tab screen header (no redundant back arrow on bottom-dock tabs).
 */
@Composable
fun ObsidianScreenHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow.uppercase(),
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
                color = InkGold
            )
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontSize = 31.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.7).sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
    }
}

/**
 * Crisp tracked uppercase eyebrow with an optional minimalist vector icon.
 */
@Composable
fun ObsidianEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = InkGold
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text.uppercase(),
            fontFamily = OutfitFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            color = color
        )
    }
}

/**
 * Compact status/metadata pill badge (uses cached PillShape & HairlineBorder).
 */
@Composable
fun ObsidianPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = ObsidianBase,
    borderColor: Color = ObsidianHairline,
    contentColor: Color = InkSecondary,
    onClick: (() -> Unit)? = null
) {
    val borderStroke = if (borderColor == ObsidianHairline) {
        HairlineBorder
    } else {
        BorderStroke(0.85.dp, borderColor)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(PillShape)
            .background(containerColor)
            .border(borderStroke, PillShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Segmented control track in recessed obsidian with active gold pill highlight.
 */
@Composable
fun <T> ObsidianSegmentedBar(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    haptics: HapticsHelper? = null
) {
    val outerShape = if (compact) Shape11 else Shape14
    val innerShape = if (compact) Shape8 else Shape10
    Row(
        modifier = modifier
            .clip(outerShape)
            .background(ObsidianBase)
            .border(HairlineBorder, outerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(innerShape)
                    .background(if (isSelected) GoldAuraBright else Color.Transparent)
                    .then(
                        if (isSelected) Modifier.border(GoldThinBorder, innerShape)
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!isSelected) {
                            haptics?.subtleClick()
                            onSelect(item)
                        }
                    }
                    .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 5.dp else 8.dp)
            ) {
                Text(
                    text = labelOf(item),
                    fontFamily = OutfitFontFamily,
                    fontSize = if (compact) 10.5.sp else 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) InkGold else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private class ArcTickPoint(
    val frac: Float,
    val isMajor: Boolean,
    val start: Offset,
    val end: Offset
)

/**
 * Custom Chronograph Arc Gauge — precomputes all radial ticks & gradient shader via [drawWithCache]
 * and reads animated progress strictly inside the draw phase (zero recompositions per frame).
 */
@Composable
fun PrecisionArcGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    strokeWidth: Dp = 8.dp,
    accentColor: Color = GoldLuminous,
    accentEndColor: Color = ChampagneHighlight,
    trackColor: Color = ObsidianHairline,
    sweepAngle: Float = 260f,
    centerContent: @Composable ColumnScope.() -> Unit
) {
    val animatedProgressState = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "arcGauge"
    )
    val startAngle = 90f + (360f - sweepAngle) / 2f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val strokePx = strokeWidth.toPx()
                    val inset = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val arcRadius = arcSize.width / 2f
                    val innerR = arcRadius - strokePx * 0.95f
                    val majorLen = 4.dp.toPx()
                    val minorLen = 2.2.dp.toPx()
                    val majorStroke = 1.2.dp.toPx()
                    val minorStroke = 0.8.dp.toPx()
                    val trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val haloStroke = Stroke(width = strokePx + 5.dp.toPx(), cap = StrokeCap.Round)
                    val tipRadius = strokePx * 0.28f

                    val tickCount = 24
                    val ticks = Array(tickCount + 1) { i ->
                        val frac = i.toFloat() / tickCount
                        val deg = startAngle + sweepAngle * frac
                        val rad = deg * (PI / 180.0)
                        val cosR = cos(rad).toFloat()
                        val sinR = sin(rad).toFloat()
                        val isMajor = i % 6 == 0
                        val tickLen = if (isMajor) majorLen else minorLen
                        ArcTickPoint(
                            frac = frac,
                            isMajor = isMajor,
                            start = Offset(cx + innerR * cosR, cy + innerR * sinR),
                            end = Offset(cx + (innerR - tickLen) * cosR, cy + (innerR - tickLen) * sinR)
                        )
                    }

                    val sweepBrush = Brush.linearGradient(
                        colors = listOf(accentColor, accentEndColor),
                        start = Offset(0f, this.size.height),
                        end = Offset(this.size.width, 0f)
                    )
                    val activeMajorColor = accentColor.copy(alpha = 0.55f)
                    val activeMinorColor = accentColor.copy(alpha = 0.25f)
                    val inactiveMajorColor = ObsidianHairline.copy(alpha = 0.8f)
                    val inactiveMinorColor = ObsidianHairline.copy(alpha = 0.45f)
                    val haloColor = accentColor.copy(alpha = 0.20f)
                    val tipColor = Color.White.copy(alpha = 0.85f)

                    onDrawBehind {
                        val p = animatedProgressState.value
                        drawArc(
                            color = trackColor,
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = trackStroke
                        )

                        for (t in ticks) {
                            val active = t.frac <= p && p > 0.01f
                            drawLine(
                                color = if (active) {
                                    if (t.isMajor) activeMajorColor else activeMinorColor
                                } else {
                                    if (t.isMajor) inactiveMajorColor else inactiveMinorColor
                                },
                                start = t.start,
                                end = t.end,
                                strokeWidth = if (t.isMajor) majorStroke else minorStroke,
                                cap = StrokeCap.Round
                            )
                        }

                        if (p > 0.005f) {
                            val activeSweep = sweepAngle * p
                            drawArc(
                                color = haloColor,
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = haloStroke
                            )
                            drawArc(
                                brush = sweepBrush,
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = trackStroke
                            )
                            val tipRad = (startAngle + activeSweep) * (PI / 180.0)
                            drawCircle(
                                color = tipColor,
                                radius = tipRadius,
                                center = Offset(
                                    cx + (arcRadius * cos(tipRad)).toFloat(),
                                    cy + (arcRadius * sin(tipRad)).toFloat()
                                )
                            )
                        }
                    }
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
            content = centerContent
        )
    }
}

/**
 * Single-node zero-allocation metallic linear gauge.
 * Defaults to instant draw ([animate] = false) so fast-scrolling lists never spawn per-row animations.
 */
@Composable
fun ObsidianLinearGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    fillBrush: Brush = GoldProgressBrush,
    trackColor: Color = ObsidianBase,
    animate: Boolean = false
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedState = if (animate) {
        animateFloatAsState(
            targetValue = clamped,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            label = "linearGauge"
        )
    } else null

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val r = size.height / 2f
                val corner = CornerRadius(r, r)
                val borderStroke = Stroke(width = 0.5.dp.toPx())
                onDrawBehind {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = corner
                    )
                    val p = animatedState?.value ?: clamped
                    if (p > 0.005f) {
                        val fillW = (size.width * p).coerceAtLeast(size.height)
                        drawRoundRect(
                            brush = fillBrush,
                            size = Size(fillW.coerceAtMost(size.width), size.height),
                            cornerRadius = corner
                        )
                    }
                    drawRoundRect(
                        color = ObsidianHairlineSoft,
                        cornerRadius = corner,
                        style = borderStroke
                    )
                }
            }
    )
}

/**
 * Animated Delete Mode banner replacing floating bottom-left trash boxes.
 */
@Composable
fun ObsidianDeleteModeBanner(
    visible: Boolean,
    message: String = "Delete mode active — tap red icons to remove items",
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .clip(Shape14)
                .background(StatusCrimsonBg)
                .border(BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.55f)), Shape14)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = StatusCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkPrimary
                )
            }
            Text(
                text = "DONE",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = StatusCrimson,
                modifier = Modifier
                    .clip(Shape8)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Refined empty state card with circular gold medallion.
 */
@Composable
fun ObsidianEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    ObsidianSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(GoldAura)
                    .border(GoldAccentBorder, CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GoldLuminous,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                GoldPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    height = 44.dp
                )
            }
        }
    }
}

/**
 * Unified Obsidian Atelier Modal Dialog Shell.
 */
@Composable
fun ObsidianDialogShell(
    onDismiss: () -> Unit,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 22.dp,
    spacing: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = cachedRoundedShape(cornerRadius)
        Box(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(ObsidianHeroSurfaceBrush)
                .border(FeaturedGoldBorder, shape)
                .padding(contentPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content
            )
        }
    }
}
