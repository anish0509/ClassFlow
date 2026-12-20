package com.anish18.classflow.core.ai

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
class ActionExecutor @Inject constructor(
    private val repo: TimetableRepository,
    private val examRepo: ExamRepository,
    private val matcher: SemanticCourseMatcher
) {

    private val vibrantColors = listOf(
        "#0A84FF", "#5E5CE6", "#FF375F", "#30D158",
        "#FF9F0A", "#BF5AF2", "#64D2FF", "#FF453A"
    )

    sealed class UndoAction {
        data class DeletedClassSessions(
            val sessions: List<ClassSession>,
            val courseName: String,
            val description: String,
            val deletedAttendance: List<Attendance> = emptyList()
        ) : UndoAction()

        data class CancelledSession(
            val session: ClassSession,
            val courseName: String,
            val date: String,
            val previousAttendance: Attendance?,
            val description: String
        ) : UndoAction()

        data class CancelledFutureOccurrences(
            val deletedOneTimeSessions: List<ClassSession>,
            val deletedAttendanceForOneTime: List<Attendance>,
            val insertedCancelledAttendance: List<Attendance>,
            val previousAttendance: List<Attendance>,
            val courseName: String,
            val description: String
        ) : UndoAction()

        data class AddedClassSession(
            val session: ClassSession,
            val courseName: String,
            val description: String
        ) : UndoAction()

        data class RescheduledClassSession(
            val originalSession: ClassSession,
            val updatedSession: ClassSession,
            val description: String,
            val movedSession: ClassSession? = null,
            val cancelledAttendance: Attendance? = null,
            val previousAttendance: Attendance? = null
        ) : UndoAction()

        data class SwappedClassSessions(
            val session1Before: ClassSession,
            val session2Before: ClassSession,
            val description: String
        ) : UndoAction()

        data class DeclaredHolidayRange(
            val holidays: List<com.anish18.classflow.core.data.model.Holiday>,
            val description: String
        ) : UndoAction()

        data class BatchAddedClasses(
            val sessions: List<ClassSession>,
            val description: String
        ) : UndoAction()

        data class AddedTask(
            val task: Task
        ) : UndoAction()

        data class CompletedTask(
            val originalTask: Task
        ) : UndoAction()

        data class DeletedTask(
            val originalTask: Task
        ) : UndoAction()

        data class UpdatedCourse(
            val originalCourse: Course
        ) : UndoAction()

        data class RemovedHolidays(
            val holidays: List<com.anish18.classflow.core.data.model.Holiday>,
            val description: String
        ) : UndoAction()

        data class UpdatedExam(
            val originalExam: Exam
        ) : UndoAction()

        data class DeletedExam(
            val originalExam: Exam
        ) : UndoAction()
    }

    data class BatchClassInput(
        val courseName: String,
        val shortName: String? = null,
        val professor: String? = null,
        val dayOfWeek: String,
        val startTime: String,
        val endTime: String,
        val room: String? = null,
        val repeatMode: String = "weekly"
    )

    private val undoStack = java.util.ArrayDeque<UndoAction>()

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    // ── TODAY'S SCHEDULE ──────────────────────────────────────────────────────

    suspend fun getTodaySchedule(): ActionCard.TodayScheduleCard {
        return getScheduleForDate(LocalDate.now().toString(), "Today")
    }

    suspend fun getScheduleForDate(dateStr: String, label: String? = null): ActionCard.TodayScheduleCard {
        val targetDate = runCatching { LocalDate.parse(dateStr) }.getOrDefault(LocalDate.now())
        val displayLabel = label ?: run {
            val now = LocalDate.now()
            when (targetDate) {
                now -> "Today"
                now.plusDays(1) -> "Tomorrow"
                now.minusDays(1) -> "Yesterday"
                else -> targetDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
            }
        }

        val academicHoliday = repo.allHolidaysFlow.first()
            .firstOrNull { it.isAcademic && it.date == targetDate.toString() }
        if (academicHoliday != null) {
            return ActionCard.TodayScheduleCard(
                entries = emptyList(),
                dateLabel = displayLabel,
                holidayReason = academicHoliday.reason
            )
        }

        val activeSemester = getOrCreateActiveSemester()
        val sessions: List<ClassSession> = if (activeSemester != null) {
            repo.getClassesBySemester(activeSemester.id)
                .filter { it.isActiveOnDate(targetDate) }
                .sortedBy { it.startTime }
        } else emptyList()

        val nowTime = LocalTime.now()
        val isToday = targetDate == LocalDate.now()

        val entries = sessions.mapNotNull { session ->
            val course = repo.getCourseById(session.courseId) ?: return@mapNotNull null

            val att = repo.getAttendanceForClassAndDate(session.id, targetDate.toString())
            val isCancelled = AttendanceStatus.isCancelled(att?.status)

            var isOngoing = false
            var isPast = false
            if (isToday) {
                val start = runCatching { LocalTime.parse(session.startTime) }.getOrNull()
                val end = runCatching { LocalTime.parse(session.endTime) }.getOrNull()
                if (start != null && end != null) {
                    isOngoing = !nowTime.isBefore(start) && nowTime.isBefore(end)
                    isPast = nowTime.isAfter(end)
                }
            } else if (targetDate.isBefore(LocalDate.now())) {
                isPast = true
            }

            ActionCard.ScheduleEntry(
                courseName = course.name,
                courseColor = course.color,
                startTime = session.startTime,
                endTime = session.endTime,
                room = session.room,
                isOngoing = isOngoing && !isCancelled,
                isPast = isPast,
                isCancelled = isCancelled,
                classId = session.id,
                courseId = course.id,
                dateStr = targetDate.toString(),
                attendanceStatus = att?.status
            )
        }
        return ActionCard.TodayScheduleCard(entries, dateLabel = displayLabel)
    }

    // ── NEXT CLASS ────────────────────────────────────────────────────────────

    suspend fun getNextClass(): ActionCard.TodayScheduleCard {
        val now = LocalTime.now()
        val today = LocalDate.now()
        val academicHoliday = repo.allHolidaysFlow.first()
            .firstOrNull { it.isAcademic && it.date == today.toString() }
        if (academicHoliday != null) {
            return ActionCard.TodayScheduleCard(emptyList(), dateLabel = "Today", holidayReason = academicHoliday.reason)
        }
        val nowMinutes = now.hour * 60 + now.minute

        val activeSemester = getOrCreateActiveSemester()
        val todaySessions = if (activeSemester != null) {
            repo.getClassesBySemester(activeSemester.id)
                .filter { it.isActiveOnDate(today) }
                .filter { session ->
                    val att = repo.getAttendanceForClassAndDate(session.id, today.toString())
                    !AttendanceStatus.isCancelled(att?.status)
                }
                .sortedBy { it.startTime }
        } else emptyList()

        val next = todaySessions.firstOrNull { session ->
            val parts = session.startTime.split(":")
            val start = (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 +
                        (parts.getOrNull(1)?.toIntOrNull() ?: 0)
            start > nowMinutes
        }

        val entry = next?.let { session ->
            val course = repo.getCourseById(session.courseId) ?: return@let null
            ActionCard.ScheduleEntry(
                courseName = course.name,
                courseColor = course.color,
                startTime = session.startTime,
                endTime = session.endTime,
                room = session.room
            )
        }
        return ActionCard.TodayScheduleCard(listOfNotNull(entry))
    }

    // ── FREE TIME ─────────────────────────────────────────────────────────────

    suspend fun getFreeTimeToday(): ActionCard.FreeTimeCard {
        val card = getTodaySchedule()
        val dayStart = 8 * 60   // 08:00
        val dayEnd   = 22 * 60  // 22:00

        val occupied = card.entries.filter { !it.isCancelled }.map { e ->
            val sp = e.startTime.split(":")
            val ep = e.endTime.split(":")
            (sp.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (sp.getOrNull(1)?.toIntOrNull() ?: 0) to
            (ep.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (ep.getOrNull(1)?.toIntOrNull() ?: 0)
        }.sortedBy { it.first }

        val windows = mutableListOf<ActionCard.FreeWindow>()
        var cursor = dayStart

        for ((start, end) in occupied) {
            if (start > cursor) {
                windows += ActionCard.FreeWindow(
                    startTime = formatMinutes(cursor),
                    endTime = formatMinutes(start),
                    durationMinutes = start - cursor
                )
            }
            cursor = maxOf(cursor, end)
        }
        if (cursor < dayEnd) {
            windows += ActionCard.FreeWindow(
                startTime = formatMinutes(cursor),
                endTime = formatMinutes(dayEnd),
                durationMinutes = dayEnd - cursor
            )
        }
        val totalFree = windows.sumOf { it.durationMinutes }
        return ActionCard.FreeTimeCard(windows = windows, totalFreeMinutes = totalFree)
    }

    // ── ATTENDANCE (Course Details Formula) ───────────────────────────────────

    suspend fun getAttendanceSummary(courseFilter: String?): ActionCard.AttendanceCard {
        val activeSemester = getOrCreateActiveSemester()
        val courses: List<Course> = if (activeSemester != null) {
            repo.getCoursesBySemester(activeSemester.id)
        } else emptyList()

        val filtered = if (courseFilter != null) {
            courses.filter {
                it.name.contains(courseFilter, ignoreCase = true) ||
                it.shortName.contains(courseFilter, ignoreCase = true)
            }
        } else courses

        val holidays = repo.allHolidaysFlow.first().filter { it.isAcademic }
        val holidayDateSet = holidays.map { it.date }.toSet()
        val semStart = activeSemester?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val semEnd = activeSemester?.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val today = LocalDate.now()
        val nowTime = LocalTime.now()

        val rows = filtered.map { course ->
            val courseClasses = repo.getClassesBySemester(course.semesterId ?: "").filter { it.courseId == course.id }
            val records = repo.getAttendanceForCourse(course.id)
            computeCourseAttendanceRow(
                course = course,
                courseClasses = courseClasses,
                records = records,
                holidayDateSet = holidayDateSet,
                semStart = semStart,
                semEnd = semEnd,
                today = today,
                nowTime = nowTime
            )
        }
        return ActionCard.AttendanceCard(rows)
    }

    suspend fun getLowAttendance(): ActionCard.AttendanceCard {
        val summary = getAttendanceSummary(null)
        val lowRows = summary.rows.filter { it.percentage < (it.minRequired ?: 75) }
        return ActionCard.AttendanceCard(lowRows)
    }

    // ── STATS DASHBOARD ───────────────────────────────────────────────────────

    suspend fun getStats(): ActionCard.StatsCard {
        val att = getAttendanceSummary(null)
        val coursesCount = att.rows.size
        val avgAttendance = if (att.rows.isNotEmpty()) {
            att.rows.map { it.percentage }.average().toFloat()
        } else 100f

        val pendingTasks = repo.getPendingTasks().size
        val activeSem = getOrCreateActiveSemester()
        val todayStr = LocalDate.now().toString()
        val upcomingExams = if (activeSem != null) {
            examRepo.getExamsBySemester(activeSem.id).count { !it.isCompleted && it.examDate >= todayStr }
        } else 0

        val todaySchedule = getTodaySchedule()
        val nextClass = getNextClass().entries.firstOrNull()?.let { "${it.courseName} at ${it.startTime}" }

        return ActionCard.StatsCard(
            totalCourses = coursesCount,
            overallAttendance = avgAttendance,
            pendingTasks = pendingTasks,
            upcomingExams = upcomingExams,
            classesToday = todaySchedule.entries.size,
            nextClass = nextClass
        )
    }

    // ── TASKS ─────────────────────────────────────────────────────────────────

    suspend fun getUpcomingTasks(limit: Int): ActionCard.TasksCard {
        val activeSemester = getOrCreateActiveSemester()
        val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
        val courseMap = courses.associateBy { it.id }

        val today = LocalDate.now().toString()
        val pending = repo.getPendingTasks()
            .filter { it.courseId == null || courseMap.containsKey(it.courseId) }
            .sortedWith(compareBy({ it.dueDate ?: "9999-99-99" }, { it.createdAt }))
            .take(limit)

        val entries = pending.map { task ->
            ActionCard.TaskEntry(
                id = task.id,
                title = task.title,
                dueDate = task.dueDate,
                priority = task.priority,
                courseName = task.courseId?.let { courseMap[it]?.name },
                isOverdue = task.dueDate != null && task.dueDate < today
            )
        }
        return ActionCard.TasksCard(entries)
    }

    suspend fun addTask(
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

    suspend fun markTaskDone(titleHint: String): ActionCard.ConfirmationCard {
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

    suspend fun markTaskDoneById(taskId: String): ActionCard.ConfirmationCard {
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

    suspend fun markSessionAttendance(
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

    suspend fun getOrCreateCourse(courseHint: String?, roomHint: String? = null): Course? {
        val activeSemester = getOrCreateActiveSemester() ?: return null
        val courses = repo.getCoursesBySemester(activeSemester.id)
        return if (!courseHint.isNullOrBlank()) {
            findCourseFuzzy(courses, courseHint) ?: run {
                val newCourse = Course(
                    id = UUID.randomUUID().toString(),
                    name = courseHint.trim(),
                    shortName = courseHint.take(8).trim(),
                    professor = "TBA",
                    credits = 3,
                    room = roomHint ?: "TBA",
                    color = vibrantColors[courses.size % vibrantColors.size],
                    semesterId = activeSemester.id
                )
                repo.insertCourse(newCourse)
                newCourse
            }
        } else {
            courses.firstOrNull() ?: run {
                val newCourse = Course(
                    id = UUID.randomUUID().toString(),
                    name = "General Class",
                    shortName = "GEN",
                    professor = "TBA",
                    credits = 3,
                    room = roomHint ?: "TBA",
                    color = vibrantColors.first(),
                    semesterId = activeSemester.id
                )
                repo.insertCourse(newCourse)
                newCourse
            }
        }
    }

    // ── ADD CLASS ─────────────────────────────────────────────────────────────

    suspend fun addClass(
        courseHint: String?,
        dayHint: String?,
        startTime: String?,
        endTime: String?,
        roomHint: String?,
        repeatMode: String
    ): ActionCard.ConfirmationCard {
        val activeSemester = getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")

        val course = getOrCreateCourse(courseHint, roomHint)
            ?: return ActionCard.ConfirmationCard("Error", "Could not find or create course.")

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
            semesterId = activeSemester.id,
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

        val conflict = checkTimeConflict(activeSemester.id, dayOfWeek, start, end, session.id)
        val conflictMsg = if (conflict != null) "\n⚠️ Note: Overlaps with $conflict" else ""

        return ActionCard.ConfirmationCard(
            action = "Class Added ✓",
            detail = "${course.name} · $dayOfWeek $start – $end" +
                (session.room?.let { " · Room $it" } ?: "") +
                (if (isExtra) " (One-time on ${extraDate ?: "today"})" else " (Weekly)") +
                conflictMsg,
            canUndo = true
        )
    }

    suspend fun commitPendingClassSession(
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

    suspend fun deleteClasses(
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

    suspend fun revertLastAction(): ActionCard.ConfirmationCard {
        if (undoStack.isEmpty()) {
            return ActionCard.ConfirmationCard(
                action = "Nothing to Revert",
                detail = "No recent class deletions, cancellations, or modifications to undo.",
                icon = "ℹ️"
            )
        }

        val action = undoStack.pop()
        return when (action) {
            is UndoAction.DeletedClassSessions -> {
                action.sessions.forEach { session ->
                    repo.insertClass(session)
                }
                action.deletedAttendance.forEach { att ->
                    repo.upsertAttendance(att)
                }
                ActionCard.ConfirmationCard(
                    action = "Schedule Restored ✓",
                    detail = "Successfully restored ${action.description} (${action.sessions.size} class session(s)) back to your timetable!",
                    icon = "🔄"
                )
            }

            is UndoAction.CancelledFutureOccurrences -> {
                action.deletedOneTimeSessions.forEach { repo.insertClass(it) }
                action.deletedAttendanceForOneTime.forEach { repo.upsertAttendance(it) }
                val prevById = action.previousAttendance.associateBy { it.id }
                action.insertedCancelledAttendance.forEach { ins ->
                    val prev = prevById[ins.id]
                    if (prev != null) {
                        repo.upsertAttendance(prev)
                    } else {
                        repo.deleteAttendance(ins)
                    }
                }
                ActionCard.ConfirmationCard(
                    action = "Upcoming Classes Restored ✓",
                    detail = "Restored ${action.description}.",
                    icon = "🔄"
                )
            }

            is UndoAction.CancelledSession -> {
                if (action.previousAttendance != null) {
                    repo.upsertAttendance(action.previousAttendance)
                } else {
                    val current = repo.getAttendanceForClassAndDate(action.session.id, action.date)
                    if (current != null) {
                        repo.deleteAttendance(current)
                    }
                }
                ActionCard.ConfirmationCard(
                    action = "Class Restored ✓",
                    detail = "Reverted cancellation! ${action.courseName} is back on your schedule for ${action.date}.",
                    icon = "🔄"
                )
            }

            is UndoAction.AddedClassSession -> {
                repo.deleteClass(action.session)
                ActionCard.ConfirmationCard(
                    action = "Addition Reverted ✓",
                    detail = "Removed newly added class: ${action.description}.",
                    icon = "↩️"
                )
            }

            is UndoAction.RescheduledClassSession -> {
                if (action.movedSession != null) {
                    repo.deleteClass(action.movedSession)
                }
                if (action.previousAttendance != null) {
                    repo.upsertAttendance(action.previousAttendance)
                } else if (action.cancelledAttendance != null) {
                    repo.deleteAttendance(action.cancelledAttendance)
                }
                repo.updateClass(action.originalSession)
                ActionCard.ConfirmationCard(
                    action = "Reschedule Reverted ✓",
                    detail = "Reverted ${action.description} back to its original time (${action.originalSession.startTime}–${action.originalSession.endTime}).",
                    icon = "🔄"
                )
            }

            is UndoAction.SwappedClassSessions -> {
                repo.updateClass(action.session1Before)
                repo.updateClass(action.session2Before)
                ActionCard.ConfirmationCard(
                    action = "Swap Reverted ✓",
                    detail = "Restored ${action.description} back to their original times.",
                    icon = "🔄"
                )
            }

            is UndoAction.DeclaredHolidayRange -> {
                action.holidays.forEach { h ->
                    repo.removeHoliday(h)
                }
                ActionCard.ConfirmationCard(
                    action = "Holidays Reverted ✓",
                    detail = "Removed declared holiday period: ${action.description}.",
                    icon = "🔄"
                )
            }

            is UndoAction.BatchAddedClasses -> {
                action.sessions.forEach { repo.deleteClass(it) }
                ActionCard.ConfirmationCard(
                    action = "Batch Import Reverted ✓",
                    detail = "Removed ${action.sessions.size} imported class session(s) (${action.description}).",
                    icon = "↩️"
                )
            }

            is UndoAction.AddedTask -> {
                repo.deleteTask(action.task)
                ActionCard.ConfirmationCard(
                    action = "Task Removed ✓",
                    detail = "Reverted added task \"${action.task.title}\".",
                    icon = "↩️"
                )
            }

            is UndoAction.CompletedTask -> {
                repo.updateTask(action.originalTask)
                ActionCard.ConfirmationCard(
                    action = "Task Reopened ✓",
                    detail = "Restored \"${action.originalTask.title}\" back to pending tasks.",
                    icon = "🔄"
                )
            }

            is UndoAction.DeletedTask -> {
                repo.insertTask(action.originalTask)
                ActionCard.ConfirmationCard(
                    action = "Task Restored ✓",
                    detail = "Restored \"${action.originalTask.title}\" back to your task list.",
                    icon = "🔄"
                )
            }

            is UndoAction.UpdatedCourse -> {
                repo.updateCourse(action.originalCourse)
                ActionCard.ConfirmationCard(
                    action = "Course Restored ✓",
                    detail = "Reverted changes to ${action.originalCourse.name}.",
                    icon = "🔄"
                )
            }

            is UndoAction.RemovedHolidays -> {
                repo.addHolidays(action.holidays)
                ActionCard.ConfirmationCard(
                    action = "Holiday Restored ✓",
                    detail = "Restored ${action.description}.",
                    icon = "🔄"
                )
            }

            is UndoAction.UpdatedExam -> {
                examRepo.updateExam(action.originalExam)
                ActionCard.ConfirmationCard(
                    action = "Exam Reopened ✓",
                    detail = "Marked \"${action.originalExam.title}\" as upcoming again.",
                    icon = "🔄"
                )
            }

            is UndoAction.DeletedExam -> {
                examRepo.addExam(action.originalExam.copy(id = 0))
                ActionCard.ConfirmationCard(
                    action = "Exam Restored ✓",
                    detail = "Restored \"${action.originalExam.title}\" (${action.originalExam.examDate}).",
                    icon = "🔄"
                )
            }
        }
    }

    // ── RESCHEDULE CLASS ──────────────────────────────────────────────────────

    suspend fun rescheduleClass(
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

    private suspend fun checkTimeConflict(
        semesterId: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        excludeSessionId: String? = null
    ): String? {
        val classes = repo.getClassesBySemester(semesterId)
            .filter { it.dayOfWeek.equals(dayOfWeek, ignoreCase = true) && it.id != excludeSessionId }
        val newStart = parseMinutes(startTime) ?: return null
        val newEnd = parseMinutes(endTime) ?: (newStart + 60)

        for (c in classes) {
            val cStart = parseMinutes(c.startTime) ?: continue
            val cEnd = parseMinutes(c.endTime) ?: (cStart + 60)
            if (maxOf(newStart, cStart) < minOf(newEnd, cEnd)) {
                val course = repo.getCourseById(c.courseId)
                return "${course?.name ?: "another class"} (${c.startTime}–${c.endTime})"
            }
        }
        return null
    }

    private fun parseMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun parseFlexibleDate(hint: String): LocalDate? {
        val q = hint.trim().lowercase()
        val today = LocalDate.now()
        if (q.contains("today")) return today
        if (q.contains("tomorrow")) return today.plusDays(1)
        if (q.contains("yesterday")) return today.minusDays(1)

        val weekdays = mapOf(
            "monday" to java.time.DayOfWeek.MONDAY,
            "tuesday" to java.time.DayOfWeek.TUESDAY,
            "wednesday" to java.time.DayOfWeek.WEDNESDAY,
            "thursday" to java.time.DayOfWeek.THURSDAY,
            "friday" to java.time.DayOfWeek.FRIDAY,
            "saturday" to java.time.DayOfWeek.SATURDAY,
            "sunday" to java.time.DayOfWeek.SUNDAY
        )
        for ((name, dow) in weekdays) {
            if (q.contains(name)) {
                var d = today
                while (d.dayOfWeek != dow) {
                    d = d.plusDays(1)
                }
                return d
            }
        }

        return runCatching { LocalDate.parse(q) }.getOrNull()
    }

    // ── ADD COURSE ────────────────────────────────────────────────────────────

    suspend fun addCourse(
        nameHint: String?,
        shortNameHint: String?,
        professorHint: String?,
        roomHint: String?,
        credits: Int
    ): ActionCard.ConfirmationCard {
        val activeSemester = getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.")

        val existing = repo.getCoursesBySemester(activeSemester.id)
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
            semesterId = activeSemester.id,
            minAttendanceRequirement = 75
        )
        repo.insertCourse(course)

        return ActionCard.ConfirmationCard(
            action = "Course Added ✓",
            detail = "${course.name} (${course.shortName}) · ${course.credits} Credits · 75% Target"
        )
    }

    // ── ADD EXAM ──────────────────────────────────────────────────────────────

    suspend fun addExam(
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

    suspend fun getUpcomingExams(limit: Int): ActionCard.ExamsCard {
        val activeSemester = getOrCreateActiveSemester()
        val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
        val courseMap = courses.associateBy { it.id }

        val today = LocalDate.now()
        val todayStr = today.toString()
        val exams = if (activeSemester != null) {
            examRepo.getExamsBySemester(activeSemester.id)
                .filter { !it.isCompleted && it.examDate >= todayStr }
                .sortedBy { it.examDate }
                .take(limit)
        } else emptyList()

        val entries = exams.map { exam ->
            val examDateObj = runCatching { LocalDate.parse(exam.examDate) }.getOrNull()
            val days = if (examDateObj != null) ChronoUnit.DAYS.between(today, examDateObj).toInt() else 0

            ActionCard.ExamEntry(
                id = exam.id,
                title = exam.title,
                examType = exam.examType,
                examDate = exam.examDate,
                examTime = exam.examTime,
                courseName = exam.courseId?.let { courseMap[it]?.name },
                location = exam.location,
                daysUntil = days
            )
        }
        return ActionCard.ExamsCard(entries)
    }

    // ── MARK ATTENDANCE ───────────────────────────────────────────────────────

    suspend fun markAttendance(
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

    suspend fun getCourseSummary(): ActionCard.AttendanceCard = getAttendanceSummary(null)

    // ── HOLIDAY ───────────────────────────────────────────────────────────────

    suspend fun addHoliday(dateHint: String, reason: String?): ActionCard.ConfirmationCard {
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

    suspend fun simulateAttendance(
        courseHint: String?,
        scenarioHint: String?
    ): ActionCard.WhatIfCard {
        val scenario = scenarioHint?.trim()?.ifBlank { null } ?: "Skipping upcoming session(s)"
        val summary = getAttendanceSummary(null)

        val mentionedDate = scenarioHint?.let { parseFlexibleDate(it) }
        val activeSem = getOrCreateActiveSemester()
        val semSessions = if (activeSem != null) repo.getClassesBySemester(activeSem.id) else emptyList()

        val skipMatch = scenarioHint?.let {
            Regex("""(\d+)\s*(?:classes|class|lectures|sessions)""", RegexOption.IGNORE_CASE).find(it)
        }
        val explicitSkipCount = skipMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

        val activeCourses = getActiveCourses()
        val targetRows = if (!courseHint.isNullOrBlank()) {
            val matchedCourse = findCourseFuzzy(activeCourses, courseHint)
            if (matchedCourse != null) {
                summary.rows.filter { it.courseName.equals(matchedCourse.name, ignoreCase = true) }
            } else {
                summary.rows.filter { it.courseName.contains(courseHint, ignoreCase = true) }
            }
        } else if (mentionedDate != null) {
            val daySessions = semSessions.filter { it.isActiveOnDate(mentionedDate) }
            val courseIdsOnDay = daySessions.map { it.courseId }.toSet()
            val coursesOnDay = activeCourses.filter { courseIdsOnDay.contains(it.id) }.map { it.name.lowercase() }
            summary.rows.filter { r -> coursesOnDay.contains(r.courseName.lowercase()) }
        } else {
            summary.rows
        }.ifEmpty { summary.rows }

        val whatIfRows = targetRows.map { row ->
            val skipsForCourse: Int = explicitSkipCount ?: run {
                if (mentionedDate != null) {
                    val c = activeCourses.firstOrNull { it.name.equals(row.courseName, ignoreCase = true) }
                    if (c != null) semSessions.count { it.courseId == c.id && it.isActiveOnDate(mentionedDate) }.coerceAtLeast(1)
                    else 1
                } else 1
            }

            val curA = row.attended
            val curT = row.total
            val newT = curT + skipsForCourse
            val projectedPct = if (newT > 0) ((curA.toFloat() / newT.toFloat()) * 100f) else 100f
            val delta = projectedPct - row.percentage
            val target = row.minRequired ?: 75
            val atRisk = projectedPct < target

            ActionCard.WhatIfRow(
                courseName = row.courseName,
                courseColor = row.courseColor,
                currentPct = row.percentage,
                projectedPct = projectedPct,
                deltaPct = delta,
                targetPct = target,
                isAtRisk = atRisk
            )
        }

        val riskCount = whatIfRows.count { it.isAtRisk }
        val isSafe = riskCount == 0

        val recommendation = if (isSafe) {
            "✅ All simulated courses stay comfortably above your target requirement. You can safely take this off without risking attendance criteria!"
        } else {
            val riskyCourses = whatIfRows.filter { it.isAtRisk }.joinToString { it.courseName }
            "⚠️ Attendance Warning: $riskyCourses will drop below the requirement threshold! Skipping is not recommended."
        }

        return ActionCard.WhatIfCard(
            scenario = scenario,
            rows = whatIfRows,
            recommendation = recommendation,
            isSafeOverall = isSafe
        )
    }

    // ── SUDDEN CLASS CANCELLATION & GAP UTILIZATION ────────────────────────────

    suspend fun reportClassCancelled(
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

    suspend fun swapClasses(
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

    suspend fun declareHolidayRange(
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

    private suspend fun getOrCreateActiveSemester(): Semester? {
        val existing = repo.getActiveSemester()
        if (existing != null) return existing

        // Check if any semester exists
        val currentYear = LocalDate.now().year
        val newSemester = Semester(
            id = UUID.randomUUID().toString(),
            name = "Semester $currentYear",
            startDate = "$currentYear-01-01",
            endDate = "$currentYear-12-31",
            isActive = true
        )
        repo.insertSemester(newSemester)
        return newSemester
    }

    fun findCourseFuzzy(courses: List<Course>, hint: String): Course? {
        val match = matcher.findBestCourse(courses, hint)
        return when (match) {
            is SemanticCourseMatcher.MatchResult.ConfidentMatch -> match.course
            is SemanticCourseMatcher.MatchResult.Ambiguous -> match.candidates.firstOrNull()
            SemanticCourseMatcher.MatchResult.None -> {
                // Secondary fallback
                val h = hint.trim().lowercase()
                courses.firstOrNull {
                    it.name.lowercase() == h ||
                    it.shortName.lowercase() == h ||
                    it.name.contains(h, ignoreCase = true) ||
                    it.shortName.contains(h, ignoreCase = true)
                }
            }
        }
    }

    suspend fun getActiveCourses(): List<Course> {
        val sem = getOrCreateActiveSemester() ?: return emptyList()
        return repo.getCoursesBySemester(sem.id)
    }

    fun matchCourse(courses: List<Course>, hint: String): SemanticCourseMatcher.MatchResult {
        return matcher.findBestCourse(courses, hint)
    }

    suspend fun getKnownRooms(): List<String> {
        val activeSemester = getOrCreateActiveSemester() ?: return emptyList()
        val courses = repo.getCoursesBySemester(activeSemester.id)
        val sessions = repo.getClassesBySemester(activeSemester.id)
        val rooms = linkedSetOf<String>()
        courses.forEach { c ->
            c.room.let { r ->
                val clean = r.trim()
                if (clean.isNotBlank() && !clean.equals("tba", ignoreCase = true)) rooms.add(clean)
            }
        }
        sessions.forEach { s ->
            s.room?.let { r ->
                val clean = r.trim()
                if (clean.isNotBlank() && !clean.equals("tba", ignoreCase = true)) rooms.add(clean)
            }
        }
        return rooms.toList()
    }

    /**
     * Cleans up and merges any accidental duplicate courses created in the semester.
     * E.g. merges "CS 305" into "Artificial Intelligence" (CS-305) and moves its classes.
     */
    suspend fun cleanupDuplicateCourses(): Int {
        val activeSemester = getOrCreateActiveSemester() ?: return 0
        val courses = repo.getCoursesBySemester(activeSemester.id)
        if (courses.size <= 1) return 0

        var cleanedCount = 0
        // Group by normalized code: e.g. "CS-305" and "CS 305" both map to "cs305"
        val groupedByNormCode = courses.groupBy { c ->
            c.shortName.lowercase().replace(Regex("""[^a-z0-9]"""), "")
        }

        for ((normCode, courseList) in groupedByNormCode) {
            if (normCode.isBlank() || courseList.size <= 1) continue

            // Pick the primary/canonical course: prefer named prof, named room, longer/descriptive title
            val canonical = courseList.maxByOrNull { c ->
                var score = 0
                if (c.professor != "TBA" && c.professor.isNotBlank()) score += 20
                if (c.room != "TBA" && !c.room.isNullOrBlank()) score += 10
                if (c.name.length > c.shortName.length) score += 5
                score
            } ?: courseList.first()

            val duplicates = courseList.filter { it.id != canonical.id }
            val allSessions = repo.getClassesBySemester(activeSemester.id)

            for (dup in duplicates) {
                repo.runInTransaction {
                    val dupSessions = allSessions.filter { it.courseId == dup.id }
                    for (session in dupSessions) {
                        val resolvedRoom = if (session.room.isNullOrBlank() || session.room == "TBA") {
                            canonical.room
                        } else {
                            session.room
                        }
                        repo.updateClass(session.copy(courseId = canonical.id, room = resolvedRoom))
                    }

                    val dupTasks = repo.getTasksForCourse(dup.id)
                    for (t in dupTasks) {
                        repo.updateTask(t.copy(courseId = canonical.id))
                    }

                    val dupAttendance = repo.getAttendanceForCourse(dup.id)
                    for (att in dupAttendance) {
                        repo.updateAttendance(att.copy(courseId = canonical.id))
                    }

                    val dupTopics = repo.getSyllabusTopicsForCourse(dup.id)
                    for (topic in dupTopics) {
                        repo.updateSyllabusTopic(topic.copy(courseId = canonical.id))
                    }

                    val dupExams = examRepo.getExamsBySemester(activeSemester.id).filter { it.courseId == dup.id }
                    for (ex in dupExams) {
                        examRepo.updateExam(ex.copy(courseId = canonical.id))
                    }

                    repo.deleteCourse(dup)
                }
                cleanedCount++
            }
        }
        return cleanedCount
    }

    suspend fun getWeeklyScheduleSummary(): String {
        val activeSemester = getOrCreateActiveSemester() ?: return "No active semester."
        val courses = repo.getCoursesBySemester(activeSemester.id).associateBy { it.id }
        val sessions = repo.getClassesBySemester(activeSemester.id)

        if (sessions.isEmpty()) {
            return "No classes scheduled in the timetable."
        }

        val days = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
        val sb = StringBuilder()

        days.forEach { dayName ->
            val dayLabel = dayName.replaceFirstChar { it.uppercase() }
            val daySessions = sessions
                .filter { it.dayOfWeek.equals(dayName, ignoreCase = true) }
                .sortedBy { it.startTime }

            sb.append("• $dayLabel:\n")
            if (daySessions.isEmpty()) {
                sb.append("   (No classes scheduled)\n")
            } else {
                daySessions.forEach { s ->
                    val course = courses[s.courseId]
                    val courseName = course?.name ?: "Unknown Course"
                    val courseCode = course?.shortName ?: ""
                    val room = s.room?.takeIf { it.isNotBlank() && !it.equals("TBA", ignoreCase = true) }
                        ?: course?.room?.takeIf { it.isNotBlank() && !it.equals("TBA", ignoreCase = true) }
                        ?: "No room"
                    val prof = course?.professor?.takeIf { it.isNotBlank() && !it.equals("TBA", ignoreCase = true) }
                    val profStr = if (prof != null) " | Prof: $prof" else ""
                    val codeStr = if (courseCode.isNotBlank()) " ($courseCode)" else ""
                    val repeatStr = if (s.repeatMode.equals("once", ignoreCase = true)) " [One-Time]" else ""
                    sb.append("   - ${s.startTime}–${s.endTime}: $courseName$codeStr | Room: $room$profStr$repeatStr\n")
                }
            }
        }

        return sb.toString().trimEnd()
    }

    fun getAppGuidance(topic: String): ActionCard.AppGuidanceCard {
        val q = topic.lowercase().trim()
        return when {
            q.containsAny("attendance", "target", "criteria", "percentage", "safe bunk", "bunk", "goal") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Attendance Goal & Safe Bunk Advisor",
                    description = "ClassFlow tracks every lecture against per-course attendance goals and computes safe bunks or recovery classes automatically.",
                    steps = listOf(
                        "1. Open the Courses tab and tap any course, then tap the Goal menu at the top right to choose a target from 60% to 100%.",
                        "2. On the Home tab, tap any class card (or use Present / Absent / Cancelled buttons directly on class notifications) to log attendance.",
                        "3. Ask Flow AI: 'Can I bunk AI today?' or 'What if I skip Friday?' for instant simulation."
                    ),
                    targetTab = "courses"
                )
            }
            q.containsAny("timetable", "class", "schedule", "lecture", "session", "add class", "shift") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Timetable, Schedule Grid & Class Shifting",
                    description = "Inspect 7-day, 3-day, 1-day, or Month schedules with conflict detection, class shifting, and 24-hour grids.",
                    steps = listOf(
                        "1. Open the Schedule tab and tap the top-right calendar switcher pill to switch between Week, 3-Day, 1-Day, or Month views.",
                        "2. Tap the '+' button to add a class, course, task, exam, or holiday, or ask Flow AI to schedule a full timetable photo/PDF in one shot.",
                        "3. Say 'move today's AI class to 3 PM' or 'swap Wednesday AI with Friday ML' to reorganize instantly."
                    ),
                    targetTab = "schedule"
                )
            }
            q.containsAny("syllabus", "topic", "revision", "study plan") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Syllabus Checklist & AI Revision Planner",
                    description = "Scan any syllabus PDF or image into interactive Unit/Topic checkboxes linked to upcoming exams.",
                    steps = listOf(
                        "1. Attach a syllabus PDF or photo right here in Flow AI — Gemini extracts Units and Topics into Course Details automatically.",
                        "2. Open Courses > Course Details > Syllabus Checklist to check off completed topics, or tell Flow AI 'mark backtracking done'.",
                        "3. Ask Flow AI 'Exam readiness' or 'Plan my revision' to schedule study blocks directly into free timetable gaps."
                    ),
                    targetTab = "courses"
                )
            }
            q.containsAny("course", "subject", "professor", "prof") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Courses & Subject Hub",
                    description = "Organize subjects with color accents, attendance rings, goal menus, attachments, and syllabus checklists.",
                    steps = listOf(
                        "1. Open the Courses tab to view all courses in your active semester.",
                        "2. Open the '+' menu > Add Course (or switch/manage semesters from the Courses header).",
                        "3. Tap any course for attendance history, weekly slots, file attachments, notes, and syllabus topics."
                    ),
                    targetTab = "courses"
                )
            }
            q.containsAny("task", "assignment", "homework", "todo") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Tasks & Assignment Deadlines",
                    description = "Track upcoming assignments, labs, and revision blocks alongside today's schedule.",
                    steps = listOf(
                        "1. Deadlines appear directly inside the Home and Schedule views with due dates and overdue alerts.",
                        "2. Use the '+' menu > Add Task or tell Flow AI: 'Add lab report for AI due Friday high priority'.",
                        "3. Check off tasks inline on Home or right from Flow AI task cards."
                    ),
                    targetTab = "home"
                )
            }
            q.containsAny("exam", "test", "quiz", "midterm", "routine") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Exams & Exam Readiness",
                    description = "Track quizzes, midterms, labs, and finals alongside syllabus completion and readiness scores.",
                    steps = listOf(
                        "1. Add exams via the '+' menu or tell Flow AI: 'Add midterm for OS on Friday at 10 AM in Hall B'.",
                        "2. Ask Flow AI 'Check exam readiness' to see days left, syllabus coverage, and auto-scheduled revision sessions."
                    ),
                    targetTab = "home"
                )
            }
            q.containsAny("holiday", "vacation", "break", "fest") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Academic Holidays & Range Muting",
                    description = "Mute classes during festivals or breaks without affecting attendance requirements.",
                    steps = listOf(
                        "1. Go to Settings > Academic Holidays to add or manage holiday dates.",
                        "2. Or tell Flow AI: 'College closed from Thursday to Sunday for Tech Fest' to mute an entire date range."
                    ),
                    targetTab = "settings"
                )
            }
            q.containsAny("backup", "sync", "widget", "notification") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Notifications, Widgets & Auto-Backup",
                    description = "Mark attendance straight from class notifications, track live lectures, mirror backups to .cf1 files, and pin transparent home widgets.",
                    steps = listOf(
                        "1. Settings > Notifications: configure lecture reminders, daily briefing digest, and live ongoing class countdown.",
                        "2. Settings > Auto-Backup (.cf1): keep a live local backup folder in sync with zero cloud lock-in.",
                        "3. Settings > Widgets: preview Today's Classes and Class Countdown transparent widgets."
                    ),
                    targetTab = "settings"
                )
            }
            q.containsAny("undo", "revert") -> {
                ActionCard.AppGuidanceCard(
                    feature = "1-Tap Undo & Schedule Reversion",
                    description = "Flow AI keeps a full undo stack for class additions, batch imports, deletions, reschedules, swaps, holidays, and tasks.",
                    steps = listOf(
                        "1. Tap the Undo button right inside any confirmation card, or type 'revert back' / 'undo'.",
                        "2. ClassFlow immediately restores the previous schedule or task state."
                    ),
                    targetTab = null
                )
            }
            else -> {
                ActionCard.AppGuidanceCard(
                    feature = "ClassFlow Workspace Guide",
                    description = "ClassFlow combines your timetable, attendance tracker, syllabus checklist, deadlines, and Flow AI copilot cleanly offline-first.",
                    steps = listOf(
                        "1. Home: Live countdown, daily timetable, 1-tap attendance punch menu, tasks & exams.",
                        "2. Schedule: 7-day, 3-day, 1-day, and Month calendar grids.",
                        "3. Courses: Course attendance rings, per-course Goal menu, notes, attachments & syllabus checklist.",
                        "4. Settings: Academic Holidays, Notifications, Appearance, Widgets, and Flow AI Gemini setup."
                    ),
                    targetTab = "home"
                )
            }
        }
    }

    private fun String.containsAny(vararg tokens: String) = tokens.any { this.contains(it) }

    private fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "%02d:%02d".format(h, m)
    }

    // ── SYLLABUS CHECKLIST & AI REVISION PLAN ─────────────────────────────────

    suspend fun saveSyllabusTopics(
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

    suspend fun generateRevisionPlan(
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

    suspend fun generateRevisionPlanIfTopicsExist(course: Course): ActionCard.ConfirmationCard? {
        val topics = repo.getSyllabusTopicsForCourse(course.id)
        if (topics.none { !it.isCompleted }) return null
        return generateRevisionPlanForCourse(course, null)
    }

    private suspend fun generateRevisionPlanForCourse(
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
    suspend fun batchImportTimetable(inputs: List<BatchClassInput>): ActionCard.ConfirmationCard {
        if (inputs.isEmpty()) {
            return ActionCard.ConfirmationCard("Nothing to Import", "Provide at least one class entry.", "ℹ️")
        }
        val activeSemester = getOrCreateActiveSemester()
            ?: return ActionCard.ConfirmationCard("No Active Semester", "Please set up a semester first.", "⚠️")

        val inserted = mutableListOf<ClassSession>()
        val createdCourseNames = mutableListOf<String>()
        val skippedConflicts = mutableListOf<String>()
        val existingCourseIds = repo.getCoursesBySemester(activeSemester.id).map { it.id }.toMutableSet()

        for (entry in inputs) {
            val cleanName = entry.courseName.trim()
            if (cleanName.isBlank()) continue

            val course = getOrCreateCourse(cleanName, entry.room) ?: continue
            var resolvedCourse = course
            if (existingCourseIds.add(course.id)) {
                val updated = course.copy(
                    shortName = entry.shortName?.trim()?.takeIf { it.isNotBlank() } ?: course.shortName,
                    professor = entry.professor?.trim()?.takeIf { it.isNotBlank() } ?: course.professor
                )
                if (updated != course) {
                    repo.updateCourse(updated)
                    resolvedCourse = updated
                }
                createdCourseNames += resolvedCourse.shortName
            }

            val dayName = normalizeDayName(entry.dayOfWeek)
            val start = normalizeHhMm(entry.startTime, "09:00")
            val end = normalizeHhMm(entry.endTime, addMinutes(start, 60))
            val conflict = checkTimeConflict(activeSemester.id, dayName, start, end)
            if (conflict != null) {
                skippedConflicts += "${resolvedCourse.shortName} $dayName $start (clashes with $conflict)"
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
                semesterId = activeSemester.id,
                isExtra = isOnce,
                extraDate = if (isOnce) parseFlexibleDate(entry.dayOfWeek)?.toString() ?: LocalDate.now().toString() else null,
                repeatMode = if (isOnce) "once" else "weekly"
            )
            repo.insertClass(session)
            inserted += session
        }

        if (inserted.isNotEmpty()) {
            undoStack.push(UndoAction.BatchAddedClasses(inserted, "${inserted.size} imported slots"))
        }

        val detail = buildString {
            append("Added ${inserted.size} class session(s)")
            if (createdCourseNames.isNotEmpty()) append(" · Created ${createdCourseNames.distinct().joinToString(", ")}")
            if (skippedConflicts.isNotEmpty()) append(" · Skipped ${skippedConflicts.size} conflict(s)")
        }
        return ActionCard.ConfirmationCard(
            action = if (inserted.isNotEmpty()) "Timetable Imported ✓" else "Import Skipped Conflicts",
            detail = detail,
            icon = if (inserted.isNotEmpty()) "📅" else "⚠️",
            canUndo = inserted.isNotEmpty()
        )
    }

    // ── EXAM READINESS & SYLLABUS AUDIT ───────────────────────────────────────

    /**
     * Scores exam readiness (0-100) by combining syllabus coverage, days until exam,
     * scheduled revision blocks, and current attendance safety.
     */
    suspend fun getExamReadiness(courseHint: String? = null): ActionCard.ExamReadinessCard {
        val activeSemester = getOrCreateActiveSemester()
        val allCourses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
        val matchedCourse = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(allCourses, it) }
        val targetCourses = if (matchedCourse != null) listOf(matchedCourse) else allCourses

        val today = LocalDate.now()
        val todayStr = today.toString()
        val exams = if (activeSemester != null) {
            examRepo.getExamsBySemester(activeSemester.id).filter { !it.isCompleted && it.examDate >= todayStr }
        } else emptyList()
        val pendingTasks = repo.getPendingTasks()
        val attSummary = getAttendanceSummary(null).rows.associateBy { it.courseName.lowercase() }

        val items = targetCourses.mapNotNull { course ->
            val nextExam = exams.filter { it.courseId == course.id }.minByOrNull { it.examDate }
            val topics = repo.getSyllabusTopicsForCourse(course.id)
            if (nextExam == null && topics.isEmpty() && matchedCourse == null) return@mapNotNull null

            val totalTopics = topics.size
            val completedTopics = topics.count { it.isCompleted }
            val remainingMinutes = topics.filter { !it.isCompleted }.sumOf { it.estimatedMinutes }
            val daysUntil = nextExam?.examDate?.let { runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(it)).toInt() }.getOrNull() }
            val scheduledRevisions = pendingTasks.count { t ->
                t.courseId == course.id && (
                    t.title.startsWith("Revise ", ignoreCase = true) ||
                        t.title.startsWith("Study:", ignoreCase = true) ||
                        t.description?.contains("Prep for", ignoreCase = true) == true ||
                        t.description?.contains("revision", ignoreCase = true) == true
                    )
            }
            val attPct = attSummary[course.name.lowercase()]?.percentage ?: 100f

            val (readinessScore, statusLabel) = computeExamReadinessScore(
                totalTopics = totalTopics,
                completedTopics = completedTopics,
                remainingMinutes = remainingMinutes,
                daysUntil = daysUntil,
                scheduledRevisions = scheduledRevisions,
                attendancePct = attPct,
                hasUpcomingExam = nextExam != null
            )

            ActionCard.ExamReadinessItem(
                courseName = course.name,
                courseColor = course.color,
                examTitle = nextExam?.title,
                examDate = nextExam?.examDate,
                daysUntil = daysUntil,
                totalTopics = totalTopics,
                completedTopics = completedTopics,
                remainingMinutes = remainingMinutes,
                scheduledRevisionCount = scheduledRevisions,
                attendancePct = attPct,
                readinessScore = readinessScore,
                statusLabel = statusLabel
            )
        }.sortedWith(compareBy({ it.daysUntil ?: Int.MAX_VALUE }, { it.readinessScore }))

        val summary = when {
            items.isEmpty() -> "No upcoming exams or syllabus checklists found yet. Add an exam or attach a syllabus to track readiness."
            else -> {
                val urgent = items.count { it.readinessScore < 60 }
                if (urgent > 0) "$urgent course(s) need focused revision ahead of upcoming exams."
                else "Strong preparation pace across ${items.size} course(s)."
            }
        }
        return ActionCard.ExamReadinessCard(items = items, summary = summary)
    }

    // ── WEEKLY WORKLOAD & CLASH AUDIT ─────────────────────────────────────────

    /**
     * Audits Mon-Sun scheduled hours, spots overlapping timetable clashes,
     * and recommends the longest free daytime study block.
     */
    suspend fun getWeeklyWorkload(): ActionCard.WeeklyAuditCard {
        val activeSemester = getOrCreateActiveSemester()
        val sessions = if (activeSemester != null) repo.getClassesBySemester(activeSemester.id) else emptyList()
        val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id).associateBy { it.id } else emptyMap()
        return computeWeeklyAudit(sessions, courses)
    }

    // ── SYLLABUS CHECKLIST STATUS & TOPIC TOGGLING ────────────────────────────

    suspend fun getSyllabusStatus(courseHint: String?): ActionCard.SyllabusStatusCard {
        val activeSemester = getOrCreateActiveSemester()
        val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id) else emptyList()
        val course = courseHint?.takeIf { it.isNotBlank() }?.let { findCourseFuzzy(courses, it) }
            ?: courses.firstOrNull { repo.getSyllabusTopicsForCourse(it.id).isNotEmpty() }
            ?: courses.firstOrNull()

        if (course == null) {
            return ActionCard.SyllabusStatusCard("No Courses", "#0A84FF", 0, 0, emptyList())
        }

        val topics = repo.getSyllabusTopicsForCourse(course.id).sortedBy { it.sortOrder }
        val entries = topics.map {
            ActionCard.SyllabusTopicEntry(
                id = it.id,
                unitTitle = it.unitTitle,
                topicTitle = it.topicTitle,
                isCompleted = it.isCompleted,
                estimatedMinutes = it.estimatedMinutes
            )
        }
        return ActionCard.SyllabusStatusCard(
            courseName = course.name,
            courseColor = course.color,
            completedCount = entries.count { it.isCompleted },
            totalCount = entries.size,
            topics = entries
        )
    }

    suspend fun toggleSyllabusTopic(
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

    suspend fun toggleSyllabusTopicById(topicId: String): ActionCard.ConfirmationCard {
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

    suspend fun getDailyBriefing(): Pair<String, ActionCard> {
        val todayCard = getTodaySchedule()
        val nextCard = getNextClass()
        val attCard = getAttendanceSummary(null)
        val tasksCard = getUpcomingTasks(5)
        val readinessCard = getExamReadiness(null)

        val riskRows = attCard.rows.filter { it.percentage < (it.minRequired ?: 75) }
        val overdueTasks = tasksCard.tasks.count { it.isOverdue }
        val urgentExam = readinessCard.items.firstOrNull { (it.daysUntil ?: 99) <= 10 }

        val lines = buildList {
            if (todayCard.holidayReason != null) {
                add("🌴 **Holiday today:** ${todayCard.holidayReason} — no regular lectures scheduled.")
            } else {
                add("📅 **Today:** ${todayCard.entries.size} class(es)${nextCard.entries.firstOrNull()?.let { " · Next: **${it.courseName}** at ${it.startTime}" } ?: " · All done for today"}.")
            }
            if (riskRows.isNotEmpty()) {
                add("⚠️ **Attendance Alert:** ${riskRows.joinToString { "${it.courseName} (${it.percentage.toInt()}%)" }} below goal.")
            } else if (attCard.rows.isNotEmpty()) {
                add("✅ **Attendance:** All ${attCard.rows.size} courses meet your attendance target.")
            }
            if (tasksCard.tasks.isNotEmpty()) {
                add("📝 **Tasks:** ${tasksCard.tasks.size} pending${if (overdueTasks > 0) " (**$overdueTasks overdue**)" else ""}.")
            }
            if (urgentExam != null) {
                add("🎯 **Exam Soon:** ${urgentExam.examTitle ?: urgentExam.courseName} in **${urgentExam.daysUntil} day(s)** (${urgentExam.readinessScore}% ready).")
            }
        }
        val primaryCard: ActionCard = when {
            todayCard.entries.isNotEmpty() -> todayCard
            readinessCard.items.isNotEmpty() -> readinessCard
            else -> getStats()
        }
        return lines.joinToString("\n") to primaryCard
    }

    suspend fun getProactiveSuggestions(hasGemini: Boolean): List<String> {
        val chips = mutableListOf<String>()
        val activeSem = getOrCreateActiveSemester()
        val todayStr = LocalDate.now().toString()
        val upcomingExamSoon = if (activeSem != null) {
            examRepo.getExamsBySemester(activeSem.id).any { !it.isCompleted && it.examDate >= todayStr }
        } else false
        val lowAttCount = getLowAttendance().rows.size
        val hasPendingTasks = repo.getPendingTasks().isNotEmpty()

        chips += "Daily briefing"
        if (lowAttCount > 0) chips += "Low attendance"
        if (upcomingExamSoon) chips += "Exam readiness"
        if (hasPendingTasks) chips += "Pending tasks"
        chips += "Today's schedule"
        chips += "Analyze my week"
        if (!hasGemini) chips += "Setup Gemini"
        return chips.distinct().take(6)
    }

    private fun normalizeDayName(raw: String): String {
        val q = raw.trim().lowercase()
        return when {
            q.startsWith("mon") -> "Monday"
            q.startsWith("tue") -> "Tuesday"
            q.startsWith("wed") -> "Wednesday"
            q.startsWith("thu") -> "Thursday"
            q.startsWith("fri") -> "Friday"
            q.startsWith("sat") -> "Saturday"
            q.startsWith("sun") -> "Sunday"
            else -> parseFlexibleDate(q)?.dayOfWeek?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Monday"
        }
    }

    private fun normalizeHhMm(raw: String?, fallback: String): String {
        val clean = raw?.trim().orEmpty()
        val match = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE).find(clean)
            ?: return fallback
        var hour = match.groupValues[1].toIntOrNull() ?: return fallback
        val min = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
        val ampm = match.groupValues[3].lowercase()
        if (ampm == "pm" && hour < 12) hour += 12
        if (ampm == "am" && hour == 12) hour = 0
        return "%02d:%02d".format(hour.coerceIn(0, 23), min)
    }

    private fun addMinutes(hhmm: String, deltaMinutes: Int): String {
        val total = ((parseMinutes(hhmm) ?: (9 * 60)) + deltaMinutes).coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(total / 60, total % 60)
    }

    // ── COMPLETE CRUD EXTENSIONS (Course Settings, Holidays, Task/Exam Mgmt) ──

    suspend fun updateCourseSettings(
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

    suspend fun getHolidays(): ActionCard.HolidaysCard {
        val list = repo.allHolidaysFlow.first()
            .sortedBy { it.date }
            .map { ActionCard.HolidayEntry(it.id, it.date, it.reason, it.isAcademic) }
        return ActionCard.HolidaysCard(list)
    }

    suspend fun removeHoliday(dateHint: String?, reasonHint: String? = null): ActionCard.ConfirmationCard {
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

    suspend fun removeHolidayById(holidayId: String): ActionCard.ConfirmationCard {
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

    suspend fun deleteTask(titleHint: String): ActionCard.ConfirmationCard {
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

    suspend fun markExamDone(titleHint: String): ActionCard.ConfirmationCard {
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

    suspend fun markExamDoneById(examId: Long): ActionCard.ConfirmationCard {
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

    suspend fun deleteExam(titleHint: String): ActionCard.ConfirmationCard {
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

    companion object {
        private fun parseMinutesStatic(timeStr: String): Int? {
            val parts = timeStr.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            return h * 60 + m
        }

        private fun formatMinutesStatic(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

        /**
         * Computes course attendance metrics excluding academic holidays when counting
         * unmarked past sessions.
         */
        fun computeCourseAttendanceRow(
            course: Course,
            courseClasses: List<ClassSession>,
            records: List<Attendance>,
            holidayDateSet: Set<String>,
            semStart: LocalDate?,
            semEnd: LocalDate?,
            today: LocalDate,
            nowTime: LocalTime
        ): ActionCard.AttendanceRow {
            val deduplicatedRecords = records
                .sortedByDescending { com.anish18.classflow.core.data.model.parseMarkedAtEpochMillis(it.markedAt) }
                .let { list ->
                    val seenClassDate = hashSetOf<Pair<String, String>>()
                    list.filter { att ->
                        val cid = att.classId ?: return@filter true
                        seenClassDate.add(cid to att.date)
                    }
                }
            val presents = deduplicatedRecords.count { AttendanceStatus.isAttended(it.status) }
            val absents = deduplicatedRecords.count { AttendanceStatus.isAbsent(it.status) }

            val unmarkedCount = if (semStart == null || courseClasses.isEmpty()) {
                0
            } else {
                val startNonNull: LocalDate = semStart
                val endLimit = if (semEnd != null && semEnd.isBefore(today)) semEnd else today
                val scheduledPastSessions = mutableListOf<Pair<String, LocalDate>>()
                var current: LocalDate = startNonNull
                while (!current.isAfter(endLimit)) {
                    val currentStr = current.toString()
                    if (!holidayDateSet.contains(currentStr)) {
                        courseClasses.forEach { session ->
                            if (session.isActiveOnDate(current)) {
                                val hasPassed = when {
                                    current.isBefore(today) -> true
                                    current.isEqual(today) -> {
                                        val start = runCatching { LocalTime.parse(session.startTime) }.getOrNull()
                                        start == null || nowTime.isAfter(start)
                                    }
                                    else -> false
                                }
                                if (hasPassed) scheduledPastSessions.add(Pair(session.id, current))
                            }
                        }
                    }
                    current = current.plusDays(1)
                }
                val markedKeys = deduplicatedRecords.mapNotNull { it.classId?.let { cid -> Pair(cid, it.date) } }.toSet()
                scheduledPastSessions.count { (classId, date) ->
                    !markedKeys.contains(Pair(classId, date.toString()))
                }
            }

            val totalClasses = presents + absents + unmarkedCount
            val pct = if (totalClasses > 0) ((presents.toFloat() / totalClasses.toFloat()) * 100f) else 100f
            val targetReq = course.minAttendanceRequirement ?: 75
            val targetFraction = targetReq / 100f

            val skipCount = if (totalClasses > 0 && pct >= targetReq && targetFraction > 0f) {
                kotlin.math.floor((presents - targetFraction * totalClasses) / targetFraction).toInt().coerceAtLeast(0)
            } else 0

            val attendNeeded = if (totalClasses > 0 && pct < targetReq) {
                if (targetReq >= 100) (totalClasses - presents).coerceAtLeast(0)
                else {
                    val denom = (1f - targetFraction).coerceAtLeast(0.01f)
                    kotlin.math.ceil((targetFraction * totalClasses - presents) / denom).toInt().coerceAtLeast(0)
                }
            } else 0

            return ActionCard.AttendanceRow(
                courseName = course.name,
                courseColor = course.color,
                attended = presents,
                total = totalClasses,
                percentage = pct,
                minRequired = targetReq,
                presents = presents,
                absents = absents,
                unmarked = unmarkedCount,
                skipCount = skipCount,
                attendNeeded = attendNeeded
            )
        }

        /** Scores readiness (5-100) and produces a clear status label for an upcoming exam/course. */
        fun computeExamReadinessScore(
            totalTopics: Int,
            completedTopics: Int,
            remainingMinutes: Int,
            daysUntil: Int?,
            scheduledRevisions: Int,
            attendancePct: Float,
            hasUpcomingExam: Boolean
        ): Pair<Int, String> {
            val coveragePct = if (totalTopics > 0) (completedTopics * 100f / totalTopics) else 0f
            val planBonus = if (scheduledRevisions > 0) 15 else 0
            val urgencyPenalty = when {
                daysUntil != null && daysUntil <= 3 && totalTopics > 0 && coveragePct < 70f -> -20
                daysUntil != null && daysUntil <= 7 && totalTopics == 0 -> -15
                else -> 0
            }
            val readinessScore = if (totalTopics == 0) {
                (55 + planBonus + urgencyPenalty).coerceIn(15, 95)
            } else {
                (coveragePct * 0.78f + planBonus + (attendancePct * 0.08f) + urgencyPenalty).toInt().coerceIn(5, 100)
            }
            val statusLabel = when {
                totalTopics == 0 && hasUpcomingExam -> "No syllabus topics yet"
                readinessScore >= 80 -> "Exam Ready"
                daysUntil != null && daysUntil <= 5 && coveragePct < 60f -> "Urgent Revision Needed"
                scheduledRevisions == 0 && remainingMinutes > 0 -> "Needs Study Blocks"
                else -> "On Track"
            }
            return readinessScore to statusLabel
        }

        private fun matchesAuditWeekday(rawDay: String, dayName: String): Boolean {
            val trimmed = rawDay.trim()
            if (trimmed.equals(dayName, ignoreCase = true)) return true
            return trimmed.length >= 3 && dayName.startsWith(trimmed.take(3), ignoreCase = true)
        }

        /** Computes weekly class load per day, time clashes, and best daytime study gap. */
        fun computeWeeklyAudit(
            sessions: List<ClassSession>,
            courses: Map<String, Course>
        ): ActionCard.WeeklyAuditCard {
            val daysOrder = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            val clashes = mutableListOf<String>()
            var longestGapLabel: String? = null
            var longestGapMinutes = 0

            val loads = daysOrder.map { dayName ->
                val daySessions = sessions.filter { s ->
                    val mode = s.repeatMode.lowercase()
                    val isRecurringWeeklyOrBiweekly = mode == "weekly" || mode == "bi-weekly" || mode == "biweekly"
                    !s.isExtra && isRecurringWeeklyOrBiweekly && matchesAuditWeekday(s.dayOfWeek, dayName)
                }.sortedBy { parseMinutesStatic(it.startTime) ?: 0 }

                val intervals = daySessions.mapNotNull { s ->
                    val start = parseMinutesStatic(s.startTime) ?: return@mapNotNull null
                    val end = (parseMinutesStatic(s.endTime) ?: (start + 60)).coerceAtLeast(start + 15)
                    val isBiweekly = s.repeatMode.equals("bi-weekly", ignoreCase = true) ||
                        s.repeatMode.equals("biweekly", ignoreCase = true)
                    val weightedMin = if (isBiweekly) (end - start) / 2 else (end - start)
                    Pair(Triple(start, end, courses[s.courseId]?.shortName ?: "Class"), weightedMin)
                }

                for (i in intervals.indices) {
                    for (j in i + 1 until intervals.size) {
                        val a = intervals[i].first
                        val b = intervals[j].first
                        if (maxOf(a.first, b.first) < minOf(a.second, b.second)) {
                            clashes += "$dayName: ${a.third} (${formatMinutesStatic(a.first)}) overlaps ${b.third} (${formatMinutesStatic(b.first)})"
                        }
                    }
                }

                if (intervals.isNotEmpty()) {
                    var cursor = 8 * 60
                    for ((triple, _) in intervals) {
                        val (start, end, _) = triple
                        if (start > cursor && (start - cursor) > longestGapMinutes) {
                            longestGapMinutes = start - cursor
                            longestGapLabel = "$dayName ${formatMinutesStatic(cursor)}–${formatMinutesStatic(start)} (${longestGapMinutes / 60}h ${longestGapMinutes % 60}m)"
                        }
                        cursor = maxOf(cursor, end)
                    }
                    if (20 * 60 > cursor && (20 * 60 - cursor) > longestGapMinutes) {
                        longestGapMinutes = 20 * 60 - cursor
                        longestGapLabel = "$dayName ${formatMinutesStatic(cursor)}–20:00 (${longestGapMinutes / 60}h ${longestGapMinutes % 60}m)"
                    }
                }

                ActionCard.WeeklyDayLoad(
                    dayName = dayName.take(3),
                    classCount = intervals.size,
                    totalMinutes = intervals.sumOf { it.second }
                )
            }

            val totalHours = loads.sumOf { it.totalMinutes } / 60f
            val peakDay = loads.filter { it.totalMinutes > 0 }.maxByOrNull { it.totalMinutes }
                ?.let { "${it.dayName} (${"%.1f".format(it.totalMinutes / 60f)}h)" }
            val lightestDay = loads.filter { it.totalMinutes > 0 }.minByOrNull { it.totalMinutes }
                ?.let { "${it.dayName} (${"%.1f".format(it.totalMinutes / 60f)}h)" }

            return ActionCard.WeeklyAuditCard(
                days = loads,
                totalHours = totalHours,
                peakDay = peakDay,
                lightestDay = lightestDay,
                clashes = clashes,
                bestStudyWindow = longestGapLabel
            )
        }
    }

    // ── Two-Step Confirmation Registry ────────────────────────────────────────

    private val pendingConfirmationsMutex = kotlinx.coroutines.sync.Mutex()
    private val pendingConfirmations = mutableMapOf<String, suspend () -> ActionCard>()

    suspend fun stageConfirmation(
        kind: PendingActionKind,
        title: String,
        detail: String,
        warning: String? = null,
        confirmLabel: String = "Confirm",
        cancelLabel: String = "Cancel",
        isDestructive: Boolean = true,
        action: suspend () -> ActionCard
    ): ActionCard.PendingConfirmationCard {
        val card = ActionCard.PendingConfirmationCard(
            kind = kind,
            title = title,
            detail = detail,
            warning = warning,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            isDestructive = isDestructive
        )
        pendingConfirmationsMutex.lock()
        try {
            if (pendingConfirmations.size >= 25) {
                val oldestKey = pendingConfirmations.keys.firstOrNull()
                if (oldestKey != null) pendingConfirmations.remove(oldestKey)
            }
            pendingConfirmations[card.confirmationId] = action
        } finally {
            pendingConfirmationsMutex.unlock()
        }
        return card
    }

    suspend fun confirmPendingAction(confirmationId: String): ActionCard? {
        val action = pendingConfirmationsMutex.lock().let {
            try {
                pendingConfirmations.remove(confirmationId)
            } finally {
                pendingConfirmationsMutex.unlock()
            }
        } ?: return null
        return action()
    }

    suspend fun cancelPendingAction(confirmationId: String): Boolean {
        pendingConfirmationsMutex.lock()
        return try {
            pendingConfirmations.remove(confirmationId) != null
        } finally {
            pendingConfirmationsMutex.unlock()
        }
    }

    suspend fun clearPendingConfirmations() {
        pendingConfirmationsMutex.lock()
        try {
            pendingConfirmations.clear()
        } finally {
            pendingConfirmationsMutex.unlock()
        }
    }
}
