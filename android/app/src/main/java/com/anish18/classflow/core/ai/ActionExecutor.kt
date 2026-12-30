package com.anish18.classflow.core.ai

import org.json.JSONArray
import org.json.JSONObject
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Production-grade offline action executor for Flow AI.
 * Directly queries and mutates SQLite / Room database.
 */
@Singleton
class ActionExecutor @Inject constructor(
    internal val repo: TimetableRepository,
    internal val examRepo: ExamRepository,
    internal val matcher: SemanticCourseMatcher
) {

    internal val vibrantColors = listOf(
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
            val description: String,
            val createdCourses: List<Course> = emptyList(),
            val createdSemester: Semester? = null,
            val previousActiveSemesterId: String? = null
        ) : UndoAction()

        data class CreatedSemester(
            val semester: Semester,
            val previousActiveSemesterId: String?
        ) : UndoAction()

        data class SwitchedSemester(
            val previousActiveSemesterId: String,
            val previousName: String,
            val newName: String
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

    internal val undoStack = java.util.ArrayDeque<UndoAction>()

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    // ── TODAY'S SCHEDULE ──────────────────────────────────────────────────────

    suspend fun getOrCreateCourse(courseHint: String?, roomHint: String? = null): Course? {
        val activeSemester = getOrCreateActiveSemester() ?: return null
        return getOrCreateCourseInSemester(activeSemester.id, courseHint, roomHint = roomHint).first
    }

    suspend fun getOrCreateCourseInSemester(
        semesterId: String,
        courseHint: String?,
        shortNameHint: String? = null,
        professorHint: String? = null,
        roomHint: String? = null
    ): Pair<Course, Boolean> {
        val courses = repo.getCoursesBySemester(semesterId)
        val cleanName = courseHint?.trim().orEmpty()
        val cleanShort = shortNameHint?.trim().orEmpty()
        if (cleanName.isNotEmpty() || cleanShort.isNotEmpty()) {
            val existing = (if (cleanName.isNotEmpty()) findCourseFuzzy(courses, cleanName) else null)
                ?: (if (cleanShort.isNotEmpty()) findCourseFuzzy(courses, cleanShort) else null)
            if (existing != null) {
                return existing to false
            }
            val displayName = cleanName.ifBlank { cleanShort }
            val derivedShort = cleanShort.ifBlank {
                displayName.split(Regex("""\s+"""))
                    .mapNotNull { it.firstOrNull()?.uppercase() }
                    .joinToString("")
                    .take(6)
                    .ifBlank { displayName.take(6).uppercase() }
            }
            val newCourse = Course(
                id = UUID.randomUUID().toString(),
                name = displayName,
                shortName = derivedShort,
                professor = professorHint?.trim()?.takeIf { it.isNotBlank() } ?: "TBA",
                credits = 3,
                room = roomHint?.trim()?.takeIf { it.isNotBlank() } ?: "TBA",
                color = vibrantColors[courses.size % vibrantColors.size],
                semesterId = semesterId
            )
            repo.insertCourse(newCourse)
            return newCourse to true
        }
        val fallback = courses.firstOrNull()
        if (fallback != null) return fallback to false
        val general = Course(
            id = UUID.randomUUID().toString(),
            name = "General Class",
            shortName = "GEN",
            professor = "TBA",
            credits = 3,
            room = roomHint?.trim()?.takeIf { it.isNotBlank() } ?: "TBA",
            color = vibrantColors.first(),
            semesterId = semesterId
        )
        repo.insertCourse(general)
        return general to true
    }

    suspend fun getAllSemesters(): List<Semester> = repo.allSemestersFlow.first()

    internal fun normalizeSemesterKey(raw: String): String {
        val lower = raw.trim().lowercase()
        val ordinal = Regex("""^(\d+)(?:st|nd|rd|th)\s*(?:sem|semester)$""").find(lower)
        if (ordinal != null) return "semester${ordinal.groupValues[1]}"
        val semShort = Regex("""^(?:sem|semester)\s*[-_]?\s*(\d+)$""").find(lower)
        if (semShort != null) return "semester${semShort.groupValues[1]}"
        return lower.replace(Regex("""\bsem\b"""), "semester").replace(Regex("""[^a-z0-9]"""), "")
    }

    suspend fun resolveSemesterByName(hint: String?): Semester? {
        val clean = hint?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val targetKey = normalizeSemesterKey(clean)
        val all = getAllSemesters()
        return all.firstOrNull { normalizeSemesterKey(it.name) == targetKey }
            ?: all.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: all.firstOrNull {
                val k = normalizeSemesterKey(it.name)
                targetKey.length >= 4 && (k.contains(targetKey) || targetKey.contains(k))
            }
    }

    // ── ADD CLASS ─────────────────────────────────────────────────────────────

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
                action.createdCourses.forEach { repo.deleteCourse(it) }
                if (action.createdSemester != null) {
                    action.previousActiveSemesterId?.let { repo.setActiveSemester(it) }
                    repo.deleteSemester(action.createdSemester)
                }
                val semNote = action.createdSemester?.let { " and removed '${it.name}'" } ?: ""
                ActionCard.ConfirmationCard(
                    action = "Batch Import Reverted ✓",
                    detail = "Removed ${action.sessions.size} imported class session(s)$semNote (${action.description}).",
                    icon = "↩️"
                )
            }

            is UndoAction.CreatedSemester -> {
                action.previousActiveSemesterId?.let { repo.setActiveSemester(it) }
                repo.deleteSemester(action.semester)
                ActionCard.ConfirmationCard(
                    action = "Semester Removed ✓",
                    detail = "Deleted newly created '${action.semester.name}' and restored your previous semester.",
                    icon = "↩️"
                )
            }

            is UndoAction.SwitchedSemester -> {
                repo.setActiveSemester(action.previousActiveSemesterId)
                ActionCard.ConfirmationCard(
                    action = "Switched Back ✓",
                    detail = "Returned to '${action.previousName}' from '${action.newName}'.",
                    icon = "🔄"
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

    internal suspend fun checkTimeConflict(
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

    internal fun parseMinutes(timeStr: String): Int? {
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

    internal suspend fun getOrCreateActiveSemester(): Semester? {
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

    internal fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "%02d:%02d".format(h, m)
    }

    // ── SYLLABUS CHECKLIST & AI REVISION PLAN ─────────────────────────────────

    internal fun normalizeDayName(raw: String): String {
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

    internal fun normalizeHhMm(raw: String?, fallback: String): String {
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

    internal fun addMinutes(hhmm: String, deltaMinutes: Int): String {
        val total = ((parseMinutes(hhmm) ?: (9 * 60)) + deltaMinutes).coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(total / 60, total % 60)
    }

    // ── COMPLETE CRUD EXTENSIONS (Course Settings, Holidays, Task/Exam Mgmt) ──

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
