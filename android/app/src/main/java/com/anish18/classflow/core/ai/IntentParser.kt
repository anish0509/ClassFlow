package com.anish18.classflow.core.ai

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Production-grade deterministic intent parser.
 *
 * Priority order (first match wins):
 *   1. Greeting / Help
 *   2. Mutations — AddClass, AddTask, AddExam, AddCourse, MarkTaskDone, MarkAttendance, AddHoliday
 *   3. Queries — Stats, LowAttendance, Tasks, Schedule, NextClass, FreeTime, Attendance, Exams, Courses
 *   4. "today" fallback → schedule
 *   5. Unknown
 */
object IntentParser {

    private val today: LocalDate get() = LocalDate.now()
    private val iso: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parse(text: String): UserIntent {
        val q = text.trim().lowercase()

        // ── 1. Greeting ──────────────────────────────────────────────────────
        if (GREETING.any { q.contains(it) } && q.length < 30) return UserIntent.Greeting

        // ── 2. Help ──────────────────────────────────────────────────────────
        if (HELP.any { q.contains(it) }) return UserIntent.Help

        // ── 2a. App Guidance ─────────────────────────────────────────────────
        if (isAppGuidance(q)) {
            val topic = when {
                q.containsAny("attendance", "target", "criteria", "percentage", "bunk") -> "attendance"
                q.containsAny("timetable", "class", "schedule", "lecture", "session", "add class") -> "timetable"
                q.containsAny("course", "subject", "professor", "prof") -> "course"
                q.containsAny("task", "assignment", "homework", "todo") -> "task"
                q.containsAny("exam", "test", "quiz", "midterm", "routine") -> "exam"
                q.containsAny("holiday", "vacation", "break", "fest") -> "holiday"
                q.containsAny("undo", "revert") -> "undo"
                else -> "general"
            }
            return UserIntent.AppGuidance(topic)
        }

        // ── 2b. Strict Off-Topic Pre-Filter ──────────────────────────────────
        if (isOffTopic(text)) {
            return UserIntent.OffTopic(text.trim())
        }

        // ── 2c. Revert / Undo ────────────────────────────────────────────────
        if (q.containsAny("revert back", "revert", "undo", "restore class", "restore deleted", "bring back", "undo last", "un-delete", "undelete")) {
            return UserIntent.RevertAction
        }

        // ── 2c. Delete / Cancel Class ─────────────────────────────────────────
        val isDelete = q.containsAny("delete", "remove", "cancel", "drop")
        if (isDelete && q.containsAny("class", "classes", "lecture", "lectures", "session", "sessions", "lab", "labs", "tutorial")) {
            val scope = when {
                q.containsAny("after today", "from tomorrow", "future", "upcoming") -> "after_today"
                q.containsAny("only today", "just today", "today", "today's", "todays") -> "today"
                q.containsAny("all classes", "all of", "every class", "completely") -> "all"
                else -> if (extractDayHint(q) != null || extractDateHint(q) != null) "date" else "today"
            }
            val dateHint = if (scope == "date") (extractDateHint(q) ?: extractDayHint(q)) else null
            val courseHint = extractCourseForDeleteOrMove(text)
            return UserIntent.DeleteClass(
                courseHint = courseHint,
                scope = scope,
                dateHint = dateHint
            )
        }

        // ── 2d. Reschedule / Move Class ───────────────────────────────────────
        val isMove = q.containsAny("reschedule", "move class", "shift class", "move today", "shift today", "change class time", "reschedule class")
        if (isMove || (q.containsAny("move", "shift") && q.containsAny("class", "classes", "lecture", "lectures", "session"))) {
            val startTime = extractStartTime(q)
            val endTime = extractEndTime(q)
            val room = extractRoom(q)
            val targetDay = extractDateHint(q) ?: extractDayHint(q) ?: "today"
            val scope = if (q.containsAny("all", "future", "permanent", "every week")) "all_future" else "only_today"
            val courseHint = extractCourseForDeleteOrMove(text)
            return UserIntent.RescheduleClass(
                courseHint = courseHint,
                targetDateHint = targetDay,
                newStartTime = startTime,
                newEndTime = endTime,
                newRoom = room,
                scope = scope
            )
        }

        // ── 2e. Advanced Academic Capabilities ────────────────────────────────
        // Sudden Class Cancellation
        if ((q.containsAny("prof", "professor", "teacher", "dept", "department") && q.containsAny("cancel", "cancelled", "canceled", "off")) ||
            (q.containsAny("cancelled today", "canceled today", "class cancelled", "class got cancelled", "lecture cancelled", "session cancelled"))) {
            val courseHint = extractCourseForDeleteOrMove(text)
            return UserIntent.ReportClassCancelled(courseHint = courseHint, reason = "Cancelled by professor")
        }

        // What-If Attendance Simulator
        if (q.containsAny("what if", "simulate attendance", "hypothetical", "what happens if i skip", "what happens if i miss", "can i skip", "can i take off", "can i bunk")) {
            val courseHint = extractCourseHint(text)
            return UserIntent.SimulateAttendance(courseHint = courseHint, scenarioHint = text.trim())
        }

        // Timetable Class Swapping
        if (q.containsAny("swap", "exchange", "switch")) {
            val stripped = text.replace(Regex("""(?i)\b(swap|exchange|switch)\b"""), " ")
            val parts = stripped.split(Regex("""(?i)\b(?:with|and|for)\b"""))
            val c1 = parts.getOrNull(0)?.let { extractCourseForDeleteOrMove(it) }
            val c2 = parts.getOrNull(1)?.let { extractCourseForDeleteOrMove(it) }
            val d1 = parts.getOrNull(0)?.let { extractDayHint(it.lowercase()) }
            val d2 = parts.getOrNull(1)?.let { extractDayHint(it.lowercase()) }
            return UserIntent.SwapClasses(course1Hint = c1, course2Hint = c2, day1Hint = d1, day2Hint = d2)
        }

        // Mass Holiday Range Declaration
        if ((q.containsAny("college closed", "college off", "holiday", "holidays", "break", "fest", "symposium") && q.containsAny(" to ", " till ", " until ")) ||
            q.containsAny("declare holiday range", "mark holiday range")) {
            val rangeRegex = Regex("""(?i)(?:from\s+)?(\w+(?:\s+\d+)?)\s+(?:to|till|until)\s+(\w+(?:\s+\d+)?)""")
            val match = rangeRegex.find(q)
            val start = match?.groupValues?.getOrNull(1) ?: "today"
            val end = match?.groupValues?.getOrNull(2) ?: "sunday"
            val reason = extractHolidayReason(text) ?: "College Event"
            return UserIntent.DeclareHolidayRange(startDateHint = start, endDateHint = end, reason = reason)
        }

        // ── 3. MUTATIONS ─────────────────────────────────────────────────────

        val isAdd = q.containsAny("add ", "create ", "new ", "schedule ", "set up ", "put ")
        val isRemind = q.containsAny("remind me", "remember to", "make a")

        // 3a. Add class session — "add class", "add a class", "add lecture"
        val specifiedRepeat = when {
            q.containsAny("weekly", "every week", "repeats weekly", "recurring") -> "weekly"
            q.containsAny("once", "one time", "just today", "only today", "one-off", "single") -> "once"
            else -> null
        }
        if ((isAdd || isRemind) && q.containsAny("class", "lecture", "session", "lab", "tutorial")) {
            if (!q.containsAny("my class", "next class", "no class")) {
                return UserIntent.AddClass(
                    courseHint  = extractCourseHint(text),
                    dayHint     = extractDayHint(q),
                    startTime   = extractStartTime(q),
                    endTime     = extractEndTime(q),
                    roomHint    = extractRoom(q),
                    repeatMode  = specifiedRepeat
                )
            }
        }

        // 3b. Add task / assignment
        if ((isAdd || isRemind) && q.containsAny("task", "assignment", "homework", "todo", "to-do", "to do", "work", "submit")) {
            return UserIntent.AddTask(
                title       = extractTaskTitle(text),
                courseHint  = extractCourseHint(text),
                dueDateHint = extractDateHint(q),
                priority    = extractPriority(q)
            )
        }

        // 3c. Add exam
        if (isAdd && q.containsAny("exam", "test", "quiz", "midterm", "final exam", "viva")) {
            return UserIntent.AddExam(
                titleHint  = extractExamTitle(text),
                courseHint = extractCourseHint(text),
                dateHint   = extractDateHint(q),
                timeHint   = extractStartTime(q),
                examType   = extractExamType(q),
                location   = extractRoom(q)
            )
        }

        // 3d. Add course / subject
        if (isAdd && q.containsAny("course", "subject", "paper", "elective")) {
            return UserIntent.AddCourse(
                nameHint = extractCourseHint(text) ?: extractNewCourseName(text),
                shortNameHint = extractCourseCode(text),
                professorHint = extractProfessorName(text),
                roomHint = extractRoom(q),
                credits = extractCredits(q)
            )
        }

        // 3e. Mark task done / complete
        if (q.containsAny("done", "complete", "finished", "mark as done", "mark complete", "check off")) {
            if (q.containsAny("task", "assignment", "homework")) {
                val hint = text.replace(Regex("(?i)(mark|done|complete|finished|as|task|assignment|homework)"), "").trim()
                return UserIntent.MarkTaskDone(hint)
            }
        }

        // 3f. Mark / update attendance
        if (q.containsAny("mark", "update attendance", "i attended", "i was present", "i was absent",
                "missed class", "skipped", "bunked", "bunk", "proxy", "absent", "i went")) {
            return UserIntent.MarkAttendance(
                courseHint = extractCourseHint(text),
                statusHint = when {
                    q.containsAny("absent", "miss", "skip", "bunk", "didn't go", "didn't attend", "was not", "not present") -> "absent"
                    q.containsAny("cancelled", "canceled", "cancel") -> "cancelled"
                    q.containsAny("present", "attend", "went", "i went", "i was there") -> "attended"
                    else -> "attended"
                },
                dateHint = extractDateHint(q)
            )
        }

        // 3g. Add holiday / no class
        if (q.containsAny("add holiday", "mark holiday", "holiday on", "no class", "day off",
                "college closed", "college off", "institute closed")) {
            return UserIntent.AddHoliday(
                dateHint = extractDateHint(q) ?: today.format(iso),
                reason   = extractHolidayReason(text)
            )
        }

        // ── 4. QUERIES ────────────────────────────────────────────────────────

        // 4a. Stats / overview / summary dashboard
        if (q.containsAny("stats", "overview", "dashboard", "summary", "how am i doing",
                "overall", "performance", "report card", "my status")) {
            return UserIntent.QueryStats
        }

        // 4b. Low attendance / at risk / bunkable
        if (q.containsAny("low attendance", "at risk", "danger", "backlog",
                "shortage", "defaulter", "bunkable", "can i bunk", "how many can i bunk", "safe bunk")) {
            return UserIntent.QueryLowAttendance
        }

        // 4c. Tasks — BEFORE schedule ("today task" → tasks, not schedule)
        if (q.containsAny("task", "todo", "to-do", "to do", "assignment", "homework",
                "pending", "due today", "what's due", "overdue", "incomplete")) {
            return UserIntent.QueryUpcomingTasks()
        }

        // 4d. Study plan / study schedule (must precede timetable schedule matching)
        if (q.containsAny("study plan", "study schedule", "plan my study", "plan study",
                "revision plan", "prep schedule", "how should i study", "how to study", "study guide")) {
            return UserIntent.StudyPlan(subject = extractCourseHint(text))
        }

        // 4e. Explicit schedule query (NOT triggered by "class today" in add-class sentence)
        if (q.containsAny("schedule", "timetable", "my schedule", "what do i have",
                "what's today", "what is today", "show today", "today's class", "classes today")) {
            return UserIntent.QueryTodaySchedule
        }

        // 4e. Specific date schedule
        val specificDate = extractSpecificDateIntent(q)
        if (specificDate != null) {
            return UserIntent.QueryScheduleForDate(specificDate)
        }

        // 4f. Next class
        if (q.containsAny("next class", "upcoming class", "when is my next", "next lecture",
                "next period", "when next", "what time is next")) {
            return UserIntent.QueryNextClass
        }

        // 4g. Free time / gaps
        if (q.containsAny("free time", "free slot", "free period", "gap", "when am i free",
                "free today", "free window", "free hour", "break", "free tomorrow")) {
            return UserIntent.QueryFreeTime
        }

        // 4h. Attendance summary
        if (q.containsAny("attendance", "attend", "percentage", "how many classes", "missed")) {
            return UserIntent.QueryAttendance(extractCourseHint(text))
        }

        // 4i. Exams
        if (q.containsAny("exam", "test", "quiz", "midterm", "final", "viva", "practical")) {
            return UserIntent.QueryUpcomingExams()
        }

        // 4j. Courses
        if (q.containsAny("course", "subject", "my classes", "enrolled", "courses", "subjects")) {
            return UserIntent.QueryCourseSummary
        }

        // 4k. "today" alone → schedule
        if (q.containsAny("today")) return UserIntent.QueryTodaySchedule

        // 4l. Final off-topic check before Unknown
        if (isOffTopic(text)) {
            return UserIntent.OffTopic(text.trim())
        }

        return UserIntent.Unknown(text.trim())
    }

    // ── Time extraction ───────────────────────────────────────────────────────

    fun extractStartTime(q: String): String? {
        val fromTime = Regex("""(?:from|at|starting at?)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE).find(q)
        if (fromTime != null) return normalizeTime(fromTime.groupValues[1], fromTime.groupValues[2], fromTime.groupValues[3])
        val plain = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)""", RegexOption.IGNORE_CASE).find(q)
        if (plain != null) return normalizeTime(plain.groupValues[1], plain.groupValues[2], plain.groupValues[3])
        return null
    }

    fun extractEndTime(q: String): String? {
        val toTime = Regex("""(?:to|till|until|ending at?|ends at?)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE).find(q)
        if (toTime != null) return normalizeTime(toTime.groupValues[1], toTime.groupValues[2], toTime.groupValues[3])
        val all = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)""", RegexOption.IGNORE_CASE).findAll(q).toList()
        if (all.size >= 2) return normalizeTime(all[1].groupValues[1], all[1].groupValues[2], all[1].groupValues[3])
        return null
    }

    private fun normalizeTime(hour: String, min: String, ampm: String): String {
        var h = hour.toIntOrNull() ?: return "00:00"
        val m = min.toIntOrNull() ?: 0
        val ap = ampm.lowercase()
        if (ap == "pm" && h < 12) h += 12
        if (ap == "am" && h == 12) h = 0
        if (ap.isEmpty() && h in 1..6) h += 12
        return "%02d:%02d".format(h, m)
    }

    fun extractRoom(q: String): String? {
        val r = Regex("""(?:room|hall|lab|audi|block|building)\s*([A-Za-z0-9\-]+)""", RegexOption.IGNORE_CASE).find(q)
        return r?.groupValues?.getOrNull(1)?.trim()
    }

    fun extractDayHint(q: String): String? = when {
        q.contains("monday")    -> "monday"
        q.contains("tuesday")   -> "tuesday"
        q.contains("wednesday") -> "wednesday"
        q.contains("thursday")  -> "thursday"
        q.contains("friday")    -> "friday"
        q.contains("saturday")  -> "saturday"
        q.contains("sunday")    -> "sunday"
        q.contains("today")     -> today.dayOfWeek.name.lowercase()
        q.contains("tomorrow")  -> today.plusDays(1).dayOfWeek.name.lowercase()
        else -> null
    }

    private fun extractSpecificDateIntent(q: String): String? {
        val days = listOf("monday","tuesday","wednesday","thursday","friday","saturday","sunday")
        val weekday = days.firstOrNull { q.contains("this $it") || q.contains("next $it") || q.contains("on $it") }
        if (weekday != null) return nextOrThisWeekday(weekday, q.contains("next"))
        if (q.contains("tomorrow")) return today.plusDays(1).format(iso)
        if (q.contains("yesterday")) return today.minusDays(1).format(iso)
        val weekMatch = Regex("""(?:schedule for|classes on|class on)\s+(\w+)""").find(q)
        if (weekMatch != null) {
            val day = weekMatch.groupValues[1]
            val idx = days.indexOf(day)
            if (idx >= 0) return nextOrThisWeekday(day, false)
        }
        return null
    }

    private fun nextOrThisWeekday(day: String, forceNext: Boolean): String {
        val days = listOf("monday","tuesday","wednesday","thursday","friday","saturday","sunday")
        val target = days.indexOf(day) + 1  // 1-based
        var d = if (forceNext) today.plusDays(1) else today
        var count = 0
        while (d.dayOfWeek.value != target && count < 8) { d = d.plusDays(1); count++ }
        return d.format(iso)
    }

    // ── Course / task / exam helpers ──────────────────────────────────────────

    fun extractCourseHint(text: String): String? {
        val stopWords = setOf("today","tomorrow","yesterday","class","exam","task","assignment",
            "homework","add","create","new","schedule","for","of","in","the","a","an",
            "monday","tuesday","wednesday","thursday","friday","saturday","sunday",
            "am","pm","from","to","till","until","at","room","hall","lab")
        val patterns = listOf(
            Regex("""(?:course|subject)\s+([A-Za-z][A-Za-z0-9 ]{1,25})""", RegexOption.IGNORE_CASE),
            Regex("""([A-Za-z]{2,6}\s*\d{2,4})"""),  // CS305, MAD101, CS 305
            Regex("""(?:for|of|in)\s+([A-Za-z][A-Za-z0-9 ]{1,30}?)(?:\s+(?:today|tomorrow|class|exam|on|at|from|to)|\s*$)""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val hit = p.find(text)?.groupValues?.getOrNull(1)?.trim() ?: continue
            val cleaned = hit.split(" ").filter { it.lowercase() !in stopWords }.joinToString(" ").trim()
            if (cleaned.length >= 2) return cleaned
        }
        return null
    }

    private fun extractNewCourseName(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new)\s+(course|subject)\s*"""), "")
            .replace(Regex("""(?i)\s*(with|prof|professor|room|hall|credits?|\d\s*credits?).*$"""), "")
            .trim()
            .ifBlank { "New Course" }
    }

    private fun extractCourseCode(text: String): String? {
        return Regex("""\b([A-Za-z]{2,4}\s*\d{2,4})\b""").find(text)?.groupValues?.getOrNull(1)
    }

    private fun extractProfessorName(text: String): String? {
        return Regex("""(?:prof|professor|instructor|dr|doctor)\.?\s+([A-Za-z ]{2,30})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractCredits(q: String): Int {
        val m = Regex("""(\d)\s*credits?""", RegexOption.IGNORE_CASE).find(q)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 3
    }

    fun extractDateHint(q: String): String? = when {
        q.contains("today")     -> today.format(iso)
        q.contains("tomorrow")  -> today.plusDays(1).format(iso)
        q.contains("yesterday") -> today.minusDays(1).format(iso)
        q.contains("next monday")    -> nextWeekday(1)
        q.contains("next tuesday")   -> nextWeekday(2)
        q.contains("next wednesday") -> nextWeekday(3)
        q.contains("next thursday")  -> nextWeekday(4)
        q.contains("next friday")    -> nextWeekday(5)
        q.contains("next saturday")  -> nextWeekday(6)
        q.contains("next sunday")    -> nextWeekday(7)
        else -> {
            Regex("""(\d{4}[-/]\d{1,2}[-/]\d{1,2})""").find(q)?.value ?:
            Regex("""(\d{1,2})[/\-](\d{1,2})""").find(q)?.let { m ->
                val (a, b) = m.destructured
                runCatching { LocalDate.of(today.year, a.toInt(), b.toInt()).format(iso) }.getOrNull()
            }
        }
    }

    private fun extractTaskTitle(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new|remind me to?|remember to?|make a?|put)\s+(a\s+)?(task|assignment|homework|todo|work|to-do)?\s*"""), "")
            .replace(Regex("""(?i)\s*(for|in|by|due|priority|high|medium|low|today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b.*$"""), "")
            .trim()
            .ifBlank { text.trim().take(80) }
    }

    private fun extractExamTitle(text: String): String {
        return text
            .replace(Regex("""(?i)^(add|create|new|schedule)\s+(an?\s+)?(exam|test|quiz|midterm|viva)?\s*"""), "")
            .replace(Regex("""(?i)\s*(for|in|on|at|today|tomorrow)\b.*$"""), "")
            .trim()
            .ifBlank { "Exam" }
    }

    private fun extractExamType(q: String): String = when {
        q.contains("midterm") -> "Midterm"
        q.contains("quiz") -> "Quiz"
        q.contains("final") -> "Final"
        q.contains("viva") -> "Viva"
        q.contains("lab") -> "Lab Exam"
        else -> "Midterm"
    }

    private fun extractHolidayReason(text: String): String? {
        return Regex("""(?:for|because of|due to|called|named)\s+(.{3,})""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""(?i)\s*(today|tomorrow|on \d).*$"""), "")
            ?.trim()
    }

    private fun extractPriority(q: String): String? = when {
        q.containsAny("high priority", "urgent", "important", "asap", "critical") -> "high"
        q.containsAny("low priority", "not urgent", "whenever") -> "low"
        else -> "medium"
    }

    private fun nextWeekday(dayOfWeek: Int): String {
        var d = today.plusDays(1)
        while (d.dayOfWeek.value != dayOfWeek) d = d.plusDays(1)
        return d.format(iso)
    }

    private fun String.containsAny(vararg tokens: String) = tokens.any { this.contains(it) }

    private val GREETING = listOf("hi", "hello", "hey", "hii", "hiii", "howdy", "yo", "sup",
        "good morning", "good afternoon", "good evening", "what's up", "whats up", "namaste")

    private val HELP = listOf("help", "what can you do", "commands", "capabilities",
        "how do you work", "what do you know", "instructions", "guide", "what can i ask",
        "list commands", "features")

    fun extractCourseForDeleteOrMove(text: String): String? {
        extractCourseCode(text)?.let { return it }

        var cleaned = text.trim()
            .replace(Regex("""(?i)\b(delete|remove|cancel|drop|reschedule|move|shift|undo|revert|swap|exchange|switch)\b"""), " ")
            .replace(Regex("""(?i)\b(only|just|all|every|upcoming|future|completely|scheduled)\b"""), " ")
            .replace(Regex("""(?i)\b(classes|class|lectures|lecture|sessions|session|lab|labs|tutorials?)\b"""), " ")
            .replace(Regex("""(?i)\b(after|before|from|to|till|until|at|on|in|room|hall)\b"""), " ")
            .replace(Regex("""(?i)\b(today's|todays|today|tomorrow's|tomorrows|tomorrow|yesterday's|yesterdays|yesterday)\b"""), " ")
            .replace(Regex("""(?i)\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b"""), " ")
            .replace(Regex("""(?i)\b(am|pm)\b"""), " ")
            .replace(Regex("""(?i)\b(of|for|the|a|an|my|our|please)\b"""), " ")
            .replace(Regex("""\d{1,2}(?::\d{2})?"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return cleaned.ifBlank { null }
    }

    fun isOffTopic(text: String): Boolean {
        val q = text.trim().lowercase()

        // 1. If it contains ANY academic, schedule, timetable, or ClassFlow keywords -> NOT off-topic
        if (ACADEMIC_APP_TOKENS.any { q.contains(it) }) return false

        // 2. Greetings and help are not off-topic
        if (GREETING.any { q.contains(it) } || HELP.any { q.contains(it) }) return false

        // 3. Obvious off-topic queries
        if (OFF_TOPIC_PATTERNS.any { q.contains(it) }) return true

        // 4. Common general knowledge / creative / coding prompts
        val generalKnowledgeRegex = Regex(
            """^(who (is|was|are|were|won|invented)|what is the (capital|weather|forecast|recipe|population|currency|meaning of)|how to (cook|bake|make pizza|fix a car|lose weight|code in|write python|play guitar)|tell me a joke|write a (poem|story|song|essay|letter|script))\b"""
        )
        if (generalKnowledgeRegex.containsMatchIn(q)) {
            return true
        }

        return false
    }

    fun isAppGuidance(text: String): Boolean {
        val q = text.trim().lowercase()
        val isHowTo = q.containsAny("how do i", "how to", "how can i", "where do i", "where is", "how does", "guide me", "how to change", "how to set", "how to use", "how to add")
        val hasFeature = q.containsAny("attendance", "target", "criteria", "bunk", "class", "course", "subject", "timetable", "schedule", "task", "assignment", "homework", "exam", "holiday", "settings", "theme", "undo", "revert")
        return isHowTo && hasFeature
    }

    private val ACADEMIC_APP_TOKENS = listOf(
        "class", "classes", "lecture", "lectures", "session", "sessions", "lab", "labs",
        "tutorial", "tutorials", "timetable", "schedule", "routine", "course", "courses",
        "subject", "subjects", "paper", "syllabus", "attendance", "attend", "attended",
        "present", "absent", "bunk", "bunkable", "skip", "skipping", "proxy", "task",
        "tasks", "assignment", "assignments", "homework", "todo", "to-do", "exam", "exams",
        "test", "tests", "midterm", "midterms", "quiz", "quizzes", "viva", "final", "finals",
        "practical", "practicals", "holiday", "holidays", "vacation", "break", "fest",
        "symposium", "college", "university", "institute", "campus", "school", "semester",
        "credits", "gpa", "cgpa", "professor", "prof", "teacher", "faculty", "sir", "room",
        "hall", "audi", "block", "building", "floor", "reschedule", "swap", "cancel",
        "free time", "free slot", "free window", "study plan", "study schedule", "revision",
        "due date", "deadline", "settings", "theme", "dark mode", "undo", "revert"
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
