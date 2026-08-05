package com.anish18.classflow.core.data.util

/**
 * Normalises any abbreviated or full day-of-week string to a canonical full English name.
 *
 * Examples:
 *   "MON" -> "Monday"
 *   "monday" -> "Monday"
 *   "Wednesday" -> "Wednesday"
 *   "THU" -> "Thursday"
 *
 * Extracted from the duplicate local functions that previously existed in
 * TimetableRepository, HomeViewModel, and AlarmScheduler.
 */
fun String.normalizeDay(): String = when {
    startsWith("MON", ignoreCase = true) -> "Monday"
    startsWith("TUE", ignoreCase = true) -> "Tuesday"
    startsWith("WED", ignoreCase = true) -> "Wednesday"
    startsWith("THU", ignoreCase = true) -> "Thursday"
    startsWith("FRI", ignoreCase = true) -> "Friday"
    startsWith("SAT", ignoreCase = true) -> "Saturday"
    startsWith("SUN", ignoreCase = true) -> "Sunday"
    else -> this
}
