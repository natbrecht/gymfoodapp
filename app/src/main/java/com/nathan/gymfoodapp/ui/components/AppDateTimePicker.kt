package com.nathan.gymfoodapp.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nathan.gymfoodapp.ui.haptics.HapticsHelper
import com.nathan.gymfoodapp.ui.theme.*
import com.nathan.gymfoodapp.ui.util.shortDateLabel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun obsidianTimePickerColors() = TimePickerDefaults.colors(
    clockDialColor = ObsidianBase,
    clockDialSelectedContentColor = InkOnGold,
    clockDialUnselectedContentColor = InkPrimary,
    selectorColor = GoldLuminous,
    containerColor = ObsidianSurface,
    periodSelectorBorderColor = GoldLuminous,
    periodSelectorSelectedContainerColor = GoldLuminous,
    periodSelectorUnselectedContainerColor = ObsidianBase,
    periodSelectorSelectedContentColor = InkOnGold,
    periodSelectorUnselectedContentColor = InkSecondary,
    timeSelectorSelectedContainerColor = GoldAuraBright,
    timeSelectorUnselectedContainerColor = ObsidianBase,
    timeSelectorSelectedContentColor = InkGold,
    timeSelectorUnselectedContentColor = InkSecondary
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun obsidianDatePickerColors() = DatePickerDefaults.colors(
    containerColor = Color.Transparent,
    titleContentColor = InkGold,
    headlineContentColor = InkGold,
    weekdayContentColor = InkSecondary,
    subheadContentColor = InkPrimary,
    yearContentColor = InkPrimary,
    currentYearContentColor = GoldLuminous,
    selectedYearContentColor = InkOnGold,
    selectedYearContainerColor = GoldLuminous,
    dayContentColor = InkPrimary,
    disabledDayContentColor = InkMuted,
    selectedDayContentColor = InkOnGold,
    selectedDayContainerColor = GoldLuminous,
    todayContentColor = GoldLuminous,
    todayDateBorderColor = GoldLuminous,
    dividerColor = ObsidianHairline
)

@Composable
private fun PickerDialogContainer(
    horizontalMargin: Dp = 16.dp,
    innerPadding: Dp = 20.dp,
    spacing: Dp = 14.dp,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(26.dp)
        Box(
            modifier = Modifier
                .padding(horizontal = horizontalMargin)
                .clip(shape)
                .background(ObsidianHeroSurfaceBrush)
                .border(BorderStroke(1.1.dp, GoldChampagneRimBrush), shape)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content
            )
        }
    }
}

@Composable
private fun PickerActionButtons(
    confirmText: String = "CONFIRM",
    haptics: HapticsHelper?,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CapsuleButton(
            text = "CANCEL",
            onClick = {
                haptics?.subtleClick()
                onCancel()
            },
            isPrimary = false,
            height = 48.dp,
            fontSize = 13.sp,
            shapeRadius = 14.dp,
            modifier = Modifier.weight(0.9f)
        )
        CapsuleButton(
            text = confirmText,
            onClick = {
                haptics?.standardClick()
                onConfirm()
            },
            isPrimary = true,
            height = 48.dp,
            fontSize = 13.sp,
            shapeRadius = 14.dp,
            modifier = Modifier.weight(1.1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    title: String = "SELECT TIME",
    initialTime: LocalTime = LocalTime.now(),
    onTimeSelected: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )

    PickerDialogContainer(
        horizontalMargin = 20.dp,
        innerPadding = 22.dp,
        spacing = 16.dp,
        onDismiss = onDismiss
    ) {
        ObsidianEyebrow(text = title, icon = Icons.Rounded.Schedule)
        TimePicker(state = timePickerState, colors = obsidianTimePickerColors())
        PickerActionButtons(
            haptics = haptics,
            onCancel = onDismiss,
            onConfirm = { onTimeSelected(LocalTime.of(timePickerState.hour, timePickerState.minute)) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialDate: LocalDate = LocalDate.now(),
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    val initialEpochMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialEpochMillis)

    PickerDialogContainer(innerPadding = 16.dp, onDismiss = onDismiss) {
        ObsidianEyebrow(text = "Select Date", icon = Icons.Rounded.CalendarToday)
        DatePicker(
            state = datePickerState,
            colors = obsidianDatePickerColors(),
            title = null,
            headline = null,
            showModeToggle = false
        )
        PickerActionButtons(
            haptics = haptics,
            onCancel = onDismiss,
            onConfirm = {
                val selected = datePickerState.selectedDateMillis?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                } ?: initialDate
                onDateSelected(selected)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUnifiedDateTimePickerDialog(
    initialDate: LocalDate = LocalDate.now(),
    initialTime: LocalTime = LocalTime.now(),
    initialTab: Int = 0,
    onConfirm: (LocalDate, LocalTime) -> Unit,
    onDismiss: () -> Unit,
    haptics: HapticsHelper? = null
) {
    var activeTab by remember { mutableIntStateOf(initialTab) }
    var selectedDate by remember { mutableStateOf(initialDate) }

    val initialEpochMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialEpochMillis)
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )

    LaunchedEffect(datePickerState.selectedDateMillis) {
        datePickerState.selectedDateMillis?.let { millis ->
            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        }
    }

    val dateStr = remember(selectedDate) {
        val dayName = selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
        "$dayName, ${shortDateLabel(selectedDate)}"
    }
    val timeStr = remember(timePickerState.hour, timePickerState.minute) {
        String.format(Locale.ENGLISH, "%02d:%02d", timePickerState.hour, timePickerState.minute)
    }

    PickerDialogContainer(onDismiss = onDismiss) {
        val tabShape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(tabShape)
                .background(ObsidianBase)
                .border(BorderStroke(0.85.dp, ObsidianHairline), tabShape)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0 to ("DATE" to Icons.Rounded.CalendarToday), 1 to ("TIME" to Icons.Rounded.Schedule))
                .forEach { (tabIdx, spec) ->
                    val isSelected = activeTab == tabIdx
                    val fg = if (isSelected) InkOnGold else InkSecondary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .then(
                                if (isSelected) Modifier.background(GoldMetallicFillBrush)
                                else Modifier.background(Color.Transparent)
                            )
                            .clickable {
                                haptics?.subtleClick()
                                activeTab = tabIdx
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(spec.second, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                            Text(
                                spec.first,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.8.sp,
                                color = fg
                            )
                        }
                    }
                }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianBase)
                .border(BorderStroke(0.8.dp, ObsidianHairlineSoft), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateStr,
                fontFamily = OutfitFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (activeTab == 0) InkGold else InkSecondary
            )
            Text(
                text = timeStr,
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (activeTab == 1) InkGold else InkSecondary,
                    fontFeatureSettings = TABULAR_NUMS
                )
            )
        }

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tabContent"
        ) { tab ->
            if (tab == 0) {
                DatePicker(
                    state = datePickerState,
                    colors = obsidianDatePickerColors(),
                    title = null,
                    headline = null,
                    showModeToggle = false
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    TimePicker(state = timePickerState, colors = obsidianTimePickerColors())
                }
            }
        }

        PickerActionButtons(
            confirmText = if (activeTab == 0) "NEXT: TIME" else "CONFIRM",
            haptics = haptics,
            onCancel = onDismiss,
            onConfirm = {
                if (activeTab == 0) {
                    activeTab = 1
                } else {
                    onConfirm(selectedDate, LocalTime.of(timePickerState.hour, timePickerState.minute))
                }
            }
        )
    }
}
