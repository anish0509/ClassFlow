package com.anish18.classflow.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
    val repeatMode: String = "weekly" // "once", "weekly", "monthly", "yearly"
)

fun ClassSession.isActiveOnDate(date: java.time.LocalDate): Boolean {
    val dateStr = date.toString()
    return when (repeatMode.lowercase()) {
        "once" -> {
            extraDate == dateStr
        }
        "monthly" -> {
            val anchorDate = extraDate?.let {
                try { java.time.LocalDate.parse(it) } catch (e: Exception) { null }
            }
            if (anchorDate != null) {
                !date.isBefore(anchorDate) && date.dayOfMonth == anchorDate.dayOfMonth
            } else {
                false
            }
        }
        "yearly" -> {
            val anchorDate = extraDate?.let {
                try { java.time.LocalDate.parse(it) } catch (e: Exception) { null }
            }
            if (anchorDate != null) {
                !date.isBefore(anchorDate) && date.month == anchorDate.month && date.dayOfMonth == anchorDate.dayOfMonth
            } else {
                false
            }
        }
        "bi-weekly", "biweekly" -> {
            val anchorDate = extraDate?.let {
                try { java.time.LocalDate.parse(it) } catch (_: Exception) { null }
            }
            if (anchorDate != null) {
                !date.isBefore(anchorDate) &&
                    java.time.temporal.ChronoUnit.DAYS.between(anchorDate, date) % 14L == 0L
            } else {
                false
            }
        }
        "weekly" -> {
            val targetDay = when (date.dayOfWeek) {
                java.time.DayOfWeek.MONDAY -> "Monday"
                java.time.DayOfWeek.TUESDAY -> "Tuesday"
                java.time.DayOfWeek.WEDNESDAY -> "Wednesday"
                java.time.DayOfWeek.THURSDAY -> "Thursday"
                java.time.DayOfWeek.FRIDAY -> "Friday"
                java.time.DayOfWeek.SATURDAY -> "Saturday"
                java.time.DayOfWeek.SUNDAY -> "Sunday"
                else -> ""
            }
            val d = dayOfWeek
            val normalized = when {
                d.startsWith("MON", ignoreCase = true) -> "Monday"
                d.startsWith("TUE", ignoreCase = true) -> "Tuesday"
                d.startsWith("WED", ignoreCase = true) -> "Wednesday"
                d.startsWith("THU", ignoreCase = true) -> "Thursday"
                d.startsWith("FRI", ignoreCase = true) -> "Friday"
                d.startsWith("SAT", ignoreCase = true) -> "Saturday"
                d.startsWith("SUN", ignoreCase = true) -> "Sunday"
                else -> d
            }
            normalized.equals(targetDay, ignoreCase = true)
        }
        else -> {
            if (isExtra) {
                extraDate == dateStr
            } else {
                val targetDay = when (date.dayOfWeek) {
                    java.time.DayOfWeek.MONDAY -> "Monday"
                    java.time.DayOfWeek.TUESDAY -> "Tuesday"
                    java.time.DayOfWeek.WEDNESDAY -> "Wednesday"
                    java.time.DayOfWeek.THURSDAY -> "Thursday"
                    java.time.DayOfWeek.FRIDAY -> "Friday"
                    java.time.DayOfWeek.SATURDAY -> "Saturday"
                    java.time.DayOfWeek.SUNDAY -> "Sunday"
                    else -> ""
                }
                val d = dayOfWeek
                val normalized = when {
                    d.startsWith("MON", ignoreCase = true) -> "Monday"
                    d.startsWith("TUE", ignoreCase = true) -> "Tuesday"
                    d.startsWith("WED", ignoreCase = true) -> "Wednesday"
                    d.startsWith("THU", ignoreCase = true) -> "Thursday"
                    d.startsWith("FRI", ignoreCase = true) -> "Friday"
                    d.startsWith("SAT", ignoreCase = true) -> "Saturday"
                    d.startsWith("SUN", ignoreCase = true) -> "Sunday"
                    else -> d
                }
                normalized.equals(targetDay, ignoreCase = true)
            }
        }
    }
}
