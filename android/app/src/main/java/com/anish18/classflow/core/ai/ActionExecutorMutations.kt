package com.anish18.classflow.core.ai

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.isActiveOnDate
import java.time.LocalDate
import java.util.UUID

/**
 * Offline action mutation entry points for Flow AI.
 * Domain-specific mutations live in sibling files in this package:
 * - ActionExecutorTaskExamMutations.kt
 * - ActionExecutorScheduleMutations.kt
 * - ActionExecutorCourseMutations.kt
 * - ActionExecutorSemesterHolidayMutations.kt
 */
suspend fun ActionExecutor.markSessionAttendance(
    classId: String,
    courseId: String,
    dateStr: String,
    status: String
): ActionCard.ConfirmationCard {
    val canonical = AttendanceStatus.fromValue(status)?.value ?: AttendanceStatus.PRESENT.value
    val existing = repo.getAttendanceForClassAndDate(classId, dateStr)
    val attendance = Attendance(
        id = existing?.id ?: UUID.randomUUID().toString(),
        classId = classId,
        courseId = courseId,
        date = dateStr,
        status = canonical,
        markedAt = java.time.Instant.now().toString()
    )
    repo.upsertAttendance(attendance)
    val course = repo.getCourseById(courseId)
    val statusLabel = canonical.replaceFirstChar { it.uppercase() }
    return ActionCard.ConfirmationCard(
        action = "Attendance Recorded ✓",
        detail = "${course?.name ?: "Class"} marked $statusLabel on $dateStr."
    )
}

suspend fun ActionExecutor.markAttendance(
    courseHint: String?,
    status: String,
    dateStr: String
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("Error", "No active semester found.")

    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = courseHint?.let { findCourseFuzzy(courses, it) }

    if (course == null) {
        return ActionCard.ConfirmationCard(
            "Course Not Found",
            if (courseHint != null) "Course \"$courseHint\" not found in active semester."
            else "Please specify a course name to mark attendance."
        )
    }

    val date = runCatching { LocalDate.parse(dateStr) }.getOrNull()
        ?: return ActionCard.ConfirmationCard("Invalid Date", "Could not parse date: $dateStr")

    val sessions = repo.getClassesBySemester(activeSemester.id)
        .filter { it.courseId == course.id && it.isActiveOnDate(date) }

    val canonicalStatus = AttendanceStatus.fromValue(status)?.value ?: AttendanceStatus.PRESENT.value

    if (sessions.isEmpty()) {
        // Even if no scheduled session, still record manual attendance for the course on that date (classId = null)!
        val existingManual = repo.getManualAttendanceForCourseAndDate(course.id, dateStr)
        val attendance = Attendance(
            id = existingManual?.id ?: UUID.randomUUID().toString(),
            classId = null,
            courseId = course.id,
            date = dateStr,
            status = canonicalStatus,
            markedAt = java.time.Instant.now().toString()
        )
        repo.upsertAttendance(attendance)
    } else {
        sessions.forEach { session ->
            val existing = repo.getAttendanceForClassAndDate(session.id, dateStr)
            val attendance = Attendance(
                id = existing?.id ?: UUID.randomUUID().toString(),
                classId = session.id,
                courseId = course.id,
                date = dateStr,
                status = canonicalStatus,
                markedAt = java.time.Instant.now().toString()
            )
            repo.upsertAttendance(attendance)
        }
    }

    val statusLabel = when {
        AttendanceStatus.isAttended(canonicalStatus) -> "Present"
        AttendanceStatus.isAbsent(canonicalStatus) -> "Absent"
        AttendanceStatus.isCancelled(canonicalStatus) -> "Cancelled"
        else -> canonicalStatus.replaceFirstChar { it.uppercase() }
    }

    return ActionCard.ConfirmationCard(
        action = "Attendance Recorded ✓",
        detail = "${course.name} marked as $statusLabel on $dateStr."
    )
}
