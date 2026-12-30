package com.anish18.classflow.core.ai

import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Production-grade deterministic intent parser.
 *
 * Priority order (first match wins):
 *   1. Greeting / Help
 *   2. App Guidance / Off-Topic filter
 *   3. Read-only / Question disambiguation & negation guard before mutations
 *   4. Mutations — SaveSyllabusText, Delete*, UpdateCourseSettings, Revert, Reschedule, Add*, Mark*, Holiday*
 *   5. Queries — DailyBriefing, ExamReadiness, WeeklyWorkload, Syllabus, Holidays, Stats, LowAttendance, Tasks, Schedule, NextClass, FreeTime, Attendance, Exams, Courses
 *   6. "today" fallback → schedule
 *   7. Unknown
 */
object IntentParser {

    private val iso: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parse(text: String, now: LocalDate = LocalDate.now()): UserIntent {
        val raw = text.trim()
        if (raw.isEmpty()) return UserIntent.Unknown("")
        val q = normalizeStudentText(raw.lowercase(Locale.ROOT))

        // ── 1. Greeting ──────────────────────────────────────────────────────
        if (GREETING_REGEX.containsMatchIn(q) && q.length < 30 && !hasAnyWord(q, ACADEMIC_APP_TOKENS)) {
            return UserIntent.Greeting
        }

        // ── 2. Help (command-style only; avoid matching "help me study" or "helpful") ──
        if (HELP_EXACT_REGEX.matches(q) || HELP_PHRASES.any { q.contains(it) }) {
            return UserIntent.Help
        }

        // ── 2a. App Guidance ─────────────────────────────────────────────────
        if (isAppGuidance(q)) {
            val topic = when {
                q.containsAnyWord("attendance", "target", "criteria", "percentage", "bunk", "goal") -> "attendance"
                q.containsAnyWord("timetable", "class", "schedule", "lecture", "session") || q.contains("add class") -> "timetable"
                q.containsAnyWord("course", "subject", "professor", "prof") -> "course"
                q.containsAnyWord("task", "assignment", "homework", "todo") -> "task"
                q.containsAnyWord("exam", "test", "quiz", "midterm", "routine") -> "exam"
                q.containsAnyWord("holiday", "vacation", "break", "fest") -> "holiday"
                q.containsAnyWord("syllabus", "topic", "revision") || q.contains("study plan") -> "syllabus"
                q.containsAnyWord("backup", "sync", "widget", "notification") -> "backup"
                q.containsAnyWord("undo", "revert") -> "undo"
                else -> "general"
            }
            return UserIntent.AppGuidance(topic)
        }

        // ── 2b. Strict Off-Topic Pre-Filter (checked once here) ──────────────
        if (isOffTopic(raw)) {
            return UserIntent.OffTopic(raw)
        }

        val isNegated = NEGATION_GUARD_REGEX.containsMatchIn(q)
        val isQuestion = QUESTION_GUARD_REGEX.containsMatchIn(q) || q.endsWith("?")
        val allowMutations = !isNegated && !isQuestion

        // ── 2b-1. Semester Management (must precede AddCourse / AddClass!) ──
        if (q.containsAnyPhrase("show semester", "list semester", "my semester", "which semester", "current semester", "active semester") ||
            q == "semesters" || q == "semester"
        ) {
            return UserIntent.QuerySemesters
        }
        if (allowMutations &&
            q.containsAnyWord("switch", "change", "open", "activate", "select") &&
            q.containsWord("semester") &&
            !q.containsAnyWord("course", "class", "task", "exam")
        ) {
            extractSemesterName(raw)?.let { return UserIntent.SwitchSemester(it) }
        }
        if (allowMutations &&
            (q.containsAnyWord("create", "add", "new", "start", "make", "setup") || q.contains("set up")) &&
            q.containsWord("semester")
        ) {
            val semName = extractSemesterName(raw)
            if (!semName.isNullOrBlank()) {
                return UserIntent.CreateSemester(name = semName, makeActive = true)
            }
        }

        // ── 2b-1b. Save Pasted Syllabus Topics (must precede CompleteExam/MarkTaskDone!) ──
        if (allowMutations &&
            (q.contains("add syllabus") || q.contains("save syllabus") || q.contains("syllabus topics")) &&
            raw.contains(":")
        ) {
            val parts = raw.split(":", limit = 2)
            return UserIntent.SaveSyllabusText(
                courseHint = extractCourseHint(parts[0]) ?: extractCourseForDeleteOrMove(parts[0]),
                rawTopicsText = parts.getOrNull(1)?.trim().orEmpty()
            )
        }

        // ── 2b-2. Delete Task / Exam / Holiday (before generic class delete) ──
        if (allowMutations && q.containsAnyPhrase("delete task", "remove task", "delete assignment", "remove assignment")) {
            val hint = raw.replace(Regex("""(?i)\b(delete|remove|the|task|assignment|homework)\b"""), " ")
                .replace(MULTI_SPACE_REGEX, " ").trim()
            return UserIntent.DeleteTask(hint)
        }

        if (allowMutations && q.containsAnyPhrase("delete exam", "remove exam", "delete quiz", "delete midterm", "delete final")) {
            val hint = raw.replace(Regex("""(?i)\b(delete|remove|the|exams?)\b"""), " ")
                .replace(MULTI_SPACE_REGEX, " ").trim()
            return UserIntent.DeleteExam(hint.ifBlank { raw })
        }

        if (allowMutations && q.containsAnyPhrase("remove holiday", "delete holiday", "cancel holiday")) {
            val fallbackReason = raw
                .replace(Regex("""(?i)\b(remove|delete|cancel|the|academic|holidays?)\b"""), " ")
                .replace(Regex("""(?i)\b(today|tomorrow|yesterday|on|for)\b"""), " ")
                .replace(Regex("""\b\d{4}[-/]\d{1,2}[-/]\d{1,2}\b"""), " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
                .takeIf { it.isNotBlank() }
            return UserIntent.RemoveHoliday(
                dateHint = extractDateHint(q, now),
                reasonHint = extractHolidayReason(raw) ?: fallbackReason
            )
        }

        // ── 2b-3. Update Course Attendance Goal / Room ────────────────────────
        if (allowMutations &&
            ((q.containsAnyWord("set", "change", "update") && q.containsAnyWord("goal", "target", "criteria")) ||
                (q.containsAnyWord("change", "update", "set") && q.containsWord("room") &&
                    !q.containsAnyWord("class", "move", "shift", "reschedule")))
        ) {
            val pctMatch = Regex("""\b(\d{2,3})\s*%""").find(q)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: Regex("""\b(?:goal|target|to)\s+(\d{2,3})\b""").find(q)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return UserIntent.UpdateCourseSettings(
                courseHint = extractCourseHint(raw)
                    ?: extractCourseForDeleteOrMove(raw.replace(Regex("""\d+%?"""), " ")),
                minAttendanceGoal = pctMatch,
                roomHint = extractRoom(raw)
            )
        }

        // ── 2c. Revert / Undo ────────────────────────────────────────────────
        if (allowMutations &&
            q.containsAnyPhrase("revert back", "restore class", "restore deleted", "bring back", "undo last", "un-delete") ||
            (allowMutations && q.containsAnyWord("revert", "undo", "undelete"))
        ) {
            return UserIntent.RevertAction
        }

        // ── 2c-1. Delete / Cancel Class ──────────────────────────────────────
        val isDelete = q.containsAnyWord("delete", "remove", "cancel", "drop")
        if (allowMutations && isDelete && q.containsAnyWord("class", "classes", "lecture", "lectures", "session", "sessions", "lab", "labs", "tutorial", "tutorials")) {
            val scope = when {
                q.containsAnyPhrase("after today", "from tomorrow") || q.containsAnyWord("future", "upcoming") -> "after_today"
                q.containsAnyPhrase("only today", "just today") || q.containsAnyWord("today", "today's", "todays") -> "today"
                q.containsAnyPhrase("all classes", "all of", "every class") || q.containsWord("completely") -> "all"
                else -> if (extractDayHint(q, now) != null || extractDateHint(q, now) != null) "date" else "today"
            }
            val dateHint = if (scope == "date") (extractDateHint(q, now) ?: extractDayHint(q, now)) else null
            val courseHint = extractCourseForDeleteOrMove(raw)
            return UserIntent.DeleteClass(
                courseHint = courseHint,
                scope = scope,
                dateHint = dateHint
            )
        }

        // ── 2d. Reschedule / Move Class ──────────────────────────────────────
        val isMove = q.containsAnyPhrase("move class", "shift class", "move today", "shift today", "change class time", "reschedule class") ||
            q.containsWord("reschedule")
        if (allowMutations && (isMove || (q.containsAnyWord("move", "shift") && q.containsAnyWord("class", "classes", "lecture", "lectures", "session", "sessions")))) {
            val startTime = extractStartTime(q)
            val endTime = sanitizeEndTime(startTime, extractEndTime(q))
            val room = extractRoom(raw)
            val targetDay = extractDateHint(q, now) ?: extractDayHint(q, now) ?: "today"
            val scope = if (q.containsAnyWord("all", "future", "permanent") || q.contains("every week")) "all_future" else "only_today"
            val courseHint = extractCourseForDeleteOrMove(raw)
            return UserIntent.RescheduleClass(
                courseHint = courseHint,
                targetDateHint = targetDay,
                newStartTime = startTime,
                newEndTime = endTime,
                newRoom = room,
                scope = scope
            )
        }

        // ── 2e. Advanced Academic Capabilities ───────────────────────────────
        // Sudden Class Cancellation (never fires on questions like "Was AI cancelled?")
        if (allowMutations &&
            ((q.containsAnyWord("prof", "professor", "teacher", "dept", "department") &&
                q.containsAnyWord("cancel", "cancelled", "canceled")) ||
                q.containsAnyPhrase("cancelled today", "canceled today", "class cancelled", "class got cancelled", "lecture cancelled", "session cancelled"))
        ) {
            val courseHint = extractCourseForDeleteOrMove(raw)
            return UserIntent.ReportClassCancelled(courseHint = courseHint, reason = "Cancelled by professor")
        }

        // What-If Attendance Simulator (allowed even when phrased as a question!)
        if (q.containsAnyPhrase(
                "what if", "simulate attendance", "what happens if i skip",
                "what happens if i miss", "can i skip", "can i take off", "can i bunk"
            ) || q.containsWord("hypothetical")
        ) {
            val courseHint = extractCourseHint(raw)
            return UserIntent.SimulateAttendance(courseHint = courseHint, scenarioHint = raw)
        }

        // Timetable Class Swapping (require academic context; avoid bare "swap"/"switch" on themes/tabs/code)
        val hasAcademicSwapContext = q.containsAnyWord("class", "classes", "lecture", "lectures", "session", "sessions", "slot", "slots", "lab", "tutorial") ||
            extractCourseCode(raw) != null ||
            (q.containsWord("swap") && !q.containsAnyWord("theme", "mode", "tab", "model", "dark", "light", "semester", "variable", "variables"))
        if (allowMutations && hasAcademicSwapContext &&
            (q.containsWord("swap") || (q.containsAnyWord("exchange", "switch") &&
                q.containsAnyWord("class", "classes", "lecture", "lectures", "session", "sessions", "slot", "slots", "lab", "tutorial")))
        ) {
            val stripped = raw.replace(Regex("""(?i)\b(swap|exchange|switch)\b"""), " ")
            val parts = stripped.split(Regex("""(?i)\b(?:with|and|for)\b"""))
            val c1 = parts.getOrNull(0)?.let { extractCourseForDeleteOrMove(it) }
            val c2 = parts.getOrNull(1)?.let { extractCourseForDeleteOrMove(it) }
            val d1 = parts.getOrNull(0)?.let { extractDayHint(it.lowercase(Locale.ROOT), now) }
            val d2 = parts.getOrNull(1)?.let { extractDayHint(it.lowercase(Locale.ROOT), now) }
            return UserIntent.SwapClasses(course1Hint = c1, course2Hint = c2, day1Hint = d1, day2Hint = d2)
        }

        // Mass Holiday Range Declaration (supports ISO dates, "Nov 1 to Nov 5", "1 Nov till 5 Nov", weekdays)
        val hasHolidayRangeKeyword = q.containsAnyPhrase("college closed", "college off", "declare holiday range", "mark holiday range") ||
            q.containsAnyWord("holiday", "holidays", "vacation", "fest", "symposium") ||
            (q.containsWord("break") && q.containsAnyWord("winter", "summer", "spring", "diwali", "semester", "midsem", "college", "puja", "easter", "christmas"))
        if (allowMutations && hasHolidayRangeKeyword &&
            (RANGE_CONNECTOR_REGEX.containsMatchIn(q) || q.containsAnyPhrase("declare holiday range", "mark holiday range"))
        ) {
            val match = HOLIDAY_RANGE_REGEX.find(q)
            if (match != null) {
                val start = match.groupValues[1].trim()
                val end = match.groupValues[2].trim()
                val reason = extractHolidayReason(raw) ?: "College Event"
                return UserIntent.DeclareHolidayRange(startDateHint = start, endDateHint = end, reason = reason)
            }
        }

        // ── 3. MUTATIONS ─────────────────────────────────────────────────────
        val isAdd = q.containsAnyWord("add", "create", "new", "schedule", "put") || q.contains("set up")
        val isRemind = q.containsAnyPhrase("remind me", "remember to", "make a")

        // 3a. Add task / assignment (must precede AddClass so "add hw submit lab report" isn't parsed as AddClass!)
        if (allowMutations && (isAdd || isRemind) && q.containsAnyWord("task", "assignment", "homework", "todo", "work", "submit") ||
            (allowMutations && (isAdd || isRemind) && q.containsAnyPhrase("to-do", "to do"))
        ) {
            return UserIntent.AddTask(
                title = extractTaskTitle(raw),
                courseHint = extractCourseHint(raw),
                dueDateHint = extractDateHint(q, now),
                priority = extractPriority(q)
            )
        }

        // 3b. Add class session
        val specifiedRepeat = when {
            q.containsWord("weekly") || q.containsAnyPhrase("every week", "repeats weekly") || q.containsWord("recurring") -> "weekly"
            q.containsWord("once") || q.containsAnyPhrase("one time", "just today", "only today", "one-off") || q.containsWord("single") -> "once"
            else -> null
        }
        val isLabDocument = q.containsAnyPhrase("lab report", "lab manual", "lab sheet", "lab exam", "lab viva", "lab record", "lab file")
        if (allowMutations && (isAdd || isRemind) && q.containsAnyWord("class", "lecture", "session", "lab", "tutorial") && !isLabDocument) {
            if (!q.containsAnyPhrase("my class", "next class", "no class")) {
                val startTime = extractStartTime(q)
                val endTime = sanitizeEndTime(startTime, extractEndTime(q))
                val dateHint = extractDateHint(q, now)
                return UserIntent.AddClass(
                    courseHint = extractCourseHint(raw),
                    dayHint = extractDayHint(q, now),
                    startTime = startTime,
                    endTime = endTime,
                    roomHint = extractRoom(raw),
                    repeatMode = specifiedRepeat,
                    dateHint = dateHint
                )
            }
        }

        // 3c. Add exam
        if (allowMutations && isAdd && (q.containsAnyWord("exam", "test", "quiz", "midterm", "viva") || q.contains("final exam"))) {
            return UserIntent.AddExam(
                titleHint = extractExamTitle(raw),
                courseHint = extractCourseHint(raw),
                dateHint = extractDateHint(q, now),
                timeHint = extractStartTime(q),
                examType = extractExamType(q),
                location = extractRoom(raw)
            )
        }

        // 3d. Add course / subject
        if (allowMutations && isAdd && q.containsAnyWord("course", "subject", "paper", "elective")) {
            return UserIntent.AddCourse(
                nameHint = extractCourseHint(raw) ?: extractNewCourseName(raw),
                shortNameHint = extractCourseCode(raw),
                professorHint = extractProfessorName(raw),
                roomHint = extractRoom(raw),
                credits = extractCredits(q)
            )
        }

        // 3e-2. Toggle Syllabus Topic Completion (before CompleteExam/MarkTaskDone/MarkAttendance!)
        if (allowMutations &&
            q.containsAnyWord("syllabus", "topic", "unit", "chapter") &&
            (q.containsAnyWord("done", "complete", "completed", "finish", "finished", "reopen", "pending") ||
                q.contains("check off"))
        ) {
            val cleanedTopic = raw
                .replace(Regex("""(?i)\b(mark|check off|complete|completed|finish|finished|reopen|set|as|done|pending|syllabus|topic|unit|chapter|for|in)\b"""), " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
            return UserIntent.ToggleSyllabusTopic(
                topicHint = cleanedTopic.ifBlank { raw },
                courseHint = extractCourseHint(raw),
                completed = !q.containsAnyWord("reopen", "pending", "undo")
            )
        }

        // 3e. Mark task / exam done / complete
        if (allowMutations &&
            (q.containsAnyWord("done", "complete", "completed", "finished") ||
                q.containsAnyPhrase("mark as done", "mark complete", "check off"))
        ) {
            if (q.containsAnyWord("exam", "quiz", "midterm", "final", "test")) {
                val hint = raw.replace(Regex("""(?i)\b(mark|done|complete|completed|finished|as|exams?)\b"""), " ")
                    .replace(MULTI_SPACE_REGEX, " ").trim()
                return UserIntent.CompleteExam(hint.ifBlank { raw })
            }
            if (q.containsAnyWord("task", "assignment", "homework")) {
                val hint = raw.replace(Regex("""(?i)\b(mark|done|complete|completed|finished|as|tasks?|assignments?|homework)\b"""), " ")
                    .replace(MULTI_SPACE_REGEX, " ").trim()
                return UserIntent.MarkTaskDone(hint.ifBlank { raw })
            }
        }

        // 3f. Mark / update attendance (NO bare "mark" trigger!)
        val explicitAttStatus = when {
            q.containsAnyWord("absent", "missed", "skipped", "bunked") ||
                q.containsAnyPhrase("didn't go", "didnt go", "didn't attend", "didnt attend", "was not present", "not present", "i skipped", "i missed", "i bunked") -> "absent"
            q.containsAnyWord("present", "attended") ||
                q.containsAnyPhrase("i went", "i was there", "i attended", "i was present") -> "present"
            q.containsAnyWord("cancelled", "canceled") -> "cancelled"
            else -> null
        }
        val isAttendanceVerb = q.containsAnyPhrase("update attendance", "i attended", "i was present", "i was absent", "missed class", "i went") ||
            (q.containsWord("mark") && explicitAttStatus != null) ||
            q.containsAnyWord("bunked", "proxy")
        if (allowMutations && isAttendanceVerb && explicitAttStatus != null) {
            return UserIntent.MarkAttendance(
                courseHint = extractCourseHint(raw),
                statusHint = explicitAttStatus,
                dateHint = extractDateHint(q, now)
            )
        }

        // 3g. Add holiday / no class
        if (allowMutations &&
            q.containsAnyPhrase("add holiday", "mark holiday", "holiday on", "no class", "day off", "college closed", "college off", "institute closed")
        ) {
            return UserIntent.AddHoliday(
                dateHint = extractDateHint(q, now) ?: now.format(iso),
                reason = extractHolidayReason(raw)
            )
        }

        // ── 4. QUERIES ───────────────────────────────────────────────────────

        // 4a-0. Daily briefing / Exam readiness / Weekly workload & clashes / Syllabus status / Holidays
        if (q.containsAnyPhrase("daily briefing", "morning briefing", "brief me", "today's briefing", "daily digest")) {
            return UserIntent.QueryDailyBriefing
        }

        if (q.containsAnyPhrase("exam readiness", "how prepared", "am i ready", "prep status", "exam prep") ||
            q.containsWord("readiness")
        ) {
            return UserIntent.QueryExamReadiness(courseHint = extractCourseHint(raw))
        }

        if (q.containsAnyPhrase("analyze week", "analyze my week", "weekly workload", "check clash", "check clashes", "time conflict", "busiest day", "heaviest day") ||
            q.containsWord("workload")
        ) {
            return UserIntent.QueryWeeklyWorkload
        }

        if (q.containsAnyPhrase("syllabus status", "syllabus progress", "syllabus checklist", "show syllabus", "remaining topics")) {
            return UserIntent.QuerySyllabusStatus(courseHint = extractCourseHint(raw))
        }

        if (q.containsAnyPhrase("show holiday", "list holiday", "upcoming holiday", "is there a holiday", "what are the holidays", "any holiday") ||
            q.containsWord("holidays")
        ) {
            return UserIntent.QueryHolidays
        }

        // 4a. Stats / overview / summary dashboard
        if (q.containsAnyWord("stats", "overview", "dashboard", "summary", "overall", "performance") ||
            q.containsAnyPhrase("how am i doing", "report card", "my status")
        ) {
            return UserIntent.QueryStats
        }

        // 4b. Low attendance / at risk / bunkable
        if (q.containsAnyPhrase("low attendance", "at risk", "can i bunk", "how many can i bunk", "safe bunk") ||
            q.containsAnyWord("danger", "backlog", "shortage", "defaulter", "bunkable")
        ) {
            return UserIntent.QueryLowAttendance
        }

        // 4c. Tasks — BEFORE schedule ("today task" → tasks, not schedule)
        if (q.containsAnyWord("task", "tasks", "todo", "assignment", "assignments", "homework", "pending", "overdue", "incomplete") ||
            q.containsAnyPhrase("to-do", "to do", "due today", "what's due", "whats due")
        ) {
            return UserIntent.QueryUpcomingTasks()
        }

        // 4d. Study plan / study schedule
        if (q.containsAnyPhrase("study plan", "study schedule", "plan my study", "plan study",
                "revision plan", "prep schedule", "how should i study", "how to study", "study guide")
        ) {
            return UserIntent.StudyPlan(subject = extractCourseHint(raw))
        }

        // 4e. Explicit schedule query
        if (q.containsAnyWord("schedule", "timetable") ||
            q.containsAnyPhrase("my schedule", "what do i have", "what's today", "what is today", "show today", "today's class", "classes today")
        ) {
            val specificInQuery = extractSpecificDateIntent(q, now)
            if (specificInQuery != null && !q.containsWord("today")) {
                return UserIntent.QueryScheduleForDate(specificInQuery)
            }
            return UserIntent.QueryTodaySchedule
        }

        // 4e-2. Specific date schedule
        val specificDate = extractSpecificDateIntent(q, now)
        if (specificDate != null) {
            return UserIntent.QueryScheduleForDate(specificDate)
        }

        // 4f. Next class
        if (q.containsAnyPhrase("next class", "upcoming class", "when is my next", "next lecture",
                "next period", "when next", "what time is next")
        ) {
            return UserIntent.QueryNextClass
        }

        // 4g. Free time / gaps (NO bare "break" trigger!)
        if (q.containsAnyPhrase("free time", "free slot", "free period", "when am i free",
                "free today", "free window", "free hour", "free tomorrow", "break between", "breaks today", "long break") ||
            q.containsWord("gap") || q.containsWord("gaps")
        ) {
            return UserIntent.QueryFreeTime
        }

        // 4h. Attendance summary
        if (q.containsAnyWord("attendance", "attend", "percentage", "missed") || q.contains("how many classes")) {
            return UserIntent.QueryAttendance(extractCourseHint(raw))
        }

        // 4i. Exams
        if (q.containsAnyWord("exam", "exams", "test", "tests", "quiz", "quizzes", "midterm", "midterms", "final", "finals", "viva", "practical", "practicals")) {
            return UserIntent.QueryUpcomingExams()
        }

        // 4j. Courses
        if (q.containsAnyWord("course", "courses", "subject", "subjects", "enrolled") || q.contains("my classes")) {
            return UserIntent.QueryCourseSummary
        }

        // 4k. "today" alone → schedule
        if (q.containsWord("today")) return UserIntent.QueryTodaySchedule

        return UserIntent.Unknown(raw)
    }

    // ── Time extraction ───────────────────────────────────────────────────────

    fun extractStartTime(q: String): String? {
        val fromMatch = Regex("""\b(?:from|at|starting at?)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE).find(q)
        if (fromMatch != null) {
            return normalizeTime(
                hour = fromMatch.groupValues[1],
                min = fromMatch.groupValues[2],
                ampm = fromMatch.groupValues[3],
                hasExplicitColon = fromMatch.groupValues[2].isNotEmpty()
            )
        }
        val plain = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""", RegexOption.IGNORE_CASE).find(q)
        if (plain != null) {
            return normalizeTime(
                hour = plain.groupValues[1],
                min = plain.groupValues[2],
                ampm = plain.groupValues[3],
                hasExplicitColon = plain.groupValues[2].isNotEmpty()
            )
        }
        return null
    }

    fun extractEndTime(q: String): String? {
        // Avoid matching room numbers ("to room 204", "to 305"), course codes ("to CS 305"), or percentages ("to 85%")
        val toRegex = Regex("""\b(?:to|till|until|ending at?|ends at?)\s+(?!room\b|hall\b|lab\b|block\b|audi\b)(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b(?!\s*%|(?:\s*credits?))""", RegexOption.IGNORE_CASE)
        for (match in toRegex.findAll(q)) {
            val endStr = normalizeTime(
                hour = match.groupValues[1],
                min = match.groupValues[2],
                ampm = match.groupValues[3],
                hasExplicitColon = match.groupValues[2].isNotEmpty()
            )
            if (endStr != null) return endStr
        }
        val all = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""", RegexOption.IGNORE_CASE).findAll(q).toList()
        if (all.size >= 2) {
            val m = all[1]
            return normalizeTime(
                hour = m.groupValues[1],
                min = m.groupValues[2],
                ampm = m.groupValues[3],
                hasExplicitColon = m.groupValues[2].isNotEmpty()
            )
        }
        return null
    }

    private fun normalizeTime(hour: String, min: String, ampm: String, hasExplicitColon: Boolean): String? {
        var h = hour.toIntOrNull() ?: return null
        val m = if (min.isEmpty()) 0 else (min.toIntOrNull() ?: return null)
        if (m !in 0..59) return null
        val ap = ampm.lowercase(Locale.ROOT)
        if (ap.isNotEmpty()) {
            if (h !in 1..12) return null
            if (ap == "pm" && h < 12) h += 12
            if (ap == "am" && h == 12) h = 0
        } else {
            if (h !in 0..23) return null
            // Only infer afternoon 1-6 PM for bare conversational hours like "from 2 to 3" (never explicit 24h "06:00"!)
            if (!hasExplicitColon && !hour.startsWith("0") && h in 1..6) {
                h += 12
            }
        }
        return String.format(Locale.ROOT, "%02d:%02d", h, m)
    }

    private fun sanitizeEndTime(startTime: String?, endTime: String?): String? {
        if (endTime == null) return null
        if (startTime == null) return endTime
        return if (endTime > startTime) endTime else null
    }

    fun extractRoom(q: String): String? {
        val r = Regex("""\b(?:room|hall|lab|audi|block|building)\s+([A-Za-z0-9][A-Za-z0-9\-]*)""", RegexOption.IGNORE_CASE).find(q)
        return r?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun extractDayHint(q: String, now: LocalDate = LocalDate.now()): String? = when {
        q.containsWord("monday") -> "monday"
        q.containsWord("tuesday") -> "tuesday"
        q.containsWord("wednesday") -> "wednesday"
        q.containsWord("thursday") -> "thursday"
        q.containsWord("friday") -> "friday"
        q.containsWord("saturday") -> "saturday"
        q.containsWord("sunday") -> "sunday"
        q.containsWord("today") -> now.dayOfWeek.name.lowercase(Locale.ROOT)
        q.containsWord("tomorrow") -> now.plusDays(1).dayOfWeek.name.lowercase(Locale.ROOT)
        else -> null
    }

    private fun extractSpecificDateIntent(q: String, now: LocalDate): String? {
        val days = WEEKDAYS
        val explicitIso = Regex("""\b(\d{4}[-/]\d{1,2}[-/]\d{1,2})\b""").find(q)?.value?.let { parseDateToken(it, now) }
        if (explicitIso != null && q.containsAnyWord("schedule", "timetable", "class", "classes", "on", "for")) {
            return explicitIso.format(iso)
        }
        val nextWeekdayMatch = days.firstOrNull { q.contains("next $it") }
        if (nextWeekdayMatch != null) return nextOrThisWeekday(nextWeekdayMatch, forceNext = true, now = now)
        val thisOrOnWeekday = days.firstOrNull { q.contains("this $it") || q.contains("on $it") }
        if (thisOrOnWeekday != null) return nextOrThisWeekday(thisOrOnWeekday, forceNext = false, now = now)
        if (q.containsWord("tomorrow")) return now.plusDays(1).format(iso)
        if (q.containsWord("yesterday")) return now.minusDays(1).format(iso)
        val weekMatch = Regex("""\b(?:schedule for|timetable for|classes on|class on)\s+(\w+)\b""").find(q)
        if (weekMatch != null) {
            val day = weekMatch.groupValues[1]
            if (day in days) return nextOrThisWeekday(day, forceNext = false, now = now)
        }
        return null
    }

    private fun nextOrThisWeekday(day: String, forceNext: Boolean, now: LocalDate): String {
        val target = WEEKDAYS.indexOf(day) + 1  // 1-based Monday..Sunday
        var d = if (forceNext) now.plusDays(1) else now
        var count = 0
        while (d.dayOfWeek.value != target && count < 8) {
            d = d.plusDays(1)
            count++
        }
        return d.format(iso)
    }

    // ── Course / task / exam helpers ──────────────────────────────────────────

    fun extractCourseHint(text: String): String? {
        val stopWords = setOf(
            "today", "tomorrow", "yesterday", "class", "classes", "exam", "exams", "task", "tasks",
            "assignment", "homework", "add", "create", "new", "schedule", "for", "of", "in",
            "the", "a", "an", "my", "our", "this", "next", "all",
            "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
            "am", "pm", "from", "to", "till", "until", "at", "room", "hall", "lab",
            "morning", "evening", "afternoon", "night", "week", "day", "hour", "hours", "minute", "minutes",
            "goal", "target", "attendance", "percent", "percentage"
        )
        val patterns = listOf(
            Regex("""\b(?:course|subject)\s+([A-Za-z][\p{L}\p{N} \-]{1,30}?)(?:\s+(?:today|tomorrow|yesterday|class|exam|on|at|from|to|due|with|goal|target|in\s+room)\b|\s*$)""", RegexOption.IGNORE_CASE),
            Regex("""\b([A-Za-z]{2,6}\s*-?\s*\d{2,4})\b"""),  // CS305, CS-305, MAD101, CS 305
            Regex("""\b(?:for|of|in)\s+([A-Za-z][\p{L}\p{N} ]{1,30}?)(?:\s+(?:today|tomorrow|yesterday|class|classes|exam|on|at|from|to|due|with|goal|target|done|present|absent|cancelled|canceled)\b|\s*$)""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val hit = p.find(text)?.groupValues?.getOrNull(1)?.trim() ?: continue
            val cleaned = hit.split(MULTI_SPACE_REGEX)
                .filter { tok -> tok.isNotBlank() && tok.lowercase(Locale.ROOT) !in stopWords }
                .joinToString(" ")
                .trim()
            if (cleaned.length >= 2 && !cleaned.all { it.isDigit() }) return cleaned
        }
        return null
    }

    private fun extractNewCourseName(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new)\s+(course|subject)\s*"""), "")
            .replace(Regex("""(?i)\s*\b(with|prof|professor|room|hall|credits?|\d\s*credits?)\b.*$"""), "")
            .trim()
            .ifBlank { "New Course" }
    }

    private fun extractCourseCode(text: String): String? {
        return Regex("""\b([A-Za-z]{2,4}\s*-?\s*\d{2,4})\b""").find(text)?.groupValues?.getOrNull(1)
    }

    private fun extractProfessorName(text: String): String? {
        return Regex("""\b(?:prof|professor|instructor|dr|doctor)\.?\s+([\p{L} ]{2,30})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractCredits(q: String): Int {
        val m = Regex("""\b(\d{1,2})\s*credits?\b""", RegexOption.IGNORE_CASE).find(q)
        return (m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 3).coerceIn(1, 10)
    }

    fun extractDateHint(q: String, now: LocalDate = LocalDate.now()): String? = when {
        q.containsWord("today") -> now.format(iso)
        q.containsWord("tomorrow") -> now.plusDays(1).format(iso)
        q.containsWord("yesterday") -> now.minusDays(1).format(iso)
        q.contains("next monday") -> nextWeekday(1, now)
        q.contains("next tuesday") -> nextWeekday(2, now)
        q.contains("next wednesday") -> nextWeekday(3, now)
        q.contains("next thursday") -> nextWeekday(4, now)
        q.contains("next friday") -> nextWeekday(5, now)
        q.contains("next saturday") -> nextWeekday(6, now)
        q.contains("next sunday") -> nextWeekday(7, now)
        else -> {
            val match = DATE_TOKEN_REGEX.find(q)
            match?.value?.let { parseDateToken(it, now)?.format(iso) }
        }
    }

    internal fun parseDateToken(token: String, now: LocalDate = LocalDate.now()): LocalDate? {
        val clean = token.trim().lowercase(Locale.ROOT).replace(",", "")
        // ISO YYYY-MM-DD or YYYY/MM/DD
        Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""").matchEntire(clean)?.let { m ->
            val (y, mo, d) = m.destructured
            return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
        }
        // DD-MM-YYYY or DD/MM/YYYY
        Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$""").matchEntire(clean)?.let { m ->
            val (a, b, y) = m.destructured
            val ai = a.toInt()
            val bi = b.toInt()
            val yi = y.toInt()
            return if (ai > 12) {
                runCatching { LocalDate.of(yi, bi, ai) }.getOrNull()
            } else if (bi > 12) {
                runCatching { LocalDate.of(yi, ai, bi) }.getOrNull()
            } else {
                // Default DD/MM when ambiguous
                runCatching { LocalDate.of(yi, bi, ai) }.getOrNull()
            }
        }
        // DD-MM or DD/MM with smart year rollover
        Regex("""^(\d{1,2})[-/](\d{1,2})$""").matchEntire(clean)?.let { m ->
            val (a, b) = m.destructured
            val ai = a.toInt()
            val bi = b.toInt()
            val (day, month) = if (ai > 12) ai to bi else if (bi > 12) bi to ai else ai to bi
            return dateWithYearRollover(month, day, now)
        }
        // "Nov 1" / "November 5 2026"
        Regex("""^([a-z]{3,9})\s+(\d{1,2})(?:\s+(\d{4}))?$""").matchEntire(clean)?.let { m ->
            val month = parseMonthName(m.groupValues[1]) ?: return null
            val day = m.groupValues[2].toIntOrNull() ?: return null
            val year = m.groupValues[3].toIntOrNull()
            return if (year != null) runCatching { LocalDate.of(year, month, day) }.getOrNull()
            else dateWithYearRollover(month.value, day, now)
        }
        // "1 Nov" / "5 November 2026"
        Regex("""^(\d{1,2})\s+([a-z]{3,9})(?:\s+(\d{4}))?$""").matchEntire(clean)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return null
            val month = parseMonthName(m.groupValues[2]) ?: return null
            val year = m.groupValues[3].toIntOrNull()
            return if (year != null) runCatching { LocalDate.of(year, month, day) }.getOrNull()
            else dateWithYearRollover(month.value, day, now)
        }
        return null
    }

    private fun dateWithYearRollover(month: Int, day: Int, now: LocalDate): LocalDate? {
        val candidate = runCatching { LocalDate.of(now.year, month, day) }.getOrNull() ?: return null
        return if (candidate.isBefore(now.minusDays(60))) {
            runCatching { LocalDate.of(now.year + 1, month, day) }.getOrNull()
        } else {
            candidate
        }
    }

    private fun parseMonthName(raw: String): Month? = when (raw.lowercase(Locale.ROOT).take(3)) {
        "jan" -> Month.JANUARY
        "feb" -> Month.FEBRUARY
        "mar" -> Month.MARCH
        "apr" -> Month.APRIL
        "may" -> Month.MAY
        "jun" -> Month.JUNE
        "jul" -> Month.JULY
        "aug" -> Month.AUGUST
        "sep" -> Month.SEPTEMBER
        "oct" -> Month.OCTOBER
        "nov" -> Month.NOVEMBER
        "dec" -> Month.DECEMBER
        else -> null
    }

    private fun extractTaskTitle(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new|remind me to?|remember to?|make a?|put)\s+(a\s+)?(task|assignment|homework|hw|assgn|asmt|todo|work|to-do)\s*"""), "")
            .replace(Regex("""(?i)^(add|create|new|remind me to?|remember to?|make a?|put)\s+"""), "")
            .replace(Regex("""(?i)\s+\b(?:for\s+(?:course|subject|my\s+course|[A-Za-z]{2,6}\s*-?\s*\d{2,4}|[A-Za-z][A-Za-z ]{1,25})|due|by|priority|high\s+priority|medium\s+priority|low\s+priority|today|tomorrow|on\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|\d))\b.*$"""), "")
            .trim()
            .ifBlank { text.trim().take(80) }
    }

    private fun extractExamTitle(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new|schedule)\s+(an?\s+)?(exam|test|quiz|midterm|viva)?\s*"""), "")
            .replace(Regex("""(?i)\s+\b(for|in|on|at|today|tomorrow)\b.*$"""), "")
            .trim()
            .ifBlank { "Exam" }
    }

    private fun extractExamType(q: String): String = when {
        q.containsWord("midterm") -> "Midterm"
        q.containsWord("quiz") -> "Quiz"
        q.containsWord("final") -> "Final"
        q.containsWord("viva") -> "Viva"
        q.containsWord("lab") -> "Lab Exam"
        else -> "Midterm"
    }

    private fun extractHolidayReason(text: String): String? {
        return Regex("""\b(?:for|because of|due to|called|named)\s+(.{3,})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""(?i)\s*\b(today|tomorrow|from\s+\S+\s+(?:to|till|until)|on\s+\d).*$"""), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun extractPriority(q: String): String = when {
        q.containsAnyPhrase("high priority") || q.containsAnyWord("urgent", "important", "asap", "critical") -> "high"
        q.containsAnyPhrase("low priority", "not urgent") || q.containsWord("whenever") -> "low"
        else -> "medium"
    }

    private fun nextWeekday(dayOfWeek: Int, now: LocalDate): String {
        var d = now.plusDays(1)
        while (d.dayOfWeek.value != dayOfWeek) d = d.plusDays(1)
        return d.format(iso)
    }

    fun extractCourseForDeleteOrMove(text: String): String? {
        extractCourseCode(text)?.let { return it }

        val cleaned = text.trim()
            .replace(Regex("""(?i)\b(delete|remove|cancel|drop|reschedule|move|shift|undo|revert|swap|exchange|switch)\b"""), " ")
            .replace(Regex("""(?i)\b(only|just|all|every|upcoming|future|completely|scheduled)\b"""), " ")
            .replace(Regex("""(?i)\b(classes|class|lectures|lecture|sessions|session|lab|labs|tutorials?)\b"""), " ")
            .replace(Regex("""(?i)\b(after|before|from|to|till|until|at|on|in|room|hall)\b"""), " ")
            .replace(Regex("""(?i)\b(today's|todays|today|tomorrow's|tomorrows|tomorrow|yesterday's|yesterdays|yesterday)\b"""), " ")
            .replace(Regex("""(?i)\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b"""), " ")
            .replace(Regex("""(?i)\b(am|pm)\b"""), " ")
            .replace(Regex("""(?i)\b(of|for|the|a|an|my|our|please)\b"""), " ")
            .replace(Regex("""\b\d{1,2}(?::\d{2})?\b"""), " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        return cleaned.ifBlank { null }
    }

    fun isOffTopic(text: String): Boolean {
        val q = normalizeStudentText(text.trim().lowercase(Locale.ROOT))
        if (hasAnyWord(q, ACADEMIC_APP_TOKENS)) return false
        if (GREETING_REGEX.containsMatchIn(q) || HELP_EXACT_REGEX.matches(q) || HELP_PHRASES.any { q.contains(it) }) return false
        if (OFF_TOPIC_PATTERNS.any { q.contains(it) }) return true
        return GENERAL_KNOWLEDGE_REGEX.containsMatchIn(q)
    }

    fun isAppGuidance(text: String): Boolean {
        val q = text.trim().lowercase(Locale.ROOT)
        val isHowTo = q.containsAnyPhrase(
            "how do i", "how to", "how can i", "where do i", "where is",
            "how does", "guide me", "how to change", "how to set", "how to use", "how to add"
        )
        val hasFeature = q.containsAnyWord(
            "attendance", "target", "criteria", "bunk", "goal", "class", "course",
            "subject", "timetable", "schedule", "task", "assignment", "homework",
            "exam", "holiday", "syllabus", "topic", "revision", "backup", "widget",
            "notification", "settings", "theme", "undo", "revert"
        )
        return isHowTo && hasFeature
    }

    internal fun normalizeStudentText(rawLower: String): String {
        var s = rawLower
        s = s.replace(Regex("""(?<![a-z0-9\-])(\d+)(?:st|nd|rd|th)\s*(?:sem|semester)(?![a-z0-9\-])"""), "semester $1")
        s = s.replace(Regex("""(?<![a-z0-9\-])(?:sem|sems)(?![a-z0-9\-])"""), "semester")
        s = s.replace(Regex("""(?<![a-z0-9\-])attendence(?![a-z0-9\-])"""), "attendance")
        s = s.replace(Regex("""(?<![a-z0-9\-])att(?![a-z0-9\-])"""), "attendance")
        s = s.replace(Regex("""(?<![a-z0-9\-])(?:tmrw|tomm|tomorow|tom)(?![a-z0-9\-])"""), "tomorrow")
        s = s.replace(Regex("""(?<![a-z0-9\-])tdy(?![a-z0-9\-])"""), "today")
        s = s.replace(Regex("""(?<![a-z0-9\-])yday(?![a-z0-9\-])"""), "yesterday")
        s = s.replace(Regex("""(?<![a-z0-9\-])tt(?![a-z0-9\-])"""), "timetable")
        s = s.replace(Regex("""(?<![a-z0-9\-])sched(?![a-z0-9\-])"""), "schedule")
        s = s.replace(Regex("""(?<![a-z0-9\-])hw(?![a-z0-9\-])"""), "homework")
        s = s.replace(Regex("""(?<![a-z0-9\-])(?:assgn|asmt)(?![a-z0-9\-])"""), "assignment")
        s = s.replace(Regex("""(?<![a-z0-9\-])lecs(?![a-z0-9\-])"""), "lectures")
        s = s.replace(Regex("""(?<![a-z0-9\-])lec(?![a-z0-9\-])"""), "lecture")
        s = s.replace(Regex("""(?<![a-z0-9\-])tuts(?![a-z0-9\-])"""), "tutorials")
        s = s.replace(Regex("""(?<![a-z0-9\-])tut(?![a-z0-9\-])"""), "tutorial")
        s = s.replace(Regex("""(?<![a-z0-9\-])nxt(?![a-z0-9\-])"""), "next")
        s = s.replace(Regex("""(?<![a-z0-9\-])del(?![a-z0-9\-])"""), "delete")
        s = s.replace(Regex("""(?<![a-z0-9\-])cncl(?![a-z0-9\-])"""), "cancel")
        s = s.replace(Regex("""(?<![a-z0-9\-])mon(?![a-z0-9\-])"""), "monday")
        s = s.replace(Regex("""(?<![a-z0-9\-])tues?(?![a-z0-9\-])"""), "tuesday")
        s = s.replace(Regex("""(?<![a-z0-9\-])wed(?![a-z0-9\-])"""), "wednesday")
        s = s.replace(Regex("""(?<![a-z0-9\-])thurs?(?![a-z0-9\-])"""), "thursday")
        s = s.replace(Regex("""(?<![a-z0-9\-])fri(?![a-z0-9\-])"""), "friday")
        s = s.replace(Regex("""(?<![a-z0-9\-])sat(?![a-z0-9\-])"""), "saturday")
        s = s.replace(Regex("""(?<![a-z0-9\-])sun(?![a-z0-9\-])"""), "sunday")
        return s.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    internal fun extractSemesterName(raw: String): String? {
        val norm = raw.trim()
        Regex("""(?i)\b(?:sem|semester)\s*[-_]?\s*(\d{1,2})\b""").find(norm)?.let {
            return "Semester ${it.groupValues[1]}"
        }
        Regex("""(?i)\b(\d{1,2})(?:st|nd|rd|th)\s*(?:sem|semester)\b""").find(norm)?.let {
            return "Semester ${it.groupValues[1]}"
        }
        Regex("""(?i)\b((?:fall|spring|summer|winter|autumn|monsoon)\s+\d{4})\b""").find(norm)?.let {
            return it.groupValues[1].split(MULTI_SPACE_REGEX)
                .joinToString(" ") { w -> w.lowercase(Locale.ROOT).replaceFirstChar { ch -> ch.uppercase() } }
        }
        Regex("""(?i)\b(?:sem|semester)\s+(?:named|called)?\s*([A-Za-z0-9][A-Za-z0-9\- ]{0,24}?)(?:\s+(?:and|with|then|from|for|to|add|import|courses?|slots?|classes?)\b|$)""")
            .find(norm)?.let {
                val candidate = it.groupValues[1].trim()
                if (candidate.isNotBlank() && !candidate.equals("new", ignoreCase = true) && !candidate.equals("to", ignoreCase = true)) {
                    return candidate.replaceFirstChar { ch -> ch.uppercase() }
                }
            }
        return null
    }

    private fun String.containsWord(word: String): Boolean =
        Regex("""(?<![\p{L}\p{N}])${Regex.escape(word)}(?![\p{L}\p{N}])""").containsMatchIn(this)

    private fun String.containsAnyWord(vararg tokens: String): Boolean =
        tokens.any { this.containsWord(it) }

    private fun String.containsAnyPhrase(vararg phrases: String): Boolean =
        phrases.any { phrase ->
            Regex("""(?<![\p{L}\p{N}])${Regex.escape(phrase)}(?![\p{L}\p{N}])""").containsMatchIn(this)
        }

    private fun hasAnyWord(q: String, tokens: List<String>): Boolean =
        tokens.any { tok ->
            if (tok.contains(" ")) q.contains(tok) else q.containsWord(tok)
        }

    private val WEEKDAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val RANGE_CONNECTOR_REGEX = Regex("""\b(?:to|till|until|through)\b""", RegexOption.IGNORE_CASE)

    private const val DATE_EXPR =
        """(?:\d{4}[-/]\d{1,2}[-/]\d{1,2}|\d{1,2}[-/]\d{1,2}(?:[-/]\d{2,4})?|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+\d{1,2}(?:,?\s*\d{4})?|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*(?:\s+\d{4})?|(?:today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday))"""

    private val DATE_TOKEN_REGEX = Regex("""(?i)\b$DATE_EXPR\b""")
    private val HOLIDAY_RANGE_REGEX = Regex(
        """(?i)(?:from\s+)?\b($DATE_EXPR)\b\s+(?:to|till|until|through)\s+\b($DATE_EXPR)\b"""
    )

    private val NEGATION_GUARD_REGEX = Regex(
        """\b(?:don't|dont|do not|never|shouldn't|shouldnt|won't|wont|please not|not to)\b""",
        RegexOption.IGNORE_CASE
    )

    private val QUESTION_GUARD_REGEX = Regex(
        """^(?:was|were|did|does|do|is|are|has|have|had|can you tell|tell me if|check if|show me|list|what are|what is|what's|what was|how many|when is|when was|who|which)\b""",
        RegexOption.IGNORE_CASE
    )

    private val GREETING = listOf(
        "hi", "hello", "hey", "hii", "hiii", "howdy", "yo", "sup",
        "good morning", "good afternoon", "good evening", "what's up", "whats up", "namaste"
    )
    private val GREETING_REGEX = Regex(
        """\b(?:${GREETING.joinToString("|") { Regex.escape(it) }})\b""",
        RegexOption.IGNORE_CASE
    )

    private val HELP_EXACT_REGEX = Regex("""^(?:help|commands|features|instructions|guide)\s*[!.?]*$""")
    private val HELP_PHRASES = listOf(
        "what can you do", "how do you work", "what do you know",
        "what can i ask", "list commands", "show commands", "show features"
    )

    private val GENERAL_KNOWLEDGE_REGEX = Regex(
        """^(who (is|was|are|were|won|invented)|what is the (capital|weather|forecast|recipe|population|currency|meaning of)|how to (cook|bake|make pizza|fix a car|lose weight|code in|write python|play guitar)|tell me a joke|write a (poem|story|song|essay|letter|script))\b"""
    )

    private val ACADEMIC_APP_TOKENS = listOf(
        "class", "classes", "lecture", "lectures", "session", "sessions", "lab", "labs",
        "tutorial", "tutorials", "timetable", "schedule", "routine", "course", "courses",
        "subject", "subjects", "paper", "syllabus", "attendance", "attend", "attended",
        "present", "absent", "bunk", "bunkable", "skip", "skipping", "proxy", "task",
        "tasks", "assignment", "assignments", "homework", "todo", "to-do", "exam", "exams",
        "test", "tests", "midterm", "midterms", "quiz", "quizzes", "viva", "final", "finals",
        "practical", "practicals", "holiday", "holidays", "vacation", "break", "fest",
        "symposium", "college", "university", "institute", "campus", "school", "semester", "sem", "sems",
        "term", "trimester", "slot", "slots", "period", "periods", "tt", "sched",
        "credits", "gpa", "cgpa", "professor", "prof", "teacher", "faculty", "sir", "room",
        "hall", "audi", "block", "building", "floor", "reschedule", "swap", "cancel",
        "free time", "free slot", "free window", "study plan", "study schedule", "revision",
        "due date", "deadline", "settings", "theme", "dark mode", "undo", "revert",
        "briefing", "readiness", "workload", "clash", "topic", "backup", "widget", "notification"
    )

    private val OFF_TOPIC_PATTERNS = listOf(
        "write python", "write java", "write c++", "write javascript", "write html", "write css",
        "write code", "debug this code", "leetcode", "hackerrank", "binary tree", "linked list",
        "sql query to select", "react component", "flutter code",
        "who is the president", "who is the prime minister", "capital of", "weather today",
        "forecast", "stock price", "cryptocurrency", "bitcoin", "ethereum", "population of",
        "world cup", "super bowl", "champions league", "cricket score", "ipl match",
        "tell me a joke", "write a joke", "write a story", "write a poem", "write an essay",
        "movie recommendation", "favorite movie", "actor", "actress", "taylor swift", "marvel",
        "netflix", "anime", "video game", "minecraft", "fortnite", "gta",
        "recipe for", "how to cook", "ingredients for", "how to bake", "lose weight", "workout routine",
        "calorie count", "horoscope", "astrology", "relationship advice", "dating advice"
    )
}
