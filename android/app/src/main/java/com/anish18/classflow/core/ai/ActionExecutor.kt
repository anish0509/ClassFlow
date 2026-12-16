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
            val description: String
        ) : UndoAction()

        data class CancelledSession(
            val session: ClassSession,
            val courseName: String,
            val date: String,
            val previousAttendance: Attendance?,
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
            val description: String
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
    }

    private val undoStack = java.util.ArrayDeque<UndoAction>()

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
                isCancelled = isCancelled
            )
        }
        return ActionCard.TodayScheduleCard(entries, dateLabel = displayLabel)
    }

    // ── NEXT CLASS ────────────────────────────────────────────────────────────

    suspend fun getNextClass(): ActionCard.TodayScheduleCard {
        val now = LocalTime.now()
        val today = LocalDate.now()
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

        val holidays = repo.getActiveSemester()?.let { emptyList<com.anish18.classflow.core.data.model.Holiday>() } ?: emptyList()
        val holidayDateSet = holidays.map { it.date }.toSet()

        val rows = filtered.map { course ->
            val courseClasses = repo.getClassesBySemester(course.semesterId ?: "").filter { it.courseId == course.id }
            val records = repo.getAttendanceForCourse(course.id)

            val presents = records.count { AttendanceStatus.isAttended(it.status) }
            val absents  = records.count { AttendanceStatus.isAbsent(it.status) }

            // Precise unmarked past session count matching CourseDetailsScreen
            val semStart = activeSemester?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val semEnd   = activeSemester?.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

            val unmarkedCount = if (semStart == null || courseClasses.isEmpty()) {
                0
            } else {
                val startNonNull: LocalDate = semStart
                val today = LocalDate.now()
                val nowTime = LocalTime.now()
                val endLimit = if (semEnd != null && semEnd.isBefore(today)) semEnd else today
                val scheduledPastSessions = mutableListOf<Pair<String, LocalDate>>()

                var current = startNonNull
                while (!current.isAfter(endLimit)) {
                    val currentStr = current.toString()
                    if (!holidayDateSet.contains(currentStr)) {
                        courseClasses.forEach { session ->
                            if (session.isActiveOnDate(current)) {
                                var hasPassed = false
                                if (current.isBefore(today)) {
                                    hasPassed = true
                                } else if (current.isEqual(today)) {
                                    val start = runCatching { LocalTime.parse(session.startTime) }.getOrNull()
                                    hasPassed = start == null || nowTime.isAfter(start)
                                }
                                if (hasPassed) {
                                    scheduledPastSessions.add(Pair(session.id, current))
                                }
                            }
                        }
                    }
                    current = current.plusDays(1)
                }

                val markedKeys = records.map { Pair(it.classId, it.date) }.toSet()
                scheduledPastSessions.count { (classId, date) ->
                    !markedKeys.contains(Pair(classId, date.toString()))
                }
            }

            val totalClasses = presents + absents + unmarkedCount
            val pct = if (totalClasses > 0) ((presents.toFloat() / totalClasses.toFloat()) * 100f) else 100f
            val targetReq = course.minAttendanceRequirement ?: 75
            val targetFraction = targetReq / 100f

            val skipCount = if (totalClasses > 0 && pct >= targetReq) {
                if (targetFraction > 0f) {
                    kotlin.math.floor((presents - targetFraction * totalClasses) / targetFraction).toInt().coerceAtLeast(0)
                } else 0
            } else 0

            val attendNeeded = if (totalClasses > 0 && pct < targetReq) {
                if (targetReq >= 100) {
                    (totalClasses - presents).coerceAtLeast(0)
                } else {
                    val denom = (1f - targetFraction).coerceAtLeast(0.01f)
                    kotlin.math.ceil((targetFraction * totalClasses - presents) / denom).toInt().coerceAtLeast(0)
                }
            } else 0

            ActionCard.AttendanceRow(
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

        val task = Task(
            id = UUID.randomUUID().toString(),
            courseId = course?.id,
            title = title,
            description = null,
            dueDate = dueDateHint ?: LocalDate.now().toString(),
            priority = priority,
            status = "pending",
            createdAt = java.time.Instant.now().toString()
        )
        repo.insertTask(task)

        return ActionCard.ConfirmationCard(
            action = "Task Added ✓",
            detail = "\"$title\"" +
                (if (course != null) " for ${course.name}" else "") +
                (if (dueDateHint != null) " · Due $dueDateHint" else "") +
                " · ${priority.replaceFirstChar { it.uppercase() }} priority"
        )
    }

    suspend fun markTaskDone(titleHint: String): ActionCard.ConfirmationCard {
        val pending = repo.getPendingTasks()
        val match = pending.firstOrNull {
            it.title.contains(titleHint, ignoreCase = true) ||
            titleHint.contains(it.title, ignoreCase = true)
        } ?: pending.firstOrNull()

        if (match == null) {
            return ActionCard.ConfirmationCard("No Pending Tasks", "No matching pending task found.")
        }

        val completed = match.copy(
            status = "completed",
            completedAt = java.time.Instant.now().toString()
        )
        repo.updateTask(completed)
        return ActionCard.ConfirmationCard("Task Completed ✓", "\"${match.title}\" marked as done.")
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
                conflictMsg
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

        val session = ClassSession(
            id = UUID.randomUUID().toString(),
            courseId = pending.courseId,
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
                    oneTime.forEach { repo.deleteClass(it) }
                    undoStack.push(
                        UndoAction.DeletedClassSessions(
                            sessions = oneTime,
                            courseName = course.name,
                            description = "${course.name} on $targetDateStr"
                        )
                    )
                }

                if (recurring.isNotEmpty()) {
                    recurring.forEach { session ->
                        val prevAtt = repo.getAttendanceForClassAndDate(session.id, targetDateStr)
                        val cancelled = Attendance(
                            id = UUID.randomUUID().toString(),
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
                    detail = "Removed ${course.name} for $dayLabel. Weekly classes for other weeks remain on schedule. Say 'revert back' anytime to restore.",
                    icon = "🗑️"
                )
            }

            normScope in listOf("after_today", "future") -> {
                allSessions.forEach { repo.deleteClass(it) }
                undoStack.push(
                    UndoAction.DeletedClassSessions(
                        sessions = allSessions,
                        courseName = course.name,
                        description = "All upcoming classes of ${course.name}"
                    )
                )
                ActionCard.ConfirmationCard(
                    action = "Classes Deleted ✓",
                    detail = "Deleted all scheduled class sessions for ${course.name} from your timetable. You can say 'revert back' anytime to restore them.",
                    icon = "🗑️"
                )
            }

            else -> { // "all"
                allSessions.forEach { repo.deleteClass(it) }
                undoStack.push(
                    UndoAction.DeletedClassSessions(
                        sessions = allSessions,
                        courseName = course.name,
                        description = "All classes of ${course.name}"
                    )
                )
                ActionCard.ConfirmationCard(
                    action = "All Classes Deleted ✓",
                    detail = "Deleted all ${allSessions.size} class session(s) for ${course.name}. Say 'revert back' to restore.",
                    icon = "🗑️"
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
                ActionCard.ConfirmationCard(
                    action = "Schedule Restored ✓",
                    detail = "Successfully restored ${action.description} (${action.sessions.size} class session(s)) back to your timetable!",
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
                id = UUID.randomUUID().toString(),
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
                    description = "${course.name} on $targetDateStr to $start–$end"
                )
            )

            return ActionCard.ConfirmationCard(
                action = "Class Moved for $targetDateStr ✓",
                detail = "Shifted ${course.name} on $targetDateStr to $start – $end" +
                    (room?.let { " · Room $it" } ?: "") + conflictMsg,
                icon = "⏰"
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
                icon = "⏰"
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

        val dateStr = dateHint ?: LocalDate.now().plusWeeks(1).toString()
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

        if (sessions.isEmpty()) {
            // Even if no scheduled session, still record attendance for the course on that date!
            val attendance = Attendance(
                id = UUID.randomUUID().toString(),
                classId = "manual_mark_${UUID.randomUUID()}",
                courseId = course.id,
                date = dateStr,
                status = status,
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
                    status = status,
                    markedAt = java.time.Instant.now().toString()
                )
                repo.upsertAttendance(attendance)
            }
        }

        val statusLabel = when (status) {
            "attended" -> "Present"
            "absent" -> "Absent"
            "cancelled" -> "Cancelled"
            else -> status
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
        val r = reason?.ifBlank { null } ?: "Holiday"
        repo.addHoliday(dateHint, r, isAcademic = true)
        return ActionCard.ConfirmationCard("Holiday Added ✓", "$r on $dateHint")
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
        val course = (if (!courseHint.isNullOrBlank()) {
            findCourseFuzzy(courses, courseHint) ?: courses.firstOrNull()
        } else {
            courses.firstOrNull()
        }) ?: return ActionCard.CancelledGapCard("Class", "Now", 60, null, null)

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
                id = UUID.randomUUID().toString(),
                classId = sessionToday.id,
                courseId = course.id,
                date = todayStr,
                status = AttendanceStatus.CANCELLED.value,
                markedAt = java.time.Instant.now().toString()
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

        val pendingTasks = repo.getPendingTasks().sortedBy { it.dueDate ?: "9999" }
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
        val c1 = course1Hint?.let { findCourseFuzzy(courses, it) } ?: courses.firstOrNull()
        val c2 = course2Hint?.let { findCourseFuzzy(courses, it) } ?: courses.getOrNull(1) ?: c1

        if (c1 == null || c2 == null) {
            return ActionCard.SwapClassesCard("Course 1", "TBA", "Course 2", "TBA")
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
        val actualEnd = if (start.isAfter(end)) start else end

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
                // Reassign all sessions from duplicate to canonical
                val dupSessions = allSessions.filter { it.courseId == dup.id }
                for (session in dupSessions) {
                    val resolvedRoom = if (session.room.isNullOrBlank() || session.room == "TBA") {
                        canonical.room
                    } else {
                        session.room
                    }
                    repo.updateClass(session.copy(courseId = canonical.id, room = resolvedRoom))
                }

                // Reassign tasks
                val dupTasks = repo.getTasksForCourse(dup.id)
                for (t in dupTasks) {
                    repo.updateTask(t.copy(courseId = canonical.id))
                }

                // Reassign attendance records
                val dupAttendance = repo.getAttendanceForCourse(dup.id)
                for (att in dupAttendance) {
                    repo.updateAttendance(att.copy(courseId = canonical.id))
                }

                // Delete duplicate course
                repo.deleteCourse(dup)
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
            q.containsAny("attendance", "target", "criteria", "percentage", "safe bunk", "bunk") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Attendance Target & Bunk Advisor",
                    description = "ClassFlow actively tracks every lecture against your minimum attendance criteria and warns you when you are at risk.",
                    steps = listOf(
                        "1. Go to Settings tab > 'Attendance Criteria' to set your desired threshold (default is 75%).",
                        "2. In the Courses tab, tap any course to see presents, absents, safe bunks left, and recovery targets.",
                        "3. On the Home tab punch card, swipe or tap to instantly mark Present, Absent, or Cancelled.",
                        "4. Ask Flow AI: 'Can I bunk AI today?' for an instant mathematical check."
                    ),
                    targetTab = "settings"
                )
            }
            q.containsAny("timetable", "class", "schedule", "lecture", "session", "add class") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Timetable & Class Scheduling",
                    description = "Manage your weekly college routine with recurring time blocks, room tags, and conflict detection.",
                    steps = listOf(
                        "1. Open the Week tab to inspect your interactive 7-day Monday–Sunday timetable grid.",
                        "2. Tap the '+' button to schedule a class, or ask Flow AI: 'Add AI class on Wednesday 10 to 11 in Room 204'.",
                        "3. Choose whether it repeats every week or is a one-time class.",
                        "4. Flow AI supports 1-tap reschedule: just say 'move today's AI class to 3 PM'."
                    ),
                    targetTab = "week"
                )
            }
            q.containsAny("course", "subject", "professor", "prof") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Course Management",
                    description = "Organize academic subjects with color badges, course codes, professors, and syllabus attachments.",
                    steps = listOf(
                        "1. Open the Courses tab to view all subjects enrolled in your active semester.",
                        "2. Tap '+ Add Course' to create a subject with custom color, credits, and professor info.",
                        "3. Tap any course to attach study PDFs, syllabus links, or drive notes."
                    ),
                    targetTab = "courses"
                )
            }
            q.containsAny("task", "assignment", "homework", "todo") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Tasks & Assignment Deadlines",
                    description = "Track upcoming assignments, lab submissions, and homework with priority flags and course tags.",
                    steps = listOf(
                        "1. Open the Tasks tab to view Today, Upcoming, and Completed assignments.",
                        "2. Say 'Add homework for AI due on Friday high priority' to Flow AI.",
                        "3. Check off tasks with a single tap or say 'Mark AI task done'."
                    ),
                    targetTab = "tasks"
                )
            }
            q.containsAny("exam", "test", "quiz", "midterm", "routine") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Exam Schedules & Routine",
                    description = "Track midterms, practicals, quizzes, and finals with countdown badges and room numbers.",
                    steps = listOf(
                        "1. Tell Flow AI: 'Add midterm for Operating Systems on Oct 25 at 10 AM in Hall B'.",
                        "2. View real-time exam countdowns on your Home tab.",
                        "3. Flow AI incorporates exam dates directly into daily revision plans."
                    ),
                    targetTab = "home"
                )
            }
            q.containsAny("holiday", "vacation", "break", "fest") -> {
                ActionCard.AppGuidanceCard(
                    feature = "Holiday Manager & Range Declaration",
                    description = "Mute classes during college festivals, holidays, or semester breaks with zero attendance penalty.",
                    steps = listOf(
                        "1. Open Settings tab > Holiday Manager to add holidays.",
                        "2. Or tell Flow AI: 'College closed from Thursday to Sunday for Tech Fest'.",
                        "3. All scheduled classes in the holiday range are automatically muted."
                    ),
                    targetTab = "settings"
                )
            }
            q.containsAny("undo", "revert") -> {
                ActionCard.AppGuidanceCard(
                    feature = "1-Tap Undo & Schedule Reversion",
                    description = "Never worry about accidental deletions or reschedules — Flow AI maintains an undo stack.",
                    steps = listOf(
                        "1. Say 'revert back' or 'undo last action' after any timetable change.",
                        "2. Flow AI instantly restores deleted classes, previous time slots, or un-cancels sessions."
                    ),
                    targetTab = null
                )
            }
            else -> {
                ActionCard.AppGuidanceCard(
                    feature = "ClassFlow Core Features",
                    description = "ClassFlow is your complete offline-first university companion designed for seamless academic management.",
                    steps = listOf(
                        "1. Home: Countdown to next lecture, daily attendance, quick punch card.",
                        "2. Week: 7-day visual timetable grid with instant slot inspection.",
                        "3. Courses: Subject list, attendance percentage, and target tracker.",
                        "4. Tasks: Homework and assignment deadline manager.",
                        "5. Settings: Attendance target criteria, holidays, themes, and Gemini API setup."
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
        val course = findCourseFuzzy(courses, courseName)
            ?: courses.firstOrNull()
            ?: return ActionCard.ConfirmationCard("No Course Found", "Please create a course first before saving syllabus topics.", "⚠️")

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
}
