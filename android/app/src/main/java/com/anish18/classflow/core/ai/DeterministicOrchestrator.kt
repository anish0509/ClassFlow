package com.anish18.classflow.core.ai

import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first, fully deterministic production-grade [AssistantOrchestrator].
 *
 * Processing pipeline:
 *   1. Parse user text → [UserIntent] via [IntentParser]
 *   2. Execute intent → [AssistantResponse] via [ActionExecutor]
 *
 * No network calls, no LLM API keys, no ML runtime required. Fast & 100% private.
 */
@Singleton
class DeterministicOrchestrator @Inject constructor(
    private val executor: ActionExecutor
) : AssistantOrchestrator {

    private var pendingAction: PendingAction? = null

    fun clearPendingAction() {
        pendingAction = null
    }

    override suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: android.graphics.Bitmap?,
        extraImages: List<android.graphics.Bitmap>,
        documentName: String?
    ): AssistantResponse {
        if (imageBitmap != null || extraImages.isNotEmpty()) {
            pendingAction = null
            val label = documentName ?: "timetable or syllabus image"
            val parsedSem = IntentParser.extractSemesterName(userText)
            val semNote = parsedSem?.let {
                "\n\nTip: Once Gemini is connected, retry with the image to create **$it** and import all sessions in one step."
            }.orEmpty()
            return AssistantResponse(
                text = "📄 Received **$label**! Vision scanning requires an active internet connection and valid Gemini API key.$semNote",
                card = ActionCard.ErrorCard(
                    reason = "Connect internet & verify your Gemini key in Setup to scan images or PDFs.",
                    canRetry = true
                ),
                suggestions = listOf("Setup Gemini", "Today's schedule", "Daily briefing")
            )
        }

        // 1. Multi-turn slot filling if a pending action is waiting for user input
        val pending = pendingAction
        if (pending != null) {
            val maybeNewIntent = IntentParser.parse(userText)
            val isExplicitPivot = when (maybeNewIntent) {
                is UserIntent.Unknown, is UserIntent.Greeting -> false
                is UserIntent.QueryTodaySchedule,
                is UserIntent.QueryScheduleForDate,
                is UserIntent.QueryAttendance,
                is UserIntent.QueryUpcomingTasks,
                is UserIntent.QueryUpcomingExams,
                is UserIntent.QueryStats,
                is UserIntent.QueryDailyBriefing,
                is UserIntent.QueryWeeklyWorkload,
                is UserIntent.QueryExamReadiness,
                is UserIntent.Help,
                is UserIntent.RevertAction -> true
                else -> false
            }
            if (isExplicitPivot) {
                pendingAction = null
                return executeIntent(maybeNewIntent)
            }
            return handlePendingAction(pending, userText)
        }

        val intent = IntentParser.parse(userText)
        return executeIntent(intent)
    }

    private suspend fun handlePendingAction(
        pending: PendingAction,
        userText: String
    ): AssistantResponse {
        val q = userText.trim().lowercase()

        // Check cancellation
        if (q in listOf("cancel", "stop", "abort", "no", "never mind", "nevermind", "exit")) {
            pendingAction = null
            return AssistantResponse(
                text = "Scheduling cancelled. What would you like to do next?",
                suggestions = listOf("Today's schedule", "Show attendance", "Upcoming tasks")
            )
        }

        when (pending) {
            is PendingAction.AddClassPending -> {
                when (pending.step) {
                    PendingAction.PendingStep.ASK_REPEAT_MODE -> {
                        val isOnce = q.containsAny("once", "one time", "only once", "one-off", "single", "just this", "only this")
                        val isWeekly = q.containsAny("weekly", "week", "every", "repeat", "regular", "recurring")
                        if (!isOnce && !isWeekly) {
                            return AssistantResponse(
                                text = "Please choose **Repeats weekly** or **Only once** (or say **Cancel**).",
                                suggestions = listOf("Repeats weekly", "Only once", "Cancel")
                            )
                        }
                        val chosenRepeat = if (isOnce) "once" else "weekly"

                        if (pending.roomHint.isNullOrBlank() && (pending.defaultRoom.isNullOrBlank() || pending.defaultRoom.equals("TBA", ignoreCase = true))) {
                            // Room not yet provided, proceed to ask room!
                            pendingAction = pending.copy(
                                repeatMode = chosenRepeat,
                                step = PendingAction.PendingStep.ASK_ROOM
                            )
                            val suggestions = mutableListOf<String>()
                            val otherRooms = executor.getKnownRooms().take(2)
                            otherRooms.forEach { suggestions.add("Room $it") }
                            suggestions.add("Skip room")
                            suggestions.add("Cancel")

                            return AssistantResponse(
                                text = "Got it! Set to **${if (chosenRepeat == "once") "one-time class" else "repeats weekly"}**.\n\nWhich room or location will this class be in?",
                                suggestions = suggestions
                            )
                        } else {
                            // Room already known, commit!
                            val card = executor.commitPendingClassSession(
                                pending.copy(repeatMode = chosenRepeat),
                                pending.roomHint ?: pending.defaultRoom
                            )
                            pendingAction = null
                            val roomLabel = if (!pending.roomHint.isNullOrBlank()) " in room ${pending.roomHint}" else ""
                            val repeatLabel = if (chosenRepeat == "once") "one-time" else "weekly"
                            return AssistantResponse(
                                text = "Added **${pending.courseName}**$roomLabel ($repeatLabel) directly to your schedule!",
                                card = card,
                                suggestions = listOf("What's today?", "Schedule for tomorrow", "Show attendance")
                            )
                        }
                    }

                    PendingAction.PendingStep.ASK_ROOM -> {
                        val isSkip = q in listOf("skip", "skip room", "no room", "none", "without room", "tba") ||
                                q.contains("skip") || q.contains("no room")

                        val chosenRoom = if (isSkip) {
                            null
                        } else {
                            userText.trim()
                                .replace(Regex("""(?i)^(room|in room|in|at|hall|lab)\s*"""), "")
                                .trim()
                                .ifBlank { userText.trim() }
                        }

                        val card = executor.commitPendingClassSession(pending, chosenRoom)
                        pendingAction = null

                        val roomLabel = if (!chosenRoom.isNullOrBlank()) " in room $chosenRoom" else ""
                        val repeatLabel = if (pending.repeatMode == "once") "one-time" else "weekly"
                        return AssistantResponse(
                            text = "Added **${pending.courseName}**$roomLabel ($repeatLabel) directly to your schedule!",
                            card = card,
                            suggestions = listOf("What's today?", "Schedule for tomorrow", "Show attendance")
                        )
                    }
                }
            }
        }
    }

    internal suspend fun executeIntent(intent: UserIntent): AssistantResponse = when (intent) {

        // ── Greetings & Meta ──────────────────────────────────────────────────
        is UserIntent.Greeting -> AssistantResponse(
            text = greetingReply(),
            suggestions = listOf("What's today?", "My attendance", "Upcoming tasks", "Stats overview")
        )

        is UserIntent.Help -> AssistantResponse(
            text = """
                |Here is everything I can do for you:
                |
                |📅 **Schedule & Classes**
                |• "What's today?" / "Show my schedule"
                |• "Schedule for tomorrow" / "Classes on Wednesday"
                |• "When is my next class?"
                |• "When am I free today?"
                |
                |➕ **Add & Schedule (Full AI execution)**
                |• "Add class today of CS 305 from 6 am to 7 am"
                |• "Add class for Physics on Monday 9 to 10 in Hall 2"
                |• "Add course Machine Learning with 4 credits"
                |• "Add exam Midterm for CS 305 on 2026-10-25 at 10 am"
                |• "Add task submit report for Math due tomorrow"
                |• "Mark task submit report done"
                |
                |🗑️ **Modify & Revert Schedule**
                |• "Delete only today AI class"
                |• "Delete all classes of AI after today"
                |• "Move today's AI class to 3 PM"
                |• "Revert back" / "Undo"
                |
                |📊 **Attendance & Smart Audits**
                |• "Daily briefing" / "Analyze my week"
                |• "Exam readiness" / "Syllabus status for AI"
                |• "Show attendance" / "Can I bunk?" / "What if I skip Friday?"
                |• "Mark present for CS 305 today" / "Add holiday tomorrow for Diwali"
            """.trimMargin(),
            suggestions = listOf("Daily briefing", "Today's schedule", "Exam readiness", "Analyze my week")
        )

        // ── Query: Today's Schedule ────────────────────────────────────────────
        is UserIntent.QueryTodaySchedule -> {
            val card = executor.getTodaySchedule()
            val todayStr = LocalDate.now().dayOfWeek.name.lowercase()
                .replaceFirstChar { it.uppercase() }
            val text = when {
                card.holidayReason != null -> "🌴 Today ($todayStr) is marked as an Academic Holiday (**${card.holidayReason}**). Classes are muted with zero attendance impact!"
                card.entries.isEmpty() -> "You have no classes today ($todayStr). Enjoy your free day! 🎉"
                else -> "Here's your schedule for today ($todayStr) — ${card.entries.size} class${if (card.entries.size > 1) "es" else ""}:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Daily briefing", "When am I free today?", "Pending tasks")
            )
        }

        // ── Query: Schedule for Specific Date ──────────────────────────────────
        is UserIntent.QueryScheduleForDate -> {
            val card = executor.getScheduleForDate(intent.dateStr)
            val text = when {
                card.holidayReason != null -> "🌴 ${card.dateLabel} is an Academic Holiday (**${card.holidayReason}**). No classes held."
                card.entries.isEmpty() -> "No classes scheduled for ${card.dateLabel}."
                else -> "Here is the timetable for ${card.dateLabel} (${card.entries.size} class${if (card.entries.size > 1) "es" else ""}):"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Upcoming exams", "Analyze my week")
            )
        }

        // ── Query: Next Class ─────────────────────────────────────────────────
        is UserIntent.QueryNextClass -> {
            val card = executor.getNextClass()
            val text = if (card.entries.isEmpty()) {
                "No more classes left for today. You're done! 🎉"
            } else {
                val e = card.entries.first()
                "Your next class is **${e.courseName}** at ${e.startTime}${if (!e.room.isNullOrBlank()) " in room ${e.room}" else ""}."
            }
            AssistantResponse(
                text = text,
                card = if (card.entries.isNotEmpty()) card else null,
                suggestions = listOf("Today's schedule", "When am I free?", "Show attendance")
            )
        }

        // ── Query: Free Time ──────────────────────────────────────────────────
        is UserIntent.QueryFreeTime -> {
            val card = executor.getFreeTimeToday()
            val text = if (card.windows.isEmpty()) {
                "Your day is completely packed back-to-back! No free slots found."
            } else {
                "You have **${card.totalFreeMinutes} minutes** of free time today across ${card.windows.size} slot${if (card.windows.size > 1) "s" else ""}:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Pending tasks", "Next class")
            )
        }

        // ── Query: Attendance ─────────────────────────────────────────────────
        is UserIntent.QueryAttendance -> {
            val card = executor.getAttendanceSummary(intent.courseFilter)
            val text = when {
                card.rows.isEmpty() -> "No courses found. Add a course first!"
                intent.courseFilter != null && card.rows.isEmpty() ->
                    "No course matching \"${intent.courseFilter}\" found."
                else -> "Here is your attendance breakdown:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Low attendance", "Stats overview", "Today's schedule")
            )
        }

        // ── Query: Low Attendance ─────────────────────────────────────────────
        is UserIntent.QueryLowAttendance -> {
            val card = executor.getLowAttendance()
            val text = if (card.rows.isEmpty()) {
                "Great news! 🎉 None of your courses are below their attendance threshold. All looking healthy!"
            } else {
                "⚠️ You have **${card.rows.size} course${if (card.rows.size > 1) "s" else ""}** currently below requirement:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Full attendance", "Today's schedule", "Stats")
            )
        }

        // ── Query: Stats Dashboard ────────────────────────────────────────────
        is UserIntent.QueryStats -> {
            val card = executor.getStats()
            val text = "Here is your academic overview:"
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Show attendance", "Today's schedule", "Pending tasks")
            )
        }

        // ── Query: Study Plan ─────────────────────────────────────────────────
        is UserIntent.StudyPlan -> {
            val courses = executor.getActiveCourses()
            val matchedCourse = if (!intent.subject.isNullOrBlank()) {
                val q = intent.subject.lowercase().trim()
                courses.firstOrNull { c ->
                    c.shortName.equals(q, ignoreCase = true) ||
                    c.name.contains(q, ignoreCase = true) ||
                    q.contains(c.shortName.lowercase()) ||
                    q.contains(c.name.lowercase()) ||
                    (q.contains("ai") && (c.name.contains("intelligence", ignoreCase = true) || c.shortName.contains("ai", ignoreCase = true)))
                }
            } else null

            val generatedPlan = if (matchedCourse != null) {
                executor.generateRevisionPlanIfTopicsExist(matchedCourse)
            } else {
                null
            }

            if (generatedPlan != null && matchedCourse != null) {
                AssistantResponse(
                    text = "Generated a revision schedule for **${matchedCourse.name}** into your free timetable gaps:",
                    card = generatedPlan,
                    suggestions = listOf("Pending tasks", "Today's schedule", "Upcoming exams")
                )
            } else {
                val freeTime = executor.getFreeTimeToday()
                val freeSlotsText = if (freeTime.windows.isNotEmpty()) {
                    freeTime.windows.joinToString(", ") { "${it.startTime}–${it.endTime}" }
                } else "Evening study block after classes"

                val courseTitle = if (matchedCourse != null) "for **${matchedCourse.name}** (${matchedCourse.shortName})"
                    else if (!intent.subject.isNullOrBlank()) "for **${intent.subject}**"
                    else "for your coursework"

                val text = """
                    |📚 **Study Plan & Recommended Focus $courseTitle**
                    |
                    |• **Available Free Slots Today**: $freeSlotsText
                    |• **Method**: 50 min Deep Focus + 10 min Active Recall
                    |• **Focus Goals**: Review latest lecture notes, summarize key formulas, and solve practice problems.
                    |
                    |⚡ *Connect Google Gemini in the top header to unlock dynamic AI syllabus generation, multi-week study schedules, and exam preparation.*
                """.trimMargin()

                val readiness = executor.getExamReadiness(matchedCourse?.name)
                AssistantResponse(
                    text = text,
                    card = if (readiness.items.isNotEmpty()) readiness else null,
                    suggestions = listOf("Exam readiness", "Today's schedule", "Upcoming tasks", "When am I free?")
                )
            }
        }

        // ── Query: Daily Briefing ─────────────────────────────────────────────
        is UserIntent.QueryDailyBriefing -> {
            val (summaryText, card) = executor.getDailyBriefing()
            AssistantResponse(
                text = summaryText,
                card = card,
                suggestions = listOf("Today's schedule", "Exam readiness", "Analyze my week")
            )
        }

        // ── Query: Exam Readiness & Syllabus Coverage ─────────────────────────
        is UserIntent.QueryExamReadiness -> {
            val card = executor.getExamReadiness(intent.courseHint)
            AssistantResponse(
                text = card.summary,
                card = card,
                suggestions = listOf("Pending tasks", "When am I free?", "Today's schedule")
            )
        }

        // ── Query: Weekly Workload & Clashes ──────────────────────────────────
        is UserIntent.QueryWeeklyWorkload -> {
            val card = executor.getWeeklyWorkload()
            val text = buildString {
                append("Weekly schedule load: **${"%.1f".format(card.totalHours)} hrs**")
                card.peakDay?.let { append(" · Peak: **$it**") }
                if (card.clashes.isNotEmpty()) {
                    append("\n⚠️ Detected **${card.clashes.size} overlapping clash(es)**.")
                } else {
                    append(" · ✅ Zero overlapping classes.")
                }
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Daily briefing", "Today's schedule", "Exam readiness")
            )
        }

        // ── Query & Toggle: Syllabus Checklist ────────────────────────────────
        is UserIntent.QuerySyllabusStatus -> {
            val card = executor.getSyllabusStatus(intent.courseHint)
            val text = if (card.topics.isEmpty()) {
                "No syllabus topics added for **${card.courseName}** yet. Attach a syllabus PDF or photo anytime!"
            } else {
                "**${card.courseName} Syllabus:** ${card.completedCount}/${card.totalCount} topics completed. Tap any topic below to check it off!"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Exam readiness", "Pending tasks", "Today's schedule")
            )
        }

        is UserIntent.ToggleSyllabusTopic -> {
            val card = executor.toggleSyllabusTopic(intent.topicHint, intent.courseHint, intent.completed)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Exam readiness", "Show attendance", "Today's schedule")
            )
        }

        is UserIntent.QuerySemesters -> {
            val sems = executor.getAllSemesters()
            val text = if (sems.isEmpty()) {
                "No semesters set up yet. Try **\"create new sem 7\"**!"
            } else {
                val lines = sems.joinToString("\n") { s ->
                    "• **${s.name}** (${s.startDate} → ${s.endDate})${if (s.isActive) " — **Active**" else ""}"
                }
                "**Your Semesters:**\n$lines"
            }
            AssistantResponse(
                text = text,
                suggestions = listOf("Today's schedule", "Show courses", "Create new semester")
            )
        }

        is UserIntent.CreateSemester -> {
            val card = executor.createSemester(intent.name, intent.startDateHint, intent.endDateHint, intent.makeActive)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Show semesters", "Today's schedule", "Revert back")
            )
        }

        is UserIntent.SwitchSemester -> {
            val card = executor.switchSemester(intent.nameHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Today's schedule", "Show courses", "Revert back")
            )
        }

        is UserIntent.QueryHolidays -> {
            val card = executor.getHolidays()
            val text = if (card.holidays.isEmpty()) {
                "No academic holidays added yet."
            } else {
                "You have **${card.holidays.size} holiday(s)** on your calendar:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Analyze my week")
            )
        }

        is UserIntent.UpdateCourseSettings -> {
            val card = executor.updateCourseSettings(intent.courseHint, intent.minAttendanceGoal, intent.roomHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Show attendance", "Revert back", "Today's schedule")
            )
        }

        is UserIntent.RemoveHoliday -> {
            val card = executor.removeHoliday(intent.dateHint, intent.reasonHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Show holidays", "Revert back", "Today's schedule")
            )
        }

        is UserIntent.DeleteTask -> {
            val card = executor.deleteTask(intent.titleHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Pending tasks", "Revert back", "Today's schedule")
            )
        }

        is UserIntent.CompleteExam -> {
            val card = executor.markExamDone(intent.titleHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Upcoming exams", "Exam readiness", "Revert back")
            )
        }

        is UserIntent.DeleteExam -> {
            val card = executor.deleteExam(intent.titleHint)
            AssistantResponse(
                text = card.detail,
                card = card,
                suggestions = listOf("Upcoming exams", "Revert back", "Today's schedule")
            )
        }

        is UserIntent.SaveSyllabusText -> {
            val courses = executor.getActiveCourses()
            val courseName = intent.courseHint ?: courses.firstOrNull()?.name.orEmpty()
            val card = executor.saveSyllabusTopics(courseName, intent.rawTopicsText)
            AssistantResponse(
                text = "${card.action}: ${card.detail}",
                card = card,
                suggestions = listOf("Exam readiness", "Syllabus status", "Today's schedule")
            )
        }

        // ── Query: Upcoming Tasks ─────────────────────────────────────────────
        is UserIntent.QueryUpcomingTasks -> {
            val card = executor.getUpcomingTasks(intent.limit)
            val text = if (card.tasks.isEmpty()) {
                "You have no pending tasks. You're completely caught up! ✅"
            } else {
                "You have ${card.tasks.size} pending task${if (card.tasks.size > 1) "s" else ""}:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Upcoming exams", "Add task")
            )
        }

        // ── Query: Upcoming Exams ─────────────────────────────────────────────
        is UserIntent.QueryUpcomingExams -> {
            val card = executor.getUpcomingExams(intent.limit)
            val text = if (card.exams.isEmpty()) {
                "No upcoming exams scheduled. 🎉"
            } else {
                "You have ${card.exams.size} upcoming exam${if (card.exams.size > 1) "s" else ""}:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Pending tasks", "Stats")
            )
        }

        // ── Query: Course Summary ─────────────────────────────────────────────
        is UserIntent.QueryCourseSummary -> {
            val card = executor.getCourseSummary()
            val text = if (card.rows.isEmpty()) {
                "No courses found in active semester."
            } else {
                "You are currently enrolled in **${card.rows.size} course${if (card.rows.size > 1) "s" else ""}**:"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Today's schedule", "Show attendance", "Stats")
            )
        }

        // ── Mutation: Add Class ───────────────────────────────────────────────
        is UserIntent.AddClass -> {
            val courses = executor.getActiveCourses()
            val match = if (!intent.courseHint.isNullOrBlank()) {
                executor.matchCourse(courses, intent.courseHint)
            } else {
                SemanticCourseMatcher.MatchResult.None
            }

            when (match) {
                is SemanticCourseMatcher.MatchResult.ConfidentMatch -> {
                    val course = match.course
                    val dayOfWeek = (intent.dayHint ?: LocalDate.now().dayOfWeek.name.lowercase())
                        .replaceFirstChar { it.uppercase() }
                    val start = intent.startTime ?: "09:00"
                    val end = intent.endTime ?: run {
                        val parts = start.split(":")
                        val h = (parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1
                        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        "%02d:%02d".format(h % 24, m)
                    }

                    // If repeat mode was not specified, ask whether it repeats weekly or is one-time!
                    if (intent.repeatMode == null) {
                        pendingAction = PendingAction.AddClassPending(
                            courseId = course.id,
                            courseName = course.name,
                            courseCode = course.shortName,
                            dayOfWeek = dayOfWeek,
                            startTime = start,
                            endTime = end,
                            defaultRoom = course.room.takeIf { !it.isNullOrBlank() && !it.equals("TBA", ignoreCase = true) },
                            repeatMode = null,
                            roomHint = intent.roomHint,
                            step = PendingAction.PendingStep.ASK_REPEAT_MODE
                        )

                        val profInfo = if (course.professor.isNotBlank() && course.professor != "TBA") {
                            " (Prof. ${course.professor})"
                        } else ""

                        AssistantResponse(
                            text = "I matched **${intent.courseHint}** to **${course.name} (${course.shortName})**$profInfo for **$dayOfWeek from $start to $end**.\n\nWould you like this class to repeat **every week**, or is it **only once** (one-time) for this day?",
                            suggestions = listOf("Repeats weekly", "Only once", "Cancel")
                        )
                    } else if (intent.roomHint.isNullOrBlank() && (course.room.isNullOrBlank() || course.room.equals("TBA", ignoreCase = true))) {
                        pendingAction = PendingAction.AddClassPending(
                            courseId = course.id,
                            courseName = course.name,
                            courseCode = course.shortName,
                            dayOfWeek = dayOfWeek,
                            startTime = start,
                            endTime = end,
                            defaultRoom = course.room.takeIf { !it.isNullOrBlank() && !it.equals("TBA", ignoreCase = true) },
                            repeatMode = intent.repeatMode,
                            roomHint = null,
                            step = PendingAction.PendingStep.ASK_ROOM
                        )

                        val suggestions = mutableListOf<String>()
                        if (!course.room.isNullOrBlank() && !course.room.equals("TBA", ignoreCase = true)) {
                            suggestions.add("Room ${course.room}")
                        }
                        val otherRooms = executor.getKnownRooms().filter { it != course.room }.take(2)
                        otherRooms.forEach { suggestions.add("Room $it") }
                        suggestions.add("Skip room")
                        suggestions.add("Cancel")

                        val profInfo = if (course.professor.isNotBlank() && course.professor != "TBA") {
                            " (Prof. ${course.professor})"
                        } else ""

                        AssistantResponse(
                            text = "I matched **${intent.courseHint}** to **${course.name} (${course.shortName})**$profInfo for **$dayOfWeek from $start to $end** (${if (intent.repeatMode == "once") "one-time" else "weekly"}).\n\nWhich room or location will this class be in?",
                            suggestions = suggestions
                        )
                    } else {
                        // User already provided repeatMode and room!
                        val card = executor.addClass(
                            courseHint = course.name,
                            dayHint = intent.dayHint,
                            startTime = intent.startTime,
                            endTime = intent.endTime,
                            roomHint = intent.roomHint,
                            repeatMode = intent.repeatMode
                        )
                        AssistantResponse(
                            text = "Class added directly to your schedule!",
                            card = card,
                            suggestions = listOf("What's today?", "Schedule for tomorrow", "Show attendance")
                        )
                    }
                }

                is SemanticCourseMatcher.MatchResult.Ambiguous -> {
                    val candidateNames = match.candidates.map { "${it.name} (${it.shortName})" }
                    AssistantResponse(
                        text = "I found multiple courses matching \"${intent.courseHint}\". Which course did you mean?",
                        suggestions = candidateNames + listOf("Cancel")
                    )
                }

                SemanticCourseMatcher.MatchResult.None -> {
                    if (intent.courseHint.isNullOrBlank()) {
                        val courseSuggestions = courses.map { "${it.name} (${it.shortName})" }.take(4)
                        AssistantResponse(
                            text = "Which course would you like to schedule a class for?",
                            suggestions = courseSuggestions + listOf("Cancel")
                        )
                    } else {
                        val dayOfWeek = (intent.dayHint ?: LocalDate.now().dayOfWeek.name.lowercase())
                            .replaceFirstChar { it.uppercase() }
                        val start = intent.startTime ?: "09:00"
                        val end = intent.endTime ?: run {
                            val parts = start.split(":")
                            val h = (parts.getOrNull(0)?.toIntOrNull() ?: 9) + 1
                            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                            "%02d:%02d".format(h % 24, m)
                        }

                        val course = executor.getOrCreateCourse(intent.courseHint, intent.roomHint)
                        if (course != null && intent.repeatMode == null) {
                            pendingAction = PendingAction.AddClassPending(
                                courseId = course.id,
                                courseName = course.name,
                                courseCode = course.shortName,
                                dayOfWeek = dayOfWeek,
                                startTime = start,
                                endTime = end,
                                defaultRoom = course.room.takeIf { !it.isNullOrBlank() && !it.equals("TBA", ignoreCase = true) },
                                repeatMode = null,
                                roomHint = intent.roomHint,
                                step = PendingAction.PendingStep.ASK_REPEAT_MODE
                            )
                            AssistantResponse(
                                text = "Created course **${course.name}** for **$dayOfWeek from $start to $end**.\n\nWould you like this class to repeat **every week**, or is it **only once** for this day?",
                                suggestions = listOf("Repeats weekly", "Only once", "Cancel")
                            )
                        } else {
                            val card = executor.addClass(
                                courseHint = intent.courseHint,
                                dayHint = intent.dayHint,
                                startTime = intent.startTime,
                                endTime = intent.endTime,
                                roomHint = intent.roomHint,
                                repeatMode = intent.repeatMode ?: "weekly"
                            )
                            AssistantResponse(
                                text = "Created course \"${intent.courseHint}\" and scheduled class!",
                                card = card,
                                suggestions = listOf("What's today?", "Schedule for tomorrow", "Show courses")
                            )
                        }
                    }
                }
            }
        }

        // ── Mutation: Delete / Cancel Class ───────────────────────────────────
        is UserIntent.DeleteClass -> {
            val card = executor.deleteClasses(
                courseHint = intent.courseHint,
                scope = intent.scope,
                dateHint = intent.dateHint
            )
            val text = when (intent.scope) {
                "today" -> "Removed today's session. Other weeks remain scheduled. Say **'revert back'** anytime to undo! 🔄"
                "after_today", "future" -> "Deleted upcoming classes from your timetable. Say **'revert back'** anytime to undo! 🔄"
                else -> "Deleted scheduled classes. Say **'revert back'** anytime to restore them. 🔄"
            }
            AssistantResponse(
                text = text,
                card = card,
                suggestions = listOf("Revert back", "Today's schedule", "Show attendance")
            )
        }

        // ── Mutation: Revert / Undo Last Action ───────────────────────────────
        is UserIntent.RevertAction -> {
            val card = executor.revertLastAction()
            AssistantResponse(
                text = "Reverted your last timetable modification! Schedule has been restored. 🔄",
                card = card,
                suggestions = listOf("Today's schedule", "Show attendance", "Stats overview")
            )
        }

        // ── Mutation: Reschedule / Move Class ─────────────────────────────────
        is UserIntent.RescheduleClass -> {
            val card = executor.rescheduleClass(
                courseHint = intent.courseHint,
                targetDateOrDay = intent.targetDateHint,
                newStartTime = intent.newStartTime,
                newEndTime = intent.newEndTime,
                newRoom = intent.newRoom,
                scope = intent.scope
            )
            AssistantResponse(
                text = "Rescheduled! Say **'revert back'** if you want to undo. 🔄",
                card = card,
                suggestions = listOf("Revert back", "Today's schedule", "When am I free?")
            )
        }

        // ── Mutation: Add Course ──────────────────────────────────────────────
        is UserIntent.AddCourse -> {
            val card = executor.addCourse(
                nameHint = intent.nameHint,
                shortNameHint = intent.shortNameHint,
                professorHint = intent.professorHint,
                roomHint = intent.roomHint,
                credits = intent.credits
            )
            AssistantResponse(
                text = "Course created successfully!",
                card = card,
                suggestions = listOf("Show courses", "Show attendance", "Add class")
            )
        }

        // ── Mutation: Add Exam ────────────────────────────────────────────────
        is UserIntent.AddExam -> {
            val card = executor.addExam(
                titleHint = intent.titleHint,
                courseHint = intent.courseHint,
                dateHint = intent.dateHint,
                timeHint = intent.timeHint,
                examType = intent.examType,
                location = intent.location
            )
            AssistantResponse(
                text = "Exam scheduled successfully!",
                card = card,
                suggestions = listOf("Upcoming exams", "Today's schedule", "Pending tasks")
            )
        }

        // ── Mutation: Add Task ────────────────────────────────────────────────
        is UserIntent.AddTask -> {
            val title = intent.title.ifBlank { "New Task" }
            val priority = intent.priority ?: "medium"
            val card = executor.addTask(title, intent.courseHint, intent.dueDateHint, priority)
            AssistantResponse(
                text = "Task added to your list!",
                card = card,
                suggestions = listOf("Pending tasks", "Today's schedule")
            )
        }

        // ── Mutation: Mark Task Done ──────────────────────────────────────────
        is UserIntent.MarkTaskDone -> {
            val card = executor.markTaskDone(intent.titleHint)
            AssistantResponse(
                text = "Updated!",
                card = card,
                suggestions = listOf("Pending tasks", "Today's schedule")
            )
        }

        // ── Mutation: Mark Attendance ─────────────────────────────────────────
        is UserIntent.MarkAttendance -> {
            val dateStr = intent.dateHint ?: LocalDate.now().toString()
            val status = when (intent.statusHint?.lowercase()) {
                "absent" -> "absent"
                "cancelled", "canceled" -> "cancelled"
                else -> "present"
            }
            val card = executor.markAttendance(intent.courseHint, status, dateStr)
            AssistantResponse(
                text = "Attendance updated!",
                card = card,
                suggestions = listOf("Show attendance", "Low attendance", "Today's schedule")
            )
        }

        // ── Mutation: Add Holiday ─────────────────────────────────────────────
        is UserIntent.AddHoliday -> {
            val dateStr = intent.dateHint ?: LocalDate.now().toString()
            val card = executor.addHoliday(dateStr, intent.reason)
            AssistantResponse(
                text = "Holiday marked on your academic calendar.",
                card = card,
                suggestions = listOf("Today's schedule", "Stats")
            )
        }

        // ── Advanced: What-If Attendance Simulation ───────────────────────────
        is UserIntent.SimulateAttendance -> {
            val card = executor.simulateAttendance(intent.courseHint, intent.scenarioHint)
            AssistantResponse(
                text = card.recommendation,
                card = card,
                suggestions = listOf("Full attendance", "Today's schedule", "When am I free?")
            )
        }

        // ── Advanced: Sudden Class Cancellation ───────────────────────────────
        is UserIntent.ReportClassCancelled -> {
            val card = executor.reportClassCancelled(intent.courseHint, intent.reason)
            val taskNotice = if (!card.suggestedTaskTitle.isNullOrBlank()) "\n💡 Suggested study: **\"${card.suggestedTaskTitle}\"**." else ""
            AssistantResponse(
                text = "Marked **${card.courseName}** as cancelled for today! You have a **${card.durationMinutes}-minute free window** (${card.openedSlot}).$taskNotice",
                card = card,
                suggestions = listOf("Pending tasks", "Today's schedule", "When am I free?")
            )
        }

        // ── Advanced: Timetable Class Swapping ────────────────────────────────
        is UserIntent.SwapClasses -> {
            val card = executor.swapClasses(intent.course1Hint, intent.course2Hint, intent.day1Hint, intent.day2Hint)
            AssistantResponse(
                text = "Swapped **${card.course1}** (${card.slot1}) with **${card.course2}** (${card.slot2})! Timetable updated. Say **'revert back'** anytime to undo. 🔄",
                card = card,
                suggestions = listOf("Revert back", "Today's schedule", "Tomorrow's classes")
            )
        }

        // ── Advanced: Mass Holiday Range Declaration ──────────────────────────
        is UserIntent.DeclareHolidayRange -> {
            val card = executor.declareHolidayRange(intent.startDateHint, intent.endDateHint, intent.reason)
            AssistantResponse(
                text = "Declared **${card.reason}** for **${card.dateRange}** (${card.daysCount} days, ${card.mutedClassesCount} classes muted). Zero attendance penalties! 🌴",
                card = card,
                suggestions = listOf("Revert back", "Today's schedule", "Show attendance")
            )
        }

        // ── Meta: Off-Topic Guardrail ─────────────────────────────────────────
        is UserIntent.OffTopic -> {
            val suggestions = listOf("Today's schedule", "Show attendance", "Upcoming tasks", "Safe bunk check")
            AssistantResponse(
                text = "I am **Flow AI**, your personal academic copilot built exclusively for **ClassFlow**.\n\nI specialize in your classes, attendance, assignments, exams, and timetable. I don't answer general queries outside your academic schedule.",
                card = ActionCard.AppScopeCard(
                    allowedCategories = listOf(
                        "📅 Class Timetable & Schedule",
                        "📊 Attendance Tracking & Bunk Advisor",
                        "📝 Tasks, Deadlines & Assignments",
                        "🎯 Exam Schedules & Countdowns",
                        "💡 Free Time & Study Planning",
                        "⚙️ ClassFlow App Help & Guidance"
                    ),
                    suggestedPrompts = listOf(
                        "What classes do I have today?",
                        "Can I bunk any class safely?",
                        "Show pending assignments",
                        "When is my next exam?"
                    )
                ),
                suggestions = suggestions
            )
        }

        // ── Meta: App Guidance ───────────────────────────────────────────────
        is UserIntent.AppGuidance -> {
            val guidanceCard = executor.getAppGuidance(intent.topic)
            AssistantResponse(
                text = "Here's how to use **${guidanceCard.feature}** in ClassFlow:",
                card = guidanceCard,
                suggestions = listOf("Today's schedule", "Show attendance", "Help")
            )
        }

        // ── Fallback ──────────────────────────────────────────────────────────
        is UserIntent.Unknown -> AssistantResponse(
            text = "I didn't quite catch that. Try asking about your schedule, attendance, tasks, or ask me to add a class, course, or exam! Type **help** to see all features.",
            suggestions = listOf("Help", "What's today?", "Show attendance", "Stats")
        )
    }

    private fun greetingReply(): String {
        val hour = java.time.LocalTime.now().hour
        val greeting = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        return "$greeting! 👋 I'm **Flow AI**, your offline academic assistant. How can I help you today?"
    }

    private fun String.containsAny(vararg tokens: String) = tokens.any { this.contains(it) }
}
