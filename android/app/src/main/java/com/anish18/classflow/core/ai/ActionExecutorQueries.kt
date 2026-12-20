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
suspend fun ActionExecutor.getTodaySchedule(): ActionCard.TodayScheduleCard {
    return getScheduleForDate(LocalDate.now().toString(), "Today")
}


suspend fun ActionExecutor.getScheduleForDate(dateStr: String, label: String? = null): ActionCard.TodayScheduleCard {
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


suspend fun ActionExecutor.getNextClass(): ActionCard.TodayScheduleCard {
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


suspend fun ActionExecutor.getFreeTimeToday(): ActionCard.FreeTimeCard {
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


suspend fun ActionExecutor.getAttendanceSummary(courseFilter: String?): ActionCard.AttendanceCard {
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
        ActionExecutor.computeCourseAttendanceRow(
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


suspend fun ActionExecutor.getLowAttendance(): ActionCard.AttendanceCard {
    val summary = getAttendanceSummary(null)
    val lowRows = summary.rows.filter { it.percentage < (it.minRequired ?: 75) }
    return ActionCard.AttendanceCard(lowRows)
}

// ── STATS DASHBOARD ───────────────────────────────────────────────────────


suspend fun ActionExecutor.getStats(): ActionCard.StatsCard {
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


suspend fun ActionExecutor.getUpcomingTasks(limit: Int): ActionCard.TasksCard {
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


suspend fun ActionExecutor.getUpcomingExams(limit: Int): ActionCard.ExamsCard {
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


suspend fun ActionExecutor.getCourseSummary(): ActionCard.AttendanceCard = getAttendanceSummary(null)

// ── HOLIDAY ───────────────────────────────────────────────────────────────


suspend fun ActionExecutor.simulateAttendance(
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


suspend fun ActionExecutor.getWeeklyScheduleSummary(): String {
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


fun ActionExecutor.getAppGuidance(topic: String): ActionCard.AppGuidanceCard {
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


suspend fun ActionExecutor.getExamReadiness(courseHint: String? = null): ActionCard.ExamReadinessCard {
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

        val (readinessScore, statusLabel) = ActionExecutor.computeExamReadinessScore(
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

suspend fun ActionExecutor.getWeeklyWorkload(): ActionCard.WeeklyAuditCard {
    val activeSemester = getOrCreateActiveSemester()
    val sessions = if (activeSemester != null) repo.getClassesBySemester(activeSemester.id) else emptyList()
    val courses = if (activeSemester != null) repo.getCoursesBySemester(activeSemester.id).associateBy { it.id } else emptyMap()
    return ActionExecutor.computeWeeklyAudit(sessions, courses)
}

// ── SYLLABUS CHECKLIST STATUS & TOPIC TOGGLING ────────────────────────────


suspend fun ActionExecutor.getSyllabusStatus(courseHint: String?): ActionCard.SyllabusStatusCard {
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


suspend fun ActionExecutor.getDailyBriefing(): Pair<String, ActionCard> {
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


suspend fun ActionExecutor.getProactiveSuggestions(hasGemini: Boolean): List<String> {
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


suspend fun ActionExecutor.getHolidays(): ActionCard.HolidaysCard {
    val list = repo.allHolidaysFlow.first()
        .sortedBy { it.date }
        .map { ActionCard.HolidayEntry(it.id, it.date, it.reason, it.isAcademic) }
    return ActionCard.HolidaysCard(list)
}

