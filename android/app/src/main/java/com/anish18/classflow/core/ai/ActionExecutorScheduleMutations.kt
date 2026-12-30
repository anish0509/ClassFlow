package com.anish18.classflow.core.ai

import com.anish18.classflow.core.ai.ActionExecutor.BatchClassInput
import com.anish18.classflow.core.ai.ActionExecutor.UndoAction
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Course
import com.anish18.classflow.core.data.model.Semester
import com.anish18.classflow.core.data.model.isActiveOnDate
import java.time.LocalDate
import java.util.UUID

/**
 * Class schedule mutations (add, delete, reschedule, cancel, swap, batch import)
 * for Flow AI's ActionExecutor.
 */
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
