package com.anish18.classflow.core.ai

import com.anish18.classflow.core.ai.ActionExecutor.BatchClassInput
import com.anish18.classflow.core.ai.ActionExecutor.UndoAction

import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.SyllabusTopic
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.data.repository.ExamRepository
import com.anish18.classflow.core.data.repository.TimetableRepository
import com.anish18.classflow.core.data.util.RevisionPlanScheduler
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production-grade offline action executor for Flow AI.
 * Directly queries and mutates SQLite / Room database.
 */
@Singleton
suspend fun ActionExecutor.addTask(
    title: String,
    courseHint: String?,
    dueDateHint: String?,
    priority: String
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()

    val course = courseHint?.let { hint ->
        findCourseFuzzy(courses, hint)
    }
    val normalizedDueDate = dueDateHint?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
        parseFlexibleDate(raw)?.toString() ?: raw
    } ?: LocalDate.now().toString()

    val task = Task(
        id = UUID.randomUUID().toString(),
        courseId = course?.id,
        title = title,
        description = null,
        dueDate = normalizedDueDate,
        priority = priority,
        status = "pending",
        createdAt = java.time.Instant.now().toString()
    )
    repo.insertTask(task)
    undoStack.push(UndoAction.AddedTask(task))

    return ActionCard.ConfirmationCard(
        action = "Task Added ✓",
        detail = "\"$title\"" +
            (if (course != null) " for ${course.name}" else "") +
            " · Due $normalizedDueDate" +
            " · ${priority.replaceFirstChar { it.uppercase() }} priority",
        canUndo = true
    )
}


suspend fun ActionExecutor.markTaskDone(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Task", "Tell me which task name to mark as completed.", "ℹ️")
    }
    val activeSemester = getOrCreateActiveSemester()
    val activeCourseIds = if (activeSemester != null) {
        repo.getCoursesBySemester(activeSemester.id).map { it.id }.toHashSet()
    } else emptySet()
    val pending = repo.getPendingTasks().filter { it.courseId == null || it.courseId in activeCourseIds }
    val match = pending.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) ||
            cleanHint.contains(it.title, ignoreCase = true)
    }

    if (match == null) {
        return ActionCard.ConfirmationCard("Task Not Found", "No pending task matching \"$cleanHint\" found.", "ℹ️")
    }

    val completed = match.copy(
        status = "completed",
        completedAt = java.time.Instant.now().toString()
    )
    repo.updateTask(completed)
    undoStack.push(UndoAction.CompletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Completed ✓",
        detail = "\"${match.title}\" marked as done.",
        canUndo = true
    )
}


suspend fun ActionExecutor.markTaskDoneById(taskId: String): ActionCard.ConfirmationCard {
    val match = repo.getPendingTasks().firstOrNull { it.id == taskId }
        ?: return ActionCard.ConfirmationCard("Already Completed", "Task was already updated.", "✅")
    val completed = match.copy(
        status = "completed",
        completedAt = java.time.Instant.now().toString()
    )
    repo.updateTask(completed)
    undoStack.push(UndoAction.CompletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Completed ✓",
        detail = "\"${match.title}\" marked as done.",
        canUndo = true
    )
}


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


suspend fun ActionExecutor.addClass(
    courseHint: String?,
    dayHint: String?,
    startTime: String?,
    endTime: String?,
    roomHint: String?,
    repeatMode: String,
    semesterName: String? = null
): ActionCard.ConfirmationCard {
    val targetSemester = if (!semesterName.isNullOrBlank()) {
        resolveSemesterByName(semesterName)
            ?: return ActionCard.ConfirmationCard(
                action = "Semester Not Found",
                detail = "Semester \"$semesterName\" doesn't exist yet. Create it first (e.g. \"create new $semesterName\").",
                icon = "⚠️"
            )
    } else {
        getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")
    }

    val course = getOrCreateCourseInSemester(targetSemester.id, courseHint, roomHint = roomHint).first

    val dayOfWeek = (dayHint ?: LocalDate.now().dayOfWeek.name.lowercase())
        .replaceFirstChar { it.uppercase() }

    val start = startTime ?: "09:00"
    val end = endTime ?: run {
        val parts = start.split(":")
        val h = (parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        "%02d:%02d".format(h % 24, m)
    }

    val isExtra = repeatMode.lowercase() == "once"
    val extraDate = if (isExtra) {
        parseFlexibleDate(dayHint ?: "")?.toString() ?: LocalDate.now().toString()
    } else null

    val finalRoom = roomHint?.trim()?.ifBlank { null }
        ?: course.room.takeIf { !it.isNullOrBlank() && !it.equals("TBA", ignoreCase = true) }

    val session = ClassSession(
        id = UUID.randomUUID().toString(),
        courseId = course.id,
        dayOfWeek = dayOfWeek,
        startTime = start,
        endTime = end,
        room = finalRoom,
        semesterId = targetSemester.id,
        isExtra = isExtra,
        extraDate = extraDate,
        repeatMode = if (isExtra) "once" else "weekly"
    )

    repo.insertClass(session)
    undoStack.push(
        UndoAction.AddedClassSession(
            session = session,
            courseName = course.name,
            description = "${course.name} on $dayOfWeek $start–$end"
        )
    )

    val conflict = checkTimeConflict(targetSemester.id, dayOfWeek, start, end, session.id)
    val conflictMsg = if (conflict != null) "\n⚠️ Note: Overlaps with $conflict" else ""

    return ActionCard.ConfirmationCard(
        action = "Class Added ✓",
        detail = "${course.name} (${targetSemester.name}) · $dayOfWeek $start – $end" +
            (session.room?.let { " · Room $it" } ?: "") +
            (if (isExtra) " (One-time on ${extraDate ?: "today"})" else " (Weekly)") +
            conflictMsg,
        canUndo = true
    )
}


suspend fun ActionExecutor.commitPendingClassSession(
    pending: PendingAction.AddClassPending,
    chosenRoom: String?
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")

    val isExtra = (pending.repeatMode ?: "weekly").lowercase() == "once"
    val extraDate = if (isExtra) {
        parseFlexibleDate(pending.dayOfWeek)?.toString() ?: LocalDate.now().toString()
    } else null

    val finalRoom = chosenRoom?.trim()?.ifBlank { null }
        ?: pending.roomHint?.trim()?.ifBlank { null }
        ?: pending.defaultRoom?.takeIf { !it.equals("TBA", ignoreCase = true) }

    val resolvedCourseId = pending.courseId
        ?: return ActionCard.ConfirmationCard(
            action = "Missing Course",
            detail = "Could not determine which course to add this session to.",
            icon = "⚠️"
        )

    val session = ClassSession(
        id = UUID.randomUUID().toString(),
        courseId = resolvedCourseId,
        dayOfWeek = pending.dayOfWeek,
        startTime = pending.startTime,
        endTime = pending.endTime,
        room = finalRoom,
        semesterId = activeSemester.id,
        isExtra = isExtra,
        extraDate = extraDate,
        repeatMode = if (isExtra) "once" else "weekly"
    )

    repo.insertClass(session)
    undoStack.push(
        UndoAction.AddedClassSession(
            session = session,
            courseName = pending.courseName,
            description = "${pending.courseName} on ${pending.dayOfWeek} ${pending.startTime}–${pending.endTime}"
        )
    )

    val conflict = checkTimeConflict(activeSemester.id, pending.dayOfWeek, pending.startTime, pending.endTime, session.id)
    val conflictMsg = if (conflict != null) "\n⚠️ Note: Overlaps with $conflict" else ""

    return ActionCard.ConfirmationCard(
        action = "Class Added ✓",
        detail = "${pending.courseName} (${pending.courseCode}) · ${pending.dayOfWeek} ${pending.startTime} – ${pending.endTime}" +
            (session.room?.let { " · Room $it" } ?: "") +
            (if (isExtra) " (One-time on ${extraDate ?: "today"})" else " (Weekly)") +
            conflictMsg
    )
}

// ── DELETE CLASSES ────────────────────────────────────────────────────────


suspend fun ActionExecutor.deleteClasses(
    courseHint: String?,
    scope: String = "today", // "today", "date", "after_today", "all"
    dateHint: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("Error", "Please set up an active semester first.", "⚠️")

    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = if (!courseHint.isNullOrBlank()) {
        findCourseFuzzy(courses, courseHint)
    } else {
        courses.firstOrNull()
    } ?: return ActionCard.ConfirmationCard(
        action = "Course Not Found",
        detail = "Could not find a course matching '${courseHint ?: "unspecified"}'.",
        icon = "⚠️"
    )

    val today = LocalDate.now()
    val targetDate = if (!dateHint.isNullOrBlank()) {
        parseFlexibleDate(dateHint) ?: today
    } else today
    val targetDateStr = targetDate.toString()

    val allSessions = repo.getClassesBySemester(activeSemester.id)
        .filter { it.courseId == course.id }

    if (allSessions.isEmpty()) {
        return ActionCard.ConfirmationCard(
            action = "No Classes Found",
            detail = "No scheduled class sessions found for ${course.name}.",
            icon = "ℹ️"
        )
    }

    val normScope = scope.lowercase().trim()
    return when {
        normScope in listOf("today", "date") -> {
            val activeSessions = allSessions.filter { it.isActiveOnDate(targetDate) }
            if (activeSessions.isEmpty()) {
                val dayLabel = if (targetDate == today) "today" else targetDateStr
                return ActionCard.ConfirmationCard(
                    action = "No Class Found",
                    detail = "No ${course.name} class scheduled for $dayLabel.",
                    icon = "ℹ️"
                )
            }

            val oneTime = activeSessions.filter { it.repeatMode.lowercase() == "once" || it.isExtra }
            val recurring = activeSessions.filter { it.repeatMode.lowercase() != "once" && !it.isExtra }

            if (oneTime.isNotEmpty()) {
                val allCourseAttendance = repo.getAttendanceForCourse(course.id)
                val oneTimeIds = oneTime.map { it.id }.toHashSet()
                val deletedAtt = allCourseAttendance.filter { it.classId != null && it.classId in oneTimeIds }
                oneTime.forEach { repo.deleteClass(it) }
                undoStack.push(
                    UndoAction.DeletedClassSessions(
                        sessions = oneTime,
                        courseName = course.name,
                        description = "${course.name} on $targetDateStr",
                        deletedAttendance = deletedAtt
                    )
                )
            }

            if (recurring.isNotEmpty()) {
                recurring.forEach { session ->
                    val prevAtt = repo.getAttendanceForClassAndDate(session.id, targetDateStr)
                    val cancelled = Attendance(
                        id = prevAtt?.id ?: UUID.randomUUID().toString(),
                        classId = session.id,
                        courseId = course.id,
                        date = targetDateStr,
                        status = AttendanceStatus.CANCELLED.value,
                        markedAt = java.time.Instant.now().toString()
                    )
                    repo.upsertAttendance(cancelled)
                    undoStack.push(
                        UndoAction.CancelledSession(
                            session = session,
                            courseName = course.name,
                            date = targetDateStr,
                            previousAttendance = prevAtt,
                            description = "${course.name} on $targetDateStr"
                        )
                    )
                }
            }

            val dayLabel = if (targetDate == today) "today" else targetDateStr
            ActionCard.ConfirmationCard(
                action = "Class Cancelled for $dayLabel ✓",
                detail = "Removed ${course.name} for $dayLabel. Weekly classes for other weeks remain on schedule.",
                icon = "🗑️",
                canUndo = true
            )
        }

        normScope in listOf("after_today", "future") -> {
            val allCourseAttendance = repo.getAttendanceForCourse(course.id)
            val futureOneTime = allSessions.filter { s ->
                (s.repeatMode.equals("once", ignoreCase = true) || s.isExtra) &&
                    (s.extraDate == null || s.extraDate > today.toString())
            }
            val futureOneTimeIds = futureOneTime.map { it.id }.toHashSet()
            val deletedAttForOneTime = allCourseAttendance.filter { it.classId != null && it.classId in futureOneTimeIds }
            futureOneTime.forEach { repo.deleteClass(it) }

            val recurringSessions = allSessions.filter { s ->
                !s.repeatMode.equals("once", ignoreCase = true) && !s.isExtra
            }
            val semEnd = runCatching { LocalDate.parse(activeSemester.endDate) }.getOrNull() ?: today.plusDays(120)
            val insertedCancelled = mutableListOf<Attendance>()
            val previousAtt = mutableListOf<Attendance>()
            var cursor = today.plusDays(1)
            while (!cursor.isAfter(semEnd)) {
                val dStr = cursor.toString()
                recurringSessions.forEach { session ->
                    if (session.isActiveOnDate(cursor)) {
                        val prev = allCourseAttendance.firstOrNull { it.classId == session.id && it.date == dStr }
                        if (prev != null) previousAtt += prev
                        val cancelled = Attendance(
                            id = prev?.id ?: UUID.randomUUID().toString(),
                            classId = session.id,
                            courseId = course.id,
                            date = dStr,
                            status = AttendanceStatus.CANCELLED.value,
                            markedAt = java.time.Instant.now().toString()
                        )
                        repo.upsertAttendance(cancelled)
                        insertedCancelled += cancelled
                    }
                }
                cursor = cursor.plusDays(1)
            }

            undoStack.push(
                UndoAction.CancelledFutureOccurrences(
                    deletedOneTimeSessions = futureOneTime,
                    deletedAttendanceForOneTime = deletedAttForOneTime,
                    insertedCancelledAttendance = insertedCancelled,
                    previousAttendance = previousAtt,
                    courseName = course.name,
                    description = "Upcoming classes of ${course.name} after today"
                )
            )
            ActionCard.ConfirmationCard(
                action = "Upcoming Classes Cancelled ✓",
                detail = "Cancelled future ${course.name} classes after today while preserving past schedule and attendance history.",
                icon = "🗑️",
                canUndo = true
            )
        }

        else -> { // "all"
            val sessionIds = allSessions.map { it.id }.toHashSet()
            val deletedAtt = repo.getAttendanceForCourse(course.id)
                .filter { it.classId != null && it.classId in sessionIds }
            allSessions.forEach { repo.deleteClass(it) }
            undoStack.push(
                UndoAction.DeletedClassSessions(
                    sessions = allSessions,
                    courseName = course.name,
                    description = "All classes of ${course.name}",
                    deletedAttendance = deletedAtt
                )
            )
            ActionCard.ConfirmationCard(
                action = "All Classes Deleted ✓",
                detail = "Deleted all ${allSessions.size} class session(s) for ${course.name}.",
                icon = "🗑️",
                canUndo = true
            )
        }
    }
}

// ── REVERT / UNDO LAST ACTION ─────────────────────────────────────────────


suspend fun ActionExecutor.rescheduleClass(
    courseHint: String?,
    targetDateOrDay: String?,
    newStartTime: String?,
    newEndTime: String?,
    newRoom: String?,
    scope: String = "only_today"
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("Error", "Please set up an active semester first.", "⚠️")

    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = if (!courseHint.isNullOrBlank()) {
        findCourseFuzzy(courses, courseHint)
    } else {
        courses.firstOrNull()
    } ?: return ActionCard.ConfirmationCard(
        action = "Course Not Found",
        detail = "Could not find a course matching '${courseHint ?: "unspecified"}'.",
        icon = "⚠️"
    )

    val today = LocalDate.now()
    val targetDate = if (!targetDateOrDay.isNullOrBlank()) {
        parseFlexibleDate(targetDateOrDay) ?: today
    } else today
    val targetDateStr = targetDate.toString()

    val allSessions = repo.getClassesBySemester(activeSemester.id)
        .filter { it.courseId == course.id }

    val activeSessions = allSessions.filter { it.isActiveOnDate(targetDate) }
    val sessionToMove = activeSessions.firstOrNull() ?: allSessions.firstOrNull()
        ?: return ActionCard.ConfirmationCard(
            action = "No Class to Reschedule",
            detail = "No scheduled session found for ${course.name}.",
            icon = "ℹ️"
        )

    val start = newStartTime ?: sessionToMove.startTime
    val end = newEndTime ?: run {
        val parts = start.split(":")
        val h = (parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        "%02d:%02d".format(h % 24, m)
    }
    val room = newRoom?.trim()?.ifBlank { null } ?: sessionToMove.room

    val dayOfWeek = targetDate.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val conflict = checkTimeConflict(activeSemester.id, dayOfWeek, start, end, sessionToMove.id)
    val conflictMsg = if (conflict != null) "\n⚠️ Note: Overlaps with $conflict" else ""

    if (scope.lowercase() == "only_today" && sessionToMove.repeatMode.lowercase() != "once") {
        // Cancel recurring session for this date
        val prevAtt = repo.getAttendanceForClassAndDate(sessionToMove.id, targetDateStr)
        val cancelled = Attendance(
            id = prevAtt?.id ?: UUID.randomUUID().toString(),
            classId = sessionToMove.id,
            courseId = course.id,
            date = targetDateStr,
            status = AttendanceStatus.CANCELLED.value,
            markedAt = java.time.Instant.now().toString()
        )
        repo.upsertAttendance(cancelled)

        // Insert one-time moved session on targetDate
        val movedSession = sessionToMove.copy(
            id = UUID.randomUUID().toString(),
            startTime = start,
            endTime = end,
            room = room,
            isExtra = true,
            extraDate = targetDateStr,
            repeatMode = "once"
        )
        repo.insertClass(movedSession)

        undoStack.push(
            UndoAction.RescheduledClassSession(
                originalSession = sessionToMove,
                updatedSession = movedSession,
                description = "${course.name} on $targetDateStr to $start–$end",
                movedSession = movedSession,
                cancelledAttendance = cancelled,
                previousAttendance = prevAtt
            )
        )

        return ActionCard.ConfirmationCard(
            action = "Class Moved for $targetDateStr ✓",
            detail = "Shifted ${course.name} on $targetDateStr to $start – $end" +
                (room?.let { " · Room $it" } ?: "") + conflictMsg,
            icon = "⏰",
            canUndo = true
        )
    } else {
        val updated = sessionToMove.copy(
            startTime = start,
            endTime = end,
            room = room
        )
        repo.updateClass(updated)
        undoStack.push(
            UndoAction.RescheduledClassSession(
                originalSession = sessionToMove,
                updatedSession = updated,
                description = "${course.name} to $start–$end"
            )
        )

        return ActionCard.ConfirmationCard(
            action = "Class Rescheduled ✓",
            detail = "Updated ${course.name} (${sessionToMove.dayOfWeek}) to $start – $end" +
                (room?.let { " · Room $it" } ?: "") + conflictMsg,
            icon = "⏰",
            canUndo = true
        )
    }
}

// ── HELPER UTILITIES ──────────────────────────────────────────────────────


suspend fun ActionExecutor.addCourse(
    nameHint: String?,
    shortNameHint: String?,
    professorHint: String?,
    roomHint: String?,
    credits: Int,
    semesterName: String? = null
): ActionCard.ConfirmationCard {
    val targetSemester = if (!semesterName.isNullOrBlank()) {
        resolveSemesterByName(semesterName)
            ?: return ActionCard.ConfirmationCard(
                action = "Semester Not Found",
                detail = "Semester \"$semesterName\" doesn't exist yet. Create it first (e.g. \"create new $semesterName\").",
                icon = "⚠️"
            )
    } else {
        getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")
    }

    val existing = repo.getCoursesBySemester(targetSemester.id)
    val name = nameHint?.ifBlank { null } ?: "New Course ${existing.size + 1}"
    val shortName = shortNameHint ?: name.split(" ").mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("").take(6)
    val color = vibrantColors[existing.size % vibrantColors.size]

    val course = Course(
        id = UUID.randomUUID().toString(),
        name = name,
        shortName = shortName.ifBlank { name.take(6) },
        professor = professorHint ?: "Instructor TBA",
        credits = credits.coerceIn(1, 10),
        room = roomHint ?: "TBA",
        color = color,
        semesterId = targetSemester.id,
        minAttendanceRequirement = 75
    )
    repo.insertCourse(course)

    return ActionCard.ConfirmationCard(
        action = "Course Added ✓",
        detail = "${course.name} (${course.shortName}) in ${targetSemester.name} · ${course.credits} Credits · 75% Target"
    )
}

suspend fun ActionExecutor.createSemester(
    nameHint: String,
    startDateHint: String? = null,
    endDateHint: String? = null,
    activate: Boolean = true
): ActionCard.ConfirmationCard {
    val cleanName = nameHint.trim().ifBlank { return ActionCard.ConfirmationCard("Missing Name", "Please provide a semester name.", "⚠️") }
    val existing = resolveSemesterByName(cleanName)
    if (existing != null) {
        val previous = repo.getActiveSemester()
        if (activate && previous?.id != existing.id) {
            repo.setActiveSemester(existing.id)
            if (previous != null) {
                undoStack.push(UndoAction.SwitchedSemester(previous.id, previous.name, existing.name))
            }
            return ActionCard.ConfirmationCard(
                action = "Switched to ${existing.name} ✓",
                detail = "'${existing.name}' already exists (${existing.startDate} to ${existing.endDate}), so I switched to it instead of creating a duplicate.",
                icon = "📚",
                canUndo = previous != null
            )
        }
        return ActionCard.ConfirmationCard(
            action = "Semester Already Exists",
            detail = "'${existing.name}' (${existing.startDate} to ${existing.endDate}) is already available${if (existing.isActive) " and active" else ""}.",
            icon = "ℹ️"
        )
    }

    val previousActive = repo.getActiveSemester()
    val today = LocalDate.now()
    val start = startDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: today
    val end = endDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: start.plusMonths(6)
    val (actualStart, actualEnd) = if (end.isBefore(start)) start to start.plusMonths(6) else start to end

    val newSem = Semester(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        startDate = actualStart.toString(),
        endDate = actualEnd.toString(),
        isActive = false
    )
    repo.insertSemester(newSem)
    if (activate) {
        repo.setActiveSemester(newSem.id)
    }
    undoStack.push(UndoAction.CreatedSemester(newSem.copy(isActive = activate), previousActive?.id))
    return ActionCard.ConfirmationCard(
        action = "Semester Created ✓",
        detail = "'${newSem.name}' (${newSem.startDate} to ${newSem.endDate})${if (activate) " is now your active semester." else " created."}",
        icon = "🎓",
        canUndo = true
    )
}

suspend fun ActionExecutor.switchSemester(nameHint: String): ActionCard.ConfirmationCard {
    val clean = nameHint.trim()
    if (clean.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Semester", "Which semester would you like to switch to?", "ℹ️")
    }
    val target = resolveSemesterByName(clean)
    if (target == null) {
        val available = getAllSemesters().joinToString(", ") { it.name }.ifBlank { "none" }
        return ActionCard.ConfirmationCard(
            action = "Semester Not Found",
            detail = "Couldn't find \"$clean\". Available semesters: $available.",
            icon = "⚠️"
        )
    }
    val previous = repo.getActiveSemester()
    if (previous?.id == target.id) {
        return ActionCard.ConfirmationCard(
            action = "Already Active",
            detail = "'${target.name}' is already your active semester.",
            icon = "ℹ️"
        )
    }
    repo.setActiveSemester(target.id)
    if (previous != null) {
        undoStack.push(UndoAction.SwitchedSemester(previous.id, previous.name, target.name))
    }
    return ActionCard.ConfirmationCard(
        action = "Switched Semester ✓",
        detail = "Now viewing '${target.name}' (${target.startDate} to ${target.endDate}).",
        icon = "📚",
        canUndo = previous != null
    )
}

suspend fun ActionExecutor.deleteSemester(nameHint: String): ActionCard.ConfirmationCard {
    val target = resolveSemesterByName(nameHint)
        ?: return ActionCard.ConfirmationCard("Semester Not Found", "Couldn't find a semester matching \"$nameHint\".", "⚠️")
    val all = getAllSemesters()
    if (all.size <= 1) {
        return ActionCard.ConfirmationCard(
            action = "Cannot Delete Only Semester",
            detail = "Create another semester before deleting '${target.name}'.",
            icon = "⚠️"
        )
    }
    val replacement = all.firstOrNull { it.id != target.id }
    if (target.isActive && replacement != null) {
        repo.setActiveSemester(replacement.id)
    }
    repo.deleteSemester(target)
    return ActionCard.ConfirmationCard(
        action = "Semester Deleted ✓",
        detail = "Deleted '${target.name}'${if (target.isActive && replacement != null) " and switched to '${replacement.name}'." else "."}",
        icon = "🗑️"
    )
}

// ── ADD EXAM ──────────────────────────────────────────────────────────────


suspend fun ActionExecutor.addExam(
    titleHint: String,
    courseHint: String?,
    dateHint: String?,
    timeHint: String?,
    examType: String,
    location: String?
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")

    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = courseHint?.let { findCourseFuzzy(courses, it) }

    val dateStr = dateHint?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
        parseFlexibleDate(raw)?.toString() ?: raw
    } ?: LocalDate.now().plusWeeks(1).toString()
    val timeStr = timeHint ?: "09:00 AM"

    val exam = Exam(
        id = 0,
        title = titleHint.ifBlank { "${course?.name ?: "Course"} Exam" },
        examType = examType,
        courseId = course?.id,
        examDate = dateStr,
        examTime = timeStr,
        location = location ?: course?.room ?: "Hall TBA",
        semesterId = activeSemester.id,
        isCompleted = false
    )
    examRepo.addExam(exam)

    return ActionCard.ConfirmationCard(
        action = "Exam Scheduled ✓",
        detail = "${exam.title} (${exam.examType})" +
            (course?.let { " for ${it.name}" } ?: "") +
            " · $dateStr at $timeStr" +
            (exam.location?.let { " in $it" } ?: "")
    )
}

// ── EXAMS QUERY ───────────────────────────────────────────────────────────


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

// ── COURSE SUMMARY ────────────────────────────────────────────────────────


suspend fun ActionExecutor.addHoliday(dateHint: String, reason: String?): ActionCard.ConfirmationCard {
    val normalizedDate = parseFlexibleDate(dateHint)?.toString() ?: dateHint
    val r = reason?.ifBlank { null } ?: "Holiday"
    val holiday = repo.addHoliday(normalizedDate, r, isAcademic = true)
    undoStack.push(
        UndoAction.DeclaredHolidayRange(
            holidays = listOf(holiday),
            description = "$r ($normalizedDate)"
        )
    )
    return ActionCard.ConfirmationCard("Holiday Added ✓", "$r on $normalizedDate", "✅", canUndo = true)
}

// ── WHAT-IF ATTENDANCE SIMULATOR ──────────────────────────────────────────


suspend fun ActionExecutor.reportClassCancelled(
    courseHint: String?,
    reason: String?
): ActionCard.CancelledGapCard {
    val activeSem = getOrCreateActiveSemester()
        ?: return ActionCard.CancelledGapCard("Course", "Now", 60, "No active semester", null)

    val courses = repo.getCoursesBySemester(activeSem.id)
    val course = if (!courseHint.isNullOrBlank()) {
        findCourseFuzzy(courses, courseHint)
    } else {
        courses.firstOrNull()
    } ?: return ActionCard.CancelledGapCard(
        courseName = courseHint?.takeIf { it.isNotBlank() } ?: "Class",
        openedSlot = "Course not found",
        durationMinutes = 0,
        suggestedTaskTitle = null,
        suggestedTaskId = null
    )

    val today = LocalDate.now()
    val todayStr = today.toString()
    val allSessions = repo.getClassesBySemester(activeSem.id).filter { it.courseId == course.id }
    val sessionToday = allSessions.firstOrNull { it.isActiveOnDate(today) } ?: allSessions.firstOrNull()

    val slot = if (sessionToday != null) "${sessionToday.startTime} – ${sessionToday.endTime}" else "Today"
    val duration = if (sessionToday != null) {
        val s = parseMinutes(sessionToday.startTime) ?: 540
        val e = parseMinutes(sessionToday.endTime) ?: 600
        (e - s).coerceAtLeast(45)
    } else 60

    if (sessionToday != null) {
        val prevAtt = repo.getAttendanceForClassAndDate(sessionToday.id, todayStr)
        val cancelled = Attendance(
            id = prevAtt?.id ?: UUID.randomUUID().toString(),
            classId = sessionToday.id,
            courseId = course.id,
            date = todayStr,
            status = AttendanceStatus.CANCELLED.value,
            markedAt = java.time.Instant.now().toString(),
            notes = reason?.trim()?.takeIf { it.isNotBlank() }
        )
        repo.upsertAttendance(cancelled)
        undoStack.push(
            UndoAction.CancelledSession(
                session = sessionToday,
                courseName = course.name,
                date = todayStr,
                previousAttendance = prevAtt,
                description = "${course.name} on $todayStr"
            )
        )
    }

    val activeCourseIds = courses.map { it.id }.toHashSet()
    val pendingTasks = repo.getPendingTasks()
        .filter { it.courseId == null || it.courseId in activeCourseIds }
        .sortedBy { it.dueDate ?: "9999" }
    val suggestedTask = pendingTasks.firstOrNull()

    return ActionCard.CancelledGapCard(
        courseName = course.name,
        openedSlot = slot,
        durationMinutes = duration,
        suggestedTaskTitle = suggestedTask?.title,
        suggestedTaskId = suggestedTask?.id
    )
}

// ── TIMETABLE CLASS SWAPPING ──────────────────────────────────────────────


suspend fun ActionExecutor.swapClasses(
    course1Hint: String?,
    course2Hint: String?,
    day1Hint: String?,
    day2Hint: String?
): ActionCard.SwapClassesCard {
    val activeSem = getOrCreateActiveSemester()
        ?: return ActionCard.SwapClassesCard(course1Hint ?: "Class 1", "TBA", course2Hint ?: "Class 2", "TBA")

    val courses = repo.getCoursesBySemester(activeSem.id)
    val c1 = course1Hint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
    val c2 = course2Hint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }

    if (c1 == null || c2 == null) {
        return ActionCard.SwapClassesCard(
            course1Hint?.takeIf { it.isNotBlank() } ?: "Course 1",
            if (c1 == null) "Course not found" else "Ready",
            course2Hint?.takeIf { it.isNotBlank() } ?: "Course 2",
            if (c2 == null) "Course not found" else "Ready",
            canUndo = false
        )
    }

    val allSessions = repo.getClassesBySemester(activeSem.id)
    val s1List = allSessions.filter { it.courseId == c1.id }
    val s2List = allSessions.filter { it.courseId == c2.id }

    val s1 = if (!day1Hint.isNullOrBlank()) {
        s1List.firstOrNull { it.dayOfWeek.contains(day1Hint, ignoreCase = true) } ?: s1List.firstOrNull()
    } else s1List.firstOrNull()

    val s2 = if (!day2Hint.isNullOrBlank()) {
        s2List.firstOrNull { it.dayOfWeek.contains(day2Hint, ignoreCase = true) } ?: s2List.firstOrNull()
    } else s2List.firstOrNull()

    if (s1 == null || s2 == null) {
        return ActionCard.SwapClassesCard(c1.name, "No schedule", c2.name, "No schedule")
    }

    val slot1Before = "${s1.dayOfWeek} ${s1.startTime}–${s1.endTime}"
    val slot2Before = "${s2.dayOfWeek} ${s2.startTime}–${s2.endTime}"

    val s1Swapped = s1.copy(
        dayOfWeek = s2.dayOfWeek,
        startTime = s2.startTime,
        endTime = s2.endTime,
        room = s2.room
    )
    val s2Swapped = s2.copy(
        dayOfWeek = s1.dayOfWeek,
        startTime = s1.startTime,
        endTime = s1.endTime,
        room = s1.room
    )

    repo.updateClass(s1Swapped)
    repo.updateClass(s2Swapped)

    undoStack.push(
        UndoAction.SwappedClassSessions(
            session1Before = s1,
            session2Before = s2,
            description = "${c1.name} ($slot1Before) and ${c2.name} ($slot2Before)"
        )
    )

    return ActionCard.SwapClassesCard(
        course1 = c1.name,
        slot1 = "${s1Swapped.dayOfWeek} ${s1Swapped.startTime}–${s1Swapped.endTime}",
        course2 = c2.name,
        slot2 = "${s2Swapped.dayOfWeek} ${s2Swapped.startTime}–${s2Swapped.endTime}"
    )
}

// ── MASS HOLIDAY RANGE DECLARATION ────────────────────────────────────────


suspend fun ActionExecutor.declareHolidayRange(
    startDateHint: String,
    endDateHint: String,
    reason: String?
): ActionCard.HolidayRangeCard {
    val today = LocalDate.now()
    val start = parseFlexibleDate(startDateHint) ?: today
    val end = parseFlexibleDate(endDateHint) ?: start

    val actualStart = if (start.isAfter(end)) end else start
    val requestedEnd = if (start.isAfter(end)) start else end
    // Cap holiday ranges to 60 days to prevent accidental/injected multi-year loops.
    val maxEnd = actualStart.plusDays(59)
    val actualEnd = if (requestedEnd.isAfter(maxEnd)) maxEnd else requestedEnd

    val activeSem = getOrCreateActiveSemester()
    val allSessions = if (activeSem != null) repo.getClassesBySemester(activeSem.id) else emptyList()

    val holidayList = mutableListOf<com.anish18.classflow.core.data.model.Holiday>()
    var mutedCount = 0

    var cursor = actualStart
    while (!cursor.isAfter(actualEnd)) {
        val cursorStr = cursor.toString()
        val daySessions = allSessions.filter { it.isActiveOnDate(cursor) }
        mutedCount += daySessions.size

        holidayList.add(
            com.anish18.classflow.core.data.model.Holiday(
                id = UUID.randomUUID().toString(),
                date = cursorStr,
                reason = reason?.ifBlank { null } ?: "Academic Holiday",
                isAcademic = true
            )
        )
        cursor = cursor.plusDays(1)
    }

    repo.addHolidays(holidayList)

    undoStack.push(
        UndoAction.DeclaredHolidayRange(
            holidays = holidayList,
            description = "${reason ?: "Holiday"} ($actualStart to $actualEnd)"
        )
    )

    val daysCount = ChronoUnit.DAYS.between(actualStart, actualEnd).toInt() + 1
    val dateRangeStr = if (actualStart == actualEnd) actualStart.toString() else "$actualStart to $actualEnd"

    return ActionCard.HolidayRangeCard(
        reason = reason?.ifBlank { null } ?: "Academic Holiday",
        dateRange = dateRangeStr,
        daysCount = daysCount,
        mutedClassesCount = mutedCount
    )
}

// ── HELPERS ───────────────────────────────────────────────────────────────


suspend fun ActionExecutor.saveSyllabusTopics(
    courseName: String,
    topicsJson: String,
    examTitle: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val course = if (courseName.isNotBlank()) {
        findCourseFuzzy(courses, courseName)
            ?: return ActionCard.ConfirmationCard("Course Not Found", "Could not find a matching course for \"$courseName\".", "⚠️")
    } else {
        courses.firstOrNull()
            ?: return ActionCard.ConfirmationCard("No Course Found", "Please create a course first before saving syllabus topics.", "⚠️")
    }

    val exams = if (activeSemester != null) examRepo.getExamsForSemester(activeSemester.id).first() else emptyList()
    val matchedExam = examTitle?.takeIf { it.isNotBlank() }?.let { hint ->
        exams.firstOrNull {
            it.courseId == course.id &&
                (it.title.contains(hint, ignoreCase = true) || hint.contains(it.title, ignoreCase = true))
        }
    }

    val existing = repo.getSyllabusTopicsForCourse(course.id)
    val existingKeys = existing.map { "${it.unitTitle.lowercase()}|${it.topicTitle.lowercase()}" }.toMutableSet()
    var nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1

    val parsed = mutableListOf<SyllabusTopic>()
    val trimmed = topicsJson.trim()
    if (trimmed.startsWith("[")) {
        runCatching {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val unit = obj.optString("unitTitle").ifBlank { obj.optString("unit", "Unit 1") }.trim()
                val topic = obj.optString("topicTitle").ifBlank { obj.optString("topic", obj.optString("title")) }.trim()
                val mins = obj.optInt("estimatedMinutes", 45).coerceIn(15, 180)
                if (topic.isNotEmpty() && existingKeys.add("${unit.lowercase()}|${topic.lowercase()}")) {
                    parsed += SyllabusTopic(
                        courseId = course.id,
                        unitTitle = unit,
                        topicTitle = topic,
                        linkedExamId = matchedExam?.id?.toString(),
                        estimatedMinutes = mins,
                        sortOrder = nextOrder++
                    )
                }
            }
        }
    }

    if (parsed.isEmpty()) {
        trimmed.split("\n", ";").map { it.trim().trimStart('-', '*', '•', ' ') }
            .filter { it.length >= 2 }
            .forEach { rawLine ->
                val parts = rawLine.split(":", limit = 2)
                val unit = if (parts.size == 2 && parts[0].length <= 32) parts[0].trim() else "Unit 1"
                val topic = if (parts.size == 2 && parts[0].length <= 32) parts[1].trim() else rawLine
                if (topic.isNotEmpty() && existingKeys.add("${unit.lowercase()}|${topic.lowercase()}")) {
                    parsed += SyllabusTopic(
                        courseId = course.id,
                        unitTitle = unit,
                        topicTitle = topic,
                        linkedExamId = matchedExam?.id?.toString(),
                        estimatedMinutes = 45,
                        sortOrder = nextOrder++
                    )
                }
            }
    }

    if (parsed.isEmpty()) {
        return ActionCard.ConfirmationCard("Nothing New Added", "Those syllabus topics are already in ${course.shortName}.", "ℹ️")
    }

    repo.insertSyllabusTopics(parsed)
    val examNote = matchedExam?.let { " linked to ${it.title}" } ?: ""
    return ActionCard.ConfirmationCard(
        action = "Saved ${parsed.size} Syllabus Topics",
        detail = "Added ${parsed.size} topics to ${course.shortName} (${course.name})$examNote."
    )
}


suspend fun ActionExecutor.generateRevisionPlan(
    courseName: String,
    examTitle: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val course = findCourseFuzzy(courses, courseName)
        ?: return ActionCard.ConfirmationCard("Course Not Found", "Could not find a matching course for \"$courseName\".", "⚠️")

    val card = generateRevisionPlanForCourse(course, examTitle)
    return card ?: ActionCard.ConfirmationCard(
        action = "No Pending Topics",
        detail = "Add uncompleted syllabus topics to ${course.shortName} first so I can schedule study blocks into free gaps.",
        icon = "📚"
    )
}


suspend fun ActionExecutor.generateRevisionPlanIfTopicsExist(course: Course): ActionCard.ConfirmationCard? {
    val topics = repo.getSyllabusTopicsForCourse(course.id)
    if (topics.none { !it.isCompleted }) return null
    return generateRevisionPlanForCourse(course, null)
}


internal suspend fun ActionExecutor.generateRevisionPlanForCourse(
    course: Course,
    examTitle: String?
): ActionCard.ConfirmationCard? {
    val topics = repo.getSyllabusTopicsForCourse(course.id)
    if (topics.none { !it.isCompleted }) return null

    val activeSemester = getOrCreateActiveSemester()
    val allClasses = if (activeSemester != null) repo.getClassesBySemester(activeSemester.id) else emptyList()
    val allExams = if (activeSemester != null) examRepo.getExamsForSemester(activeSemester.id).first() else emptyList()
    val courseExams = allExams.filter { it.courseId == course.id }
    val targetExamId = examTitle?.takeIf { it.isNotBlank() }?.let { hint ->
        courseExams.firstOrNull {
            it.title.contains(hint, ignoreCase = true) || hint.contains(it.title, ignoreCase = true)
        }?.id?.toString()
    }

    val scheduledTasks = RevisionPlanScheduler.planRevisionTasks(
        today = LocalDate.now(),
        nowTime = LocalTime.now(),
        course = course,
        topics = topics,
        courseExams = courseExams,
        allClasses = allClasses,
        allAttendance = repo.allAttendanceFlow.first(),
        existingTasks = repo.allTasksFlow.first(),
        holidays = repo.allHolidaysFlow.first(),
        targetExamId = targetExamId
    )

    if (scheduledTasks.isEmpty()) {
        return ActionCard.ConfirmationCard(
            action = "Revision Plan Up to Date",
            detail = "All remaining ${course.shortName} topics are already scheduled or no free slots are available.",
            icon = "✅"
        )
    }

    scheduledTasks.forEach { repo.insertTask(it) }
    val previewSlots = scheduledTasks.take(3).joinToString(", ") { "${it.dueDate} ${it.dueTime ?: ""}".trim() }
    val suffix = if (scheduledTasks.size > 3) " +${scheduledTasks.size - 3} more" else ""
    return ActionCard.ConfirmationCard(
        action = "Scheduled ${scheduledTasks.size} Study Blocks",
        detail = "${course.shortName}: $previewSlots$suffix"
    )
}

// ── BATCH TIMETABLE IMPORTER (Screenshot / PDF / Multi-Class) ─────────────

/**
 * Imports multiple class sessions in one pass, auto-creating missing courses,
 * skipping exact time collisions, and recording a single undoable batch action.
 */

suspend fun ActionExecutor.batchImportTimetable(
    inputs: List<BatchClassInput>,
    targetSemesterName: String? = null,
    createSemesterIfMissing: Boolean = false,
    activateSemester: Boolean = true,
    startDateHint: String? = null,
    endDateHint: String? = null
): ActionCard.ConfirmationCard {
    if (inputs.isEmpty()) {
        return ActionCard.ConfirmationCard("Nothing to Import", "Provide at least one class entry.", "ℹ️")
    }
    val previousActive = repo.getActiveSemester()
    var createdSemester: Semester? = null
    val targetSemester: Semester = if (!targetSemesterName.isNullOrBlank()) {
        val existingSem = resolveSemesterByName(targetSemesterName)
        if (existingSem != null) {
            if (activateSemester && previousActive?.id != existingSem.id) {
                repo.setActiveSemester(existingSem.id)
            }
            existingSem
        } else if (createSemesterIfMissing) {
            val today = LocalDate.now()
            val start = startDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: today
            val end = endDateHint?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it) } ?: start.plusMonths(6)
            val (actualStart, actualEnd) = if (end.isBefore(start)) start to start.plusMonths(6) else start to end
            val newSem = Semester(
                id = UUID.randomUUID().toString(),
                name = targetSemesterName.trim(),
                startDate = actualStart.toString(),
                endDate = actualEnd.toString(),
                isActive = false
            )
            repo.insertSemester(newSem)
            if (activateSemester) {
                repo.setActiveSemester(newSem.id)
            }
            createdSemester = newSem.copy(isActive = activateSemester)
            newSem
        } else {
            return ActionCard.ConfirmationCard(
                action = "Semester Not Found",
                detail = "Semester \"$targetSemesterName\" does not exist yet. Say \"create new $targetSemesterName and import\" to create it first.",
                icon = "⚠️"
            )
        }
    } else {
        previousActive ?: getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.", "⚠️")
    }

    val inserted = mutableListOf<ClassSession>()
    val createdCourses = mutableListOf<Course>()
    val createdCourseNames = mutableListOf<String>()
    val skippedConflicts = mutableListOf<String>()
    val existingCourseIds = repo.getCoursesBySemester(targetSemester.id).map { it.id }.toMutableSet()

    for (entry in inputs) {
        val cleanName = entry.courseName.trim()
        if (cleanName.isBlank()) continue

        val (course, wasCreated) = getOrCreateCourseInSemester(
            semesterId = targetSemester.id,
            courseHint = cleanName,
            shortNameHint = entry.shortName,
            professorHint = entry.professor,
            roomHint = entry.room
        )
        var resolvedCourse = course
        if (wasCreated || existingCourseIds.add(course.id)) {
            val updated = course.copy(
                shortName = entry.shortName?.trim()?.takeIf { it.isNotBlank() } ?: course.shortName,
                professor = entry.professor?.trim()?.takeIf { it.isNotBlank() } ?: course.professor
            )
            if (updated != course) {
                repo.updateCourse(updated)
                resolvedCourse = updated
            }
            createdCourses += resolvedCourse
            createdCourseNames += resolvedCourse.shortName
        }

        val dayName = normalizeDayName(entry.dayOfWeek)
        val start = normalizeHhMm(entry.startTime, "09:00")
        val end = normalizeHhMm(entry.endTime, addMinutes(start, 60))
        val conflict = checkTimeConflict(targetSemester.id, dayName, start, end)
        if (conflict != null) {
            skippedConflicts += "${resolvedCourse.shortName} ${dayName.take(3)} $start (clashes with $conflict)"
            continue
        }

        val isOnce = entry.repeatMode.equals("once", ignoreCase = true)
        val session = ClassSession(
            id = UUID.randomUUID().toString(),
            courseId = resolvedCourse.id,
            dayOfWeek = dayName,
            startTime = start,
            endTime = end,
            room = entry.room?.trim()?.takeIf { it.isNotBlank() }
                ?: resolvedCourse.room.takeIf { it.isNotBlank() && !it.equals("TBA", ignoreCase = true) },
            semesterId = targetSemester.id,
            isExtra = isOnce,
            extraDate = if (isOnce) parseFlexibleDate(entry.dayOfWeek)?.toString() ?: LocalDate.now().toString() else null,
            repeatMode = if (isOnce) "once" else "weekly"
        )
        repo.insertClass(session)
        inserted += session
    }

    if (inserted.isNotEmpty() || createdSemester != null || createdCourses.isNotEmpty()) {
        undoStack.push(
            UndoAction.BatchAddedClasses(
                sessions = inserted,
                description = "${inserted.size} imported slots in ${targetSemester.name}",
                createdCourses = createdCourses,
                createdSemester = createdSemester,
                previousActiveSemesterId = previousActive?.id
            )
        )
    }

    val detail = buildString {
        if (createdSemester != null) append("Created '${targetSemester.name}' · ")
        append("Added ${inserted.size} class session(s) to '${targetSemester.name}'")
        if (createdCourseNames.isNotEmpty()) append(" · Created ${createdCourseNames.distinct().joinToString(", ")}")
        if (skippedConflicts.isNotEmpty()) {
            append(" · Skipped ${skippedConflicts.size} conflict(s)")
            val sample = skippedConflicts.take(3).joinToString("; ")
            append(" ($sample${if (skippedConflicts.size > 3) ", ..." else ""})")
            if (inserted.isEmpty()) {
                append("\nTip: Ask to \"create new semester and import\" to keep them separate from '${targetSemester.name}'.")
            }
        }
    }
    return ActionCard.ConfirmationCard(
        action = if (inserted.isNotEmpty()) "Timetable Imported ✓" else "Import Skipped Conflicts",
        detail = detail,
        icon = if (inserted.isNotEmpty()) "📅" else "⚠️",
        canUndo = inserted.isNotEmpty() || createdSemester != null || createdCourses.isNotEmpty()
    )
}

// ── EXAM READINESS & SYLLABUS AUDIT ───────────────────────────────────────

/**
 * Scores exam readiness (0-100) by combining syllabus coverage, days until exam,
 * scheduled revision blocks, and current attendance safety.
 */

suspend fun ActionExecutor.toggleSyllabusTopic(
    topicHint: String,
    courseHint: String? = null,
    completed: Boolean? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
    val targetCourse = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
    val allTopics = if (targetCourse != null) {
        repo.getSyllabusTopicsForCourse(targetCourse.id)
    } else {
        val activeCourseIds = courses.map { it.id }.toHashSet()
        repo.getAllSyllabusTopics().filter { it.courseId in activeCourseIds }
    }
    val cleanHint = topicHint.trim().lowercase()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Topic Not Specified", "Provide a syllabus topic name to toggle.", "ℹ️")
    }
    val match = allTopics.firstOrNull {
        it.topicTitle.lowercase().contains(cleanHint) ||
            cleanHint.contains(it.topicTitle.lowercase()) ||
            it.unitTitle.lowercase().contains(cleanHint)
    } ?: return ActionCard.ConfirmationCard(
        action = "Topic Not Found",
        detail = "Could not find a syllabus topic matching \"$topicHint\".",
        icon = "ℹ️"
    )

    val newState = completed ?: !match.isCompleted
    repo.updateSyllabusTopic(match.copy(isCompleted = newState))
    val stateLabel = if (newState) "Completed" else "Pending"
    return ActionCard.ConfirmationCard(
        action = "Syllabus Updated ✓",
        detail = "\"${match.topicTitle}\" (${match.unitTitle}) marked $stateLabel."
    )
}


suspend fun ActionExecutor.toggleSyllabusTopicById(topicId: String): ActionCard.ConfirmationCard {
    val match = repo.getAllSyllabusTopics().firstOrNull { it.id == topicId }
        ?: return ActionCard.ConfirmationCard("Topic Not Found", "Could not locate syllabus item.", "ℹ️")
    val updated = match.copy(isCompleted = !match.isCompleted)
    repo.updateSyllabusTopic(updated)
    return ActionCard.ConfirmationCard(
        action = if (updated.isCompleted) "Topic Completed ✓" else "Topic Reopened",
        detail = "\"${updated.topicTitle}\" (${updated.unitTitle})"
    )
}

// ── PROACTIVE DAILY BRIEFING & CONTEXTUAL CHIPS ───────────────────────────


suspend fun ActionExecutor.updateCourseSettings(
    courseHint: String?,
    minAttendanceGoal: Int? = null,
    roomHint: String? = null,
    professorHint: String? = null
): ActionCard.ConfirmationCard {
    val activeSemester = getOrCreateActiveSemester()
        ?: return ActionCard.ConfirmationCard("No Active Semester", "Set up an active semester first.", "⚠️")
    val courses = repo.getCoursesBySemester(activeSemester.id)
    val course = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
        ?: return ActionCard.ConfirmationCard("Course Not Found", "Specify which course to update.", "⚠️")

    val updated = course.copy(
        minAttendanceRequirement = minAttendanceGoal?.coerceIn(50, 100) ?: course.minAttendanceRequirement,
        room = roomHint?.trim()?.takeIf { it.isNotBlank() } ?: course.room,
        professor = professorHint?.trim()?.takeIf { it.isNotBlank() } ?: course.professor
    )
    repo.updateCourse(updated)
    undoStack.push(UndoAction.UpdatedCourse(course))

    val changes = buildList {
        minAttendanceGoal?.let { add("Goal ${it.coerceIn(50, 100)}%") }
        roomHint?.takeIf { it.isNotBlank() }?.let { add("Room $it") }
        professorHint?.takeIf { it.isNotBlank() }?.let { add("Prof. $it") }
    }.ifEmpty { listOf("Settings unchanged") }.joinToString(" · ")

    return ActionCard.ConfirmationCard(
        action = "Updated ${course.shortName} ✓",
        detail = "${course.name}: $changes",
        canUndo = true
    )
}


suspend fun ActionExecutor.removeHoliday(dateHint: String?, reasonHint: String? = null): ActionCard.ConfirmationCard {
    val all = repo.allHolidaysFlow.first()
    val targetDate = dateHint?.trim()?.takeIf { it.isNotBlank() }?.let { parseFlexibleDate(it)?.toString() ?: it }
    val matches = all.filter { h ->
        (targetDate != null && h.date == targetDate) ||
            (!reasonHint.isNullOrBlank() && h.reason.contains(reasonHint, ignoreCase = true))
    }.ifEmpty {
        if (targetDate == null && reasonHint.isNullOrBlank()) emptyList() else emptyList()
    }
    if (matches.isEmpty()) {
        return ActionCard.ConfirmationCard("Holiday Not Found", "No matching holiday found to remove.", "ℹ️")
    }
    matches.forEach { repo.removeHoliday(it) }
    undoStack.push(UndoAction.RemovedHolidays(matches, matches.first().reason))
    return ActionCard.ConfirmationCard(
        action = "Holiday Removed ✓",
        detail = "Removed ${matches.size} holiday entry(s): ${matches.joinToString { "${it.reason} (${it.date})" }}",
        icon = "🗑️",
        canUndo = true
    )
}


suspend fun ActionExecutor.removeHolidayById(holidayId: String): ActionCard.ConfirmationCard {
    val match = repo.allHolidaysFlow.first().firstOrNull { it.id == holidayId }
        ?: return ActionCard.ConfirmationCard("Already Removed", "Holiday entry not found.", "ℹ️")
    repo.removeHoliday(match)
    undoStack.push(UndoAction.RemovedHolidays(listOf(match), "${match.reason} (${match.date})"))
    return ActionCard.ConfirmationCard(
        action = "Holiday Removed ✓",
        detail = "${match.reason} on ${match.date}",
        icon = "🗑️",
        canUndo = true
    )
}


suspend fun ActionExecutor.deleteTask(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Task", "Tell me which task name to delete.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val activeCourseIds = if (activeSem != null) {
        repo.getCoursesBySemester(activeSem.id).map { it.id }.toHashSet()
    } else emptySet()
    val allTasks = repo.allTasksFlow.first().filter { it.courseId == null || it.courseId in activeCourseIds }
    val match = allTasks.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Task Not Found", "No task matching \"$cleanHint\" found.", "ℹ️")
    repo.deleteTask(match)
    undoStack.push(UndoAction.DeletedTask(match))
    return ActionCard.ConfirmationCard(
        action = "Task Deleted ✓",
        detail = "Deleted \"${match.title}\".",
        icon = "🗑️",
        canUndo = true
    )
}


suspend fun ActionExecutor.markExamDone(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Exam", "Tell me which exam title to mark completed.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val exams = if (activeSem != null) examRepo.getExamsBySemester(activeSem.id) else emptyList()
    val match = exams.filter { !it.isCompleted }.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Exam Not Found", "No upcoming exam matching \"$cleanHint\" found.", "ℹ️")
    examRepo.updateExam(match.copy(isCompleted = true))
    undoStack.push(UndoAction.UpdatedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Completed ✓",
        detail = "Marked \"${match.title}\" as completed.",
        canUndo = true
    )
}


suspend fun ActionExecutor.markExamDoneById(examId: Long): ActionCard.ConfirmationCard {
    val match = examRepo.getExamById(examId)
        ?: return ActionCard.ConfirmationCard("Exam Not Found", "Could not locate exam.", "ℹ️")
    examRepo.updateExam(match.copy(isCompleted = true))
    undoStack.push(UndoAction.UpdatedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Completed ✓",
        detail = "Marked \"${match.title}\" as completed.",
        canUndo = true
    )
}


suspend fun ActionExecutor.deleteExam(titleHint: String): ActionCard.ConfirmationCard {
    val cleanHint = titleHint.trim()
    if (cleanHint.isEmpty()) {
        return ActionCard.ConfirmationCard("Specify Exam", "Tell me which exam title to delete.", "ℹ️")
    }
    val activeSem = getOrCreateActiveSemester()
    val exams = if (activeSem != null) examRepo.getExamsBySemester(activeSem.id) else emptyList()
    val match = exams.firstOrNull {
        it.title.contains(cleanHint, ignoreCase = true) || cleanHint.contains(it.title, ignoreCase = true)
    } ?: return ActionCard.ConfirmationCard("Exam Not Found", "No exam matching \"$cleanHint\" found.", "ℹ️")
    examRepo.deleteExam(match)
    undoStack.push(UndoAction.DeletedExam(match))
    return ActionCard.ConfirmationCard(
        action = "Exam Deleted ✓",
        detail = "Deleted \"${match.title}\" (${match.examDate}).",
        icon = "🗑️",
        canUndo = true
    )
}

