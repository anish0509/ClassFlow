package com.anish18.classflow.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = ClassSession::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Course::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["classId"]),
        Index(value = ["courseId"]),
        Index(value = ["classId", "date"], unique = true)
    ]
)
data class Attendance(
    @PrimaryKey val id: String,
    val classId: String? = null,
    val courseId: String,
    val date: String, // yyyy-MM-dd
    val status: String, // "present", "absent", "cancelled", "shifted", "holiday"
    val markedAt: String, // ISO-8601 timestamp
    val notes: String? = null,
    val shiftedToDate: String? = null,
    val shiftedStartTime: String? = null,
    val shiftedEndTime: String? = null,
    val shiftedRoom: String? = null
)

fun parseMarkedAtEpochMillis(raw: String?): Long {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return 0L
    trimmed.toLongOrNull()?.let { return it }
    return runCatching { java.time.Instant.parse(trimmed).toEpochMilli() }
        .recoverCatching { java.time.OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
        .getOrDefault(0L)
}

enum class AttendanceStatus(val value: String) {
    PRESENT("present"),
    ABSENT("absent"),
    CANCELLED("cancelled"),
    SHIFTED("shifted"),
    HOLIDAY("holiday");

    companion object {
        fun fromValue(value: String?): AttendanceStatus? {
            if (value == null) return null
            return when (value.lowercase()) {
                "present", "attended" -> PRESENT
                "absent" -> ABSENT
                "cancelled", "canceled" -> CANCELLED
                "shifted" -> SHIFTED
                "holiday" -> HOLIDAY
                else -> null
            }
        }

        fun isAttended(status: String?): Boolean =
            status.equals("present", ignoreCase = true) || status.equals("attended", ignoreCase = true)

        fun isAbsent(status: String?): Boolean =
            status.equals("absent", ignoreCase = true)

        fun isCancelled(status: String?): Boolean =
            status.equals("cancelled", ignoreCase = true) || status.equals("canceled", ignoreCase = true)

        fun isShifted(status: String?): Boolean =
            status.equals("shifted", ignoreCase = true)

        fun isHoliday(status: String?): Boolean =
            status.equals("holiday", ignoreCase = true)
    }
}

