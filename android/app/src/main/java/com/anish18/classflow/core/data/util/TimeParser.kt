package com.anish18.classflow.core.data.util

import java.time.LocalTime
import java.util.Locale

/**
 * Shared strict parser and formatter for 24-hour and 12-hour AM/PM time strings.
 * Rejects impossible combinations such as "13:00 PM", "00:30 AM", or "25:99".
 */
object TimeParser {

    private val TIME_12H_REGEX = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)$""", RegexOption.IGNORE_CASE)
    private val TIME_24H_REGEX = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""")

    fun parseMinutesOrNull(raw: String?): Int? {
        val time = parseLocalTimeOrNull(raw) ?: return null
        return time.hour * 60 + time.minute
    }

    fun parseLocalTimeOrNull(raw: String?): LocalTime? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        TIME_12H_REGEX.matchEntire(trimmed)?.let { match ->
            val hour12 = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            val second = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val period = match.groupValues[4].uppercase(Locale.ROOT)
            if (hour12 !in 1..12 || minute !in 0..59 || second !in 0..59) return null
            val hour24 = when {
                period == "AM" && hour12 == 12 -> 0
                period == "PM" && hour12 != 12 -> hour12 + 12
                else -> hour12
            }
            return LocalTime.of(hour24, minute, second)
        }

        TIME_24H_REGEX.matchEntire(trimmed)?.let { match ->
            val hour24 = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            val second = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            if (hour24 !in 0..23 || minute !in 0..59 || second !in 0..59) return null
            return LocalTime.of(hour24, minute, second)
        }

        return null
    }

    fun format24h(hour: Int, minute: Int): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        return String.format(Locale.ROOT, "%02d:%02d", safeHour, safeMinute)
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        return format24h(clamped / 60, clamped % 60)
    }

    fun formatNormalized24hOrRaw(raw: String?): String {
        val parsed = parseLocalTimeOrNull(raw) ?: return raw?.trim().orEmpty()
        return format24h(parsed.hour, parsed.minute)
    }
}
