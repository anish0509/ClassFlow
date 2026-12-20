package com.anish18.classflow.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.anish18.classflow.core.data.util.normalizeDay
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

@Entity(
    tableName = "classes",
    foreignKeys = [
        ForeignKey(
            entity = Course::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Semester::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["courseId"]),
        Index(value = ["semesterId"])
    ]
)
data class ClassSession(
    @PrimaryKey val id: String,
    val courseId: String,
    val dayOfWeek: String, // e.g. "monday", "tuesday"
    val startTime: String, // HH:MM
    val endTime: String,
    val room: String?,
    val semesterId: String?,
    val buildingBlock: String? = null,
    val floor: String? = null,
    val isExtra: Boolean = false,
    val extraDate: String? = null, // yyyy-MM-dd
    val repeatMode: String = "weekly" // "once", "weekly", "bi-weekly", "monthly", "yearly"
)

private fun parseAnchorDateOrNull(raw: String?): LocalDate? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return runCatching { LocalDate.parse(clean) }.getOrNull()
}

/** Shared day-of-month clamping used by both [ClassSession.isActiveOnDate] and AlarmScheduler. */
fun matchesClampedMonthlyDay(date: LocalDate, anchorDate: LocalDate): Boolean {
    if (date.isBefore(anchorDate)) return false
    val clampedDay = anchorDate.dayOfMonth.coerceAtMost(date.lengthOfMonth())
    return date.dayOfMonth == clampedDay
}

/** Shared month/day clamping (e.g. Feb 29 -> Feb 28 on non-leap years). */
fun matchesClampedYearlyDate(date: LocalDate, anchorDate: LocalDate): Boolean {
    if (date.isBefore(anchorDate)) return false
    if (date.month != anchorDate.month) return false
    val clampedDay = anchorDate.dayOfMonth.coerceAtMost(date.lengthOfMonth())
    return date.dayOfMonth == clampedDay
}

fun ClassSession.isActiveOnDate(date: LocalDate): Boolean {
    val dateStr = date.toString()
    val targetDay = date.dayOfWeek.name.normalizeDay()
    return when (repeatMode.lowercase(Locale.ROOT)) {
        "once" -> extraDate?.trim() == dateStr
        "monthly" -> {
            val anchorDate = parseAnchorDateOrNull(extraDate) ?: return false
            matchesClampedMonthlyDay(date, anchorDate)
        }
        "yearly" -> {
            val anchorDate = parseAnchorDateOrNull(extraDate) ?: return false
            matchesClampedYearlyDate(date, anchorDate)
        }
        "bi-weekly", "biweekly" -> {
            val anchorDate = parseAnchorDateOrNull(extraDate) ?: return false
            !date.isBefore(anchorDate) &&
                ChronoUnit.DAYS.between(anchorDate, date) % 14L == 0L
        }
        "weekly" -> dayOfWeek.trim().normalizeDay().equals(targetDay, ignoreCase = true)
        else -> {
            if (isExtra) {
                extraDate?.trim() == dateStr
            } else {
                dayOfWeek.trim().normalizeDay().equals(targetDay, ignoreCase = true)
            }
        }
    }
}
