package com.nathan.gymfoodapp.data.model

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Helpers for "HH:mm-HH:mm" time range strings used for workout schedules/sessions.
 * Parsing is lenient about single-digit hours (e.g. "9:00-10:30").
 */
object TimeRange {
    private val parseFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")
    private val outputFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    const val DEFAULT_DURATION_MINUTES = 60L

    fun format(time: LocalTime): String = time.format(outputFormatter)

    fun format(start: LocalTime, end: LocalTime): String = "${format(start)}-${format(end)}"

    private fun parseTime(text: String): LocalTime? =
        try {
            LocalTime.parse(text.trim(), parseFormatter)
        } catch (e: Exception) {
            null
        }

    fun parseStart(range: String): LocalTime? = parseTime(range.substringBefore("-"))

    fun parseEnd(range: String): LocalTime? =
        if (range.contains("-")) parseTime(range.substringAfter("-")) else null

    /** Duration in minutes; handles ranges that cross midnight. Null if the range can't be parsed. */
    fun durationMinutes(range: String): Long? {
        val start = parseStart(range) ?: return null
        val end = parseEnd(range) ?: return null
        var minutes = java.time.Duration.between(start, end).toMinutes()
        if (minutes < 0) minutes += 24 * 60
        return minutes.takeIf { it > 0 }
    }

    /** Moves the range to start at [newStart], keeping the original duration (or 60 min if unknown). */
    fun withNewStart(range: String, newStart: LocalTime): String {
        val duration = durationMinutes(range) ?: DEFAULT_DURATION_MINUTES
        return format(newStart, newStart.plusMinutes(duration))
    }
}
