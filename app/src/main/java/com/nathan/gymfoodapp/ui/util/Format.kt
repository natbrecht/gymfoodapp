package com.nathan.gymfoodapp.ui.util

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Formats a numeric value to at most 1 decimal place, dropping trailing ".0".
 */
fun formatNumber(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (abs(rounded - rounded.roundToInt()) < 0.001) {
        rounded.roundToInt().toString()
    } else {
        rounded.toString()
    }
}

/**
 * Alias for [formatNumber] for weight/metric display (1 decimal max, drops trailing ".0").
 */
fun formatKg(value: Double): String = formatNumber(value)

/**
 * Formats a weight for text-field input (returns "" when <= 0.0, drops ".0" for whole numbers, preserves exact decimals).
 */
fun formatWeightInput(value: Double): String =
    if (value <= 0.0) "" else if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

/**
 * Formats a [LocalDate] as "d MMM" in English (e.g., "11 Nov").
 */
fun shortDateLabel(date: LocalDate): String =
    "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}"

/**
 * Parses an ISO-8601 date string ("YYYY-MM-DD") and formats it as "d MMM" in English,
 * falling back to the last 5 characters if parsing fails.
 */
fun shortDateLabel(dateIso: String): String =
    runCatching { LocalDate.parse(dateIso) }.getOrNull()?.let(::shortDateLabel) ?: dateIso.takeLast(5)
