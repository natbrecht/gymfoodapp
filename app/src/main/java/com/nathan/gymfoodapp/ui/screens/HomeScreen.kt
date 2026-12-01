package com.nathan.gymfoodapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathan.gymfoodapp.BuildConfig
import com.nathan.gymfoodapp.data.model.*
import com.nathan.gymfoodapp.ui.components.*
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.formatWeightInput
import com.nathan.gymfoodapp.ui.util.shortDateLabel
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val StatusGoldDimBg = Color(0xFF2B2200)
private val StatusEmeraldDimBg = Color(0xFF09281D)

internal fun widgetIconFor(widgetType: HomeWidgetType): ImageVector = when (widgetType) {
    HomeWidgetType.DAILY_GLANCE -> Icons.Rounded.Bolt
    HomeWidgetType.WEEKLY_CONSISTENCY -> Icons.Rounded.LocalFireDepartment
    HomeWidgetType.SUPPLEMENTS -> Icons.Rounded.Medication
    HomeWidgetType.CHARTS_SHORTCUT -> Icons.AutoMirrored.Rounded.ShowChart
    HomeWidgetType.BODYWEIGHT_LOGGER -> Icons.Rounded.MonitorWeight
    HomeWidgetType.MUSCLE_RECOVERY -> Icons.Rounded.FavoriteBorder
    HomeWidgetType.PR_HUNTER -> Icons.Rounded.EmojiEvents
    HomeWidgetType.VOLUME_PULSE -> Icons.Rounded.FitnessCenter
}

private fun formatGrouped(value: Long): String = formatIntFast(value)

internal fun moveWidgetInOrder(
    orderedWidgets: List<HomeWidgetType>,
    fromIndex: Int,
    toIndex: Int,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit
) {
    if (fromIndex in orderedWidgets.indices && toIndex in orderedWidgets.indices) {
        val mutable = orderedWidgets.toMutableList()
        val tmp = mutable[toIndex]
        mutable[toIndex] = mutable[fromIndex]
        mutable[fromIndex] = tmp
        onUpdateSettings { it.copy(homeWidgetOrder = mutable) }
    }
}

internal fun toggleWidgetEnabled(
    widgetType: HomeWidgetType,
    checked: Boolean,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit
) {
    onUpdateSettings { s ->
        val updated = if (checked) s.enabledHomeWidgets + widgetType else s.enabledHomeWidgets - widgetType
        s.copy(enabledHomeWidgets = updated)
    }
}

@Composable
internal fun WidgetReorderControlBar(
    widgetType: HomeWidgetType,
    isEnabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    compact: Boolean = true
) {
    val shape = RoundedCornerShape(if (compact) 14.dp else 18.dp)
    val borderStroke = if (isEnabled) {
        BorderStroke(0.95.dp, GoldChampagneRimBrush)
    } else {
        BorderStroke(0.85.dp, ObsidianHairline)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isEnabled) GoldAura else ObsidianSurface)
            .border(borderStroke, shape)
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 8.dp else 11.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 30.dp else 36.dp)
                    .clip(CircleShape)
                    .background(if (isEnabled) GoldAuraBright else ObsidianBase)
                    .border(
                        BorderStroke(0.8.dp, if (isEnabled) GoldLuminous.copy(alpha = 0.5f) else ObsidianHairline),
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = widgetIconFor(widgetType),
                    contentDescription = null,
                    tint = if (isEnabled) GoldLuminous else InkMuted,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
            }
            Column {
                Text(
                    text = widgetType.title,
                    fontFamily = OutfitFontFamily,
                    fontSize = if (compact) 12.5.sp else 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isEnabled) (if (compact) InkGold else InkPrimary) else InkSecondary,
                    maxLines = if (compact) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (compact) {
                        if (isEnabled) "Visible on Home" else "Hidden"
                    } else {
                        widgetType.description
                    },
                    fontFamily = OutfitFontFamily,
                    fontSize = if (compact) 10.5.sp else 11.5.sp,
                    color = InkMuted
                )
            }
        }

        val btnSize = if (compact) 30.dp else 32.dp
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.size(btnSize)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Move Up",
                    tint = if (canMoveUp) GoldLuminous else InkMuted
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.size(btnSize)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Move Down",
                    tint = if (canMoveDown) GoldLuminous else InkMuted
                )
            }
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggleEnabled,
                colors = goldSwitchColors()
            )
        }
    }
}

private data class GymDayBannerState(
    val title: String,
    val subtitle: String,
    val accent: Color,
    val badgeBg: Color,
    val icon: ImageVector,
    val ctaLabel: String
)

@Composable
fun HomeScreen(
    settings: SettingsData,
    workouts: List<WorkoutSession> = emptyList(),
    nutritionDays: List<NutritionDayLog> = emptyList(),
    todayNutrition: NutritionDayLog? = null,
    bodyweightLogs: List<BodyweightEntry> = emptyList(),
    todaySupplementCounts: Map<String, Int> = emptyMap(),
    yesterdaySupplementCounts: Map<String, Int> = emptyMap(),
    onSupplementAdjust: (Supplement, Int) -> Unit = { _, _ -> },
    onYesterdaySupplementAdjust: (Supplement, Int) -> Unit = { _, _ -> },
    onLogBodyweight: (String, Double) -> Unit = { _, _ -> },
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit = {},
    onNavigateWorkout: () -> Unit,
    onStartWorkoutNow: () -> Unit = onNavigateWorkout,
    onNavigateNutrition: () -> Unit,
    onNavigateAnalytics: () -> Unit = {},
    onNavigateSettings: () -> Unit,
    haptics: HapticsHelper? = null,
    modifier: Modifier = Modifier
) {
    val nowTime = remember { LocalTime.now() }
    val greetingPrefix = remember(nowTime.hour) {
        when (nowTime.hour) {
            in 5..11 -> "Good Morning"
            in 12..17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }
    val dayShortHeader = remember(today) {
        "${today.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH).uppercase()} ${shortDateLabel(today).uppercase()}"
    }
    val currentWeekDay = today.dayOfWeek.toWeekDay()
    val isGymDay = settings.workoutDays.contains(currentWeekDay)
    val scheduledTime = settings.workoutTimes[currentWeekDay.name]

    val allWorkoutDays = remember(workouts) { workouts.groupByDay() }
    val activeWorkoutDays = remember(allWorkoutDays, settings.trackingStartDateIso, settings.excludedSessionDates) {
        allWorkoutDays.filter { settings.doesWorkoutSessionCount(it.dateIso) }
    }
    val parsedWorkoutDays = remember(activeWorkoutDays) {
        activeWorkoutDays.mapNotNull { day ->
            runCatching { LocalDate.parse(day.dateIso) }.getOrNull()?.let { day to it }
        }
    }
    val activeNutritionDays = remember(nutritionDays, settings.trackingStartDateIso) {
        nutritionDays.filter { settings.isDateWithinTrackingWindow(it.dateIso) }
    }
    val todayWorkoutDay = remember(allWorkoutDays, todayIso) {
        allWorkoutDays.find { it.dateIso == todayIso && it.exercises.isNotEmpty() }
    }

    val gymState = run {
        if (todayWorkoutDay != null) {
            GymDayBannerState(
                title = "Session Complete",
                subtitle = "${formatGrouped(todayWorkoutDay.totalVolume)} kg moved · ${todayWorkoutDay.totalSets} sets",
                accent = StatusEmerald,
                badgeBg = StatusEmeraldBg,
                icon = Icons.Rounded.CheckCircle,
                ctaLabel = "VIEW"
            )
        } else if (isGymDay) {
            val start = scheduledTime?.let { TimeRange.parseStart(it) }
            val end = scheduledTime?.let { TimeRange.parseEnd(it) } ?: start?.plusHours(1)
            if (start != null && end != null) {
                val startStr = TimeRange.format(start)
                when {
                    nowTime.isBefore(start) -> {
                        val minsUntil = Duration.between(nowTime, start).toMinutes().coerceAtLeast(1)
                        val sub = if (minsUntil <= 180) "Starts in ${minsUntil}m · $startStr" else "Scheduled $scheduledTime"
                        GymDayBannerState(
                            title = "Training Day",
                            subtitle = sub,
                            accent = GoldLuminous,
                            badgeBg = GoldAuraBright,
                            icon = Icons.Rounded.Bolt,
                            ctaLabel = "START"
                        )
                    }
                    !nowTime.isAfter(end) -> GymDayBannerState(
                        title = "Session Window Live",
                        subtitle = scheduledTime,
                        accent = GoldLuminous,
                        badgeBg = GoldAuraBright,
                        icon = Icons.Rounded.LocalFireDepartment,
                        ctaLabel = "TRAIN"
                    )
                    else -> GymDayBannerState(
                        title = "Missed $startStr Slot",
                        subtitle = "Log a late session to keep your streak",
                        accent = StatusCrimson,
                        badgeBg = StatusCrimsonBg,
                        icon = Icons.Rounded.WarningAmber,
                        ctaLabel = "LOG"
                    )
                }
            } else {
                GymDayBannerState(
                    title = "Training Day",
                    subtitle = scheduledTime ?: "Ready when you are",
                    accent = GoldLuminous,
                    badgeBg = GoldAuraBright,
                    icon = Icons.Rounded.Bolt,
                    ctaLabel = "START"
                )
            }
        } else {
            GymDayBannerState(
                title = "Recovery Day",
                subtitle = "Rest & rebuild · tap for bonus session",
                accent = InkSecondary,
                badgeBg = ObsidianBase,
                icon = Icons.Rounded.Bedtime,
                ctaLabel = "TRAIN"
            )
        }
    }

    val consistency = remember(
        activeWorkoutDays,
        settings.workoutDays,
        settings.trackingStartDateIso,
        settings.ignoredGymDates,
        today
    ) {
        calculateGymConsistency(
            workoutDays = activeWorkoutDays,
            scheduledWeekDays = settings.workoutDays,
            allTime = false,
            trackingStartDateIso = settings.trackingStartDateIso,
            ignoredGymDates = settings.ignoredGymDates,
            today = today
        )
    }

    var isCustomizeMode by remember { mutableStateOf(false) }
    var isYesterdaySupplementsSelected by remember { mutableStateOf(false) }
    val orderedWidgets = remember(settings.homeWidgetOrder) { settings.effectiveWidgetOrder }
    val enabledWidgets = settings.enabledHomeWidgets
    val visibleWidgets = remember(orderedWidgets, enabledWidgets, isCustomizeMode) {
        if (isCustomizeMode) orderedWidgets else orderedWidgets.filter { it in enabledWidgets }
    }
    val totalLifetimeVolume = remember(activeWorkoutDays) {
        activeWorkoutDays.sumOf { it.totalVolume }
    }

    ObsidianBackdrop(
        modifier = modifier.statusBarsPadding(),
        glowIntensity = 1.15f
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(
                top = 14.dp,
                bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Editorial Asymmetric Header
            item(key = "home_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greetingPrefix  ·  $dayShortHeader".uppercase(),
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp,
                            color = InkGold
                        )
                        Text(
                            text = settings.userName,
                            fontFamily = OutfitFontFamily,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.9).sp,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    ObsidianIconCircle(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Customize Home Widgets",
                        active = isCustomizeMode,
                        onClick = { isCustomizeMode = !isCustomizeMode },
                        haptics = haptics
                    )
                }
            }

            // Customize Home Banner
            if (isCustomizeMode) {
                item(key = "customize_banner", contentType = "banner") {
                    ObsidianSurfaceCard(
                        featured = true,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                ObsidianEyebrow(text = "Customize Dashboard", icon = Icons.Rounded.Tune)
                                Text(
                                    text = "Reorder cards with arrows or toggle opt-in widgets.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = InkSecondary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            GoldPrimaryButton(
                                text = "DONE",
                                onClick = { isCustomizeMode = false },
                                height = 36.dp,
                                cornerRadius = 10.dp,
                                fontSize = 11.5.sp,
                                haptics = haptics
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = visibleWidgets,
                key = { _, widgetType -> widgetType.name },
                contentType = { _, widgetType -> widgetType }
            ) { index, widgetType ->
                val isEnabled = widgetType in enabledWidgets
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCustomizeMode) {
                        WidgetReorderControlBar(
                            widgetType = widgetType,
                            isEnabled = isEnabled,
                            canMoveUp = index > 0,
                            canMoveDown = index < orderedWidgets.lastIndex,
                            onMoveUp = {
                                haptics?.subtleClick()
                                moveWidgetInOrder(orderedWidgets, index, index - 1, onUpdateSettings)
                            },
                            onMoveDown = {
                                haptics?.subtleClick()
                                moveWidgetInOrder(orderedWidgets, index, index + 1, onUpdateSettings)
                            },
                            onToggleEnabled = { checked ->
                                haptics?.subtleClick()
                                toggleWidgetEnabled(widgetType, checked, onUpdateSettings)
                            },
                            compact = true
                        )
                    }

                    if (isEnabled) {
                        when (widgetType) {
                            HomeWidgetType.DAILY_GLANCE -> {
                                DailyCommandHeroCard(
                                    gymState = gymState,
                                    todayNutrition = todayNutrition,
                                    settings = settings,
                                    onGymClick = {
                                        haptics?.standardClick()
                                        if (todayWorkoutDay == null && isGymDay) onStartWorkoutNow() else onNavigateWorkout()
                                    },
                                    onNutritionClick = {
                                        haptics?.subtleClick()
                                        onNavigateNutrition()
                                    }
                                )
                            }

                            HomeWidgetType.WEEKLY_CONSISTENCY -> {
                                WeeklyConsistencyCard(
                                    workoutDays = activeWorkoutDays,
                                    nutritionDays = activeNutritionDays,
                                    settings = settings,
                                    consistency = consistency,
                                    today = today,
                                    onOpenAnalytics = {
                                        haptics?.subtleClick()
                                        onNavigateAnalytics()
                                    },
                                    haptics = haptics
                                )
                            }

                            HomeWidgetType.SUPPLEMENTS -> {
                                SupplementTracker(
                                    supplements = settings.supplements,
                                    counts = if (isYesterdaySupplementsSelected) yesterdaySupplementCounts else todaySupplementCounts,
                                    onAdjust = if (isYesterdaySupplementsSelected) onYesterdaySupplementAdjust else onSupplementAdjust,
                                    onSetup = onNavigateSettings,
                                    isYesterdaySelected = isYesterdaySupplementsSelected,
                                    onToggleYesterday = { isYesterdaySupplementsSelected = !isYesterdaySupplementsSelected },
                                    haptics = haptics,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            HomeWidgetType.CHARTS_SHORTCUT -> {
                                ChartsShortcutWidget(
                                    trainingDaysCount = activeWorkoutDays.size,
                                    totalLifetimeVolume = totalLifetimeVolume,
                                    onClick = {
                                        haptics?.standardClick()
                                        onNavigateAnalytics()
                                    }
                                )
                            }

                            HomeWidgetType.BODYWEIGHT_LOGGER -> {
                                MorningBodyweightCard(
                                    todayIso = todayIso,
                                    bodyweightLogs = bodyweightLogs,
                                    onLogWeight = { weight ->
                                        haptics?.successBuzz()
                                        onLogBodyweight(todayIso, weight)
                                    },
                                    onOpenChart = {
                                        haptics?.subtleClick()
                                        onNavigateAnalytics()
                                    },
                                    haptics = haptics
                                )
                            }

                            HomeWidgetType.MUSCLE_RECOVERY -> {
                                MuscleRecoveryWidget(
                                    parsedWorkoutDays = parsedWorkoutDays,
                                    today = today,
                                    onClick = {
                                        haptics?.subtleClick()
                                        onNavigateWorkout()
                                    }
                                )
                            }

                            HomeWidgetType.PR_HUNTER -> {
                                PrHunterWidget(
                                    workoutDays = activeWorkoutDays,
                                    onClick = {
                                        haptics?.subtleClick()
                                        onNavigateAnalytics()
                                    }
                                )
                            }

                            HomeWidgetType.VOLUME_PULSE -> {
                                VolumePulseWidget(
                                    parsedWorkoutDays = parsedWorkoutDays,
                                    today = today,
                                    onClick = {
                                        haptics?.subtleClick()
                                        onNavigateAnalytics()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "home_footer", contentType = "footer") {
                Text(
                    text = "IRON & FUEL  ·  v${BuildConfig.VERSION_NAME}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.6.sp,
                    color = InkMuted,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun DailyCommandHeroCard(
    gymState: GymDayBannerState,
    todayNutrition: NutritionDayLog?,
    settings: SettingsData,
    onGymClick: () -> Unit,
    onNutritionClick: () -> Unit
) {
    val todayKcal = todayNutrition?.totalCalories ?: 0
    val todayProt = todayNutrition?.totalProtein ?: 0
    val calGoal = settings.calorieGoal.coerceAtLeast(1)
    val calMax = settings.effectiveCalorieMax
    val protGoal = settings.proteinGoal.coerceAtLeast(1)

    val calProgress = (todayKcal.toFloat() / calGoal.toFloat()).coerceIn(0f, 1f)
    val protProgress = (todayProt.toFloat() / protGoal.toFloat()).coerceIn(0f, 1f)

    val isCalOver = todayKcal > calMax
    val isCalZone = settings.calorieGoal > 0 && todayKcal in settings.calorieGoal..calMax
    val isProtHit = settings.proteinGoal > 0 && todayProt >= settings.proteinGoal

    val calAccent = when {
        isCalOver -> StatusCrimson
        isCalZone -> StatusEmerald
        else -> GoldLuminous
    }
    val calEndAccent = when {
        isCalOver -> Color(0xFFFF8F8F)
        isCalZone -> Color(0xFF86EFAC)
        else -> ChampagneHighlight
    }

    val protAccent = if (isProtHit) StatusEmerald else GoldSatin
    val protEndAccent = if (isProtHit) Color(0xFF86EFAC) else ChampagneHighlight

    ObsidianSurfaceCard(
        featured = true,
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Section: Today's Training Command
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onGymClick)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(gymState.badgeBg)
                        .border(BorderStroke(1.dp, gymState.accent.copy(alpha = 0.55f)), CircleShape)
                ) {
                    Icon(
                        imageVector = gymState.icon,
                        contentDescription = null,
                        tint = gymState.accent,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TODAY'S TRAINING",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = InkMuted
                    )
                    Text(
                        text = gymState.title,
                        fontFamily = OutfitFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                    Text(
                        text = gymState.subtitle,
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.5.sp,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val pillShape = RoundedCornerShape(999.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(GoldMetallicFillBrush)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = gymState.ctaLabel,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = InkOnGold
                    )
                }
            }

            HorizontalDivider(
                color = ObsidianHairline,
                thickness = 0.85.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            // Bottom Section: Dual Chronograph Fuel Gauges
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNutritionClick)
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ObsidianEyebrow(text = "Daily Fuel Telemetry", icon = Icons.Rounded.Restaurant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Log Meal",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkGold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = InkGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Calories Dial
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        PrecisionArcGauge(
                            progress = calProgress,
                            size = 118.dp,
                            strokeWidth = 8.5.dp,
                            accentColor = calAccent,
                            accentEndColor = calEndAccent
                        ) {
                            Text(
                                text = "CALORIES",
                                fontFamily = OutfitFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                color = InkMuted
                            )
                            Text(
                                text = formatGrouped(todayKcal.toLong()),
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCalOver) StatusCrimson else InkPrimary,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                            Text(
                                text = "/ ${formatGrouped(settings.calorieGoal.toLong())}",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.5.sp,
                                    color = InkSecondary,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                        val calFooter = when {
                            isCalOver -> "+${todayKcal - calMax} over max"
                            isCalZone -> "Target zone"
                            else -> "${(settings.calorieGoal - todayKcal).coerceAtLeast(0)} kcal left"
                        }
                        Text(
                            text = calFooter,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    isCalOver -> StatusCrimson
                                    isCalZone -> StatusEmerald
                                    else -> InkSecondary
                                },
                                fontFeatureSettings = TABULAR_NUMS
                            ),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(0.85.dp)
                            .height(86.dp)
                            .background(ObsidianHairlineSoft)
                    )

                    // Protein Dial
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        PrecisionArcGauge(
                            progress = protProgress,
                            size = 118.dp,
                            strokeWidth = 8.5.dp,
                            accentColor = protAccent,
                            accentEndColor = protEndAccent
                        ) {
                            Text(
                                text = "PROTEIN",
                                fontFamily = OutfitFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                color = InkMuted
                            )
                            Text(
                                text = "${todayProt}g",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isProtHit) StatusEmerald else InkGold,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                            Text(
                                text = "/ ${settings.proteinGoal}g",
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.5.sp,
                                    color = InkSecondary,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                        val protFooter = if (isProtHit) {
                            "Goal hit (+${todayProt - settings.proteinGoal}g)"
                        } else {
                            "${(settings.proteinGoal - todayProt).coerceAtLeast(0)}g remaining"
                        }
                        Text(
                            text = protFooter,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isProtHit) StatusEmerald else InkGold,
                                fontFeatureSettings = TABULAR_NUMS
                            ),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private enum class ConsistencyTab(val label: String) {
    ALL("All"),
    GYM("Gym"),
    PROTEIN("Prot"),
    CALORIES("Kcal")
}

@Composable
private fun WeeklyConsistencyCard(
    workoutDays: List<WorkoutDay>,
    nutritionDays: List<NutritionDayLog>,
    settings: SettingsData,
    consistency: GymConsistencySummary,
    today: LocalDate,
    onOpenAnalytics: () -> Unit,
    haptics: HapticsHelper?
) {
    var selectedTab by remember { mutableStateOf(ConsistencyTab.ALL) }
    val mondayOfThisWeek = remember(today) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val loggedDateSet = remember(workoutDays) {
        workoutDays.filter { it.exercises.isNotEmpty() }.map { it.dateIso }.toSet()
    }
    val nutritionByDate = remember(nutritionDays) {
        nutritionDays.associateBy { it.dateIso }
    }

    val effectiveCalMax = settings.effectiveCalorieMax
    val weekDates = remember(mondayOfThisWeek) {
        (0..6).map { mondayOfThisWeek.plusDays(it.toLong()) }
    }
    val proteinHitThisWeek = remember(weekDates, nutritionByDate, settings.proteinGoal) {
        weekDates.count { d ->
            val log = nutritionByDate[d.toString()]
            log != null && settings.proteinGoal > 0 && log.totalProtein >= settings.proteinGoal
        }
    }
    val calorieHitThisWeek = remember(weekDates, nutritionByDate, settings.calorieGoal, effectiveCalMax) {
        weekDates.count { d ->
            val log = nutritionByDate[d.toString()]
            log != null && settings.calorieGoal > 0 && log.totalCalories in settings.calorieGoal..effectiveCalMax
        }
    }

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onOpenAnalytics
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(
                    text = "Consistency",
                    icon = Icons.Rounded.LocalFireDepartment,
                    modifier = Modifier.weight(1f)
                )

                ObsidianSegmentedBar(
                    items = ConsistencyTab.entries,
                    selected = selectedTab,
                    labelOf = { it.label },
                    onSelect = { selectedTab = it },
                    compact = true,
                    haptics = haptics,
                    modifier = Modifier.width(178.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConsistencyMiniChip(
                    icon = Icons.Rounded.LocalFireDepartment,
                    label = "Streak ${consistency.currentStreak}",
                    accent = if (consistency.missedScheduled == 0) StatusEmerald else InkGold,
                    modifier = Modifier.weight(1f)
                )
                ConsistencyMiniChip(
                    icon = Icons.Rounded.EggAlt,
                    label = "Prot $proteinHitThisWeek/7",
                    accent = InkGold,
                    modifier = Modifier.weight(1f)
                )
                ConsistencyMiniChip(
                    icon = Icons.Rounded.Whatshot,
                    label = "Kcal $calorieHitThisWeek/7",
                    accent = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (selectedTab == ConsistencyTab.ALL) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.padding(top = 22.dp, end = 4.dp)
                    ) {
                        listOf("Gym" to InkSecondary, "Prot" to InkGold, "Kcal" to InkSecondary).forEach { (lbl, col) ->
                            Box(modifier = Modifier.height(26.dp), contentAlignment = Alignment.CenterStart) {
                                Text(lbl, fontFamily = OutfitFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = col)
                            }
                        }
                    }
                }

                weekDates.forEach { d ->
                    val dIso = d.toString()
                    val weekDay = d.dayOfWeek.toWeekDay()
                    val isToday = d == today
                    val isPast = d.isBefore(today)
                    val isBeforeStart = !settings.isDateWithinTrackingWindow(dIso)

                    val isScheduled = settings.workoutDays.contains(weekDay)
                    val isGymLogged = dIso in loggedDateSet && !isBeforeStart
                    val isExcused = dIso in settings.ignoredGymDates || isBeforeStart
                    val showGymCircle = isScheduled || isGymLogged

                    val (gymBg, gymBorder, gymIcon) = when {
                        isGymLogged -> Triple(StatusEmeraldBg, StatusEmerald, Icons.Rounded.Check)
                        isScheduled && isPast && isExcused -> Triple(StatusStoneBg, StatusStoneBorder, Icons.Rounded.Remove)
                        isScheduled && isPast -> Triple(StatusCrimsonBg, StatusCrimson, Icons.Rounded.Close)
                        else -> Triple(StatusStoneBg, StatusStoneBorder, null)
                    }
                    val gymIconTint = if (gymIcon == Icons.Rounded.Close) StatusCrimson else if (isGymLogged) StatusEmerald else InkSecondary

                    val nutLog = if (isBeforeStart) null else nutritionByDate[dIso]
                    val protVal = nutLog?.totalProtein ?: 0
                    val protRatio = if (settings.proteinGoal > 0) protVal.toFloat() / settings.proteinGoal.toFloat() else 0f
                    val (protBg, protBorder) = scaleObsidianGoldEmerald(protRatio)
                    val protIcon = if (protRatio >= 1f) Icons.Rounded.Check else null

                    val kcalVal = nutLog?.totalCalories ?: 0
                    val kcalRatio = if (settings.calorieGoal > 0) kcalVal.toFloat() / settings.calorieGoal.toFloat() else 0f
                    val isKcalOvershot = settings.calorieGoal > 0 && kcalVal > effectiveCalMax
                    val isKcalGoalHit = settings.calorieGoal > 0 && kcalVal in settings.calorieGoal..effectiveCalMax
                    val (kcalBg, kcalBorder, kcalIcon) = when {
                        isKcalOvershot -> Triple(StatusCrimsonBg, StatusCrimson, Icons.Rounded.North)
                        isKcalGoalHit -> Triple(StatusEmeraldBg, StatusEmerald, Icons.Rounded.Check)
                        else -> scaleObsidianToEmerald(kcalRatio).let { (bg, border) -> Triple(bg, border, null) }
                    }
                    val kcalIconTint = if (isKcalOvershot) StatusCrimson else StatusEmerald

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = if (isToday) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(GoldAura.copy(alpha = 0.55f))
                                .border(BorderStroke(0.75.dp, GoldLuminous.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        } else {
                            Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        }
                    ) {
                        Text(
                            text = weekDay.shortLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) InkGold else InkSecondary
                        )

                        when (selectedTab) {
                            ConsistencyTab.ALL -> {
                                if (showGymCircle) {
                                    StatusNode(gymBg, gymBorder, gymIcon, iconTint = gymIconTint)
                                } else {
                                    Spacer(modifier = Modifier.size(26.dp))
                                }
                                StatusNode(protBg, protBorder, protIcon, iconTint = StatusEmerald)
                                StatusNode(kcalBg, kcalBorder, kcalIcon, iconTint = kcalIconTint)
                            }
                            ConsistencyTab.GYM -> {
                                if (showGymCircle) {
                                    StatusNode(gymBg, gymBorder, gymIcon, iconTint = gymIconTint, focused = true)
                                    Text(
                                        text = if (isGymLogged) "Done" else if (isPast && !isExcused) "Missed" else "Gym",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 9.5.sp,
                                        color = if (isPast && !isGymLogged && !isExcused) StatusCrimson else InkMuted
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(34.dp))
                                    Text(text = "", fontFamily = OutfitFontFamily, fontSize = 9.5.sp)
                                }
                            }
                            ConsistencyTab.PROTEIN -> {
                                StatusNode(protBg, protBorder, protIcon, iconTint = StatusEmerald, focused = true)
                                Text(
                                    text = if (protVal > 0) "${protVal}g" else "—",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 9.5.sp,
                                        color = if (protRatio >= 1f) StatusEmerald else InkMuted,
                                        fontFeatureSettings = TABULAR_NUMS
                                    )
                                )
                            }
                            ConsistencyTab.CALORIES -> {
                                StatusNode(kcalBg, kcalBorder, kcalIcon, iconTint = kcalIconTint, focused = true)
                                Text(
                                    text = if (kcalVal > 0) "$kcalVal" else "—",
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 9.5.sp,
                                        color = when {
                                            isKcalOvershot -> StatusCrimson
                                            isKcalGoalHit -> StatusEmerald
                                            else -> InkMuted
                                        },
                                        fontFeatureSettings = TABULAR_NUMS
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsistencyMiniChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(ObsidianBase)
            .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), shape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                fontFeatureSettings = TABULAR_NUMS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun scaleObsidianGoldEmerald(ratio: Float): Pair<Color, Color> {
    val r = ratio.coerceIn(0f, 1f)
    return when {
        r <= 0f -> StatusStoneBg to StatusStoneBorder
        r >= 1f -> StatusEmeraldBg to StatusEmerald
        r < 0.5f -> {
            val t = r / 0.5f
            lerp(StatusStoneBg, StatusGoldDimBg, t) to lerp(StatusStoneBorder, GoldLuminous, t)
        }
        else -> {
            val t = (r - 0.5f) / 0.5f
            lerp(StatusGoldDimBg, StatusEmeraldDimBg, t) to lerp(GoldLuminous, StatusEmerald, t)
        }
    }
}

private fun scaleObsidianToEmerald(ratio: Float): Pair<Color, Color> {
    val r = ratio.coerceIn(0f, 1f)
    return when {
        r <= 0f -> StatusStoneBg to StatusStoneBorder
        r >= 1f -> StatusEmeraldBg to StatusEmerald
        else -> lerp(StatusStoneBg, StatusEmeraldDimBg, r) to lerp(StatusStoneBorder, StatusEmerald, r)
    }
}

@Composable
private fun StatusNode(
    bg: Color,
    border: Color,
    icon: ImageVector?,
    iconTint: Color = InkPrimary,
    focused: Boolean = false
) {
    val size = if (focused) 34.dp else 26.dp
    val iconSize = if (focused) 17.dp else 13.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.2.dp, border, CircleShape)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun ChartsShortcutWidget(
    trainingDaysCount: Int,
    totalLifetimeVolume: Long,
    onClick: () -> Unit
) {
    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ObsidianEyebrow(text = "Performance Vault", icon = Icons.AutoMirrored.Rounded.ShowChart)
                Text(
                    text = "${formatGrouped(totalLifetimeVolume)} kg lifetime iron",
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        fontFeatureSettings = TABULAR_NUMS
                    )
                )
                Text(
                    text = "$trainingDaysCount counted sessions · Charts, PRs & Trophies",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = InkSecondary
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(GoldAuraBright)
                    .border(BorderStroke(0.9.dp, GoldChampagneRimBrush), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open Analytics",
                    tint = GoldLuminous,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MorningBodyweightCard(
    todayIso: String,
    bodyweightLogs: List<BodyweightEntry>,
    onLogWeight: (Double) -> Unit,
    onOpenChart: () -> Unit,
    haptics: HapticsHelper?
) {
    val todayEntry = remember(bodyweightLogs, todayIso) {
        bodyweightLogs.find { it.dateIso == todayIso }
    }
    val latestEntry = remember(bodyweightLogs) {
        bodyweightLogs.firstOrNull()
    }
    val baseWeight = todayEntry?.weightKg ?: latestEntry?.weightKg ?: 80.0

    var draftWeight by remember(todayEntry, latestEntry) {
        mutableDoubleStateOf(baseWeight)
    }
    var showCustomInputDialog by remember { mutableStateOf(false) }

    val sevenDayDelta = remember(bodyweightLogs, draftWeight) {
        if (bodyweightLogs.size >= 2) {
            bodyweightLogs.drop(1).take(7).lastOrNull()?.let { draftWeight - it.weightKg }
        } else null
    }
    val isSaved = todayEntry?.weightKg == draftWeight

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(text = "Morning Bodyweight", icon = Icons.Rounded.MonitorWeight)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (sevenDayDelta != null) {
                        val sign = if (sevenDayDelta >= 0) "+" else ""
                        val formatted = (sevenDayDelta * 10.0).roundToInt() / 10.0
                        ObsidianPillBadge(
                            text = "7d $sign$formatted kg",
                            contentColor = InkGold,
                            onClick = onOpenChart
                        )
                    }
                    if (todayEntry != null) {
                        ObsidianPillBadge(
                            text = "Logged",
                            icon = Icons.Rounded.Check,
                            containerColor = StatusEmeraldBg,
                            borderColor = StatusEmerald.copy(alpha = 0.55f),
                            contentColor = StatusEmerald
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics?.subtleClick()
                            showCustomInputDialog = true
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format(Locale.ENGLISH, "%.1f", draftWeight),
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkGold,
                            fontFeatureSettings = TABULAR_NUMS
                        )
                    )
                    Text(
                        text = " kg",
                        fontFamily = OutfitFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkSecondary,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                if (isSaved) {
                    ObsidianSecondaryButton(
                        text = "SAVED",
                        icon = Icons.Rounded.Check,
                        goldAccent = true,
                        onClick = { onLogWeight(draftWeight) },
                        height = 40.dp,
                        cornerRadius = 12.dp,
                        fontSize = 12.sp,
                        haptics = haptics
                    )
                } else {
                    GoldPrimaryButton(
                        text = "SAVE",
                        icon = Icons.Rounded.Check,
                        onClick = { onLogWeight(draftWeight) },
                        height = 40.dp,
                        cornerRadius = 12.dp,
                        fontSize = 12.sp,
                        haptics = haptics
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-0.5 to "-0.5", -0.1 to "-0.1", +0.1 to "+0.1", +0.5 to "+0.5").forEach { (delta, label) ->
                    WeightStepPill(
                        label = label,
                        positive = delta > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        haptics?.subtleClick()
                        draftWeight = (((draftWeight + delta) * 10.0).roundToInt() / 10.0).coerceIn(20.0, 400.0)
                    }
                }
            }
        }
    }

    if (showCustomInputDialog) {
        var textVal by remember { mutableStateOf(draftWeight.toString()) }
        ObsidianDialogShell(onDismiss = { showCustomInputDialog = false }) {
            ObsidianEyebrow(text = "Morning Bodyweight", icon = Icons.Rounded.MonitorWeight)
            Text(
                text = "Enter Exact Weight",
                fontFamily = OutfitFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
            OutlinedTextField(
                value = textVal,
                onValueChange = { textVal = it },
                label = { Text("Weight (kg)", fontFamily = OutfitFontFamily) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = goldTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CapsuleButton(
                    text = "CANCEL",
                    onClick = { showCustomInputDialog = false },
                    isPrimary = false,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
                CapsuleButton(
                    text = "SAVE",
                    onClick = {
                        val parsed = textVal.replace(',', '.').toDoubleOrNull()
                        if (parsed != null && parsed > 20.0 && parsed < 400.0) {
                            draftWeight = ((parsed * 10.0).roundToInt() / 10.0)
                            onLogWeight(draftWeight)
                        }
                        showCustomInputDialog = false
                    },
                    isPrimary = true,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WeightStepPill(
    label: String,
    positive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(if (positive) GoldAura else ObsidianBase)
            .border(
                BorderStroke(0.85.dp, if (positive) GoldLuminous.copy(alpha = 0.4f) else ObsidianHairline),
                shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (positive) InkGold else InkSecondary,
                fontFeatureSettings = TABULAR_NUMS
            )
        )
    }
}

@Composable
private fun MuscleRecoveryWidget(
    parsedWorkoutDays: List<Pair<WorkoutDay, LocalDate>>,
    today: LocalDate,
    onClick: () -> Unit
) {
    val freshnessList = remember(parsedWorkoutDays, today) {
        val lastTrainedMap = LinkedHashMap<String, LocalDate>()
        parsedWorkoutDays.sortedByDescending { it.first.dateIso }.forEach { (day, d) ->
            day.exercises.forEach { ex ->
                val key = ex.exerciseName.trim()
                if (lastTrainedMap.keys.none { it.equals(key, ignoreCase = true) }) {
                    lastTrainedMap[key] = d
                }
            }
        }
        lastTrainedMap.entries.map { (name, lastDate) ->
            name to ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0L)
        }.sortedBy { it.second }.take(6)
    }

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ObsidianEyebrow(text = "Muscle Readiness", icon = Icons.Rounded.FavoriteBorder)
                Text(
                    text = "Days since trained",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = InkMuted
                )
            }

            if (freshnessList.isEmpty()) {
                Text(
                    text = "Log a workout to track recovery intervals.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = InkSecondary
                )
            } else {
                freshnessList.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { (name, daysAgo) ->
                            val (statusText, statusColor) = when {
                                daysAgo == 0L -> "Today" to StatusCrimson
                                daysAgo == 1L -> "1d · Rest" to StatusAmber
                                daysAgo <= 3L -> "${daysAgo}d · Fresh" to StatusEmerald
                                else -> "${daysAgo}d · Prime" to InkGold
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBase)
                                    .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = name,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        fontFeatureSettings = TABULAR_NUMS
                                    )
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrHunterWidget(
    workoutDays: List<WorkoutDay>,
    onClick: () -> Unit
) {
    val targets = remember(workoutDays) {
        data class Key(val name: String, val equip: String)
        val bestMap = LinkedHashMap<Key, LoggedExercise>()
        workoutDays.forEach { day ->
            day.exercises.forEach { ex ->
                if (ex.sets.isEmpty() || ex.maxWeightKg <= 0.0) return@forEach
                val key = Key(ex.exerciseName, ex.equipment)
                val existing = bestMap[key]
                if (existing == null || ex.estimated1RM > existing.estimated1RM) {
                    bestMap[key] = ex
                }
            }
        }
        bestMap.entries.take(3).map { (key, bestEx) ->
            val currentBest1RM = bestEx.estimated1RM
            val workingWeight = bestEx.maxWeightKg
            val neededEffective = ceil(((currentBest1RM / workingWeight) - 1.0) * 30.0 + 0.05).toInt()
            val targetRepsAtRir1 = (neededEffective - 1).coerceAtLeast(1)
            val wStr = formatWeightInput(workingWeight)
            Triple(
                "${key.name} · ${key.equip}",
                "PR 1RM: ${(currentBest1RM * 10).roundToInt() / 10.0} kg",
                "${wStr}kg × $targetRepsAtRir1 (RIR 1)"
            )
        }
    }

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ObsidianEyebrow(text = "Next Session PR Targets", icon = Icons.Rounded.EmojiEvents)

            if (targets.isEmpty()) {
                Text(
                    text = "Log weighted sets to unlock personalized PR targets.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = InkSecondary
                )
            } else {
                targets.forEach { (title, currentPr, targetText) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(ObsidianBase)
                            .border(BorderStroke(0.75.dp, ObsidianHairlineSoft), RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = OutfitFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentPr,
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = InkMuted,
                                    fontFeatureSettings = TABULAR_NUMS
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ObsidianPillBadge(
                            text = targetText,
                            icon = Icons.Rounded.EmojiEvents,
                            containerColor = GoldAura,
                            borderColor = GoldLuminous.copy(alpha = 0.5f),
                            contentColor = InkGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumePulseWidget(
    parsedWorkoutDays: List<Pair<WorkoutDay, LocalDate>>,
    today: LocalDate,
    onClick: () -> Unit
) {
    val (thisWeekVol, prevWeekVol, thisWeekSets) = remember(parsedWorkoutDays, today) {
        val startThis7 = today.minusDays(6)
        val startPrev7 = today.minusDays(13)
        var curVol = 0L
        var oldVol = 0L
        var curSets = 0
        parsedWorkoutDays.forEach { (day, d) ->
            if (!d.isBefore(startThis7) && !d.isAfter(today)) {
                curVol += day.totalVolume
                curSets += day.totalSets
            } else if (!d.isBefore(startPrev7) && d.isBefore(startThis7)) {
                oldVol += day.totalVolume
            }
        }
        Triple(curVol, oldVol, curSets)
    }

    val diff = thisWeekVol - prevWeekVol
    val sign = if (diff >= 0) "+" else ""
    val maxRef = maxOf(thisWeekVol, prevWeekVol, 1L).toFloat()

    ObsidianSurfaceCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    ObsidianEyebrow(text = "7-Day Tonnage Pulse", icon = Icons.Rounded.FitnessCenter)
                    Text(
                        text = "${formatGrouped(thisWeekVol)} kg",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    ObsidianPillBadge(
                        text = "$sign${formatGrouped(diff)} kg",
                        containerColor = if (diff >= 0) StatusEmeraldBg else ObsidianBase,
                        borderColor = if (diff >= 0) StatusEmerald.copy(alpha = 0.5f) else ObsidianHairline,
                        contentColor = if (diff >= 0) StatusEmerald else InkSecondary
                    )
                    Text(
                        text = "$thisWeekSets sets · prior ${formatGrouped(prevWeekVol)} kg",
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.5.sp,
                            color = InkMuted,
                            fontFeatureSettings = TABULAR_NUMS
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ObsidianLinearGauge(
                    progress = (thisWeekVol / maxRef).coerceIn(0f, 1f),
                    height = 6.dp,
                    fillBrush = GoldProgressBrush
                )
                ObsidianLinearGauge(
                    progress = (prevWeekVol / maxRef).coerceIn(0f, 1f),
                    height = 4.dp,
                    fillBrush = Brush.horizontalGradient(listOf(ObsidianHairline, InkMuted))
                )
            }
        }
    }
}
