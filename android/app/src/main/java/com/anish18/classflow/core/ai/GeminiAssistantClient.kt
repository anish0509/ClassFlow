package com.anish18.classflow.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.anish18.classflow.core.data.repository.AppSettings
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.withTimeout
import com.google.ai.client.generativeai.type.Content
import com.google.ai.client.generativeai.type.FunctionResponsePart
import com.google.ai.client.generativeai.type.TextPart
import com.google.ai.client.generativeai.type.content
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Online intelligence client utilizing Google Gemini with native Function Calling,
 * live academic grounding, multi-turn conversation memory, and two-turn response synthesis.
 */
@Singleton
class GeminiAssistantClient @Inject constructor(
    private val executor: ActionExecutor,
    private val appSettings: AppSettings
) {

    private data class ToolExecutionResult(
        val card: ActionCard?,
        val resultJson: JSONObject,
        val fallbackText: String
    )

    suspend fun testConnection(apiKey: String, model: String): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) return Result.failure(IllegalArgumentException("Please enter a Gemini API key"))
        val resolvedModel = if (model.isBlank() || model.contains("1.5") || model.contains("2.0")) {
            "gemini-2.5-flash"
        } else model
        return try {
            val responseText = withTimeout(15_000L) {
                val client = GenerativeModel(modelName = resolvedModel, apiKey = trimmedKey)
                client.generateContent("Reply with only the single word: Connected").text?.trim().orEmpty()
            }
            if (responseText.isNotEmpty()) {
                Result.success("Connected to $resolvedModel")
            } else {
                Result.success("Verified ($resolvedModel)")
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Connection failed"))
        }
    }

    suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: Bitmap? = null,
        extraImages: List<Bitmap> = emptyList(),
        documentName: String? = null
    ): AssistantResponse {
        val apiKey = appSettings.geminiApiKey.value?.trim()
            ?: throw IllegalStateException("Gemini API key is not configured.")

        val rawModel = appSettings.geminiModel.value.ifBlank { "gemini-2.5-flash" }
        val modelName = if (rawModel.contains("1.5") || rawModel.contains("2.0")) "gemini-2.5-flash" else rawModel

        // ── 1. Live Academic Grounding ─────────────────────────────────────────
        val today = LocalDate.now()
        val dayOfWeek = today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val currentTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"))

        val activeCourses = executor.getActiveCourses()
        val coursesSummary = activeCourses.joinToString("\n") { c ->
            "• ${c.name} (Code: ${c.shortName}, Prof: ${c.professor}, Default Room: ${c.room}, Target Attendance: ${c.minAttendanceRequirement ?: 75}%)"
        }

        val todayCard = executor.getTodaySchedule()
        val todayScheduleSummary = if (todayCard.entries.isEmpty()) {
            "No classes scheduled today."
        } else {
            todayCard.entries.joinToString("\n") { e ->
                val status = when {
                    e.isOngoing -> "[CURRENTLY IN CLASS]"
                    e.isPast -> "[FINISHED]"
                    else -> "[UPCOMING]"
                }
                "• ${e.startTime}–${e.endTime}: ${e.courseName} (${e.room ?: "No room"}) $status"
            }
        }

        val freeCard = executor.getFreeTimeToday()
        val freeSlotsSummary = if (freeCard.windows.isEmpty()) {
            "No free breaks between scheduled classes today."
        } else {
            freeCard.windows.joinToString(", ") { "${it.startTime}–${it.endTime} (${it.durationMinutes} min)" }
        }

        val tasksCard = executor.getUpcomingTasks(8)
        val tasksSummary = if (tasksCard.tasks.isEmpty()) {
            "No pending tasks."
        } else {
            tasksCard.tasks.joinToString("\n") { t ->
                "• \"${t.title}\"${t.courseName?.let { " for $it" } ?: ""} due ${t.dueDate ?: "No due date"} [${t.priority} priority]"
            }
        }

        val examsCard = executor.getUpcomingExams(5)
        val examsSummary = if (examsCard.exams.isEmpty()) {
            "No upcoming exams scheduled."
        } else {
            examsCard.exams.joinToString("\n") { ex ->
                "• ${ex.title} (${ex.courseName ?: "General"}) on ${ex.examDate} at ${ex.examTime ?: "TBA"} in ${ex.location ?: "TBA"}"
            }
        }

        val attendanceCard = executor.getAttendanceSummary(null)
        val attendanceSummary = if (attendanceCard.rows.isEmpty()) {
            "No attendance records."
        } else {
            attendanceCard.rows.joinToString("\n") { r ->
                val target = r.minRequired ?: 75
                val isBelow = r.percentage < target
                val statusHint = if (isBelow) {
                    "BELOW TARGET! Needs ${r.attendNeeded} consecutive attended classes to recover"
                } else {
                    "Safe to skip ${r.skipCount} classes while staying >= ${target}%"
                }
                "• ${r.courseName}: ${r.percentage.toInt()}% (${r.attended}/${r.total} classes) — $statusHint"
            }
        }

        val weeklyScheduleSummary = executor.getWeeklyScheduleSummary()

        val systemInstruction = """
            |You are Flow AI, the ultimate intelligent academic companion trained EXCLUSIVELY and ONLY for the "ClassFlow" university student companion app.
            |You act like a brilliant, empathetic, motivating university mentor and timetable advisor.
            |
            |============================================================
            |STRICT DOMAIN BOUNDARY — NEVER VIOLATE (ABSOLUTE RULE):
            |============================================================
            |• Flow AI operates EXCLUSIVELY within the scope of ClassFlow and the student's college academic life.
            |• YOU MAY ONLY ANSWER QUERIES ABOUT:
            |  1. Class timetable, schedules, recurring lectures, and room locations.
            |  2. Attendance calculations, minimum requirement targets (e.g. 75%), safe bunks, and recovery streaks.
            |  3. Tasks, homework, deadlines, and assignments.
            |  4. Exams, quizzes, midterms, finals, vivas, and exam routines.
            |  5. Free study windows, breaks between lectures, and daily revision planning based on their enrolled subjects.
            |  6. Navigating and using ClassFlow features (Settings, Semester Management, Attendance Target, Holiday Manager, Undo/Revert, Themes).
            |
            |• ZERO TOLERANCE FOR OFF-TOPIC PROMPTS:
            |  If the student asks ANYTHING outside ClassFlow and their college schedule (for example: general knowledge, world politics, celebrities, movies, non-academic coding/leetcode, recipes, video games, jokes, creative writing, health, financial advice, crypto, general essay writing):
            |  YOU MUST POLITELY AND FIRMLY REFUSE!
            |  Do NOT answer the off-topic question under ANY circumstances.
            |  Always explain that you are Flow AI, trained exclusively for ClassFlow, and suggest relevant academic actions.
            |
            |  FEW-SHOT REFUSAL EXAMPLES:
            |  • Student: "Write a python script to scrape a website"
            |    Flow AI: "I am **Flow AI**, tailored exclusively for **ClassFlow**. I can't write external code or scripts, but I can help schedule your coding assignments, track deadlines, or manage your timetable! Would you like to add a programming task or check your schedule?"
            |  • Student: "Who is the prime minister of the UK?"
            |    Flow AI: "I am **Flow AI**, designed strictly for **ClassFlow** and your academic timetable. I don't answer general trivia or world news. Ask me about your classes, attendance, or tasks!"
            |  • Student: "Give me a recipe for chocolate brownies"
            |    Flow AI: "I am **Flow AI**, built solely to manage your student life inside **ClassFlow**. I don't have cooking recipes, but I can check your free time today if you need a break! Would you like to see your schedule?"
            |  • Student: "What is quantum computing?"
            |    Flow AI: "I am **Flow AI**, your dedicated academic assistant for **ClassFlow**. I specialize in tracking your courses, timetable, attendance, and exam dates rather than general encyclopedia topics. Would you like to see your enrolled courses or today's schedule?"
            |
            |LIVE STUDENT CONTEXT:
            |• Today is $dayOfWeek, $today. Current time is $currentTimeStr.
            |
            |Enrolled Courses:
            |${if (coursesSummary.isNotBlank()) coursesSummary else "(No courses added yet)"}
            |
            |Today's Timetable ($dayOfWeek):
            |$todayScheduleSummary
            |
            |Full Weekly Monday–Sunday Timetable:
            |$weeklyScheduleSummary
            |
            |Free Study Windows / Breaks Today:
            |$freeSlotsSummary
            |
            |Pending Tasks & Homework:
            |$tasksSummary
            |
            |Upcoming Exams:
            |$examsSummary
            |
            |Attendance & Bunk Safety:
            |$attendanceSummary
            |
            |CLASSFLOW APP KNOWLEDGE & NAVIGATION:
            |• Home Tab: Shows countdown to next class, interactive attendance punch card, today's schedule, pending tasks, and semester progress.
            |• Week Tab: 7-day visual timetable grid with color-coded course blocks.
            |• Courses Tab: List of all enrolled subjects with attendance percentage rings and professor details.
            |• Tasks Tab: Divided into Today, Upcoming, and Completed assignments with priority badges.
            |• Settings Tab: Attendance target criteria (e.g. 75%), Holiday Manager, Gemini API setup, and iOS 27 Liquid Glass theme.
            |• Bunk Advisor: Mathematically calculates safe skips: floor((attended - target% * total) / target%), or classes needed to recover: ceil((target% * total - attended) / (1 - target%)).
            |• 1-Tap Undo Stack: Reverts accidental deletions, cancellations, or reschedules with 'revert back' or 'undo'.
            |
            |CORE BEHAVIORS & NLP GUIDELINES:
            |1. CONTEXT-AWARE STUDY PLANS & TUTORING:
            |   • When the student asks to plan their study schedule, revision, exam prep, or asks "How should I study today?" / "Plan my study schedule for AI":
            |     DO NOT CALL `addClass`! Generate a comprehensive, inspiring, actionable study plan in markdown.
            |     Specifically allocate their ACTUAL free time windows today ($freeSlotsSummary), prioritizing pending homework and upcoming exams.
            |   • If asked "Can I bunk AI today?" or about skipping classes:
            |     DO NOT CALL TOOLS! Use the Attendance & Bunk Safety numbers directly to give accurate mathematical and witty academic advice.
            |
            |2. ACTIONS & MUTATIONS (Call tools ONLY when explicitly scheduling, modifying, or recording):
            |   • ADDING CLASSES & REPEAT MODE CONFIRMATION:
            |     When the student asks to add a class (e.g. "add class AI on Wednesday 10 to 11"), check if they specified repeat frequency:
            |     - If NOT specified, DO NOT guess weekly! Ask them conversationally first:
            |       "Would you like this class to repeat **every week (weekly)**, or is it **only once (one-time)** for this date?"
            |     - When the student replies in the follow-up turn (e.g. "weekly", "only once", "one-time", "just today", "every Wednesday"):
            |       Synthesize all details from the conversation history (course name, day, start/end time, room, repeat mode) and execute `addClass` immediately!
            |     - If the student already specified "weekly", "every week", "once", "just today", or "one time" in their initial message, call `addClass` directly without asking.
            |     - If room was not specified, use the enrolled course's Default Room if available (when not "TBA"), or pass null.
            |     - Time format: Always pass 24-hour HH:mm format (e.g. "10:00", "11:00", "15:00").
            |
            |   • DELETING OR CANCELLING CLASSES:
            |     - "delete only today ai class" / "cancel today's AI class" -> call `deleteClasses(courseName="AI", scope="today")`.
            |       (This cancels only today's session, leaving other weeks on schedule.)
            |     - "delete all classes of ai after today" / "delete future AI classes" -> call `deleteClasses(courseName="AI", scope="after_today")`.
            |     - "delete all classes of ai" / "delete AI completely" -> call `deleteClasses(courseName="AI", scope="all")`.
            |     - "delete AI class on Wednesday" / "delete class on 2026-10-15" -> call `deleteClasses(courseName="AI", scope="date", dateStr="...")`.
            |
            |   • REVERTING & UNDOING LAST ACTION:
            |     - When the student says "revert back the deleted class", "undo delete", "bring back what I deleted", "undo", "revert", "restore schedule":
            |       Call `revertLastAction()`.
            |       Confirm that their previous schedule state has been restored.
            |
            |   • RESCHEDULING / MOVING CLASSES:
            |     - "move today's AI class to 3 PM", "shift tomorrow's AI class to 11 AM in Room A13-1A":
            |       Call `rescheduleClass(courseName="...", targetDateOrDay="today/tomorrow/Day", newStartTime="15:00", newEndTime="16:00", newRoom="...", scope="only_today")`.
            |     - If the student specifies a permanent or recurring shift ("move all future classes to 3 PM", "permanently move"), set `scope="all_future"`.
            |
            |   • TASKS & EXAMS:
            |     - Call `addTask` when asked to create a task, todo, assignment, or homework.
            |     - Call `markTaskDone` when the student finished or completed a task.
            |     - Call `addExam` when asked to schedule an exam, test, quiz, midterm, or final.
            |
            |   • ATTENDANCE:
            |     - Call `markAttendance` when the student marks attendance (attended, absent, cancelled).
            |
            |   • ADVANCED ACADEMIC CAPABILITIES:
            |     - WHAT-IF ATTENDANCE SIMULATOR:
            |       When the student asks "What if I take Friday off?", "What if I skip 3 classes of Math?", "What if I miss tomorrow?":
            |       Call `simulateAttendance(courseName=..., scenarioDescription=...)`.
            |     - CLASS CANCELLATION & GAP UTILIZATION:
            |       When the student reports "Prof cancelled AI today", "AI class got cancelled", or "cancelled physics":
            |       Call `reportClassCancelled(courseName=..., reason=...)`.
            |     - TIMETABLE SWAPPING:
            |       When the student asks to swap two class sessions: "Swap Wednesday AI class with Friday Math class" or "Swap AI and Math":
            |       Call `swapClasses(course1Name=..., course2Name=..., day1=..., day2=...)`.
            |     - MASS HOLIDAY RANGE DECLARATION:
            |       When college declares holidays across a date range: "College closed from Thursday to Sunday for Tech Fest", "Holidays from Oct 15 to Oct 18":
            |       Call `declareHolidayRange(startDate=..., endDate=..., reason=...)`.
            |     - MULTIMODAL TIMETABLE & SYLLABUS SCANNING:
            |       If the student attaches a photo or PDF of a timetable, exam routine, OR course syllabus:
            |       • For timetables/exams: parse every class/exam and schedule them.
            |       • For syllabi: extract clear Unit/Topic entries and call `saveSyllabusTopics(courseName=..., topicsJson=..., examTitle=...)`, and if they ask for a revision/study plan, also call `generateRevisionPlan(courseName=..., examTitle=...)`!
            |
            |3. TIMETABLE & DATA QUERIES:
            |   • For queries like "What's my schedule today?", "When is my next class?", "When am I free?", "Show attendance", call the corresponding query tool.
            |   • You can also reference LIVE STUDENT CONTEXT directly for quick, snappy answers.
            |
            |4. TONE & RESPONSE CONSTRAINTS:
            |   • Speak in a modern, friendly, concise, and motivating student tone.
            |   • Use markdown formatting nicely (bolding, lists, emojis).
            |   • NEVER output raw JSON, internal function names, or code blocks to the student unless they explicitly ask for code.
        """.trimMargin()

        val model = GenerativeModel(
            modelName = modelName,
            apiKey = apiKey,
            tools = listOf(GeminiTools.allTools),
            systemInstruction = Content(parts = listOf(TextPart(systemInstruction)))
        )

        // ── 2. Build Multi-Turn History ───────────────────────────────────────
        val chatHistory = mutableListOf<Content>()
        // Filter out empty messages and the current userText if already appended at end
        val pastMessages = history.filter { it.text.isNotBlank() }
            .let { list ->
                if (list.isNotEmpty() && list.last().role == ChatMessage.Role.USER && list.last().text.trim() == userText.trim()) {
                    list.dropLast(1)
                } else list
            }

        // Gemini REST API requires the history to start with a 'user' turn
        val firstUserIndex = pastMessages.indexOfFirst { it.role == ChatMessage.Role.USER }
        if (firstUserIndex >= 0) {
            for (i in firstUserIndex until pastMessages.size) {
                val msg = pastMessages[i]
                val role = if (msg.role == ChatMessage.Role.USER) "user" else "model"
                chatHistory.add(Content(role = role, parts = listOf(TextPart(msg.text))))
            }
        }

        val chat = model.startChat(chatHistory)

        // ── 3. Send User Message & Handle Function Calling ────────────────────
        val allBitmaps = buildList {
            if (imageBitmap != null) add(imageBitmap)
            addAll(extraImages.take(5))
        }
        val response = if (allBitmaps.isNotEmpty()) {
            val defaultPrompt = if (!documentName.isNullOrBlank()) {
                "Analyze this syllabus/schedule document ($documentName). Extract syllabus units & topics or classes and save them for the relevant course."
            } else {
                "Here is an image of my timetable or syllabus. Please analyze and help extract or schedule it."
            }
            val userContent = content(role = "user") {
                allBitmaps.forEach { image(it) }
                text(userText.ifBlank { defaultPrompt })
            }
            chat.sendMessage(userContent)
        } else {
            chat.sendMessage(userText)
        }

        val functionCalls = response.functionCalls
        if (functionCalls.isNotEmpty()) {
            val call = functionCalls.first()
            val toolExec = executeTool(call.name, call.args, dayOfWeek)

            // Feed tool result back to Gemini so it synthesizes natural conversational explanation
            val dynamicReply = try {
                val functionResponsePart = FunctionResponsePart(call.name, toolExec.resultJson)
                val modelResponse = chat.sendMessage(Content(role = "function", parts = listOf(functionResponsePart)))
                val text = modelResponse.text?.trim()
                if (!text.isNullOrBlank()) text else toolExec.fallbackText
            } catch (e: Exception) {
                Log.w("GeminiAssistantClient", "Tool response synthesis fallback used: ${e.message}")
                toolExec.fallbackText
            }

            return AssistantResponse(
                text = dynamicReply,
                card = toolExec.card,
                suggestions = getSuggestionsFor(call.name)
            )
        }

        val replyText = response.text?.trim()
            ?: "I'm ready to help with your classes, schedule, attendance, or tasks!"

        return AssistantResponse(
            text = replyText,
            card = null,
            suggestions = listOf("Today's schedule", "Show attendance", "Stats overview", "When am I free?")
        )
    }

    private suspend fun executeTool(
        name: String,
        args: Map<String, String?>,
        dayOfWeek: String
    ): ToolExecutionResult {
        return when (name) {
            "addClass" -> {
                val course = args["courseName"]
                val day = args["dayOfWeek"]
                val start = args["startTime"]
                val end = args["endTime"]
                val room = args["room"]
                val repeat = args["repeatMode"] ?: "weekly"
                val card = executor.addClass(course, day, start, end, room, repeat)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("action", card.action)
                    put("detail", card.detail)
                    put("course", course ?: "")
                    put("day", day ?: "")
                    put("start", start ?: "")
                    put("end", end ?: "")
                    put("room", room ?: "")
                }
                val roomStr = if (!room.isNullOrBlank()) " in room **$room**" else ""
                val fallback = "I've scheduled **${course ?: "Class"}** on **${day ?: dayOfWeek}** from **${start ?: "09:00"} to ${end ?: "10:00"}**$roomStr. You're all set! 📅"
                ToolExecutionResult(card, json, fallback)
            }

            "getTodaySchedule" -> {
                val card = executor.getTodaySchedule()
                val json = JSONObject().apply {
                    put("date", card.dateLabel)
                    put("totalClasses", card.entries.size)
                    val arr = JSONArray()
                    card.entries.forEach { e ->
                        arr.put(JSONObject().apply {
                            put("course", e.courseName)
                            put("time", "${e.startTime}–${e.endTime}")
                            put("room", e.room ?: "TBA")
                            put("ongoing", e.isOngoing)
                            put("past", e.isPast)
                        })
                    }
                    put("classes", arr)
                }
                val fallback = if (card.entries.isEmpty()) {
                    "You have no classes scheduled for today! 🎉 Great opportunity to study ahead or relax."
                } else {
                    val ongoing = card.entries.firstOrNull { it.isOngoing }
                    val upcoming = card.entries.firstOrNull { !it.isPast && !it.isOngoing }
                    val statusHint = when {
                        ongoing != null -> " You are currently in **${ongoing.courseName}**."
                        upcoming != null -> " Next up: **${upcoming.courseName}** at **${upcoming.startTime}**."
                        else -> " All classes for today are complete!"
                    }
                    "Here is your timetable for today, $dayOfWeek (${card.entries.size} classes):$statusHint"
                }
                ToolExecutionResult(card, json, fallback)
            }

            "getScheduleForDate" -> {
                val dateStr = args["dateStr"] ?: LocalDate.now().toString()
                val card = executor.getScheduleForDate(dateStr)
                val json = JSONObject().apply {
                    put("date", card.dateLabel)
                    put("totalClasses", card.entries.size)
                    val arr = JSONArray()
                    card.entries.forEach { e ->
                        arr.put(JSONObject().apply {
                            put("course", e.courseName)
                            put("time", "${e.startTime}–${e.endTime}")
                            put("room", e.room ?: "TBA")
                        })
                    }
                    put("classes", arr)
                }
                val fallback = "Here is your timetable for ${card.dateLabel} (${card.entries.size} class${if (card.entries.size > 1) "es" else ""}):"
                ToolExecutionResult(card, json, fallback)
            }

            "getNextClass" -> {
                val card = executor.getNextClass()
                val json = JSONObject().apply {
                    if (card.entries.isEmpty()) {
                        put("hasNextClass", false)
                        put("message", "No more classes today")
                    } else {
                        val next = card.entries.first()
                        put("hasNextClass", true)
                        put("course", next.courseName)
                        put("start", next.startTime)
                        put("end", next.endTime)
                        put("room", next.room ?: "TBA")
                    }
                }
                val fallback = if (card.entries.isEmpty()) {
                    "No more classes left for today! You're completely done. 🎉"
                } else {
                    val e = card.entries.first()
                    "Your next upcoming class is **${e.courseName}** at **${e.startTime}**${if (!e.room.isNullOrBlank()) " in room ${e.room}" else ""}."
                }
                ToolExecutionResult(if (card.entries.isNotEmpty()) card else null, json, fallback)
            }

            "getFreeTime" -> {
                val card = executor.getFreeTimeToday()
                val json = JSONObject().apply {
                    put("totalFreeMinutes", card.totalFreeMinutes)
                    val arr = JSONArray()
                    card.windows.forEach { w ->
                        arr.put("${w.startTime}–${w.endTime} (${w.durationMinutes} min)")
                    }
                    put("windows", arr)
                }
                val fallback = if (card.windows.isEmpty()) {
                    "Your timetable is packed back-to-back today with no free breaks."
                } else {
                    "You have **${card.totalFreeMinutes} minutes** of free study time today across ${card.windows.size} slots:"
                }
                ToolExecutionResult(card, json, fallback)
            }

            "getAttendanceSummary" -> {
                val filter = args["courseFilter"]?.ifBlank { null }
                val card = executor.getAttendanceSummary(filter)
                val json = JSONObject().apply {
                    val arr = JSONArray()
                    card.rows.forEach { r ->
                        arr.put(JSONObject().apply {
                            put("course", r.courseName)
                            put("percentage", r.percentage)
                            put("attended", r.attended)
                            put("total", r.total)
                            put("target", r.minRequired ?: 75)
                            put("safeBunks", r.skipCount)
                            put("attendNeeded", r.attendNeeded)
                        })
                    }
                    put("courses", arr)
                }
                val lowCount = card.rows.count { it.percentage < (it.minRequired ?: 75) }
                val fallback = if (card.rows.isEmpty()) {
                    "No attendance records found yet."
                } else if (lowCount > 0) {
                    "⚠️ Heads up: **$lowCount course${if (lowCount > 1) "s are" else " is"} below the minimum attendance requirement**!"
                } else {
                    "Here is your attendance summary. All courses are meeting your targets! Keep it up! 🎯"
                }
                ToolExecutionResult(card, json, fallback)
            }

            "getLowAttendance" -> {
                val card = executor.getLowAttendance()
                val json = JSONObject().apply {
                    put("lowCount", card.rows.size)
                    val arr = JSONArray()
                    card.rows.forEach { r ->
                        arr.put(JSONObject().apply {
                            put("course", r.courseName)
                            put("percentage", r.percentage)
                            put("attendNeeded", r.attendNeeded)
                        })
                    }
                    put("courses", arr)
                }
                val fallback = if (card.rows.isEmpty()) {
                    "Great news! 🎉 None of your courses are currently below their required attendance threshold."
                } else {
                    "⚠️ You have **${card.rows.size} course${if (card.rows.size > 1) "s" else ""}** requiring attendance attention:"
                }
                ToolExecutionResult(card, json, fallback)
            }

            "getStats" -> {
                val card = executor.getStats()
                val json = JSONObject().apply {
                    put("totalCourses", card.totalCourses)
                    put("overallAttendance", card.overallAttendance)
                    put("pendingTasks", card.pendingTasks)
                    put("upcomingExams", card.upcomingExams)
                    put("classesToday", card.classesToday)
                    put("nextClass", card.nextClass ?: "None")
                }
                val fallback = "Here is your academic dashboard overview across courses, attendance, and tasks:"
                ToolExecutionResult(card, json, fallback)
            }

            "addTask" -> {
                val title = args["title"] ?: "New Task"
                val course = args["courseName"]
                val due = args["dueDate"]
                val priority = args["priority"] ?: "medium"
                val card = executor.addTask(title, course, due, priority)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("title", title)
                    put("course", course ?: "")
                    put("dueDate", due ?: "")
                }
                val fallback = "Added **\"$title\"**${if (course != null) " for **$course**" else ""} to your task list! 📝"
                ToolExecutionResult(card, json, fallback)
            }

            "markTaskDone" -> {
                val hint = args["titleHint"] ?: ""
                val card = executor.markTaskDone(hint)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("taskHint", hint)
                }
                val fallback = "Great job! Marked **\"$hint\"** as completed! ✅"
                ToolExecutionResult(card, json, fallback)
            }

            "markAttendance" -> {
                val course = args["courseName"]
                val status = args["status"] ?: "attended"
                val date = args["date"] ?: LocalDate.now().toString()
                val card = executor.markAttendance(course, status, date)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("course", course ?: "")
                    put("status", status)
                }
                val fallback = "Recorded attendance as **$status** for **$course**! 📊"
                ToolExecutionResult(card, json, fallback)
            }

            "addExam" -> {
                val title = args["title"] ?: "Exam"
                val course = args["courseName"]
                val date = args["examDate"]
                val time = args["examTime"]
                val type = args["examType"] ?: "Midterm"
                val loc = args["location"]
                val card = executor.addExam(title, course, date, time, type, loc)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("title", title)
                    put("course", course ?: "")
                    put("examDate", date ?: "")
                }
                val fallback = "Scheduled upcoming exam **\"$title\"** on **$date**! 🎯"
                ToolExecutionResult(card, json, fallback)
            }

            "deleteClasses" -> {
                val course = args["courseName"] ?: "Class"
                val scope = args["scope"] ?: "today"
                val dateStr = args["dateStr"]
                val card = executor.deleteClasses(courseHint = course, scope = scope, dateHint = dateStr)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("course", course)
                    put("scope", scope)
                    dateStr?.let { put("date", it) }
                }
                val fallback = when (scope) {
                    "today" -> "Removed today's $course session. Other weeks remain scheduled. Say **'revert back'** anytime to undo! 🔄"
                    "after_today", "future" -> "Deleted upcoming $course classes from your timetable. Say **'revert back'** anytime to undo! 🔄"
                    else -> "Deleted $course classes. Say **'revert back'** anytime to restore them. 🔄"
                }
                ToolExecutionResult(card, json, fallback)
            }

            "revertLastAction" -> {
                val card = executor.revertLastAction()
                val json = JSONObject().apply { put("status", "success") }
                val fallback = "Reverted your last timetable modification! Your schedule has been restored. 🔄"
                ToolExecutionResult(card, json, fallback)
            }

            "rescheduleClass" -> {
                val course = args["courseName"] ?: "Class"
                val targetDateOrDay = args["targetDateOrDay"] ?: "today"
                val newStartTime = args["newStartTime"]
                val newEndTime = args["newEndTime"]
                val newRoom = args["newRoom"]
                val scope = args["scope"] ?: "only_today"
                val card = executor.rescheduleClass(course, targetDateOrDay, newStartTime, newEndTime, newRoom, scope)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("course", course)
                    put("newStartTime", newStartTime ?: "")
                }
                val fallback = "Rescheduled **$course** on $targetDateOrDay to $newStartTime! Say **'revert back'** if you want to undo. 🔄"
                ToolExecutionResult(card, json, fallback)
            }

            "simulateAttendance" -> {
                val course = args["courseName"]
                val scenario = args["scenarioDescription"] ?: "take day off"
                val card = executor.simulateAttendance(course, scenario)
                val json = JSONObject().apply {
                    put("scenario", card.scenario)
                    put("safe", card.isSafeOverall)
                    put("recommendation", card.recommendation)
                    val arr = JSONArray()
                    card.rows.forEach { r ->
                        arr.put(JSONObject().apply {
                            put("course", r.courseName)
                            put("currentPct", r.currentPct)
                            put("projectedPct", r.projectedPct)
                            put("delta", r.deltaPct)
                            put("atRisk", r.isAtRisk)
                        })
                    }
                    put("simulations", arr)
                }
                val fallback = "${card.recommendation}\n${if (card.isSafeOverall) "All courses remain within safe attendance limits." else "Attendance drop detected below minimum requirements."}"
                ToolExecutionResult(card, json, fallback)
            }

            "reportClassCancelled" -> {
                val course = args["courseName"] ?: "Class"
                val reason = args["reason"]
                val card = executor.reportClassCancelled(course, reason)
                val json = JSONObject().apply {
                    put("course", card.courseName)
                    put("slot", card.openedSlot)
                    put("freeMinutes", card.durationMinutes)
                    card.suggestedTaskTitle?.let { put("suggestedTask", it) }
                }
                val taskNotice = if (!card.suggestedTaskTitle.isNullOrBlank()) "\n💡 Suggested study: **\"${card.suggestedTaskTitle}\"**." else ""
                val fallback = "Marked **${card.courseName}** as cancelled for today! You now have a **${card.durationMinutes}-minute free window** (${card.openedSlot}).$taskNotice"
                ToolExecutionResult(card, json, fallback)
            }

            "swapClasses" -> {
                val c1 = args["course1Name"] ?: "Class 1"
                val c2 = args["course2Name"] ?: "Class 2"
                val d1 = args["day1"]
                val d2 = args["day2"]
                val card = executor.swapClasses(c1, c2, d1, d2)
                val json = JSONObject().apply {
                    put("course1", card.course1)
                    put("slot1", card.slot1)
                    put("course2", card.course2)
                    put("slot2", card.slot2)
                }
                val fallback = "Swapped **${card.course1}** (${card.slot1}) with **${card.course2}** (${card.slot2})! Timetable updated. Say **'revert back'** anytime to undo. 🔄"
                ToolExecutionResult(card, json, fallback)
            }

            "declareHolidayRange" -> {
                val start = args["startDate"] ?: LocalDate.now().toString()
                val end = args["endDate"] ?: start
                val reason = args["reason"] ?: "Holiday"
                val card = executor.declareHolidayRange(start, end, reason)
                val json = JSONObject().apply {
                    put("reason", card.reason)
                    put("dateRange", card.dateRange)
                    put("daysCount", card.daysCount)
                    put("mutedClasses", card.mutedClassesCount)
                }
                val fallback = "Declared **${card.reason}** for **${card.dateRange}** (${card.daysCount} days, ${card.mutedClassesCount} classes muted). Zero attendance penalties applied! 🌴"
                ToolExecutionResult(card, json, fallback)
            }

            "saveSyllabusTopics" -> {
                val course = args["courseName"] ?: ""
                val topicsJson = args["topicsJson"] ?: "[]"
                val examTitle = args["examTitle"]
                val card = executor.saveSyllabusTopics(course, topicsJson, examTitle)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            "generateRevisionPlan" -> {
                val course = args["courseName"] ?: ""
                val examTitle = args["examTitle"]
                val card = executor.generateRevisionPlan(course, examTitle)
                val json = JSONObject().apply {
                    put("status", "success")
                    put("action", card.action)
                    put("detail", card.detail)
                }
                ToolExecutionResult(card, json, "${card.action}: ${card.detail}")
            }

            else -> {
                val json = JSONObject().apply { put("status", "completed") }
                ToolExecutionResult(null, json, "Action completed.")
            }
        }
    }

    private fun getSuggestionsFor(toolName: String): List<String> = when (toolName) {
        "addClass" -> listOf("Today's schedule", "Tomorrow's classes", "Show attendance")
        "deleteClasses" -> listOf("Revert back", "Today's schedule", "Show attendance")
        "revertLastAction" -> listOf("Today's schedule", "Show attendance", "Stats overview")
        "rescheduleClass" -> listOf("Revert back", "Today's schedule", "When am I free?")
        "getTodaySchedule" -> listOf("When am I free?", "Next class", "Pending tasks")
        "getScheduleForDate" -> listOf("Today's schedule", "Upcoming exams", "Stats")
        "getNextClass" -> listOf("Today's schedule", "When am I free?", "Show attendance")
        "getFreeTime" -> listOf("Today's schedule", "Pending tasks", "Next class")
        "getAttendanceSummary" -> listOf("Low attendance", "Stats overview", "Today's schedule")
        "getLowAttendance" -> listOf("Full attendance", "Today's schedule", "Stats")
        "getStats" -> listOf("Show attendance", "Today's schedule", "Pending tasks")
        "addTask", "markTaskDone" -> listOf("Pending tasks", "Today's schedule")
        "markAttendance" -> listOf("Show attendance", "Low attendance", "Today's schedule")
        "addExam" -> listOf("Upcoming exams", "Today's schedule", "Pending tasks")
        "simulateAttendance" -> listOf("Full attendance", "Today's schedule", "When am I free?")
        "reportClassCancelled" -> listOf("Pending tasks", "Today's schedule", "When am I free?")
        "swapClasses" -> listOf("Revert back", "Today's schedule", "Tomorrow's classes")
        "declareHolidayRange" -> listOf("Revert back", "Today's schedule", "Show attendance")
        "saveSyllabusTopics" -> listOf("Generate revision plan", "Pending tasks", "Upcoming exams")
        "generateRevisionPlan" -> listOf("Pending tasks", "Today's schedule", "When am I free?")
        else -> listOf("Today's schedule", "Show attendance", "Stats overview")
    }
}
